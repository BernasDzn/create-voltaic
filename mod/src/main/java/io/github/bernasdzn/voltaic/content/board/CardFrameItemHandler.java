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

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The card slot, for funnels, chutes and mechanical arms: a card goes into an empty frame,
 * and only a burnt card comes out, so automation can swap failed cards without ever pulling
 * a working one.
 */
public class CardFrameItemHandler implements IItemHandler {
    private final CardFrameBlockEntity frame;

    public CardFrameItemHandler(CardFrameBlockEntity frame) {
        this.frame = frame;
    }

    @Override
    public int getSlots() {
        return 1;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return frame.card();
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !CircuitCardItem.isCard(stack) || !frame.card().isEmpty() || frame.getLevel() == null
            || frame.getLevel().isClientSide) {
            return stack;
        }
        ItemStack rest = stack.copy();
        ItemStack one = rest.split(1);
        if (!simulate) {
            frame.insertCard(one);
        }
        return rest;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        ItemStack card = frame.card();
        if (amount <= 0 || card.isEmpty() || !CircuitCardItem.isBurnt(card)) {
            return ItemStack.EMPTY;
        }
        return simulate ? card.copy() : frame.takeCard();
    }

    @Override
    public int getSlotLimit(int slot) {
        return 1;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return CircuitCardItem.isCard(stack);
    }
}
