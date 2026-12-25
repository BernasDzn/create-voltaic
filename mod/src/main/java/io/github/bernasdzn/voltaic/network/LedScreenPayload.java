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
import io.github.bernasdzn.voltaic.client.bus.ClientBuses;
import io.github.bernasdzn.voltaic.solver.board.LedScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What changed on a {@link LedScreen}: its brightness, and the places that show something else, in rising order. */
public record LedScreenPayload(BlockPos pos, int brightness, int[] places, byte[] bytes) implements CustomPacketPayload {
    public static final Type<LedScreenPayload> TYPE = new Type<>(Voltaic.asResource("led_screen"));
    public static final StreamCodec<FriendlyByteBuf, LedScreenPayload> CODEC = StreamCodec.ofMember(LedScreenPayload::write, LedScreenPayload::read);
    private static final int MOST = LedScreen.MOST_ACROSS * LedScreen.MOST_DOWN * LedScreen.CHARACTERS * LedScreen.CHARACTERS;

    private static LedScreenPayload read(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        int brightness = buf.readUnsignedByte();
        int[] places = new int[Math.min(buf.readVarInt(), MOST)];
        int at = -1;
        for (int i = 0; i < places.length; i++) {
            places[i] = at += 1 + buf.readVarInt();
        }
        byte[] bytes = new byte[places.length * LedScreen.PLACE];
        buf.readBytes(bytes);
        return new LedScreenPayload(pos, brightness, places, bytes);
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeByte(brightness);
        buf.writeVarInt(places.length);
        int at = -1;
        for (int place : places) {
            buf.writeVarInt(place - at - 1);
            at = place;
        }
        buf.writeBytes(bytes);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(LedScreenPayload news, IPayloadContext context) {
        ClientBuses.receive(news);
    }
}
