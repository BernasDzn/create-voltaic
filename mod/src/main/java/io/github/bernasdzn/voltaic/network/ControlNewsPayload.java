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
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What the stations of the control cabinet at {@code pos} read now. */
public record ControlNewsPayload(BlockPos pos, byte[] news) implements CustomPacketPayload {
    public static final Type<ControlNewsPayload> TYPE = new Type<>(Voltaic.asResource("control_news"));
    public static final StreamCodec<FriendlyByteBuf, ControlNewsPayload> CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, ControlNewsPayload::pos,
        ByteBufCodecs.byteArray(4096), ControlNewsPayload::news,
        ControlNewsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(ControlNewsPayload news, IPayloadContext context) {
        if (context.player().level().getBlockEntity(news.pos) instanceof ControlCabinetBlockEntity be) {
            be.receive(news.news);
        }
    }
}
