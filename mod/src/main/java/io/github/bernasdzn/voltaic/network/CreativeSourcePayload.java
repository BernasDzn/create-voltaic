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
import io.github.bernasdzn.voltaic.content.creative.CreativeSourceBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** New settings from a creative instrument's panel. The server clamps them (see CreativeParam). */
public record CreativeSourcePayload(BlockPos pos, CompoundTag settings) implements CustomPacketPayload {
    public static final Type<CreativeSourcePayload> TYPE = new Type<>(Voltaic.asResource("creative_source"));
    public static final StreamCodec<FriendlyByteBuf, CreativeSourcePayload> CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, CreativeSourcePayload::pos,
        ByteBufCodecs.COMPOUND_TAG, CreativeSourcePayload::settings,
        CreativeSourcePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(CreativeSourcePayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        BlockPos pos = payload.pos();
        if (!player.level().isLoaded(pos) || player.distanceToSqr(Vec3.atCenterOf(pos)) > 12 * 12
            || !(player.level().getBlockEntity(pos) instanceof CreativeSourceBlockEntity be)) {
            return;
        }
        be.applySettings(payload.settings());
    }
}
