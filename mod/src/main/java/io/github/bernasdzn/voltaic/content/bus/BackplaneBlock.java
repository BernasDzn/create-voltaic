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
package io.github.bernasdzn.voltaic.content.bus;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import io.github.bernasdzn.voltaic.grid.BusBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A frame full of connectors. Boards laid on it plug into its bus, and so do the backplanes, ducts, screens and
 * keyboards at its sides: a cabinet is a wall of them (see {@link io.github.bernasdzn.voltaic.grid.Buses}).
 */
public class BackplaneBlock extends Block implements BusBlock, IWrenchable {
    public BackplaneBlock(Properties properties) {
        super(properties);
    }

    @Override
    public boolean busAt(BlockState state, Direction side) {
        return true;
    }

    @Override
    public boolean carriesBus() {
        return true;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        super.onPlace(state, level, pos, before, moved);
        BusBlock.changed(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        super.onRemove(state, level, pos, now, moved);
        BusBlock.changed(level, pos);
    }
}
