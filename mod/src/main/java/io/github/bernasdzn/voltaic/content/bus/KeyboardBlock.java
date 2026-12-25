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
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.client.bus.ClientBuses;
import io.github.bernasdzn.voltaic.grid.BusBlock;
import io.github.bernasdzn.voltaic.grid.BusFitting;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A keyboard on a desk, for a bus under it or beside it. Use it to sit down at it: then it gets what the player types. */
public class KeyboardBlock extends Block implements IBE<KeyboardBlockEntity>, PlacedBlock, BusBlock {
    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.HORIZONTAL,
        new double[] {0, 0, 2, 16, 2, 5}, new double[] {0, 0, 5, 16, 3, 8}, new double[] {0, 0, 8, 16, 4, 11}, new double[] {0, 0, 11, 16, 5, 14});

    public KeyboardBlock(Properties properties) {
        super(properties);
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
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) {
            ClientBuses.sitDown(pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // ---- the bus -------------------------------------------------------------------------

    @Override
    public boolean busAt(BlockState state, Direction side) {
        return side != Direction.UP;
    }

    @Override
    public Fitted fitted(Level level, BlockPos pos, BlockState state) {
        return new Fitted(pos.immutable(), new BusFitting.Keys());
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

    @Override
    public Class<KeyboardBlockEntity> getBlockEntityClass() {
        return KeyboardBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends KeyboardBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.KEYBOARD.get();
    }
}
