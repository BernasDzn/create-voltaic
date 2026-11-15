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
 * Bipolar junction transistor, Ebers&ndash;Moll transport model (SPICE's Gummel&ndash;Poon
 * without high-injection or charge terms), with an Early voltage. Terminals: base,
 * collector, emitter.
 *
 * <p>With {@code Vbe}, {@code Vbc} the junction voltages (reversed for PNP):
 * <pre>
 *   Ict = Is (e^(Vbe/Vt) - e^(Vbc/Vt)) (1 - Vbc/Va)
 *   Ib  = Is/Bf (e^(Vbe/Vt) - 1) + Is/Br (e^(Vbc/Vt) - 1)
 *   Ic  = Ict - Is/Br (e^(Vbc/Vt) - 1)
 * </pre>
 * so it saturates, cuts off, runs inverted and amplifies as a real transistor does,
 * from the junction physics alone. Both junction voltages are limited per Newton step
 * as SPICE3 limits them.
 */
public class Bjt extends Element {
    public static final double VT = Diode.VT;
    /** Conductance across each junction that keeps a cut-off transistor's nodes defined. */
    private static final double GMIN = 1e-12;

    private final boolean pnp;
    private final double is;
    private final double betaF;
    private final double betaR;
    private final double early;
    private final double vcrit;
    private double lastVbe;
    private double lastVbc;
    private double lastGm = GMIN;
    private double ic;
    private double ib;

    /**
     * @param saturationCurrent Is in amps (1e-14 for a small-signal transistor)
     * @param betaF             forward current gain
     * @param betaR             reverse current gain (about 1)
     * @param earlyVoltage      Va in volts, or infinity for none
     */
    public Bjt(int base, int collector, int emitter, boolean pnp, double saturationCurrent, double betaF,
               double betaR, double earlyVoltage) {
        super(base, collector, emitter);
        if (!(saturationCurrent > 0) || !(betaF > 0) || !(betaR > 0) || !(earlyVoltage > 0)) {
            throw new IllegalArgumentException("bad BJT model");
        }
        this.pnp = pnp;
        this.is = saturationCurrent;
        this.betaF = betaF;
        this.betaR = betaR;
        this.early = earlyVoltage;
        this.vcrit = VT * Math.log(VT / (Math.sqrt(2) * is));
    }

    /** A small-signal transistor (about a 2N3904 / 2N3906) with current gain {@code beta}. */
    public static Bjt smallSignal(int base, int collector, int emitter, boolean pnp, double beta) {
        return new Bjt(base, collector, emitter, pnp, 1e-14, beta, 1, 100);
    }

    public boolean isPnp() {
        return pnp;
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
        double p = pnp ? -1 : 1;
        double vbe = p * (volts(0) - volts(2));
        double vbc = p * (volts(0) - volts(1));
        if (Math.abs(vbe - lastVbe) > 1e-3 || Math.abs(vbc - lastVbc) > 1e-3) {
            it.notConverged();
        }
        double lbe = Linear.pnjlim(vbe, lastVbe, VT, vcrit);
        double lbc = Linear.pnjlim(vbc, lastVbc, VT, vcrit);
        if (lbe != vbe || lbc != vbc) {
            it.notConverged();
        }
        vbe = lbe;
        vbc = lbc;
        lastVbe = vbe;
        lastVbc = vbc;

        double ebe = Math.exp(Math.min(vbe / VT, 80));
        double ebc = Math.exp(Math.min(vbc / VT, 80));
        // Early effect: the collector current grows as the base-collector junction widens
        double q = Math.max(0.1, 1 - vbc / early);
        double ict0 = is * (ebe - ebc);
        double ict = ict0 * q;
        double gmF = is / VT * ebe * q;              // dIct/dVbe
        double gmR = is / VT * ebc * q + ict0 / early; // -dIct/dVbc
        double gbe = is / (betaF * VT) * ebe + GMIN;
        double gbc = is / (betaR * VT) * ebc + GMIN;
        double ibe = is / betaF * (ebe - 1) + GMIN * vbe;
        double ibc = is / betaR * (ebc - 1) + GMIN * vbc;
        double icNow = ict - ibc;
        double ibNow = ibe + ibc;
        if (Iteration.movedFar(lastGm, gmF + GMIN)) {
            it.jacobianMoved();
        }
        lastGm = gmF + GMIN;

        // currents into the collector and base in the device's sense, linear in Vbe and Vbc
        int b = node(0), c = node(1), e = node(2);
        double cBe = gmF, cBc = -(gmR + gbc);
        double bBe = gbe, bBc = gbc;
        // device voltages are p (Vb - Ve) and p (Vb - Vc); real currents are p times the
        // device's, so the Jacobian in node voltages is the same for both polarities
        Linear.vccs(s, c, e, b, e, cBe);
        Linear.vccs(s, c, e, b, c, cBc);
        Linear.vccs(s, b, e, b, e, bBe);
        Linear.vccs(s, b, e, b, c, bBc);
        double icEq = p * (icNow - cBe * vbe - cBc * vbc);
        double ibEq = p * (ibNow - bBe * vbe - bBc * vbc);
        s.stampCurrentSource(c, e, icEq);
        s.stampCurrentSource(b, e, ibEq);
        ic = p * icNow;
        ib = p * ibNow;
    }

    /** Current into the collector. */
    @Override
    public double current() {
        return ic;
    }

    /** Current into the base. */
    public double baseCurrent() {
        return ib;
    }

    /** Collector to emitter. */
    @Override
    public double voltageDiff() {
        return volts(1) - volts(2);
    }

    @Override
    public double power() {
        return ic * (volts(1) - volts(2)) + ib * (volts(0) - volts(2));
    }
}
