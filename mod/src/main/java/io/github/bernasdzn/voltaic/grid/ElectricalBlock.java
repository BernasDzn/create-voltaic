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
package io.github.bernasdzn.voltaic.grid;

import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.PlacedBlock;

import io.github.bernasdzn.voltaic.solver.grid.Device;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A block that is part of the electrical grid. */
public interface ElectricalBlock {
    /** Creates the grid device for a freshly placed block. {@code id} is {@code pos.asLong()}. */
    Device createDevice(long id, BlockState state);

    /**
     * For a block that joins two networks, such as a rectifier: ports from this
     * index on belong to a second (auxiliary) device, numbered from 0 there.
     * -1 (the default) means the block has one device.
     */
    default int auxPortStart(BlockState state) {
        return -1;
    }

    /**
     * Creates the main and the auxiliary device of a two-device block. Only
     * called when {@link #auxPortStart} is not -1.
     */
    default Device[] createDevices(long id, long auxId, BlockState state) {
        throw new UnsupportedOperationException();
    }

    /** Where the block's {@code port} sits, relative to the block's origin corner: between its two terminals. */
    default Vec3 portAnchor(BlockState state, int port) {
        return new Vec3(0.5, 0.5, 0.5);
    }

    // ---- terminals ------------------------------------------------------------------
    //
    // A wire joins two terminals. Block terminal t is the positive (t even) or negative
    // (t odd) pole of port t / 2, so terminals 0 and 1 are a one-port device's + and -.

    /** Number of ports (pairs of terminals). */
    default int portCount(BlockState state) {
        return 1;
    }

    /** Number of terminals, visible or not (a machine's earth terminal last). */
    default int terminalCount(BlockState state) {
        return portCount(state) * 2 + (hasFrame(state) ? 1 : 0);
    }

    // ---- the frame ----------------------------------------------------------------
    //
    // A machine with a metal frame has one more terminal after its ports: the earth
    // terminal on its frame (see solver Frame). Wire it to an earth stake, or back to an
    // earthed neutral, and a winding that fails to the frame can't make it live.

    /** Rated voltage of the windings inside the machine's frame, or 0 (the default): no frame. */
    default double frameRating(BlockState state) {
        return 0;
    }

    default boolean hasFrame(BlockState state) {
        return frameRating(state) > 0;
    }

    /** Block terminal index of the earth terminal on the frame, or -1. */
    default int frameTerminal(BlockState state) {
        return hasFrame(state) ? portCount(state) * 2 : -1;
    }

    default boolean isFrameTerminal(BlockState state, int terminal) {
        return terminal >= 0 && terminal == frameTerminal(state);
    }

    /** Where the earth terminal on the frame sits, relative to the block's origin corner. */
    default Vec3 frameAnchor(BlockState state) {
        return new Vec3(0.5, 1 / 16.0, 0.5);
    }

    /** Earth terminal markers: green and yellow, like the wire. */
    int TINT_EARTH = 0x5DBB3F;

    /**
     * Whether wires can be attached to {@code terminal}. An inline device (switch, fuse,
     * ammeter, breaker) sits in one conductor: only its line and load terminals (0 and 2)
     * are real; the return terminals 1 and 3 only carry wires from older saves.
     */
    default boolean hasTerminal(BlockState state, int terminal) {
        return true;
    }

    /**
     * Where wires on {@code terminal} land, relative to the block's origin corner. The default
     * puts + and - 2.5 px either side of {@link #portAnchor}, across the block's facing.
     */
    default Vec3 terminalAnchor(BlockState state, int terminal) {
        Vec3 mid = portAnchor(state, terminal / 2);
        if (!hasTerminal(state, terminal ^ 1)) {
            return mid;
        }
        // + and - sit either side of the port along the model's X axis, wherever the block points
        Vec3 side = new Vec3(1, 0, 0);
        if (this instanceof PlacedBlock placed) {
            Placement p = placed.placement();
            side = p.toBlock(state, new Vec3(1, 0.5, 0.5)).subtract(p.toBlock(state, new Vec3(0, 0.5, 0.5)));
        } else {
            for (var prop : state.getProperties()) {
                if (prop.getValueClass() == Direction.class && "facing".equals(prop.getName())) {
                    Direction f = (Direction) state.getValue(prop);
                    if (f.getAxis().isHorizontal()) {
                        Direction cw = f.getClockWise();
                        side = new Vec3(cw.getStepX(), 0, cw.getStepZ());
                    }
                }
            }
        }
        double k = (terminal % 2 == 0 ? -2.5 : 2.5) / 16;
        return mid.add(side.scale(k));
    }

    /**
     * A name for {@code terminal} as a translation key ("voltaic.board.terminal.vcc"), for
     * blocks whose terminals aren't plain + and − pairs; null (the default) names it from
     * its pole and port.
     */
    @org.jetbrains.annotations.Nullable
    default String terminalLabel(BlockState state, int terminal) {
        return null;
    }

