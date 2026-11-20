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
import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.telegraph.MorseTape;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The perforator's keys: the holes punched so far into the tape in the hand perforator,
 * and whether to tear that length off onto a roll of paper tape as a punched tape.
 */
public record TapePunchPayload(boolean offhand, String holes, boolean tear) implements CustomPacketPayload {
    public static final Type<TapePunchPayload> TYPE = new Type<>(Voltaic.asResource("tape_punch"));
    public static final StreamCodec<FriendlyByteBuf, TapePunchPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, TapePunchPayload::offhand,
        ByteBufCodecs.stringUtf8(MorseTape.MAX_HOLES * 2), TapePunchPayload::holes,
        ByteBufCodecs.BOOL, TapePunchPayload::tear,
        TapePunchPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(TapePunchPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack punch = player.getItemInHand(payload.offhand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (!punch.is(VoltaicItems.TAPE_PUNCH.get())) {
            return;
        }
        String holes = MorseTape.clean(payload.holes());
        if (!payload.tear()) {
            punch.set(VoltaicDataComponents.TAPE_HOLES.get(), holes);
            return;
        }
        if (holes.isBlank()) {
            return;
        }
        // the punched length goes onto a roll of blank tape from the inventory
        if (!player.getAbilities().instabuild) {
            int slot = -1;
            for (int i = 0; i < player.getInventory().getContainerSize() && slot < 0; i++) {
                if (player.getInventory().getItem(i).is(VoltaicItems.PAPER_TAPE.get())) {
                    slot = i;
                }
            }
            if (slot < 0) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("voltaic.tape.no_paper")
                    .withStyle(net.minecraft.ChatFormatting.RED), true);
                return;
            }
            player.getInventory().getItem(slot).shrink(1);
        }
        ItemStack tape = new ItemStack(VoltaicItems.PUNCHED_TAPE.get());
        tape.set(VoltaicDataComponents.TAPE_HOLES.get(), holes);
        punch.set(VoltaicDataComponents.TAPE_HOLES.get(), "");
        if (!player.getInventory().add(tape)) {
            player.drop(tape, false);
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 1.4f);
    }
}
