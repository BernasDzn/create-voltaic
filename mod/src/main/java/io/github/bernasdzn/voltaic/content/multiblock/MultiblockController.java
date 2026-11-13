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
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The block that owns a fixed-shape machine. It is placed as one item; the rest of the
 * machine's space is filled with invisible {@link MachineFrameBlock}s that point back to it.
 * <p>
 * Offsets are given in the north-facing model frame: +x is the model's east (the player's
 * right when looking at the front), +y up, +z towards the back.
 */
public interface MultiblockController {
    /** The machine's blocks other than the controller, as {x, y, z} model-frame offsets in -1..1, -1..1, 0..1. */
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

    /** Fills the machine's space with frame blocks. */
    default void placeFrames(Level level, BlockPos controller, Direction facing, MachineFrameBlock frame) {
        for (int[] o : frameOffsets()) {
            BlockPos p = offset(controller, facing, o[0], o[1], o[2]);
            level.setBlock(p, frame.stateFor(facing, o[0], o[1], o[2]), Block.UPDATE_ALL);
        }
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
