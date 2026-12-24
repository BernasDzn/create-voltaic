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
 * What goggles read off a placed circuit board: its supply (volts and watts), the hottest copper and
 * the air (°C), light and iron around its sensors, how well it keeps up with the game (1 is in
 * time), what is wrong with it, and each pin's voltage. The board's block data holds the whole
 * card, thousands of bytes, so readings that change every moment travel by themselves.
 */
public record BoardReadingsPayload(BlockPos pos, float supplyVolts, float supplyWatts, float copper, float air,
                                   float lux, float iron, float realtime, String problem, float[] pinVolts)
    implements CustomPacketPayload {
    public static final Type<BoardReadingsPayload> TYPE = new Type<>(Voltaic.asResource("board_readings"));
    public static final StreamCodec<FriendlyByteBuf, BoardReadingsPayload> CODEC =
        StreamCodec.ofMember(BoardReadingsPayload::write, BoardReadingsPayload::read);

    private static BoardReadingsPayload read(FriendlyByteBuf buf) {
        return new BoardReadingsPayload(buf.readBlockPos(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
            buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readUtf(64), readPins(buf));
    }

    private static float[] readPins(FriendlyByteBuf buf) {
        float[] v = new float[Math.min(buf.readVarInt(), 1024)];
        for (int i = 0; i < v.length; i++) {
            v[i] = buf.readFloat();
        }
        return v;
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeFloat(supplyVolts);
        buf.writeFloat(supplyWatts);
        buf.writeFloat(copper);
        buf.writeFloat(air);
        buf.writeFloat(lux);
        buf.writeFloat(iron);
        buf.writeFloat(realtime);
        buf.writeUtf(problem, 64);
        buf.writeVarInt(pinVolts.length);
        for (float v : pinVolts) {
            buf.writeFloat(v);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(BoardReadingsPayload payload, IPayloadContext context) {
        ClientBoards.receive(payload);
    }
}
