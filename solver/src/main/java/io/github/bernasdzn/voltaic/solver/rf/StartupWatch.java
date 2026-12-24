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
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/**
 * Lets an oscillator start from noise on the carrier band.
 *
 * <p>An oscillator starts as a growing envelope: a few microvolts of noise that multiply
 * every carrier cycle. The step control can't see that (microvolts are far below its
 * volts tolerance), and a backward-Euler or Gear step longer than the growth's time
 * constant turns growth into decay. Left alone, a valve transmitter would sit silent at
 * its unstable rest point forever.
 *
 * <p>So, when the band carries nothing and something on it could amplify, this watch
 * holds the steps to an eighth of a carrier cycle for a short window and measures how
 * the envelope moved. If it grew, it keeps the steps short enough to follow that growth
 * until the oscillation is volts big, where the ordinary step control takes over (a
 * running oscillator sits at a stable, saturated envelope). If it didn't, the board is
 * stable, and the watch looks again a while later, or as soon as something on the board
 * changes ({@link #wake}).
 *
 * <p>A station heard close by puts tens of millivolts on a receiver's tank, past
 * {@link #RUNNING}, and the band sits on that station's carrier. The set's own oscillation,
 * when its reaction comes up, starts at its own tune, kilohertz off the band, as a few
 * microvolts turning under the steady carrier: the amplitude hardly moves while it grows.
 * So below {@link #DRIVEN_LIMIT} a look also measures how far the envelopes moved over each
 * window (a steady carrier doesn't move them; a growing oscillation moves them further every
 * window) and treats that as the growth. Without it a regenerative set within a few dozen
 * blocks of a transmitter could never break into oscillation.
 */
public final class StartupWatch extends Element implements Circuit.StepListener {
    /** Envelope amplitude (peak volts) past which an oscillation needs no watching. */
    public static final double RUNNING = 0.05;
    /** Carrier cycles in a look. */
    private static final int WINDOW_CYCLES = 32;
    /** Growth over a window that counts as an oscillator starting. */
    private static final double GROWING = 1.3;
    /** Ticks between looks at a board whose own oscillation just stopped or that was jolted. */
    private static final int REST_TICKS = 10;
    /**
     * The longest rest: each look that finds the board stable makes the next rest longer (0,
     * 1, 3, 7 ticks and so on), up to this, until something changes ({@link #wake}). The first
     * look after a change can come too soon: it lasts some fifty microseconds, and a valve
     * just keyed on may not have settled its bias by then. Resting ten ticks after such a look
     * lost a transmitter half a second now and then, a dot or a data bit. A crystal set looked
     * every half second, a few hundred eighth-of-a-cycle steps each time, and a look that
     * landed as a carrier came on held it so long that it fell behind and chopped the carrier.
     */
    private static final int MAX_REST_TICKS = 160;
    /**
     * Envelope (peak volts) under which a band already carrying something is still looked
     * at for an oscillation starting beneath it: what a station puts on a receiver's tank
     * (an oscillation of the board's own sits at volts).
     */
    public static final double DRIVEN_LIMIT = 2;

    /**
     * Looks for a crystal oscillator are this many times slower: quartz of Q 50,000 takes
     * thousands of cycles to grow by half, but its envelope is a few hundred parts per million
     * wide, so steps of 16 cycles follow it (32 lose some of the growth, 64 all of it).
     */
    private static final int CRYSTAL_SLOWER = 128;

    private final Circuit circuit;
    private final Band band;
    private final DoubleSupplier amplitude;
    /** The crystal's own envelope, as volts and as (i, q); null without one. */
    private DoubleSupplier crystalAmplitude;
    private Supplier<double[]> crystalEnvelopes;
    /** What this look goes by: the whole band's, or the crystal's. */
    private DoubleSupplier looksAt;
    private Supplier<double[]> looksInto;
    /** How much slower this look is than one for a coil and a capacitor: 1 or {@link #CRYSTAL_SLOWER}. */
    private int slower = 1;
    private boolean watching;
    private double cap = Double.POSITIVE_INFINITY;
    private double windowEnd = Double.POSITIVE_INFINITY;
    private double window;
    private double startAmplitude;
    private int restTicks;
    /** The rest after the next stable look. */
    private int rest;
    private long looks;
    private double lastRatio = Double.NaN;
    /** Every tank node's (i, q) envelope, when the board gives them; else null. */
    private final Supplier<double[]> envelopes;
    /** The look is under a carrier already there: growth is in how far the envelopes move. */
    private boolean driven;
    /** The envelopes at the window's start, and how far they moved over the last window. */
    private double[] windowStart;
    private double lastMove;
    /** The carrier the band held when a driven look began, peak volts. */
    private double drivenBase;

    /** {@code amplitude}: the band's largest envelope right now, peak volts. */
    public StartupWatch(Circuit circuit, Band band, DoubleSupplier amplitude) {
        this(circuit, band, amplitude, null);
    }

    /**
     * {@code envelopes}: the (i, q) envelope of every node an oscillation would show on,
     * flattened, for looking under a carrier already on the band (null: never).
     */
    public StartupWatch(Circuit circuit, Band band, DoubleSupplier amplitude, Supplier<double[]> envelopes) {
        super();
        this.circuit = circuit;
        this.band = band;
        this.amplitude = amplitude;
        this.envelopes = envelopes;
        looksAt = amplitude;
        looksInto = envelopes;
        circuit.addStepListener(this);
    }

