/*
 * Create: Voltaic - realistic electricity for Create
 * Copyright (C) 2026 BernasDzn and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package io.github.bernasdzn.voltaic.solver.grid;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.FrameInsulation;

/**
 * The metal frame of a machine and the insulation between its windings and it.
 *
 * <p>Sound, dry insulation is hundreds of megohms: the frame sits at earth potential through
 * whatever it stands on. Wet insulation leaks: a machine out in the rain leaks a little, one
 * standing in water a lot, through its windings to its frame. And insulation fails: a voltage
 * beyond what it can stand (less when wet) flashes it over at once, and leakage current that
 * keeps flowing through damp insulation carbonizes a track until it does the same. A failed
 * winding is bolted to the frame through about an ohm.
 *
 * <p>Then the frame is live. Where the fault current goes is the circuit's business: through
 * a wire bonding the frame to an earthed neutral (a heavy current, the fuse blows), through an
 * earth stake and the soil back to the source's earthed neutral (a few amps: too little for a
 * fuse, plenty for an earth-leakage breaker), or nowhere (an unearthed frame floats at the
 * winding's voltage, and the first thing to touch it becomes the path).
 *
 * <p>Inputs from the world ({@link #setExposure}, {@link #setFooting}, {@link #setTouch}) and
 * readouts follow the {@link Device} threading rules.
 */
public final class Frame {
    /** Insulation resistance of a dry, sound machine, ohms (all conductors to frame). */
    public static final double DRY_OHMS = 100e6;
    /** Insulation resistance of a machine soaked through, ohms. */
    public static final double SOAKED_OHMS = 2e3;
    /** A winding burnt through to the frame, ohms. */
    public static final double FAULT_OHMS = 1;
    /** Seconds to soak in, and to dry out. */
    public static final double WETTING_SECONDS = 60, DRYING_SECONDS = 600;
    /** Leakage energy that carbonizes a track through damp insulation, joules. */
    public static final double TRACKING_JOULES = 20_000;
    /** How much a soaked machine's insulation strength falls. */
    public static final double WET_STRENGTH_LOSS = 0.6;

    /** What a machine is exposed to: dry, rained on, or standing in water. */
    public enum Exposure {
        DRY(0), RAIN(0.4), FLOODED(1);

        final double moisture;

        Exposure(double moisture) {
            this.moisture = moisture;
        }
    }

    private final double ratedVolts;
    private Exposure exposure = Exposure.DRY;
    private double moisture;
    private double damage;
    private int faultConductor = -1;
    private double footingOhms = Double.POSITIVE_INFINITY;
    private double touchSiemens;

    private FrameInsulation element;
    private Signal frameVoltage;
    private Signal leakage;
    private Signal[] stress = new Signal[0];
    private double stampedOhms = Double.NaN;
    // readouts
    private double frameReading;
    private double framePeak;
    private double leakageReading;
    private double touchCurrent;
    private boolean alternating;
    private boolean justFailed;

    /** A frame round windings rated {@code ratedVolts} (RMS, to the frame). */
    public Frame(double ratedVolts) {
        if (!(ratedVolts > 0)) {
            throw new IllegalArgumentException("bad insulation rating " + ratedVolts);
        }
        this.ratedVolts = ratedVolts;
    }

    /**
     * Gives a device that isn't in a grid yet (one being loaded) a frame; in a grid, use
     * {@link ElectricalGrid#fitFrame}, which also rebuilds its network.
     */
    public static Frame fit(Device device, double ratedVolts) {
        if (device.frame() == null) {
            device.setFrame(new Frame(ratedVolts));
        }
        return device.frame();
    }

    public double ratedVolts() {
        return ratedVolts;
    }

    /**
     * Peak voltage the insulation stands before it flashes over: comfortably above the
     * standard one-minute test of twice the rating plus a thousand volts RMS, less when wet.
     */
    public double breakdownVolts() {
        return 1.5 * Math.sqrt(2) * (2 * ratedVolts + 1000) * (1 - WET_STRENGTH_LOSS * moisture);
    }

    /** Insulation resistance from the windings to the frame now, ohms (the fault's, if failed). */
    public double insulationOhms() {
        return faultConductor >= 0 ? FAULT_OHMS : soundOhms();
    }

    private double soundOhms() {
        return DRY_OHMS * Math.pow(SOAKED_OHMS / DRY_OHMS, moisture);
    }

    // ---- inputs ------------------------------------------------------------------

    public void setExposure(Exposure e) {
        exposure = e;
    }

    public Exposure exposure() {
        return exposure;
    }

    /** Resistance from the frame to earth through what it stands on, ohms (infinite: nothing). */
    public void setFooting(double ohms) {
        footingOhms = ohms > 0 ? ohms : Double.POSITIVE_INFINITY;
    }

    public double footingOhms() {
        return footingOhms;
    }

    /** Conductance of everything touching the frame, through to earth, siemens (zero: nobody). */
    public void setTouch(double siemens) {
        touchSiemens = Math.max(0, siemens);
    }

    /** Clears a failed winding and dries the machine out (it was rewound). */
    public void repair() {
        faultConductor = -1;
        damage = 0;
        moisture = 0;
    }

    /** Fails the insulation of conductor {@code i} now (a test, or a lightning strike). */
    public void fail(int i) {
        faultConductor = Math.max(0, i);
        justFailed = true;
    }

