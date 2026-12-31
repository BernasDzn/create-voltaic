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

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.ChipDesign;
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
    public static final int MAX_DESIGN_LENGTH = 60_000;
    private String design = new BoardDesign().encode();
    private String other = BoardDesign.forChip().encode();

    public DraftingTableBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    public String design() {
        return design;
    }

    /** The sheet under the one on top: the chip's while a board is drawn, the board's while a chip is. */
    public String other() {
        return other;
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
        if (BoardDesign.isDie(text) != BoardDesign.isDie(design)) {
            other = design; // the sheet that lay on top goes under the new one
        }
        design = text;
        setChanged();
        sendData();
    }

    /**
     * The table's Print button: a drafting table plots the photomask onto acetate film
     * with an ink sac; the creative PCB table hands over a finished card, in creative
     * mode only.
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
        if (d.isDie() && (!ChipDesign.sheet(d).isSound() || ChipDesign.pack(d).length() > ChipDesign.MAX_PACKED)) {
            player.displayClientMessage(Component.translatable("voltaic.board.problem.too_big").withStyle(ChatFormatting.RED), true);
            return;
        }
        ItemStack out;
        if (getBlockState().getBlock() instanceof DraftingTableBlock table && table.creative()) {
            if (!player.getAbilities().instabuild) {
                player.displayClientMessage(Component.translatable("voltaic.drafting.creative_only")
                    .withStyle(ChatFormatting.RED), true);
                return;
            }
            out = d.isDie() ? CustomChipItem.make(d, 1) : CircuitCardItem.make(d);
        } else {
            // one film per copper layer: the mask is the set of them, registered together
            int films = d.layers();
            Item film = VoltaicItems.ACETATE_FILM.get();
            Inventory inv = player.getInventory();
            if (!player.getAbilities().instabuild) {
                if (inv.countItem(film) < films || inv.countItem(Items.INK_SAC) < 1) {
                    player.displayClientMessage(Component.translatable("voltaic.drafting.need_film", films)
                        .withStyle(ChatFormatting.RED), true);
                    return;
                }
                take(inv, film, films);
                take(inv, Items.INK_SAC, 1);
            }
            out = DesignItem.withDesign(new ItemStack(VoltaicItems.PHOTOMASK.get()), d);
        }
        if (!player.getInventory().add(out)) {
            player.drop(out, false);
        }
        level.playSound(null, worldPosition, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 1, 1);
        player.displayClientMessage(Component.translatable(out.getItem() instanceof CircuitCardItem
            ? "voltaic.drafting.printed" : out.getItem() instanceof CustomChipItem ? "voltaic.drafting.printed_chip" : "voltaic.drafting.plotted").withStyle(ChatFormatting.GREEN), true);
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
        tag.putString("Other", other);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (tag.contains("Design")) {
            design = tag.getString("Design");
        }
        if (tag.contains("Other")) {
            other = tag.getString("Other");
        }
    }
}
