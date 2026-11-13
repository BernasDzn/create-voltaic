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
import io.github.bernasdzn.voltaic.content.board.DraftingTableBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The drafting table screen saving its design, and printing it if {@code print}. */
public record DraftingTablePayload(BlockPos pos, String design, boolean print) implements CustomPacketPayload {
    public static final Type<DraftingTablePayload> TYPE = new Type<>(Voltaic.asResource("drafting_table"));
    public static final StreamCodec<FriendlyByteBuf, DraftingTablePayload> CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, DraftingTablePayload::pos,
        ByteBufCodecs.stringUtf8(DraftingTableBlockEntity.MAX_DESIGN_LENGTH), DraftingTablePayload::design,
        ByteBufCodecs.BOOL, DraftingTablePayload::print,
        DraftingTablePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(DraftingTablePayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        BlockPos pos = payload.pos();
        if (!player.level().isLoaded(pos) || player.distanceToSqr(Vec3.atCenterOf(pos)) > 8 * 8
            || !(player.level().getBlockEntity(pos) instanceof DraftingTableBlockEntity table)) {
            return;
        }
        table.setDesign(payload.design());
        if (payload.print()) {
            table.print(player);
        }
    }
}
