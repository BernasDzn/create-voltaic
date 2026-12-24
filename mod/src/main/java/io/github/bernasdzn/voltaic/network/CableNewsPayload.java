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
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The wires that went up and came down in the player's dimension in one tick. */
public record CableNewsPayload(List<Entry> up, List<Entry> down) implements CustomPacketPayload {
    public static final Type<CableNewsPayload> TYPE = new Type<>(Voltaic.asResource("cable_news"));
    public static final StreamCodec<FriendlyByteBuf, CableNewsPayload> CODEC =
        StreamCodec.ofMember(CableNewsPayload::write, CableNewsPayload::read);

    private static CableNewsPayload read(FriendlyByteBuf buf) {
        return new CableNewsPayload(CableSyncPayload.readAll(buf), CableSyncPayload.readAll(buf));
    }

    private void write(FriendlyByteBuf buf) {
        CableSyncPayload.writeAll(buf, up);
        CableSyncPayload.writeAll(buf, down);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(CableNewsPayload payload, IPayloadContext context) {
        ClientCables.change(payload.up(), payload.down());
    }
}
