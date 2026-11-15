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

/**
 * Keeps a band's reference on the carrier a circuit actually carries. An oscillator runs
 * at whatever frequency its own circuit makes; off the reference its envelope turns,
 * and the steps must follow the turning. This measures how fast the envelope at a probe
 * node turns over each advance (summing the turn step by step, so fast turning is not
 * mistaken for slow) and moves the reference by that much between advances, or at once
 * when the envelope turns a few whole times within one. The physics
 * does not change: the reference is only the frame the envelope is written in.
 */
public final class CarrierTracker implements Circuit.StepListener {
    private final Circuit circuit;
    private final Band band;
    private int probeI = -1;
    private int probeQ = -1;
    private double lastPhase = Double.NaN;
    private double turned;
    private double time;
    /** Envelopes smaller than this (peak volts) are noise: don't follow them. */
    private double floor = 1e-6;

    public CarrierTracker(Circuit circuit, Band band) {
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

    @Override
    public void stepped(double t, double dt) {
        if (probeI < 0) {
            return;
        }
        double vi = circuit.nodeVoltage(probeI), vq = circuit.nodeVoltage(probeQ);
        if (Math.hypot(vi, vq) < floor) {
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
     * if it is more than {@code deadband} Hz. Returns the shift, Hz.
     */
    public double retune(double deadband) {
        double shift = time > 0 ? turned / (2 * Math.PI * time) : 0;
        turned = 0;
        time = 0;
        if (Math.abs(shift) <= deadband) {
            return 0;
        }
        band.setFrequency(band.frequency() + shift, circuit.time());
        return shift;
    }
}
