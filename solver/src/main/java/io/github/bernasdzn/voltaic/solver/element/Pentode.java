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
 * A power pentode by Norman Koren's published model: with Vp, Vg2, Vg1 the plate,
 * screen and control grid voltages from the cathode,
 * <pre>
 *   E1  = Vg2/Kp ln(1 + exp(Kp (1/mu + Vg1/Vg2)))
 *   Ip  = 2 E1^Ex / Kg1 atan(Vp / Kvb)
 *   Ig2 = (Vg1 + Vg2/mu)^Ex / Kg2
 * </pre>
 * so the plate current hardly depends on the plate voltage once past the knee: the
 * screen sets it. Terminals: anode, screen, control grid, cathode, heater, heater.
 */
public class Pentode extends VacuumTube {
    private final double mu;
    private final double ex;
    private final double kg1;
    private final double kg2;
    private final double kp;
    private final double kvb;
    private double last1;
    private double last2;
    private double last3;
    private double lastG = LEAK;
    private double ip;
    private double is;
    private double ig;

    public Pentode(int anode, int screen, int grid, int cathode, int heaterA, int heaterB, double mu, double ex,
                   double kg1, double kg2, double kp, double kvb, double heaterVolts, double heaterAmps) {
        super(heaterVolts, heaterAmps, anode, screen, grid, cathode, heaterA, heaterB);
        if (!(mu > 0) || !(ex > 1) || !(kg1 > 0) || !(kg2 > 0) || !(kp > 0) || !(kvb > 0)) {
            throw new IllegalArgumentException("bad pentode model");
        }
        this.mu = mu;
        this.ex = ex;
        this.kg1 = kg1;
        this.kg2 = kg2;
        this.kp = kp;
        this.kvb = kvb;
    }

    /** A power pentode (curves of an EL34, a 6.3 V 0.76 A heater) with screen amplification factor {@code mu}. */
    public static Pentode power(int anode, int screen, int grid, int cathode, int heaterA, int heaterB, double mu) {
        return new Pentode(anode, screen, grid, cathode, heaterA, heaterB, mu, 1.35, 650, 4200, 60, 24, 6.3, 0.76);
    }

    @Override
    protected void stampElectrodes(Stamper s, Iteration it, double emission) {
        int a = node(0), g2 = node(1), g1 = node(2), k = node(3);
        double vp = volts(0) - volts(3);
        double vs = volts(1) - volts(3);
        double vg = volts(2) - volts(3);
        if (Math.abs(vp - last1) > 1e-3 || Math.abs(vs - last2) > 1e-3 || Math.abs(vg - last3) > 1e-3) {
            it.notConverged();
        }
        last1 = vp;
        last2 = vs;
        last3 = vg;
        double i = 0, gp = 0, gsP = 0, ggP = 0;
        if (vs > 1e-3 && emission > 0) {
            double u = kp * (1 / mu + vg / vs);
            double l = Linear.softplus(u);
            double sig = Linear.logistic(u);
            double e1 = vs / kp * l;
            if (e1 > 0 && vp > 0) {
                double pow = Math.pow(e1, ex - 1);
                double amp = 2 * pow * e1 / kg1;
                double dAmp = 2 * ex * pow / kg1;
                double b = Math.atan(vp / kvb);
                double db = 1 / kvb / (1 + vp * vp / (kvb * kvb));
                i = emission * amp * b;
                gp = emission * amp * db;
                ggP = emission * dAmp * sig * b;
                gsP = emission * dAmp * (l / kp - sig * vg / vs) * b;
            }
        }
        double gpTotal = gp + LEAK;
        Linear.vccs(s, a, k, a, k, gpTotal);
        Linear.vccs(s, a, k, g2, k, gsP);
        Linear.vccs(s, a, k, g1, k, ggP);
        i += LEAK * vp;
        s.stampCurrentSource(a, k, i - gpTotal * vp - gsP * vs - ggP * vg);
        ip = i;

        // the screen draws its share of the cathode current
        double arg = vg + vs / mu;
        double i2 = LEAK * vs, gsS = LEAK, ggS = 0;
        if (arg > 0 && emission > 0) {
            double pow = Math.pow(arg, ex - 1);
            i2 += emission * pow * arg / kg2;
            ggS = emission * ex * pow / kg2;
            gsS += ggS / mu;
        }
        Linear.vccs(s, g2, k, g2, k, gsS);
        Linear.vccs(s, g2, k, g1, k, ggS);
        s.stampCurrentSource(g2, k, i2 - gsS * vs - ggS * vg);
        is = i2;
        if (Iteration.movedFar(lastG, gpTotal + gsP + ggP + gsS)) {
            it.jacobianMoved();
        }
        lastG = gpTotal + gsP + ggP + gsS;
        ig = stampGrid(s, 2, 3, emission);
    }

