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
import com.simibubi.create.content.trains.entity.Carriage.DimensionalCarriageEntity;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.entity.TravellingPoint;
import io.github.bernasdzn.voltaic.VoltaicConfig;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Connection;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.TractionDevice;
import java.util.ArrayList;
import java.util.List;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The electric side of a train on the server: where its pantographs and wheels touch the line, what its motors
 * get from there, and what that does to its speed.
 *
 * <p>Electricity only adds to what every Create train can do. Without a line, or with a dead one, it is the
 * ordinary train: pushed by nobody knows what at 3 m/s&sup2; up to 28 m/s. On a live line its motors push as well, with the
 * force that the line's volts give them, against the train's weight; past the ordinary train's top speed they are
 * all that pushes, against the drag. Braking, they feed the line, but never more than they have put into the
 * train themselves: what Create gives for nothing can't be sold.
 */
public final class TrainPower {
    /** What a block weighs, and a bogey, kg: in proportion to machines of this size, of tens of kilowatts. */
    public static final double BLOCK_KG = 5, BOGEY_KG = 150;
    /** The hardest a train speeds up or slows down, m/s&sup2;: more would throw the passengers over. */
    public static final double HARDEST = 6;
    /** How quickly the driver evens out what is left to the speed wanted, seconds. */
    private static final double EASE = 0.5;
    /** Ticks that a train counts as on the line after it was last: a gap in the wire is no reason to slow down. */
    private static final int BRIDGED = 40;
    /** Current that draws an arc when the wire is left, amps. */
    private static final double ARC_AMPS = 8;
    private static final double TICK = LevelGrid.TICK_SECONDS;

    /** What keeps a train from being an electric one just now. */
    public enum State { ON_LINE, NO_WIRE, NO_RAILS, NO_VOLTS, TOO_MANY_VOLTS }

    /** What a {@link Train} is given to keep this by. */
    public interface Holder {
        /** Null for a train without pantographs or motors, and on clients. */
        @Nullable
        TrainPower voltaic$power();
    }

    private record Pantograph(Carriage carriage, BlockPos at, float yaw) {}

    private final Train train;
    private final List<Pantograph> pantographs = new ArrayList<>();
    private final int motors;
    private final double kilograms;
    @Nullable private LevelGrid grid;
    @Nullable private TractionDevice device;

    private State state = State.NO_WIRE;
    private long liveAt = Long.MIN_VALUE / 2, now;
    /** From the line's last tick: newtons, forward or (below 0) braking. */
    private double force;
    /** What is wanted of the motors for the next one. */
    private double wanted;
    /** What the motors have put into the train's motion and not had back, joules. */
    private double lent;

    private TrainPower(Train train, int motors, int blocks, List<Pantograph> pantographs) {
        this.train = train;
        this.motors = motors;
        this.pantographs.addAll(pantographs);
        int bogeys = 0;
        for (Carriage c : train.carriages) {
            bogeys += c.isOnTwoBogeys() ? 2 : 1;
        }
        kilograms = blocks * BLOCK_KG + bogeys * BOGEY_KG;
    }

    /** The power of a train with these carriages, or null if it has no pantograph or no motor. */
    @Nullable
    public static TrainPower of(Train train) {
        List<Pantograph> pantographs = new ArrayList<>();
        int motors = 0, blocks = 0;
        for (Carriage c : train.carriages) {
            TrainEquipment e = ((TrainEquipment.Holder) c).voltaic$equipment();
            for (BlockPos p : e.pantographs()) {
                pantographs.add(new Pantograph(c, p, e.yaw()));
            }
            motors += e.motors();
            blocks += e.blocks();
        }
        return motors == 0 || pantographs.isEmpty() ? null : new TrainPower(train, motors, blocks, pantographs);
    }

    // ---- readings ------------------------------------------------------------------

    public State state() {
        return state;
    }

    public int motors() {
        return motors;
    }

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

    @Nullable
    public TractionDevice device() {
        return device;
    }

    /** On a live line, or across a short gap from one. */
    public boolean isLive() {
        return now - liveAt <= BRIDGED;
    }

    // ---- what it does to the train's speed -------------------------------------------

    /** Rolling and air resistance at {@code speed} m/s, newtons. */
    public double drag(double speed) {
        return 9.81 * 0.004 * kilograms + 0.15 * speed * speed;
    }

    /** The rate at which the train brakes, in Create's units, where an ordinary one brakes at {@code ordinary}: the motors brake it too, live line or not. */
    public float braking(float ordinary) {
        double motor = TractionDevice.strongestPull(motors) / kilograms;
        return (float) Math.max(ordinary, Math.min(HARDEST, ordinary * 400 + motor) / 400);
    }

