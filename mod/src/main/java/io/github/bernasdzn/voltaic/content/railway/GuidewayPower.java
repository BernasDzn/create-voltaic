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
import com.simibubi.create.content.trains.entity.CarriageBogey;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.entity.TravellingPoint;
import com.simibubi.create.infrastructure.config.AllConfigs;
import io.github.bernasdzn.voltaic.VoltaicConfig;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.GuidewayStationDevice;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/** A maglev train: magnets aboard and nothing else, pushed by whichever power station drives the guideway under it. */
public final class GuidewayPower extends TrainPower {
    /** Speed at which the magnets make as much drag as lift, m/s: it takes off about there, and floats the more easily the faster it goes. */
    private static final double TAKES_OFF = 1.5;
    /** What the air holds against a train with neither wheels nor pantographs nor motors in its wind: about half. */
    private static final double AIR = 0.07;
    /** Of skids on a guideway. */
    private static final double SLIDES = 0.03;

    private final int magnets;
    /** The station that drives it now, how far off, and the one that did in the last tick. */
    @Nullable private GuidewayStationDevice station, asked;
    private double distance;
    private boolean busy;

    private GuidewayPower(Train train, int blocks, int magnets) {
        super(train, blocks);
        this.magnets = magnets;
    }

    /** Null if the train has no magnets. */
    @Nullable
    static GuidewayPower on(Train train) {
        int magnets = 0, blocks = 0;
        for (Carriage c : train.carriages) {
            for (CarriageBogey b : c.bogeys) {
                if (b != null && b.getStyle() == MaglevBogeyBlock.STYLE) {
                    magnets++;
                }
            }
            blocks += ((TrainEquipment.Holder) c).voltaic$equipment().blocks();
        }
        return magnets == 0 ? null : new GuidewayPower(train, blocks, magnets);
    }

    /** From {@link Guideways}: the station that has it from now on; or none, with {@code distance} above 0 if there is one but it drives another train. */
    void give(@Nullable GuidewayStationDevice station, double distance) {
        this.station = station;
        this.distance = station == null ? Double.NaN : distance;
        this.busy = station == null && distance > 0;
    }

    @Nullable
    public GuidewayStationDevice station() {
        return station;
    }

    /** Blocks of guideway to that station. */
    public double distance() {
        return distance;
    }

    public int magnets() {
        return magnets;
    }

    @Override
    protected double strongest() {
        return GuidewayStationDevice.strongestPush(magnets);
    }

    @Override
    public double drag(double speed) {
        double weight = 9.81 * kilograms();
        double lifted = speed * speed / (speed * speed + TAKES_OFF * TAKES_OFF);
        double magnetic = speed == 0 ? 0 : lifted * weight * TAKES_OFF / Math.max(speed, TAKES_OFF);
        return magnetic + (1 - lifted) * SLIDES * weight + AIR * speed * speed;
    }

    @Override
    protected double aims() {
        return VoltaicConfig.MAGLEV_TRAIN_TOP_SPEED.get();
    }

    /** The guideway holds it: half as fast again as a train on wheels. */
    @Override
    public float turning(float ordinary) {
        return Math.max(ordinary, 1.5f * AllConfigs.server().trains.poweredTrainTurningTopSpeed.getF() / 20);
    }

    @Override
    void leave() {
        give(null, 0);
        asked = null;
        super.leave();
    }

    @Override
    protected boolean serve(ServerLevel level, LevelGrid grid, TravellingPoint wheel, double wanted, List<Device> moved) {
        force = asked != null && runs(asked) ? asked.force() : 0;
        asked = station;
        if (station == null) {
            return false;
        }
        station.drive(wanted, train.speed * 20, magnets, distance);
        return runs(station);
    }

    private static boolean runs(GuidewayStationDevice d) {
        return d.network() != null && !d.network().isPaused() && d.isLive();
    }

    @Override
    protected Component reading() {
        GuidewayStationDevice d = station;
        if (d == null) {
            return Component.translatable(busy ? "voltaic.train.guideway_busy" : "voltaic.train.no_station").withStyle(ChatFormatting.GOLD);
        }
        if (d.isOverVolts()) {
            return Component.translatable("voltaic.train.too_many_volts", number(Math.abs(d.volts())), number(GuidewayStationDevice.MOST_VOLTS))
                .withStyle(ChatFormatting.RED);
        }
        if (!runs(d)) {
            return Math.abs(d.volts()) < GuidewayStationDevice.LEAST_VOLTS
                ? Component.translatable("voltaic.train.guideway_dead", number(Math.abs(d.volts())), (int) GuidewayStationDevice.LEAST_VOLTS)
                    .withStyle(ChatFormatting.GOLD)
                : Component.translatable("voltaic.train.guideway_fills", number(100 * d.linkShare())).withStyle(ChatFormatting.GOLD);
        }
        boolean gives = d.watts() < -500;
        return Component.translatable(gives ? "voltaic.train.guideway_giving" : "voltaic.train.guideway",
            String.format(Locale.ROOT, "%.0f", Math.abs(d.watts()) / 1000), number(distance), number(speed()))
            .withStyle(gives ? ChatFormatting.GREEN : ChatFormatting.WHITE);
    }
}
