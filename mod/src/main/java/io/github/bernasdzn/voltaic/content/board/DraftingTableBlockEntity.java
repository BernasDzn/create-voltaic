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
package io.github.bernasdzn.voltaic.content.board;

import com.simibubi.create.AllItems;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Keeps the design on the drawing board, shared by everyone who uses the table. */
public class DraftingTableBlockEntity extends SmartBlockEntity {
    /** Longest design text accepted from a client. */
    public static final int MAX_DESIGN_LENGTH = 30_000;
    private String design = new BoardDesign().encode();

    public DraftingTableBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    public String design() {
        return design;
    }

    /** Puts a design on the board. Malformed text is ignored. */
    public void setDesign(String text) {
        if (text.length() > MAX_DESIGN_LENGTH || text.equals(design)) {
            return;
        }
        try {
            BoardDesign.decode(text);
        } catch (IllegalArgumentException e) {
            return;
        }
        design = text;
        setChanged();
        sendData();
    }

    /**
     * Prints the table's design onto one of the player's blank cards, paying for the
     * parts from their inventory (free in creative).
     */
    public void print(ServerPlayer player) {
        BoardDesign d = BoardDesign.decode(design);
        Board board = new Board(d);
        if (d.parts().isEmpty()) {
            player.displayClientMessage(Component.translatable("voltaic.drafting.empty")
                .withStyle(ChatFormatting.RED), true);
            return;
        }
        if (!board.problems().isEmpty()) {
            player.displayClientMessage(Component.translatable("voltaic.board.problem."
                + board.problems().get(0).name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.RED), true);
            return;
        }
        CircuitCardItem.Cost cost = CircuitCardItem.Cost.of(d);
        Item blank = VoltaicItems.BLANK_CIRCUIT_CARD.get();
        Item nugget = AllItems.COPPER_NUGGET.get();
        if (!player.getAbilities().instabuild) {
            Inventory inv = player.getInventory();
            if (inv.countItem(blank) < 1 || inv.countItem(nugget) < cost.copperNuggets()
                || inv.countItem(Items.REDSTONE) < cost.redstone()) {
                player.displayClientMessage(Component.translatable("voltaic.drafting.need",
                    cost.copperNuggets(), cost.redstone()).withStyle(ChatFormatting.RED), true);
                return;
            }
            take(inv, blank, 1);
            take(inv, nugget, cost.copperNuggets());
            take(inv, Items.REDSTONE, cost.redstone());
        }
        ItemStack card = CircuitCardItem.make(d);
        if (!player.getInventory().add(card)) {
            player.drop(card, false);
        }
        level.playSound(null, worldPosition, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 1, 1);
        player.displayClientMessage(Component.translatable("voltaic.drafting.printed")
            .withStyle(ChatFormatting.GREEN), true);
    }

    private static void take(Inventory inv, Item item, int count) {
        for (int i = 0; i < inv.getContainerSize() && count > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(item)) {
                int n = Math.min(count, s.getCount());
                s.shrink(n);
                count -= n;
            }
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putString("Design", design);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (tag.contains("Design")) {
            design = tag.getString("Design");
        }
    }
}
