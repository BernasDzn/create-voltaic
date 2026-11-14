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
import io.github.bernasdzn.voltaic.content.scope.OscilloscopeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A button on the oscilloscope screen. {@code arg} is a channel for {@link Action#DETACH}; {@code settings} for {@link Action#SETTINGS}. */
public record ScopeActionPayload(BlockPos pos, Action action, int arg, CompoundTag settings)
    implements CustomPacketPayload {
    public enum Action {
        OPEN, CLOSE, SETTINGS, DETACH, RUN_STOP, SINGLE, AUTOSET
    }

    public static final Type<ScopeActionPayload> TYPE = new Type<>(Voltaic.asResource("scope_action"));
    public static final StreamCodec<FriendlyByteBuf, ScopeActionPayload> CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, ScopeActionPayload::pos,
        ByteBufCodecs.VAR_INT.map(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal),
        ScopeActionPayload::action,
        ByteBufCodecs.VAR_INT, ScopeActionPayload::arg,
        ByteBufCodecs.COMPOUND_TAG, ScopeActionPayload::settings,
        ScopeActionPayload::new);

    public ScopeActionPayload(BlockPos pos, Action action) {
        this(pos, action, 0, new CompoundTag());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(ScopeActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        BlockPos pos = payload.pos();
        if (!player.level().isLoaded(pos) || player.distanceToSqr(Vec3.atCenterOf(pos)) > 12 * 12
            || !(player.level().getBlockEntity(pos) instanceof OscilloscopeBlockEntity scope)) {
            return;
        }
        switch (payload.action()) {
            case OPEN -> scope.addViewer(player);
            case CLOSE -> scope.removeViewer(player);
            case SETTINGS -> scope.applySettings(payload.settings());
            case DETACH -> scope.detach(payload.arg());
            case RUN_STOP -> scope.runStop();
            case SINGLE -> scope.single();
            case AUTOSET -> scope.autoset();
        }
    }
}
