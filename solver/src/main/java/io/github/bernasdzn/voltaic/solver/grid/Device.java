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

import java.util.function.DoubleSupplier;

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
     * What a device is meant for: {@link #DC} (a battery, a dynamo, an electrolytic
     * cell), {@link #AC} (an alternator, a transformer) or {@link #ANY}. It is a label
     * for players and tools only: every network is solved in the time domain, so AC
     * and DC devices may share one, and do what they physically would (a transformer
     * fed DC saturates and draws a heavy current; a DC motor on AC hums and barely turns).
     */
    public enum Domain {
        DC, AC, ANY
    }

    private final long id;
    Network network;
    private Frame frame;

    protected Device(long id) {
        this.id = id;
    }

    public final long id() {
        return id;
    }

    public abstract int terminalCount();

    /** Creates this device's elements. {@code terminalNodes[i]} is the circuit node of terminal i. */
    protected abstract void build(Circuit circuit, int[] terminalNodes);

    /** Called while the network is built, once its wires have their elements too: for what slides along them. */
    protected void wiresBuilt(Circuit circuit) {}

    /**
     * Called after each tick's solve with the simulated time it covered: copy out
     * state and readouts that must survive a rebuild.
     */
    protected void afterStep(double dt) {}

    /**
     * Called once all devices have had their {@link #afterStep}, with the network as it will stand
     * until the next tick, on the thread that solved it: work out here what the game would else
     * have to wait for. Only for devices that {@link #looksAtNetwork}.
     */
    protected void lookAtNetwork() {}

    /** Whether {@link #lookAtNetwork} should be called. */
    protected boolean looksAtNetwork() {
        return false;
    }

    /** Called before each tick's solve, with the tick's length: apply inputs. */
    protected void beforeStep(double dt) {}

    /**
     * Whether {@link #subStep} should be called after every sub-step of the solve (an
     * oscilloscope recording a waveform). Off by default: it costs time on every step.
     */
    protected boolean samplesSubSteps() {
        return false;
    }

    /** Called after every accepted sub-step if {@link #samplesSubSteps}, with the grid's time. */
    protected void subStep(double time, double dt) {}

    /**
     * Devices wired to this one inside the block, without a cable (the two halves of a
     * rectifier). They always share its network, and {@link #build} may reach their
     * terminals with {@link #terminalNodesOf}.
     */
    public Device[] linkedDevices() {
        return NO_DEVICES;
    }

    private static final Device[] NO_DEVICES = new Device[0];

    /**
     * Whether any wire lands on one of this device's {@code terminals}, from inside
     * {@link #build} (a machine leaves its internal field links in only while its field
     * terminals are free, as the links on a real terminal board come off to wire the field).
     */
    protected final boolean wired(int... terminals) {
        for (Connection c : network.connections()) {
            for (Terminal t : new Terminal[] {c.a(), c.b()}) {
                if (t.device() == id) {
                    for (int k : terminals) {
                        if (t.index() == k) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    /** The circuit nodes of another device's terminals, from inside {@link #build}. */
    protected final int[] terminalNodesOf(Device other) {
        return network.nodesOf(other);
    }

    /**
     * A quantity to measure over every sub-step (mean, true RMS, peak, fundamental),
     * from inside {@link #build}. Its readings are ready in {@link #afterStep}.
     */
    protected final Signal measure(DoubleSupplier source) {
        if (network == null || !network.isBuilding()) {
            throw new IllegalStateException("measure() belongs in build()");
        }
        return network.newSignal(source);
    }

    /** A wattmeter on a voltage and a current, from inside {@link #build}. */
    protected final PowerMeter measurePower(DoubleSupplier voltage, DoubleSupplier current) {
        if (network == null || !network.isBuilding()) {
            throw new IllegalStateException("measurePower() belongs in build()");
        }
        return network.newPowerMeter(voltage, current);
    }

    /** The kind of network this device works in. */
    public Domain domain() {
        return Domain.DC;
    }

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

    /**
     * Whether it may do anything with what a board's output plays within a tick (audio, an
     * edge's shape) beyond the tick's mean: a loudspeaker, a load, a board without chips
     * taking it on an input. Sources, switches, lamps, meters and chip boards don't. A board
     * plays its output finely only into a network with something that does (or a scope on it).
     */
    public boolean hearsSwings() {
        return true;
    }

    /**
     * Whether what it puts on {@code terminal} may be millivolts that count (a tape head). The network then
     * never leaves that terminal, or what wires join it to, out of a solve for hardly moving.
     */
    public boolean isFaint(int terminal) {
        return false;
    }

    /**
     * Whether sound goes through it now that is heard elsewhere in the network, within the network's own solve: its
     * steps are then made to end where samples do (a telephone off its hook).
     */
    public boolean carriesSound() {
        return false;
    }

    // ---- frame ----------------------------------------------------------------

    /**
     * The machine's metal frame, or null if it has none. A framed device has one more
     * terminal than {@link #terminalCount}: its earth terminal, at index {@link #frameTerminal}.
     * Use {@link ElectricalGrid#fitFrame} to give a device in a grid a frame.
     */
    public final Frame frame() {
        return frame;
    }

    final void setFrame(Frame frame) {
        this.frame = frame;
    }

    /** Index of the frame's earth terminal (one past the device's own terminals). */
    public final int frameTerminal() {
        return terminalCount();
    }

    /** Every terminal, the frame's included. */
    public final int allTerminals() {
        return terminalCount() + (frame == null ? 0 : 1);
    }

    /** The network this device currently belongs to, or null before the first tick. */
    public Network network() {
        return network;
    }

    public Terminal terminal(int index) {
        if (index < 0 || index >= allTerminals()) {
            throw new IndexOutOfBoundsException("terminal " + index);
        }
        return new Terminal(id, index);
    }
}
