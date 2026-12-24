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
package io.github.bernasdzn.voltaic.solver.element;

import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;
import java.util.Arrays;

/**
 * One side's stand-in for another circuit that runs on its own clock (a board and the
 * grid): a voltage source, in series with {@linkplain #setSeries a resistor}, that holds
 * the other side's Thevenin voltage. Between the two sides' once-a-tick swaps of
 * equivalents it carries what varies within a tick, as a sampled waveform played back a
 * tick late (an amplifier's audio, a clock's edges), and records the same of its own side
 * for the other to play.
 *
 * <p>What it records is its own side's open-circuit voltage at the branch: the source's
 * voltage plus the branch current times the series resistance and
 * {@linkplain #setOwnResistance its own side's} driving-point resistance, sampled at
 * {@link #RATE}. Only the swing about the mean travels this way; the mean goes with the
 * equivalents as before. A side with nothing swinging past {@link #MIN_SWING} sends
 * nothing, and costs nothing.
 */
public class PlaybackSource extends VoltageSource {
    /** Samples per second of what crosses: audio. */
    public static final int RATE = 8000;
    private static final double STEP = 1.0 / RATE;
    /** Smallest swing (peak, volts) worth sending. */
    public static final double MIN_SWING = 1e-5;
    /** How long a side keeps stepping finely after its last swing, so the next one is caught whole. */
    private static final double HOLD = 0.25;

    private Resistor series;
    private double ownResistance = Double.NaN;

    // playback: the swing, from when it started. Where the source stood at the end of the
    // last step (base and swing) against where the new base and swing start is faded out
    // over the first FADE seconds, so nothing jumps at a tick's edge; a pin that carried no
    // swing either side of the edge steps as it always did
    private double[] playing;
    private double playStart = Double.NaN;
    private boolean pendingStart;
    private double jump;
    private double lastOffset;
    private double lastTotal = Double.NaN;
    private boolean hadSwing;
    /** The series resistance in the last finished step. */
    private double lastSeries;
    /** Seconds over which a new swing takes over from where the last one left off. */
    private static final double FADE = 0.02;

    // recording: the value at the end of every finished step
    private double[] recT = new double[64];
    private double[] recV = new double[64];
    private int recN;
    private double quietFor = HOLD;
    /** Whether anyone takes what it records: from the first {@link #take} on. */
    private boolean recording;

    public PlaybackSource(int negative, int positive, double voltage) {
        super(negative, positive, voltage);
    }

    /**
     * The node between it and its resistor. What it stands at is only what the other side would
     * come to with nothing on it, not a voltage anything holds.
     */
    public int farNode() {
        return node(1);
    }

    /** The resistor in series with it, between it and its own side. */
    public void setSeries(Resistor series) {
        this.series = series;
    }

    /** Its own side's driving-point resistance at the branch (NaN: unknown, nothing is recorded). */
    public void setOwnResistance(double ohms) {
        // what was recorded since the last take counted the branch current through the old
        // resistance: if the side has changed under it (a board powering up, a switch), that
        // recording is no open-circuit voltage of anything, so it isn't sent
        if (recN > 0 && !(ohms < 10 * ownResistance && ownResistance < 10 * ohms)) {
            stale = true;
        }
        ownResistance = ohms;
    }

    /** Whether the recording since the last take was made against a resistance since found wrong. */
    private boolean stale;

    /**
     * Plays {@code swing} (samples at {@link #RATE} about a zero mean, added to the
     * voltage) from the start of the next step; null plays nothing. It takes over from
     * wherever the last one left the source, without a jump (whatever the voltage is set
     * to before then), and holds its last sample once it runs out until the next arrives.
     */
    public void play(double[] swing) {
        playing = swing == null || swing.length == 0 ? null : swing;
        pendingStart = true;
        playStart = Double.NaN;
    }

    /** Whether the next start moves the source finely: something plays, or a swing fades out. */
    private boolean moves() {
        return playing != null || hadSwing && !Double.isNaN(lastTotal);
    }

    /** Whether its own side's swing is being recorded for someone to play (see {@link #take}, {@link #ignore}). */
    public boolean isRecording() {
        return recording;
    }

    /** What it applied at the end of the last finished step, swing and all (its voltage before any). */
    public double lastApplied() {
        return Double.isFinite(lastTotal) ? lastTotal : voltage();
    }

    /** Whether it is playing anything now. */
    public boolean isPlaying() {
        return playing != null;
    }

    /** What it adds to its voltage at circuit time {@code t}. */
    private double offsetAt(double t) {
        double[] p = playing;
        if (Double.isNaN(playStart)) {
            return lastOffset;
        }
        double since = t - playStart;
        double fade = jump == 0 ? 0 : jump * Math.max(0, 1 - since / FADE);
        if (p == null) {
            return fade;
        }
        double u = Math.max(0, since * RATE);
        if (u >= p.length - 1) {
            return p[p.length - 1] + fade;
        }
        int k = (int) u;
        return p[k] + (p[k + 1] - p[k]) * (u - k) + fade;
    }

    /** The voltage it holds at circuit time {@code t}: the base and what it plays. */
    public double voltageAt(double t) {
        return voltage() + offsetAt(t);
    }

