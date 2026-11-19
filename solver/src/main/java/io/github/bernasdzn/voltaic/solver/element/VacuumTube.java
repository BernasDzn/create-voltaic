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
package io.github.bernasdzn.voltaic.solver.element;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;
import io.github.bernasdzn.voltaic.solver.rf.Characteristic;
import io.github.bernasdzn.voltaic.solver.rf.SampledDevice;

/**
 * A hot-cathode tube: a heater on its last two terminals warms the cathode, and the
 * cathode emits only once it is hot. Subclasses add what flows between the electrodes,
 * scaled by {@link #emission()}.
 *
 * <p>The heater is a tungsten filament: cold, it has about a sixth of its hot resistance,
 * so it draws an inrush; it warms over {@link #WARM_UP_SECONDS} (a tube takes some
 * seconds to come on, and dims out as slowly); run much past its rated voltage it burns
 * open, and the tube is dead.
 */
public abstract class VacuumTube extends Element {
    /** Time constant of the cathode's temperature, in seconds. */
    public static final double WARM_UP_SECONDS = 4;
    /** Cold over hot heater resistance. */
    private static final double COLD_FRACTION = 1 / 6.0;
    /** Heater temperature (as a fraction of rated, by power) past which the filament fails. */
    public static final double BURN_HEAT = 1.7;
    private static final double OPEN = 1e9;

    private final int heaterA;
    private final double hotResistance;
    private final double heaterPower;
    /** Cathode temperature, by heater power: 1 at rated, settling as power changes. */
    private double heat;
    private double lastHeaterPower;
    private double heaterResistance;
    private boolean heaterOpen;
    private boolean dead;

    /**
     * @param terminals the electrodes, then the two heater ends last
     */
    protected VacuumTube(double heaterVolts, double heaterAmps, int... terminals) {
        super(terminals);
        if (!(heaterVolts > 0) || !(heaterAmps > 0)) {
            throw new IllegalArgumentException("bad heater rating");
        }
        this.heaterA = terminals.length - 2;
        this.hotResistance = heaterVolts / heaterAmps;
        this.heaterPower = heaterVolts * heaterAmps;
        this.heaterResistance = hotResistance * COLD_FRACTION;
    }

    /** How hot the cathode is, as a fraction of its rated temperature by heater power. */
    public double heat() {
        return heat;
    }

    /** Sets the cathode's temperature (see {@link #heat}), e.g. to start a tube warm. */
    public void setHeat(double heat) {
        this.heat = Math.max(0, heat);
        heaterResistance = resistanceAt(this.heat);
    }

    /**
     * Fraction of full emission the cathode gives: none below about 55 % heater power, full
     * from about 90 %; none at all once the tube is dead.
     */
    public double emission() {
        if (dead) {
            return 0;
        }
        double x = Math.max(0, Math.min(1, (heat - 0.55) / 0.35));
        return x * x * (3 - 2 * x);
    }

    public boolean heaterOpen() {
        return heaterOpen;
    }

    /** Whether the tube no longer works: its heater burnt open or its anode overheated. */
    public boolean isDead() {
        return dead;
    }

    /** Kills the tube for good: its heater opens and its cathode stops emitting. */
    public void kill() {
        dead = true;
        heaterOpen = true;
        requestRestamp();
    }

    /** Brightness of the heater's glow, 0 to about 1.3. */
    public double heaterGlow() {
        return heaterOpen ? 0 : Math.max(0, Math.min(1.3, (heat - 0.3) / 0.7));
    }

    private double resistanceAt(double h) {
        return hotResistance * (COLD_FRACTION + (1 - COLD_FRACTION) * Math.min(BURN_HEAT, h));
    }

    /** Current through the heater, from its first end to its second. */
    public double heaterCurrent() {
        return heaterOpen ? 0 : (volts(heaterA) - volts(heaterA + 1)) / heaterResistance;
    }

    @Override
    public boolean isNonLinear() {
        return true;
    }

    @Override
    protected void startIteration(double dt) {
        heaterResistance = resistanceAt(heat);
    }

    @Override
    protected final void doStep(Stamper s, Iteration it) {
        s.stampResistor(node(heaterA), node(heaterA + 1), heaterOpen ? OPEN : heaterResistance);
        if (sampler == null) {
            stampElectrodes(s, it, emission());
        }
    }

    private SampledDevice sampler;

    /**
     * The electrodes' current law, for a circuit with a carrier band, or null if this tube
     * can't run there. Its terminals are the electrodes, in this tube's order.
     */
    public Characteristic electrodeLaw() {
        return null;
    }

    /**
     * Hands the electrodes to {@code device}, which evaluates {@link #electrodeLaw} across
     * the carrier cycle; this tube keeps its heater, warm-up and wear.
     */
    public void sampleElectrodesWith(SampledDevice device) {
        sampler = device;
        requestRestamp();
    }

    /** The device sampling this tube's electrodes, or null. */
    public SampledDevice sampler() {
        return sampler;
    }

    /** Grid conduction {current, conductance} for grid-to-cathode voltage {@code vgk}. */
    static double[] gridLaw(double vgk, double emission) {
        double[] out = new double[2];
        gridLaw(vgk, emission, out);
        return out;
    }

    /** {@link #gridLaw} into {@code out}, allocating nothing. */
    static void gridLaw(double vgk, double emission, double[] out) {
        double u = vgk / GRID_KNEE;
        double l, sig;
        if (u > 30) {
            l = u;
            sig = 1;
        } else if (u < -30) {
            l = sig = Math.exp(u);
        } else {
            double e = Math.exp(u);
            l = Linear.log1pExp(e);
            sig = e / (1 + e);
        }
        out[0] = emission * GRID_KNEE * l / GRID_CONDUCTING + LEAK * vgk;
        out[1] = emission * sig / GRID_CONDUCTING + LEAK;
    }

    /** Stamps what flows between the electrodes, for a cathode giving {@code emission} of its full emission. */
    protected abstract void stampElectrodes(Stamper s, Iteration it, double emission);

    @Override
    protected void stepFinished(double dt) {
        double v = volts(heaterA) - volts(heaterA + 1);
        double now = heaterOpen ? 0 : v * v / heaterResistance;
        double p = 0.5 * (now + lastHeaterPower);
        lastHeaterPower = now;
        // first order, stepped implicitly so long steps stay stable
        double k = dt / WARM_UP_SECONDS;
        heat = (heat + k * p / heaterPower) / (1 + k);
        if (heat > BURN_HEAT && !heaterOpen) {
            kill();
        }
    }

    /** Power the electrodes take (not the heater's). */
    public abstract double electrodePower();

    // ---- shared pieces ------------------------------------------------------------

    /** Resistance of a grid that has gone positive of the cathode and draws current. */
    static final double GRID_CONDUCTING = 1000;
    /** Knee of a positive grid's conduction, in volts. */
    static final double GRID_KNEE = 0.05;
    /** Leakage between electrodes, which keeps nodes behind a cold tube defined. */
    static final double LEAK = 1e-9;

    /** Stamps grid current (grid at local node {@code g}, cathode at {@code k}) for a positive grid. */
    protected final double stampGrid(Stamper s, int g, int k, double emission) {
        double vgk = volts(g) - volts(k);
        double u = vgk / GRID_KNEE;
        double ig = emission * GRID_KNEE * Linear.softplus(u) / GRID_CONDUCTING + LEAK * vgk;
        double gg = emission * Linear.logistic(u) / GRID_CONDUCTING + LEAK;
        s.stampConductance(node(g), node(k), gg);
        s.stampCurrentSource(node(g), node(k), ig - gg * vgk);
        return ig;
    }
}
