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
package io.github.bernasdzn.voltaic.content.radio;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.content.wire.WireConnectorBlockEntity;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.JunctionDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A one-terminal radio fitting: the aerial insulator, whose eye holds aerial wire up in the air
 * (on a mast top, a floor, a wall or a ceiling, see {@link AerialInsulatorBlock}), and the earth
 * stake, driven into the ground,
 * that gives a station its earth. Electrically each is a junction where wires meet; what
 * they mean to radio is read from how they are wired (see {@link AerialScan}).
 */
public class RadioJunctionBlock extends Block implements IBE<WireConnectorBlockEntity>, ElectricalBlock,
        SimpleWaterloggedBlock {
    /** Stakes go into wet ground by rivers and marshes; water must not wash them away. */
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private final VoxelShape shape;
    private final Vec3 anchor;
    private final boolean earth;

    protected RadioJunctionBlock(Properties properties, VoxelShape shape, Vec3 anchor, boolean earth) {
        super(properties);
        this.shape = shape;
        this.anchor = anchor;
        this.earth = earth;
        registerDefaultState(defaultBlockState().setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return wet(defaultBlockState(), context);
    }

    /** {@code state}, waterlogged if it is being placed in water. */
    protected static BlockState wet(BlockState state, BlockPlaceContext context) {
        return state.setValue(WATERLOGGED,
            context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER);
    }

    /** Keeps the water flowing around a waterlogged fitting. */
    protected static void flow(BlockState state, LevelAccessor level, BlockPos pos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    /** A porcelain aerial insulator: wire eye at (8, 13, 8) px, mounted on any face. */
    public static RadioJunctionBlock insulator(Properties p) {
        return new AerialInsulatorBlock(p);
    }

    /** A copper earth stake: clamp post at (8, 8, 8) px. It only goes into the ground. */
    public static RadioJunctionBlock earthStake(Properties p) {
        return new RadioJunctionBlock(p, box(5, 0, 5, 11, 8, 11), new Vec3(0.5, 0.5, 0.5), true);
    }

    public boolean isEarthStake() {
        return earth;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return AerialMastBlock.holdsUp(level, pos.below());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.DOWN && !canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        flow(state, level, pos);
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return isEarthStake() ? new io.github.bernasdzn.voltaic.solver.grid.device.EarthElectrodeDevice(id)
            : new JunctionDevice(id);
    }

    @Override
    public boolean hasTerminal(BlockState state, int terminal) {
        return terminal == 0;
    }

    @Override
    public net.minecraft.core.Direction terminalDirection(BlockGetter level, net.minecraft.core.BlockPos pos, BlockState state, int terminal) {
        return isEarthStake() ? net.minecraft.core.Direction.UP : null; // an insulator has the wire tied round it
    }

    @Override
    public double terminalWidth(BlockState state, int terminal) {
        return isEarthStake() ? 3 : 5;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return anchor;
    }

    @Override
    public int terminalTint(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return isEarthStake() ? 0x6E9E4A : 0xD9A441;
    }

    @Override
    public Class<WireConnectorBlockEntity> getBlockEntityClass() {
        return WireConnectorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends WireConnectorBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.RADIO_JUNCTION.get();
    }
}
