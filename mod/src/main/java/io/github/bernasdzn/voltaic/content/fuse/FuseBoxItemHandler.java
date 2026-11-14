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
package io.github.bernasdzn.voltaic.content.fuse;

import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.FuseDevice;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Lets funnels, chutes and mechanical arms re-fuse a blown fuse box: a fuse cartridge goes
 * in only while the box is blown, and is used up replacing the blown one. Nothing comes out.
 */
public class FuseBoxItemHandler implements IItemHandler {
    private final FuseBoxBlockEntity box;

    public FuseBoxItemHandler(FuseBoxBlockEntity box) {
        this.box = box;
    }

    private boolean blown() {
        return box.getBlockState().hasProperty(FuseBoxBlock.BLOWN) && box.getBlockState().getValue(FuseBoxBlock.BLOWN);
    }

    @Override
    public int getSlots() {
        return 1;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !stack.is(VoltaicItems.FUSE.get()) || !blown()
            || !(box.getLevel() instanceof ServerLevel level)
            || !(LevelGrid.get(level).device(box.getBlockPos()) instanceof FuseDevice fuse)) {
            return stack;
        }
        if (!simulate) {
            fuse.replace();
            level.setBlock(box.getBlockPos(), box.getBlockState().setValue(FuseBoxBlock.BLOWN, false), Block.UPDATE_ALL);
            level.playSound(null, box.getBlockPos(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8f, 1.4f);
        }
        return stack.copyWithCount(stack.getCount() - 1);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        return 1;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return stack.is(VoltaicItems.FUSE.get());
    }
}
