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
 * A vertical junction FET (a static induction transistor): a short channel the gate
 * pinches from both sides, so the drain reaches through it as a triode's plate reaches
 * past its grid. Its curves are a triode's, unsaturated, and it follows the same law
 * ({@link Triode}'s, after Koren) with no heater to warm. Terminals: gate, drain,
 * source. The gate is a junction: driven positive of the source it conducts as a diode.
 */
public class Vfet extends Element {
    private static final double LEAK = 1e-9;
    private final double mu;
    private final double ex;
    private final double kg;
    private final double kp;
    private final double kvb;
    private double lastVd;
    private double lastVg;
    private double lastG = LEAK;
    private double id;
    private double lastVj;
    /** The gate junction: a small silicon diode, 0.7 V at 10 mA. */
    private static final double JUNCTION_IS = 0.01 / (Math.exp(0.7 / Diode.VT) - 1);
    private static final double JUNCTION_VCRIT = Diode.VT * Math.log(Diode.VT / (Math.sqrt(2) * JUNCTION_IS));

    /** A small power VFET with amplification factor {@code mu}: about 0.1 A at 10 V drain with the gate at the source. */
    public Vfet(int gate, int drain, int source, double mu) {
        super(gate, drain, source);
        if (!(mu > 0)) {
            throw new IllegalArgumentException("bad VFET model");
        }
        this.mu = mu;
        this.ex = 1.5;
        this.kp = 30;
        this.kvb = 50;
        // sized so the drain carries about 0.1 A at 10 V with the gate at the source
        double[] at = Triode.koren(10, 0, mu, ex, 1, kp, kvb);
        this.kg = at[0] / 0.1;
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
    protected void doStep(Stamper s, Iteration it) {
        int g = node(0), d = node(1), src = node(2);
        double vd = volts(1) - volts(2);
        double vg = volts(0) - volts(2);
        if (Math.abs(vd - lastVd) > 1e-3 || Math.abs(vg - lastVg) > 1e-3) {
            it.notConverged();
        }
        lastVd = vd;
        lastVg = vg;
        double[] r = Triode.koren(vd, vg, mu, ex, kg, kp, kvb);
        double gd = r[1] + LEAK, gm = r[2];
        if (Iteration.movedFar(lastG, gd + gm)) {
            it.jacobianMoved();
        }
        lastG = gd + gm;
        Linear.vccs(s, d, src, d, src, gd);
        Linear.vccs(s, d, src, g, src, gm);
        double i = r[0] + LEAK * vd;
        s.stampCurrentSource(d, src, i - gd * vd - gm * vg);
        id = i;
        // the gate junction, a small silicon diode to the source
        double vj = Linear.pnjlim(vg, lastVj, Diode.VT, JUNCTION_VCRIT);
        if (vj != vg) {
            it.notConverged();
        }
        lastVj = vj;
        double e = Math.exp(vj / Diode.VT);
        double gj = JUNCTION_IS / Diode.VT * e + 1e-12;
        double ij = JUNCTION_IS * (e - 1);
        s.stampConductance(g, src, gj);
        s.stampCurrentSource(g, src, ij - gj * vj);
    }

    /** The VFET's law as a {@link Characteristic} (gate, drain, source), for a circuit with a carrier band. */
    public Characteristic law() {
        double xm = Math.log(10 / JUNCTION_IS);
        return new Characteristic() {
            @Override
            public int terminals() {
                return 3;
            }

            @Override
            public void evaluate(double[] v, double[] i, double[] g) {
                double vd = v[1] - v[2], vg = v[0] - v[2];
                double[] r = Triode.koren(vd, vg, mu, ex, kg, kp, kvb);
                double idr = r[0] + LEAK * vd, gd = r[1] + LEAK, gm = r[2];
                double x = vg / Diode.VT, e, de;
                if (x <= xm) {
                    e = Math.exp(x);
                    de = e;
                } else {
                    de = Math.exp(xm);
                    e = de * (1 + x - xm);
                }
                double ij = JUNCTION_IS * (e - 1) + 1e-12 * vg, gj = JUNCTION_IS / Diode.VT * de + 1e-12;
                i[0] = ij;
                i[1] = idr;
                i[2] = -ij - idr;
                g[0] = gj;
                g[1] = 0;
                g[2] = -gj;
                g[3] = gm;
                g[4] = gd;
                g[5] = -gm - gd;
                for (int c = 0; c < 3; c++) {
                    g[6 + c] = -g[c] - g[3 + c];
                }
            }
        };
    }

    /** Drain current, drain to source. */
    @Override
    public double current() {
        return id;
    }

    @Override
    public double voltageDiff() {
        return volts(1) - volts(2);
    }

    @Override
    public double power() {
        return id * (volts(1) - volts(2));
    }
}
