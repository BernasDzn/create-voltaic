/*
 * Create: Voltaic - realistic electricity for Create
 * Copyright (C) 2026 BernasDzn and contributors
 *
 * Portions derived from CircuitJS1, Copyright (C) Paul Falstad and Iain Sharp,
 * https://github.com/sharpie7/circuitjs1, licensed GPL-2.0-or-later.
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
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.solver.board.Board;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.Nullable;

/** Asks where the program of a microcontroller on a placed board is, a few times a second while someone looks into it. */
public record ChipAskPayload(BlockPos pos, int part) implements CustomPacketPayload {
    public static final Type<ChipAskPayload> TYPE = new Type<>(Voltaic.asResource("chip_ask"));
    public static final StreamCodec<FriendlyByteBuf, ChipAskPayload> CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, ChipAskPayload::pos,
        ByteBufCodecs.VAR_INT, ChipAskPayload::part,
        ChipAskPayload::new);
    /** How much further than their reach a player may be who has the window open. */
    public static final double SPARE = 3;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** The board at {@code pos}, if the player can reach it. */
    @Nullable
    static CircuitBoardBlockEntity board(ServerPlayer player, BlockPos pos) {
        return player.serverLevel().isLoaded(pos) && player.canInteractWithBlock(pos, SPARE)
            && player.serverLevel().getBlockEntity(pos) instanceof CircuitBoardBlockEntity be ? be : null;
    }

    public static void handleServer(ChipAskPayload ask, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            CircuitBoardBlockEntity board = board(player, ask.pos());
            Board.ChipState state = board == null ? null : board.chipState(ask.part());
            if (state != null) {
                PacketDistributor.sendToPlayer(player, ChipStatePayload.of(ask.pos(), ask.part(), state));
            }
        }
    }
}
