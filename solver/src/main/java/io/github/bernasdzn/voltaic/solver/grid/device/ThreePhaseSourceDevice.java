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
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.PowerMeter;
import io.github.bernasdzn.voltaic.solver.grid.Signal;

/**
 * A creative three-phase supply: three sine sources in star, 120&deg; apart, each behind
 * its own output resistance, with the star point brought out as neutral.
 *
 * <p>Terminals: 0 = L1, 1 = N, 2 = L2, 3 = L3 (ports (L1, N) and (L2, L3), so a block's
 * terminal numbering lines up). {@code lineVoltage} is the RMS voltage between two lines;
 * each phase is that over &radic;3 to neutral. The sequence is L1, L2, L3 (each line lags
 * the one before by 120&deg;) unless {@link #setReversed reversed}.
 */
public class ThreePhaseSourceDevice extends Device {
    public static final int L1 = 0, N = 1, L2 = 2, L3 = 3;
    private static final int[] LINES = {L1, L2, L3};

    private double lineVoltage;
    private double frequency;
    private double phase;
    private double resistance;
    private boolean reversed;
    private boolean connected = true;
    private final SignalSource[] phases = new SignalSource[3];
    private final PowerMeter[] meters = new PowerMeter[3];
    private Signal lineSignal;
    private final double[] phaseVoltage = new double[3];
    private final double[] phaseCurrent = new double[3];
    private double measuredLineVoltage;
    private double power;
    private double reactivePower;

    public ThreePhaseSourceDevice(long id, double lineVoltage, double frequency, double phase, double resistance) {
        super(id);
        this.lineVoltage = lineVoltage;
        this.frequency = frequency;
        this.phase = phase;
        this.resistance = resistance;
    }

    @Override
    public int terminalCount() {
        return 4;
    }

    @Override
    public Domain domain() {
        return Domain.AC;
    }

    @Override
    public double sourceFrequency() {
        return connected && frequency > 0 && lineVoltage > 0 ? frequency : Double.NaN;
    }

    /** A stiff supply: it sets the frequency of anything it shares a network with. */
    @Override
    public double frequencyWeight() {
        return 1e9;
    }

    public double lineVoltage() {
        return lineVoltage;
    }

    public double frequency() {
        return frequency;
    }

    public double phase() {
        return phase;
    }

    public double resistance() {
        return resistance;
    }

    public boolean isReversed() {
        return reversed;
    }

    public boolean isConnected() {
        return connected;
    }

    /** Changes the settings; they take effect from the next step. */
    public void configure(double lineVoltage, double frequency, double phase, double resistance, boolean reversed,
                          boolean connected) {
        this.lineVoltage = lineVoltage;
        this.frequency = frequency;
        this.phase = phase;
        this.resistance = resistance;
        this.reversed = reversed;
        this.connected = connected;
        for (int k = 0; k < 3; k++) {
            if (phases[k] != null) {
                phases[k].setWaveform(wave(k));
                phases[k].setResistance(resistance);
                phases[k].setConnected(connected);
            }
        }
    }

    /** Phase k's waveform, k = 0, 1, 2 for L1, L2, L3. */
    Waveform wave(int k) {
        double shift = (reversed ? 1 : -1) * k * 2 * Math.PI / 3;
        return Waveform.sineRms(lineVoltage / Math.sqrt(3), frequency, phase + shift);
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        double origin = network().time();
        for (int k = 0; k < 3; k++) {
            SignalSource s = circuit.add(new SignalSource(t[LINES[k]], t[N], wave(k), resistance, origin));
            s.setConnected(connected);
            phases[k] = s;
            meters[k] = measurePower(s::voltageDiff, s::current);
        }
        SignalSource p1 = phases[0], p2 = phases[1];
        lineSignal = measure(() -> p1.voltageDiff() - p2.voltageDiff());
    }

    @Override
    protected void afterStep(double dt) {
        power = 0;
        reactivePower = 0;
        for (int k = 0; k < 3; k++) {
            phaseVoltage[k] = meters[k].voltage().reading();
            phaseCurrent[k] = meters[k].current().reading();
            power += meters[k].power();
            reactivePower += meters[k].reactivePower();
        }
        measuredLineVoltage = lineSignal.reading();
    }

    /** RMS voltage L1 to L2 over the last tick. */
    public double measuredLineVoltage() {
        return measuredLineVoltage;
    }

    /** RMS voltage of line k (0..2) to neutral. */
    public double phaseVoltage(int k) {
        return phaseVoltage[k];
    }

    /** RMS current out of line k (0..2). */
    public double phaseCurrent(int k) {
        return phaseCurrent[k];
    }

    /** Total power absorbed (negative while it delivers), watts. */
    public double power() {
        return power;
    }

    public double reactivePower() {
        return reactivePower;
    }

    /** Power delivered to the network over the last tick, watts. */
    public double outputPower() {
        return -power;
    }

    /** Nothing it does follows audio: a source. */
    @Override
    public boolean hearsSwings() {
        return false;
    }
}
