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

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import io.github.bernasdzn.voltaic.content.board.fab.BoardData;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Basin recipes (mixing, compacting, electrolysis) keep the data of a board they process. */
@Mixin(value = BasinRecipe.class, remap = false)
public abstract class BasinRecipeMixin {
    @WrapOperation(method = "apply(Lcom/simibubi/create/content/processing/basin/BasinBlockEntity;Lnet/minecraft/world/item/crafting/Recipe;Z)Z",
        at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/items/IItemHandler;extractItem(IIZ)Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack voltaic$noteBoard(IItemHandler handler, int slot, int amount, boolean simulate,
                                               Operation<ItemStack> original,
                                               @Share("voltaicBoard") LocalRef<ItemStack> board) {
        ItemStack taken = original.call(handler, slot, amount, simulate);
        if (BoardData.isBoard(taken) && (board.get() == null || board.get().isEmpty())) {
            board.set(taken.copy());
        }
        return taken;
    }

    @WrapOperation(method = "apply(Lcom/simibubi/create/content/processing/basin/BasinBlockEntity;Lnet/minecraft/world/item/crafting/Recipe;Z)Z",
        at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/processing/basin/BasinBlockEntity;acceptOutputs(Ljava/util/List;Ljava/util/List;Z)Z"))
    private static boolean voltaic$carryBoard(BasinBlockEntity basin, List<ItemStack> items, List<FluidStack> fluids,
                                              boolean simulate, Operation<Boolean> original,
                                              @Share("voltaicBoard") LocalRef<ItemStack> board) {
        ItemStack b = board.get();
        return original.call(basin, b == null ? items : BoardData.carryAll(b, items), fluids, simulate);
    }
}
