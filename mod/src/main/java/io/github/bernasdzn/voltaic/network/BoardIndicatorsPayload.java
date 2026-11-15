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
import io.github.bernasdzn.voltaic.client.board.ClientBoards;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * What the parts of a placed circuit board show (see
 * {@link io.github.bernasdzn.voltaic.solver.board.Board#takeIndicators}), two values a part
 * in thousandths, and which parts have failed. Sent each tick something changed, so LEDs
 * blink and needles swing without resending the whole block entity.
 */
public record BoardIndicatorsPayload(BlockPos pos, short[] values, boolean[] failed) implements CustomPacketPayload {
    public static final Type<BoardIndicatorsPayload> TYPE = new Type<>(Voltaic.asResource("board_indicators"));
    public static final StreamCodec<FriendlyByteBuf, BoardIndicatorsPayload> CODEC =
        StreamCodec.ofMember(BoardIndicatorsPayload::write, BoardIndicatorsPayload::read);

    private static BoardIndicatorsPayload read(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        int n = Math.min(buf.readVarInt(), 4096);
        short[] v = new short[n];
        for (int i = 0; i < n; i++) {
            v[i] = buf.readShort();
        }
        int m = Math.min(buf.readVarInt(), 2048);
        boolean[] f = new boolean[m];
        for (int i = 0; i < m; i++) {
            f[i] = buf.readBoolean();
        }
        return new BoardIndicatorsPayload(pos, v, f);
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeVarInt(values.length);
        for (short s : values) {
            buf.writeShort(s);
        }
        buf.writeVarInt(failed.length);
        for (boolean b : failed) {
            buf.writeBoolean(b);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(BoardIndicatorsPayload payload, IPayloadContext context) {
        ClientBoards.receive(payload.pos(), payload.values(), payload.failed());
    }
}
