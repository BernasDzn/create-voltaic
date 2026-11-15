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

/**
 * An electronic load: a regulated power sink that draws what it is set to, in one of three
 * modes, either polarity (so it works on AC too).
 *
 * <ul>
 *   <li>{@link Mode#RESISTANCE}: a plain resistor.</li>
 *   <li>{@link Mode#CURRENT}: the set current, I&nbsp;tanh(V&nbsp;/&nbsp;{@value #KNEE_VOLTS}&nbsp;V):
 *       the pass transistors need about a volt of headroom, so below that it draws less,
 *       smoothly down to nothing at 0 V.</li>
 *   <li>{@link Mode#POWER}: a conductance P&nbsp;/&nbsp;V<sup>2</sup>, with V<sup>2</sup>
 *       averaged over {@value #POWER_LOOP_SECONDS}&nbsp;s by its regulation loop (a mean
 *       square, so on AC it holds the true mean power), and never below
 *       {@value #MIN_VOLTS}&nbsp;V. Like a real constant-power load it can pull a weak supply
 *       down until it collapses.</li>
 * </ul>
 *
 * <p>Terminal 0 is positive, 1 negative; {@link #current()} is what it draws, from + to &minus;.
 */
public class ElectronicLoad extends Element {
    public enum Mode {
        RESISTANCE, CURRENT, POWER
    }

    public static final double KNEE_VOLTS = 0.25;
    public static final double MIN_VOLTS = 1;
    public static final double POWER_LOOP_SECONDS = 0.02;
    public static final double LEAK = 1e-9;

    private Mode mode;
    private double resistance;
    private double setCurrent;
    private double setPower;
    private boolean enabled = true;
    private double meanSquare = Double.NaN;
    private double powerG;
    private double firstSquare = -1;
    private double lastG = LEAK;
    private double current;

    public ElectronicLoad(int positive, int negative, Mode mode, double resistance, double current, double power) {
        super(positive, negative);
        this.mode = mode;
        setResistance(resistance);
        this.setCurrent = Math.abs(current);
        this.setPower = Math.abs(power);
    }

    public Mode mode() {
        return mode;
    }

    public void setMode(Mode mode) {
        this.mode = mode;
    }

    public void setResistance(double r) {
        if (!(r > 0) || Double.isInfinite(r)) {
            throw new IllegalArgumentException("bad resistance " + r);
        }
        this.resistance = r;
    }

    public void setCurrent(double i) {
        this.setCurrent = Math.abs(i);
    }

    public void setPower(double p) {
        this.setPower = Math.abs(p);
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    @Override
    public boolean isNonLinear() {
        return true;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        double v = volts(0) - volts(1);
        double g;
        double i;
        if (!enabled) {
            g = LEAK;
            i = LEAK * v;
        } else {
            switch (mode) {
                case RESISTANCE -> {
                    g = 1 / resistance + LEAK;
                    i = g * v;
                }
                case CURRENT -> {
                    double x = v / KNEE_VOLTS;
                    double th = Math.tanh(x);
                    i = setCurrent * th + LEAK * v;
                    g = setCurrent / KNEE_VOLTS * (1 - th * th) + LEAK;
                }
                default -> {
                    double ms = meanSquare;
                    if (Double.isNaN(ms)) {
                        // the loop's first step: regulate on the voltage being solved for
                        ms = v * v;
                        if (Math.abs(ms - firstSquare) > 1e-3 * Math.max(1, ms)) {
                            it.notConverged();
                        }
                        firstSquare = ms;
                    }
                    powerG = setPower / Math.max(ms, MIN_VOLTS * MIN_VOLTS);
                    g = powerG + LEAK;
                    i = g * v;
                }
            }
        }
        if (Iteration.movedFar(lastG, g)) {
            it.jacobianMoved();
        }
        lastG = g;
        s.stampConductance(node(0), node(1), g);
        s.stampCurrentSource(node(0), node(1), i - g * v);
        current = i;
    }

    @Override
    protected void stepFinished(double dt) {
        if (mode == Mode.POWER && enabled) {
            double v = volts(0) - volts(1);
            if (Double.isNaN(meanSquare)) {
                meanSquare = v * v;
                return;
            }
            double a = 1 - Math.exp(-dt / POWER_LOOP_SECONDS);
            meanSquare += (v * v - meanSquare) * a;
        }
    }

    @Override
    public double current() {
        return current;
    }
}
