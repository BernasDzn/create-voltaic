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
import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.board.ChipProgram;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Where the program of a microcontroller is, and what its memory holds.
 *
 * @param at     the word that comes next, or -1 while it has no power
 * @param memory two bytes a word, the lower one first
 */
public record ChipStatePayload(BlockPos pos, int part, int at, byte[] memory) implements CustomPacketPayload {
    public static final Type<ChipStatePayload> TYPE = new Type<>(Voltaic.asResource("chip_state"));
    public static final StreamCodec<FriendlyByteBuf, ChipStatePayload> CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, ChipStatePayload::pos,
        ByteBufCodecs.VAR_INT, ChipStatePayload::part,
        ByteBufCodecs.VAR_INT, ChipStatePayload::at,
        ByteBufCodecs.byteArray(2 * ChipProgram.MEMORY), ChipStatePayload::memory,
        ChipStatePayload::new);

    static ChipStatePayload of(BlockPos pos, int part, Board.ChipState state) {
        byte[] b = new byte[2 * state.memory().length];
        for (int i = 0; i < state.memory().length; i++) {
            b[2 * i] = (byte) state.memory()[i];
            b[2 * i + 1] = (byte) (state.memory()[i] >> 8);
        }
        return new ChipStatePayload(pos, part, state.at(), b);
    }

    public Board.ChipState state() {
        short[] m = new short[memory.length / 2];
        for (int i = 0; i < m.length; i++) {
            m[i] = (short) (memory[2 * i] & 255 | memory[2 * i + 1] << 8);
        }
        return new Board.ChipState(at, m);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(ChipStatePayload payload, IPayloadContext context) {
        io.github.bernasdzn.voltaic.client.board.ChipProgramScreen.receive(payload);
    }
}
