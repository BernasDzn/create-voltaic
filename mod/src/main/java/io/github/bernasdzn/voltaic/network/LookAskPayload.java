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
import io.github.bernasdzn.voltaic.client.television.LookTeller;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Asks a player's game what blocks (by the numbers of their states) and creatures look like, for a television camera. */
public record LookAskPayload(int[] states, Map<Long, byte[]> entities) implements CustomPacketPayload {
    public static final Type<LookAskPayload> TYPE = new Type<>(Voltaic.asResource("look_ask"));
    public static final StreamCodec<FriendlyByteBuf, LookAskPayload> CODEC = StreamCodec.ofMember(LookAskPayload::write, LookAskPayload::read);

    private static LookAskPayload read(FriendlyByteBuf buf) {
        int[] states = buf.readVarIntArray(1024);
        return new LookAskPayload(states, buf.readMap(HashMap::new, FriendlyByteBuf::readLong, b -> b.readByteArray(1 << 20)));
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeVarIntArray(states);
        buf.writeMap(entities, (b, key) -> b.writeLong(key), (b, what) -> b.writeByteArray(what));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(LookAskPayload ask, IPayloadContext context) {
        LookTeller.asked(ask);
    }
}
