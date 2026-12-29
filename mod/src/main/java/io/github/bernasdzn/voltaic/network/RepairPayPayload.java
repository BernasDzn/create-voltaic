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
import io.github.bernasdzn.voltaic.content.repair.RepairOrderBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Someone takes the pay for the repair order at {@code pos}. */
public record RepairPayPayload(BlockPos pos) implements CustomPacketPayload {
    public static final Type<RepairPayPayload> TYPE = new Type<>(Voltaic.asResource("repair_pay"));
    public static final StreamCodec<FriendlyByteBuf, RepairPayPayload> CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, RepairPayPayload::pos, RepairPayPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(RepairPayPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && !player.isSpectator() && player.level().isLoaded(payload.pos())
            && player.canInteractWithBlock(payload.pos(), 4) && player.level().getBlockEntity(payload.pos()) instanceof RepairOrderBlockEntity be) {
            be.pay(player);
        }
    }
}
