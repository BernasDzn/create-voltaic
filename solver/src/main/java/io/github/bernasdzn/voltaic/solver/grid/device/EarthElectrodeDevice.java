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
import io.github.bernasdzn.voltaic.solver.element.EarthGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Earthing;
import io.github.bernasdzn.voltaic.solver.grid.Signal;

import java.util.List;

/**
 * An earth electrode: a rod driven into the ground, joining its terminal to the earth itself
 * (every network's ground node) through the soil. Its resistance is the soil's: what the rod
 * goes through ({@linkplain #setSoil resistivity and depth}, which the world supplies) and,
 * when a network has several, how close together they are ({@link EarthGrid}).
 *
 * <p>Terminal 0 is the rod's clamp; terminal 1 is unused (it pairs with 0 as a port).
 */
public class EarthElectrodeDevice extends Device {
    /** Shortest rod: a stake wedged into rock or a crack. */
    public static final double MIN_LENGTH = 0.25;

    private double x, y, z;
    private double length = 1.5;
    private double resistivity = 100;
    private int node;
    private EarthGrid grid;
    private int index;
    private Signal current;
    private Signal rise;
    // readouts
    private double currentReading;
    private double riseReading;
    private double peakCurrent;

    public EarthElectrodeDevice(long id) {
        super(id);
    }

    @Override
    public int terminalCount() {
        return 2;
    }

    @Override
    public Domain domain() {
        return Domain.ANY;
    }

    @Override
    public boolean hearsSwings() {
        return false;
    }

    /**
     * Where the rod is (its top, metres) and what it is in: its driven length (m) and the
     * soil's effective resistivity along it (Ω·m). Rebuilds the soil's resistance if it changed.
     */
    public void setSoil(double x, double y, double z, double length, double resistivity) {
        if (!(resistivity > 0) || !Double.isFinite(resistivity)) {
            throw new IllegalArgumentException("bad resistivity " + resistivity);
        }
        length = Math.max(MIN_LENGTH, length);
        boolean moved = x != this.x || y != this.y || z != this.z || length != this.length
            || resistivity != this.resistivity;
        this.x = x;
        this.y = y;
        this.z = z;
        this.length = length;
        this.resistivity = resistivity;
        if (moved && grid != null) {
            grid.setResistance(resistanceMatrix(electrodes));
        }
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double z() {
        return z;
    }

    /** Driven length of the rod, m. */
    public double length() {
        return length;
    }

    /** Effective resistivity of the soil along the rod, Ω·m. */
    public double resistivity() {
        return resistivity;
    }

    /** The rod's own resistance to remote earth, ohms. */
    public double resistance() {
        return Earthing.rodResistance(resistivity, length, Earthing.ROD_RADIUS);
    }

    /**
     * Resistance to remote earth of every electrode in this one's network joined together
     * (they share soil, so it is more than their parallel value); its own if it is alone.
     */
    public double networkResistance() {
        return grid == null ? resistance() : grid.combinedResistance();
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        node = t[0];
        grid = null;
        current = measure(() -> grid == null ? 0 : grid.current(index));
        rise = measure(() -> circuit.nodeVoltage(node));
    }

    private List<EarthElectrodeDevice> electrodes = List.of();

    /** Joins a network's electrodes to the earth through their soil (called once they are built). */
    public static void joinSoil(Circuit circuit, List<EarthElectrodeDevice> electrodes) {
        if (electrodes.isEmpty()) {
            return;
        }
        int[] nodes = new int[electrodes.size()];
        for (int i = 0; i < nodes.length; i++) {
            nodes[i] = electrodes.get(i).node;
        }
        EarthGrid g = circuit.add(new EarthGrid(nodes, resistanceMatrix(electrodes)));
        for (int i = 0; i < nodes.length; i++) {
            EarthElectrodeDevice e = electrodes.get(i);
            e.grid = g;
            e.index = i;
            e.electrodes = electrodes;
        }
    }

    static double[][] resistanceMatrix(List<EarthElectrodeDevice> es) {
        int n = es.size();
        double[][] r = new double[n][n];
        for (int i = 0; i < n; i++) {
            EarthElectrodeDevice a = es.get(i);
            r[i][i] = a.resistance();
            for (int j = 0; j < i; j++) {
                EarthElectrodeDevice b = es.get(j);
                double rho = Math.sqrt(a.resistivity * b.resistivity);
                // depths are measured down from a common level: the higher top
                double ref = Math.max(a.y, b.y);
                double m = Earthing.mutualResistance(rho, ref - a.y, a.length, a.x, a.z, ref - b.y, b.length, b.x, b.z);
                // two rods never share more than the smaller one's own resistance
                m = Math.min(m, 0.999 * Math.min(r[i][i], es.get(j).resistance()));
                r[i][j] = m;
                r[j][i] = m;
            }
        }
        return r;
    }

    @Override
    protected void afterStep(double dt) {
        currentReading = current.rms();
        riseReading = rise.rms();
        peakCurrent = current.peak();
    }

    /** RMS current flowing into the earth through this rod over the last tick, amps. */
    public double earthCurrent() {
        return currentReading;
    }

    /** Peak current into the earth over the last tick, amps. */
    public double peakEarthCurrent() {
        return peakCurrent;
    }

    /** RMS voltage of the rod over remote earth over the last tick (earth potential rise), volts. */
    public double potentialRise() {
        return riseReading;
    }
}
