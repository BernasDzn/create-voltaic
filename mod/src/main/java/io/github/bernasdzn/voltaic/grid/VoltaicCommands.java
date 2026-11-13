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
package io.github.bernasdzn.voltaic.grid;

import com.mojang.brigadier.CommandDispatcher;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.solver.StepResult;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** {@code /voltaic grid}: a summary of this dimension's circuits, for debugging and performance checks. */
@EventBusSubscriber(modid = Voltaic.MOD_ID)
public final class VoltaicCommands {
    private VoltaicCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("voltaic")
            .requires(s -> s.hasPermission(2))
            .then(Commands.literal("grid").executes(ctx -> {
                CommandSourceStack source = ctx.getSource();
                LevelGrid levelGrid = LevelGrid.get(source.getLevel());
                ElectricalGrid grid = levelGrid.grid();
                long totalNanos = 0;
                long worstNanos = 0;
                int failing = 0;
                int throttled = 0;
                int nodes = 0;
                for (Network n : grid.networks()) {
                    totalNanos += n.lastSolveNanos();
                    worstNanos = Math.max(worstNanos, n.lastSolveNanos());
                    nodes += n.nodeCount();
                    StepResult r = n.lastResult();
                    if (r != null && r.status() != StepResult.Status.OK) {
                        failing++;
                    }
                    if (n.stride() > 1) {
                        throttled++;
                    }
                }
                int devices = grid.devices().size();
                int networks = grid.networks().size();
                int cables = levelGrid.cables().size();
                double total = totalNanos / 1e3;
                double worst = worstNanos / 1e3;
                int failingF = failing;
                int throttledF = throttled;
                int nodesF = nodes;
                source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                    "Voltaic grid: %d devices, %d cables, %d circuits (%d nodes)", devices, cables, networks,
                    nodesF)), false);
                source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                    "Last solve: %.0f µs total, slowest circuit %.0f µs; %d throttled, %d not converging",
                    total, worst, throttledF, failingF)), false);
                return networks;
            })));
    }
}
