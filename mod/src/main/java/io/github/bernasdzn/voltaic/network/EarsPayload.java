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
import io.github.bernasdzn.voltaic.client.sound.WorldSounds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The microphones a player's game is to listen for from now on (see {@link io.github.bernasdzn.voltaic.sound.Ears}). */
public record EarsPayload(List<BlockPos> microphones) implements CustomPacketPayload {
    public static final Type<EarsPayload> TYPE = new Type<>(Voltaic.asResource("ears"));
    public static final StreamCodec<FriendlyByteBuf, EarsPayload> CODEC =
        BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()).map(EarsPayload::new, EarsPayload::microphones).cast();

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(EarsPayload p, IPayloadContext context) {
        WorldSounds.listenFor(p.microphones());
    }
}
