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

/**
 * The interrupter of a self-driven electromagnetic buzzer: a contact in series with the
 * coil, carried on the steel diaphragm the coil pulls. Current pulls the diaphragm in,
 * which opens the contact; the coil lets go, the diaphragm springs back past rest and
 * closes it again. Nothing sets the pitch but that loop: the diaphragm's resonance
 * ({@link #RESONANCE}), the coil's time constant and the supply, so a buzzer on a low
 * supply sounds lower and weaker and below about half its rated voltage stays silent.
 *
 * <p>The diaphragm is a damped mass on a spring, driven by a force that goes as the
 * coil current squared. Its deflection is in units of where full rated current would
 * hold it. A resistance across the contact stands for the spark that the coil's
 * inductance throws when the contact opens.
 */
public class Buzzer extends Switch {
    /** Diaphragm resonance, Hz. */
    public static final double RESONANCE = 420;
    private static final double DAMPING = 0.08;
    /** Deflection at which the contact lifts, and the one at which it touches again. */
    private static final double OPEN_AT = 0.6;
    private static final double CLOSE_AT = 0.25;
    /** Longest step while it sounds: ten to a cycle of its resonance. */
    private static final double STEP = 1 / (RESONANCE * 10);
    /** The diaphragm's own steps: eighty to a cycle. */
    private static final double FINE = 1 / (RESONANCE * 80);
    /** The contact changes in a step that ends within this long of the diaphragm reaching it. */
    private static final double NEAR = 1e-6;

    private final Inductor coil;
    private final double ratedCurrent;
    private double x;
    private double v;
    private double loud;
    private double pitch;
    private double sinceOpen = Double.POSITIVE_INFINITY;
    /** Coil current over rated at the end of the last step. */
    private double before;
    /** When the diaphragm will reach the contact, as it moves now, or +&infin; if not within {@link #STEP}. */
    private double meets = Double.POSITIVE_INFINITY;
    /** Whether this advance keeps to {@link #STEP}. */
    private boolean capped;

    /**
     * @param coil         the coil's inductance (its current drives the diaphragm)
     * @param ratedCurrent coil current at rated voltage
     * @param sparkOhms    resistance across the open contact (the spark)
     */
    public Buzzer(int a, int b, Inductor coil, double ratedCurrent, double sparkOhms) {
        super(a, b, true, 0.05, sparkOhms);
        this.coil = coil;
        this.ratedCurrent = ratedCurrent;
    }

    @Override
    protected void stepFinished(double dt) {
        super.stepFinished(dt);
        double now = coil.current() / ratedCurrent;
        int n = Math.max(1, (int) Math.ceil(dt / FINE));
        double h = dt / n;
        for (int k = 0; k < n; k++) {
            double i = before + (now - before) * (k + 0.5) / n;
            swing(i * i, h);
        }
        before = now;
        sinceOpen += dt;
        double early = Math.abs(v) * NEAR;
        if (isClosed() && x > OPEN_AT - early) {
            if (sinceOpen < 0.05) {
                double f = 1 / sinceOpen;
                pitch = pitch == 0 ? f : pitch + (f - pitch) * 0.2;
            }
            sinceOpen = 0;
            setClosed(false);
        } else if (!isClosed() && x < CLOSE_AT + early) {
            setClosed(true);
        }
        if (sinceOpen > 0.05) {
            pitch = 0; // no longer buzzing
        }
        // how loud: the diaphragm's swing, smoothed over a few cycles
        double swing = Math.min(1.5, Math.abs(v) / OMEGA);
        loud += (swing - loud) * Math.min(1, dt / 0.02);
        meets = isStill() ? Double.POSITIVE_INFINITY : stepTime() + untilContact(now * now);
    }

    private static final double OMEGA = 2 * Math.PI * RESONANCE;

    /** Moves the diaphragm on by {@code h} seconds under {@code drive} (semi-implicit Euler: stable for a lightly damped oscillator at this step). */
    private void swing(double drive, double h) {
        v += h * (OMEGA * OMEGA * (drive - x) - 2 * DAMPING * OMEGA * v);
        x += h * v;
    }

    /** Seconds until the diaphragm reaches where the contact changes, if the drive stays as it is. */
    private double untilContact(double drive) {
        double xWas = x, vWas = v;
        double at = isClosed() ? OPEN_AT : CLOSE_AT;
        double t = Double.POSITIVE_INFINITY;
        for (double s = 0; s < STEP; s += FINE) {
            double from = x;
            swing(drive, FINE);
            if (isClosed() ? x > at : x < at) {
                t = s + FINE * (at - from) / (x - from);
                break;
            }
        }
        x = xWas;
        v = vWas;
        return t;
    }

    /** Whether the diaphragm sits where the current holds it. */
    private boolean isStill() {
        double i = coil.current() / ratedCurrent;
        return Math.abs(x - i * i) < 1e-3 && Math.abs(v) < 1e-3 * OMEGA;
    }

    /** The contact's next change: the current kinks there, and the step is to end just then for the note to come out even. */
    @Override
    protected double nextBreakpoint(double time) {
        if (meets > time) {
            return capped || isStill() ? meets : Math.min(meets, time + STEP);
        }
        return isStill() ? Double.POSITIVE_INFINITY : time + STEP;
    }

    @Override
    protected double maxStep() {
        capped = !isStill();
        return capped ? STEP : Double.POSITIVE_INFINITY;
    }

    /** How hard it sounds: about 0 (silent) to 1. */
    public double loudness() {
        return pitch > 0 ? Math.min(1, loud) : 0;
    }

    /** The note it sounds, Hz, or 0 when silent. A 12 V buzzer at 12 V sounds near 470 Hz. */
    public double pitch() {
        return pitch;
    }
}
