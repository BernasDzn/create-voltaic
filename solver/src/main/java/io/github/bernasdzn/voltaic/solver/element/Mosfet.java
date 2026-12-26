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

/**
 * Enhancement-mode MOSFET, square-law (Shichman&ndash;Hodges, SPICE level 1) model.
 * Terminals: gate, drain, source. Drain and source are interchangeable, as on a
 * real symmetric device: current flows from whichever is higher (lower, for
 * P-channel).
 *
 * <p>With {@code v = |Vgs| - Vth} the overdrive: no current below threshold; in the
 * triode region {@code I = beta (v Vds - Vds^2/2)(1 + lambda Vds)}; in saturation
 * {@code I = beta/2 v^2 (1 + lambda Vds)}. Newton steps of Vgs and Vds are limited
 * as SPICE3 limits them, so a switching gate can't throw the operating point far
 * past the threshold.
 *
 * <p>The model has no capacitance of its own: gate and junction capacitances are
 * separate {@link Capacitor}s, which set how fast a gate switches.
 */
public class Mosfet extends Element {
    /** Leakage conductance drain to source when off, which keeps nodes behind an off switch defined. */
    public static final double OFF_CONDUCTANCE = 1e-9;
    private static final double TOLERANCE = 1e-3;

    private final boolean pChannel;
    private final double threshold;
    private final double beta;
    private final double lambda;
    private double lastVgs;
    private double lastVds;
    // the limiting state as the last finished step left it, put back when a step is abandoned
    private double goodVgs;
    private double goodVds;
    private boolean rolledBack;
    /** Where the stamps in use were made, the current there and its slopes, in the device's sense. */
    private double atVgs, atVds, at, atGm, atGds;
    private double current;

    /**
     * @param threshold Vth in volts (positive for both kinds; negative for a depletion device,
     *                  one that conducts with its gate at its source: a junction FET)
     * @param beta      transconductance parameter in A/V&sup2; (mu Cox W/L)
     * @param lambda    channel-length modulation in 1/V (0 for none)
     */
    public Mosfet(int gate, int drain, int source, boolean pChannel, double threshold, double beta, double lambda) {
        super(gate, drain, source);
        if (Double.isNaN(threshold) || !(beta > 0) || lambda < 0) {
            throw new IllegalArgumentException("bad MOSFET model");
        }
        this.pChannel = pChannel;
        this.threshold = threshold;
        this.beta = beta;
        this.lambda = lambda;
    }

    public static Mosfet nChannel(int gate, int drain, int source, double threshold, double beta) {
        return new Mosfet(gate, drain, source, false, threshold, beta, 0.01);
    }

    public static Mosfet pChannel(int gate, int drain, int source, double threshold, double beta) {
        return new Mosfet(gate, drain, source, true, threshold, beta, 0.01);
    }

    /**
     * The channel of a junction FET that carries {@code idss} with its gate at its source and
     * is pinched off {@code pinchOff} volts beyond (the gate's junctions are diodes of their own).
     */
    public static Mosfet junction(int gate, int drain, int source, boolean pChannel, double pinchOff, double idss) {
        return new Mosfet(gate, drain, source, pChannel, -pinchOff, 2 * idss / (pinchOff * pinchOff), 0.01);
    }

    public boolean isPChannel() {
        return pChannel;
    }

    /** Vth in volts, positive for an enhancement device of either kind. */
    public double threshold() {
        return threshold;
    }

    /** Transconductance parameter, A/V&sup2;. */
    public double beta() {
        return beta;
    }

    /** Channel-length modulation, 1/V. */
    public double lambda() {
        return lambda;
    }

    /** Takes the voltages now at its terminals for its operating point, rather than the last it solved for itself. */
    public void takeAsIs() {
        double polarity = pChannel ? -1 : 1;
        lastVgs = goodVgs = polarity * (volts(0) - volts(2));
        lastVds = goodVds = polarity * (volts(1) - volts(2));
        rolledBack = true;
    }

    @Override
    public boolean isNonLinear() {
        return true;
    }

    @Override
    protected boolean bypassable() {
        return true;
    }

    /** Relative error of the current along the lines last stamped at which the transistor is evaluated again. */
    private static final double HOLD = 1e-5;
    /** The same as a voltage across its channel, V, and a current, A: what is no error to anyone. */
    private static final double HOLD_VOLTS = 1e-6, HOLD_AMPS = 1e-12;

    @Override
    protected boolean stillLinear() {
        double polarity = pChannel ? -1 : 1;
        double vgs = polarity * (volts(0) - volts(2));
        double vds = polarity * (volts(1) - volts(2));
        double over = Math.max(vgs, vgs - vds) - threshold;
        double overAt = Math.max(atVgs, atVgs - atVds) - threshold;
        if (over <= 0 && overAt <= 0) {
            return true; // off before, off now: only the leak, which is a straight line
        }
        double dg = Math.abs(vgs - atVgs), dd = Math.abs(vds - atVds);
        double error;
        if (vds >= over && atVds >= overAt) {
            // saturated: a parabola of the gate's voltage, all but straight in the drain's
            error = beta * dg * (dg * (1 + lambda * vds) + lambda * Math.max(over, overAt) * dd);
        } else {
            error = beta * (dg + dd) * (dg + dd) * (1 + lambda * Math.abs(vds));
        }
        return error <= HOLD * at + HOLD_VOLTS * atGds + HOLD_AMPS;
    }

