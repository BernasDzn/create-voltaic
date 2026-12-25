/*
 * Create: Voltaic - realistic electricity for Create
 * Copyright (C) 2026 BernasDzn and contributors
 *
 * Portions derived from CircuitJS1, Copyright (C) Paul Falstad and Iain Sharp,
 * https://github.com/sharpie7/circuitjs1, licensed GPL-2.0-or-later.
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

/**
 * Many light-emitting diodes side by side, each in series with a resistor of its own: a screen's pixels. All of one make
 * stand at the same volts, so the current of one of them is found and counted as often as there are.
 */
public final class LedBank extends Element {
    /** Of one LED: its saturation current with the knee of an LED (n = 2), and the resistor in series, ohms. */
    private final double[] leakage, ohms;
    /** How many of each make are lit. */
    private final int[] count;
    /** Amps through one of each at the volts last looked at, and how much more a volt more makes. */
    private final double[] amps, siemens;
    private static final double KNEE = 2 * Diode.VT;
    private double at = Double.NaN;
    /** So far, volts, its curve is as good as straight: a hundred-thousandth of the current is all it is off by. */
    private static final double STRAIGHT = 1e-3;
    /** How far it has gone along a straight line since it was last worked out. */
    private double drift;
    private boolean changed;

    /**
     * @param drop    what one of each make drops at {@code current}, volts
     * @param current amps the resistor is chosen for
     * @param supply  volts the resistor is chosen for
     */
    public LedBank(int plus, int minus, double[] drop, double[] current, double supply) {
        super(plus, minus);
        int n = drop.length;
        leakage = new double[n];
        ohms = new double[n];
        count = new int[n];
        amps = new double[n];
        siemens = new double[n];
        for (int k = 0; k < n; k++) {
            leakage[k] = current[k] / (Math.exp(drop[k] / KNEE) - 1);
            ohms[k] = (supply - drop[k]) / current[k];
        }
    }

    /** How many of make {@code k} are lit from now on. */
    public void light(int k, int many) {
        if (count[k] != many) {
            count[k] = many;
            changed = true;
        }
    }

    /** Amps through one LED of make {@code k} now, if it is lit. */
    public double each(int k) {
        look(voltageDiff());
        return amps[k];
    }

    private void look(double volts) {
        if (volts == at) {
            return;
        }
        if (Math.abs(volts - at) < STRAIGHT && at > KNEE) {
            for (int k = 0; k < amps.length; k++) {
                amps[k] += siemens[k] * (volts - at);
            }
            drift += Math.abs(volts - at);
            at = volts;
            if (drift < STRAIGHT) {
                return;
            }
        }
        drift = 0;
        for (int k = 0; k < amps.length; k++) {
            // volts = KNEE ln(1 + i / leakage) + i ohms, by Newton's method from the side it can't overshoot
            double i = Math.max(0, volts / ohms[k]);
            if (volts > 0) {
                i = Math.min(i, leakage[k] * Math.expm1(Math.min(volts / KNEE, 600)));
                for (int round = 0; round < 60; round++) {
                    double f = KNEE * Math.log1p(i / leakage[k]) + i * ohms[k] - volts;
                    double step = f / (KNEE / (leakage[k] + i) + ohms[k]);
                    double next = Math.max(i - step, i * 1e-3);
                    boolean there = Math.abs(next - i) <= 1e-9 * i;
                    i = next;
                    if (there) {
                        break;
                    }
                }
            }
            amps[k] = i;
            siemens[k] = 1 / (KNEE / (leakage[k] + i) + ohms[k]);
        }
        at = volts;
    }

    @Override
    public boolean isNonLinear() {
        return true;
    }

    @Override
    protected boolean stampsStep() {
        return false;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        double volts = volts(0) - volts(1);
        if (changed || !(Math.abs(volts - at) <= 0.01)) {
            it.notConverged();
            it.jacobianMoved();
        }
        changed = false;
        look(volts);
        double i = 0, g = 1e-12;
        for (int k = 0; k < amps.length; k++) {
            i += count[k] * amps[k];
            g += count[k] * siemens[k];
        }
        s.stampConductance(node(0), node(1), g);
        s.stampCurrentSource(node(0), node(1), i - g * volts);
    }

    @Override
    public double current() {
        look(voltageDiff());
        double i = 0;
        for (int k = 0; k < amps.length; k++) {
            i += count[k] * amps[k];
        }
        return i;
    }
}