    @Override
    protected void startIteration(double dt) {
        if (pendingStart) {
            pendingStart = false;
            playStart = stepTime() - dt;
            double first = playing == null ? 0 : playing[0];
            jump = moves() ? lastTotal - (voltage() + first) : 0;
            // where it stood behind another resistance is no voltage to come from: a transistor
            // that opens hands over from what 100 megohms let it say to one ohm, and the
            // 190 V left of that burnt a board on 120 V in the 20 ms it took to fade
            double ohms = series == null ? 0 : series.resistance();
            if (!Double.isFinite(jump) || ohms > 10 * lastSeries || lastSeries > 10 * ohms) {
                jump = 0;
            }
            hadSwing = playing != null;
        }
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        s.updateVoltageSource(vs(0), voltageAt(stepTime()));
    }

    @Override
    protected double maxStep() {
        return quietFor < HOLD || pendingStart && moves() ? STEP : Double.POSITIVE_INFINITY;
    }

    @Override
    protected double maxStepUntil(double time) {
        if (quietFor < HOLD) {
            return Double.POSITIVE_INFINITY;
        }
        if (pendingStart && moves()) {
            // fine steps until it stops moving, then a read again
            double len = Math.max(FADE, playing == null ? 0 : (playing.length - 1) * STEP);
            return time + Math.max(STEP, len);
        }
        return Double.POSITIVE_INFINITY;
    }

    private double appliedSum, appliedTime;

    /**
     * The mean of what the source applied (its voltage plus the swing it was playing) since
     * the last call, or its voltage if no step finished since. A swing averages out only over
     * the span it was recorded over: its fade-in from the last level, or a part of it played,
     * moves the mean off the held voltage.
     */
    public double takeMeanApplied() {
        double v = appliedTime > 0 && Double.isFinite(appliedSum) ? appliedSum / appliedTime : voltage();
        appliedSum = 0;
        appliedTime = 0;
        return v;
    }

    @Override
    protected void stepFinished(double dt) {
        double t = stepTime();
        lastOffset = offsetAt(t);
        lastTotal = voltage() + lastOffset;
        lastSeries = series == null ? 0 : series.resistance();
        appliedSum += lastTotal * dt;
        appliedTime += dt;
        if (!recording || series == null || !(ownResistance > 0) || Double.isInfinite(ownResistance)) {
            recN = 0;
            return;
        }
        // own side's open-circuit voltage: the branch current comes out of it (minus sign:
        // current() is what the source delivers into the branch)
        double v = voltageAt(t) - current() * (series.resistance() + ownResistance);
        if (recN == 0) {
            push(t - dt, v);
        }
        push(t, v);
    }

    private void push(double t, double v) {
        if (recN == recT.length) {
            recT = Arrays.copyOf(recT, recN * 2);
            recV = Arrays.copyOf(recV, recN * 2);
        }
        recT[recN] = t;
        recV[recN] = v;
        recN++;
    }

    /**
     * Stops recording until the next {@link #take}: nobody will play what it records, so it
     * keeps no fine steps for it (the steps its own side asks for stay).
     */
    public void ignore() {
        recording = false;
        recN = 0;
        quietFor = HOLD;
    }

    /** {@link #take(double, double)} of anything past {@link #MIN_SWING}. */
    public double[] take(double tickLength) {
        return take(tickLength, MIN_SWING);
    }

    /**
     * What its own side did since the last call: the swing about the mean, sampled at
     * {@link #RATE}, or null when it swung less than {@code least} volts. Starts a new recording.
     */
    public double[] take(double tickLength, double least) {
        recording = true;
        int n = recN;
        recN = 0;
        if (stale && n > 0) {
            // nor is its last sample where the next recording starts: a transistor just opened
            // had its lamp's amps times the 100 megohms it was shut with there
            stale = false;
            quietFor += tickLength;
            return null;
        }
        stale = false;
        if (n < 2) {
            quietFor += tickLength;
            return null;
        }
        double t0 = recT[0], t1 = recT[n - 1];
        int count = (int) Math.floor((t1 - t0) * RATE) + 1;
        double[] out = new double[count];
        int j = 0;
        double mean = 0;
        for (int k = 0; k < count; k++) {
            double t = t0 + k * STEP;
            while (j + 1 < n - 1 && recT[j + 1] < t) {
                j++;
            }
            double ta = recT[j], tb = recT[j + 1];
            double w = tb > ta ? Math.max(0, Math.min(1, (t - ta) / (tb - ta))) : 1;
            out[k] = recV[j] + (recV[j + 1] - recV[j]) * w;
            mean += out[k];
        }
        mean /= count;
        // what a straight line through the tick leaves: a side settling or drifting (a bias
        // capacitor charging, a supply sagging) ramps across a tick, and a ramp is no audio:
        // the tick means carry it, a tick late as everything else, and the solver's own steps
        // follow it. Counting a ramp's microvolts as a swing held a receiver whose bias was
        // still settling to sound-sized steps (400 a tick) for as long as it settled
        double mid = (count - 1) / 2.0, sxy = 0, sxx = 0;
        for (int k = 0; k < count; k++) {
            out[k] -= mean;
            sxy += (k - mid) * out[k];
            sxx += (k - mid) * (k - mid);
        }
        double slope = sxx > 0 ? sxy / sxx : 0;
        double peak = 0;
        for (int k = 0; k < count; k++) {
            peak = Math.max(peak, Math.abs(out[k] - slope * (k - mid)));
        }
        // the next recording starts where this one ended
        push(t1, recV[n - 1]);
        if (!(peak >= least) || !Double.isFinite(peak)) {
            quietFor += tickLength;
            return null;
        }
        quietFor = 0;
        return out;
    }
}
