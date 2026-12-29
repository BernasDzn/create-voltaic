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
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.lockstep.LockstepSimulator;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.github.bernasdzn.voltaic.content.repair.RepairOrders;
import io.github.bernasdzn.voltaic.content.wire.WireSpoolItem;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Debugging commands: {@code /voltaic grid} summarises this dimension's circuits and
 * the boards that run in slow motion, and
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

    /** Most boards {@code /voltaic grid} names, slowest first. */
    private static final int LISTED_BOARDS = 5;

    /** How the circuit boards keep up: how many there are, and which run in slow motion. */
    private static void boards(CommandSourceStack source, LevelGrid levelGrid) {
        List<BoardDevice> running = new ArrayList<>();
        for (Device d : levelGrid.grid().devices()) {
            if (d instanceof BoardDevice b && levelGrid.boardEntry(b) != null) {
                running.add(b);
            }
        }
        if (running.isEmpty()) {
            return;
        }
        long nanos = 0;
        List<BoardDevice> slow = new ArrayList<>();
        for (BoardDevice b : running) {
            LockstepSimulator.Board e = levelGrid.boardEntry(b);
            nanos += e.lastNanos();
            if (e.realtimeFactor() < 0.99) {
                slow.add(b);
            }
        }
        slow.sort(Comparator.comparingDouble(b -> levelGrid.boardEntry(b).realtimeFactor()));
        double total = nanos / 1e6;
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
            "Circuit boards: %d running, %.1f ms total last tick, %d in slow motion", running.size(), total, slow.size())), false);
        for (BoardDevice b : slow.subList(0, Math.min(LISTED_BOARDS, slow.size()))) {
            LockstepSimulator.Board e = levelGrid.boardEntry(b);
            source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "  %s at %s: %.0f %% speed, %.1f ms",
                b.design().name(), BlockPos.of(b.id()).toShortString(), 100 * e.realtimeFactor(), e.lastNanos() / 1e6)), false);
        }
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
                boards(source, levelGrid);
                return networks;
            }))
            .then(Commands.literal("connect")
                .then(Commands.argument("from", BlockPosArgument.blockPos())
                    .then(Commands.argument("fromTerminal", IntegerArgumentType.integer(0))
                        .then(Commands.argument("to", BlockPosArgument.blockPos())
                            .then(Commands.argument("toTerminal", IntegerArgumentType.integer(0))
                                .executes(ctx -> connect(ctx, "light"))
                                .then(Commands.argument("gauge", StringArgumentType.word())
                                    .executes(ctx -> connect(ctx, StringArgumentType.getString(ctx, "gauge")))))))))
            .then(Commands.literal("job")
                .then(Commands.argument("structure", StringArgumentType.word())
                    .suggests((ctx, b) -> SharedSuggestionProvider.suggest(RepairOrders.structures(ctx.getSource().getLevel()), b))
                    .executes(ctx -> job(ctx, ""))
                    .then(Commands.argument("fault", StringArgumentType.word())
                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                            RepairOrders.faults(StringArgumentType.getString(ctx, "structure")), b))
                        .executes(ctx -> job(ctx, StringArgumentType.getString(ctx, "fault")))))));
    }

    /** Sets down one of the machines with a repair order where the player stands, broken in the given way or by chance. */
    private static int job(CommandContext<CommandSourceStack> ctx, String fault) {
        CommandSourceStack source = ctx.getSource();
        String name = StringArgumentType.getString(ctx, "structure");
        BlockPos at = BlockPos.containing(source.getPosition());
        BlockPos order = RepairOrders.place(source.getLevel(), name, at, Rotation.NONE, fault);
        if (order == null) {
            source.sendFailure(Component.literal("there is no machine " + name));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Placed, its order hangs at " + order.toShortString()), false);
        return 1;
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
        double length = WireSpoolItem.cableLength(va, vb, gauge);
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
