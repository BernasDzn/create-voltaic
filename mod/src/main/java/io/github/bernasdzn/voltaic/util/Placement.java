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
package io.github.bernasdzn.voltaic.util;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * How a block sits in the world, and the one place that turns a point of its model into a point
 * of the placed block. Every Voltaic block picks one of these, so terminals, hit boxes, renderers
 * and wrench rotation all agree whatever way the block was placed.
 *
 * <ul>
 *   <li>{@link #HORIZONTAL}: stands on the floor, turns to 4 facings. The model is authored facing
 *       north (its front at z = 0). Property {@code facing} (horizontal).</li>
 *   <li>{@link #DIRECTIONAL}: points any of 6 ways, like Create's motors. Same north-facing model;
 *       up and down tip it about the X axis (blockstate {@code x} = 270 for up, 90 for down).
 *       Property {@code facing} (all six).</li>
 *   <li>{@link #SURFACE}: mounts on a floor, wall or ceiling and turns 4 ways on it. The model is
 *       authored hanging on a wall, its back plate at z = 16 and its front facing north (see
 *       {@link Mount}). Properties {@code face} and {@code facing}. Defaults to the wall.</li>
 *   <li>{@link #SURFACE_FLAT}: like {@link #SURFACE}, but the model is authored lying on the floor
 *       (a knife switch on its slate base), so it defaults to the floor and tips 90 degrees onto a
 *       wall, 180 onto a ceiling.</li>
 *   <li>{@link #UPRIGHT}: stands on a floor, hangs on a wall or from a ceiling, and stays upright
 *       on all three (a horn speaker on its bracket, an oscilloscope on its hook). Each face has its
 *       own model, all authored in the same north-facing frame as {@link #HORIZONTAL}, so a point of
 *       the model lands in the same place whatever the face: only the bracket differs. On a wall the
 *       front faces out of the wall. Properties {@code face} and {@code facing}. Defaults to the
 *       floor, so blocks that were {@link #HORIZONTAL} before load as they stood.</li>
 * </ul>
 */
public enum Placement {
    HORIZONTAL,
    DIRECTIONAL,
    SURFACE,
    SURFACE_FLAT,
    UPRIGHT;

    public static final DirectionProperty HORIZONTAL_FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final EnumProperty<AttachFace> FACE = BlockStateProperties.ATTACH_FACE;

    /** The property that holds the block's facing. */
    public DirectionProperty facingProperty() {
        return this == DIRECTIONAL ? FACING : HORIZONTAL_FACING;
    }

    public Direction facing(BlockState state) {
        return state.getValue(facingProperty());
    }

    public boolean isSurface() {
        return this == SURFACE || this == SURFACE_FLAT;
    }

    /** Whether the block has a {@code face} property: it mounts on a floor, wall or ceiling. */
    public boolean hasFace() {
        return isSurface() || this == UPRIGHT;
    }

    public AttachFace face(BlockState state) {
        return hasFace() ? state.getValue(FACE) : AttachFace.FLOOR;
    }

    /** The default state's orientation: north, and on a wall for surface blocks. */
    public BlockState defaults(BlockState state) {
        state = state.setValue(facingProperty(), Direction.NORTH);
        return switch (this) {
            case SURFACE -> state.setValue(FACE, AttachFace.WALL);
            case SURFACE_FLAT, UPRIGHT -> state.setValue(FACE, AttachFace.FLOOR);
            default -> state;
        };
    }

    // ---- placing ---------------------------------------------------------------------

    /**
     * The orientation for a block placed with {@code context}, front towards the player:
     * a horizontal block faces the player, a directional one points its front at the player
     * (or into the clicked face when sneaking), a surface block hangs on the clicked face.
     */
    public BlockState place(BlockState state, BlockPlaceContext context) {
        Direction look = context.getHorizontalDirection();
        boolean sneak = context.getPlayer() != null && context.getPlayer().isShiftKeyDown();
        return switch (this) {
            case HORIZONTAL -> state.setValue(HORIZONTAL_FACING, sneak ? look : look.getOpposite());
            case DIRECTIONAL -> {
                Direction d = context.getNearestLookingDirection().getOpposite();
                yield state.setValue(FACING, sneak ? d.getOpposite() : d);
            }
            case SURFACE, SURFACE_FLAT -> switch (context.getClickedFace()) {
                case UP -> state.setValue(FACE, AttachFace.FLOOR).setValue(HORIZONTAL_FACING, look.getOpposite());
                case DOWN -> state.setValue(FACE, AttachFace.CEILING).setValue(HORIZONTAL_FACING, look);
                default -> state.setValue(FACE, AttachFace.WALL).setValue(HORIZONTAL_FACING, context.getClickedFace());
            };
            // upright on all three faces: on a floor or ceiling it faces the player, on a wall out of it
            case UPRIGHT -> switch (context.getClickedFace()) {
                case UP, DOWN -> state.setValue(FACE, context.getClickedFace() == Direction.UP ? AttachFace.FLOOR
                    : AttachFace.CEILING).setValue(HORIZONTAL_FACING, sneak ? look : look.getOpposite());
                default -> state.setValue(FACE, AttachFace.WALL).setValue(HORIZONTAL_FACING, context.getClickedFace());
            };
        };
    }

    public BlockState rotate(BlockState state, Rotation rotation) {
        DirectionProperty p = facingProperty();
        return state.setValue(p, rotation.rotate(state.getValue(p)));
    }

    public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(facingProperty())));
    }

    /**
     * The state a wrench click on {@code clickedFace} gives: a horizontal block, or a surface block
     * on a floor or ceiling, turns a quarter clockwise in place; a directional block turns about the
     * clicked face's axis, the way Create's wrench turns its own directional blocks. A block on a
     * wall stays put: turning it would take it off its wall.
     */
    public BlockState wrench(BlockState state, Direction clickedFace) {
        if (hasFace() && state.getValue(FACE) == AttachFace.WALL) {
            return state;
        }
        return switch (this) {
            case HORIZONTAL, SURFACE, SURFACE_FLAT, UPRIGHT ->
                state.setValue(HORIZONTAL_FACING, state.getValue(HORIZONTAL_FACING).getClockWise());
            case DIRECTIONAL -> {
                Direction f = state.getValue(FACING);
                Direction.Axis axis = clickedFace.getAxis();
                Direction next = f.getAxis() == axis ? f.getOpposite() : f.getClockWise(axis);
                yield state.setValue(FACING, next);
            }
        };
    }

    // ---- model space to block space ---------------------------------------------------

    /** A point of the model (block units, 0..1) in the placed block. */
    public Vec3 toBlock(BlockState state, Vec3 p) {
        return switch (this) {
            case HORIZONTAL, UPRIGHT -> Facing.rotate(p, state.getValue(HORIZONTAL_FACING));
            case DIRECTIONAL -> directional(p, state.getValue(FACING));
            case SURFACE -> Mount.rotate(p, state.getValue(FACE), state.getValue(HORIZONTAL_FACING));
            // lift the floor-authored point onto the wall model frame, then mount it
            case SURFACE_FLAT -> Mount.rotate(new Vec3(p.x, p.z, 1 - p.y), state.getValue(FACE),
                state.getValue(HORIZONTAL_FACING));
        };
    }

    /** A point of the model in pixels (0..16), in the placed block, in block units. */
    public Vec3 pixel(BlockState state, double x, double y, double z) {
        return toBlock(state, new Vec3(x / 16, y / 16, z / 16));
    }

    /** Where a point of the placed block is on the model: {@link #toBlock} backwards. */
    public Vec3 toModel(BlockState state, Vec3 p) {
        Vec3 o = toBlock(state, Vec3.ZERO), d = p.subtract(o);
        return new Vec3(d.dot(toBlock(state, new Vec3(1, 0, 0)).subtract(o)), d.dot(toBlock(state, new Vec3(0, 1, 0)).subtract(o)),
            d.dot(toBlock(state, new Vec3(0, 0, 1)).subtract(o)));
    }

    /** A box of the model, in pixels, as it lies in the placed block. */
    public VoxelShape box(BlockState state, double x1, double y1, double z1, double x2, double y2, double z2) {
        Vec3 a = pixel(state, x1, y1, z1);
        Vec3 b = pixel(state, x2, y2, z2);
        return Shapes.box(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z),
            Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z));
    }

    /** The north-facing model point tipped to {@code facing}, as the blockstate's x/y rotation draws it. */
    static Vec3 directional(Vec3 p, Direction facing) {
        return switch (facing) {
            case UP -> new Vec3(p.x, 1 - p.z, p.y);
            case DOWN -> new Vec3(p.x, p.z, 1 - p.y);
            default -> Facing.rotate(p, facing);
        };
    }

    // ---- rendering --------------------------------------------------------------------

    /** Blockstate Y rotation in degrees, as in the generated blockstate files. */
    public int yRot(BlockState state) {
        Direction f = facing(state);
        return f.getAxis().isVertical() ? 0 : Facing.yRot(f);
    }

    /** Blockstate X rotation as a right-handed angle about +X, in radians, for render transforms. */
    public float xRotRadians(BlockState state) {
        return (float) Math.toRadians(-xRot(state));
    }

    /** Blockstate Y rotation as a right-handed angle about +Y, in radians, for render transforms. */
    public float yRotRadians(BlockState state) {
        return (float) Math.toRadians(-yRot(state));
    }

    /** Blockstate X rotation in degrees. */
    public int xRot(BlockState state) {
        return switch (this) {
            case HORIZONTAL, UPRIGHT -> 0;
            case DIRECTIONAL -> switch (state.getValue(FACING)) {
                case UP -> 270;
                case DOWN -> 90;
                default -> 0;
            };
            case SURFACE -> Mount.xRot(state.getValue(FACE));
            case SURFACE_FLAT -> switch (state.getValue(FACE)) {
                case FLOOR -> 0;
                case WALL -> 90;
                case CEILING -> 180;
            };
        };
    }

    /**
     * Shapes cache: one {@link VoxelShape} per state, built from model boxes in pixels.
     * Make one per block in a static field and call {@link #get} from {@code getShape}.
     */
    public static final class ShapeCache {
        private final Placement placement;
        private final double[][] boxes;
        private final Map<BlockState, VoxelShape> cache = new HashMap<>();

        /** @param boxes model boxes in pixels: {x1, y1, z1, x2, y2, z2} each */
        public ShapeCache(Placement placement, double[]... boxes) {
            this.placement = placement;
            this.boxes = boxes;
        }

        public synchronized VoxelShape get(BlockState state) {
            return cache.computeIfAbsent(state, s -> {
                VoxelShape out = Shapes.empty();
                for (double[] b : boxes) {
                    out = Shapes.or(out, placement.box(s, b[0], b[1], b[2], b[3], b[4], b[5]));
                }
                return out.optimize();
            });
        }
    }
}
