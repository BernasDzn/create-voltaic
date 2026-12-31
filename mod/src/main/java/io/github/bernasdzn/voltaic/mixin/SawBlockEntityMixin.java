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
package io.github.bernasdzn.voltaic.mixin;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.simibubi.create.content.kinetics.saw.SawBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingInventory;
import io.github.bernasdzn.voltaic.content.board.fab.BoardData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A saw that parts a wafer keeps the circuit of its chips, and gives as many of them as were on it. */
@Mixin(value = SawBlockEntity.class, remap = false)
public abstract class SawBlockEntityMixin {
    @Shadow
    public ProcessingInventory inventory;

    @Inject(method = "applyRecipe", at = @At("HEAD"))
    private void voltaic$noteWafer(CallbackInfo ci, @Share("voltaicWafer") LocalRef<ItemStack> wafer) {
        ItemStack in = inventory.getStackInSlot(0);
        wafer.set(BoardData.isBoard(in) ? in.copyWithCount(1) : ItemStack.EMPTY);
    }

    @Inject(method = "applyRecipe", at = @At("TAIL"))
    private void voltaic$partWafer(CallbackInfo ci, @Share("voltaicWafer") LocalRef<ItemStack> wafer) {
        ItemStack in = wafer.get();
        if (in == null || in.isEmpty() || !inventory.getStackInSlot(0).isEmpty()) {
            return;
        }
        List<ItemStack> made = new ArrayList<>();
        for (int i = 1; i < inventory.getSlots(); i++) {
            if (!inventory.getStackInSlot(i).isEmpty()) {
                made.add(inventory.getStackInSlot(i));
            }
        }
        List<ItemStack> parted = BoardData.parted(in, made);
        for (int i = 1; i < inventory.getSlots(); i++) {
            inventory.setStackInSlot(i, i <= parted.size() ? parted.get(i - 1) : ItemStack.EMPTY);
        }
    }
}
