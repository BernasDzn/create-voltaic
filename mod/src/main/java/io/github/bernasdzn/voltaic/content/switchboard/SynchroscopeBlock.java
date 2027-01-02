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
package io.github.bernasdzn.voltaic.content.switchboard;

import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.SynchroscopeDevice;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A synchroscope for paralleling alternators. Its left terminal (port 0) goes to
 * the running bus, its right terminal (port 1) to the incoming machine; wire it
 * across the breaker that will join them. The needle stands still at twelve
 * o'clock when the two are in step, and spins clockwise when the incoming
 * machine runs fast. The comparator output peaks at 15 when they are in phase,
 * so a comparator and a redstone pulse to the breaker make an automatic
 * synchroniser.
 */
public class SynchroscopeBlock extends Block implements IBE<SynchroscopeBlockEntity>, ElectricalBlock, PlacedBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Floor, wall or ceiling; old saves (which had no face) load as a wall. */
    public static final EnumProperty<AttachFace> FACE = Placement.FACE;
    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.SURFACE, new double[] {0.5, 0.5, 11.5, 15.5, 14, 16});

    public SynchroscopeBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.WALL));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE, Placement.TURN);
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
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(SynchroscopeBlockEntity::comparatorLevel).orElse(0);
    }

    @Override
    public Placement placement() {
        return Placement.SURFACE;
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new SynchroscopeDevice(id);
    }


    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    /** The line that runs, and the machine that is to join it. */
    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return switch (terminal) {
            case 0 -> "voltaic.terminal.running_pos";
            case 1 -> "voltaic.terminal.running_neg";
            case 2 -> "voltaic.terminal.incoming_pos";
            default -> "voltaic.terminal.incoming_neg";
        };
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return placement().pixel(state, port == 0 ? 0 : 16, 8, 14.5);
    }

    /** Posts leave the case sideways: running bus on the left, incoming machine on the right, + above -. */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return placement().pixel(state, terminal < 2 ? 0 : 16, terminal % 2 == 0 ? 11 : 5, 14.5);
    }

    @Override
    public Class<SynchroscopeBlockEntity> getBlockEntityClass() {
        return SynchroscopeBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends SynchroscopeBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.SYNCHROSCOPE.get();
    }
}
