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
import io.github.bernasdzn.voltaic.solver.grid.device.GuidewayStationDevice;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.Tunable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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
 * The power station of a maglev guideway: DC goes in at the top, and what drives the train goes out at the back, through
 * a maglev cable to a {@link GuidewayConnectorBlock} at the track, or to several one after the other.
 */
public class GuidewayStationBlock extends Block implements IBE<GuidewayStationBlockEntity>, ElectricalBlock, PlacedBlock, Tunable {
    /** The most that it takes from the line, amps. */
    private static final double[] LINE_AMPS = {10, 16, 25, 40, 60, 80, 100, 125, 160, 200, 250, 300, 400, 500, 600};

    /** The terminal at the back, for the cable to the track. */
    public static final int OUTPUT = 2;
    /** The side with the doors and the meters. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Ready to drive a train. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public GuidewayStationBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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
        return placement().box(state, 0, 0, 0, 16, 16, 16);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new GuidewayStationDevice(id);
    }

    @Override
    @Nullable
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        return getBlockEntityOptional(level, pos).map(be -> Dial.live(Tunable.title("maglev_power_station"), LINE_AMPS.length - 1,
            Dial.nearest(LINE_AMPS, be.lineAmps()), i -> Component.literal((int) LINE_AMPS[i] + " A"))).orElse(null);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        getBlockEntityOptional(level, pos).ifPresent(be -> be.setLineAmps(LINE_AMPS[step]));
    }

    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    @Override
    public boolean hasTerminal(BlockState state, int terminal) {
        return terminal != OUTPUT + 1;
    }

    @Override
    @Nullable
    public String terminalLabel(BlockState state, int terminal) {
        return terminal == OUTPUT ? "voltaic.terminal.maglev" : null;
    }

    @Override
    public double terminalWidth(BlockState state, int terminal) {
        return terminal == OUTPUT ? 5 : 3;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return port == 0 ? placement().pixel(state, 8, 16, 11) : placement().pixel(state, 8, 7, 18);
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return terminal >= OUTPUT ? portAnchor(state, 1) : placement().pixel(state, terminal == 0 ? 4 : 12, 16, 11);
    }

    /** A steel cabinet: its earth terminal is on the side, low down at the back. */
    @Override
    public double frameRating(BlockState state) {
        return GuidewayStationDevice.MOST_VOLTS;
    }

    @Override
    public Vec3 frameAnchor(BlockState state) {
        return placement().pixel(state, 0, 4, 13);
    }

    @Override
    public Class<GuidewayStationBlockEntity> getBlockEntityClass() {
        return GuidewayStationBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends GuidewayStationBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.MAGLEV_POWER_STATION.get();
    }
}