    public float topSpeed(float ordinary) {
        return isLive() ? (float) Math.max(ordinary, VoltaicConfig.ELECTRIC_TRAIN_TOP_SPEED.get() / 20) : ordinary;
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

    void leave() {
        if (device != null && grid != null && grid.grid().device(device.id()) == device) {
            grid.grid().removeDevice(device.id());
        }
        device = null;
        grid = null;
        force = 0;
    }

    /** Each tick while the grid of {@code level} is idle. Adds what has come to another network to {@code moved}. */
    void service(ServerLevel level, LevelGrid in, List<Device> moved) {
        TravellingPoint wheel = train.graph == null || train.derailed ? null : train.carriages.get(0).leadingBogey().leading();
        if (wheel != null && (wheel.edge == null || wheel.node1 == null || wheel.node2 == null || wheel.edge.isInterDimensional())) {
            wheel = null;
        }
        boolean here = wheel != null && wheel.node1.getLocation().getDimension().equals(level.dimension());
        if (!here) {
            if (grid == in) {
                leave();
                state = State.NO_WIRE;
            }
            return;
        }
        if (grid != in) {
            leave();
            grid = in;
        }
        if (device == null) {
            device = new TractionDevice(in.spareId(BlockPos.containing(wheel.getPosition(train.graph))), motors, pantographs.size());
            in.grid().addDevice(device);
        }
        now = level.getGameTime();

        // what the last tick brought
        boolean solved = device.network() != null && !device.network().isPaused();
        boolean live = solved && device.isLive();
        force = live ? device.force() : 0;
        double amps = Math.abs(device.amps());

        // where it is now
        boolean join = false, wire = false;
        for (int i = 0; i < pantographs.size(); i++) {
            Vec3 foot = foot(pantographs.get(i), level);
            OverheadLine.Touch<CableLink> t = foot == null ? null : in.overhead().above(foot);
            Connection was = device.on(i), on = t == null ? null : t.wire().wire();
            join |= device.slide(i, on, t == null ? 0 : t.along(), on == null ? null : in.grid().device(on.a().device()));
            wire |= on != null;
            if (was != null && on != was && live && foot != null && !joined(was, on)) {
                arc(level, foot, amps);
            }
        }
        RailNet.Place rail = in.rails().at(wheel.node1, wheel.node2, wheel.position, wheel.edge);
        join |= device.slide(device.wheels(), rail == null ? null : rail.on(), rail == null ? 0 : rail.along(),
            rail == null ? null : in.grid().device(rail.on().a().device()));
        if (join) {
            moved.add(device);
        }
        if (live) {
            liveAt = now;
        }
        state = !wire ? State.NO_WIRE : rail == null ? State.NO_RAILS : live ? State.ON_LINE
            : device.isOverVolts() ? State.TOO_MANY_VOLTS : State.NO_VOLTS;
        if (!live && !wire && train.speed == 0) {
            liveAt = Long.MIN_VALUE / 2;
        }

        device.ask(live ? wanted : 0, train.speed * 20);
        wanted = 0; // unless the driver asks again
        if (train.speed == 0) {
            lent = 0;
        }
    }

    /** Whether two contact wires meet at a bracket: the pan slides from one to the other without a break. */
    private static boolean joined(Connection a, @Nullable Connection b) {
        return b != null && (a.touches(b.a().device()) || a.touches(b.b().device()));
    }

    /** The middle of the foot of a pantograph in the world, or null while its carriage is on its way through a portal. */
    @Nullable
    private static Vec3 foot(Pantograph p, ServerLevel level) {
        DimensionalCarriageEntity e = p.carriage.getDimensionalIfPresent(level.dimension());
        if (e == null || e.positionAnchor == null || e.rotationAnchors.getFirst() == null || e.rotationAnchors.getSecond() == null) {
            return null;
        }
        Vec3 d = e.rotationAnchors.getFirst().subtract(e.rotationAnchors.getSecond());
        double yaw = Math.toDegrees(Math.atan2(d.z, d.x)) + 180;
        double pitch = -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        // as Create turns the carriage's blocks (OrientedContraptionEntity.applyRotation); the foot is the middle of the block's floor
        Vec3 v = new Vec3(p.at.getX(), p.at.getY() - 0.5, p.at.getZ());
        v = VecHelper.rotate(v, p.yaw, Axis.Y);
        v = VecHelper.rotate(v, pitch, Axis.Z);
        v = VecHelper.rotate(v, -yaw, Axis.Y);
        return v.add(e.positionAnchor).add(0, 0.5, 0);
    }

    /** The wire is left with current in it. */
    private static void arc(ServerLevel level, Vec3 foot, double amps) {
        if (amps < ARC_AMPS) {
            return;
        }
        Vec3 at = foot.add(0, 1.6, 0);
        int n = (int) Math.min(24, 4 + amps / 6);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, n, 0.3, 0.05, 0.3, 0.35);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_TWINKLE_FAR, SoundSource.BLOCKS, 0.5f, 1.8f);
    }
}
