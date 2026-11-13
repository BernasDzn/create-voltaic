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
package io.github.bernasdzn.voltaic.solver.grid;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.ac.AcCircuit;

/**
 * Something electrical placed in the world, such as a dynamo or a lamp,
 * identified by a {@code long} (the mod uses {@code BlockPos.asLong()}).
 *
 * <p>A device outlives the circuits it is part of: whenever its network is
 * rebuilt, {@link #build} creates fresh solver elements, and the device restores
 * any persistent state (charge, temperature, a blown fuse) into them.
 *
 * <p><b>Threading.</b> {@link #build} and {@link #afterStep} may run on a solver
 * thread. Inputs (setters) and readouts must only be used from the game thread
 * between {@link ElectricalGrid#beginTick()} and {@link ElectricalGrid#endTick},
 * when no solve is in flight.
 */
public abstract class Device {
    /**
     * Which kind of network a device works in. A network with any {@link #AC}
     * device is solved as AC; one that mixes {@link #DC} and {@link #AC} devices
     * is a fault and is not solved at all. {@link #ANY} devices (resistors, lamps,
     * switches, fuses, meters, junctions) work in either.
     */
    public enum Domain {
        DC, AC, ANY
    }

    private final long id;
    Network network;

    protected Device(long id) {
        this.id = id;
    }

    public final long id() {
        return id;
    }

    public abstract int terminalCount();

    /** Creates this device's elements. {@code terminalNodes[i]} is the circuit node of terminal i. */
    protected abstract void build(Circuit circuit, int[] terminalNodes);

    /** Called after each converged step: copy out state and readouts that must survive a rebuild. */
    protected void afterStep(double dt) {}

    /** The kind of network this device works in. */
    public Domain domain() {
        return Domain.DC;
    }

    /** Creates this device's AC elements. Must be overridden by {@link Domain#AC} and {@link Domain#ANY} devices. */
    protected void buildAc(AcCircuit circuit, int[] terminalNodes) {
        throw new UnsupportedOperationException(getClass().getSimpleName() + " does not work on AC");
    }

    /** Called after each AC solve, like {@link #afterStep}. */
    protected void afterAcStep(double dt) {}

    /**
     * For a machine that sets the frequency of an AC network (an alternator): its
     * frequency in hertz, or NaN if it doesn't set one. The network runs at the
     * mean of its sources' frequencies, weighted by {@link #frequencyWeight()}.
     */
    public double sourceFrequency() {
        return Double.NaN;
    }

    /** Weight of {@link #sourceFrequency()}, normally the machine's rating in VA. */
    public double frequencyWeight() {
        return 1;
    }

    /**
     * Number of ports. A port is a (positive, negative) pair of terminals that a
     * two-conductor cable plugs into. By default terminals pair up in order.
     */
    public int portCount() {
        return terminalCount() / 2;
    }

    /** Terminal index of the positive conductor of {@code port}. */
    public int positiveTerminal(int port) {
        return port * 2;
    }

    /** Terminal index of the negative conductor of {@code port}. */
    public int negativeTerminal(int port) {
        return port * 2 + 1;
    }

    /** The network this device currently belongs to, or null before the first tick. */
    public Network network() {
        return network;
    }

    public Terminal terminal(int index) {
        if (index < 0 || index >= terminalCount()) {
            throw new IndexOutOfBoundsException("terminal " + index);
        }
        return new Terminal(id, index);
    }
}
