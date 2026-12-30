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
package io.github.bernasdzn.voltaic.solver.grid.device;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.solar.Sky;
import io.github.bernasdzn.voltaic.solver.solar.SolarCells;

/**
 * A solar panel of one square metre: {@link SolarCells} behind glass, under a {@link Sky}, turned some way and perhaps partly
 * in the shade. In full light at 25 &deg;C it gives 200 W at 37 V. Terminal 0 is positive.
 *
 * <p>The light it doesn't turn into electricity warms it, and the air cools it again. A current far beyond what its cells can
 * make, from a battery the wrong way round or a much higher voltage, burns its bypass diodes: then it is an open circuit.
 */
public class SolarPanelDevice extends TwoTerminalDevice<SolarCells> {
    /** Rated output, watts. */
    public static final double WATTS = 200;
    /** Of the light that falls on it, what becomes heat or electricity. */
    private static final double ABSORBS = 0.92;
    /** W/K to the air from both faces, and J/K of its glass and cells. */
    private static final double COOLING = 28, HEAT_CAPACITY = 4000;
    /** Amps that its bypass diodes carry without end, and seconds that they take to heat up. */
    private static final double DIODE_AMPS = 12, DIODE_SECONDS = 4;

    private Sky sky = Sky.NONE;
    private double nx, ny = 1, nz;
    private final double[] sun = {1, 1, 1};
    private double open = 1;
    private double lamps;
    private double air = 20;

    private final double[] light = new double[SolarCells.STRIPS];
    private double temperature = Double.NaN;
    private double diodes;
    private boolean burnt;
    private double peak = Double.NaN;

    public SolarPanelDevice(long id) {
        super(id);
    }

    @Override
    protected SolarCells createElement(Circuit circuit, int a, int b) {
        SolarCells cells = circuit.add(new SolarCells(a, b));
        shine(cells);
        return cells;
    }

    // ---- what the world does to it ------------------------------------------------------

    /** The sky as it is now. Game thread, between ticks, as for all of these. */
    public void setSky(Sky sky) {
        this.sky = sky;
        lit();
    }

    /** Which way it faces: a unit vector, x to the east, y up, z to the south. */
    public void setAspect(double nx, double ny, double nz) {
        this.nx = nx;
        this.ny = ny;
        this.nz = nz;
        lit();
    }

    /** What reaches it past the things around: of the sun's own light on strip {@code k}, and of the open sky, 0 to 1. */
    public void setShade(int k, double sun) {
        this.sun[k] = sun;
        lit();
    }

    public void setOpenSky(double share) {
        open = share;
        lit();
    }

    /** What lamps and fires around it add, W/m&sup2;. */
    public void setLamps(double light) {
        lamps = light;
        lit();
    }

    /** Temperature of the air, &deg;C. */
    public void setAir(double celsius) {
        air = celsius;
        if (Double.isNaN(temperature)) {
            temperature = celsius;
        }
    }

    /** What it was saved with. */
    public void restore(double temperature, boolean burnt) {
        this.temperature = temperature;
        this.burnt = burnt;
        lit();
    }

    /** New bypass diodes. */
    public void repair() {
        burnt = false;
        diodes = 0;
        lit();
    }

    private void lit() {
        for (int k = 0; k < light.length; k++) {
            light[k] = sky.on(nx, ny, nz, sun[k], open) + lamps;
        }
        peak = Double.NaN;
        if (element != null) {
            shine(element);
        }
    }

    private void shine(SolarCells cells) {
        cells.setTemperature(temperature());
        for (int k = 0; k < light.length; k++) {
            cells.setLight(k, light[k]);
        }
        cells.setOpen(burnt);
    }

    @Override
    protected void afterStep(double dt) {
        super.afterStep(dt);
        double t = temperature();
        temperature = (t + dt * (ABSORBS * light() + power() + COOLING * air) / HEAT_CAPACITY) / (1 + dt * COOLING / HEAT_CAPACITY);
        double i = current() / DIODE_AMPS;
        diodes += dt / DIODE_SECONDS * (i * i - diodes);
        if (diodes > 1 && !burnt) {
            burnt = true;
        }
        shine(element);
    }

    // ---- readings -----------------------------------------------------------------------

    /** The light on it, W/m&sup2;: the mean of its strips. */
    public double light() {
        return (light[0] + light[1] + light[2]) / 3;
    }

    /** What would fall on it with nothing in the way, W/m&sup2;. */
    public double unshadedLight() {
        return sky.on(nx, ny, nz, 1, 1) + lamps;
    }

    public Sky sky() {
        return sky;
    }

    /** Of the sun's own light, what reaches strip {@code k}, 0 to 1. */
    public double shade(int k) {
        return sun[k];
    }

    public double openSky() {
        return open;
    }

    public double lamps() {
        return lamps;
    }

    public double[] aspect() {
        return new double[] {nx, ny, nz};
    }

    /** Of the cells, &deg;C. */
    public double temperature() {
        return Double.isNaN(temperature) ? air : temperature;
    }

    public double air() {
        return air;
    }

    public boolean isBurnt() {
        return burnt;
    }

    /** Watts it gives. */
    public double outputPower() {
        return -power();
    }

    /** The most it could give now if the load were right, watts. */
    public double peakPower() {
        if (Double.isNaN(peak)) {
            peak = burnt ? 0 : probe().peakWatts();
        }
        return peak;
    }

    public double openCircuitVolts() {
        return burnt ? 0 : probe().openCircuitVolts();
    }

    /** Cells like its own that no circuit is waiting for. */
    private SolarCells probe() {
        SolarCells cells = new SolarCells(0, 1);
        shine(cells);
        return cells;
    }

    @Override
    public boolean hearsSwings() {
        return false;
    }
}
