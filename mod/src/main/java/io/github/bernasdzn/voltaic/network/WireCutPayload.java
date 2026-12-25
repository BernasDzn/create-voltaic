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
import io.github.bernasdzn.voltaic.content.wire.WireCutterItem;
import io.github.bernasdzn.voltaic.grid.WireGeometry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A player cut the wire lit up for them, {@code along} of its length from its first end. */
public record WireCutPayload(WireGeometry.Span wire, float along, boolean offHand) implements CustomPacketPayload {
    public static final Type<WireCutPayload> TYPE = new Type<>(Voltaic.asResource("wire_cut"));
    public static final StreamCodec<FriendlyByteBuf, WireCutPayload> CODEC = StreamCodec.ofMember(WireCutPayload::write, WireCutPayload::read);

    private static WireCutPayload read(FriendlyByteBuf buf) {
        return new WireCutPayload(new WireGeometry.Span(buf.readLong(), buf.readVarInt(), buf.readLong(), buf.readVarInt()),
            buf.readFloat(), buf.readBoolean());
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeLong(wire.a());
        buf.writeVarInt(wire.termA());
        buf.writeLong(wire.b());
        buf.writeVarInt(wire.termB());
        buf.writeFloat(along);
        buf.writeBoolean(offHand);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(WireCutPayload payload, IPayloadContext context) {
        InteractionHand hand = payload.offHand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        if (context.player() instanceof ServerPlayer player && !player.isSpectator()
            && player.getItemInHand(hand).getItem() instanceof WireCutterItem && Float.isFinite(payload.along())) {
            WireCutterItem.cutWire(player.serverLevel(), player, hand, payload.wire(), payload.along());
        }
    }
}
