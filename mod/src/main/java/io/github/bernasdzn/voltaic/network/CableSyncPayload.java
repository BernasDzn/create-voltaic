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
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The full list of wires in the player's dimension, sent as they come into it (then {@link CableNewsPayload}). */
public record CableSyncPayload(List<Entry> cables) implements CustomPacketPayload {
    public static final Type<CableSyncPayload> TYPE = new Type<>(Voltaic.asResource("cables"));
    public static final StreamCodec<FriendlyByteBuf, CableSyncPayload> CODEC =
        StreamCodec.ofMember(CableSyncPayload::write, CableSyncPayload::read);

    /** A wire from terminal {@code termA} of block {@code a} to terminal {@code termB} of block {@code b}. */
    public record Entry(long a, int termA, long b, int termB, int gauge) {
        static Entry read(FriendlyByteBuf buf) {
            return new Entry(buf.readLong(), buf.readVarInt(), buf.readLong(), buf.readVarInt(), buf.readVarInt());
        }

        void write(FriendlyByteBuf buf) {
            buf.writeLong(a);
            buf.writeVarInt(termA);
            buf.writeLong(b);
            buf.writeVarInt(termB);
            buf.writeVarInt(gauge);
        }
    }

    static List<Entry> readAll(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        List<Entry> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            list.add(Entry.read(buf));
        }
        return list;
    }

    static void writeAll(FriendlyByteBuf buf, List<Entry> list) {
        buf.writeVarInt(list.size());
        for (Entry e : list) {
            e.write(buf);
        }
    }

    private static CableSyncPayload read(FriendlyByteBuf buf) {
        return new CableSyncPayload(readAll(buf));
    }

    private void write(FriendlyByteBuf buf) {
        writeAll(buf, cables);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(CableSyncPayload payload, IPayloadContext context) {
        ClientCables.set(payload.cables());
    }
}
