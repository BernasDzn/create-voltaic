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
 * The front end of a big inverter: a choke, a chopper, and behind it a link of capacitors held at a
 * voltage far above the line's. Averaged over its switching, a chopper is a source that the controller sets
 * anywhere between nothing and the link's volts: a little under the line's and the current grows, a little
 * over and it falls, and below zero power runs back into the line.
 *
 * <p>What the inverter behind it takes is {@linkplain #setLoad set} in watts and comes out of the link; the
 * controller draws as much from the line as keeps the link full, within {@linkplain #setLimits limits}. What
 * comes back from the inverter and the line won't have goes into a braking resistor.
 *
 * <p>Works with the line either way round. {@link #current()} runs from terminal 0 to terminal 1.
 */
public class BoostConverter extends Element {
    /** How quickly the current is brought to where it should be, seconds. */
    private static final double CURRENT_LOOP = 0.004;
    /** How quickly the link is filled up again. */
    private static final double LINK_LOOP = 0.05;
    /** Of its rated volts, where the braking resistor cuts in. */
    private static final double SPILLS = 1.06;

    private final double henries;
    private final double ohms;
    private final double farads;
    private final double linkVolts;

    private boolean closed;
    private double load;
    private double mostIn, mostBack, chargeAmps, floor, ceiling;
    private double joules;
    private double burnt;

    private double h;
    /** Where the current should be at the end of this step, in the line's direction. */
    private double aim;
    private Does does;
    private double way = 1; // the line's polarity
    private double i, i0;

    /**
     * @param henries   the choke
     * @param ohms      its winding, and what the switches drop
     * @param farads    the link
     * @param linkVolts what it is held at
     */
    public BoostConverter(int positive, int negative, double henries, double ohms, double farads, double linkVolts) {
        super(positive, negative);
        if (!(henries > 0) || !(ohms > 0) || !(farads > 0) || !(linkVolts > 0)) {
            throw new IllegalArgumentException("bad converter");
        }
        this.henries = henries;
        this.ohms = ohms;
        this.farads = farads;
        this.linkVolts = linkVolts;
    }

    /** Closes the line contactor, or opens it. */
    public void setClosed(boolean closed) {
        if (closed != this.closed) {
            this.closed = closed;
            i = i0 = 0;
            requestRestamp();
        }
    }

    public boolean isClosed() {
        return closed;
    }

    /** What the inverter takes out of the link, watts; negative when it puts some in. */
    public void setLoad(double watts) {
        this.load = watts;
    }

    /**
     * @param mostIn     the most to draw, amps
     * @param mostBack   the most to give back
     * @param chargeAmps the most to fill an empty link with
     * @param floor      volts that the line is not pulled below
     * @param ceiling    volts at which nothing more is given back
     */
    public void setLimits(double mostIn, double mostBack, double chargeAmps, double floor, double ceiling) {
        this.mostIn = mostIn;
        this.mostBack = mostBack;
        this.chargeAmps = chargeAmps;
        this.floor = floor;
        this.ceiling = ceiling;
    }

    /** What the link holds, joules. */
    public double joules() {
        return joules;
    }

    public void setJoules(double joules) {
        this.joules = Math.max(0, joules);
    }

    public double fullJoules() {
        return farads * linkVolts * linkVolts / 2;
    }

    public double linkVolts() {
        return Math.sqrt(2 * joules / farads);
    }

    /** What the braking resistor has burnt since the last look, joules. */
    public double takeBurnt() {
        double b = burnt;
        burnt = 0;
        return b;
    }

    @Override
    public double current() {
        return i0;
    }

    @Override
    protected int voltageSourceCount() {
        return 1;
    }

    @Override
    protected boolean storesEnergy() {
        return true;
    }

    @Override
    protected boolean storesInBranchCurrent() {
        return true;
    }

    /** Its controller looks at the line and the link this often while there is work to do. */
    @Override
    protected double maxStep() {
        return closed && Math.abs(load) > 1000 ? LINK_LOOP / 5 : Double.POSITIVE_INFINITY;
    }

    @Override
    public boolean isNonLinear() {
        return true;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        int row = s.voltageSourceIndex(vs(0));
        s.stampMatrix(node(0), row, 1);
        s.stampMatrix(node(1), row, -1);
    }

    @Override
    protected void startIteration(double dt) {
        h = dt;
        i = i0;
        does = null;
        if (!closed) {
            return;
        }
        double line = volts(0) - volts(1);
        if (Math.abs(i0) < 1) {
            way = line < 0 ? -1 : 1;
        }
        double v = Math.max(1, line * way), now = i0 * way;
        double fill = (fullJoules() - joules) / Math.max(LINK_LOOP, 5 * dt);
        double most = Math.min(mostIn, Math.max(0, load) / v + chargeAmps);
        double wanted = Math.max(-mostBack, Math.min(most, (load + fill) / v));
        if (wanted > 0 && v < floor) {
            wanted = Math.min(wanted, Math.max(0, now) * v / floor);
        }
        aim = now + (wanted - now) * dt / (CURRENT_LOOP + dt);
    }

    /** What the chopper does in this step: holds the current, or is at the end of what it can do. */
    private enum Does {
        /** Open, or nobody takes what it would give. */
        NOTHING,
        THE_CURRENT,
        /** Shorts the line through the choke, and it still brings less than is wanted. */
        ALL_IT_CAN,
        /** Would push the line past the ceiling, and holds it there. */
        THE_CEILING
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        int row = s.voltageSourceIndex(vs(0));
        double r = ohms + henries / h, kept = henries / h * i0 * way;
        Does now = Does.NOTHING;
        if (closed) {
            double v = (volts(0) - volts(1)) * way, e = v - r * aim + kept;
            if (aim >= 0) {
                now = e < 0 ? Does.ALL_IT_CAN : Does.THE_CURRENT;
            } else {
                now = e <= ceiling ? Does.THE_CURRENT : v - ceiling + kept < 0 ? Does.THE_CEILING : Does.NOTHING;
            }
        }
        if (now != does) {
            if (does != null) {
                it.notConverged();
            }
            it.jacobianMoved();
            does = now;
        }
        boolean source = now == Does.ALL_IT_CAN || now == Does.THE_CEILING;
        // V(0) - V(1) = R i + L di/dt + E: backward Euler, as it can meet the coils of dynamos at a node
        s.stampMatrix(row, node(0), source ? 1 : 0);
        s.stampMatrix(row, node(1), source ? -1 : 0);
        s.stampMatrix(row, row, source ? -r : 1);
        s.stampRightSide(row, way * switch (now) {
            case NOTHING -> 0;
            case THE_CURRENT -> aim;
            case ALL_IT_CAN -> -kept;
            case THE_CEILING -> ceiling - kept;
        });
    }

    @Override
    protected void setVoltageSourceCurrent(int index, double current) {
        i = current;
    }

    @Override
    protected void stepFinished(double dt) {
        double in = 0;
        if (closed) {
            double e = (volts(0) - volts(1) - ohms * i - henries * (i - i0) / dt) * way;
            // (an empty link is filled through a resistor, which is left out once it has the line's volts)
            in = Math.min(e, linkVolts() + 1) * i * way;
        }
        i0 = i;
        joules = Math.max(0, joules + (in - load) * dt);
        double most = fullJoules() * SPILLS * SPILLS;
        if (joules > most) {
            burnt += joules - most;
            joules = most;
        }
    }

    @Override
    protected void rollback() {
        i = i0;
    }
}
