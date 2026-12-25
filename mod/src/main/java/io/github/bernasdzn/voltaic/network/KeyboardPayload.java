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
import io.github.bernasdzn.voltaic.content.bus.KeyboardBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What a player typed at a keyboard, or pasted, and the keys they hold (see {@link KeyboardBlockEntity#type}). */
public record KeyboardPayload(BlockPos pos, String text, boolean pasted, int held) implements CustomPacketPayload {
    /** The longest text of one of these. */
    public static final int MOST = 4096;
    public static final Type<KeyboardPayload> TYPE = new Type<>(Voltaic.asResource("keyboard"));
    public static final StreamCodec<FriendlyByteBuf, KeyboardPayload> CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, KeyboardPayload::pos,
        ByteBufCodecs.stringUtf8(MOST), KeyboardPayload::text,
        ByteBufCodecs.BOOL, KeyboardPayload::pasted,
        ByteBufCodecs.VAR_INT, KeyboardPayload::held,
        KeyboardPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(KeyboardPayload typed, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && player.level().isLoaded(typed.pos())
            && player.level().getBlockEntity(typed.pos()) instanceof KeyboardBlockEntity be) {
            be.type(player, typed.text(), typed.pasted(), typed.held());
        }
    }
}
