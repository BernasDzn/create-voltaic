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
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import com.simibubi.create.content.trains.entity.Train;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.TractionDevice;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/** The electric trains of a dimension, and the rails and wires they run on. */
public final class Railways {
    /** Ticks between two readings on the driver's instruments. */
    private static final int READ = 4;

    private final LevelGrid grid;
    private final RailNet rails;
    private final Map<Train, TrainPower> trains = new IdentityHashMap<>();

    public Railways(LevelGrid grid) {
        this.grid = grid;
        this.rails = new RailNet(grid);
    }

    public RailNet rails() {
        return rails;
    }

    /** At the start of each tick, while the grid is idle. */
    public void service(ServerLevel level) {
        rails.service(level);
        trains.values().removeIf(p -> {
            if (p.isGone()) {
                p.leave();
                return true;
            }
            return false;
        });
        List<Device> moved = new ArrayList<>();
        for (Train t : Create.RAILWAYS.trains.values()) {
            TrainPower p = power(t);
            if (p != null) {
                trains.put(t, p);
                p.service(level, grid, moved);
            }
        }
        if (!moved.isEmpty()) {
            grid.grid().relink(moved);
        }
        if (!trains.isEmpty() && level.getGameTime() % READ == 0) {
            for (ServerPlayer player : level.players()) {
                if (player.getVehicle() instanceof CarriageContraptionEntity c && c.getCarriage() != null && GogglesItem.isWearingGoggles(player)) {
                    TrainPower p = power(c.getCarriage().train);
                    if (p != null) {
                        player.displayClientMessage(reading(p), true);
                    }
                }
            }
        }
    }

    @Nullable
    public static TrainPower power(Train train) {
        return ((TrainPower.Holder) train).voltaic$power();
    }

    /** What the driver's instruments say. */
    private static Component reading(TrainPower p) {
        TractionDevice d = p.device();
        return switch (p.state()) {
            case NO_WIRE -> Component.translatable("voltaic.train.no_wire").withStyle(ChatFormatting.GRAY);
            case NO_RAILS -> Component.translatable("voltaic.train.no_rails").withStyle(ChatFormatting.GOLD);
            case NO_VOLTS -> Component.translatable("voltaic.train.no_volts", d == null ? "0" : number(Math.abs(d.volts())),
                (int) TractionDevice.LEAST_VOLTS).withStyle(ChatFormatting.GOLD);
            case TOO_MANY_VOLTS -> Component.translatable("voltaic.train.too_many_volts", number(Math.abs(d.volts())),
                number(d.mostVolts())).withStyle(ChatFormatting.RED);
            case ON_LINE -> Component.translatable(d.watts() < -1 ? "voltaic.train.giving" : "voltaic.train.taking",
                number(Math.abs(d.volts())), number(Math.abs(d.amps())), String.format(Locale.ROOT, "%.1f", Math.abs(d.watts()) / 1000),
                number(p.speed()))
                .withStyle(d.watts() < -1 ? ChatFormatting.GREEN : ChatFormatting.WHITE);
        };
    }

    private static String number(double v) {
        return String.format(Locale.ROOT, "%.0f", v);
    }
}
