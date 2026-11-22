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
import io.github.bernasdzn.voltaic.solver.board.Audio;
import io.github.bernasdzn.voltaic.solver.element.Inductor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;

/**
 * A horn loudspeaker: a voice coil (resistance and inductance in series) whose current
 * moves the diaphragm. It plays the coil's current as the solver computes it, step by step,
 * resampled at {@link Audio#RATE}; the DC through the coil (which a diaphragm can't play)
 * is followed out by a slow mean. Held far over its rating the coil burns open.
 */
public class LoudspeakerDevice extends TwoTerminalDevice<Resistor> {
    /** Voice coil time constant L/R. */
    public static final double COIL_TIME_CONSTANT = 6e-5;
    /** The coil burns after this long at {@link #BURN_RATIO} times its rated power. */
    public static final double BURN_SECONDS = 2;
    public static final double BURN_RATIO = 4;

    private final double impedance;
    private final double ratedWatts;
    private final double loudWatts;
    private final Audio audio;
    private final double ratedCurrent;
    private int mid;
    private double mean;
    private double square;
    private double span;
    private volatile double loudness;
    private double wear;
    private volatile boolean burnt;

    /**
     * {@code loudWatts}: the electrical power at which it plays at full volume (a horn turns
     * a fair share of a watt into a lot of sound).
     */
    public LoudspeakerDevice(long id, double impedance, double ratedWatts, double loudWatts, boolean burnt) {
        super(id);
        this.impedance = impedance;
        this.ratedWatts = ratedWatts;
        this.loudWatts = loudWatts;
        this.burnt = burnt;
        ratedCurrent = Math.sqrt(ratedWatts / impedance);
        audio = new Audio(Math.sqrt(loudWatts / impedance));
    }

    @Override
    protected Resistor createElement(Circuit circuit, int a, int b) {
        mid = circuit.addNode();
        Resistor coil = circuit.add(new Resistor(a, mid, burnt ? 1e9 : impedance));
        circuit.add(new Inductor(mid, b, impedance * COIL_TIME_CONSTANT));
        return coil;
    }

    @Override
    protected boolean samplesSubSteps() {
        return true;
    }

    @Override
    protected void subStep(double time, double dt) {
        if (element == null || dt <= 0) {
            return;
        }
        double i = burnt ? 0 : element.current();
        mean += (i - mean) * Math.min(1, dt / 0.02);
        double ac = i - mean;
        synchronized (audio) {
            audio.sample(dt, ac);
        }
        square += ac * ac * dt;
        span += dt;
        double watts = i * i * impedance;
        if (watts > BURN_RATIO * ratedWatts) {
            wear += dt;
            if (wear > BURN_SECONDS && !burnt) {
                burnt = true;
                element.setResistance(1e9);
            }
        } else {
            wear = Math.max(0, wear - dt * 0.25);
        }
    }

    @Override
    protected void afterStep(double dt) {
        super.afterStep(dt);
        if (span > 0) {
            loudness = Math.min(2, Math.sqrt(square / span) / ratedCurrent);
        }
        square = 0;
        span = 0;
    }

    /** What it played since the last call, oldest first, scaled to its full volume (-1..1). */
    public float[] takeAudio() {
        synchronized (audio) {
            return audio.take();
        }
    }

    /** RMS of what it played over the last tick, relative to its rated power's current. */
    public double loudness() {
        return loudness;
    }

    /** Burns the coil open (a horn that burnt out before the world was saved). */
    public void burn() {
        burnt = true;
        if (element != null) {
            element.setResistance(1e9);
        }
    }

    public boolean burnt() {
        return burnt;
    }

    public double impedance() {
        return impedance;
    }

    /** The electrical power at which it plays at full volume. */
    public double loudWatts() {
        return loudWatts;
    }

    public double ratedWatts() {
        return ratedWatts;
    }
}
