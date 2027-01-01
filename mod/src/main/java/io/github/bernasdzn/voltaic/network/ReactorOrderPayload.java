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
import io.github.bernasdzn.voltaic.content.nuclear.ReactorVesselBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Something a player did at the window of the reactor at {@code pos}. */
public record ReactorOrderPayload(BlockPos pos, What what, int value) implements CustomPacketPayload {
    public enum What {
        /** Takes the assembly at a place out, or puts one in. */
        PLACE,
        /** Fills the empty places from the middle outwards with all that the player has. */
        FILL,
        /** Holds the relief valve open (1) or leaves it to its spring (0). */
        VALVE
    }

    public static final Type<ReactorOrderPayload> TYPE = new Type<>(Voltaic.asResource("reactor_order"));
    public static final StreamCodec<FriendlyByteBuf, ReactorOrderPayload> CODEC = StreamCodec.ofMember(ReactorOrderPayload::write, ReactorOrderPayload::read);
    private static final double SPARE = 6;

    private static ReactorOrderPayload read(FriendlyByteBuf buf) {
        return new ReactorOrderPayload(buf.readBlockPos(), buf.readEnum(What.class), buf.readVarInt());
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos).writeEnum(what).writeVarInt(value);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(ReactorOrderPayload order, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (level.isLoaded(order.pos) && player.canInteractWithBlock(order.pos, SPARE) && level.mayInteract(player, order.pos)
            && level.getBlockEntity(order.pos) instanceof ReactorVesselBlockEntity be) {
            be.act(player, order);
        }
    }
}
