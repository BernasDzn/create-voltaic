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

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * The output end of an inverter: a pair of transistors for every line, which join it now to the one side of a link of
 * capacitors and now to the other, thousands of times a second and each time for as long as makes the mean over one
 * switching a sine wave. Averaged over that switching, every line is a source of its own behind a choke, and that is what
 * is solved here; what the lines take comes out of the link, joule for joule, and what they bring goes in.
 *
 * <p>The transistors stand so much current and no more. Where a line would draw more, its pair switches so that
 * it doesn't, and the voltage goes where it has to for that: into a dead short an inverter gives its limit, not a fault
 * current.
 *
 * <p>Terminals: the lines, then what they are measured from. {@link Brain} says after every step what comes next.
 */
public class Bridge extends Element {
    /** The controller: sets the {@link State}'s frequency and volts as it sees fit. */
    public interface Brain {
        void stepped(Bridge bridge, double dt);
    }

    /** What outlives the circuit; the device owns it. */
    public static final class State {
        /** Of the first line's wave, radians; how fast it turns, below 0 for the other sequence; and its height, volts. */
        public double angle, omega, peak;
        /** A second wave on top of it, a quarter behind the first: volts, peak. */
        public double behind;
        /** Whether it is joined to the lines. */
        public boolean closed;
        /** Amps out of every line at the last step, amps peak in step with the wave and lagging behind it. */
        final double[] amps;
        public double inStep, lagging;
        /** Of the volts on the lines: in step with the wave, and ahead of it by a quarter. */
        public double linesInStep, linesAhead;
        /** Joules that went out, all told; seconds that any line was at its limit. */
        public double joules, limited;
        /** Watts that go out, at the last step. */
        public double power;

        public State(int lines) {
            amps = new double[lines];
        }

        /** Opens it, and leaves nothing in the chokes. */
        public void drop() {
            closed = false;
            java.util.Arrays.fill(amps, 0);
            inStep = lagging = power = 0;
        }
    }

    private static final int FREE = 0, HIGH = 1, LOW = -1;
    /** How long the readings of one phase alone are smoothed over: it says nothing about itself in less than half a cycle. */
    private static final double SMOOTH = 0.02;
    /** Steps to a cycle. */
    private static final int STEPS = 32;

    private final int lines;
    private final double ohms, henries, most;
    private final State state;
    private final Brain brain;

    private double k;
    private double angle;
    private final double[] emf, amps, before, watts;
    private final int[] at;
    private boolean closed;

    /**
     * @param lines   one node for each
     * @param middle  what their volts are measured from
     * @param ohms    of a pair of switches and the choke
     * @param henries of the choke
     * @param most    amps, peak, that a pair of switches stands
     */
    public Bridge(int[] lines, int middle, double ohms, double henries, double most, State state, Brain brain) {
        super(java.util.stream.IntStream.concat(java.util.Arrays.stream(lines), java.util.stream.IntStream.of(middle)).toArray());
        if (!(ohms > 0) || !(henries > 0) || !(most > 0) || lines.length != 1 && lines.length != 3) {
            throw new IllegalArgumentException("bad bridge");
        }
        this.lines = lines.length;
        this.ohms = ohms;
        this.henries = henries;
        this.most = most;
        this.state = state;
        this.brain = brain;
        emf = new double[this.lines];
        amps = state.amps.clone();
        before = new double[this.lines];
        watts = new double[this.lines];
        at = new int[this.lines];
    }

    public State state() {
        return state;
    }

    private double phase(int line) {
        return -line * 2 * Math.PI / 3;
    }

    @Override
    protected int voltageSourceCount() {
        return lines;
    }

    @Override
    protected boolean storesEnergy() {
        return true;
    }

    @Override
    protected boolean storesInBranchCurrent() {
        return true;
    }

    @Override
    public boolean isNonLinear() {
        return true;
    }

    /** Often enough for a sine, and for finding out what is on the lines before it joins them. */
    @Override
    protected double maxStep() {
        double w = Math.max(2 * Math.PI * 5, Math.abs(state.omega));
        return state.closed || state.omega != 0 ? 2 * Math.PI / w / STEPS : Double.POSITIVE_INFINITY;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        k = henries / dt; // backward Euler: it meets the windings of motors at a node
        for (int n = 0; n < lines; n++) {
            int row = s.voltageSourceIndex(vs(n));
            s.stampMatrix(node(n), row, -1);
            s.stampMatrix(node(lines), row, 1);
        }
    }

