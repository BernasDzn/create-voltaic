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
package io.github.bernasdzn.voltaic.content.scope;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.github.bernasdzn.voltaic.Voltaic;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /voltaic probe <scope> <channel> voltage <a> <termA> <b> <termB>} and
 * {@code ... current <a> <term>}: plugs a probe in without clicking, for test rigs.
 * Terminals are block terminals (even = +, odd = − of each port).
 */
@EventBusSubscriber(modid = Voltaic.MOD_ID)
public final class ScopeCommands {
    private ScopeCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("voltaic").requires(s -> s.hasPermission(2))
            .then(Commands.literal("probe")
                .then(Commands.argument("scope", BlockPosArgument.blockPos())
                    .then(Commands.argument("channel", IntegerArgumentType.integer(1, ScopeHistory.CHANNELS))
                        .then(Commands.literal("voltage")
                            .then(Commands.argument("a", BlockPosArgument.blockPos())
                                .then(Commands.argument("termA", IntegerArgumentType.integer(0))
                                    .then(Commands.argument("b", BlockPosArgument.blockPos())
                                        .then(Commands.argument("termB", IntegerArgumentType.integer(0))
                                            .executes(ctx -> probe(ctx, ScopeProbe.Kind.VOLTAGE)))))))
                        .then(Commands.literal("current")
                            .then(Commands.argument("a", BlockPosArgument.blockPos())
                                .then(Commands.argument("termA", IntegerArgumentType.integer(0))
                                    .executes(ctx -> probe(ctx, ScopeProbe.Kind.CURRENT)))))))));
    }

    private static int probe(CommandContext<CommandSourceStack> ctx, ScopeProbe.Kind kind) {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();
        BlockPos scopePos = BlockPosArgument.getBlockPos(ctx, "scope");
        if (!(level.getBlockEntity(scopePos) instanceof OscilloscopeBlockEntity scope)) {
            source.sendFailure(Component.literal("no oscilloscope there"));
            return 0;
        }
        int channel = IntegerArgumentType.getInteger(ctx, "channel") - 1;
        BlockPos a = BlockPosArgument.getBlockPos(ctx, "a");
        int termA = IntegerArgumentType.getInteger(ctx, "termA");
        BlockPos b = kind == ScopeProbe.Kind.VOLTAGE ? BlockPosArgument.getBlockPos(ctx, "b") : a;
        int termB = kind == ScopeProbe.Kind.VOLTAGE ? IntegerArgumentType.getInteger(ctx, "termB") : termA;
        ScopeProbe probe = new ScopeProbe(kind, a, termA, b, termB, ProbeTargets.label(level, a, termA),
            ProbeTargets.label(level, b, termB));
        scope.detach(channel);
        scope.attach(probe, channel);
        source.sendSuccess(() -> Component.literal("Channel " + (channel + 1) + ": ").append(probe.text()), false);
        return 1;
    }
}
