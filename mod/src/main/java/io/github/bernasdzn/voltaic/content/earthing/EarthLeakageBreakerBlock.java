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
package io.github.bernasdzn.voltaic.content.earthing;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.guide.Numbers;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthLeakageBreakerDevice;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.Tunable;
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
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An earth-leakage breaker: line and neutral in on top, out underneath, through one sensing
 * core (see {@link EarthLeakageBreakerDevice}). Use it to throw the toggle; sneak-use while it
 * is on to press the test button (it should trip: that proves it works); hold and drag on
 * it to set its sensitivity to 30, 100 or 300 mA. A comparator reads the residual
 * current as a fraction of the rating, for an alarm.
 */
public class EarthLeakageBreakerBlock extends Block implements IBE<EarthLeakageBreakerBlockEntity>, ElectricalBlock,
    PlacedBlock, Tunable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<AttachFace> FACE = Placement.FACE;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty TRIPPED = BooleanProperty.create("tripped");
    public static final double RATED_VOLTS = 240;

    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.SURFACE,
        new double[] {1, 0, 6, 15, 16, 16});

    public EarthLeakageBreakerBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.WALL)
            .setValue(OPEN, true).setValue(TRIPPED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE, OPEN, TRIPPED, Placement.TURN);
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
        if (!(grid.device(pos) instanceof EarthLeakageBreakerDevice rcd)) {
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown() && rcd.isClosed()) {
            // the test button: held for a few ticks
            rcd.setTest(true);
            if (level.getBlockEntity(pos) instanceof EarthLeakageBreakerBlockEntity be) {
                be.releaseTestIn(4);
            }
            level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.5f, 1.4f);
            return InteractionResult.SUCCESS;
        }
        setClosed(serverLevel, pos, state, !rcd.isClosed(), rcd);
        return InteractionResult.SUCCESS;
    }

    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        double[] s = EarthLeakageBreakerDevice.SENSITIVITIES;
        return getBlockEntityOptional(level, pos).map(be -> Dial.onRelease(Tunable.title("breaker"), s.length - 1,
            Dial.nearest(s, be.sensitivity()), i -> Component.literal(Numbers.of(s[i], "A")))).orElse(null);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        LevelGrid grid = LevelGrid.get(level);
        if (grid.device(pos) instanceof EarthLeakageBreakerDevice rcd) {
            EarthLeakageBreakerDevice fresh = new EarthLeakageBreakerDevice(rcd.id(), RATED_VOLTS,
                EarthLeakageBreakerDevice.SENSITIVITIES[step], rcd.isClosed());
            fresh.restore(rcd.isClosed(), rcd.isTripped());
            grid.replaceDevice(fresh);
        }
    }

    public static void setClosed(ServerLevel level, BlockPos pos, BlockState state, boolean closed,
                          EarthLeakageBreakerDevice rcd) {
        rcd.setClosed(closed);
        level.setBlock(pos, state.setValue(OPEN, !closed).setValue(TRIPPED, false), Block.UPDATE_ALL);
        level.playSound(null, pos, closed ? SoundEvents.IRON_TRAPDOOR_CLOSE : SoundEvents.IRON_TRAPDOOR_OPEN,
            SoundSource.BLOCKS, 0.8f, closed ? 1.1f : 1.3f);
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
        return getBlockEntityOptional(level, pos).map(EarthLeakageBreakerBlockEntity::comparatorLevel).orElse(0);
    }

    @Override
    public Placement placement() {
        return Placement.SURFACE;
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new EarthLeakageBreakerDevice(id, RATED_VOLTS, EarthLeakageBreakerDevice.SENSITIVITIES[0],
            !state.getValue(OPEN));
    }

    /** Port 0: line (+) and neutral (-) in, on top. Port 1: line and neutral out, underneath. */
    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return port == 0 ? placement().pixel(state, 8, 16, 12.5) : placement().pixel(state, 8, 0, 12.5);
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        double x = terminal % 2 == 0 ? 5.5 : 10.5;
        return terminal / 2 == 0 ? placement().pixel(state, x, 16, 12.5) : placement().pixel(state, x, 0, 12.5);
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return switch (terminal) {
            case 0 -> "voltaic.terminal.line_in";
            case 1 -> "voltaic.terminal.neutral_in";
            case 2 -> "voltaic.terminal.line_out";
            default -> "voltaic.terminal.neutral_out";
        };
    }

    @Override
    public Class<EarthLeakageBreakerBlockEntity> getBlockEntityClass() {
        return EarthLeakageBreakerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends EarthLeakageBreakerBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.EARTH_LEAKAGE_BREAKER.get();
    }
}
