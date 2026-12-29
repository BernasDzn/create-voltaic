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
 * The condition of a battery: what it holds and what it has suffered. It outlives the circuit
 * the battery is in, and goes with the battery when it is carried off.
 */
public final class BatteryState {
    /** Water, as a share of a full filling, that just covers the plates. */
    public static final double PLATES_COVERED = 0.25;

    /** How full the surface of the plates is, and what lies deeper, each 0 to 1 of what it can hold now. */
    double near, deep;
    double temperature = 20;
    /** Capacity locked up in hard sulphate, 0 to 1. A long overcharge brings it back. */
    double sulphate;
    /** Capacity gone for good, 0 to 1. */
    double wear;
    /** Water in the cells, 0 to 1. */
    double water = 1;

    public BatteryState(double charge) {
        setCharge(charge);
    }

    private static double unit(double x) {
        return x > 0 ? Math.min(1, x) : 0;
    }

    /** Charges it evenly, surface and depth alike. */
    public void setCharge(double charge) {
        near = deep = unit(charge);
    }

    /** Restores the charge when the surface stands apart from the whole: {@code surface} is the level at the plates. */
    public void setCharge(double charge, double surface, Chemistry chemistry) {
        near = unit(surface);
        deep = unit((unit(charge) - chemistry.nearShare * near) / (1 - chemistry.nearShare));
    }

    /** Restores what it has suffered. */
    public void setCondition(double sulphate, double wear, double water) {
        this.sulphate = unit(sulphate);
        this.wear = unit(wear);
        this.water = unit(water);
    }

    public void setTemperature(double celsius) {
        this.temperature = celsius;
    }

    /** Charge held, 0 to 1 of what it can hold now. */
    public double charge(Chemistry c) {
        return c.nearShare * near + (1 - c.nearShare) * deep;
    }

    /** Charge at the surface of the plates, 0 to 1: what a heavy load finds at once. */
    public double surfaceCharge() {
        return near;
    }

    /** &deg;C. */
    public double temperature() {
        return temperature;
    }

    /** Capacity locked up in hard sulphate, 0 to 1. */
    public double sulphate() {
        return sulphate;
    }

    /** Capacity gone for good, 0 to 1. */
    public double wear() {
        return wear;
    }

    /** Water in the cells, 0 to 1. */
    public double water() {
        return water;
    }

    /** Pours in {@code share} of a full filling. */
    public void addWater(double share) {
        water = unit(water + share);
    }

    /** How much of the plates is under the electrolyte, 0 to 1. */
    public double wetted() {
        return Math.min(1, water / PLATES_COVERED);
    }

    /** Capacity it still has, 0 to 1 of a new one's. */
    public double health() {
        return (1 - sulphate) * (1 - wear);
    }

    /** What it can hold now, 0 to 1 of a new one: never quite nothing, so the arithmetic holds. */
    double usable() {
        return Math.max(0.01, health());
    }

    /** New plates, uncharged. The water stays. */
    public void replate() {
        sulphate = 0;
        wear = 0;
        near = deep = 0;
    }
}
