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
package io.github.bernasdzn.voltaic.content.multiblock;

import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * An invisible block that fills part of a multiblock machine. The controller's model
 * draws the whole machine; this block gives it collision, forwards clicks, and breaks
 * the machine when broken. Its state records where the controller is.
 */
public class MachineFrameBlock extends Block implements IProxyHoveringInformation, IWrenchable, SpecialBlockItemRequirement {
    /** Set while a machine turns ({@link MultiblockController#turn}): frames it leaves don't break it. */
    static final ThreadLocal<Boolean> TURNING = ThreadLocal.withInitial(() -> false);

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Model-frame offset from the controller, shifted to be non-negative: x+1, y+1, and z, of which 2 stands for -1. */
    public static final IntegerProperty OX = IntegerProperty.create("ox", 0, 2);
    public static final IntegerProperty OY = IntegerProperty.create("oy", 0, 2);
    public static final IntegerProperty OZ = IntegerProperty.create("oz", 0, 2);

    public MachineFrameBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(OX, 1).setValue(OY, 1)
            .setValue(OZ, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OX, OY, OZ);
    }

    public BlockState stateFor(Direction facing, int x, int y, int z) {
        return defaultBlockState().setValue(FACING, facing).setValue(OX, x + 1).setValue(OY, y + 1).setValue(OZ, Math.floorMod(z, 3));
    }

    /** The frame state for offset {@code o} of a machine facing {@code facing}. */
    static BlockState frameState(Level level, Direction facing, int[] o) {
        return ((MachineFrameBlock) io.github.bernasdzn.voltaic.VoltaicBlocks.MACHINE_FRAME.get())
            .stateFor(facing, o[0], o[1], o[2]);
    }

    /** Where this frame block's controller is. */
    public static BlockPos controllerOf(BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        int x = state.getValue(OX) - 1;
        int y = state.getValue(OY) - 1;
        int z = state.getValue(OZ) == 2 ? -1 : state.getValue(OZ);
        Direction east = facing.getClockWise();
        Direction back = facing.getOpposite();
        return pos.relative(east, -x).relative(back, -z).below(y);
    }

    /** For tools: the controller's position if {@code pos} is part of a machine, else {@code pos}. */
    public static BlockPos resolve(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof MachineFrameBlock) {
            BlockPos c = liveController(level, pos, state);
            return c == null ? pos : c;
        }
        return pos;
    }

    @Nullable
    private static BlockPos liveController(BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos c = controllerOf(pos, state);
        return level.getBlockState(c).getBlock() instanceof MultiblockController ? c : null;
    }

    /** A schematicannon prints it for nothing: the machine's own block is the whole machine. */
    @Override
    public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity be) {
        return ItemRequirement.NONE;
    }

    /** Goggles looking at any part of a machine show the controller's readout. */
    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        return resolve(level, pos);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0f;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return liveController(level, pos, state) != null;
    }

    /** Broken in creative, the machine goes without a drop, whichever part of it was hit. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative()) {
            BlockPos c = liveController(level, pos, state);
            if (c != null) {
                level.destroyBlock(c, false, player);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && !TURNING.get()) {
            BlockPos c = liveController(level, pos, state);
            if (c != null) {
                level.destroyBlock(c, true); // breaking any part breaks the machine, dropping it once
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** The wrench works the machine, whichever of its blocks it is used on. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        BlockPos c = liveController(context.getLevel(), context.getClickedPos(), state);
        return c != null && context.getLevel().getBlockState(c).getBlock() instanceof IWrenchable w
            ? w.onWrenched(context.getLevel().getBlockState(c), context)
            : InteractionResult.PASS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        BlockPos c = liveController(context.getLevel(), context.getClickedPos(), state);
        if (c == null || !(context.getLevel().getBlockState(c).getBlock() instanceof IWrenchable w)) {
            return InteractionResult.PASS;
        }
        return w.onSneakWrenched(context.getLevel().getBlockState(c), new UseOnContext(context.getPlayer(),
            context.getHand(), new BlockHitResult(context.getClickLocation(), context.getClickedFace(), c, false)));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        BlockPos c = liveController(level, pos, state);
        return c == null ? ItemStack.EMPTY : level.getBlockState(c).getBlock().getCloneItemStack(level, c,
            level.getBlockState(c));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        BlockPos c = liveController(level, pos, state);
        if (c == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        BlockState cs = level.getBlockState(c);
        return cs.useItemOn(stack, level, player, hand, hit.withPosition(c));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        BlockPos c = liveController(level, pos, state);
        if (c == null) {
            return InteractionResult.PASS;
        }
        return level.getBlockState(c).useWithoutItem(level, player, hit.withPosition(c));
    }
}
