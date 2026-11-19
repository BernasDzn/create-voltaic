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
package io.github.bernasdzn.voltaic.solver.board;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * What a fabrication went wrong does to the circuit. A board that was made badly isn't
 * given a penalty number: its netlist is edited the way the copper and solder really
 * came out, and it then runs (or misbehaves) like any other board.
 *
 * <ul>
 *   <li>Film lift: resist that didn't stick lets the etchant under it, so trace segments
 *       go open.</li>
 *   <li>Residue: copper the etch didn't clear (or solder bridging an unmasked board)
 *       joins neighbouring points of different nets.</li>
 *   <li>Cold joints: a lead that was never properly soldered isn't connected, so the
 *       part might as well not be there.</li>
 * </ul>
 *
 * The same card always has the same faults: the dice are seeded from its design and
 * its fabrication record.
 */
public final class BoardFaults {
    /** Chance a trace segment opens at full film lift. */
    public static final double OPEN_PER_SEGMENT = 0.4;
    /** Chance two neighbouring points of different nets bridge at full residue. */
    public static final double BRIDGE_PER_GAP = 0.2;
    /** Chance a part's joint fails at fully cold soldering. */
    public static final double BAD_JOINT_PER_PART = 0.5;

    private BoardFaults() {}

    /** What a bed-of-nails test finds, comparing the board as made with its design. */
    public record Report(int opens, int shorts, int badJoints) {
        public static final Report PASS = new Report(0, 0, 0);

        public boolean pass() {
            return opens == 0 && shorts == 0 && badJoints == 0;
        }
    }

    public static long seed(BoardDesign d, double filmLift, double residue, double coldJoints) {
        long h = d.encode().hashCode();
        h = h * 31 + Double.hashCode(filmLift);
        h = h * 31 + Double.hashCode(residue);
        return h * 31 + Double.hashCode(coldJoints);
    }

    /** The board as it was actually made. Each fault rate runs 0 (none) to 1. */
    public static BoardDesign apply(BoardDesign design, double filmLift, double residue, double coldJoints) {
        if (filmLift <= 0 && residue <= 0 && coldJoints <= 0) {
            return design.copy();
        }
        SplittableRandom rng = new SplittableRandom(seed(design, filmLift, residue, coldJoints));
        BoardDesign out = design.copy();
        for (BoardDesign.Part p : design.parts()) {
            // one roll per part whatever happens, so faults don't shift when rates change
            double roll = rng.nextDouble();
            if (p.kind().isTrace() ? roll < filmLift * OPEN_PER_SEGMENT
                : p.kind() != BoardDesign.Kind.VIA && p.kind() != BoardDesign.Kind.LABEL && roll < coldJoints * BAD_JOINT_PER_PART) {
                out.removePart(p);
            }
        }
        // bridges between the designed copper of different nets, on every layer
        Board board = new Board(design);
        for (int layer = 0; layer < design.layers(); layer++) {
            if (design.isPlane(layer)) {
                continue; // a plane is solid copper: nothing between its traces to bridge
            }
            for (int y = 0; y < BoardDesign.HEIGHT; y++) {
                for (int x = 0; x < BoardDesign.WIDTH; x++) {
                    int here = board.netAt(layer, x, y);
                    for (int dir = 0; dir < 2; dir++) {
                        double roll = rng.nextDouble();
                        int nx = x + BoardDesign.DX[dir];
                        int ny = y + BoardDesign.DY[dir];
                        if (here < 0 || nx >= BoardDesign.WIDTH || ny >= BoardDesign.HEIGHT) {
                            continue;
                        }
                        int there = board.netAt(layer, nx, ny);
                        if (there >= 0 && there != here && roll < residue * BRIDGE_PER_GAP) {
                            out.addPart(new BoardDesign.Part(BoardDesign.Kind.WIRE, x, y, dir, 0, layer));
                        }
                    }
                }
            }
        }
        return out;
    }

    /** Continuity between every pair of copper points, and every part present, against the design. */
    public static Report compare(BoardDesign designed, BoardDesign made) {
        Board want = new Board(designed);
        Board got = new Board(made);
        Map<Integer, Set<Integer>> splits = new HashMap<>();
        Map<Integer, Set<Integer>> merges = new HashMap<>();
        int lost = -1;
        for (int layer = 0; layer < designed.layers(); layer++) {
            for (int y = 0; y < BoardDesign.HEIGHT; y++) {
                for (int x = 0; x < BoardDesign.WIDTH; x++) {
                    int w = want.netAt(layer, x, y);
                    if (w < 0) {
                        continue;
                    }
                    int g = got.netAt(layer, x, y);
                    if (g < 0) {
                        g = lost--; // copper that's gone: a net of its own
                    }
                    splits.computeIfAbsent(w, k -> new HashSet<>()).add(g);
                    if (g >= 0) {
                        merges.computeIfAbsent(g, k -> new HashSet<>()).add(w);
                    }
                }
            }
        }
        int opens = 0;
        for (Set<Integer> s : splits.values()) {
            opens += s.size() - 1;
        }
        int shorts = 0;
        for (Set<Integer> s : merges.values()) {
            shorts += s.size() - 1;
        }
        List<BoardDesign.Part> missing = new ArrayList<>(designed.parts());
        for (BoardDesign.Part p : made.parts()) {
            missing.remove(p);
        }
        int badJoints = (int) missing.stream().filter(p -> !p.kind().isTrace()).count();
        return new Report(opens, shorts, badJoints);
    }
}
