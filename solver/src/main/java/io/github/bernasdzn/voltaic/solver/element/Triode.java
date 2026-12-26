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

import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;
import io.github.bernasdzn.voltaic.solver.rf.Characteristic;

/**
 * A triode by Norman Koren's published model (1996): with Vp, Vg the plate and grid
 * voltages from the cathode,
 * <pre>
 *   E1 = Vp/Kp ln(1 + exp(Kp (1/mu + Vg / sqrt(Kvb + Vp^2))))
 *   Ip = 2 E1^Ex / Kg1   (E1 &gt; 0)
 * </pre>
 * which follows real plate curves closely, from cutoff to a positive grid. Terminals:
 * anode, grid, cathode, heater, heater. The plate current scales with the cathode's
 * {@linkplain #emission() emission}; a grid driven positive draws current.
 */
public class Triode extends VacuumTube {
    private final double mu;
    private final double ex;
    private final double kg1;
    private final double kp;
    private final double kvb;
    private double lastVp;
    private double lastVg;
    private double lastGp = LEAK;
    private double ip;
    private double ig;

    public Triode(int anode, int grid, int cathode, int heaterA, int heaterB, double mu, double ex, double kg1,
                  double kp, double kvb, double heaterVolts, double heaterAmps) {
        super(heaterVolts, heaterAmps, anode, grid, cathode, heaterA, heaterB);
        if (!(mu > 0) || !(ex > 1) || !(kg1 > 0) || !(kp > 0) || !(kvb > 0)) {
            throw new IllegalArgumentException("bad triode model");
        }
        this.mu = mu;
        this.ex = ex;
        this.kg1 = kg1;
        this.kp = kp;
        this.kvb = kvb;
    }

    /** A medium-mu double-triode section (about a 12AU7) with amplification factor {@code mu}, heater 6.3 V 0.3 A. */
    public static Triode smallSignal(int anode, int grid, int cathode, int heaterA, int heaterB, double mu) {
        return new Triode(anode, grid, cathode, heaterA, heaterB, mu, 1.3, 1180, 84, 300, 6.3, 0.3);
    }

    @Override
    protected void stampElectrodes(Stamper s, Iteration it, double emission) {
        int a = node(0), g = node(1), k = node(2);
        double vp = volts(0) - volts(2);
        double vg = volts(1) - volts(2);
        if (Math.abs(vp - lastVp) > 1e-3 || Math.abs(vg - lastVg) > 1e-3) {
            it.notConverged();
        }
        lastVp = vp;
        lastVg = vg;
        double[] r = koren(vp, vg, mu, ex, kg1, kp, kvb);
        double i = emission * r[0], gp = emission * r[1], gm = emission * r[2];
        double gpTotal = gp + LEAK;
        if (Iteration.movedFar(lastGp, gpTotal + gm)) {
            it.jacobianMoved();
        }
        lastGp = gpTotal + gm;
        Linear.vccs(s, a, k, a, k, gpTotal);
        Linear.vccs(s, a, k, g, k, gm);
        i += LEAK * vp;
        s.stampCurrentSource(a, k, i - gpTotal * vp - gm * vg);
        ip = i;
        ig = stampGrid(s, 1, 2, emission);
    }

    /**
     * Koren's triode law: {current, d/dVp, d/dVg} for plate voltage {@code vp} and grid
     * voltage {@code vg} from the cathode.
     */
    static double[] koren(double vp, double vg, double mu, double ex, double kg1, double kp, double kvb) {
        double[] out = new double[3];
        koren(vp, vg, mu, ex, kg1, kp, kvb, out);
        return out;
    }

    /** {@link #koren} into {@code out}, allocating nothing (the sampled law's inner loop). */
    static void koren(double vp, double vg, double mu, double ex, double kg1, double kp, double kvb, double[] out) {
        out[0] = out[1] = out[2] = 0;
        if (!(vp > 0)) {
            return;
        }
        double root = Math.sqrt(kvb + vp * vp);
        double u = kp * (1 / mu + vg / root);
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
        double e1 = vp / kp * l;
        if (!(e1 > 0)) {
            return;
        }
        double pow = Math.pow(e1, ex - 1);
        double dIdE = 2 * ex * pow / kg1;
        out[0] = 2 * pow * e1 / kg1;
        out[1] = dIdE * (l / kp - sig * vg * vp * vp / (root * root * root));
        out[2] = dIdE * vp * sig / root;
    }

    @Override
    public Characteristic electrodeLaw() {
        return new Characteristic() {
            @Override
            public int terminals() {
                return 3;
            }

            @Override
            public int gate() {
                return 1;
            }

            private final double[] r = new double[3], grid = new double[2];

            @Override
            public void evaluate(double[] v, double[] i, double[] g) {
                double em = emission();
                double vp = v[0] - v[2], vg = v[1] - v[2];
                koren(vp, vg, mu, ex, kg1, kp, kvb, r);
                double ia = em * r[0] + LEAK * vp, gp = em * r[1] + LEAK, gm = em * r[2];
                gridLaw(vg, em, grid);
                i[0] = ia;
                i[1] = grid[0];
                i[2] = -ia - grid[0];
                g[0] = gp;
                g[1] = gm;
                g[2] = -gp - gm;
                g[3] = 0;
                g[4] = grid[1];
                g[5] = -grid[1];
                g[6] = -gp;
                g[7] = -gm - grid[1];
                g[8] = gp + gm + grid[1];
            }
        };
    }

    /** Plate current, anode to cathode. */
    @Override
    public double current() {
        return sampler() != null ? sampler().meanCurrent(0) : ip;
    }

    public double gridCurrent() {
        return sampler() != null ? sampler().meanCurrent(1) : ig;
    }

    @Override
    public double voltageDiff() {
        return volts(0) - volts(2);
    }

    @Override
    public double electrodePower() {
        if (sampler() != null) {
            return sampler().power();
        }
        return ip * (volts(0) - volts(2)) + ig * (volts(1) - volts(2));
    }

    @Override
    public double power() {
        return electrodePower();
    }
}
