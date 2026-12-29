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

import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.Carriage.DimensionalCarriageEntity;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.entity.TravellingPoint;
import com.simibubi.create.infrastructure.config.AllConfigs;
import io.github.bernasdzn.voltaic.VoltaicConfig;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Connection;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.TractionDevice;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A train with motors aboard: where its pantographs and wheels touch the line, and what the motors get from there. */
public final class OverheadPower extends TrainPower {
    /** Current that draws an arc when the wire is left, amps. */
    private static final double ARC_AMPS = 8;

    /** What keeps a train from being an electric one just now. */
    public enum State { ON_LINE, NO_WIRE, NO_RAILS, NO_VOLTS, TOO_MANY_VOLTS }

    private record Pantograph(Carriage carriage, BlockPos at, float yaw) {}

    private final List<Pantograph> pantographs;
    private final int motors;
    @Nullable private TractionDevice device;
    private State state = State.NO_WIRE;

    private OverheadPower(Train train, int motors, int blocks, List<Pantograph> pantographs) {
        super(train, blocks, BOGEY_KG);
        this.motors = motors;
        this.pantographs = List.copyOf(pantographs);
    }

    /** Null if the train has no pantograph or no motor. */
    @Nullable
    static OverheadPower on(Train train) {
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
        return motors == 0 || pantographs.isEmpty() ? null : new OverheadPower(train, motors, blocks, pantographs);
    }

    public State state() {
        return state;
    }

    public int motors() {
        return motors;
    }

    @Nullable
    public TractionDevice device() {
        return device;
    }

    @Override
    protected double strongest() {
        return TractionDevice.strongestPull(motors);
    }

    @Override
    public double drag(double speed) {
        return 9.81 * 0.004 * kilograms() + 0.15 * speed * speed;
    }

    @Override
    protected double aims() {
        return VoltaicConfig.ELECTRIC_TRAIN_TOP_SPEED.get();
    }

    /** Like a fuelled train. */
    @Override
    public float turning(float ordinary) {
        return Math.max(ordinary, AllConfigs.server().trains.poweredTrainTurningTopSpeed.getF() / 20);
    }

    @Override
    protected Component reading() {
        TractionDevice d = device;
        return switch (state) {
            case NO_WIRE -> Component.translatable("voltaic.train.no_wire").withStyle(ChatFormatting.GRAY);
            case NO_RAILS -> Component.translatable("voltaic.train.no_rails").withStyle(ChatFormatting.GOLD);
            case NO_VOLTS -> Component.translatable("voltaic.train.no_volts", d == null ? "0" : number(Math.abs(d.volts())),
                (int) TractionDevice.LEAST_VOLTS).withStyle(ChatFormatting.GOLD);
            case TOO_MANY_VOLTS -> Component.translatable("voltaic.train.too_many_volts", number(Math.abs(d.volts())),
                number(d.mostVolts())).withStyle(ChatFormatting.RED);
            case ON_LINE -> Component.translatable(d.watts() < -1 ? "voltaic.train.giving" : "voltaic.train.taking",
                number(Math.abs(d.volts())), number(Math.abs(d.amps())), String.format(Locale.ROOT, "%.1f", Math.abs(d.watts()) / 1000),
                number(speed()))
                .withStyle(d.watts() < -1 ? ChatFormatting.GREEN : ChatFormatting.WHITE);
        };
    }

    @Override
    void leave() {
        if (device != null && grid != null && grid.grid().device(device.id()) == device) {
            grid.grid().removeDevice(device.id());
        }
        device = null;
        state = State.NO_WIRE;
        super.leave();
    }

    @Override
    protected boolean serve(ServerLevel level, LevelGrid in, TravellingPoint wheel, double wanted, List<Device> moved) {
        if (device == null) {
            device = new TractionDevice(in.spareId(BlockPos.containing(wheel.getPosition(train.graph))), motors, pantographs.size());
            in.grid().addDevice(device);
        }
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
        state = !wire ? State.NO_WIRE : rail == null ? State.NO_RAILS : live ? State.ON_LINE
            : device.isOverVolts() ? State.TOO_MANY_VOLTS : State.NO_VOLTS;
        if (!live && !wire && train.speed == 0) {
            offLine();
        }

        device.ask(live ? wanted : 0, train.speed * 20);
        return live;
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
