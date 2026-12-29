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
package io.github.bernasdzn.voltaic.content.challenge;

import io.github.bernasdzn.voltaic.content.repair.RepairOrderBlockEntity;
import io.github.bernasdzn.voltaic.content.repair.RepairSite;
import io.github.bernasdzn.voltaic.content.telegraph.MorseRegisterBlockEntity;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.rf.RadioField;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The circuits around a player, nearest first, and the radio stations of the whole dimension. Only while the grid stands idle. */
public final class Site {
    /** How near some of a circuit must be, blocks. The rest of it may reach as far as it likes. */
    public static final int REACH = 48;

    /** An aerial of a board. */
    record Station(BlockPos pos, BoardDevice board, RadioField.Station air) {}

    final ServerLevel level;
    final LevelGrid grid;
    final Vec3 centre;
    @Nullable
    final Player player;
    final List<Circuit> circuits;
    /** Morse registers around here, wired or worked by redstone. */
    final List<MorseRegisterBlockEntity> registers;
    final long now;

    private Site(ServerLevel level, LevelGrid grid, Vec3 centre, @Nullable Player player, List<Circuit> circuits,
                 List<MorseRegisterBlockEntity> registers) {
        this.level = level;
        this.grid = grid;
        this.centre = centre;
        this.player = player;
        this.circuits = circuits;
        this.registers = registers;
        now = level.getGameTime();
    }

    /** Looks round {@code centre}: follows every wire from every device within {@link #REACH}. */
    public static Site survey(ServerLevel level, LevelGrid grid, Vec3 centre, @Nullable Player player) {
        List<MorseRegisterBlockEntity> registers = new ArrayList<>();
        Set<BlockPos> others = blocks(level, centre, registers);
        Set<BlockPos> seen = new HashSet<>();
        List<Circuit> out = new ArrayList<>();
        for (Device d : grid.grid().devices()) {
            BlockPos start = BlockPos.of(d.id());
            if (level.isOutsideBuildHeight(start) || near(start, centre) > REACH * REACH || !level.isLoaded(start) || grid.device(start) == null || !seen.add(start)) {
                continue;
            }
            Circuit c = new Circuit();
            Set<CableLink> wires = new LinkedHashSet<>();
            Deque<BlockPos> next = new ArrayDeque<>(List.of(start));
            boolean mine = true;
            while (!next.isEmpty()) {
                BlockPos at = next.poll();
                if (!level.isLoaded(at)) {
                    continue;
                }
                mine &= !others.contains(at);
                c.parts.add(new Circuit.Part(level, grid, at));
                c.key = Math.min(c.key, at.asLong());
                c.distance = Math.min(c.distance, near(at, centre));
                for (CableLink w : grid.cablesAt(at)) {
                    if (wires.add(w)) {
                        for (BlockPos end : List.of(w.posA(), w.posB())) {
                            if (seen.add(end)) {
                                next.add(end);
                            }
                        }
                    }
                }
            }
            c.wires.addAll(wires);
            if (mine) {
                out.add(c);
            }
        }
        out.sort(Comparator.comparingDouble((Circuit c) -> c.distance).thenComparingLong(c -> c.key));
        return new Site(level, grid, centre, player, out, registers);
    }

    /** The same circuits a little later. */
    Site again(Vec3 centre) {
        return new Site(level, grid, centre, player, circuits, registers);
    }

    private static double near(BlockPos pos, Vec3 centre) {
        return pos.getCenter().distanceToSqr(centre);
    }

    /**
     * The blocks around {@code centre} of machines that somebody else built and wants repaired (see content.repair):
     * lighting those is no light of one's own. Adds the Morse registers to {@code registers} on the way.
     */
    private static Set<BlockPos> blocks(ServerLevel level, Vec3 centre, List<MorseRegisterBlockEntity> registers) {
        Set<BlockPos> out = new HashSet<>();
        int cx = SectionPos.blockToSectionCoord(centre.x), cz = SectionPos.blockToSectionCoord(centre.z), r = REACH / 16 + 2;
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof MorseRegisterBlockEntity register) {
                        registers.add(register);
                    }
                    RepairSite site = be instanceof RepairOrderBlockEntity order ? order.site() : null;
                    if (site != null) {
                        site.job().parts().keySet().forEach(p -> out.add(site.pos(p)));
                    }
                }
            }
        }
        return out;
    }

    /** Every aerial there is in the dimension on a board that runs. */
    List<Station> stations() {
        List<Station> out = new ArrayList<>();
        for (Device d : grid.grid().devices()) {
            if (!(d instanceof BoardDevice b)) {
                continue;
            }
            for (int p = 0; p < b.design().pins().size(); p++) {
                if (b.design().pins().get(p).kind() == BoardDesign.PinKind.AERIAL && b.station(p) != null) {
                    out.add(new Station(BlockPos.of(b.id()), b, b.station(p)));
                }
            }
        }
        return out;
    }

    /** The circuit around here that a block is in, or null. */
    @Nullable
    Circuit circuitOf(BlockPos pos) {
        for (Circuit c : circuits) {
            for (Circuit.Part p : c.parts) {
                if (p.pos().equals(pos)) {
                    return c;
                }
            }
        }
        return null;
    }
}
