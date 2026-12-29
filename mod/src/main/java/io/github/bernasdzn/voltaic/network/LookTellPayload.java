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
import io.github.bernasdzn.voltaic.content.television.BlockLook;
import io.github.bernasdzn.voltaic.content.television.EntityLook;
import io.github.bernasdzn.voltaic.content.television.Looks;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What blocks and creatures look like, from a player's game. */
public record LookTellPayload(Map<Integer, BlockLook> blocks, Map<Long, EntityLook> entities) implements CustomPacketPayload {
    public static final Type<LookTellPayload> TYPE = new Type<>(Voltaic.asResource("look_tell"));
    public static final StreamCodec<FriendlyByteBuf, LookTellPayload> CODEC = StreamCodec.ofMember(LookTellPayload::write, LookTellPayload::read);

    private static LookTellPayload read(FriendlyByteBuf buf) {
        return new LookTellPayload(
            buf.readMap(HashMap::new, FriendlyByteBuf::readVarInt, b -> new BlockLook(b.readByte(), b.readByteArray(BlockLook.VOXELS_SIZE))),
            buf.readMap(HashMap::new, FriendlyByteBuf::readLong, EntityLook::read));
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeMap(blocks, (b, id) -> b.writeVarInt(id), (b, l) -> {
            b.writeByte(l.kind());
            b.writeByteArray(l.shades());
        });
        buf.writeMap(entities, (b, key) -> b.writeLong(key), (b, l) -> l.write(b));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(LookTellPayload told, IPayloadContext context) {
        Looks.told(told);
    }
}
