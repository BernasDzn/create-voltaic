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
package io.github.bernasdzn.voltaic.content.arcfurnace;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/** What funnels and chutes see: slot 0 takes crushed ore in, the rest give refined metal out. */
public class InputOutputItemHandler implements IItemHandler {
    private final ItemStackHandler input;
    private final ItemStackHandler output;

    public InputOutputItemHandler(ItemStackHandler input, ItemStackHandler output) {
        this.input = input;
        this.output = output;
    }

    @Override
    public int getSlots() {
        return 1 + output.getSlots();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return slot == 0 ? input.getStackInSlot(0) : output.getStackInSlot(slot - 1);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return slot == 0 ? input.insertItem(0, stack, simulate) : stack;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return slot == 0 ? ItemStack.EMPTY : output.extractItem(slot - 1, amount, simulate);
    }

    @Override
    public int getSlotLimit(int slot) {
        return 64;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return slot == 0 && input.isItemValid(0, stack);
    }
}
