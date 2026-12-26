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

/**
 * What a tape passing its gap induces in the head's coil, and what the coil's current leaves on the tape: a
 * voltage source in series with the coil's resistance and inductance.
 *
 * <p><b>Playing</b>, the magnetism of the tape closes through the core, and the coil gives
 *
 * <pre>
 *   e = {@link #LINKAGE} dm/dt
 * </pre>
 *
 * so a note twice as high comes out twice as strong, and still tape gives nothing: a tape amplifier has to
 * bring the lows back up.
 *
 * <p><b>Recording</b>, an erasing magnet ahead of the gap first magnetises all of the tape one way, to the full.
 * The gap's field then turns over the more of its grains the stronger it is, but none until it comes near the
 * field that turns the easiest of them:
 *
 * <pre>
 *   m = tanh((i - {@link #BIAS}) / {@link #SPREAD})
 * </pre>
 *
 * A sound's current alone falls on the flat foot of that curve and leaves next to nothing. With a steady
 * {@link #BIAS} beside it, it works in the steep middle, where what stays on the tape is in proportion.
 */
public class TapeHead extends VoltageSource {
    /** Volt-seconds in the coil for the whole of the tape's magnetism: 1,000 turns and 6 nWb. */
    public static final double LINKAGE = 6e-6;
    /** The steady current that recording works best with, A. */
    public static final double BIAS = 0.6e-3;
    /** How far from it the current may swing before the tape saturates, A. */
    public static final double SPREAD = 0.3e-3;
    private static final double PERIOD = 1.0 / MagneticTape.CELLS_PER_SECOND;
    /** Less than this is left of what it was to run only for the rounding, s. */
    private static final double SCRAP = 1e-9;
    /** Times its inductance, a coil's current stays as it is for as long as anyone waits. */
    private static final double HOLDING = 1e9;
    /** Longest a step of the grid's can look ahead, s. */
    private static final double AHEAD = 0.06;

    private final Inductor coil;
    private final double henries;
    private MagneticTape tape;
    private boolean recording;
    private double speed;
    private double place;
    private double toRun = Double.POSITIVE_INFINITY;
    private double lastCurrent;

    /** @param coil the head's inductance, in series with it, its current counted towards here */
    public TapeHead(int negative, int positive, Inductor coil) {
        super(negative, positive, 0);
        this.coil = coil;
        henries = coil.inductance();
    }

    /**
     * Threads the tape and runs it. Only between advances.
     *
     * @param tape      null for none
     * @param speed     cells a second past the gap, never backwards
     * @param recording whether the coil and the erasing magnet work on the tape, or only the tape on the coil
     */
    public void run(MagneticTape tape, double place, double speed, boolean recording) {
        this.tape = tape;
        this.place = place;
        this.speed = tape == null ? 0 : Math.max(0, speed);
        this.recording = recording;
    }

    /**
     * Has the tape run for {@code seconds} more, from the start of the next step, and then wait. For the head no time goes by while
     * it waits: it induces what it did last, and its coil's current stays what it was. So whoever takes the pieces between the
     * waits one after another finds no seam between them, on the wires or on the tape. Only between advances.
     */
    public void letRun(double seconds) {
        toRun = seconds;
        hold(false);
    }

    /** Before an advance ({@code true}) and after it: what is outside goes by the coil as it is, not as it waits. */
    public void hold(boolean advancing) {
        coil.setInductance(advancing && !(toRun > 0) ? HOLDING * henries : henries);
    }

    /** How much longer the tape is to run before it waits, s; infinite when nobody has it wait. */
    public double toRun() {
        return toRun;
    }

    /** The cell in the gap. */
    public double place() {
        return place;
    }

    private boolean moving() {
        return speed > 0 && place < MagneticTape.LENGTH;
    }

    private boolean playing() {
        return moving() && !recording;
    }

    @Override
    protected void startIteration(double dt) {
        if (!playing()) {
            setVoltage(0);
        } else if (toRun > 0) {
            double run = speed * Math.min(dt, toRun), end = place + run;
            // (a step that takes in several cells has what they come to between them, not the last one's slope)
            setVoltage(LINKAGE * (run <= 1.01 ? speed * tape.slope(end) : (tape.at(end) - tape.at(place)) / run * speed));
        }
    }

    @Override
    protected void stepFinished(double dt) {
        double i = coil.current();
        double ran = Math.min(dt, toRun);
        if (toRun > 0) {
            toRun = toRun - dt > SCRAP ? toRun - dt : 0;
            hold(true);
        }
        if (moving() && ran > 0) {
            double to = Math.min(MagneticTape.LENGTH, place + speed * ran);
            if (recording) {
                for (int cell = (int) Math.floor(place) + 1; cell <= to; cell++) {
                    double at = lastCurrent + (i - lastCurrent) * (cell - place) / (to - place);
                    tape.write(cell, Math.tanh((at - BIAS) / SPREAD));
                }
            }
            place = to;
        }
        lastCurrent = i;
    }

    @Override
    protected double maxStep() {
        return playing() && !tape.fresh(place - 3, place + speed * AHEAD + 3) ? PERIOD : Double.POSITIVE_INFINITY;
    }
}
