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
package io.github.bernasdzn.voltaic.content.board.fab;

import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.content.board.DesignItem;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * A fabrication machine's two slots: the board being worked on, and a tool or supply
 * (a photomask, a roll of film). Funnels and hoppers may put in boards the machine
 * takes and supplies it uses, and take out only finished boards.
 */
public class BoardSlots extends ItemStackHandler {
    public static final int BOARD = 0;
    public static final int AUX = 1;

    private final Predicate<ItemStack> input;
    /** Boards still waiting for this machine; by default every board it accepts. */
    private Predicate<ItemStack> pending;
    private final Predicate<ItemStack> aux;
    private final Runnable changed;
    private final IItemHandler automation = new Automation();

    public BoardSlots(Predicate<ItemStack> input, Predicate<ItemStack> aux, Runnable changed) {
        super(2);
        this.input = input;
        this.pending = input;
        this.aux = aux;
        this.changed = changed;
    }

    public ItemStack board() {
        return getStackInSlot(BOARD);
    }

    public ItemStack aux() {
        return getStackInSlot(AUX);
    }

    /** Whether the board slot holds a board this machine still has to work on. */
    public boolean hasInput() {
        return pending.test(board());
    }

    /**
     * For a machine that accepts boards it may have nothing to do to, such as a printer
     * that only prints a legend when it holds legend ink: which boards are still to do.
     */
    public BoardSlots pending(Predicate<ItemStack> pending) {
        this.pending = pending;
        return this;
    }

    public IItemHandler automation() {
        return automation;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return slot == BOARD ? input.test(stack) : aux.test(stack);
    }

    @Override
    public int getSlotLimit(int slot) {
        return 1;
    }

    @Override
    protected void onContentsChanged(int slot) {
        changed.run();
    }

    /** The board's next stage: {@code next}, keeping the design and the record of how it was made. */
    public void advance(Item next, @Nullable BoardDesign design) {
        ItemStack old = board();
        ItemStack out = new ItemStack(next);
        BoardDesign d = design != null ? design : DesignItem.design(old);
        if (d != null) {
            DesignItem.withDesign(out, d);
        }
        BoardQuality q = old.get(VoltaicDataComponents.QUALITY.get());
        if (q != null) {
            out.set(VoltaicDataComponents.QUALITY.get(), q);
        }
        if (Boolean.TRUE.equals(old.get(VoltaicDataComponents.LEGEND.get()))) {
            out.set(VoltaicDataComponents.LEGEND.get(), true);
        }
        setStackInSlot(BOARD, out);
    }

    public BoardQuality quality() {
        BoardQuality q = board().get(VoltaicDataComponents.QUALITY.get());
        return q == null ? BoardQuality.PERFECT : q;
    }

    public void setQuality(BoardQuality q) {
        board().set(VoltaicDataComponents.QUALITY.get(), q);
        changed.run();
    }

    /**
     * Use with an item or an empty hand: a board or a supply goes in, an empty hand takes
     * the board out (or the supply, if there's no board). Returns whether anything moved.
     */
    public boolean use(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!held.isEmpty()) {
            for (int slot : new int[] {BOARD, AUX}) {
                if (getStackInSlot(slot).isEmpty() && isItemValid(slot, held)) {
                    setStackInSlot(slot, held.split(1));
                    return true;
                }
            }
            return false;
        }
        int slot = !board().isEmpty() ? BOARD : !aux().isEmpty() ? AUX : -1;
        if (slot < 0) {
            return false;
        }
        ItemStack out = getStackInSlot(slot);
        setStackInSlot(slot, ItemStack.EMPTY);
        player.setItemInHand(hand, out);
        return true;
    }

    public CompoundTag write(HolderLookup.Provider registries) {
        return serializeNBT(registries);
    }

    public void read(HolderLookup.Provider registries, CompoundTag tag) {
        deserializeNBT(registries, tag);
    }

    /** Through-holes a design needs: one per lead and pin point. */
    public static int holes(BoardDesign d) {
        Set<Integer> points = new HashSet<>();
        for (BoardDesign.Part p : d.parts()) {
            if (!p.kind().isTrace()) {
                for (int[] t : p.terminals()) {
                    points.add(t[1] * BoardDesign.WIDTH + t[0]);
                }
            }
        }
        for (BoardDesign.Pin p : d.pins()) {
            points.add(p.y() * BoardDesign.WIDTH + p.x());
        }
        return points.size();
    }

    private final class Automation implements IItemHandler {
        @Override
        public int getSlots() {
            return 2;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return BoardSlots.this.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return BoardSlots.this.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot != BOARD || board().isEmpty() || hasInput()) {
                return ItemStack.EMPTY; // only finished boards come out
            }
            return BoardSlots.this.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return BoardSlots.this.isItemValid(slot, stack);
        }
    }
}