    /**
     * What a winding's insulation stands for some millionths of a second, volts: the impulse
     * test of a machine's coils (IEC 60034-15), less when wet.
     */
    public double impulseVolts() {
        return (4 * ratedVolts + 5000) * (1 - WET_STRENGTH_LOSS * moisture);
    }

    /** An arc of this many joules burns a hole through the varnish that stays. */
    static final double PUNCTURE_JOULES = 1;
    /** Share of its life that even the faintest flash through it costs the insulation. */
    static final double FLASH_WEAR = 0.02;

    /**
     * A surge flashed over the insulation of conductor {@code i} and burnt {@code joules} there. A
     * lightning current makes a hole at once; the spark of a small charge leaves a pinprick, and
     * enough of those do it too.
     */
    public void flashed(int i, double joules) {
        if (faultConductor >= 0) {
            return;
        }
        damage += TRACKING_JOULES * (FLASH_WEAR + joules / PUNCTURE_JOULES);
        if (damage >= TRACKING_JOULES) {
            fail(i);
        }
    }

    /** Restores saved state. */
    public void restore(double moisture, double damage, int faultConductor) {
        this.moisture = Math.max(0, Math.min(1, moisture));
        this.damage = Math.max(0, damage);
        this.faultConductor = faultConductor;
    }

    // ---- solving -----------------------------------------------------------------

    void build(Network network, Circuit circuit, int[] conductors, int frameNode) {
        element = circuit.add(new FrameInsulation(conductors, frameNode));
        stampedOhms = Double.NaN;
        frameVoltage = network.newSignal(element::frameVoltage);
        leakage = network.newSignal(element::current);
        stress = new Signal[conductors.length];
        for (int i = 0; i < conductors.length; i++) {
            final int k = i;
            stress[i] = network.newSignal(() -> element.stress(k));
        }
        apply();
    }

    void beforeStep(double dt) {
        apply();
    }

    private void apply() {
        if (element == null) {
            return;
        }
        int n = element.conductors();
        if (faultConductor >= n) {
            faultConductor = n - 1;
        }
        double ohms = soundOhms();
        // restamp the sound insulation only when it has moved by a tenth
        if (Double.isNaN(stampedOhms) || Math.abs(Math.log(ohms / stampedOhms)) > 0.1) {
            stampedOhms = ohms;
        }
        for (int i = 0; i < n; i++) {
            double g = i == faultConductor ? 1 / FAULT_OHMS : 1 / (stampedOhms * n);
            element.setLeak(i, g);
        }
        double footing = Double.isInfinite(footingOhms) ? 0 : 1 / footingOhms;
        element.setToEarth(footing + touchSiemens);
    }

    void afterStep(double dt) {
        if (element == null) {
            return;
        }
        frameReading = frameVoltage.rms();
        framePeak = frameVoltage.peak();
        alternating = frameVoltage.isAlternating();
        leakageReading = leakage.rms();
        touchCurrent = touchSiemens * frameReading;
        // soak in or dry out
        double target = exposure.moisture;
        double tau = target > moisture ? WETTING_SECONDS : DRYING_SECONDS;
        moisture += (target - moisture) * (1 - Math.exp(-dt / tau));
        if (faultConductor >= 0) {
            return;
        }
        // flashover: the worst conductor's peak stress against what the insulation stands
        double worst = 0;
        int at = -1;
        for (int i = 0; i < stress.length; i++) {
            if (stress[i].peak() > worst) {
                worst = stress[i].peak();
                at = i;
            }
        }
        // tracking: leakage through damp insulation slowly carbonizes a path
        double watts = 0;
        for (int i = 0; i < stress.length; i++) {
            watts += element.leak(i) * stress[i].rms() * stress[i].rms();
        }
        damage += watts * dt;
        if (at >= 0 && (worst > breakdownVolts() || damage > TRACKING_JOULES)) {
            faultConductor = at;
            justFailed = true;
        }
    }

    // ---- readouts ----------------------------------------------------------------

    /** RMS voltage of the frame over remote earth during the last tick: what a hand on it feels. */
    public double frameVoltage() {
        return frameReading;
    }

    public double peakFrameVoltage() {
        return framePeak;
    }

    /** Whether the frame's voltage alternates (it matters to a body: AC grips, DC jolts). */
    public boolean isAlternating() {
        return alternating;
    }

    /** RMS current leaking from the windings into the frame, amps. */
    public double leakageCurrent() {
        return leakageReading;
    }

    /** RMS current through everything touching the frame, amps. */
    public double touchCurrent() {
        return touchCurrent;
    }

    /** Moisture in the insulation, 0 (dry) to 1 (soaked). */
    public double moisture() {
        return moisture;
    }

    /** Tracking damage so far, as a fraction of what fails it. */
    public double damage() {
        return damage;
    }

    public double damageFraction() {
        return damage / TRACKING_JOULES;
    }

    /** The conductor whose insulation failed, or -1 if it is sound. */
    public int faultConductor() {
        return faultConductor;
    }

    public boolean isFaulted() {
        return faultConductor >= 0;
    }

    /** True once after the insulation fails (for a flash and a bang), then false. */
    public boolean takeJustFailed() {
        boolean j = justFailed;
        justFailed = false;
        return j;
    }
}