    @Override
    protected void startIteration(double dt) {
        closed = state.closed;
        angle = state.angle + state.omega * dt;
        for (int n = 0; n < lines; n++) {
            emf[n] = state.peak * Math.sin(angle + phase(n)) - state.behind * Math.cos(angle + phase(n));
            before[n] = state.amps[n];
            at[n] = FREE;
        }
        first = true;
    }

    private boolean first;

    @Override
    protected void doStep(Stamper s, Iteration it) {
        for (int n = 0; n < lines; n++) {
            int row = s.voltageSourceIndex(vs(n));
            if (!closed) {
                s.stampMatrix(row, row, 1);
                continue;
            }
            int now = at[n];
            if (!first) {
                // what the pair has to put behind the choke for the current that the last round came to
                double e = volts(n) - volts(lines) + (ohms + k) * amps[n] - k * before[n];
                if (now == FREE && Math.abs(amps[n]) > most * 1.0001) {
                    now = amps[n] > 0 ? HIGH : LOW;
                } else if (now == HIGH && e > emf[n] + 1e-4 || now == LOW && e < emf[n] - 1e-4) {
                    now = FREE;
                }
            }
            if (now != at[n]) {
                at[n] = now;
                it.notConverged();
                it.jacobianMoved();
            }
            boolean free = now == FREE;
            s.stampMatrix(row, node(n), free ? 1 : 0);
            s.stampMatrix(row, node(lines), free ? -1 : 0);
            s.stampMatrix(row, row, free ? ohms + k : 1);
            s.stampRightSide(row, free ? emf[n] + k * before[n] : now * most);
        }
        first = false;
    }

    @Override
    protected void setVoltageSourceCurrent(int index, double current) {
        amps[index] = current;
    }

    @Override
    protected void stepFinished(double dt) {
        State st = state;
        double inStep = 0, lagging = 0, voltsInStep = 0, voltsAhead = 0;
        boolean limited = false;
        st.power = 0;
        for (int n = 0; n < lines; n++) {
            double v = volts(n) - volts(lines), sin = Math.sin(angle + phase(n)), cos = Math.cos(angle + phase(n));
            if (closed) {
                double e = v + (ohms + k) * amps[n] - k * before[n];
                double p = e * amps[n];
                st.joules += stepMean(watts[n], p) * dt;
                watts[n] = p;
                st.power += p;
                limited |= at[n] != FREE;
            } else {
                watts[n] = 0;
            }
            inStep += 2.0 / lines * amps[n] * sin;
            lagging -= 2.0 / lines * amps[n] * cos;
            voltsInStep += 2.0 / lines * v * sin;
            voltsAhead += 2.0 / lines * v * cos;
            st.amps[n] = amps[n];
        }
        double share = lines == 3 ? 1 : 1 - Math.exp(-dt / SMOOTH);
        st.inStep += (inStep - st.inStep) * share;
        st.lagging += (lagging - st.lagging) * share;
        st.linesInStep += (voltsInStep - st.linesInStep) * share;
        st.linesAhead += (voltsAhead - st.linesAhead) * share;
        if (limited) {
            st.limited += dt;
        }
        double a = angle % (2 * Math.PI);
        st.angle = a < 0 ? a + 2 * Math.PI : a;
        brain.stepped(this, dt);
        if (!st.closed && closed) {
            st.drop();
            java.util.Arrays.fill(amps, 0);
        }
    }

    /** Between steps: what the device {@linkplain State#drop dropped}. */
    public void quit() {
        java.util.Arrays.fill(amps, 0);
    }

    @Override
    protected void rollback() {
        System.arraycopy(state.amps, 0, amps, 0, lines);
    }

    /** Out of the first line. */
    @Override
    public double current() {
        return amps[0];
    }

    public double current(int line) {
        return amps[line];
    }

    /** On the first line, from the middle. */
    @Override
    public double voltageDiff() {
        return volts(0) - volts(lines);
    }

    /** Whether line {@code n} was held at its limit in the last step. */
    public boolean isLimited(int n) {
        return at[n] != FREE;
    }
}
