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
package io.github.bernasdzn.voltaic.solver.rf;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.Resistor;

/**
 * An aerial as a circuit element, between an aerial post's net and the earth: its own
 * inductance and capacitance, its radiation resistance plus its losses (wire, earth),
 * the earth connection's own capacitance (a real earth stake makes that a short), and the
 * EMF the field from other aerials induces in it. On the baseband it is a static leak.
 *
 * <p>The values come from the aerial's geometry in the world ({@link #setImpedance}); the
 * EMF from the radio field ({@link #setDrive}). Power radiated is {@code |I|^2 Rrad / 2},
 * drawn honestly from whatever drives it.
 */
public final class Aerial {
    /** Baseband leak to earth, ohms: drains static. */
    public static final double LEAK = 10e6;
    /** Stands for "no capacitance in series" (a loop, or a direct earth), F. */
    public static final double LOOP_FARADS = 1e-3;

    private final EnvInductor inductance;
    private final EnvCapacitor capacitance;
    private final EnvCapacitor earthCapacitance;
    private final EnvSource source;
    private double radiationResistance;

    /**
     * @param aerial baseband, in-phase and quadrature nodes of the aerial post's net
     * @param earth  the same for the earth's net
     */
    public Aerial(Circuit c, Band band, int[] aerial, int[] earth) {
        c.add(new Resistor(aerial[0], earth[0], LEAK));
        int ai = c.addNode(), aq = c.addNode(), bi = c.addNode(), bq = c.addNode(), ci = c.addNode(), cq = c.addNode();
        c.pairEnvelope(ai, aq);
        c.pairEnvelope(bi, bq);
        c.pairEnvelope(ci, cq);
        inductance = c.add(new EnvInductor(aerial[1], ai, aerial[2], aq, 1e-6, band));
        capacitance = c.add(new EnvCapacitor(ai, bi, aq, bq, 1e-12, band));
        source = c.add(new EnvSource(bi, ci, bq, cq, 1));
        earthCapacitance = c.add(new EnvCapacitor(ci, earth[1], cq, earth[2], 10e-12, band));
    }

    /**
     * Sets what the aerial is: its series inductance and capacitance, its radiation
     * resistance and loss resistance (wire and earth), and the capacitance of its earth
     * connection (huge for a driven stake, a few picofarads for none). Only between advances.
     */
    public void setImpedance(double l, double c, double radiation, double loss, double earthC) {
        inductance.setInductance(Math.max(1e-9, l));
        // a loop has no capacitance in series: a millifarad is a short at any carrier
        capacitance.setCapacitance(Math.min(LOOP_FARADS, Math.max(1e-15, c)));
        radiationResistance = Math.max(0, radiation);
        source.setResistance(Math.max(1e-3, radiation + loss));
        earthCapacitance.setCapacitance(Math.max(1e-15, earthC));
    }

    /**
     * The capacitance the aerial hangs on its post, farads: its own in series with its
     * earth's (an earth stake's is huge, so then just its own). A tuned circuit on the post
     * resonates with this added to its capacitor.
     */
    public double capacitance() {
        if (isLoop()) {
            return 0;
        }
        double a = capacitance.capacitance(), e = earthCapacitance.capacitance();
        return a * e / (a + e);
    }

    /** Whether the aerial is a loop: a coil of its own between its post and the earth post. */
    public boolean isLoop() {
        return capacitance.capacitance() >= LOOP_FARADS;
    }

    /** The aerial's own series inductance, H. */
    public double inductance() {
        return inductance.inductance();
    }

    public double radiationResistance() {
        return radiationResistance;
    }

    /** The EMF the field induces, as an envelope on the circuit's band, in time. */
    public void setDrive(EnvSource.Drive drive) {
        source.setDrive(drive);
    }

    /**
     * The longest sub-step that still follows the EMF (+&infin;: any): a received carrier
     * off the band's own frequency turns in the envelope at the difference (a regenerative
     * receiver's beat note), and spark bursts change from one record sample to the next.
     */
    public void followWithin(double seconds) {
        source.setMaxStep(seconds);
    }

    /** Lands a sub-step on each of these circuit times (sorted), where what it hears turns abruptly. */
    public void breakAt(double[] times, int count) {
        source.setBreakpoints(times, count);
    }

    /** Silences the induced EMF. */
    public void clearDrive() {
        source.setEmf(0, 0);
    }

    /**
     * Envelope of the aerial current, in-phase plane (peak amps, flowing from the aerial
     * post into the aerial). With this direction, the EMF a field induces is the post's
     * open-circuit voltage over the earth: {@code E = Z21 I1}.
     */
    public double currentI() {
        return source.current();
    }

    public double currentQ() {
        return source.currentQ();
    }

    /** Power radiated right now, watts (mean over a carrier cycle). */
    public double radiatedPower() {
        double i = Math.hypot(source.current(), source.currentQ());
        return 0.5 * i * i * radiationResistance;
    }
}
