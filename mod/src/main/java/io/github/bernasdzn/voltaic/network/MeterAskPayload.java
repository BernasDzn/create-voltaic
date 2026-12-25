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
import io.github.bernasdzn.voltaic.content.tools.MeterReader;
import io.github.bernasdzn.voltaic.content.tools.MultimeterItem;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Asks what the multimeter in hand reads, a few times a second while it is held.
 *
 * @param term  the terminal pointed at, or the one of the block that is nearest to where the
 *              player looks; {@link #NOTHING} if that is no electrical block
 * @param exact whether the player points at the terminal itself, as if touching it with a lead
 */
public record MeterAskPayload(BlockPos pos, int term, boolean exact, boolean offHand) implements CustomPacketPayload {
    public static final int NOTHING = -1;
    public static final Type<MeterAskPayload> TYPE = new Type<>(Voltaic.asResource("meter_ask"));
    public static final StreamCodec<FriendlyByteBuf, MeterAskPayload> CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, MeterAskPayload::pos,
        ByteBufCodecs.VAR_INT, MeterAskPayload::term,
        ByteBufCodecs.BOOL, MeterAskPayload::exact,
        ByteBufCodecs.BOOL, MeterAskPayload::offHand,
        MeterAskPayload::new);
    /** How much further than their reach a player may be: a big machine's posts are not on its middle block. */
    private static final double SPARE = 3;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(MeterAskPayload ask, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack stack = player.getItemInHand(ask.offHand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (!(stack.getItem() instanceof MultimeterItem)) {
            return;
        }
        boolean there = ask.term() != NOTHING && player.serverLevel().isLoaded(ask.pos()) && player.canInteractWithBlock(ask.pos(), SPARE);
        PacketDistributor.sendToPlayer(player, MeterReader.read(player.serverLevel(), player, stack, there ? ask.pos() : null, ask.term(), ask.exact()));
    }
}
