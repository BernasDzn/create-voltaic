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
import io.github.bernasdzn.voltaic.client.television.Tubes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What the beam of a picture tube drew in a tick (see {@link io.github.bernasdzn.voltaic.content.television.BeamTrace}). */
public record TelevisionPicturePayload(BlockPos pos, byte[] trace) implements CustomPacketPayload {
    public static final Type<TelevisionPicturePayload> TYPE = new Type<>(Voltaic.asResource("television_picture"));
    public static final StreamCodec<FriendlyByteBuf, TelevisionPicturePayload> CODEC =
        StreamCodec.ofMember(TelevisionPicturePayload::write, TelevisionPicturePayload::read);

    private static TelevisionPicturePayload read(FriendlyByteBuf buf) {
        return new TelevisionPicturePayload(buf.readBlockPos(), buf.readByteArray(1 << 16));
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeByteArray(trace);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(TelevisionPicturePayload news, IPayloadContext context) {
        Tubes.receive(news);
    }
}
