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

/**
 * What a kind of storage cell is made of, as numbers. Everything here is for one cell, and
 * currents are in multiples of the capacity ("C": 1 C empties a cell of 40 Ah at 40 A), so
 * the same chemistry serves a cell of any size.
 *
 * <p>Slow changes (hard sulphate, wear, self-discharge) are given per day, and the days are
 * the game's, of 20 minutes ({@link #DAY}). Whatever passes through the terminals keeps real
 * seconds.
 */
public final class Chemistry {
    /** Seconds in a day of the game. */
    public static final double DAY = 1200;

    /**
     * Lead plates in dilute sulphuric acid. Cheap, stiff and nine tenths efficient, but it wants
     * looking after: left flat its sulphate hardens, and its acid is little more than water then,
     * so it freezes.
     */
    public static final Chemistry LEAD_ACID = leadAcid();

    /**
     * Edison's cell: nickel oxide and iron in potash lye. Softer and wasteful, it wants a higher
     * voltage to charge and drinks more water, but nothing one does to it ruins it.
     */
    public static final Chemistry NICKEL_IRON = nickelIron();

    /** Key in saves and translations. */
    public final String key;

    /** The voltage a cell goes by. */
    double nominalVolts;
    /** Open-circuit voltage: {@code emptyVolts + slopeVolts h + topVolts h^6}, with h the charge at the plates' surface. */
    double emptyVolts, slopeVolts, topVolts;

    /** Exchange current of the electrodes, C: below it charging and discharging cost hardly any voltage. */
    double exchange;
    /** Volts of overvoltage for e times the current, charging and discharging. */
    double chargeTafel, dischargeTafel;
    /** Resistance of plates and electrolyte, volts at 1 C, for a rating that doesn't give its own. */
    double ohmic;

    /** Share of the charge at the plates' surface, at hand at once. The rest has to soak through to it. */
    double nearShare;
    /** How fast it soaks: C for a difference in level of 1. */
    double soak;
    /** The most a full surface gives and an empty one takes, C. */
    double dischargeLimit, chargeLimit;

    /** Gassing current at {@link #gasVolts}, C, and the volts for ten times as much. */
    double gasCurrent, gasVolts, gasDecade;

    /** Share of the charge a cell standing by loses in a day, beside what goes into gas. */
    double standingLoss;

    /** Capacity that hardens into coarse sulphate in a day standing flat; none above {@link #SULPHATE_FREE}. */
    double sulphation;
    /** Capacity lost for good in a day: frozen, with plates in the air, or cooked 20 K above {@link #COOKING}. */
    double wearFrozen, wearDry, wearHot;
    /** Capacity lost for good when its whole charge has been driven through it backwards. */
    double wearReversed;

    /** Freezing point of the electrolyte when flat, &deg;C, and how much lower it is when full. */
    double freezesFlat, freezesFullDrop;

    /** Heat capacity, J/K for each Wh of rating. */
    double heatCapacity;
    /** Volume of electrolyte water, ml for each Ah of a cell, for a rating that doesn't give its own. */
    double water;

    /** Above this state of charge no sulphate hardens. */
    static final double SULPHATE_FREE = 0.4;
    /** Gassing at this current, C, dissolves hard sulphate to 1/e in a day. */
    static final double EQUALISING = 0.01;
    /** Plates shed from here on, &deg;C. */
    public static final double COOKING = 55;
    /** Seconds in which a battery comes to the temperature round it. */
    static final double COOLING_SECONDS = 4300;

    private Chemistry(String key) {
        this.key = key;
    }

    private static Chemistry leadAcid() {
        Chemistry c = new Chemistry("lead_acid");
        c.nominalVolts = 2.0;
        c.emptyVolts = 1.95;
        c.slopeVolts = 0.17;
        c.exchange = 0.05;
        c.chargeTafel = 0.025;
        c.dischargeTafel = 0.025;
        c.ohmic = 0.1;
        c.nearShare = 0.3;
        c.soak = 1.0;
        c.dischargeLimit = 40;
        c.chargeLimit = 5;
        c.gasCurrent = 0.0015;
        c.gasVolts = 2.23;
        c.gasDecade = 0.2;
        c.standingLoss = 0.0005;
        c.sulphation = 0.04;
        c.wearFrozen = 0.15;
        c.wearDry = 0.15;
        c.wearHot = 0.1;
        c.wearReversed = 0.3;
        c.freezesFlat = -8;
        c.freezesFullDrop = 57;
        c.heatCapacity = 27;
        c.water = 0.83;
        return c;
    }

    private static Chemistry nickelIron() {
        Chemistry c = new Chemistry("nickel_iron");
        c.nominalVolts = 1.2;
        c.emptyVolts = 1.24;
        c.slopeVolts = 0.06;
        c.topVolts = 0.07;
        c.exchange = 0.045;
        c.chargeTafel = 0.09;
        c.dischargeTafel = 0.035;
        c.ohmic = 0.13;
        c.nearShare = 0.5;
        c.soak = 1.5;
        c.dischargeLimit = 40;
        c.chargeLimit = 6;
        c.gasCurrent = 0.2;
        c.gasVolts = 1.64;
        c.gasDecade = 0.16;
        c.standingLoss = 0.003;
        c.freezesFlat = -30;
        c.heatCapacity = 22;
        c.water = 0.74;
        return c;
    }

    /** The chemistry saved under {@code key}; lead-acid if there is none. */
    public static Chemistry of(String key) {
        return NICKEL_IRON.key.equals(key) ? NICKEL_IRON : LEAD_ACID;
    }

    /** The voltage a cell goes by. */
    public double nominalVolts() {
        return nominalVolts;
    }

    /** Open-circuit voltage of a cell whose plates are charged to {@code level}, 0 to 1. */
    public double openCircuitVolts(double level) {
        double h3 = level * level * level;
        return emptyVolts + slopeVolts * level + topVolts * h3 * h3;
    }

    /** Whether flat cells lose capacity to hard sulphate. */
    public boolean sulphates() {
        return sulphation > 0;
    }

    /** Freezing point of the electrolyte at a state of charge, &deg;C: charging makes the acid stronger. */
    public double freezingPoint(double charge) {
        return freezesFlat - freezesFullDrop * charge * charge * Math.sqrt(charge);
    }
}