    /** Plate current, anode to cathode. */
    @Override
    public double current() {
        return sampler() != null ? sampler().meanCurrent(0) : ip;
    }

    public double screenCurrent() {
        return sampler() != null ? sampler().meanCurrent(1) : is;
    }

    @Override
    public double voltageDiff() {
        return volts(0) - volts(3);
    }

    /** {ip, dip/dvp, dip/dvs, dip/dvg, is, dis/dvs, dis/dvg}, with leakage, from the cathode. */
    private double[] law(double vp, double vs, double vg, double emission) {
        double i = 0, gp = 0, gsP = 0, ggP = 0;
        if (vs > 1e-3 && emission > 0) {
            double u = kp * (1 / mu + vg / vs);
            double l = Linear.softplus(u);
            double sig = Linear.logistic(u);
            double e1 = vs / kp * l;
            if (e1 > 0 && vp > 0) {
                double pow = Math.pow(e1, ex - 1);
                double amp = 2 * pow * e1 / kg1;
                double dAmp = 2 * ex * pow / kg1;
                double b = Math.atan(vp / kvb);
                double db = 1 / kvb / (1 + vp * vp / (kvb * kvb));
                i = emission * amp * b;
                gp = emission * amp * db;
                ggP = emission * dAmp * sig * b;
                gsP = emission * dAmp * (l / kp - sig * vg / vs) * b;
            }
        }
        double arg = vg + vs / mu;
        double i2 = LEAK * vs, gsS = LEAK, ggS = 0;
        if (arg > 0 && emission > 0) {
            double pow = Math.pow(arg, ex - 1);
            i2 += emission * pow * arg / kg2;
            ggS = emission * ex * pow / kg2;
            gsS += ggS / mu;
        }
        return new double[] {i + LEAK * vp, gp + LEAK, gsP, ggP, i2, gsS, ggS};
    }

    @Override
    public Characteristic electrodeLaw() {
        return new Characteristic() {
            @Override
            public int terminals() {
                return 4;
            }

            @Override
            public int gate() {
                return 2;
            }

            @Override
            public void evaluate(double[] v, double[] i, double[] g) {
                double em = emission();
                double vp = v[0] - v[3], vs = v[1] - v[3], vg = v[2] - v[3];
                double[] r = law(vp, vs, vg, em);
                double[] grid = gridLaw(vg, em);
                i[0] = r[0];
                i[1] = r[4];
                i[2] = grid[0];
                i[3] = -r[0] - r[4] - grid[0];
                double[][] rows = {
                    {r[1], r[2], r[3], -(r[1] + r[2] + r[3])},
                    {0, r[5], r[6], -(r[5] + r[6])},
                    {0, 0, grid[1], -grid[1]},
                };
                for (int c = 0; c < 4; c++) {
                    double sum = 0;
                    for (int row = 0; row < 3; row++) {
                        g[row * 4 + c] = rows[row][c];
                        sum += rows[row][c];
                    }
                    g[12 + c] = -sum;
                }
            }
        };
    }

    @Override
    public double electrodePower() {
        if (sampler() != null) {
            return sampler().power();
        }
        return ip * (volts(0) - volts(3)) + is * (volts(1) - volts(3)) + ig * (volts(2) - volts(3));
    }

    @Override
    public double power() {
        return electrodePower();
    }
}
