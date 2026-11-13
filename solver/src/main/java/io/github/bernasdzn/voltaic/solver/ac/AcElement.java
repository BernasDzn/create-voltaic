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
package io.github.bernasdzn.voltaic.solver.ac;

/**
 * An element of an {@link AcCircuit}. AC networks are solved in the frequency
 * domain: every quantity is an RMS phasor at the circuit's frequency, and the
 * whole system is stamped and solved once per step. Elements whose behaviour
 * depends on operating point (a lamp's filament, a motor's slip, a rectifier's
 * load) update their parameters in {@link #stepFinished} from the last solution,
 * which settles over a few ticks.
 *
 * <p>Sign convention as in the DC solver: {@link #current()} flows through the
 * element from terminal 0 to terminal 1, and {@link #power()} is the complex power
 * absorbed, so its real part is negative for a source delivering power.
 */
public abstract class AcElement {
    private final int[] terminals;
    private int[] nodes;
    private int[] voltageSources;
    private AcCircuit circuit;

    protected AcElement(int... terminals) {
        this.terminals = terminals.clone();
    }

    protected int internalNodeCount() {
        return 0;
    }

    protected int voltageSourceCount() {
        return 0;
    }

    final void attach(AcCircuit circuit, int[] internal, int[] vs) {
        if (this.circuit != null) {
            throw new IllegalStateException("element already belongs to a circuit");
        }
        this.circuit = circuit;
        nodes = new int[terminals.length + internal.length];
        System.arraycopy(terminals, 0, nodes, 0, terminals.length);
        System.arraycopy(internal, 0, nodes, terminals.length, internal.length);
        voltageSources = vs;
    }

    final int[] terminals() {
        return terminals;
    }

    final int[] voltageSourceNumbers() {
        return voltageSources;
    }

    /** Stamps this element. Called before every solve. */
    protected abstract void stamp(AcStamper s);

    /** Receives the solved current of voltage source {@code index}. */
    protected void setVoltageSourceCurrent(int index, Complex current) {}

    /** Called after a successful solve: update state that depends on the operating point. */
    protected void stepFinished(double dt) {}

    protected final int node(int i) {
        return nodes[i];
    }

    protected final int vs(int i) {
        return voltageSources[i];
    }

    /** Solved phasor at local node {@code i}. */
    protected final Complex volts(int i) {
        return circuit == null ? Complex.ZERO : circuit.nodeVoltage(nodes[i]);
    }

    /** Angular frequency of the circuit, in rad/s. */
    protected final double omega() {
        return circuit == null ? 0 : 2 * Math.PI * circuit.frequency();
    }

    protected final double frequency() {
        return circuit == null ? 0 : circuit.frequency();
    }

    /** Current through the element from terminal 0 to terminal 1 (RMS phasor). */
    public abstract Complex current();

    public Complex voltageDiff() {
        return volts(0).minus(volts(1));
    }

    /** Complex power absorbed, S = V &middot; I*. Real part in watts, imaginary in VAr. */
    public Complex power() {
        return voltageDiff().times(current().conj());
    }
}
