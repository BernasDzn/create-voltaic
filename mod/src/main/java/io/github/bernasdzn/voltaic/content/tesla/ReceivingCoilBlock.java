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
package io.github.bernasdzn.voltaic.content.tesla;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.ReceivingCoilDevice;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.Tunable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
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

/**
 * The foot of a coil that catches what a {@link TeslaCoilBlock Tesla coil} sends. With as many windings on it as the other
 * has, it rings with it, and gives direct current for lamps, machines and batteries, without a wire between the two. The
 * dial is the tap of its pick-up winding: more turns nearby, fewer far away.
 */
public class ReceivingCoilBlock extends Block implements IBE<ReceivingCoilBlockEntity>, ElectricalBlock, PlacedBlock, Tunable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public ReceivingCoilBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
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
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new ReceivingCoilDevice(id);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return placement().pixel(state, 8, 6, 0);
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return placement().pixel(state, terminal == 0 ? 12 : 4, 6, 0);
    }

    @Override
    public Direction terminalDirection(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return isFrameTerminal(state, terminal) ? state.getValue(FACING).getOpposite() : state.getValue(FACING);
    }

    @Override
    public double frameRating(BlockState state) {
        return 240;
    }

    @Override
    public Vec3 frameAnchor(BlockState state) {
        return placement().pixel(state, 8, 6, 16);
    }

    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        return getBlockEntityOptional(level, pos).map(be -> Dial.live(Tunable.title("pickup"), ReceivingCoilDevice.RATIOS.length - 1, be.ratio(),
            i -> Component.translatable("voltaic.tuning.pickup.value", Math.round(ReceivingCoilDevice.RATIOS[i])))).orElse(null);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        withBlockEntityDo(level, pos, be -> be.setRatio(step));
    }

    @Override
    public Class<ReceivingCoilBlockEntity> getBlockEntityClass() {
        return ReceivingCoilBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ReceivingCoilBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.RECEIVING_COIL.get();
    }
}
