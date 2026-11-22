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
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * New programs for a placed board's PROMs, from the creative ROM editor: each key of
 * {@code programs} is a PROM's part index in the board's design, its value the hex text.
 * Only a creative player may send it; the board rebuilds itself from the new bytes.
 */
public record RomEditPayload(BlockPos pos, CompoundTag programs) implements CustomPacketPayload {
    public static final Type<RomEditPayload> TYPE = new Type<>(Voltaic.asResource("rom_edit"));
    public static final StreamCodec<FriendlyByteBuf, RomEditPayload> CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, RomEditPayload::pos,
        ByteBufCodecs.COMPOUND_TAG, RomEditPayload::programs,
        RomEditPayload::new);

    /** A payload for {@code programs} (part index to hex text). */
    public static RomEditPayload of(BlockPos pos, Map<Integer, String> programs) {
        CompoundTag tag = new CompoundTag();
        programs.forEach((i, hex) -> tag.putString(Integer.toString(i), hex));
        return new RomEditPayload(pos, tag);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(RomEditPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !player.getAbilities().instabuild) {
            return;
        }
        BlockPos pos = payload.pos();
        if (!player.level().isLoaded(pos) || player.distanceToSqr(Vec3.atCenterOf(pos)) > 12 * 12
            || !(player.level().getBlockEntity(pos) instanceof CircuitBoardBlockEntity be)) {
            return;
        }
        Map<Integer, String> programs = new HashMap<>();
        for (String key : payload.programs().getAllKeys()) {
            try {
                programs.put(Integer.parseInt(key), payload.programs().getString(key));
            } catch (NumberFormatException ignored) {
                // not a part index
            }
        }
        if (be.writeRoms(programs)) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("voltaic.board.rom_written"),
                true);
        }
    }
}
