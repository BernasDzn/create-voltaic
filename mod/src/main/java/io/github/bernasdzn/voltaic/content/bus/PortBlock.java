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

import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import io.github.bernasdzn.voltaic.grid.BusBlock;
import io.github.bernasdzn.voltaic.grid.BusFitting;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** A computer's way to something of Create's: the bus comes to its back and sides, and its front looks at the player. */
public abstract class PortBlock<T extends SmartBlockEntity> extends Block implements IBE<T>, PlacedBlock, BusBlock {
    private final BusFitting kind;

    protected PortBlock(Properties properties, BusFitting kind) {
        super(properties);
        this.kind = kind;
        registerDefaultState(placement().defaults(defaultBlockState()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(Placement.HORIZONTAL_FACING);
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return placement().place(defaultBlockState(), context);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return placement().rotate(state, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return placement().mirror(state, mirror);
    }

    @Override
    public boolean busAt(BlockState state, Direction side) {
        return side != state.getValue(Placement.HORIZONTAL_FACING);
    }

    @Override
    public Fitted fitted(Level level, BlockPos pos, BlockState state) {
        return new Fitted(pos.immutable(), kind);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        super.onPlace(state, level, pos, before, moved);
        BusBlock.changed(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        IBE.onRemove(state, level, pos, now);
        BusBlock.changed(level, pos);
    }
}
