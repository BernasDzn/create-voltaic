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

import io.github.bernasdzn.voltaic.content.telephone.LineSelectorBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.JunctionDevice;
import io.github.bernasdzn.voltaic.solver.telephone.Exchange;
import io.github.bernasdzn.voltaic.solver.telephone.LineSelectorDevice;
import io.github.bernasdzn.voltaic.util.Placement;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Puts line selectors that stand together to telephone exchanges, and takes them apart again. */
public final class Exchanges {
    /** Wires that a line is followed for to find its number, at most. */
    private static final int LONGEST = 4000;

    private Exchanges() {}

    /** A selector has come to {@code pos}, or was turned: whom it stands with now, and who is left without it. */
    public static void join(ServerLevel level, BlockPos pos) {
        LevelGrid grid = LevelGrid.get(level);
        if (grid.device(pos) instanceof LineSelectorDevice s) {
            List<LineSelectorDevice> all = new ArrayList<>(List.of(s));
            all.addAll(s.exchange().selectors());
            regroup(grid, level, all);
            s.stands = true;
        }
    }

    /** A device has been taken out of the grid. */
    static void left(LevelGrid grid, Device gone) {
        if (gone instanceof LineSelectorDevice s && s.exchange().selectors().size() > 1) {
            List<LineSelectorDevice> rest = new ArrayList<>(s.exchange().selectors());
            rest.remove(s);
            regroup(grid, grid.level(), rest);
        }
    }

    private static void regroup(LevelGrid grid, @Nullable ServerLevel level, List<LineSelectorDevice> selectors) {
        Set<LineSelectorDevice> done = new HashSet<>();
        for (LineSelectorDevice s : selectors) {
            if (done.contains(s)) {
                continue;
            }
            Set<LineSelectorDevice> together = level == null ? new LinkedHashSet<>(selectors) : together(grid, level, s);
            done.addAll(together);
            if (together.equals(new HashSet<>(s.exchange().selectors()))) {
                continue;
            }
            // the larger exchange keeps its numbers, and a newcomer gets a free one
            List<LineSelectorDevice> order = new ArrayList<>(together);
            order.sort(Comparator.comparingInt((LineSelectorDevice d) -> -d.exchange().selectors().size()).thenComparing(d -> !d.stands));
            Exchange.of(order);
            order.forEach(d -> d.stands = true);
            grid.grid().relink(order);
            grid.setDirty();
        }
    }

    private static Set<LineSelectorDevice> together(LevelGrid grid, ServerLevel level, LineSelectorDevice from) {
        Set<LineSelectorDevice> found = new LinkedHashSet<>(Set.of(from));
        Deque<LineSelectorDevice> next = new ArrayDeque<>(found);
        while (!next.isEmpty()) {
            LineSelectorDevice s = next.remove();
            BlockPos pos = BlockPos.of(s.id());
            Direction facing = level.isLoaded(pos) ? facing(level, pos) : null;
            if (facing == null) {
                continue;
            }
            for (Direction d : new Direction[] {Direction.UP, Direction.DOWN, facing.getClockWise(), facing.getCounterClockWise()}) {
                BlockPos beside = pos.relative(d);
                if (!(grid.device(beside) instanceof LineSelectorDevice other)) {
                    continue;
                }
                if (!level.isLoaded(beside)) { // nothing changes out there: they are with it if they were
                    if (s.exchange().selectors().contains(other)) {
                        s.exchange().selectors().stream().filter(o -> !level.isLoaded(BlockPos.of(o.id()))).forEach(found::add);
                    }
                } else if (facing == facing(level, beside) && found.add(other)) {
                    next.add(other);
                }
            }
        }
        return found;
    }

    @Nullable
    private static Direction facing(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof LineSelectorBlock ? state.getValue(Placement.HORIZONTAL_FACING) : null;
    }

    /** Gives a line a number; whoever has that already gets the one it had. */
    public static void setNumber(ServerLevel level, BlockPos pos, int number) {
        LevelGrid grid = LevelGrid.get(level);
        if (grid.device(pos) instanceof LineSelectorDevice s) {
            setNumber(s, number);
            grid.setDirty();
        }
    }

    static void setNumber(LineSelectorDevice s, int number) {
        LineSelectorDevice other = s.exchange().line(number);
        if (other != null) {
            other.setNumber(s.number());
        }
        s.setNumber(number);
    }

    /** The number of the line that the telephone at {@code pos} is on, found along its wires, or -1. */
    public static int numberOf(LevelGrid grid, BlockPos pos) {
        record Place(BlockPos pos, int terminal) {}
        Deque<Place> next = new ArrayDeque<>(List.of(new Place(pos, 0)));
        Set<Place> seen = new HashSet<>(next);
        while (!next.isEmpty() && seen.size() < LONGEST) {
            Place at = next.remove();
            for (CableLink c : grid.cablesAt(at.pos)) {
                for (boolean way : new boolean[] {true, false}) {
                    if ((way ? c.a() : c.b()) != at.pos.asLong() || (way ? c.termA() : c.termB()) != at.terminal) {
                        continue;
                    }
                    Place there = way ? new Place(c.posB(), c.termB()) : new Place(c.posA(), c.termA());
                    Device d = grid.device(there.pos);
                    if (d instanceof LineSelectorDevice s && there.terminal < 2) {
                        return s.number();
                    }
                    if (d instanceof JunctionDevice && seen.add(there)) {
                        next.add(there);
                    }
                }
            }
        }
        return -1;
    }
}