    @Override
    protected void calculateCurrent() {
        double polarity = pChannel ? -1 : 1;
        double dg = polarity * (volts(0) - volts(2)) - atVgs, dd = polarity * (volts(1) - volts(2)) - atVds;
        current = polarity * (atVds < 0 ? -(at + atGm * (dg - dd) - atGds * dd) : at + atGm * dg + atGds * dd);
    }

    @Override
    protected boolean stampsStep() {
        return false;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        double polarity = pChannel ? -1 : 1;
        // voltages in the device's own sense (positive when it conducts), drain-referenced as wired
        double vgs = polarity * (volts(0) - volts(2));
        double vds = polarity * (volts(1) - volts(2));
        if (rolledBack || Math.abs(vgs - lastVgs) > TOLERANCE || Math.abs(vds - lastVds) > TOLERANCE) {
            rolledBack = false;
            it.jacobianMoved(); // its gm and gds move with both; refactor rather than guess
        }
        // SPICE-style limiting, in whichever direction the device conducted last time:
        // the gate drive may not leap across the threshold, nor Vds run away
        double vgd = vgs - vds;
        if (lastVds >= 0) {
            vgs = fetlim(vgs, lastVgs, threshold);
            vds = limvds(vgs - vgd, lastVds);
        } else {
            vgd = fetlim(vgd, lastVgs - lastVds, threshold);
            vds = -limvds(-(vgs - vgd), -lastVds);
            vgs = vgd + vds;
        }
        lastVgs = vgs;
        lastVds = vds;

        // operate on the higher terminal as the drain
        boolean swapped = vds < 0;
        int d = swapped ? node(2) : node(1);
        int src = swapped ? node(1) : node(2);
        double vgsEff = swapped ? vgs - vds : vgs;
        double vdsEff = Math.abs(vds);

        double ids;
        double gm;
        double gds;
        double over = vgsEff - threshold;
        if (over <= 0) {
            ids = 0;
            gm = 0;
            gds = 0;
        } else if (vdsEff < over) {
            double clm = 1 + lambda * vdsEff;
            double core = over * vdsEff - vdsEff * vdsEff / 2;
            ids = beta * core * clm;
            gm = beta * vdsEff * clm;
            gds = beta * ((over - vdsEff) * clm + core * lambda);
        } else {
            double clm = 1 + lambda * vdsEff;
            ids = beta / 2 * over * over * clm;
            gm = beta * over * clm;
            gds = beta / 2 * over * over * lambda;
        }
        gds += OFF_CONDUCTANCE;
        ids += OFF_CONDUCTANCE * vdsEff;

        // linearized: current from d to src = ids + gm (Vg - Vsrc - vgsEff) + gds (Vd - Vsrc - vdsEff),
        // in the device's sense; the polarity flips both the voltages and the current, so the
        // conductances stamp the same way for both kinds
        // stamped at the wired drain and source in the same order whichever acts as the drain:
        // a transistor that is on and idle sits at Vds = 0 and changes sides with every
        // rounding, and a changed order sends each stamp to the matrix's hash table (a fifth
        // of a logic board's clock-edge time) instead of the slot it used last time
        int g = node(0);
        int n1 = node(1), n2 = node(2);
        double by1 = swapped ? gds + gm : gds, by2 = swapped ? -gds : -gds - gm, byGate = swapped ? -gm : gm;
        s.stampMatrix(n1, n1, by1);
        s.stampMatrix(n1, n2, by2);
        s.stampMatrix(n1, g, byGate);
        s.stampMatrix(n2, n1, -by1);
        s.stampMatrix(n2, n2, -by2);
        s.stampMatrix(n2, g, -byGate);
        double ieq = polarity * (ids - gm * vgsEff - gds * vdsEff);
        s.stampCurrentSource(d, src, ieq);
        current = (swapped ? -1 : 1) * polarity * ids;
        atVgs = vgs;
        atVds = vds;
        at = ids;
        atGm = gm;
        atGds = gds;
    }

    @Override
    protected void stepFinished(double dt) {
        goodVgs = lastVgs;
        goodVds = lastVds;
    }

    /**
     * A rejected step's last Newton iterate may have had a latch on the wrong side; limiting the
     * retry against it would pull the operating point there, and flip the latch for real.
     */
    @Override
    protected void rollback() {
        lastVgs = goodVgs;
        lastVds = goodVds;
        rolledBack = true; // the factored matrix holds the abandoned iterate's gm and gds
    }

