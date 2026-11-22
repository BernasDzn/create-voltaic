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

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.simibubi.create.content.fluids.spout.FillingBySpout;
import io.github.bernasdzn.voltaic.content.board.fab.BoardData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A spout filling a board (mask and legend inks) keeps the board's data. */
@Mixin(value = FillingBySpout.class, remap = false)
public abstract class FillingBySpoutMixin {
    @Inject(method = "fillItem", at = @At("HEAD"))
    private static void voltaic$noteBoard(Level level, int required, ItemStack stack, FluidStack fluid,
                                          CallbackInfoReturnable<ItemStack> cir,
                                          @Share("voltaicBoard") LocalRef<ItemStack> board) {
        board.set(BoardData.isBoard(stack) ? stack.copyWithCount(1) : ItemStack.EMPTY);
    }

    @ModifyReturnValue(method = "fillItem", at = @At("RETURN"))
    private static ItemStack voltaic$carryBoard(ItemStack result, @Share("voltaicBoard") LocalRef<ItemStack> board) {
        ItemStack b = board.get();
        return b == null || b.isEmpty() ? result : BoardData.carry(b, result);
    }
}
