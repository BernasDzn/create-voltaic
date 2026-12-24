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

import java.util.ArrayList;
import java.util.List;

/**
 * The carrier band of a circuit simulated by its complex envelope.
 *
 * <p>Every node of the band carries an envelope {@code V = Vi + jVq}: the node's real
 * voltage at radio frequency is {@code Re{V e^{j phi(t)}} = Vi cos phi - Vq sin phi}, where
 * {@code phi} is the reference phase, advancing at {@link #frequency()}. The reference is a
 * change of variables, not a model: for coils, capacitors and resistors the envelope
 * equations are exact, so ring-up, detuning, Q and beats all come out of the solve. A
 * circuit oscillating off the reference shows up as its envelope turning.
 *
 * <p>Moving the reference ({@link #setFrequency}) keeps the phase continuous, so the
 * envelopes the elements hold stay valid: only the rate the reference turns at changes.
 * Elements on the band are restamped.
 */
public final class Band {
    /** Highest reference frequency, Hz. */
    public static final double MAX_FREQUENCY = 30e6;
    /** Lowest reference frequency, Hz: below it there is no carrier band. */
    public static final double MIN_FREQUENCY = 20e3;

    private double frequency;
    /** Reference phase at {@link #changedAt}. */
    private double phaseAtChange;
    private double changedAt;
    private final List<BandElement> users = new ArrayList<>();

    public Band(double frequency) {
        this.frequency = clamp(frequency);
    }

    private static double clamp(double f) {
        if (!Double.isFinite(f)) {
            return 1e6;
        }
        return Math.max(MIN_FREQUENCY, Math.min(MAX_FREQUENCY, f));
    }

    private double lowest = MIN_FREQUENCY, highest = MAX_FREQUENCY;

    /**
     * Keeps the reference within {@code reach} of {@code hertz} from now on: a quartz crystal's carrier
     * will be there and nowhere else. The hiss on an aerial's tank is there long before
     * the crystal has started, and another station's carrier too; a reference that went
     * after those left the crystal ringing 100 kHz off it, which no step that shows its growth
     * would take, so a crystal transmitter with an aerial never started.
     */
    public void stayNear(double hertz, double reach) {
        lowest = clamp(hertz - reach);
        highest = clamp(hertz + reach);
    }

    /** Whether the reference may go to {@code f} Hz. */
    public boolean reaches(double f) {
        return f >= lowest && f <= highest;
    }

    /** The reference frequency, Hz. */
    public double frequency() {
        return frequency;
    }

    /** The reference's angular frequency, rad/s. */
    public double omega() {
        return 2 * Math.PI * frequency;
    }

    /** The reference phase at simulated time {@code t} (radians, unwrapped). */
    public double phase(double t) {
        return phaseAtChange + 2 * Math.PI * frequency * (t - changedAt);
    }

    /**
     * Moves the reference to {@code f} Hz from simulated time {@code t} on, keeping its
     * phase continuous. Between advances, or from a step listener (the envelopes stay
     * valid across the move; band elements restamp).
     */
    public void setFrequency(double f, double t) {
        f = Math.max(lowest, Math.min(highest, clamp(f)));
        if (f == frequency) {
            return;
        }
        phaseAtChange = Math.IEEEremainder(phase(t), 2 * Math.PI); // stays precise however long it runs
        changedAt = t;
        frequency = f;
        for (BandElement e : users) {
            e.bandChanged();
        }
    }

    void register(BandElement e) {
        users.add(e);
    }

    /** An element whose stamps depend on the reference frequency. */
    interface BandElement {
        void bandChanged();
    }

    /** The real voltage at radio frequency an envelope {@code (vi, vq)} stands for, at reference phase {@code phi}. */
    public static double instantaneous(double vi, double vq, double phi) {
        return vi * Math.cos(phi) - vq * Math.sin(phi);
    }
}
