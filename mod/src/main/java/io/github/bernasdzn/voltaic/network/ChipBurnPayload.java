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
import io.github.bernasdzn.voltaic.solver.board.ChipProgram;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A program for a microcontroller on a placed board, from whoever stands before it.
 *
 * @param part    its index in the board's design
 * @param program the program as {@link ChipProgram#pack} packs it
 */
public record ChipBurnPayload(BlockPos pos, int part, String program) implements CustomPacketPayload {
    public static final Type<ChipBurnPayload> TYPE = new Type<>(Voltaic.asResource("chip_burn"));
    public static final StreamCodec<FriendlyByteBuf, ChipBurnPayload> CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, ChipBurnPayload::pos,
        ByteBufCodecs.VAR_INT, ChipBurnPayload::part,
        ByteBufCodecs.stringUtf8(ChipProgram.MAX_PACKED), ChipBurnPayload::program,
        ChipBurnPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(ChipBurnPayload burn, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            var board = ChipAskPayload.board(player, burn.pos());
            if (board != null && player.mayBuild()) {
                board.burnChip(burn.part(), burn.program());
            }
        }
    }
}
