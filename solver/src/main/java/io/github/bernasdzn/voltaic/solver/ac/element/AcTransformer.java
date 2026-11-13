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
package io.github.bernasdzn.voltaic.solver.ac.element;

import io.github.bernasdzn.voltaic.solver.ac.AcElement;
import io.github.bernasdzn.voltaic.solver.ac.AcStamper;
import io.github.bernasdzn.voltaic.solver.ac.Complex;

/**
 * A two-winding transformer: an ideal transformer of turns ratio
 * n = N<sub>primary</sub>/N<sub>secondary</sub>, a magnetising inductance across
 * the primary and the leakage impedance referred to the secondary.
 *
 * <p>Terminals: 0/1 primary, 2/3 secondary. The windings are isolated from each
 * other; only GMIN ties each side to ground.
 *
 * <p>The magnetising branch is a pure inductance, so a transformer passes no DC:
 * at zero frequency it is a short across the primary (which is what an iron-core
 * coil on a battery does, minus the smoke).
 */
public class AcTransformer extends AcElement {
    private double ratio;
    private final double leakageResistance;
    private final double leakageInductance;
    private final double magnetisingInductance;
    private Complex primaryCurrent = Complex.ZERO;
    private Complex windingCurrent = Complex.ZERO;

    public AcTransformer(int p1, int p2, int s1, int s2, double ratio,
                         double leakageResistance, double leakageInductance, double magnetisingInductance) {
        super(p1, p2, s1, s2);
        if (!(ratio > 0) || !(magnetisingInductance > 0)) {
            throw new IllegalArgumentException("bad transformer parameters");
        }
        this.ratio = ratio;
        this.leakageResistance = leakageResistance;
        this.leakageInductance = leakageInductance;
        this.magnetisingInductance = magnetisingInductance;
    }

    /**
     * A transformer with typical per-unit parameters for its rating: 1% resistance,
     * 5% leakage reactance and 3% magnetising current, at the rated frequency.
     */
    public static AcTransformer rated(int p1, int p2, int s1, int s2,
                                      double primaryVolts, double secondaryVolts, double ratedVa, double ratedHz) {
        double w = 2 * Math.PI * ratedHz;
        double zs = secondaryVolts * secondaryVolts / ratedVa;
        double zp = primaryVolts * primaryVolts / ratedVa;
        return new AcTransformer(p1, p2, s1, s2, primaryVolts / secondaryVolts,
            0.01 * zs, 0.05 * zs / w, zp / 0.03 / w);
    }

    @Override
    protected int internalNodeCount() {
        return 1; // ideal secondary terminal, before the leakage impedance
    }

    @Override
    protected int voltageSourceCount() {
        return 1;
    }

    public double ratio() {
        return ratio;
    }

    /** Changes the turns ratio, e.g. from a tap changer. Takes effect at the next solve. */
    public void setRatio(double ratio) {
        if (!(ratio > 0)) {
            throw new IllegalArgumentException("ratio " + ratio);
        }
        this.ratio = ratio;
    }

    private Complex leakageImpedance() {
        Complex z = new Complex(leakageResistance, omega() * leakageInductance);
        return z.abs() < RlcBranch.MIN_IMPEDANCE ? Complex.real(RlcBranch.MIN_IMPEDANCE) : z;
    }

    private Complex magnetisingAdmittance() {
        double x = Math.max(RlcBranch.MIN_IMPEDANCE, omega() * magnetisingInductance);
        return new Complex(0, -1 / x);
    }

    @Override
    protected void stamp(AcStamper s) {
        int p1 = node(0), p2 = node(1), s1 = node(2), s2 = node(3), si = node(4);
        int r = s.voltageSourceRow(vs(0));
        Complex n = Complex.real(ratio);
        // (Vp1 - Vp2) - n (Vsi - Vs2) = 0
        s.stampMatrix(r, p1, Complex.ONE);
        s.stampMatrix(r, p2, Complex.ONE.negate());
        s.stampMatrix(r, si, n.negate());
        s.stampMatrix(r, s2, n);
        // winding current I flows p1 -> p2 through the primary; the secondary delivers n I into si
        s.stampMatrix(p1, r, Complex.ONE);
        s.stampMatrix(p2, r, Complex.ONE.negate());
        s.stampMatrix(si, r, n.negate());
        s.stampMatrix(s2, r, n);
        s.admittance(p1, p2, magnetisingAdmittance());
        s.admittance(si, s1, leakageImpedance().reciprocal());
    }

    @Override
    protected void setVoltageSourceCurrent(int index, Complex current) {
        windingCurrent = current;
    }

    @Override
    protected void stepFinished(double dt) {
        primaryCurrent = windingCurrent.plus(volts(0).minus(volts(1)).times(magnetisingAdmittance()));
    }

    /** Current into the primary at terminal 0. */
    public Complex primaryCurrent() {
        return primaryCurrent;
    }

    /** Current out of the secondary at terminal 2 into the load. */
    public Complex secondaryCurrent() {
        return windingCurrent.times(ratio);
    }

    @Override
    public Complex current() {
        return primaryCurrent;
    }

    public Complex primaryVoltage() {
        return volts(0).minus(volts(1));
    }

    public Complex secondaryVoltage() {
        return volts(2).minus(volts(3));
    }

    /** Complex power drawn by the primary minus power delivered by the secondary: the losses. */
    @Override
    public Complex power() {
        return primaryVoltage().times(primaryCurrent.conj())
            .minus(secondaryVoltage().times(secondaryCurrent().conj()));
    }
}
