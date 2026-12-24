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
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.Tunable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A hand turned dial {@code part} of the block at {@code pos} to {@code step}. */
public record TunePayload(BlockPos pos, int part, int step) implements CustomPacketPayload {
    public static final Type<TunePayload> TYPE = new Type<>(Voltaic.asResource("tune"));
    public static final StreamCodec<FriendlyByteBuf, TunePayload> CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, TunePayload::pos,
        ByteBufCodecs.VAR_INT, TunePayload::part,
        ByteBufCodecs.VAR_INT, TunePayload::step,
        TunePayload::new);
    /** How much further than their reach a player may be: a big machine's middle is behind its front. */
    private static final double SPARE = 4;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(TunePayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        BlockPos pos = payload.pos();
        if (level.isLoaded(pos) && player.canInteractWithBlock(pos, SPARE) && level.mayInteract(player, pos)
            && set(level, pos, payload.part(), payload.step())) {
            // the player who turns it hears it at once, without the server
            level.playSound(player, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.1f, 1.5f);
        }
    }

    /** Turns a dial if it is there and not already so; whether it did. */
    public static boolean set(ServerLevel level, BlockPos pos, int part, int step) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof Tunable tunable)) {
            return false;
        }
        Dial dial = tunable.dial(state, level, pos, part);
        if (dial == null || step < 0 || step > dial.last() || step == dial.step()) {
            return false;
        }
        tunable.tune(state, level, pos, part, step);
        return true;
    }
}
