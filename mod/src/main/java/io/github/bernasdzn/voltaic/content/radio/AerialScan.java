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
package io.github.bernasdzn.voltaic.content.radio;

import io.github.bernasdzn.voltaic.content.wire.WireConnectorBlock;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.rf.Aerial;
import io.github.bernasdzn.voltaic.solver.rf.AerialGeometry;
import io.github.bernasdzn.voltaic.solver.rf.LoopFrame;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Reads a board's aerial from the world: the wire from its aerial post, through aerial
 * insulators (and wire connectors) wherever it runs, as straight segments; and its earth,
 * from the wire on its earth post down to an earth stake.
 *
 * <p>Wire hangs straight between its ends here (its sag is a few percent of a span), and
 * the aerial stops at anything that isn't an insulator: a wire on to another machine is a
 * feeder, not an aerial.
 */
public final class AerialScan {
    private AerialScan() {}

    /** A typical earth stake's resistance (a stake reports its own, from its soil) and its capacitance (a short), as {@link AerialGeometry} takes them. */
    public static final double STAKE_OHMS = 25, STAKE_FARADS = 1e-6;
    /** Without a stake, the board's own ground: high loss and a few tens of picofarads to the earth. */
    public static final double POOR_OHMS = 100, POOR_FARADS = 30e-12;
    /** Most wire runs followed from one post. */
    private static final int MAX_RUNS = 64;
    /** Radius of aerial wire, m. */
    private static final double WIRE_RADIUS = 1e-3;

    /**
     * What a post's aerial is: its geometry (null: no wire on it), its earth, and a signature
     * to spot changes. It is not {@code complete} while a wire runs into an unloaded chunk,
     * where the scan can't see what holds it.
     */
    public record Result(@Nullable AerialGeometry geometry, double earthOhms, double earthFarads, String signature,
                         boolean complete) {
        Result(@Nullable AerialGeometry geometry, double earthOhms, double earthFarads, String signature) {
            this(geometry, earthOhms, earthFarads, signature, true);
        }
    }

    /** Scans the aerial on post {@code aerialPin} of the board at {@code board}. */
    public static Result scan(ServerLevel level, BlockPos board, BoardDesign design, int aerialPin) {
        LevelGrid grid = LevelGrid.get(level);
        boolean[] unseen = {false};
        Result r = scan(level, grid, board, design, aerialPin, unseen);
        return unseen[0] ? new Result(r.geometry, r.earthOhms, r.earthFarads, r.signature, false) : r;
    }

    private static Result scan(ServerLevel level, LevelGrid grid, BlockPos board, BoardDesign design, int aerialPin,
                               boolean[] unseen) {
        // the earth: the first earth post with a stake at the end of its wire, or failing that a
        // ground post wired to one (a board without an earth post is earthed through its ground)
        double ground = board.getY();
        boolean staked = false;
        double stakeOhms = STAKE_OHMS;
        for (BoardDesign.PinKind kind : new BoardDesign.PinKind[] {BoardDesign.PinKind.EARTH, BoardDesign.PinKind.GND}) {
            for (int p = 0; p < design.pins().size() && !staked; p++) {
                if (design.pins().get(p).kind() != kind) {
                    continue;
                }
                BlockPos stake = findStake(level, grid, board, p, unseen);
                if (stake != null) {
                    staked = true;
                    ground = stake.getY();
                    // the stake's real resistance: the soil it is driven into, and any rods beside it
                    if (grid.device(stake) instanceof io.github.bernasdzn.voltaic.solver.grid.device.EarthElectrodeDevice e) {
                        stakeOhms = e.networkResistance();
                    }
                }
            }
        }
        Vec3 feed = anchor(level, board, aerialPin);
        Result loop = loop(level, grid, board, aerialPin, ground, unseen);
        if (loop != null) {
            return loop;
        }
        List<double[]> runs = new ArrayList<>();
        Set<CableLink> seen = new HashSet<>();
        List<long[]> frontier = new ArrayList<>();
        frontier.add(new long[] {board.asLong(), aerialPin});
        for (int i = 0; i < frontier.size() && runs.size() < MAX_RUNS; i++) {
            BlockPos pos = BlockPos.of(frontier.get(i)[0]);
            int term = (int) frontier.get(i)[1];
            for (CableLink c : grid.cablesAt(pos)) {
                if (c.busbar() || !c.endsAt(pos.asLong(), term) || !seen.add(c)) {
                    continue;
                }
                boolean fromA = c.a() == pos.asLong() && c.termA() == term;
                BlockPos other = fromA ? c.posB() : c.posA();
                int otherTerm = fromA ? c.termB() : c.termA();
                Vec3 a = anchor(level, pos, term), b = anchor(level, other, otherTerm);
                runs.add(new double[] {a.x, a.y, a.z, b.x, b.y, b.z});
                if (seen(level, other, unseen) && carriesAerial(level.getBlockState(other))) {
                    frontier.add(new long[] {other.asLong(), otherTerm});
                }
            }
        }
        StringBuilder sig = new StringBuilder();
        sig.append(Math.round(ground * 10)).append(staked ? 'S' : 'P').append(Math.round(stakeOhms));
        if (runs.isEmpty()) {
            return new Result(null, staked ? stakeOhms : POOR_OHMS, staked ? STAKE_FARADS : POOR_FARADS, sig.toString());
        }
        AerialGeometry.Builder g = AerialGeometry.fedAt(feed.x, feed.y, feed.z, ground, WIRE_RADIUS);
        for (double[] r : runs) {
            g.wire(r[0], r[1], r[2], r[3], r[4], r[5]);
            for (double v : r) {
                sig.append(',').append(Math.round(v * 20));
            }
        }
        return new Result(g.build(), staked ? stakeOhms : POOR_OHMS, staked ? STAKE_FARADS : POOR_FARADS, sig.toString());
    }

