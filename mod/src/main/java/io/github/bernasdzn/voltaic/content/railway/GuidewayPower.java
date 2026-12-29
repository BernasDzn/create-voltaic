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
import java.util.ArrayList;
import java.util.List;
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

    /** Skids and magnets weigh less than wheels, axles and springs; kg a bogey. */
    private static final double MAGNETS_KG = 100;

    /** A station that drives the train, and how many blocks of guideway off it is. */
    private record Feeder(GuidewayStationDevice device, double distance) {}

    private final int magnets;
    /** The stations that drive it now, the nearest first, and those that were asked to in the last tick. */
    private List<Feeder> feeders = List.of(), asked = List.of();
    private boolean busy;

    private GuidewayPower(Train train, int blocks, int magnets) {
        super(train, blocks, MAGNETS_KG);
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

    /** From {@link Guideways}: no station has it; {@code busy} if there is one but it drives another train. */
    void none(boolean busy) {
        feeders = List.of();
        this.busy = busy;
    }

    /** From {@link Guideways}, after {@link #none}: a station that drives it from now on, the nearest first. */
    void give(GuidewayStationDevice station, double distance) {
        List<Feeder> all = new ArrayList<>(feeders);
        all.add(new Feeder(station, distance));
        feeders = all;
    }

    /** The nearest that drives it. */
    @Nullable
    public GuidewayStationDevice station() {
        return feeders.isEmpty() ? null : feeders.get(0).device;
    }

    /** How many drive it together. */
    public int stations() {
        return feeders.size();
    }

    /** Blocks of guideway to {@code station}, or NaN if it drives another. */
    double distanceTo(GuidewayStationDevice station) {
        for (Feeder f : feeders) {
            if (f.device == station) {
                return f.distance;
            }
        }
        return Double.NaN;
    }

    /** What all of them take from their lines, watts; negative when they give some back. */
    public double watts() {
        double watts = 0;
        for (Feeder f : feeders) {
            watts += f.device.watts();
        }
        return watts;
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
        none(false);
        asked = List.of();
        super.leave();
    }

    @Override
    protected boolean serve(ServerLevel level, LevelGrid grid, TravellingPoint wheel, double wanted, List<Device> moved) {
        force = 0;
        for (Feeder f : asked) {
            force += runs(f.device) ? f.device.force() : 0;
        }
        asked = feeders;
        // together they push no harder than the magnets bear; each has the share that it managed last
        double all = Math.max(-strongest(), Math.min(strongest(), wanted)), had = 0, amps = 0;
        boolean live = false;
        for (Feeder f : feeders) {
            had += managed(f.device);
            amps += f.device.phaseAmps();
        }
        for (Feeder f : feeders) {
            f.device.drive(all * managed(f.device) / had, train.speed * 20, magnets, f.distance, amps - f.device.phaseAmps());
            live |= runs(f.device);
        }
        return live;
    }

    /** What a station pushed or braked with last, newtons, and a little for one that didn't, so that it can start. */
    private static double managed(GuidewayStationDevice d) {
        return runs(d) ? Math.abs(d.force()) + 50 : 1e-3;
    }

    private static boolean runs(GuidewayStationDevice d) {
        return d.network() != null && !d.network().isPaused() && d.isLive();
    }

    @Override
    protected Component reading() {
        GuidewayStationDevice d = station();
        if (d == null) {
            return Component.translatable(busy ? "voltaic.train.guideway_busy" : "voltaic.train.no_station").withStyle(ChatFormatting.GOLD);
        }
        if (d.isOverVolts() && feeders.size() == 1) {
            return Component.translatable("voltaic.train.too_many_volts", number(Math.abs(d.volts())), number(GuidewayStationDevice.MOST_VOLTS))
                .withStyle(ChatFormatting.RED);
        }
        int run = (int) feeders.stream().filter(f -> runs(f.device)).count();
        if (run == 0) {
            return Math.abs(d.volts()) < GuidewayStationDevice.LEAST_VOLTS
                ? Component.translatable("voltaic.train.guideway_dead", number(Math.abs(d.volts())), (int) GuidewayStationDevice.LEAST_VOLTS)
                    .withStyle(ChatFormatting.GOLD)
                : Component.translatable("voltaic.train.guideway_fills", number(100 * d.linkShare())).withStyle(ChatFormatting.GOLD);
        }
        boolean gives = watts() < -500;
        String key = gives ? "voltaic.train.guideway_giving" : "voltaic.train.guideway";
        return (run == 1 ? Component.translatable(key, number(Math.abs(watts()) / 1000), number(feeders.get(0).distance), number(speed()))
            : Component.translatable(key + "_several", number(Math.abs(watts()) / 1000), run, number(speed())))
            .withStyle(gives ? ChatFormatting.GREEN : ChatFormatting.WHITE);
    }
}
