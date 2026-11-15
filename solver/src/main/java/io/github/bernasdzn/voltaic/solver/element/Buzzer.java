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
    /** Longest step while it sounds: twenty to a cycle of its resonance. */
    private static final double STEP = 1 / (RESONANCE * 20);

    private final Inductor coil;
    private final double ratedCurrent;
    private double x;
    private double v;
    private double loud;
    private double pitch;
    private double sinceOpen = Double.POSITIVE_INFINITY;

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
        double w = 2 * Math.PI * RESONANCE;
        double i = coil.current() / ratedCurrent;
        double drive = i * i;
        int n = Math.max(1, (int) Math.ceil(dt / (STEP / 4)));
        double h = dt / n;
        for (int k = 0; k < n; k++) {
            // semi-implicit Euler: stable for a lightly damped oscillator at this step
            v += h * (w * w * (drive - x) - 2 * DAMPING * w * v);
            x += h * v;
        }
        sinceOpen += dt;
        if (isClosed() && x > OPEN_AT) {
            if (sinceOpen < 0.05) {
                double f = 1 / sinceOpen;
                pitch = pitch == 0 ? f : pitch + (f - pitch) * 0.2;
            }
            sinceOpen = 0;
            setClosed(false);
        } else if (!isClosed() && x < CLOSE_AT) {
            setClosed(true);
        }
        if (sinceOpen > 0.05) {
            pitch = 0; // no longer buzzing
        }
        // how loud: the diaphragm's swing, smoothed over a few cycles
        double swing = Math.min(1.5, Math.abs(v) / w);
        loud += (swing - loud) * Math.min(1, dt / 0.02);
    }

    @Override
    protected double nextBreakpoint(double time) {
        boolean still = Math.abs(x) < 1e-4 && Math.abs(v) < 1e-2 && Math.abs(coil.current()) < 1e-3 * ratedCurrent;
        return still ? Double.POSITIVE_INFINITY : time + STEP;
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
