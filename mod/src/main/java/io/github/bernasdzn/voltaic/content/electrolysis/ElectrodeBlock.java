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
package io.github.bernasdzn.voltaic.content.electrolysis;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.util.Facing;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A rack of electrode plates that sits on a Create basin's rim and hangs into it: copper
 * anodes on the + bus bar, iron cathodes on the − bar. Whatever {@link ElectrolysisRecipe}
 * the basin's contents match runs on the charge that flows between them, so it is the
 * basin's electrolytic cell the way a mixer is its stirrer. With nothing to work on the
 * plates stand in plain water and pass almost nothing.
 */
public class ElectrodeBlock extends Block implements IBE<ElectrodeBlockEntity>, ElectricalBlock, PlacedBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public static final double RATED_VOLTAGE = 120;
    /** What a working cell draws at the rated voltage, like the old refinery tank. */
    public static final double RATED_WATTS = 5000;
    /** Bath resistance with nothing to work on. */
    public static final double IDLE_RESISTANCE = 1e4;

    private static final VoxelShape SHAPE = Block.box(0, 0, 2, 16, 14, 14);

    public ElectrodeBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    /** Resistance of the bath between the plates while a recipe is running. */
    public static double workingResistance() {
        return RATED_VOLTAGE * RATED_VOLTAGE / RATED_WATTS;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction f = state.getValue(FACING);
        return f.getAxis() == Direction.Axis.X ? Block.box(2, 0, 0, 14, 14, 16) : SHAPE;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new ResistorDevice(id, IDLE_RESISTANCE, false, Device.Domain.DC);
    }

    /** Terminal posts on top of the bus bars: + on the front (anode) bar, − on the back one. */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        Direction facing = state.getValue(FACING);
        return terminal == 0 ? Facing.pixel(2, 13.75, 4, facing) : Facing.pixel(14, 13.75, 12, facing);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return Facing.pixel(8, 12, 8, state.getValue(FACING));
    }

    @Override
    public Class<ElectrodeBlockEntity> getBlockEntityClass() {
        return ElectrodeBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ElectrodeBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.ELECTRODES.get();
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }
}
