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
package io.github.bernasdzn.voltaic.solver.lockstep;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Mosfet;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;

/**
 * Builds static CMOS logic transistor by transistor, as a board would: every gate is
 * real MOSFETs between the rails, with a load capacitance on its output that sets how
 * fast it switches.
 */
final class Cmos {
    static final double VDD = 5;
    static final double THRESHOLD = 1;
    static final double BETA = 1e-3;

    final Circuit circuit = new Circuit();
    final int vdd;
    final double load;
    int transistors;
    int[] counterBits;

    Cmos(double load) {
        this.load = load;
        vdd = circuit.addNode();
        circuit.add(new VoltageSource(Circuit.GROUND, vdd, VDD));
    }

    int node() {
        return circuit.addNode();
    }

    /** NAND of any number of inputs: P-channels in parallel to VDD, N-channels in series to ground. */
    int nandInto(int out, int... inputs) {
        int below = Circuit.GROUND;
        for (int i = inputs.length - 1; i >= 0; i--) {
            circuit.add(Mosfet.pChannel(inputs[i], out, vdd, THRESHOLD, BETA));
            int above = i == 0 ? out : node();
            circuit.add(Mosfet.nChannel(inputs[i], above, below, THRESHOLD, BETA));
            below = above;
            transistors += 2;
        }
        circuit.add(new Capacitor(out, Circuit.GROUND, load));
        return out;
    }

    int nand(int... inputs) {
        return nandInto(node(), inputs);
    }

    int inverter(int in) {
        return nand(in);
    }

    /** A positive-edge D flip-flop from six NAND gates (the 7474's), returning {Q, not Q}. */
    int[] dFlipFlop(int d, int clk) {
        int n1 = node(), n2 = node(), n3 = node(), n4 = node(), q = node(), qb = node();
        nandInto(n1, n4, n2);
        nandInto(n2, n1, clk);
        nandInto(n3, n2, clk, n4);
        nandInto(n4, n3, d);
        nandInto(q, n2, qb);
        nandInto(qb, n3, q);
        return new int[] {q, qb};
    }

    /** A ripple counter: each stage toggles (D = not Q) on the rising edge of the last stage's not Q. */
    int[] rippleCounter(int clk, int bits) {
        int[] q = new int[bits];
        int stageClock = clk;
        for (int b = 0; b < bits; b++) {
            // D is the stage's own not-Q, which only exists once the flip-flop is built:
            // build with a placeholder node, then tie it to not-Q with the gate that reads it
            int d = node();
            int[] ff = dFlipFlop(d, stageClock);
            // D follows not Q through two inverters' worth of delay (a buffer), as on a real board
            int buf = inverter(ff[1]);
            nandInto(d, buf);
            q[b] = ff[0];
            stageClock = ff[1];
        }
        return q;
    }

    int read(int[] bits) {
        int v = 0;
        for (int b = 0; b < bits.length; b++) {
            if (circuit.nodeVoltage(bits[b]) > VDD / 2) {
                v |= 1 << b;
            }
        }
        return v;
    }
}