    /**
     * There is a quartz crystal on the board: every other look is a slow one, for it. That one goes by
     * the crystal's own ringing alone: an aerial on the same board holds millivolts of static,
     * which come and go, and a crystal growing from microvolts beside them went unseen.
     */
    public void expectCrystal(DoubleSupplier amplitude, Supplier<double[]> envelopes) {
        crystalAmplitude = amplitude;
        crystalEnvelopes = envelopes;
    }

    /** Something on the board changed (a key, a control): look again on the next tick. */
    public void wake() {
        restTicks = 0;
        rest = 0;
    }

    /** Between advances: starts a look if the band is quiet and it is time to. */
    public void tick() {
        if (watching) {
            return; // the last tick ran out mid-look: carry on
        }
        double a = amplitude.getAsDouble();
        // a station's volts on the aerial say nothing about whether the crystal runs
        boolean loud = a >= DRIVEN_LIMIT || a >= RUNNING && envelopes == null;
        if (loud && (crystalAmplitude == null || crystalAmplitude.getAsDouble() >= DRIVEN_LIMIT)) {
            restTicks = REST_TICKS;
            rest = REST_TICKS;
            return;
        }
        if (restTicks > 0) {
            restTicks--;
            return;
        }
        slower = crystalAmplitude != null && (slower == 1 || loud) ? CRYSTAL_SLOWER : 1;
        looksAt = slower > 1 ? crystalAmplitude : amplitude;
        looksInto = slower > 1 ? crystalEnvelopes : envelopes;
        a = looksAt.getAsDouble();
        boolean under = a >= RUNNING;
        // with a crystal the two kinds of look come one right after the other
        restTicks = slower > 1 ? 0 : rest;
        double cycle = slower / band.frequency();
        watching = true;
        looks++;
        cap = cycle / 8;
        window = WINDOW_CYCLES * cycle;
        startAmplitude = Math.max(1e-15, a);
        driven = under;
        windowStart = driven ? looksInto.get() : null;
        lastMove = Double.NaN;
        drivenBase = a;
        windowEnd = circuit.time() + window;
    }

    /** How far the envelopes moved since {@link #windowStart}, peak volts (the largest node). */
    private double moved(double[] now) {
        double m = 0;
        for (int k = 0; k + 1 < now.length && k + 1 < windowStart.length; k += 2) {
            m = Math.max(m, Math.hypot(now[k] - windowStart[k], now[k + 1] - windowStart[k + 1]));
        }
        return m;
    }

    /**
     * The band just jumped by an event (a spark): the growth it sees is not an oscillator
     * starting, so it stops looking and rests.
     */
    public void disturbed() {
        stop();
        restTicks = REST_TICKS;
    }

    /** Whether it is holding the steps short now. */
    public boolean watching() {
        return watching;
    }

    /** How the envelope moved over the last window (for tests). */
    public double lastRatio() {
        return lastRatio;
    }

    /** Looks started since it was made (for tests). */
    public long looks() {
        return looks;
    }

    @Override
    public void stepped(double time, double dt) {
        if (!watching || time < windowEnd - 1e-12) {
            return;
        }
        double a = looksAt.getAsDouble();
        double ratio;
        if (driven) {
            double[] now = looksInto.get();
            double move = moved(now);
            windowStart = now;
            if (Double.isNaN(lastMove)) {
                // the first window only measures: the next says whether that grew
                lastMove = Math.max(1e-15, move);
                windowEnd = time + window;
                return;
            }
            ratio = move / lastMove;
            lastMove = Math.max(1e-15, move);
            lastRatio = ratio;
            // big enough to stand beside the carrier: the step control follows it from here
            if (move >= Math.max(RUNNING, drivenBase) || a >= DRIVEN_LIMIT || !(ratio >= GROWING)) {
                settled(ratio >= GROWING);
                return;
            }
        } else {
            ratio = a / startAmplitude;
            lastRatio = ratio;
            if (a >= RUNNING || !(ratio >= GROWING)) {
                settled(ratio >= GROWING);
                return;
            }
        }
        // growing: hold the step to a third of the growth's time constant
        double rate = Math.log(ratio) / window;
        double cycle = slower / band.frequency();
        // a crystal's envelope turns too while it is off the band, and that sets its steps
        cap = slower > 1 ? cycle / 8 : Math.max(cycle / 8, Math.min(0.3 / rate, 1e-3));
        window = Math.max(WINDOW_CYCLES * cycle, 10 * cap);
        startAmplitude = a;
        windowEnd = time + window;
    }

    /** A look ended: it grew (an oscillation now running, or a carrier arrived) or the board is stable. */
    private void settled(boolean grew) {
        stop();
        if (grew) {
            rest = REST_TICKS;
        } else {
            restTicks = slower > 1 ? 0 : rest;
            rest = slower > 1 ? rest : Math.min(MAX_REST_TICKS, 2 * rest + 1);
        }
    }

    private void stop() {
        watching = false;
        driven = false;
        windowStart = null;
        cap = Double.POSITIVE_INFINITY;
        windowEnd = Double.POSITIVE_INFINITY;
    }

    @Override
    protected double maxStep() {
        return watching ? cap : Double.POSITIVE_INFINITY;
    }

    @Override
    protected double maxStepUntil(double time) {
        return watching ? windowEnd : Double.POSITIVE_INFINITY;
    }

    @Override
    public double current() {
        return 0;
    }
}
