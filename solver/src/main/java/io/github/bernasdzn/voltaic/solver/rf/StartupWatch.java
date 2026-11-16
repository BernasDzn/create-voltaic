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
 */
public final class StartupWatch extends Element implements Circuit.StepListener {
    /** Envelope amplitude (peak volts) past which an oscillation needs no watching. */
    public static final double RUNNING = 0.05;
    /** Carrier cycles in a look. */
    private static final int WINDOW_CYCLES = 32;
    /** Growth over a window that counts as an oscillator starting. */
    private static final double GROWING = 1.3;
    /** Ticks between looks at a board that was stable. */
    private static final int REST_TICKS = 10;

    private final Circuit circuit;
    private final Band band;
    private final DoubleSupplier amplitude;
    private boolean watching;
    private double cap = Double.POSITIVE_INFINITY;
    private double windowEnd = Double.POSITIVE_INFINITY;
    private double window;
    private double startAmplitude;
    private int restTicks;
    private long looks;
    private double lastRatio = Double.NaN;

    /** {@code amplitude}: the band's largest envelope right now, peak volts. */
    public StartupWatch(Circuit circuit, Band band, DoubleSupplier amplitude) {
        super();
        this.circuit = circuit;
        this.band = band;
        this.amplitude = amplitude;
        circuit.addStepListener(this);
    }

    /** Something on the board changed (a key, a control): look again on the next tick. */
    public void wake() {
        restTicks = 0;
    }

    /** Between advances: starts a look if the band is quiet and it is time to. */
    public void tick() {
        if (watching) {
            return; // the last tick ran out mid-look: carry on
        }
        if (amplitude.getAsDouble() >= RUNNING) {
            restTicks = REST_TICKS;
            return;
        }
        if (restTicks > 0) {
            restTicks--;
            return;
        }
        restTicks = REST_TICKS;
        double cycle = 1 / band.frequency();
        watching = true;
        looks++;
        cap = cycle / 8;
        window = WINDOW_CYCLES * cycle;
        startAmplitude = Math.max(1e-15, amplitude.getAsDouble());
        windowEnd = circuit.time() + window;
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
        double a = amplitude.getAsDouble();
        double ratio = a / startAmplitude;
        lastRatio = ratio;
        if (a >= RUNNING || !(ratio >= GROWING)) {
            stop();
            return;
        }
        // growing: hold the step to a third of the growth's time constant
        double rate = Math.log(ratio) / window;
        double cycle = 1 / band.frequency();
        cap = Math.max(cycle / 8, Math.min(0.3 / rate, 1e-3));
        window = Math.max(WINDOW_CYCLES * cycle, 10 * cap);
        startAmplitude = a;
        windowEnd = time + window;
    }

    private void stop() {
        watching = false;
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