    /** The square law as a {@link Characteristic} (gate, drain, source), for a circuit with a carrier band. */
    public Characteristic law() {
        return new Characteristic() {
            @Override
            public boolean shut(double[] b, double[] i, double[] q) {
                double pol = pChannel ? -1 : 1;
                return pol * (b[0] - b[2]) - threshold + Characteristic.swing(i, q, 0, 2) < 0
                    && pol * (b[0] - b[1]) - threshold + Characteristic.swing(i, q, 0, 1) < 0;
            }

            /** Its curves are squares, and nearly so with the drain's volts: only going from one to the other bends them. */
            @Override
            public int points(double[] b, double[] i, double[] q) {
                double pol = pChannel ? -1 : 1;
                double gs = Characteristic.swing(i, q, 0, 2), gd = Characteristic.swing(i, q, 0, 1),
                    ds = Characteristic.swing(i, q, 1, 2);
                double overS = pol * (b[0] - b[2]) - threshold, overD = pol * (b[0] - b[1]) - threshold;
                if (overS + gs < 0 && overD + gd < 0) {
                    return 4;
                }
                // at each end there is a channel over the whole cycle, or there is none
                boolean oneCurve = Math.abs(overS) > gs && Math.abs(overD) > gd;
                return Math.min(oneCurve ? 8 : 32, Characteristic.forSwing(Math.max(gs, Math.max(gd, ds))));
            }

            @Override
            public int terminals() {
                return 3;
            }

            @Override
            public void evaluate(double[] v, double[] i, double[] g) {
                double pol = pChannel ? -1 : 1;
                double vgs = pol * (v[0] - v[2]);
                double vds = pol * (v[1] - v[2]);
                boolean sw = vds < 0;
                int dd = sw ? 2 : 1, ss = sw ? 1 : 2;
                double vgsE = sw ? vgs - vds : vgs;
                double vdsE = Math.abs(vds);
                double ids, gm, gds;
                double over = vgsE - threshold;
                if (over <= 0) {
                    ids = 0;
                    gm = 0;
                    gds = 0;
                } else if (vdsE < over) {
                    double clm = 1 + lambda * vdsE;
                    double core = over * vdsE - vdsE * vdsE / 2;
                    ids = beta * core * clm;
                    gm = beta * vdsE * clm;
                    gds = beta * ((over - vdsE) * clm + core * lambda);
                } else {
                    double clm = 1 + lambda * vdsE;
                    ids = beta / 2 * over * over * clm;
                    gm = beta * over * clm;
                    gds = beta / 2 * over * over * lambda;
                }
                gds += OFF_CONDUCTANCE;
                ids += OFF_CONDUCTANCE * vdsE;
                java.util.Arrays.fill(g, 0);
                i[0] = 0;
                i[dd] = pol * ids;
                i[ss] = -pol * ids;
                g[dd * 3 + dd] = gds;
                g[dd * 3 + ss] = -gds - gm;
                g[dd * 3] = gm;
                g[ss * 3 + dd] = -gds;
                g[ss * 3 + ss] = gds + gm;
                g[ss * 3] = -gm;
            }
        };
    }

    /** SPICE3's FET gate-voltage limiting: small steps near the threshold, larger far from it. */
    static double fetlim(double vnew, double vold, double vto) {
        double vtsthi = Math.abs(2 * (vold - vto)) + 2;
        double vtstlo = vtsthi / 2 + 2;
        double vtox = vto + 3.5;
        double delv = vnew - vold;
        if (vold >= vto) {
            if (vold >= vtox) {
                if (delv <= 0) {
                    if (vnew >= vtox) {
                        if (-delv > vtstlo) {
                            vnew = vold - vtstlo;
                        }
                    } else {
                        vnew = Math.max(vnew, vto + 2);
                    }
                } else if (delv >= vtsthi) {
                    vnew = vold + vtsthi;
                }
            } else if (delv <= 0) {
                vnew = Math.max(vnew, vto - 0.5);
            } else {
                vnew = Math.min(vnew, vto + 4);
            }
        } else if (delv <= 0) {
            if (-delv > vtsthi) {
                vnew = vold - vtsthi;
            }
        } else {
            double vtemp = vto + 0.5;
            if (vnew <= vtemp) {
                if (delv > vtstlo) {
                    vnew = vold + vtstlo;
                }
            } else {
                vnew = vtemp;
            }
        }
        return vnew;
    }

    /** SPICE3's drain-source voltage limiting. */
    static double limvds(double vnew, double vold) {
        if (vold >= 3.5) {
            if (vnew > vold) {
                vnew = Math.min(vnew, 3 * vold + 2);
            } else if (vnew < 3.5) {
                vnew = Math.max(vnew, 2);
            }
        } else if (vnew > vold) {
            vnew = Math.min(vnew, 4);
        } else {
            vnew = Math.max(vnew, -0.5);
        }
        return vnew;
    }

    /** Current into the drain terminal, out of the source. */
    @Override
    public double current() {
        return current;
    }

    @Override
    public double voltageDiff() {
        return volts(1) - volts(2);
    }
}
