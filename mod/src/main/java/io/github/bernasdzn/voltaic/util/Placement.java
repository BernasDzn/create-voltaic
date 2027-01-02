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

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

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
 *   <li>{@link #HANGING}: on any of six faces, {@code facing} away from it, and turned a quarter at a
 *       time about that way by {@link #TURN}. The model hangs from a ceiling (a lamp). Blockstate:
 *       up {@code x} = 180, south 90, west 90 and {@code y} = 90, north 180, east 270.</li>
 *   <li>{@link #STANDING}: the same, with the model standing on a floor (a wire connector).
 *       Blockstate: down {@code x} = 180, north 90, east 90 and {@code y} = 90, south 180, west 270.</li>
 *   <li>{@link #MAGNET}: like {@link #HANGING}, except that it points up in a model of its own, and
 *       needs nothing to hang on, so the wrench tips it over whichever side is clicked.</li>
 * </ul>
 *
 * <p>A surface block may have a {@link #TURN} too: how far it is turned on its wall. (On a floor or
 * ceiling its facing says that.) A blockstate file can't draw these turns on a wall, so there they
 * have models of their own, {@code _turn1} to {@code _turn3}, made by art/tools/kit/turns.py.
 */
public enum Placement {
    HORIZONTAL,
    DIRECTIONAL,
    SURFACE,
    SURFACE_FLAT,
    UPRIGHT,
    HANGING,
    STANDING,
    MAGNET;

    public static final DirectionProperty HORIZONTAL_FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final EnumProperty<AttachFace> FACE = BlockStateProperties.ATTACH_FACE;
    /** Quarter turns on the spot, 0 for blocks from before there were any. */
    public static final IntegerProperty TURN = IntegerProperty.create("turn", 0, 3);
    /** For a block that is the same again after half a turn. */
    public static final IntegerProperty HALF_TURN = IntegerProperty.create("turn", 0, 1);

    /** The property that holds the block's facing. */
    public DirectionProperty facingProperty() {
        return this == DIRECTIONAL || turnsAnywhere() ? FACING : HORIZONTAL_FACING;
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

    /** Whether the block goes on any of six faces and has a {@link #TURN} on all of them. */
    public boolean turnsAnywhere() {
        return this == HANGING || this == STANDING || this == MAGNET;
    }

    private static IntegerProperty turnProperty(BlockState state) {
        return state.hasProperty(TURN) ? TURN : state.hasProperty(HALF_TURN) ? HALF_TURN : null;
    }

    /** Quarter turns on the spot; 0 where they mean nothing (a surface block that isn't on a wall). */
    public int turn(BlockState state) {
        IntegerProperty p = turnProperty(state);
        return p == null || isSurface() && state.getValue(FACE) != AttachFace.WALL ? 0 : state.getValue(p);
    }

    private static BlockState withTurn(BlockState state, int turn) {
        IntegerProperty p = turnProperty(state);
        return p == null ? state : state.setValue(p, Math.floorMod(turn, p == HALF_TURN ? 2 : 4));
    }

    public AttachFace face(BlockState state) {
        return hasFace() ? state.getValue(FACE) : AttachFace.FLOOR;
    }

    /** The default state's orientation: north, and on a wall for surface blocks. */
    public BlockState defaults(BlockState state) {
        state = state.setValue(facingProperty(), Direction.NORTH);
        return switch (this) {
            case HANGING, MAGNET -> state.setValue(FACING, Direction.DOWN);
            case STANDING -> state.setValue(FACING, Direction.UP);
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
            // away from the clicked face, + on the player's left and - on the right; a magnet has its
            // terminals on the player's side, and on a wall as the model has them
            case HANGING, STANDING, MAGNET -> {
                Direction facing = this == MAGNET && sneak ? context.getClickedFace().getOpposite() : context.getClickedFace();
                state = withTurn(state.setValue(FACING, facing), 0);
                boolean wall = facing.getAxis().isHorizontal();
                if (this == MAGNET) {
                    yield wall ? state : turned(state, facing, look.getOpposite());
                }
                yield turned(state, facing, (wall ? facing.getOpposite() : look).getClockWise());
            }
        };
    }

    /**
     * Which way the side of a {@link #turnsAnywhere} block points that tells its turns apart: along its
     * terminals from + to &minus;, or for a magnet the side the terminals are on.
     */
    private Direction side(BlockState state) {
        Vec3 d = toBlock(state, this == MAGNET ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0)).subtract(toBlock(state, Vec3.ZERO));
        return Direction.getNearest(d.x, d.y, d.z);
    }

    /** {@code state} pointing {@code facing}, turned so that its {@link #side} points {@code side}. */
    private BlockState turned(BlockState state, Direction facing, Direction side) {
        for (int t = 0; t < 4; t++) {
            BlockState s = withTurn(state.setValue(FACING, facing), t);
            if (side(s) == side) {
                return s;
            }
        }
        throw new IllegalArgumentException(this + " can't point " + facing + " with its side " + side);
    }

    public BlockState rotate(BlockState state, Rotation rotation) {
        if (turnsAnywhere()) {
            return turned(state, rotation.rotate(state.getValue(FACING)), rotation.rotate(side(state)));
        }
        DirectionProperty p = facingProperty();
        return state.setValue(p, rotation.rotate(state.getValue(p)));
    }

    public BlockState mirror(BlockState state, Mirror mirror) {
        if (turnsAnywhere()) {
            return turned(state, mirror.mirror(state.getValue(FACING)), mirror.mirror(side(state)));
        }
        BlockState there = rotate(state, mirror.getRotation(state.getValue(facingProperty())));
        return mirror == Mirror.NONE ? there : withTurn(there, -turn(state)); // (left and right change places on a wall)
    }

    /**
     * The state a wrench click on {@code clickedFace} gives: a horizontal block, or a surface block
     * on a floor or ceiling, turns a quarter clockwise in place; a directional block turns about the
     * clicked face's axis, the way Create's wrench turns its own directional blocks. What hangs flat
     * on a wall, and a lamp or connector wherever it is, turns clockwise on the spot, as one looks at
     * its front. A magnet turns clockwise about the clicked side. An upright block on a wall stays
     * put: turning it would take it off its wall.
     */
    public BlockState wrench(BlockState state, Direction clickedFace) {
        if (hasFace() && state.getValue(FACE) == AttachFace.WALL) {
            return withTurn(state, turn(state) + 1); // (the same state if it has no turn)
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
            case HANGING -> withTurn(state, turn(state) - 1); // (one looks at it from the underside of the model)
            case STANDING -> withTurn(state, turn(state) + 1);
            case MAGNET -> {
                Direction f = state.getValue(FACING), s = side(state);
                for (int i = clickedFace.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 3; i > 0; i--) {
                    f = f.getClockWise(clickedFace.getAxis());
                    s = s.getClockWise(clickedFace.getAxis());
                }
                yield turned(state, f, s);
            }
        };
    }

    // ---- model space to block space ---------------------------------------------------

    /** A point of the model (block units, 0..1) in the placed block. */
    public Vec3 toBlock(BlockState state, Vec3 p) {
        int turn = turn(state);
        return switch (this) {
            case HORIZONTAL, UPRIGHT -> Facing.rotate(p, state.getValue(HORIZONTAL_FACING));
            case DIRECTIONAL -> directional(p, state.getValue(FACING));
            case SURFACE -> {
                for (int i = 0; i < turn; i++) { // clockwise, as one looks at its front
                    p = new Vec3(1 - p.y, p.x, p.z);
                }
                yield Mount.rotate(p, state.getValue(FACE), state.getValue(HORIZONTAL_FACING));
            }
            // lift the floor-authored point onto the wall model frame, then mount it
            case SURFACE_FLAT -> {
                p = spin(p, turn);
                yield Mount.rotate(new Vec3(p.x, p.z, 1 - p.y), state.getValue(FACE), state.getValue(HORIZONTAL_FACING));
            }
            case HANGING -> hung(spin(p, turn), state.getValue(FACING));
            case STANDING -> stood(spin(p, turn), state.getValue(FACING));
            case MAGNET -> state.getValue(FACING) == Direction.UP ? spin(p, turn) : hung(spin(p, turn), state.getValue(FACING));
        };
    }

    /** {@code turn} quarters about the vertical, clockwise from above. */
    private static Vec3 spin(Vec3 p, int turn) {
        return Facing.rotate(p, Direction.from2DDataValue(Direction.NORTH.get2DDataValue() + turn));
    }

    /** A point of a model hanging from a ceiling, pointing {@code facing} instead of down. */
    public static Vec3 hung(Vec3 p, Direction facing) {
        return switch (facing) {
            case DOWN -> p;
            case UP -> new Vec3(p.x, 1 - p.y, 1 - p.z);
            default -> Facing.rotate(new Vec3(p.x, p.z, 1 - p.y), facing.getOpposite()); // tipped to the south, then turned
        };
    }

    /** A point of a model standing on a floor, pointing {@code facing} instead of up. */
    public static Vec3 stood(Vec3 p, Direction facing) {
        return switch (facing) {
            case UP -> p;
            case DOWN -> new Vec3(p.x, 1 - p.y, 1 - p.z);
            default -> Facing.rotate(new Vec3(p.x, p.z, 1 - p.y), facing); // tipped to the north, then turned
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

    /** The whole turn from the model to the placed block, about the block's middle, for render transforms. */
    public Quaternionf rotation(BlockState state) {
        Vec3 o = toBlock(state, Vec3.ZERO);
        return new Matrix3f(toBlock(state, new Vec3(1, 0, 0)).subtract(o).toVector3f(), toBlock(state, new Vec3(0, 1, 0)).subtract(o).toVector3f(),
            toBlock(state, new Vec3(0, 0, 1)).subtract(o).toVector3f()).getNormalizedRotation(new Quaternionf());
    }

    /** Blockstate Y rotation as a right-handed angle about +Y, in radians, for render transforms. */
    public float yRotRadians(BlockState state) {
        return (float) Math.toRadians(-yRot(state));
    }

    /**
     * Shapes cache: one {@link VoxelShape} per way the block can be turned, built from model boxes in pixels.
     * Make one per block in a static field and call {@link #get} from {@code getShape}.
     */
    public static final class ShapeCache {
        private final Placement placement;
        private final double[][] boxes;
        private final VoxelShape[] cache = new VoxelShape[6 * 3 * 4];

        /** @param boxes model boxes in pixels: {x1, y1, z1, x2, y2, z2} each */
        public ShapeCache(Placement placement, double[]... boxes) {
            this.placement = placement;
            this.boxes = boxes;
        }

        public synchronized VoxelShape get(BlockState state) {
            int way = (placement.facing(state).ordinal() * 3 + placement.face(state).ordinal()) * 4 + placement.turn(state);
            if (cache[way] == null) {
                VoxelShape out = Shapes.empty();
                for (double[] b : boxes) {
                    out = Shapes.or(out, placement.box(state, b[0], b[1], b[2], b[3], b[4], b[5]));
                }
                cache[way] = out.optimize();
            }
            return cache[way];
        }
    }
}
