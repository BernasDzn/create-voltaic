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
import io.github.bernasdzn.voltaic.content.control.ControlCabinetBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Something a player did at the window of the control cabinet at {@code pos}. */
public record ControlOrderPayload(BlockPos pos, What what, int station, int value, String text) implements CustomPacketPayload {
    public enum What {
        SELECT, OPEN, CLOSE, TURN, NAME, SHARES, GIVES, HAND, ACKNOWLEDGE, SHARING, SHEDDING,
        /** The volts to keep, in tenths; 0: what it found. */
        HOLD
    }

    public static final Type<ControlOrderPayload> TYPE = new Type<>(Voltaic.asResource("control_order"));
    public static final StreamCodec<FriendlyByteBuf, ControlOrderPayload> CODEC = StreamCodec.ofMember(ControlOrderPayload::write, ControlOrderPayload::read);
    private static final double SPARE = 4;

    private static ControlOrderPayload read(FriendlyByteBuf buf) {
        return new ControlOrderPayload(buf.readBlockPos(), buf.readEnum(What.class), buf.readVarInt(), buf.readVarInt(), buf.readUtf(64));
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos).writeEnum(what).writeVarInt(station).writeVarInt(value).writeUtf(text, 64);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(ControlOrderPayload order, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (level.isLoaded(order.pos) && player.canInteractWithBlock(order.pos, SPARE) && level.mayInteract(player, order.pos)
            && level.getBlockEntity(order.pos) instanceof ControlCabinetBlockEntity be) {
            be.act(order);
        }
    }
}
