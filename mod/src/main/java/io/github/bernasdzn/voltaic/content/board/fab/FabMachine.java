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

import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/** A block entity of the fabrication line, holding a board and its supply. */
public interface FabMachine {
    BoardSlots slots();

    /** Everything the machine holds, dropped when it's broken. */
    default List<IItemHandler> inventories() {
        return List.of(slots());
    }

    /** How far the board in the slot is through this step, 0..1, for the renderer. */
    float progress();

    /** Whether the machine is working on the board right now. */
    boolean working();

    /** Shared use handling: boards and supplies in, an empty hand takes them out. */
    static ItemInteractionResult use(Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack held) {
        if (held.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(level.getBlockEntity(pos) instanceof FabMachine m)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        return m.slots().use(player, hand) ? ItemInteractionResult.SUCCESS
            : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** Drops what a machine holds when it is broken. */
    static void dropContents(Level level, BlockPos pos, BlockState state, BlockState newState) {
        if (state.is(newState.getBlock()) || level.isClientSide) {
            return;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof FabMachine m) {
            for (IItemHandler inv : m.inventories()) {
                for (int i = 0; i < inv.getSlots(); i++) {
                    Containers.dropItemStack(level, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5,
                        inv.getStackInSlot(i));
                }
            }
        }
    }
}
