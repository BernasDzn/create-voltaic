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

import io.github.bernasdzn.voltaic.guide.Numbers;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.Tunable;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.BreakerDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An air circuit breaker on a brass panel: an inline switch (line studs on top,
 * load bars below) that opens itself on overcurrent and can be closed again,
 * unlike a fuse. Use it to throw the lever; hold and drag on it to change the trip
 * setting. A redstone pulse energises the closing coil, so a synchroscope's
 * comparator can close it automatically when the machines are in phase.
 */
public class CircuitBreakerBlock extends Block implements IBE<CircuitBreakerBlockEntity>, ElectricalBlock, PlacedBlock,
    Tunable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Floor, wall or ceiling; old saves (which had no face) load as a wall. */
    public static final EnumProperty<AttachFace> FACE = Placement.FACE;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty TRIPPED = BooleanProperty.create("tripped");
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    /** Trip settings in amps. */
    public static final double[] RATINGS = {10, 20, 40, 60, 100, 160};
    public static final double DEFAULT_RATING = 60;

    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.SURFACE, new double[] {1, 0, 6, 15, 16, 16});

    public CircuitBreakerBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.WALL).setValue(OPEN, true)
            .setValue(TRIPPED, false).setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE, OPEN, TRIPPED, POWERED, Placement.TURN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return placement().place(defaultBlockState(), context)
            .setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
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
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        LevelGrid grid = LevelGrid.get(serverLevel);
        if (!(grid.device(pos) instanceof BreakerDevice breaker)) {
            return InteractionResult.SUCCESS;
        }
        setClosed(serverLevel, pos, state, !breaker.isClosed(), breaker);
        return InteractionResult.SUCCESS;
    }

    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        return getBlockEntityOptional(level, pos).map(be -> Dial.onRelease(Tunable.title("breaker"), RATINGS.length - 1,
            Dial.nearest(RATINGS, be.rating()), i -> Component.literal(Numbers.of(RATINGS[i], "A")))).orElse(null);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        LevelGrid grid = LevelGrid.get(level);
        if (grid.device(pos) instanceof BreakerDevice breaker) {
            BreakerDevice fresh = new BreakerDevice(breaker.id(), RATINGS[step], breaker.isClosed());
            fresh.restore(breaker.isClosed(), breaker.isTripped(), 0);
            grid.replaceDevice(fresh);
        }
    }

    public static void setClosed(ServerLevel level, BlockPos pos, BlockState state, boolean closed, BreakerDevice breaker) {
        breaker.setClosed(closed);
        level.setBlock(pos, state.setValue(OPEN, !closed).setValue(TRIPPED, false), Block.UPDATE_ALL);
        level.playSound(null, pos, closed ? SoundEvents.IRON_TRAPDOOR_CLOSE : SoundEvents.IRON_TRAPDOOR_OPEN,
            SoundSource.BLOCKS, 1.0f, closed ? 0.7f : 0.9f);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from,
                                   boolean moving) {
        boolean powered = level.hasNeighborSignal(pos);
        if (powered == state.getValue(POWERED)) {
            return;
        }
        level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
        // the closing coil acts on the rising edge
        if (powered && state.getValue(OPEN) && level instanceof ServerLevel serverLevel
            && LevelGrid.get(serverLevel).device(pos) instanceof BreakerDevice breaker) {
            setClosed(serverLevel, pos, state.setValue(POWERED, true), true, breaker);
        }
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
        return getBlockEntityOptional(level, pos).map(CircuitBreakerBlockEntity::comparatorLevel).orElse(0);
    }

    @Override
    public Placement placement() {
        return Placement.SURFACE;
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new BreakerDevice(id, DEFAULT_RATING, !state.getValue(OPEN));
    }

    /** Port 0: the line post on top. Port 1: the load post underneath. */

    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    /** An inline device: line and load terminals only. */
    @Override
    public boolean hasTerminal(BlockState state, int terminal) {
        return terminal % 2 == 0;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return port == 0 ? placement().pixel(state, 8, 16, 12.5) : placement().pixel(state, 8, 0, 10.5);
    }

    @Override
    public Class<CircuitBreakerBlockEntity> getBlockEntityClass() {
        return CircuitBreakerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CircuitBreakerBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.CIRCUIT_BREAKER.get();
    }
}
