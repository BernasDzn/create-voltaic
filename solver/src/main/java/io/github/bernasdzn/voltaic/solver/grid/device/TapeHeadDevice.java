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
import io.github.bernasdzn.voltaic.solver.element.Inductor;
import io.github.bernasdzn.voltaic.solver.element.MagneticTape;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.Switch;
import io.github.bernasdzn.voltaic.solver.element.TapeHead;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.TakesTurns;

/**
 * A tape recorder's electrics: one head, and the switch that its keys throw. Recording, the head is on the
 * {@link #RECORD} terminal; playing, on {@link #PLAY}; with neither key down on none, so that a circuit on
 * these wires can tell which it is. Both work against {@link #COMMON}, which is there twice so
 * that each has its pair. What the tape does to
 * the coil and the coil to the tape is {@link TapeHead}'s.
 */
public class TapeHeadDevice extends Device implements TakesTurns {
    public static final int RECORD = 0, COMMON = 1, PLAY = 2, PLAY_COMMON = 3;
    /** The coil's resistance and inductance. */
    public static final double OHMS = 320, HENRIES = 0.75;
    /** What the core loses, as a resistor across the coil. */
    private static final double CORE_OHMS = 1e5;
    private static final double CONTACT_OHMS = 0.05;

    private TapeHead head;
    private Inductor coil;
    private Switch record, play;
    private MagneticTape tape;
    private double place;
    private double speed;
    private boolean recording;
    private double toRun = Double.POSITIVE_INFINITY;
    private double square, span;
    private double level, current;

    public TapeHeadDevice(long id) {
        super(id);
    }

    @Override
    public int terminalCount() {
        return 4;
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        int hot = circuit.addNode(), a = circuit.addNode(), b = circuit.addNode();
        record = circuit.add(new Switch(t[RECORD], hot, recording, CONTACT_OHMS, Switch.DEFAULT_OFF_RESISTANCE));
        play = circuit.add(new Switch(t[PLAY], hot, playing(), CONTACT_OHMS, Switch.DEFAULT_OFF_RESISTANCE));
        circuit.add(new Resistor(t[PLAY_COMMON], t[COMMON], CONTACT_OHMS));
        circuit.add(new Resistor(hot, t[COMMON], CORE_OHMS));
        circuit.add(new Resistor(hot, a, OHMS));
        // backward Euler: with next to nothing on it the coil would ring from step to step otherwise,
        // and make tenths of volts of the last digits of a nonlinear network's solution
        coil = circuit.add(new Inductor(a, b, HENRIES, 0, false));
        head = circuit.add(new TapeHead(t[COMMON], b, coil));
        head.run(tape, place, speed, recording);
        head.letRun(toRun);
        circuit.keepAwake(hot);
        circuit.keepAwake(a);
        circuit.keepAwake(b);
    }

    /**
     * What the keys and the shaft have the tape do from now on.
     *
     * @param tape  the reel on it, or null
     * @param place where on the tape the head stands ({@link #place} unless it was wound)
     * @param speed cells a second, 0 to stand still
     */
    public void run(MagneticTape tape, double place, double speed, boolean recording) {
        this.tape = tape;
        this.place = place;
        this.speed = speed;
        this.recording = recording;
        if (record != null) {
            record.setClosed(recording);
            play.setClosed(playing());
        }
        if (head != null) {
            head.run(tape, place, speed, recording);
        }
    }

    /**
     * Has the tape run for {@code seconds} more of the network's time and then wait, for a circuit on these wires that keeps its
     * own time and is still busy with what it had of the tape; infinite, it waits for nobody. Only between ticks.
     */
    @Override
    public void letRun(double seconds) {
        toRun = seconds;
        if (head != null) {
            head.letRun(seconds);
        }
    }

    /** How much longer it is to run before it waits, s. */
    @Override
    public double toRun() {
        return toRun;
    }

    /** Whether the head is there to be listened to: a tape is on it, moving or not. */
    private boolean playing() {
        return tape != null && !recording;
    }

    @Override
    protected boolean samplesSubSteps() {
        return true;
    }

    @Override
    protected void subStep(double time, double dt) {
        double x = recording ? (coil.current() - TapeHead.BIAS) / TapeHead.SPREAD : head.voltage();
        square += x * x * dt;
        span += dt;
    }

    @Override
    protected void beforeStep(double dt) {
        head.hold(true);
    }

    @Override
    protected void afterStep(double dt) {
        head.hold(false);
        place = head.place();
        toRun = head.toRun();
        level = span > 0 ? Math.sqrt(square / span) : 0;
        current = coil.current();
        square = span = 0;
    }

    /** The cell in the gap. */
    public double place() {
        return place;
    }

    /** Whether there is a tape and it moves. */
    @Override
    public boolean isRunning() {
        return tape != null && speed > 0;
    }

    public boolean isRecording() {
        return recording;
    }

    /** RMS over the last tick: of the voltage the tape induces while it plays, V; or recording, of how far from the bias the current is, of what saturates. */
    public double level() {
        return level;
    }

    /** The current into the head, A. */
    public double current() {
        return current;
    }

    @Override
    public Domain domain() {
        return Domain.ANY;
    }

    /** What comes off a tape is millivolts. */
    @Override
    public boolean isFaint(int terminal) {
        return terminal == PLAY;
    }
}
