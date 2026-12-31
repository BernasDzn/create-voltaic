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
package io.github.bernasdzn.voltaic.content.nuclear;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.RodDriveDevice;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The drive of a bank of control rods, on the lid of a reactor: a magnet that holds them and a motor that draws them out. */
public class RodDriveBlock extends Block implements PlacedBlock, IBE<RodDriveBlockEntity>, ElectricalBlock {
    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.HORIZONTAL, new double[] {1, 0, 1, 15, 4, 15},
        new double[] {3, 4, 3, 13, 16, 13});

    public RodDriveBlock(Properties properties) {
        super(properties);
        registerDefaultState(Placement.HORIZONTAL.defaults(defaultBlockState()));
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
        return Placement.HORIZONTAL.place(defaultBlockState(), context);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return Placement.HORIZONTAL.rotate(state, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(Placement.HORIZONTAL.facing(state)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        IBE.onRemove(state, level, pos, next);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new RodDriveDevice(id);
    }

    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return terminalAnchor(state, 2 * port);
    }

    /** On the strip at its foot, the magnet at the reader's left (art/tools/kit/reactor.py). */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return Placement.HORIZONTAL.pixel(state, new double[] {14, 11, 5, 2}[Math.min(3, terminal)], 5, 1.5);
    }

    @Override
    public Direction terminalDirection(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return Direction.UP;
    }

    @Override
    public double terminalWidth(BlockState state, int terminal) {
        return 2;
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return "voltaic.terminal.rod_drive." + new String[] {"magnet_a", "magnet_b", "motor_out", "motor_in"}[Math.min(3, terminal)];
    }

    @Override
    public int terminalTint(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return terminal == 2 ? TINT_POSITIVE : terminal == 3 ? TINT_NEGATIVE : ElectricalBlock.super.terminalTint(level, pos, state, 0);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** How far out its rods are. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(be -> (int) Math.round(15 * be.out())).orElse(0);
    }

    @Override
    public Class<RodDriveBlockEntity> getBlockEntityClass() {
        return RodDriveBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends RodDriveBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.ROD_DRIVE.get();
    }
}
