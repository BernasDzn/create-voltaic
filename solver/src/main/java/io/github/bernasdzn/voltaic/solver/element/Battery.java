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
 * A storage battery, from what goes on at its plates. Terminal 0 is negative, terminal 1 is
 * positive. Nothing here is a curve of voltage against charge or a figure for efficiency:
 * those come out of the parts.
 * <ul>
 *   <li><b>Two wells.</b> Only the charge at the plates' surface is at hand; the rest soaks
 *   through to it. So a heavy load finds the battery empty long before its time, and it comes
 *   back to itself with rest (Peukert's law and the recovery after it).</li>
 *   <li><b>Electrodes.</b> The main reaction follows Butler and Volmer, up to what the surface can
 *   give or take: the first ampere costs more voltage than the next, and a battery that is flat, or
 *   full, runs into a wall.</li>
 *   <li><b>Gas.</b> The same plates split water, ten times as fast for every fifth of a volt or so.
 *   It is nothing at first; once the plates are full it is all that is left for the current to do.
 *   That is what charging wastes, and where the water goes, by Faraday's law.</li>
 *   <li><b>Temperature.</b> Losses heat it. In the cold it is slow and stiff, and weak acid
 *   freezes.</li>
 *   <li><b>Neglect.</b> See {@link Chemistry}: sulphate hardens on flat plates and a long
 *   overcharge dissolves it; frost, heat, dry plates and a current driven backwards through flat
 *   cells take capacity for good.</li>
 * </ul>
 *
 * <p>{@link #current()} is positive while discharging.
 */
public class Battery extends Element {
    /** Water split by 1 Ah in one cell, ml. */
    static final double ML_PER_AH = 0.336;
    /** Voltage at which splitting water neither warms nor cools: what is above it is heat. */
    private static final double THERMONEUTRAL = 1.48;
    private static final double BOILING = 105;
    /** Heat that boils away 1 ml of water, J. */
    private static final double BOIL_JOULES = 2260;
    /** The slow things (heat, water, wear) are reckoned up this often, seconds. */
    private static final double SLOW_STEP = 0.049;
    /** Charging current, C, that halves the growth of hard sulphate. */
    private static final double GENTLE_CHARGE = 0.005;
    private static final double LN10 = Math.log(10);
    /** Hydrogen from a cell driven backwards: C at so many volts below zero, and the volts for ten times as much. */
    private static final double REVERSE = 0.02;
    private static final double REVERSE_VOLTS = 0.3;
    private static final double REVERSE_DECADE = 0.2;
    /** Least conductance of the tangent, S, so that a spent battery doesn't leave its node to float. */
    private static final double LEAK = 1e-9;
    /** Keeps the exponentials finite. */
    private static final double MAX_EXPONENT = 400;

    private final BatteryRating rating;
    private final Chemistry chem;
    private final BatteryState state;
    private double ambient = 20;

    // what the condition makes of the chemistry; follows it in slow steps
    private double usable;      // capacity, of a new one's
    private double area;        // plates that work: usable, under the electrolyte and not in ice
    private double ohmic;       // volts a cell at 1 C
    private double exchange;    // C
    private double soak;        // C
    private double liquid;      // 1, less what is frozen
    private double gasFactor;   // C at zero volts
    private double cellVolts;   // open-circuit voltage at the plates

    // the solution for one cell, in volts and C, charging positive
    private double plateVolts;
    private double mainCurrent;
    private double gasCurrent;
    private double reverseCurrent;
    private double total;
    private double bend;        // of the total against the plates' voltage
    private double slope;       // of the total against the terminal voltage
    private double giving, taking; // the most the surface gives and takes, C

    private double lastVolts;   // a cell's, where it was last put on a tangent
    private double stampedConductance;
    private double stampedOffset;
    private double lastMain, lastGas, lastReverse, lastHeat;
    private double slowTime, slowHeat, slowMain, slowGas, slowReverse;
    private double gassing;

    /** A lead-acid battery, evenly charged. */
    public Battery(int negative, int positive, double nominalVoltage, double capacityAh,
                   double internalResistance, double stateOfCharge) {
        this(negative, positive, BatteryRating.leadAcid(nominalVoltage, capacityAh, internalResistance),
            new BatteryState(stateOfCharge));
    }

    /** @param state its condition, which the battery goes on to change */
    public Battery(int negative, int positive, BatteryRating rating, BatteryState state) {
        super(negative, positive);
        this.rating = rating;
        this.chem = rating.chemistry();
        this.state = state;
        followCondition();
        this.plateVolts = cellVolts;
        this.lastVolts = cellVolts;
    }

    // ---- the cell ---------------------------------------------------------------------

    /** Works out what temperature, water, sulphate and wear make of the chemistry. */
    private void followCondition() {
        double t = Math.max(-60, Math.min(90, state.temperature));
        double frozen = chem.freezingPoint(state.charge(chem)) - t;
        liquid = frozen <= 0 ? 1 : Math.max(0.002, 1 - frozen / 4);
        double before = usable;
        usable = state.usable();
        if (before > 0 && before != usable) { // the charge stays, in fewer or more plates
            state.near = Math.min(1, state.near * before / usable);
            state.deep = Math.min(1, state.deep * before / usable);
        }
        double wetted = Math.max(0.01, state.wetted());
        area = usable * wetted * liquid;
        double full = rating.ohms() * rating.ampHours() / rating.cells();
        ohmic = full * Math.exp(0.018 * (25 - t)) * (1 + 2 * state.sulphate) / (liquid * wetted);
        exchange = chem.exchange * usable * wetted * Math.exp(0.05 * (t - 25));
        soak = chem.soak * area * Math.exp(0.025 * (t - 25));
        gasFactor = chem.gasCurrent * wetted * liquid * Math.exp((t - 25) / 10 * Math.log(2) - chem.gasVolts * LN10 / chem.gasDecade);
        cellVolts = chem.openCircuitVolts(state.near);
    }

    private static double exp(double x) {
        return Math.exp(x > MAX_EXPONENT ? MAX_EXPONENT : x);
    }

    /** The reactions with the plates of a cell at {@code v} volts: sets their currents and {@link #bend}. */
    private void react(double v) {
        double x = v - cellVolts;
        double up = exchange * exp(x / chem.chargeTafel), down = exchange * exp(-x / chem.dischargeTafel);
        double dUp = up / chem.chargeTafel, dDown = -down / chem.dischargeTafel;
        // the most the surface gives or takes bounds the current on either side
        double den = x < 0 ? 1 + down / giving : 1 + up / taking, dDen = x < 0 ? dDown / giving : dUp / taking;
        mainCurrent = (up - down) / den;
        gasCurrent = gasFactor * exp(v * LN10 / chem.gasDecade);
        // driven backwards, the plates of a flat cell split water the other way round
        reverseCurrent = REVERSE * usable * exp(-(v + REVERSE_VOLTS) * LN10 / REVERSE_DECADE);
        total = mainCurrent + gasCurrent - reverseCurrent;
        bend = (dUp - dDown - mainCurrent * dDen) / den
            + (gasCurrent / chem.gasDecade + reverseCurrent / REVERSE_DECADE) * LN10;
        plateVolts = v;
    }

    /** What the surface of the plates can give and take now. */
    private void openPlates() {
        // what it holds, and what soaks through to it or away from it meanwhile
        double flow = soak * (state.deep - state.near);
        giving = Math.max(1e-7, chem.dischargeLimit * area * state.near + Math.max(0, flow));
        taking = Math.max(1e-7, chem.chargeLimit * area * (1 - state.near) + Math.max(0, -flow));
    }

    /**
     * Solves one cell with {@code volts} at its terminals: the plates
     * stand where the current through the ohmic resistance is what the reactions take. The sum falls
     * steadily with the plates' voltage, so Newton's method inside a bracket always gets there.
     */
    private void solveCell(double volts) {
        // gas alone never takes more than the resistance lets through, which keeps the exponentials in
        // reach; at rest it takes a little from the plates, so they stand a little below their own voltage
        double over = Math.max(0, volts - cellVolts) / ohmic + 1e-30, under = Math.max(0, cellVolts - volts) / ohmic
            + gasFactor * exp(cellVolts * LN10 / chem.gasDecade) + 1e-9;
        double hi = Math.min(Math.max(volts, cellVolts),
            Math.max(cellVolts, chem.gasDecade / LN10 * Math.log(over / gasFactor)));
        double lo = Math.min(cellVolts, -REVERSE_VOLTS - REVERSE_DECADE / LN10 * Math.log(under / (REVERSE * usable)));
        double v = Math.max(lo, Math.min(hi, plateVolts));
        for (int i = 0; i < 80; i++) {
            react(v);
            double f = volts - v - ohmic * total;
            if (Math.abs(f) < 1e-10) {
                return;
            }
            if (f > 0) {
                lo = v;
            } else {
                hi = v;
            }
            double next = v + f / (1 + ohmic * bend);
            if (!(next > lo && next < hi)) {
                next = 0.5 * (lo + hi);
            }
            if (Math.abs(next - v) < 1e-12) {
                return;
            }
            v = next;
        }
    }

    /** Notes the tangent at {@code volts} a cell, where the plates have just been solved. */
    private void settleAt(double volts) {
        lastVolts = volts;
        slope = bend / (1 + ohmic * bend) + LEAK * rating.cells() / rating.ampHours();
    }

    /** Finds the plates' voltage between {@code lo} and {@code hi} at which a cell takes {@code current}, C. */
    private void solveCurrent(double current, double lo, double hi) {
        double v = 0.5 * (lo + hi);
        for (int i = 0; i < 60; i++) {
            react(v);
            double f = current - total;
            if (Math.abs(f) < 1e-6 * Math.abs(current) + 1e-10 || hi - lo < 1e-9) {
                return;
            }
            if (f > 0) {
                lo = v;
            } else {
                hi = v;
            }
            double next = v + f / bend;
            v = next > lo && next < hi ? next : 0.5 * (lo + hi);
        }
    }

    // ---- the circuit ------------------------------------------------------------------

    @Override
    public boolean isNonLinear() {
        return true;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        double volts = terminalVoltage() / rating.cells();
        boolean moved = Math.abs(volts - lastVolts) * rating.cells() > 0.01;
        double before = plateVolts, told = total + slope * (volts - lastVolts);
        openPlates();
        solveCell(volts);
        if (moved) {
            it.notConverged();
            // A full or a flat battery is a wall beside a slope, and Newton's method would go to and fro
            // between them. Where the current is more than the last tangent told, it is the current that
            // is to be believed and not the voltage, as for a diode.
            if (it.index() > 0 && (volts > lastVolts ? total > told : total < told)) {
                solveCurrent(told, Math.min(before, plateVolts), Math.max(before, plateVolts));
                volts = plateVolts + ohmic * total;
            }
            if (it.index() > 8) { // still to and fro across the corner: close in on it
                volts = 0.5 * (volts + lastVolts);
                solveCell(volts);
            }
        }
        settleAt(volts);
        double g = rating.ampHours() / rating.cells() * slope;
        if (Iteration.movedFar(stampedConductance, g)) {
            it.jacobianMoved();
        }
        stampedConductance = g;
        stampedOffset = rating.ampHours() * total - g * volts * rating.cells();
        s.stampConductance(node(1), node(0), g);
        s.stampCurrentSource(node(1), node(0), stampedOffset);
    }

    @Override
    protected void stepFinished(double dt) {
        double v = terminalVoltage() / rating.cells();
        openPlates();
        solveCell(v);
        settleAt(v);
        // what goes in, less what is stored and what leaves as gas
        double heat = v * total - cellVolts * mainCurrent - THERMONEUTRAL * (gasCurrent + reverseCurrent);
        double main = stepMean(lastMain, mainCurrent), hours = dt / 3600;
        slowMain += main * dt;
        slowGas += stepMean(lastGas, gasCurrent) * dt;
        slowReverse += stepMean(lastReverse, reverseCurrent) * dt;
        slowHeat += stepMean(lastHeat, heat) * dt;
        slowTime += dt;
        lastMain = mainCurrent;
        lastGas = gasCurrent;
        lastReverse = reverseCurrent;
        lastHeat = heat;

        double c = chem.nearShare, flow = soak * (state.deep - state.near);
        state.near = Math.max(0, Math.min(1, state.near + (main + flow) * hours / (c * usable)));
        state.deep = Math.max(0, Math.min(1, state.deep - flow * hours / ((1 - c) * usable)));
        if (slowTime >= SLOW_STEP) {
            slowStep(slowTime);
            slowTime = slowHeat = slowMain = slowGas = slowReverse = 0;
        } else {
            cellVolts = chem.openCircuitVolts(state.near);
        }
    }

    /** Heat, water, sulphate and wear over the last {@code dt} seconds. */
    private void slowStep(double dt) {
        BatteryState b = state;
        double days = dt / Chemistry.DAY;
        double ah = rating.ampHours(), cells = rating.cells();
        gassing = slowGas / dt;

        double capacity = rating.heatCapacity(), cooling = dt / Chemistry.COOLING_SECONDS;
        b.temperature = (b.temperature + slowHeat * ah * cells / capacity + cooling * ambient) / (1 + cooling);
        double lost = (slowGas + slowReverse) / 3600 * ah * cells * ML_PER_AH;
        if (b.temperature > BOILING) {
            if (b.water > 0) {
                lost += (b.temperature - BOILING) * capacity / BOIL_JOULES;
                b.temperature = BOILING;
            }
            b.temperature = Math.min(200, b.temperature);
        }
        b.water = Math.max(0, b.water - lost / rating.waterMl());

        double standing = 1 - chem.standingLoss * days;
        b.near *= standing;
        b.deep *= standing;
        if (chem.sulphates()) {
            double lack = 1 - b.charge(chem) / Chemistry.SULPHATE_FREE;
            if (lack > 0) {
                // the crystals grow on plates left alone: a charge, however gentle, takes them up as they form
                double charging = Math.max(0, slowMain / dt) / GENTLE_CHARGE;
                b.sulphate += chem.sulphation * lack * lack * (1 - b.sulphate) / (1 + charging * charging) * days;
            }
            b.sulphate *= Math.exp(-Math.min(4, gassing / Chemistry.EQUALISING) * days);
        }
        double hurt = (chem.wearFrozen * (1 - liquid) + chem.wearDry * (1 - b.wetted())
            + chem.wearHot * Math.max(0, b.temperature - Chemistry.COOKING) / 20) * days
            + chem.wearReversed * slowReverse / 3600;
        b.wear = Math.min(1, b.wear + hurt * (1 - b.wear));
        followCondition();
    }

    /** Temperature of what is round it, &deg;C. */
    public void setAmbient(double celsius) {
        ambient = celsius;
    }

    /** Takes up a {@link #state} that was changed from outside. */
    public void stateChanged() {
        usable = 0; // the charge given is for the capacity it has now
        followCondition();
        requestRestamp();
    }

    // ---- readings ---------------------------------------------------------------------

    public BatteryState state() {
        return state;
    }

    /** Charge held, 0 to 1 of what it can hold now. */
    public double stateOfCharge() {
        return state.charge(chem);
    }

    public void setStateOfCharge(double soc) {
        state.setCharge(soc);
        stateChanged();
    }

    /** Volts its plates stand at with no load. */
    public double openCircuitVoltage() {
        return rating.cells() * cellVolts;
    }

    /** Current that goes into gas instead of charge, amps. */
    public double gassingCurrent() {
        return gassing * rating.ampHours();
    }

    /** How much of the electrolyte is ice, 0 to 1. */
    public double frozen() {
        return 1 - liquid;
    }

    /** Positive while discharging. */
    @Override
    public double current() {
        return -(stampedConductance * terminalVoltage() + stampedOffset);
    }

    /** Terminal voltage (positive minus negative). */
    public double terminalVoltage() {
        return -voltageDiff();
    }
}
