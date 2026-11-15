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
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.github.bernasdzn.voltaic.content.wire.WireSpoolItem;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Debugging commands: {@code /voltaic grid} summarises this dimension's circuits, and
 * {@code /voltaic connect <from> <port> <to> <port> [light|medium|heavy]} strings a cable
 * without a spool, for building test rigs.
 */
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
                    if (n.isRunningSlow()) {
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
                    "Voltaic grid: %d devices, %d wires, %d circuits (%d nodes)", devices, cables, networks,
                    nodesF)), false);
                source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                    "Last solve: %.0f µs total, slowest circuit %.0f µs; %d running slow, %d not converging",
                    total, worst, throttledF, failingF)), false);
                return networks;
            }))
            .then(Commands.literal("connect")
                .then(Commands.argument("from", BlockPosArgument.blockPos())
                    .then(Commands.argument("fromTerminal", IntegerArgumentType.integer(0))
                        .then(Commands.argument("to", BlockPosArgument.blockPos())
                            .then(Commands.argument("toTerminal", IntegerArgumentType.integer(0))
                                .executes(ctx -> connect(ctx, "light"))
                                .then(Commands.argument("gauge", StringArgumentType.word())
                                    .executes(ctx -> connect(ctx, StringArgumentType.getString(ctx, "gauge"))))))))));
    }

    private static int connect(CommandContext<CommandSourceStack> ctx, String gaugeName) {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();
        BlockPos a;
        BlockPos b;
        try {
            a = BlockPosArgument.getLoadedBlockPos(ctx, "from");
            b = BlockPosArgument.getLoadedBlockPos(ctx, "to");
        } catch (Exception e) {
            source.sendFailure(Component.literal(e.getMessage()));
            return 0;
        }
        int termA = IntegerArgumentType.getInteger(ctx, "fromTerminal");
        int termB = IntegerArgumentType.getInteger(ctx, "toTerminal");
        Wire.Gauge gauge;
        try {
            gauge = Wire.Gauge.valueOf(gaugeName.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            source.sendFailure(Component.literal("gauge must be light, medium or heavy"));
            return 0;
        }
        BlockState sa = level.getBlockState(a);
        BlockState sb = level.getBlockState(b);
        if (!(sa.getBlock() instanceof ElectricalBlock ea) || !(sb.getBlock() instanceof ElectricalBlock eb)) {
            source.sendFailure(Component.literal("both ends must be electrical blocks"));
            return 0;
        }
        LevelGrid grid = LevelGrid.get(level);
        if (grid.findCable(a, termA, b, termB) != null) {
            source.sendFailure(Component.literal("already connected"));
            return 0;
        }
        grid.ensureDevice(a, sa);
        grid.ensureDevice(b, sb);
        Vec3 va = Vec3.atLowerCornerOf(a).add(ea.terminalAnchor(level, a, sa, termA));
        Vec3 vb = Vec3.atLowerCornerOf(b).add(eb.terminalAnchor(level, b, sb, termB));
        double length = WireSpoolItem.cableLength(va, vb);
        try {
            grid.connect(a, termA, b, termB, gauge, length);
        } catch (IllegalArgumentException e) {
            source.sendFailure(Component.literal(e.getMessage()));
            return 0;
        }
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Connected, %.1f m of %s wire",
            length, gauge.name().toLowerCase(Locale.ROOT))), false);
        return 1;
    }
}
