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
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Where a computer's network port is on its cable: behind a transformer of its own a driver, that puts {@link #VOLTS} on the
 * line one way round or the other while it sends, and a receiver that always listens, to its own as well.
 *
 * <p>What is sent and heard are {@link Change}s, each with its time, as the two sides have clocks of their own (see
 * {@link io.github.bernasdzn.voltaic.solver.grid.TakesTurns}).
 */
public class LineTap extends Element {
    /** The driver's volts, and the ohms it has. */
    public static final double VOLTS = 3, OHMS = 50;
    /** What anybody else on the line sees of it. */
    public static final double REST_OHMS = 10_000;
    /** The receiver goes over when the line is this far the other way, volts. */
    public static final double LEAST = 0.3;

    /** Less than this is only the rounding, s. */
    private static final double SCRAP = 1e-9;

    /** From {@code at} on, seconds from the start of a turn, it is so: 1 or -1 one way round or the other, 0 nobody drives it. */
    public record Change(double at, int way) {}

    /** What outlives the circuit it is in. Only for between advances. */
    public static final class Line {
        private final ArrayDeque<Change> toSend = new ArrayDeque<>();
        private List<Change> heard = new ArrayList<>();
        private int way, hears = -1;
        private LineTap tap;
        /** Of this turn: how much has been, and how much there is of it. */
        private double been, turn = Double.POSITIVE_INFINITY;

        /** Has it run a turn of {@code seconds}, and then wait; infinite, it waits for nobody, and is silent. */
        public void letRun(double seconds) {
            if (seconds == Double.POSITIVE_INFINITY) {
                toSend.clear();
                heard.clear();
                if (way != 0) {
                    way = 0;
                    tap.requestRestamp();
                }
            }
            // (what the rounding left of the last turn comes first)
            for (int k = toSend.size(); k > 0; k--) {
                Change c = toSend.poll();
                toSend.add(new Change(Math.max(0, c.at - turn), c.way));
            }
            been = 0;
            turn = seconds;
        }

        public double toRun() {
            return turn - been > SCRAP ? turn - been : 0;
        }

        /** What it is to send in the turn it has just been given. */
        public void send(List<Change> changes) {
            toSend.addAll(changes);
        }

        /** What it heard since the last call; ways 1 and -1 only. */
        public List<Change> takeHeard() {
            List<Change> h = heard;
            heard = new ArrayList<>();
            return h;
        }

        public boolean sends() {
            return way != 0;
        }
    }

    private final Line line;
    private double now;

    public LineTap(int a, int b, Line line) {
        super(a, b);
        this.line = line;
        line.tap = this;
    }

    private boolean runs() {
        return line.toRun() > 0;
    }

    @Override
    protected boolean stampsStep() {
        return false;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        s.stampResistor(node(0), node(1), line.way == 0 ? REST_OHMS : OHMS);
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        if (line.way != 0) {
            s.stampCurrentSource(node(1), node(0), line.way * VOLTS / OHMS);
        }
    }

    @Override
    protected double nextBreakpoint(double time) {
        if (!runs()) {
            return Double.POSITIVE_INFINITY;
        }
        double at = line.toSend.isEmpty() ? line.turn : Math.min(line.turn, line.toSend.peek().at);
        double next = now + at - line.been;
        return next > time ? next : Double.POSITIVE_INFINITY;
    }

    @Override
    protected void stepFinished(double dt) {
        now = stepTime();
        if (!runs()) {
            return;
        }
        line.been += dt;
        if (line.turn < Double.POSITIVE_INFINITY) {
            double v = volts(0) - volts(1);
            if (v * line.hears < -LEAST) {
                line.hears = -line.hears;
                line.heard.add(new Change(line.been - dt, line.hears));
            }
        }
        int was = line.way;
        while (!line.toSend.isEmpty() && line.toSend.peek().at <= line.been + SCRAP) {
            line.way = line.toSend.poll().way;
        }
        if (was == 0 != (line.way == 0)) {
            requestRestamp();
        }
    }

    @Override
    public double current() {
        return line.way == 0 ? voltageDiff() / REST_OHMS : (voltageDiff() - line.way * VOLTS) / OHMS;
    }
}