    // ---- terminals that depend on the block entity ---------------------------------
    //
    // A block whose terminals depend on what's inside it (a circuit board: one terminal
    // per pin of its design, wherever the pin sits) overrides these. Every other block
    // answers from its state alone, which is what the defaults do. Code that knows the
    // level and position calls these.

    default int portCount(BlockGetter level, BlockPos pos, BlockState state) {
        return portCount(state);
    }

    default int terminalCount(BlockGetter level, BlockPos pos, BlockState state) {
        return terminalCount(state);
    }

    default boolean hasTerminal(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return hasTerminal(state, terminal);
    }

    default Vec3 terminalAnchor(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return isFrameTerminal(state, terminal) ? frameAnchor(state) : terminalAnchor(state, terminal);
    }

    @org.jetbrains.annotations.Nullable
    default String terminalLabel(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return isFrameTerminal(state, terminal) ? "voltaic.terminal.frame" : terminalLabel(state, terminal);
    }

    /** Whether {@code terminal} is an inline device's line or load terminal rather than a pole. */
    default boolean inlineTerminal(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return !isFrameTerminal(state, terminal) && !hasTerminal(level, pos, state, terminal ^ 1);
    }

    /**
     * Which way the post of {@code terminal} points, away from the block; null for one that points
     * nowhere (an insulator's groove). The default is the side of the block's shape that the anchor
     * stands out of furthest, up before the others. {@code TerminalPostTests} holds it against the models.
     */
    @org.jetbrains.annotations.Nullable
    default Direction terminalDirection(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        VoxelShape shape = state.getShape(level, pos);
        AABB in = shape.isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : shape.bounds();
        Vec3 p = terminalAnchor(level, pos, state, terminal);
        Direction best = Direction.UP;
        double furthest = p.y - in.maxY;
        for (Direction d : Direction.values()) {
            double at = p.get(d.getAxis());
            double out = d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? at - in.max(d.getAxis()) : in.min(d.getAxis()) - at;
            if (out > furthest + 1e-4) {
                furthest = out;
                best = d;
            }
        }
        return best;
    }

    /** Width of the cap of a terminal's post, and height of the post, in pixels (see art/tools/kit/anchors.py). */
    default double terminalWidth(BlockState state, int terminal) {
        return 3;
    }

    default double terminalHeight(BlockState state) {
        return 2;
    }

    /** The post of {@code terminal}, relative to the block's origin corner: what one points at to wire it. */
    default AABB terminalBox(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        Vec3 top = terminalAnchor(level, pos, state, terminal);
        Direction out = terminalDirection(level, pos, state, terminal);
        double r = terminalWidth(state, terminal) / 32, h = terminalHeight(state) / 16;
        if (out == null) {
            return new AABB(top, top).inflate(r);
        }
        Vec3 foot = top.subtract(out.getStepX() * h, out.getStepY() * h, out.getStepZ() * h);
        return new AABB(foot, top).inflate(out.getAxis() == Direction.Axis.X ? 0 : r, out.getAxis() == Direction.Axis.Y ? 0 : r,
            out.getAxis() == Direction.Axis.Z ? 0 : r);
    }

    /** Terminal marker colours: positive, negative, inline (line or load), and neutral. */
    int TINT_POSITIVE = 0xFF3326, TINT_NEGATIVE = 0x4073FF, TINT_INLINE = 0xF2BF4D;

    /** Colour of {@code terminal}'s marker while a wire spool or probe is held, as 0xRRGGBB. */
    default int terminalTint(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        if (isFrameTerminal(state, terminal)) {
            return TINT_EARTH;
        }
        if (inlineTerminal(level, pos, state, terminal)) {
            return TINT_INLINE;
        }
        return terminal % 2 == 0 ? TINT_POSITIVE : TINT_NEGATIVE;
    }

    /** The visible terminal nearest {@code hit} (world coordinates), asking the block entity where it matters. */
    default int terminalAt(BlockGetter level, BlockState state, BlockPos pos, Vec3 hit) {
        Vec3 local = hit.subtract(Vec3.atLowerCornerOf(pos));
        int best = 0;
        double bestD = Double.MAX_VALUE;
        for (int t = 0; t < terminalCount(level, pos, state); t++) {
            if (!hasTerminal(level, pos, state, t)) {
                continue;
            }
            double d = terminalAnchor(level, pos, state, t).distanceToSqr(local);
            if (d < bestD) {
                bestD = d;
                best = t;
            }
        }
        return best;
    }

    /** The visible terminal nearest {@code hit} (world coordinates). */
    default int terminalAt(BlockState state, BlockPos pos, Vec3 hit) {
        Vec3 local = hit.subtract(Vec3.atLowerCornerOf(pos));
        int best = 0;
        double bestD = Double.MAX_VALUE;
        for (int t = 0; t < terminalCount(state); t++) {
            if (!hasTerminal(state, t)) {
                continue;
            }
            double d = (isFrameTerminal(state, t) ? frameAnchor(state) : terminalAnchor(state, t)).distanceToSqr(local);
            if (d < bestD) {
                bestD = d;
                best = t;
            }
        }
        return best;
    }
}
