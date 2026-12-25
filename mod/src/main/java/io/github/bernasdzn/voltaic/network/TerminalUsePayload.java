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
package io.github.bernasdzn.voltaic.network;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.TerminalTool;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A player used the {@link TerminalTool} in their hand on the terminal lit up for them. */
public record TerminalUsePayload(BlockPos pos, int term, boolean offHand) implements CustomPacketPayload {
    public static final Type<TerminalUsePayload> TYPE = new Type<>(Voltaic.asResource("terminal_use"));
    public static final StreamCodec<FriendlyByteBuf, TerminalUsePayload> CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, TerminalUsePayload::pos,
        ByteBufCodecs.VAR_INT, TerminalUsePayload::term,
        ByteBufCodecs.BOOL, TerminalUsePayload::offHand,
        TerminalUsePayload::new);
    /** How much further than their reach a player may be: a big machine's posts are not on its middle block. */
    private static final double SPARE = 3;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(TerminalUsePayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        BlockPos pos = payload.pos();
        ItemStack stack = player.getItemInHand(payload.offHand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (!(stack.getItem() instanceof TerminalTool tool) || !level.isLoaded(pos)
            || !player.canInteractWithBlock(pos, SPARE) || !level.mayInteract(player, pos)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        int term = payload.term();
        if (state.getBlock() instanceof ElectricalBlock block && term >= 0 && term < block.terminalCount(level, pos, state)
            && block.hasTerminal(level, pos, state, term)) {
            tool.useOnTerminal(level, player, stack, pos, term);
        }
    }
}
