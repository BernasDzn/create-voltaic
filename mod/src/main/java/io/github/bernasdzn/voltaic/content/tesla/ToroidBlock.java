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
package io.github.bernasdzn.voltaic.content.tesla;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The top of a coil, two metres across. It holds the charge that makes the volts, and it is smooth, so that nothing
 * leaves it before there is far more than a small coil can make: such a coil only sends. With the brass point in its
 * middle put up (a click), sparks start there.
 */
public class ToroidBlock extends Block implements IWrenchable {
    /** Whether the breakout point is up. */
    public static final BooleanProperty POINT = BooleanProperty.create("point");
    /** Whether sparks leave it. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final VoxelShape SMOOTH = Shapes.or(box(-8, 4, -8, 24, 12, 24), box(4, 0, 4, 12, 4, 12));
    private static final VoxelShape POINTED = Shapes.or(SMOOTH, box(7, 12, 7, 9, 22, 9));

    public ToroidBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(POINT, true).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POINT, LIT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(POINT) ? POINTED : SMOOTH;
    }

    /** The wrench turns it over, as a hand does: the point goes up or down. */
    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction clicked) {
        return state.cycle(POINT);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            level.setBlock(pos, state.cycle(POINT), UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 0.8f, state.getValue(POINT) ? 0.8f : 1.2f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
