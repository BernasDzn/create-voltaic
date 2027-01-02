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
package io.github.bernasdzn.voltaic.content.surge;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.guide.Numbers;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.ArresterDevice;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.Tunable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * A surge arrester: between each wire of a line and earth a stack of discs that insulates at the
 * line's voltage and conducts far above it, so that lightning goes down the earth wire instead of
 * through what the line feeds (see {@link ArresterDevice}). Hold and drag on it to set the voltage
 * it is for; use varistors on it to renew its discs. A comparator reads how much is left of them.
 */
public class SurgeArresterBlock extends Block implements IBE<SurgeArresterBlockEntity>, ElectricalBlock, PlacedBlock, Tunable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<AttachFace> FACE = Placement.FACE;
    public static final BooleanProperty SPENT = BooleanProperty.create("spent");
    public static final double DEFAULT_RATING = 120;
    /** Varistor discs that go into its two stacks. */
    public static final int DISCS = 4;

    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.SURFACE, new double[] {1, 0, 5, 15, 16, 16});

    public SurgeArresterBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.WALL).setValue(SPENT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE, SPENT, Placement.TURN);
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
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (!stack.is(VoltaicItems.VARISTOR.get())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level instanceof ServerLevel server && LevelGrid.get(server).device(pos) instanceof ArresterDevice a) {
            if (!(a.wear() > 0)) {
                player.displayClientMessage(Component.translatable("voltaic.arrester.sound").withStyle(ChatFormatting.GRAY), true);
            } else if (stack.getCount() < DISCS && !player.getAbilities().instabuild) {
                player.displayClientMessage(Component.translatable("voltaic.arrester.discs", DISCS).withStyle(ChatFormatting.RED), true);
            } else {
                LevelGrid.get(server).replaceDevice(a.renewed(a.rating()));
                level.setBlock(pos, state.setValue(SPENT, false), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8f, 1.4f);
                stack.consume(DISCS, player);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        double[] r = ArresterDevice.RATINGS;
        return getBlockEntityOptional(level, pos).map(be -> Dial.onRelease(Tunable.title("surge_arrester"), r.length - 1,
            Dial.nearest(r, be.rating()), i -> Component.literal(Numbers.of(r[i], "V")))).orElse(null);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        LevelGrid grid = LevelGrid.get(level);
        if (grid.device(pos) instanceof ArresterDevice a) {
            grid.replaceDevice(setFor(a, ArresterDevice.RATINGS[step]));
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.6f, 1.6f);
            getBlockEntityOptional(level, pos).ifPresent(SurgeArresterBlockEntity::refresh);
        }
    }

    /** The same arrester, as worn as it is, set for {@code volts}. */
    public static ArresterDevice setFor(ArresterDevice a, double volts) {
        ArresterDevice fresh = a.renewed(volts);
        for (int p = 0; p < ArresterDevice.POLES; p++) {
            fresh.restore(p, a.stack(p), a.wear(p), a.temperature(p));
        }
        return fresh;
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
        return getBlockEntityOptional(level, pos).map(SurgeArresterBlockEntity::comparatorLevel).orElse(0);
    }

    @Override
    public Placement placement() {
        return Placement.SURFACE;
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new ArresterDevice(id, DEFAULT_RATING);
    }

    // ---- terminals: the line's two wires on top (0 and 1), earth at the side (2) ----------------

    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    @Override
    public boolean hasTerminal(BlockState state, int terminal) {
        return terminal < 3;
    }

    @Override
    public boolean inlineTerminal(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return false;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return port == 0 ? placement().pixel(state, 8, 16, 10) : placement().pixel(state, 1, 3, 10);
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return terminal > 1 ? portAnchor(state, 1) : placement().pixel(state, terminal == 0 ? 5 : 11, 16, 10);
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return terminal > 1 ? "voltaic.terminal.earth" : terminal == 0 ? "voltaic.terminal.line_a" : "voltaic.terminal.line_b";
    }

    @Override
    public int terminalTint(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return terminal > 1 ? TINT_EARTH : terminal == 0 ? TINT_POSITIVE : TINT_NEGATIVE;
    }

    @Override
    public Class<SurgeArresterBlockEntity> getBlockEntityClass() {
        return SurgeArresterBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends SurgeArresterBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.SURGE_ARRESTER.get();
    }
}
