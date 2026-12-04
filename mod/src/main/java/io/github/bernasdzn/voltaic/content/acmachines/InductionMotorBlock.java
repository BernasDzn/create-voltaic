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
package io.github.bernasdzn.voltaic.content.acmachines;

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.InductionMotorDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A squirrel-cage induction motor: no brushes, no commutator, nothing to wear.
 * It runs just under the synchronous speed set by the AC frequency (128 RPM at
 * 50 Hz), whatever the voltage, slipping a few percent more as the load rises.
 * It draws five or six times its rated current while it runs up to speed, and
 * stalls if the load passes about two and a half times its rating.
 */
public class InductionMotorBlock extends DirectionalKineticBlock implements PlacedBlock, IBE<InductionMotorBlockEntity>,
    ElectricalBlock {
    public static final double RATED_VOLTAGE = 240;
    public static final double RATED_VA = 6000;
    /** Shaft power at rated load, about 80% of the apparent power. */
    public static final double RATED_POWER = 4800;
    public static final double SYNC_RPM = 128;
    public static final double RATED_HZ = 50;

    private static final Placement.ShapeCache SHAPES =
        new Placement.ShapeCache(Placement.DIRECTIONAL, new double[] {0.5, 0, 0, 15.5, 15, 16});

    public InductionMotorBlock(Properties properties) {
        super(properties);
    }


    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == getRotationAxis(state);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state);
    }

    @Override
    public Placement placement() {
        return Placement.DIRECTIONAL;
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new InductionMotorDevice(id, RATED_VOLTAGE, RATED_VA, SYNC_RPM, RATED_HZ);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        // the terminal box on top of the casing
        return Placement.DIRECTIONAL.pixel(state, 8, 18.25, 6.5);
    }

    /** The brass terminal posts on the terminal box: + at the lower model X. */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return Placement.DIRECTIONAL.pixel(state, terminal == 0 ? 6.5 : 9.5, 18.75, 6.5);
    }

    /** A metal frame round its windings: its earth terminal is on the side of the base plate, at the back. */
    @Override
    public double frameRating(BlockState state) {
        return RATED_VOLTAGE;
    }

    @Override
    public Vec3 frameAnchor(BlockState state) {
        return Placement.DIRECTIONAL.pixel(state, 0, 1, 13);
    }

    @Override
    public Class<InductionMotorBlockEntity> getBlockEntityClass() {
        return InductionMotorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends InductionMotorBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.INDUCTION_MOTOR.get();
    }
}
