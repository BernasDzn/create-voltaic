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
package io.github.bernasdzn.voltaic.content.railway;

import com.simibubi.create.Create;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.entity.TravellingPoint;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * The electric side of a train on the server: what pushes it, and what that does to its speed. Either it has motors
 * and takes their current from a wire ({@link OverheadPower}), or it floats over a guideway with the motor in
 * that ({@link GuidewayPower}).
 *
 * <p>Electricity only adds to what every Create train can do. Without a line, or with a dead one, it is the
 * ordinary train: pushed by nobody knows what at 3 m/s&sup2; up to 28 m/s. On a live line the motors push as well, with the
 * force that the line's volts give them, against the train's weight; past the ordinary train's top speed they are
 * all that pushes, against the drag. Braking, they feed the line, but never more than they have put into the
 * train themselves: what Create gives for nothing can't be sold.
 */
public abstract class TrainPower {
    /** What a block weighs, and a bogey, kg: in proportion to machines of this size, of tens of kilowatts. */
    public static final double BLOCK_KG = 5, BOGEY_KG = 150;
    /** The hardest a train speeds up or slows down, m/s&sup2;: more would throw the passengers over. */
    public static final double HARDEST = 6;
    /** How quickly the driver evens out what is left to the speed wanted, seconds. */
    private static final double EASE = 0.5;
    /** Ticks that a train counts as on the line after it was last: a gap is no reason to slow down. */
    private static final int BRIDGED = 40;
    private static final double TICK = LevelGrid.TICK_SECONDS;

    /** What a {@link Train} is given to keep this by. */
    public interface Holder {
        /** Null for a train that has nothing electric to push it, and on clients. */
        @Nullable
        TrainPower voltaic$power();
    }

    protected final Train train;
    private final double kilograms;
    @Nullable protected LevelGrid grid;

    private long liveAt = Long.MIN_VALUE / 2, now;
    /** From the line's last tick: newtons, forward or (below 0) braking. */
    protected double force;
    /** What is wanted of the motors for the next one. */
    private double wanted;
    /** What the motors have put into the train's motion and not had back, joules. */
    private double lent;

    protected TrainPower(Train train, int blocks, double bogeyKg) {
        this.train = train;
        kilograms = blocks * BLOCK_KG + bogeys(train) * bogeyKg;
    }

    protected static int bogeys(Train train) {
        int bogeys = 0;
        for (Carriage c : train.carriages) {
            bogeys += c.isOnTwoBogeys() ? 2 : 1;
        }
        return bogeys;
    }

    /** The power of a train with these carriages, or null if nothing electric pushes it. */
    @Nullable
    public static TrainPower of(Train train) {
        TrainPower guided = GuidewayPower.on(train);
        return guided != null ? guided : OverheadPower.on(train);
    }

    // ---- what kind of train it is --------------------------------------------------

    /** The most its motors can push it with, newtons. */
    protected abstract double strongest();

    /** Rolling and air resistance at {@code speed} m/s, newtons. */
    public abstract double drag(double speed);

    /** The speed that it aims for on a live line, m/s. */
    protected abstract double aims();

    /** The speed at which it takes a bend on a live line, blocks per tick, where an ordinary one takes it at {@code ordinary}. */
    public abstract float turning(float ordinary);

    /** What the driver's instruments say. */
    protected abstract Component reading();

    /**
     * Each tick while the grid of {@code level} is idle, with the train in that level: sees where it is, reads what
     * the last tick brought ({@link #force}) and asks for {@code wanted} newtons in the next one. Adds what has
     * come to another network to {@code moved}. Returns whether the line is live.
     */
    protected abstract boolean serve(ServerLevel level, LevelGrid grid, TravellingPoint wheel, double wanted, List<Device> moved);

    /** Nothing holds it here any longer: it has gone, or left the dimension. */
    void leave() {
        grid = null;
        force = 0;
    }

    // ---- readings ------------------------------------------------------------------

    /** Blocks per second, whichever way. */
    public double speed() {
        return Math.abs(train.speed) * 20;
    }

    public double kilograms() {
        return kilograms;
    }

    public double force() {
        return force;
    }

    /** On a live line, or across a short gap from one. */
    public boolean isLive() {
        return now - liveAt <= BRIDGED;
    }

