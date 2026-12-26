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
import io.github.bernasdzn.voltaic.solver.rf.DiodeLaw;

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
    /** Saturation current at the reference temperature, and as the junction stands now. */
    private final double is0;
    private double is;
    private double vt = VT;
    private final double betaF;
    private final double betaR;
    private final double early;
    private double vcrit;
    private double lastVbe;
    private double lastVbc;
    private double lastGm = GMIN;
    private double ic;
    private double ib;
    private double watts;
    /** The lines the last evaluation stamped: what the collector and base drew at lastVbe and lastVbc, and the slopes. */
    private double icAt, ibAt, icBe, icBc, ibBe, ibBc;
    /** Below this a junction carries nothing to speak of ({@link #IDLE_AMPS}), however far it moves. */
    private double idle;
    private static final double IDLE_AMPS = 1e-13;
    /**
     * How far a conducting junction may be, in volts, from where it was evaluated: 1 mV bends its
     * current 0.07 % off the straight line, which is where Newton iteration stops. A tenth of that bends
     * it a hundredth as much: then its lines serve on as they are.
     */
    private static final double CONVERGED = 1e-3, HOLD = 1e-4;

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
        this.is0 = saturationCurrent;
        this.is = saturationCurrent;
        this.betaF = betaF;
        this.betaR = betaR;
        this.early = earlyVoltage;
        this.vcrit = VT * Math.log(VT / (Math.sqrt(2) * is));
        this.idle = VT * Math.log(IDLE_AMPS / is);
    }

    /** A small-signal transistor (about a 2N3904 / 2N3906) with current gain {@code beta}. */
    public static Bjt smallSignal(int base, int collector, int emitter, boolean pnp, double beta) {
        return new Bjt(base, collector, emitter, pnp, 1e-14, beta, 1, 100);
    }

    /** Temperature the thermal voltage {@link #VT} belongs to, K. */
    public static final double REFERENCE_KELVIN = 300.15;
    /** Silicon's bandgap, eV, and Boltzmann's constant over the electron's charge, V/K. */
    private static final double BANDGAP = 1.12, K_OVER_Q = 8.617333e-5;

    /**
     * Takes the junctions to {@code kelvin}: the thermal voltage grows in proportion and the
     * saturation current as SPICE has it, T cubed times the bandgap's Boltzmann factor, so
     * the base-emitter drop falls by about 2 mV a degree.
     */
    public void setTemperature(double kelvin) {
        double t = Math.max(100, Math.min(600, kelvin));
        double ratio = t / REFERENCE_KELVIN;
        double next = VT * ratio;
        if (Math.abs(next - vt) < 1e-9) {
            return;
        }
        vt = next;
        is = is0 * ratio * ratio * ratio
            * Math.exp(BANDGAP / K_OVER_Q * (1 / REFERENCE_KELVIN - 1 / t));
        vcrit = vt * Math.log(vt / (Math.sqrt(2) * is));
        idle = vt * Math.log(IDLE_AMPS / is);
        requestRestamp();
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

    /** Whether the junctions' currents still follow the lines stamped at the last evaluation to within what {@code limit} volts bend them. */
    private boolean linearWithin(double vbe, double vbc, double limit) {
        double dbe = Math.abs(vbe - lastVbe), dbc = Math.abs(vbc - lastVbc);
        // (with no branches: which of thirty transistors has moved is nothing a processor could foretell)
        return (dbe <= limit | vbe < idle & lastVbe < idle)
            & (dbc <= limit | vbc < idle & lastVbc < idle)
            // (the Early effect bends the collector current with both at once)
            & dbe * dbc <= limit * limit / (2 * vt) * early;
    }

    @Override
    protected boolean stillLinear() {
        double p = pnp ? -1 : 1;
        return linearWithin(p * (volts(0) - volts(2)), p * (volts(0) - volts(1)), HOLD);
    }

    @Override
    protected void calculateCurrent() {
        double p = pnp ? -1 : 1;
        double vbe = p * (volts(0) - volts(2)), vbc = p * (volts(0) - volts(1));
        double dbe = vbe - lastVbe, dbc = vbc - lastVbc;
        double c = icAt + icBe * dbe + icBc * dbc, b = ibAt + ibBe * dbe + ibBc * dbc;
        ic = p * c;
        ib = p * b;
        watts = c * (vbe - vbc) + b * vbe;
    }

    @Override
    protected boolean stampsStep() {
        return false;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        double p = pnp ? -1 : 1;
        double vbe = p * (volts(0) - volts(2));
        double vbc = p * (volts(0) - volts(1));
        if (!linearWithin(vbe, vbc, CONVERGED)) {
            it.notConverged();
        }
        double lbe = Linear.pnjlim(vbe, lastVbe, vt, vcrit);
        double lbc = Linear.pnjlim(vbc, lastVbc, vt, vcrit);
        if (lbe != vbe || lbc != vbc) {
            it.notConverged();
        }
        vbe = lbe;
        vbc = lbc;
        lastVbe = vbe;
        lastVbc = vbc;

        double ebe = Math.exp(Math.min(vbe / vt, 80));
        double ebc = Math.exp(Math.min(vbc / vt, 80));
        // Early effect: the collector current grows as the base-collector junction widens
        double q = Math.max(0.1, 1 - vbc / early);
        double ict0 = is * (ebe - ebc);
        double ict = ict0 * q;
        double gmF = is / vt * ebe * q;              // dIct/dVbe
        double gmR = is / vt * ebc * q + ict0 / early; // -dIct/dVbc
        double gbe = is / (betaF * vt) * ebe + GMIN;
        double gbc = is / (betaR * vt) * ebc + GMIN;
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
        // what goes in at the base and the collector comes out at the emitter
        s.stampThree(b, c, e, bBe + bBc, -bBc, -bBe, cBe + cBc, -cBc, -cBe,
            -(bBe + bBc + cBe + cBc), bBc + cBc, bBe + cBe);
        double icEq = p * (icNow - cBe * vbe - cBc * vbc);
        double ibEq = p * (ibNow - bBe * vbe - bBc * vbc);
        s.stampCurrentSource(c, e, icEq);
        s.stampCurrentSource(b, e, ibEq);
        ic = p * icNow;
        ib = p * ibNow;
        icAt = icNow;
        ibAt = ibNow;
        icBe = cBe;
        icBc = cBc;
        ibBe = bBe;
        ibBc = bBc;
    }

    /** e^x, continued as its tangent past x = xm so a sampled cycle can't overflow: {value, derivative}. */
    private static double[] exp(double x, double xm) {
        if (x <= xm) {
            double e = Math.exp(x);
            return new double[] {e, e};
        }
        double e = Math.exp(xm);
        return new double[] {e * (1 + x - xm), e};
    }

    /**
     * The Ebers-Moll law as a {@link Characteristic} (base, collector, emitter), for a
     * circuit with a carrier band.
     */
    public Characteristic law() {
        double xm = Math.log(10 / is);
        double shut = VT * Math.log(DiodeLaw.NOTHING / is);
        return new Characteristic() {
            /** Only the junctions that conduct bend its curves: a collector swings by volts and nothing comes of it. */
            @Override
            public int points(double[] b, double[] i, double[] q) {
                double p = pnp ? -1 : 1;
                double be = Characteristic.swing(i, q, 0, 2), bc = Characteristic.swing(i, q, 0, 1);
                return Characteristic.forSwing(Math.max(p * (b[0] - b[2]) + be < shut ? 0 : be,
                    p * (b[0] - b[1]) + bc < shut ? 0 : bc));
            }

            @Override
            public int terminals() {
                return 3;
            }

            @Override
            public void evaluate(double[] v, double[] i, double[] g) {
                double p = pnp ? -1 : 1;
                double vbe = p * (v[0] - v[2]);
                double vbc = p * (v[0] - v[1]);
                double[] be = exp(vbe / VT, xm), bc = exp(vbc / VT, xm);
                double ebe = be[0], ebc = bc[0];
                double q = Math.max(0.1, 1 - vbc / early);
                double ict0 = is * (ebe - ebc);
                double ict = ict0 * q;
                double gmF = is / VT * be[1] * q;
                double gmR = is / VT * bc[1] * q + (q > 0.1 ? ict0 / early : 0);
                double gbe = is / (betaF * VT) * be[1] + GMIN;
                double gbc = is / (betaR * VT) * bc[1] + GMIN;
                double ibe = is / betaF * (ebe - 1) + GMIN * vbe;
                double ibc = is / betaR * (ebc - 1) + GMIN * vbc;
                double cBe = gmF, cBc = -(gmR + gbc), bBe = gbe, bBc = gbc;
                i[0] = p * (ibe + ibc);
                i[1] = p * (ict - ibc);
                i[2] = -i[0] - i[1];
                // rows: base, collector; columns b, c, e
                g[0] = bBe + bBc;
                g[1] = -bBc;
                g[2] = -bBe;
                g[3] = cBe + cBc;
                g[4] = -cBc;
                g[5] = -cBe;
                for (int c = 0; c < 3; c++) {
                    g[6 + c] = -g[c] - g[3 + c];
                }
            }
        };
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
        return watts;
    }
}
