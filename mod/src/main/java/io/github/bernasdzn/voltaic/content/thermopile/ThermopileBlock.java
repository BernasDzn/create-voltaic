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
package io.github.bernasdzn.voltaic.content.thermopile;

import com.simibubi.create.AllItems;
import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.ThermopileDevice;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.Tunable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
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
 * A thermopile: it turns the heat that flows from its hot plate, underneath, to its fins into DC,
 * with nothing that moves (see {@link ThermopileDevice}). What it stands on and what is round it
 * are its fuel and its cooling ({@link HeatContacts}).
 *
 * <p>Hold and drag on it to join its two sections in parallel, for 12 V, or in series, for 24 V.
 * Cells that got too hot ({@link #BURNT}) are replaced by using zinc ingots on it.
 */
public class ThermopileBlock extends Block implements IBE<ThermopileBlockEntity>, ElectricalBlock, PlacedBlock, Tunable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Whether the two sections are in series. */
    public static final BooleanProperty SERIES = BooleanProperty.create("series");
    public static final BooleanProperty BURNT = BooleanProperty.create("burnt");

    /** Zinc ingots a new set of cells takes. */
    public static final int REPAIR_ZINC = 2;

    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.HORIZONTAL,
        new double[] {0, 0, 0, 16, 2, 16}, new double[] {1, 2, 1, 15, 14, 15});

    public ThermopileBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(SERIES, false)
            .setValue(BURNT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SERIES, BURNT);
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return placement().place(defaultBlockState(), context)
            .setValue(BURNT, ThermopileItem.wear(context.getItemInHand()) >= 1);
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

    // ---- the circuit ----------------------------------------------------------------

    @Override
    public Device createDevice(long id, BlockState state) {
        return new ThermopileDevice(id, state.getValue(SERIES));
    }

    /** The posts on the bridge across the fins (art/tools/create_style/gen_thermopile.py). */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return placement().pixel(state, terminal == 0 ? 4 : 12, 16.25, 8);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return placement().pixel(state, 8, 15, 8);
    }

    // ---- by hand --------------------------------------------------------------------

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (stack.is(AllItems.ZINC_INGOT.get())) {
            ThermopileBlockEntity pile = getBlockEntity(level, pos);
            if (pile == null || !state.getValue(BURNT) && pile.wear() < ThermopileBlockEntity.WORTH_MENDING) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            if (!level.isClientSide) {
                if (!player.getAbilities().instabuild && stack.getCount() < REPAIR_ZINC) {
                    player.displayClientMessage(Component.translatable("voltaic.thermopile.needs_zinc", REPAIR_ZINC), true);
                } else {
                    stack.consume(REPAIR_ZINC, player);
                    pile.mend();
                    level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.4f, 1.6f);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** Set when the hand lets go: twice the voltage is no harm to the pile, but may be to what hangs on it. */
    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        return Dial.onRelease(Tunable.title("thermopile"), 1, state.getValue(SERIES) ? 1 : 0,
            i -> Component.translatable(i == 1 ? "voltaic.tuning.thermopile.series" : "voltaic.tuning.thermopile.parallel"));
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        boolean series = step == 1;
        level.setBlock(pos, state.setValue(SERIES, series), Block.UPDATE_ALL);
        if (LevelGrid.get(level).device(pos) instanceof ThermopileDevice pile) {
            pile.setSeries(series);
        }
        level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.6f, series ? 1.2f : 0.9f);
    }

    // ---- what it shows --------------------------------------------------------------

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** How hot the hot plate is: 15 is too hot. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(ThermopileBlockEntity::comparatorLevel).orElse(0);
    }

    /** Cells that are losing their zinc smoke. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        ThermopileBlockEntity pile = getBlockEntity(level, pos);
        if (pile == null || pile.hotTemperature() < ThermopileBlockEntity.TOO_HOT) {
            return;
        }
        for (int i = 0; i < 2; i++) {
            Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            double along = random.nextDouble() - 0.5;
            level.addParticle(random.nextInt(3) == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE,
                pos.getX() + 0.5 + side.getStepX() * 0.48 + side.getStepZ() * along * 0.8, pos.getY() + 0.2,
                pos.getZ() + 0.5 + side.getStepZ() * 0.48 + side.getStepX() * along * 0.8, 0, 0.03, 0);
        }
        if (random.nextInt(3) == 0) {
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.LAVA_EXTINGUISH,
                SoundSource.BLOCKS, 0.25f, 1.6f + 0.4f * random.nextFloat(), false);
        }
    }

    @Override
    public Class<ThermopileBlockEntity> getBlockEntityClass() {
        return ThermopileBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ThermopileBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.THERMOPILE.get();
    }
}
