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
package io.github.bernasdzn.voltaic.content.television;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * How bright a block is, texel by texel, for a television camera. A server has no textures, so a player's game tells it
 * (see {@link Looks}); until then a block has its shape and the shade a map gives it.
 *
 * @param kind   {@link #NOTHING}, {@link #CUBE} or {@link #VOXELS}
 * @param shades for a cube 16 x 16 for each face, in the order of the directions' numbers; else 16 x 16 x 16 in the
 *               block, y first, then z, then x. 0 is where there is nothing, 1 to 255 from black to white as on a screen
 */
public record BlockLook(byte kind, byte[] shades) {
    public static final byte NOTHING = 0, CUBE = 1, VOXELS = 2;
    public static final BlockLook NONE = new BlockLook(NOTHING, new byte[0]);
    public static final int FACE = 256, CUBE_SIZE = 6 * FACE, VOXELS_SIZE = 4096;

    /** Whether {@code shades} is as long as it should be. */
    public boolean sound() {
        return kind == NOTHING ? shades.length == 0 : kind == CUBE ? shades.length == CUBE_SIZE : kind == VOXELS && shades.length == VOXELS_SIZE;
    }

    /** Where a texel of face {@code side} is in {@link #shades}, for a point of the block in sixteenths. */
    public static int texel(int side, int x, int y, int z) {
        return side * FACE + (side < 2 ? z * 16 + x : side < 4 ? y * 16 + x : y * 16 + z);
    }

    public static int voxel(int x, int y, int z) {
        return y << 8 | z << 4 | x;
    }

    /** What a server can tell by itself. */
    static BlockLook guess(BlockState state) {
        if (state.isAir() || state.getRenderShape() == RenderShape.INVISIBLE && !state.hasBlockEntity()) {
            return NONE;
        }
        try {
            MapColor colour = state.getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            byte shade = (byte) (colour == MapColor.NONE ? 110 : Math.max(1, shade(colour.col >> 16 & 255, colour.col >> 8 & 255, colour.col & 255)));
            VoxelShape shape = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            if (shape.isEmpty()) {
                return NONE;
            }
            if (state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) {
                byte[] all = new byte[CUBE_SIZE];
                java.util.Arrays.fill(all, shade);
                return new BlockLook(CUBE, all);
            }
            byte[] all = new byte[VOXELS_SIZE];
            for (AABB box : shape.toAabbs()) {
                for (int y = from(box.minY); y < to(box.maxY); y++) {
                    for (int z = from(box.minZ); z < to(box.maxZ); z++) {
                        for (int x = from(box.minX); x < to(box.maxX); x++) {
                            all[voxel(x, y, z)] = shade;
                        }
                    }
                }
            }
            return new BlockLook(VOXELS, all);
        } catch (RuntimeException e) {
            return NONE; // a block that can't be asked outside a world
        }
    }

    private static int from(double at) {
        return Math.max(0, Math.min(15, (int) Math.floor(at * 16 + 0.01)));
    }

    private static int to(double at) {
        return Math.max(1, Math.min(16, (int) Math.ceil(at * 16 - 0.01)));
    }

    /** How bright a colour looks to the camera's tube, 0 to 255; it sees green best and red worst. */
    public static int shade(int r, int g, int b) {
        return (r * 66 + g * 150 + b * 40) >> 8;
    }
}