    /** Lead resistance of a loop's pair of wires to the board, ohms. */
    private static final double LOOP_LEAD_OHMS = 0.05;

    /**
     * The loop aerial wired straight to post {@code aerialPin}, if there is one: its turns,
     * from the post the aerial wire lands on round to the other, which must be wired back to
     * the board (any post) for current to flow round; otherwise the loop is open and hears
     * next to nothing.
     */
    @Nullable
    private static Result loop(ServerLevel level, LevelGrid grid, BlockPos board, int aerialPin, double ground,
                               boolean[] unseen) {
        for (CableLink c : grid.cablesAt(board)) {
            if (c.busbar() || !c.endsAt(board.asLong(), aerialPin)) {
                continue;
            }
            boolean fromA = c.a() == board.asLong() && c.termA() == aerialPin;
            BlockPos at = fromA ? c.posB() : c.posA();
            int term = fromA ? c.termB() : c.termA();
            if (!seen(level, at, unseen)) {
                continue;
            }
            BlockState state = level.getBlockState(at);
            if (!(state.getBlock() instanceof LoopAerialBlock)
                || !(level.getBlockEntity(at) instanceof LoopAerialBlockEntity be)) {
                continue;
            }
            int other = term % 2 == 0 ? 1 : 0;
            boolean closed = false;
            for (CableLink back : grid.cablesAt(at)) {
                if (!back.busbar() && back.endsAt(at.asLong(), other)
                    && (back.a() == board.asLong() || back.b() == board.asLong())) {
                    closed = true;
                    break;
                }
            }
            Vec3 in = anchor(level, at, term), out = anchor(level, at, other);
            List<double[]> path = LoopFrame.path(new double[] {in.x, in.y, in.z}, new double[] {out.x, out.y, out.z},
                at.getX(), at.getY(), at.getZ(), Math.toRadians(be.bearing()));
            if (term % 2 != 0) {
                // wired the other way round: the same turns, the current the other way
                java.util.Collections.reverse(path.subList(1, path.size() - 2));
            }
            AerialGeometry g = AerialGeometry.loop(path, ground, LoopFrame.WIRE_RADIUS);
            String sig = "L" + at.asLong() + ',' + term + ',' + be.bearing() + ',' + closed + ',' + Math.round(ground * 10);
            return closed ? new Result(g, LOOP_LEAD_OHMS, Aerial.LOOP_FARADS, sig)
                : new Result(g, POOR_OHMS, OPEN_LOOP_FARADS, sig);
        }
        return null;
    }

    /** A loop whose far end goes nowhere: the stray capacitance across the gap, F. */
    private static final double OPEN_LOOP_FARADS = 3e-12;

    /** Whether aerial wire carries on through this block: an aerial insulator or a wire connector. */
    private static boolean carriesAerial(BlockState s) {
        return s.getBlock() instanceof RadioJunctionBlock j && !j.isEarthStake() || s.getBlock() instanceof WireConnectorBlock;
    }

    /** The earth stake the wire from terminal {@code term} at {@code from} reaches (through wire connectors), or null. */
    @Nullable
    private static BlockPos findStake(ServerLevel level, LevelGrid grid, BlockPos from, int term,
                                      boolean[] unseen) {
        Set<CableLink> seen = new HashSet<>();
        List<long[]> frontier = new ArrayList<>();
        frontier.add(new long[] {from.asLong(), term});
        for (int i = 0; i < frontier.size() && i < MAX_RUNS; i++) {
            BlockPos pos = BlockPos.of(frontier.get(i)[0]);
            int t = (int) frontier.get(i)[1];
            for (CableLink c : grid.cablesAt(pos)) {
                if (c.busbar() || !c.endsAt(pos.asLong(), t) || !seen.add(c)) {
                    continue;
                }
                boolean fromA = c.a() == pos.asLong() && c.termA() == t;
                BlockPos other = fromA ? c.posB() : c.posA();
                int otherTerm = fromA ? c.termB() : c.termA();
                if (!seen(level, other, unseen)) {
                    continue;
                }
                BlockState s = level.getBlockState(other);
                if (s.getBlock() instanceof RadioJunctionBlock j && j.isEarthStake()) {
                    return other;
                }
                if (s.getBlock() instanceof WireConnectorBlock) {
                    frontier.add(new long[] {other.asLong(), otherTerm});
                }
            }
        }
        return null;
    }

    /** Whether the block is loaded; looking at one that isn't would load its chunk, every scan. */
    private static boolean seen(ServerLevel level, BlockPos pos, boolean[] unseen) {
        boolean loaded = level.isLoaded(pos);
        unseen[0] |= !loaded;
        return loaded;
    }

    private static Vec3 anchor(ServerLevel level, BlockPos pos, int term) {
        if (!level.isLoaded(pos)) {
            return Vec3.atCenterOf(pos);
        }
        BlockState state = level.getBlockState(pos);
        Vec3 local = state.getBlock() instanceof ElectricalBlock eb ? eb.terminalAnchor(level, pos, state, term)
            : new Vec3(0.5, 0.5, 0.5);
        return Vec3.atLowerCornerOf(pos).add(local);
    }
}
