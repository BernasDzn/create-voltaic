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
package io.github.bernasdzn.voltaic.util;

import com.simibubi.create.content.equipment.wrench.IWrenchable;

import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A block that sits in the world the way its {@link Placement} says. Implementing this gives it
 * Create's wrench: a click turns it (see {@link Placement#wrench}), a sneak-click picks it up.
 * Wires stay on their terminals, which follow the block round.
 *
 * <p>Multiblock controllers don't implement this: turning one part would tear the machine apart.
 */
public interface PlacedBlock extends IWrenchable {
    Placement placement();

    /** A click that wouldn't change anything (an upright block on a wall) does nothing, without a sound. */
    @Override
    default InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (getRotatedBlockState(state, context.getClickedFace()) == state) {
            return InteractionResult.PASS;
        }
        return IWrenchable.super.onWrenched(state, context);
    }

    @Override
    default BlockState getRotatedBlockState(BlockState originalState, Direction targetedFace) {
        return placement().wrench(originalState, targetedFace);
    }
}
