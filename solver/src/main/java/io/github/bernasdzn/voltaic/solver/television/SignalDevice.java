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
package io.github.bernasdzn.voltaic.solver.television;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.grid.Device;

/**
 * The signal sockets of a camera, a transmitter, a set or an aerial: pairs of terminals with 75 ohms behind them. A picture
 * changes three hundred thousand times a second, a thousand times too fast to solve a base's wiring for each value, and there
 * is no need: wires, switches and sockets are plain resistances to it, so whatever comes out of one socket reaches another
 * scaled by one number, which the network is asked for whenever something on it has changed
 * ({@link io.github.bernasdzn.voltaic.solver.grid.Network#preparedTransfer}). Two sets on one line each get their share of
 * it, a relay picks one camera of several, and two cameras on one line show through each other.
 */
public final class SignalDevice extends Device {
    /** What a socket is for. A picture signal and a carrier don't make sense of each other. */
    public enum Port {
        /** Gives picture and sound. */
        PICTURE_OUT,
        /** Takes them. */
        PICTURE_IN,
        /** A transmitter's output. */
        CARRIER_OUT,
        /** A set's aerial socket. */
        CARRIER_IN,
        /** An aerial's feeder, which does either. */
        AERIAL;

        boolean feeds(Port in) {
            return this == PICTURE_OUT ? in == PICTURE_IN : this == CARRIER_OUT ? in == CARRIER_IN || in == AERIAL
                : this == AERIAL && in == CARRIER_IN;
        }
    }

    private final Port[] ports;
    private final PictureSource[] sources;
    private float[] field;
    private double mean;

    public SignalDevice(long id, Port... ports) {
        super(id);
        this.ports = ports.clone();
        sources = new PictureSource[ports.length];
    }

    public Port port(int i) {
        return ports[i];
    }

    public Port[] ports() {
        return ports.clone();
    }

    @Override
    public int terminalCount() {
        return 2 * ports.length;
    }

    @Override
    public Domain domain() {
        return Domain.ANY;
    }

    @Override
    public boolean hearsSwings() {
        return false;
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        for (int i = 0; i < ports.length; i++) {
            int a = t[2 * i], b = t[2 * i + 1];
            if (ports[i] == Port.PICTURE_OUT) {
                int x = circuit.addNode();
                sources[i] = circuit.add(new PictureSource(b, x));
                sources[i].play(null, 2 * mean);
                circuit.add(new Resistor(x, a, Standard.OHMS));
            } else {
                circuit.add(new Resistor(a, b, Standard.OHMS));
            }
        }
    }

    /**
     * What its picture output gives for the next tick, as volts across a matched line; null for nothing. Between ticks only.
     * The array must not change until the tick after.
     */
    public void give(float[] volts) {
        field = volts;
        double sum = 0;
        if (volts != null) {
            for (float v : volts) {
                sum += v;
            }
            sum /= volts.length;
        }
        mean = sum;
    }

    @Override
    protected void beforeStep(double dt) {
        for (PictureSource s : sources) {
            if (s != null) {
                boolean play = field != null && network().tapped();
                if (play) {
                    float[] emf = new float[field.length];
                    for (int i = 0; i < emf.length; i++) {
                        emf[i] = 2 * field[i];
                    }
                    s.play(emf, 2 * mean);
                } else {
                    s.play(null, 2 * mean);
                }
            }
        }
    }

    /**
     * How much of what socket {@code out} of {@code from} gives into a matched line reaches socket {@code in} here: 1 for a
     * pair joined by good wire and nothing else on it, 0 for none. The network must have been prepared.
     */
    public double share(int in, SignalDevice from, int out) {
        if (from == this || from.network() == null || from.network() != network() || !from.ports[out].feeds(ports[in])) {
            return 0;
        }
        double ohms = network().preparedTransfer(from, out, this, in);
        // both ends' 75 ohms in parallel are what a unit current meets on a matched line
        return Double.isNaN(ohms) || Math.abs(ohms) < 1e-6 ? 0 : ohms / (Standard.OHMS / 2);
    }
}
