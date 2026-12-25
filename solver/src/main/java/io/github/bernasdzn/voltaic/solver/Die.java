/*
 * Create: Voltaic - realistic electricity for Create
 * Copyright (C) 2026 BernasDzn and contributors
 *
 * Portions derived from CircuitJS1, Copyright (C) Paul Falstad and Iain Sharp,
 * https://github.com/sharpie7/circuitjs1, licensed GPL-2.0-or-later.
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
package io.github.bernasdzn.voltaic.solver;

import java.util.Arrays;

/**
 * What is etched on a big chip: thousands of transistors and the capacitance of the nodes between them, wired to the
 * circuit only through the chip's pads. A circuit it is added to ({@link Circuit#addDie}) solves it from edge to edge
 * (see {@link SwitchedGates}), so it never sees a transistor of it in its matrix.
 *
 * <p>A die doesn't change once it is made, and every chip of its kind can share it.
 */
public final class Die {
    public static final int GROUND = 0, SUPPLY = 1;

    final SwitchedGates.Net net;
    /** The die's nodes that the pads are on, in the order they were made. */
    final int[] ports;
    /** Whether the die sets the port; the others, the pads do. */
    final boolean[] driven;

    private Die(Builder b) {
        net = b.net;
        ports = b.ports.toArray();
        driven = new boolean[ports.length];
        for (int k = 0; k < ports.length; k++) {
            driven[k] = !net.given.get(ports[k]);
        }
    }

    public int transistors() {
        return net.gate.size;
    }

    public int nodes() {
        return net.nodes;
    }

    public int ports() {
        return ports.length;
    }

    /** Whether the die sets port {@code k}. */
    public boolean isDriven(int k) {
        return driven[k];
    }

    /** Bytes of memory {@code k} (of those the die has, in the order they were made). */
    public int memoryBytes(int k) {
        SwitchedGates.Store s = net.stores.get(k);
        return s.words * s.bits / 8;
    }

    /** Lays out a die. */
    public static final class Builder {
        private final SwitchedGates.Net net = new SwitchedGates.Net();
        private final SwitchedGates.IntList ports = new SwitchedGates.IntList();

        public Builder() {
            net.vcc = net.node(0, true);
        }

        /** A node with {@code farads} against ground, at the supply when the power comes on if {@code high}. */
        public int node(double farads, boolean high) {
            return net.node(farads, high);
        }

        public void transistor(boolean pChannel, int gate, int drain, int source, double threshold, double beta, double lambda) {
            net.transistor(pChannel, gate, drain, source, beta, threshold, lambda, 0);
        }

        /** Makes {@code node} a port that the pads set; returns the port's number. */
        public int in(int node) {
            net.given.set(node);
            return out(node);
        }

        /** Makes {@code node} a port that the die sets; returns the port's number. */
        public int out(int node) {
            ports.add(node);
            return ports.size - 1;
        }

        /**
         * A memory of {@code words} words, of which one at a time is joined to its columns.
         *
         * @param address nodes that number the word, lowest bit first
         * @param enable  the node that opens the addressed row while it is high
         * @param match   by slot (two rows can be on the way at once): the input of the row's gate that says its word is the one addressed
         * @param line    by slot: the word line the row's gate drives
         * @param cell    by slot and bit: the cell's node, or in a read-only memory the gate of its transistor
         * @param mirror  by slot and bit: the cell's other node; null in a read-only memory
         * @return the memory's number
         */
        public int memory(int words, int[] address, int enable, int[] match, int[] line, int[][] cell, int[][] mirror) {
            net.stores.add(new SwitchedGates.Store(words, cell[0].length, address, enable, match, line, cell, mirror));
            return net.stores.size() - 1;
        }

        /** Says that {@code node}, one that the pads set, stands at a voltage in between and hardly moves against the supply: a current source's gate. */
        public void held(int node) {
            net.held.set(node);
        }

        /** Keeps {@code node} out of any cell: one of a ring, which has no rest. */
        public void apart(int node) {
            net.apart.set(node);
        }

        public Die build() {
            net.farads = Arrays.copyOf(net.farads, net.nodes);
            return new Die(this);
        }
    }
}
