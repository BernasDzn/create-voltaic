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
package io.github.bernasdzn.voltaic.content.dynamo;

import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.DcMachineDevice;
import io.github.bernasdzn.voltaic.util.Facing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A DC dynamo. The shaft runs through it along its facing axis; turning the
 * shaft generates a voltage proportional to speed, and the electrical load
 * comes back as stress on the kinetic network.
 */
public class DynamoBlock extends HorizontalKineticBlock implements IBE<DynamoBlockEntity>, ElectricalBlock {
    /** No-load voltage at {@link #RATED_RPM}. */
    public static final double RATED_VOLTAGE = 120;
    public static final double RATED_RPM = 128;
    public static final double RATED_CURRENT = 20;
    /** Fraction of the rated voltage lost in the armature at rated current. */
    public static final double COPPER_LOSS = 0.05;

    private static final VoxelShape SHAPE = box(1, 0, 1, 15, 14, 15);

    public DynamoBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction preferred = getPreferredHorizontalFacing(context);
        if (preferred != null && (context.getPlayer() == null || !context.getPlayer().isShiftKeyDown())) {
            return defaultBlockState().setValue(HORIZONTAL_FACING, preferred);
        }
        return super.getStateForPlacement(context);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(HORIZONTAL_FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == getRotationAxis(state);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return DcMachineDevice.fromRating(id, RATED_VOLTAGE, RATED_RPM, RATED_CURRENT, COPPER_LOSS);
    }

    /** The two brass terminal posts on top of the field frame: + west, - east. */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        Direction facing = state.getValue(HORIZONTAL_FACING);
        return terminal == 0 ? Facing.pixel(3.5, 16, 6, facing) : Facing.pixel(12.5, 16, 6, facing);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        // brass terminal posts on top of the field frame
        return Facing.pixel(8, 14, 8, state.getValue(HORIZONTAL_FACING));
    }

    @Override
    public Class<DynamoBlockEntity> getBlockEntityClass() {
        return DynamoBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends DynamoBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.DYNAMO.get();
    }
}
