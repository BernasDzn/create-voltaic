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
package io.github.bernasdzn.voltaic.content.motor;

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
 * A shunt-wound DC motor. Its speed follows the supply voltage and sags under load,
 * and the current it draws follows the stress on its kinetic network. Stalled, it
 * draws its locked-rotor current: about twenty times the rating.
 */
public class DcMotorBlock extends HorizontalKineticBlock implements IBE<DcMotorBlockEntity>, ElectricalBlock {
    /** No-load speed at {@link #RATED_VOLTAGE}; twice the voltage gives twice the speed. */
    public static final double RATED_RPM = 128;
    public static final double RATED_VOLTAGE = 120;
    public static final double RATED_CURRENT = 20;
    /** Fraction of the rated voltage lost in the armature at rated current. */
    public static final double COPPER_LOSS = 0.05;
    /** Bearing and brush friction, as a fraction of the rated current. */
    public static final double NO_LOAD_FRACTION = 0.04;

    private static final VoxelShape SHAPE = box(1.25, 0, 1, 14.75, 16, 15);

    public DcMotorBlock(Properties properties) {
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

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        // the conduit gland on the side of the terminal box
        return Facing.pixel(12.25, 14.75, 8.5, state.getValue(HORIZONTAL_FACING));
    }

    @Override
    public Class<DcMotorBlockEntity> getBlockEntityClass() {
        return DcMotorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends DcMotorBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.DC_MOTOR.get();
    }
}
