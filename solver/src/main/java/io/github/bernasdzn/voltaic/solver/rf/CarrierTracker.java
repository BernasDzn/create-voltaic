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
package io.github.bernasdzn.voltaic.solver.rf;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.Element;

/**
 * Keeps a band's reference on the carrier a circuit actually carries. An oscillator runs
 * at whatever frequency its own circuit makes; off the reference its envelope turns,
 * and the steps must follow the turning. This measures how fast the envelope at a probe
 * node turns over each advance (summing the turn step by step, so fast turning is not
 * mistaken for slow) and moves the reference by that much between advances, or at once
 * when the envelope turns a few whole times within one. The physics
 * does not change: the reference is only the frame the envelope is written in.
 *
 * <p>Steps far longer than a turn hide it, though: over a whole tick a backward difference makes a turn of 5 Hz look like
 * one of less than 1 Hz, and the oscillator stood that far off its own note until something else shortened the steps. So
 * after an oscillation starts, or something about it changes ({@link #settle}), the tracker holds the steps to a
 * millisecond until it has found the frequency.
 */
public final class CarrierTracker extends Element implements Circuit.StepListener {
    private final Circuit circuit;
    private final Band band;
    private int probeI = -1;
    private int probeQ = -1;
    private double lastPhase = Double.NaN;
    private double turned;
    private double time;
    /** Envelopes smaller than this (peak volts) are noise: don't follow them. */
    private double floor = 1e-6;

    /** A step that shows how fast an oscillator turns, seconds. */
    private static final double SETTLING_STEP = 1e-3;
    /** Ticks it may take to find the frequency. Longer, and it is one that doesn't stand still, such as with sound on it. */
    private static final int SETTLING_TICKS = 6;
    /** How near is near enough, Hz. */
    private static final double SETTLED = 0.2;
    private int settling;
    /** Whether the probe carried an oscillation of the board's own at the last step. */
    private boolean running;

    public CarrierTracker(Circuit circuit, Band band) {
        super();
        this.circuit = circuit;
        this.band = band;
        circuit.addStepListener(this);
    }

    /** The envelope pair to watch (usually the node with the strongest carrier). */
    public void setProbe(int inPhase, int quadrature) {
        if (inPhase != probeI || quadrature != probeQ) {
            probeI = inPhase;
            probeQ = quadrature;
            lastPhase = Double.NaN;
            turned = 0;
            time = 0;
        }
    }

    public void setFloor(double volts) {
        floor = volts;
    }

    /** What sets the frequency has changed: look closely at where it is now. */
    public void settle() {
        settling = SETTLING_TICKS;
    }

    /** Whether it is holding the steps short now. */
    private boolean looking() {
        return settling > 0 && running;
    }

    @Override
    protected double maxStep() {
        return looking() ? SETTLING_STEP : Double.POSITIVE_INFINITY;
    }

    @Override
    public double current() {
        return 0;
    }

    @Override
    public void stepped(double t, double dt) {
        if (probeI < 0) {
            return;
        }
        double vi = circuit.nodeVoltage(probeI), vq = circuit.nodeVoltage(probeQ);
        double volts = Math.hypot(vi, vq);
        boolean runs = volts >= StartupWatch.DRIVEN_LIMIT;
        if (runs && !running) {
            settle();
        }
        running = runs;
        if (volts < floor) {
            lastPhase = Double.NaN;
            return;
        }
        double ph = Math.atan2(vq, vi);
        if (!Double.isNaN(lastPhase)) {
            turned += Math.IEEEremainder(ph - lastPhase, 2 * Math.PI);
            time += dt;
        }
        lastPhase = ph;
        if (Math.abs(turned) >= TURNS_TO_FOLLOW * 2 * Math.PI) {
            // far off the reference (an oscillator just started, a station tuned in): every
            // turn costs dozens of steps, so move now rather than at the end of the advance.
            // The envelope is continuous across the move; only the frame turns differently.
            double shift = turned / (2 * Math.PI * time);
            turned = 0;
            time = 0;
            band.setFrequency(band.frequency() + shift, t);
        }
    }

    /** Whole turns of the envelope after which the tracker moves the reference mid-advance. */
    private static final int TURNS_TO_FOLLOW = 3;

    /**
     * Between advances: moves the reference by the turning measured since the last call,
     * if it is more than {@code deadband} Hz, or anything to speak of while it {@linkplain #settle settles}. Returns the
     * shift, Hz.
     */
    public double retune(double deadband) {
        boolean close = looking();
        double shift = time > 0 ? turned / (2 * Math.PI * time) : 0;
        turned = 0;
        time = 0;
        if (close) {
            settling = Math.abs(shift) <= SETTLED ? 0 : settling - 1;
        }
        if (Math.abs(shift) <= (close ? SETTLED : deadband)) {
            return 0;
        }
        band.setFrequency(band.frequency() + shift, circuit.time());
        return shift;
    }
}
