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
import io.github.bernasdzn.voltaic.client.ClientCables;
import io.github.bernasdzn.voltaic.network.CableSyncPayload.Entry;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The dimension's hot wires and their conductors' temperatures, rounded to whole degrees; all others are cool. */
public record CableHeatPayload(Map<Entry, Short> hot) implements CustomPacketPayload {
    public static final Type<CableHeatPayload> TYPE = new Type<>(Voltaic.asResource("cable_heat"));
    public static final StreamCodec<FriendlyByteBuf, CableHeatPayload> CODEC =
        StreamCodec.ofMember(CableHeatPayload::write, CableHeatPayload::read);

    private static CableHeatPayload read(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        Map<Entry, Short> hot = new HashMap<>();
        for (int i = 0; i < n; i++) {
            hot.put(Entry.read(buf), buf.readShort());
        }
        return new CableHeatPayload(hot);
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeVarInt(hot.size());
        hot.forEach((wire, temperature) -> {
            wire.write(buf);
            buf.writeShort(temperature);
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(CableHeatPayload payload, IPayloadContext context) {
        ClientCables.setHot(payload.hot());
    }
}
