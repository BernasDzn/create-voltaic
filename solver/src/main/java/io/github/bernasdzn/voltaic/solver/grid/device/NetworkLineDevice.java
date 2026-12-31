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
import io.github.bernasdzn.voltaic.solver.element.LineTap;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.PowerMeter;
import io.github.bernasdzn.voltaic.solver.grid.TakesTurns;
import java.util.List;

/** The two screws of a computer's network port, where its cable comes in (see {@link LineTap}). It doesn't matter which wire is on which. */
public final class NetworkLineDevice extends Device implements TakesTurns {
    /** More volts than any port puts there: something that is no computer is on the line. */
    private static final double FOREIGN = 2 * LineTap.VOLTS;
    /** The highest number a station may have; none has 0, which is everybody. */
    public static final int STATIONS = 99;

    private final LineTap.Line line = new LineTap.Line();
    private PowerMeter meter;
    private double volts;
    private boolean shared;
    private int station = 1;

    public NetworkLineDevice(long id) {
        super(id);
    }

    @Override
    public int terminalCount() {
        return 2;
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        LineTap tap = circuit.add(new LineTap(t[0], t[1], line));
        meter = measurePower(tap::voltageDiff, tap::current);
    }

    @Override
    protected void afterStep(double dt) {
        volts = meter.voltage().rms();
    }

    /** The number others know its computer by, from 1 on. */
    public int station() {
        return station;
    }

    public void setStation(int number) {
        station = Math.max(1, Math.min(STATIONS, number));
    }

    /** RMS volts on the line over the last tick. */
    public double volts() {
        return volts;
    }

    /** Whether what is on the line can't come from any port. */
    public boolean isForeign() {
        return volts > FOREIGN;
    }

    /** Whether it puts something on the line just now. */
    public boolean sends() {
        return line.sends();
    }

    /** Has it send that in the turn it has been given. */
    public void send(List<LineTap.Change> changes) {
        line.send(changes);
    }

    /** What it heard in its last turn. */
    public List<LineTap.Change> takeHeard() {
        return line.takeHeard();
    }

    /** Says whether another computer is on the same line: by itself it has nobody to keep step with. */
    public void share(boolean shared) {
        this.shared = shared;
    }

    @Override
    public boolean isRunning() {
        return shared;
    }

    @Override
    public void letRun(double seconds) {
        line.letRun(seconds);
    }

    @Override
    public double toRun() {
        return line.toRun();
    }

    @Override
    public boolean hearsSwings() {
        return false;
    }

    @Override
    public Domain domain() {
        return Domain.ANY;
    }
}
