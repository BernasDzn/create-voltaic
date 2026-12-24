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
 * Junction diode (Shockley equation, optional Zener breakdown) with SPICE-style
 * voltage limiting. Ported from CircuitJS1's {@code Diode} and {@code DiodeModel}.
 */
public class Diode extends Element {
    /** Thermal voltage at about 27&deg;C. */
    public static final double VT = 0.025865;
    private static final double VZ_COEF = 1 / VT;

    private final double leakage;     // saturation current Is
    private final double zvoltage;    // breakdown voltage, 0 = none
    private final double vscale;      // n * Vt
    private final double vdcoef;      // 1 / vscale
    private final double vcrit;
    private final double vzcrit;
    private final double zoffset;
    private double lastvoltdiff;
    private double lastGeq; // conductance stamped last iteration
    /** Between these the junction carries nothing to speak of, wherever it moves. */
    private final double idleBelow, idleAbove;
    private static final double IDLE_AMPS = 1e-13;
    /** How far a conducting junction may move, in volts, before it is evaluated again: 0.01 % of its current. */
    private static final double HOLD = 3e-4;

    /**
     * @param saturationCurrent    Is, in amps (1e-14 for a small-signal silicon diode)
     * @param emissionCoefficient  n (1 to 2)
     * @param breakdownVoltage     Zener voltage in volts, or 0 for none
     */
    public Diode(int anode, int cathode, double saturationCurrent, double emissionCoefficient,
                 double breakdownVoltage) {
        super(anode, cathode);
        if (!(saturationCurrent > 0) || !(emissionCoefficient > 0) || breakdownVoltage < 0) {
            throw new IllegalArgumentException("bad diode model");
        }
        this.leakage = saturationCurrent;
        this.zvoltage = breakdownVoltage;
        this.vscale = emissionCoefficient * VT;
        this.vdcoef = 1 / vscale;
        this.vcrit = vscale * Math.log(vscale / (Math.sqrt(2) * leakage));
        this.vzcrit = VT * Math.log(VT / (Math.sqrt(2) * leakage));
        if (zvoltage == 0) {
            this.zoffset = 0;
        } else {
            double i = -.005;
            this.zoffset = zvoltage - Math.log(-(1 + i / leakage)) / VZ_COEF;
        }
        this.idleBelow = Math.max(vscale * Math.log(IDLE_AMPS / leakage), -10 * vscale);
        this.idleAbove = zvoltage == 0 ? Double.NEGATIVE_INFINITY : -zoffset - VT * Math.log(IDLE_AMPS / leakage);
    }

    /** Silicon rectifier diode, about 0.7 V at 1 A. */
    public static Diode rectifier(int anode, int cathode) {
        return withForwardDrop(anode, cathode, 0.7, 1.0, 0);
    }

    /**
     * Builds a diode that drops {@code forwardDrop} volts at {@code atCurrent} amps,
     * as CircuitJS1's {@code DiodeModel.getModelWithVoltageDrop} does at 1&nbsp;A.
     */
    public static Diode withForwardDrop(int anode, int cathode, double forwardDrop, double atCurrent,
                                        double breakdownVoltage) {
        double n = 1;
        double is = atCurrent / (Math.exp(forwardDrop / (n * VT)) - 1);
        return new Diode(anode, cathode, is, n, breakdownVoltage);
    }

    @Override
    public boolean isNonLinear() {
        return true;
    }

    @Override
    protected boolean bypassable() {
        return true;
    }

    @Override
    protected boolean stillLinear() {
        double v = volts(0) - volts(1);
        return Math.abs(v - lastvoltdiff) <= HOLD
            || v < idleBelow && lastvoltdiff < idleBelow && v > idleAbove && lastvoltdiff > idleAbove;
    }

    private double limitStep(double vnew, double vold, Iteration it) {
        double arg;
        if (vnew > vcrit && Math.abs(vnew - vold) > (vscale + vscale)) {
            if (vold > 0) {
                arg = 1 + (vnew - vold) / vscale;
                vnew = arg > 0 ? vold + vscale * Math.log(arg) : vcrit;
            } else {
                vnew = vscale * Math.log(vnew / vscale);
            }
            it.notConverged();
        } else if (vnew < 0 && zoffset != 0) {
            // for Zener breakdown, use the same logic but translate the values
            vnew = -vnew - zoffset;
            vold = -vold - zoffset;
            if (vnew > vzcrit && Math.abs(vnew - vold) > (VT + VT)) {
                if (vold > 0) {
                    arg = 1 + (vnew - vold) / VT;
                    vnew = arg > 0 ? vold + VT * Math.log(arg) : vzcrit;
                } else {
                    vnew = VT * Math.log(vnew / VT);
                }
                it.notConverged();
            }
            vnew = -(vnew + zoffset);
        }
        return vnew;
    }

    @Override
    protected boolean stampsStep() {
        return false;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        double voltdiff = volts(0) - volts(1);
        if (Math.abs(voltdiff - lastvoltdiff) > .01) {
            it.notConverged();
        }
        voltdiff = limitStep(voltdiff, lastvoltdiff, it);
        lastvoltdiff = voltdiff;

        // gmin ramps up when convergence is hard, as in CircuitJS1
        double gmin = leakage * 0.01;
        if (it.index() > 100) {
            gmin = Math.min(.1, Math.exp(-9 * Math.log(10) * (1 - it.index() / 3000.)));
        }

        double geq;
        double nc;
        if (voltdiff >= 0 || zvoltage == 0) {
            double eval = Math.exp(voltdiff * vdcoef);
            geq = vdcoef * leakage * eval + gmin;
            nc = (eval - 1) * leakage - geq * voltdiff;
        } else {
            // I(Vd) = Is * (exp[Vd*C] - exp[(-Vd-Vz)*Cz] - 1)
            geq = leakage * (vdcoef * Math.exp(voltdiff * vdcoef)
                + VZ_COEF * Math.exp((-voltdiff - zoffset) * VZ_COEF)) + gmin;
            nc = leakage * (Math.exp(voltdiff * vdcoef)
                - Math.exp((-voltdiff - zoffset) * VZ_COEF) - 1) + geq * (-voltdiff);
        }
        if (Iteration.movedFar(lastGeq, geq)) {
            it.jacobianMoved();
        }
        lastGeq = geq;
        s.stampConductance(node(0), node(1), geq);
        s.stampCurrentSource(node(0), node(1), nc);
    }

    @Override
    public double current() {
        double voltdiff = voltageDiff();
        if (voltdiff >= 0 || zvoltage == 0) {
            return leakage * (Math.exp(voltdiff * vdcoef) - 1);
        }
        return leakage * (Math.exp(voltdiff * vdcoef) - Math.exp((-voltdiff - zoffset) * VZ_COEF) - 1);
    }
}
