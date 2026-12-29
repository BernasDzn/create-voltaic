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
package io.github.bernasdzn.voltaic.content.inverter;

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.content.creative.CreativeSourceBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.ThreePhaseMotorDevice;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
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
 * An induction motor for three phases: twice the power of the single-phase one in the same block, and it starts by itself
 * without a jerk, because its field turns instead of only swinging to and fro. The field turns with the lines' frequency,
 * 128 RPM at 50 Hz, and the other way when two of the lines change places.
 */
public class ThreePhaseMotorBlock extends DirectionalKineticBlock implements PlacedBlock, IBE<ThreePhaseMotorBlockEntity>, ElectricalBlock {
    /** Between two lines. */
    public static final double RATED_VOLTAGE = 240;
    public static final double RATED_VA = 12_000;
    /** At its shaft, 80 % of the volt-amperes. */
    public static final double RATED_POWER = RATED_VA * ThreePhaseMotorDevice.RATED_TORQUE_PU;
    public static final double SYNC_RPM = 128;
    public static final double RATED_HZ = 50;

    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.DIRECTIONAL, new double[] {0, 0, 0, 16, 16, 16});

    public ThreePhaseMotorBlock(Properties properties) {
        super(properties);
    }

    /** The name of line {@code n}, 0 to 2. */
    public static String lineLabel(int n) {
        return "voltaic.creative.terminal.l" + (n + 1);
    }

    /** The colour of line {@code n}'s post. */
    public static int lineTint(int n) {
        return n == 0 ? TINT_POSITIVE : n == 1 ? CreativeSourceBlock.TINT_L2 : CreativeSourceBlock.TINT_L3;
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
        return new ThreePhaseMotorDevice(id, RATED_VOLTAGE, RATED_VA, SYNC_RPM, RATED_HZ);
    }

    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    @Override
    public boolean hasTerminal(BlockState state, int terminal) {
        return terminal != 3;
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return terminal < 3 ? lineLabel(terminal) : null;
    }

    @Override
    public int terminalTint(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return terminal < 3 ? lineTint(terminal) : ElectricalBlock.super.terminalTint(level, pos, state, terminal);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return terminalAnchor(state, 2 * port);
    }

    /** On the terminal box, L1 at the reader's left when one looks at the maker's plate. */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return Placement.DIRECTIONAL.pixel(state, 12 - 4 * Math.min(2, terminal), 19, 7.5);
    }

    @Override
    public double terminalWidth(BlockState state, int terminal) {
        return 2;
    }

    /** A metal frame round its windings: its earth terminal is on the side of the foot, at the back. */
    @Override
    public double frameRating(BlockState state) {
        return RATED_VOLTAGE;
    }

    @Override
    public Vec3 frameAnchor(BlockState state) {
        return Placement.DIRECTIONAL.pixel(state, 0, 1, 13);
    }

    @Override
    public Class<ThreePhaseMotorBlockEntity> getBlockEntityClass() {
        return ThreePhaseMotorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ThreePhaseMotorBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.THREE_PHASE_MOTOR.get();
    }
}