    protected static String number(double v) {
        return String.format(Locale.ROOT, "%.0f", v);
    }

    // ---- what it does to the train's speed -------------------------------------------

    /** The rate at which the train brakes, in Create's units, where an ordinary one brakes at {@code ordinary}: the motors brake it too, live line or not. */
    public float braking(float ordinary) {
        double motor = strongest() / kilograms;
        return (float) Math.max(ordinary, Math.min(HARDEST, ordinary * 400 + motor) / 400);
    }

    public float topSpeed(float ordinary) {
        return isLive() ? (float) Math.max(ordinary, aims() / 20) : ordinary;
    }

    /** Called before the train's speed is brought nearer to {@code train.targetSpeed}. */
    public void beforeApproach(float ordinaryTop) {
        // held by nothing but its motors, a train goes slower as soon as they give too little; Create thinks it has arrived
        if (train.speed != 0 && train.speed == train.targetSpeed && Math.abs(train.speed) > ordinaryTop + 1e-6) {
            train.speed -= Math.signum(train.speed) * 1e-5;
        }
    }

    /**
     * How much faster the train gets this tick, or slower, in blocks per tick; Create applies it towards the speed wanted.
     *
     * @param ordinary    what an ordinary train would do
     * @param ordinaryTop the top speed of an ordinary train
     */
    public double approach(double ordinary, float ordinaryTop) {
        double v = train.speed * 20, target = train.targetSpeed * 20, speed = Math.abs(v);
        double way = v != 0 ? Math.signum(v) : Math.signum(target);
        double left = target * way - speed; // m/s still to gain
        if (left > 0) {
            double push = speed < ordinaryTop * 20 - 1e-3 ? ordinary * 400 : 0;
            double against = push > 0 ? 0 : drag(speed); // (Create's push takes no notice of it)
            double given = Math.max(0, force);
            wanted = isLive() ? Math.max(0, kilograms * (Math.min(HARDEST, left / EASE) - push) + against) : 0;
            if (left / EASE < push) {
                wanted = against;
            }
            lent += given * speed * TICK;
            double a = push + (given - against) / kilograms;
            return push > 0 ? Math.max(push, Math.min(HARDEST, a)) / 400 : Math.min(HARDEST, a) / 400;
        }
        double a = braking((float) ordinary) * 400;
        lent = Math.min(lent, kilograms * v * v / 2);
        double back = Math.max(0, -force) * speed * TICK;
        lent = Math.max(0, lent - back);
        double most = lent / Math.max(1, speed) / (4 * TICK); // so that it isn't overdrawn before the next look
        wanted = -Math.min(most, Math.max(0, kilograms * Math.min(a, -left / EASE) - drag(speed)));
        return a / 400;
    }

    // ---- the line --------------------------------------------------------------------

    /** Whether the train is one that a grid should still look after. */
    boolean isGone() {
        return train.invalid || Create.RAILWAYS.trains.get(train.id) != train;
    }

    /** Where its foremost wheel is, or null if it isn't on tracks in {@code level}. */
    @Nullable
    TravellingPoint wheel(ServerLevel level) {
        TravellingPoint wheel = train.graph == null || train.derailed ? null : train.carriages.get(0).leadingBogey().leading();
        return wheel == null || wheel.edge == null || wheel.node1 == null || wheel.node2 == null || wheel.edge.isInterDimensional()
            || !wheel.node1.getLocation().getDimension().equals(level.dimension()) ? null : wheel;
    }

    /** Each tick while the grid of {@code level} is idle. Adds what has come to another network to {@code moved}. */
    void service(ServerLevel level, LevelGrid in, List<Device> moved) {
        TravellingPoint wheel = wheel(level);
        if (wheel == null) {
            if (grid == in) {
                leave();
            }
            return;
        }
        if (grid != in) {
            leave();
            grid = in;
        }
        now = level.getGameTime();
        if (serve(level, in, wheel, wanted, moved)) {
            liveAt = now;
        } else {
            force = 0;
        }
        wanted = 0; // unless the driver asks again
        if (train.speed == 0) {
            lent = 0;
        }
    }

    /** Forgets at once that there was a line. */
    protected final void offLine() {
        liveAt = Long.MIN_VALUE / 2;
    }
}
