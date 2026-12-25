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

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.content.dynamo.FieldTerminals;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import io.github.bernasdzn.voltaic.util.Tunable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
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
 * A shunt-wound DC motor. Its speed follows the supply voltage and sags under load,
 * and the current it draws follows the stress on its kinetic network. Stalled, it
 * draws its locked-rotor current: about twenty times the rating.
 */
public class DcMotorBlock extends DirectionalKineticBlock implements PlacedBlock, IBE<DcMotorBlockEntity>, ElectricalBlock,
    Tunable {
    /** No-load speed at {@link #RATED_VOLTAGE}; twice the voltage gives twice the speed. */
    public static final double RATED_RPM = 128;
    public static final double RATED_VOLTAGE = 120;
    public static final double RATED_CURRENT = 20;
    /** Fraction of the rated voltage lost in the armature at rated current. */
    public static final double COPPER_LOSS = 0.05;
    /** Bearing and brush friction, as a fraction of the rated current. */
    public static final double NO_LOAD_FRACTION = 0.04;
    /** Shunt field: 3% of the input, with a 0.6 s winding. */
    public static final WoundDcMachineDevice.Rating RATING = new WoundDcMachineDevice.Rating(
        RATED_VOLTAGE, RATED_RPM, RATED_CURRENT, COPPER_LOSS, 0.03, 0.6, false);

    private static final Placement.ShapeCache SHAPES =
        new Placement.ShapeCache(Placement.DIRECTIONAL, new double[] {1.25, 0, 1, 14.75, 16, 15});

    public DcMotorBlock(Properties properties) {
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
        return new WoundDcMachineDevice(id, RATING);
    }

    @Override
    public double terminalWidth(BlockState state, int terminal) {
        return terminal < 2 ? 3 : 2;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        // between the two posts on the terminal box (art/tools/kit), or the field posts behind it
        return port == 1 ? Placement.DIRECTIONAL.pixel(state, 8, 17, 11)
            : Placement.DIRECTIONAL.pixel(state, 8, 18, 7.5);
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        if (terminal >= 2) {
            return Placement.DIRECTIONAL.pixel(state, terminal == 2 ? 6 : 10, 17, 11);
        }
        return Placement.DIRECTIONAL.pixel(state, terminal == 0 ? 5.5 : 10.5, 18, 7.5);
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

    /** The shunt field rheostat, while the field terminals are free. */
    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        return getBlockEntityOptional(level, pos).filter(DcMotorBlockEntity::shuntLinked)
            .map(be -> FieldTerminals.dial(false, RATED_VOLTAGE, be.rheostat())).orElse(null);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        FieldTerminals.setRheostat(level, pos, step);
    }

    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return FieldTerminals.label(terminal);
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
