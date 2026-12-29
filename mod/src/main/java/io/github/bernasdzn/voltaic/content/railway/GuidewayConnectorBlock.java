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
package io.github.bernasdzn.voltaic.content.railway;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.GuidewayConnectorDevice;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Where a maglev track gets its power: stands beside the track, two blocks from its middle, with its shoe on the
 * windings. A {@code maglev cable} joins it to the {@link GuidewayStationBlock power station}.
 */
public class GuidewayConnectorBlock extends Block implements IBE<GuidewayConnectorBlockEntity>, ElectricalBlock, PlacedBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Its leads are longer: beside a slanting track. */
    public static final BooleanProperty FAR = BooleanProperty.create("far");

    public GuidewayConnectorBlock(Properties properties) {
        super(properties);
        registerDefaultState(placement().defaults(defaultBlockState()).setValue(FAR, false));
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FAR);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection());
        Vec3 way = RailNet.towardsTrack(context.getLevel(), context.getClickedPos(), Guideways.REACH, true);
        if (way == null || way.horizontalDistanceSqr() < 0.01) {
            return state;
        }
        // straight ahead a slanting track is farther off than it is at its nearest
        double ahead = way.horizontalDistanceSqr() / Math.max(Math.abs(way.x), Math.abs(way.z));
        return state.setValue(FACING, Direction.getNearest(way.x, 0, way.z)).setValue(FAR, ahead > 2.5);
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
        return placement().box(state, 1, 0, 1, 15, 10, 15);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new GuidewayConnectorDevice(id);
    }

    @Override
    public boolean hasTerminal(BlockState state, int terminal) {
        return terminal == 0;
    }

    @Nullable
    @Override
    public Direction terminalDirection(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return Direction.UP;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return placement().pixel(state, 8, 13, 9);
    }

    @Override
    public int terminalTint(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return TINT_INLINE;
    }

    @Override
    public double terminalWidth(BlockState state, int terminal) {
        return 5;
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return "voltaic.terminal.maglev";
    }

    @Override
    public Class<GuidewayConnectorBlockEntity> getBlockEntityClass() {
        return GuidewayConnectorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends GuidewayConnectorBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.MAGLEV_TRACK_CONNECTOR.get();
    }
}
