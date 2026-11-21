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
import io.github.bernasdzn.voltaic.solver.element.SignalSource;
import io.github.bernasdzn.voltaic.solver.element.Waveform;

/**
 * A creative test source: a {@link SignalSource} (any {@link Waveform}, an output
 * resistance, an output relay and keying). The creative DC supply, AC supply, function
 * generator and RF signal generator are all this with different controls. Terminal 0 is
 * positive, 1 negative; readings follow {@link TwoTerminalDevice}, so {@link #power()} is
 * negative while it delivers.
 *
 * <p>An alternating source sets its network's frequency (for meters and the fundamental)
 * with weight {@link #frequencyWeight()}: give a stiff mains source a large one so a
 * small generator beside it doesn't pull the reference.
 */
public class SignalSourceDevice extends TwoTerminalDevice<SignalSource> {
    private Waveform waveform;
    private double resistance;
    private boolean connected = true;
    private boolean keyed = true;
    private double keyRamp = 0.005;
    private double weight = 1;
    private final Domain domain;

    public SignalSourceDevice(long id, Waveform waveform, double resistance, Domain domain) {
        super(id);
        this.waveform = waveform.copy();
        this.resistance = resistance;
        this.domain = domain;
    }

    @Override
    public Domain domain() {
        return domain;
    }

    public Waveform waveform() {
        return waveform.copy();
    }

    public void setWaveform(Waveform w) {
        waveform = w.copy();
        if (element != null) {
            element.setWaveform(waveform);
        }
    }

    public double resistance() {
        return resistance;
    }

    public void setResistance(double r) {
        resistance = r;
        if (element != null) {
            element.setResistance(r);
        }
    }

    public boolean isConnected() {
        return connected;
    }

    /** Closes or opens the output relay (open: an open circuit). */
    public void setConnected(boolean c) {
        connected = c;
        if (element != null) {
            element.setConnected(c);
        }
    }

    public boolean isKeyed() {
        return keyed;
    }

    /** Keys the waveform on or off with a raised-cosine fade (the output stays connected). */
    public void setKeyed(boolean k) {
        keyed = k;
        if (element != null) {
            element.setKeyed(k);
        }
    }

    public double keyRamp() {
        return keyRamp;
    }

    public void setKeyRamp(double seconds) {
        keyRamp = seconds;
        if (element != null) {
            element.setKeyRamp(seconds);
        }
    }

    public void setFrequencyWeight(double w) {
        weight = Math.max(1e-9, w);
    }

    @Override
    public double frequencyWeight() {
        return weight;
    }

    @Override
    public double sourceFrequency() {
        return connected && keyed && waveform.isAlternating() ? waveform.frequency : Double.NaN;
    }

    @Override
    protected SignalSource createElement(Circuit circuit, int a, int b) {
        SignalSource s = circuit.add(new SignalSource(a, b, waveform, resistance, network().time()));
        s.setConnected(connected);
        s.setKeyRamp(keyRamp);
        s.forceKeyed(keyed);
        return s;
    }

    /** Power delivered to the network over the last tick, watts. */
    public double outputPower() {
        return -power();
    }

    /** Nothing it does follows audio: a source. */
    @Override
    public boolean hearsSwings() {
        return false;
    }
}
