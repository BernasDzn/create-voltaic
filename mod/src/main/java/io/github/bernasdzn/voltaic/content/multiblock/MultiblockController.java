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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The block that owns a fixed-shape machine. It is placed as one item; the rest of the
 * machine's space is filled with invisible {@link MachineFrameBlock}s that point back to it.
 * <p>
 * Offsets are given in the north-facing model frame: +x is the model's east (the player's
 * right when looking at the front), +y up, +z towards the back.
 * <p>
 * Machines stand on the floor; the wrench turns a whole machine a quarter clockwise about its
 * controller ({@link #wrenchTurn}), wires and all, when the space it turns into is free.
 */
public interface MultiblockController {
    /** The machine's blocks other than the controller, as {x, y, z} model-frame offsets in -1..1 (y up to 3). */
    List<int[]> frameOffsets();

    /** The controller's facing (the side the machine's front looks at). */
    Direction facing(BlockState state);

    /** World offset of a model-frame offset for a machine facing {@code facing}. */
    static BlockPos offset(BlockPos controller, Direction facing, int x, int y, int z) {
        Direction east = facing.getClockWise();
        Direction back = facing.getOpposite();
        return controller.relative(east, x).relative(back, z).above(y);
    }

    /** Whether every frame position around {@code controller} can take a block. */
    default boolean hasRoom(LevelReader level, BlockPos controller, Direction facing) {
        for (int[] o : frameOffsets()) {
            BlockPos p = offset(controller, facing, o[0], o[1], o[2]);
            if (!level.getBlockState(p).canBeReplaced() || level.isOutsideBuildHeight(p)) {
                return false;
            }
        }
        return true;
    }

    /** What stands at offset {@code o}: a plain frame block, unless the machine has a use for more. */
    default BlockState frame(Direction facing, int[] o) {
        return io.github.bernasdzn.voltaic.VoltaicBlocks.MACHINE_FRAME.get().stateFor(facing, o[0], o[1], o[2]);
    }

    /** Fills the machine's space with frame blocks. */
    default void placeFrames(Level level, BlockPos controller, Direction facing, MachineFrameBlock plain) {
        for (int[] o : frameOffsets()) {
            BlockPos p = offset(controller, facing, o[0], o[1], o[2]);
            level.setBlock(p, frame(facing, o), Block.UPDATE_ALL);
        }
    }

    /** {@code state} turned to face {@code facing}. */
    default BlockState withFacing(BlockState state, Direction facing) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
    }

    /**
     * A wrench click on the machine (its controller or any frame block): turns it a quarter
     * clockwise seen from above, if it has room. Wires stay on their posts, which turn with it.
     */
    default InteractionResult wrenchTurn(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = MachineFrameBlock.resolve(level, context.getClickedPos());
        state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof MultiblockController)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!turn(level, pos, state)) {
            if (context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(Component.translatable("voltaic.multiblock.no_room_to_turn")
                    .withStyle(ChatFormatting.RED), true);
            }
            return InteractionResult.FAIL;
        }
        level.playSound(null, pos, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.3f, 1.4f);
        return InteractionResult.SUCCESS;
    }

    /**
     * Turns the machine at {@code controller} a quarter clockwise about its controller. False (and
     * nothing changes) if a block other than its own frames is in the way of where it turns to.
     */
    default boolean turn(Level level, BlockPos controller, BlockState state) {
        Direction facing = facing(state);
        Direction next = facing.getClockWise();
        Set<BlockPos> own = new HashSet<>();
        for (int[] o : frameOffsets()) {
            BlockPos p = offset(controller, facing, o[0], o[1], o[2]);
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof MachineFrameBlock && controller.equals(MachineFrameBlock.controllerOf(p, s))) {
                own.add(p);
            }
        }
        Set<BlockPos> wanted = new HashSet<>();
        for (int[] o : frameOffsets()) {
            BlockPos p = offset(controller, next, o[0], o[1], o[2]);
            if (level.isOutsideBuildHeight(p) || !own.contains(p) && !level.getBlockState(p).canBeReplaced()) {
                return false;
            }
            wanted.add(p);
        }
        BlockState turned = withFacing(state, next);
        MachineFrameBlock.TURNING.set(true);
        try {
            // frames the machine leaves go without breaking it; the rest are rewritten in place
            for (BlockPos p : own) {
                if (!wanted.contains(p)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
            if (level.getBlockEntity(controller) instanceof KineticBlockEntity) {
                KineticBlockEntity.switchToBlockState(level, controller, turned);
            } else {
                level.setBlock(controller, turned, Block.UPDATE_ALL);
            }
            for (int[] o : frameOffsets()) {
                BlockPos p = offset(controller, next, o[0], o[1], o[2]);
                level.setBlock(p, frame(next, o), Block.UPDATE_ALL);
            }
        } finally {
            MachineFrameBlock.TURNING.set(false);
        }
        return true;
    }

    /** Clears the frame blocks that belong to the controller at {@code controller}. */
    default void removeFrames(Level level, BlockPos controller, Direction facing) {
        List<BlockPos> frames = new ArrayList<>();
        for (int[] o : frameOffsets()) {
            BlockPos p = offset(controller, facing, o[0], o[1], o[2]);
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof MachineFrameBlock && controller.equals(MachineFrameBlock.controllerOf(p, s))) {
                frames.add(p);
            }
        }
        for (BlockPos p : frames) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
    }
}
