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
package io.github.bernasdzn.voltaic.solver.surge;

import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.grid.Terminal;
import io.github.bernasdzn.voltaic.solver.grid.device.ArresterDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ElectromagnetDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LedDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LiftingMagnetDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LoudspeakerDevice;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Puts what a {@link Surge} did on the grid: insulation burnt through, filaments and chips gone, fuses
 * blown, wires hot enough to part, arresters a little more worn. What burns stays burnt until someone
 * mends it; the live network then does what it does with a fault, such as feeding it until a fuse blows.
 */
public final class SurgeDamage {
    private SurgeDamage() {}

    public enum Effect {
        /** A spark over an insulator, which is as good as before. */
        FLASH,
        /** A spark through a winding's insulation that left only a mark. */
        SCAR,
        /** Something is broken for good: a winding, a bulb, a chip. */
        BURNT,
        /** A fuse went. */
        BLOWN,
        /** An arrester took it to earth. */
        ARRESTED
    }

    /** What happened at a device: at {@code terminal} (-1: inside it), with the crest of the current there. */
    public record Mark(long device, int terminal, Effect effect, double amps) {}

    /** A stake that carried lightning to earth: its crest, amps, and how far that lifted it, volts. */
    public record Ground(long device, double amps, double volts) {}

    /** Everything worth showing, one mark for each device and effect; sparks from thing to thing; and the stakes. */
    public record Report(List<Mark> marks, List<Jumped> jumps, List<Ground> grounds) {
        public boolean has(long device, Effect effect) {
            return marks.stream().anyMatch(m -> m.device() == device && m.effect() == effect);
        }
    }

    /** A spark through the air; {@code from} is null if it came from what the lightning struck. */
    public record Jumped(Terminal from, Terminal to, double amps) {}

    /** A spark weaker than this doesn't show, amps. */
    private static final double SEEN = 1;
    private static final double BOARD_GONE_JOULES = 200;

    /** Damages {@code grid} accordingly. Only while it stands still. Devices that have gone since are left out. */
    public static Report apply(ElectricalGrid grid, Surge.Outcome outcome) {
        SurgeBodies b = outcome.bodies();
        Map<List<Object>, Mark> marks = new LinkedHashMap<>();
        for (SurgeBodies.Weak w : b.weak) {
            if (!w.gap().flashed() || grid.device(w.device().id()) != w.device()) {
                continue;
            }
            double joules = w.gap().joules;
            Effect e = Effect.FLASH;
            switch (w.gap().kind) {
                case AIR -> { }
                case SOLID -> {
                    boolean was = w.device().frame().isFaulted();
                    w.device().frame().flashed(w.terminal(), joules);
                    e = !was && w.device().frame().isFaulted() ? Effect.BURNT : Effect.SCAR;
                }
                case FINE -> {
                    if (joules > SurgeBodies.ARC_JOULES) {
                        burn(w.device());
                        e = Effect.BURNT;
                    }
                }
                case JUNCTION -> e = joules > SurgeBodies.CHIP_JOULES
                    && fry((BoardDevice) w.device(), w.terminal(), joules) ? Effect.BURNT : Effect.FLASH;
            }
            if (e == Effect.BURNT || w.gap().peakAmps > SEEN) {
                mark(marks, w.device(), w.terminal(), e, w.gap().peakAmps);
            }
        }
        for (SurgeBodies.Melting m : b.melting) {
            if (grid.device(m.device().id()) == m.device() && m.through().joules > m.joules()) {
                burn(m.device());
                mark(marks, m.device(), -1, Effect.BURNT, 0);
            }
        }
        for (SurgeBodies.Fusing f : b.fuses) {
            if (grid.device(f.fuse().id()) == f.fuse() && !f.fuse().isBlown()) {
                f.fuse().heat(f.link().i2t * outcome.stroke().repeats());
                if (f.fuse().isBlown()) {
                    mark(marks, f.fuse(), -1, Effect.BLOWN, 0);
                }
            }
        }
        discs(grid, b, marks, outcome.stroke().repeats());
        Set<io.github.bernasdzn.voltaic.solver.grid.Connection> there = new HashSet<>(grid.connections());
        outcome.wireHeat().forEach((c, heat) -> {
            if (there.contains(c)) {
                c.heat(heat);
            }
        });
        List<Ground> grounds = new ArrayList<>();
        for (SurgeBodies.Earthed e : b.earths) {
            if (grid.device(e.device().id()) == e.device()) {
                grounds.add(new Ground(e.device().id(), e.path().peakAmps, e.path().peakVolts));
            }
        }
        List<Jumped> jumps = new ArrayList<>();
        for (SurgeBodies.Jump j : b.jumps) {
            if (j.gap().flashed() && j.gap().peakAmps > SEEN) {
                jumps.add(new Jumped(j.from(), j.to(), j.gap().peakAmps));
            }
        }
        return new Report(new ArrayList<>(marks.values()), jumps, grounds);
    }

    private static void discs(ElectricalGrid grid, SurgeBodies b, Map<List<Object>, Mark> marks, double repeats) {
        Map<ArresterDevice, Double> counted = new HashMap<>();
        for (SurgeBodies.Discs d : b.discs) {
            if (grid.device(d.device().id()) != d.device()) {
                continue;
            }
            double joules = d.discs().joules * repeats, amps = d.discs().peakAmps;
            if (d.device() instanceof ArresterDevice a) {
                a.tookSurge(d.pole(), amps, joules);
                counted.merge(a, amps, Double::sum);
            } else if (d.device() instanceof BoardDevice board) {
                boolean tvs = board.design().parts().get(d.part()).kind() == BoardDesign.Kind.TVS;
                if (joules > (tvs ? TVS_JOULES : VARISTOR_JOULES)) {
                    board.restorePart(d.part(), true, 0);
                    mark(marks, board, -1, Effect.BURNT, amps);
                }
            }
        }
        counted.forEach((a, amps) -> {
            if (amps > ArresterDevice.COUNTS) {
                a.count(amps);
                mark(marks, a, ArresterDevice.EARTH, Effect.ARRESTED, amps);
            }
        });
    }

    /** What the protective parts of a board take in one go, joules: a disc of 14 mm, and a chip in a moulded case. */
    private static final double VARISTOR_JOULES = 60, TVS_JOULES = 1;

    private static void mark(Map<List<Object>, Mark> marks, Device d, int terminal, Effect e, double amps) {
        marks.merge(List.of(d.id(), e), new Mark(d.id(), terminal, e, amps), (x, y) -> x.amps() >= y.amps() ? x : y);
    }

    private static void burn(Device d) {
        if (d instanceof LampDevice l) {
            l.burnOut();
        } else if (d instanceof LedDevice l) {
            l.burnOut();
        } else if (d instanceof LoudspeakerDevice s) {
            s.burn();
        } else if (d instanceof ElectromagnetDevice m) {
            m.burnOut();
        } else if (d instanceof LiftingMagnetDevice m) {
            m.burnOut();
        }
    }

    // ---- boards -----------------------------------------------------------------------------

    /**
     * A surge went into a board at a pin: the parts nearest the pin give, semiconductors before the
     * rest, and the more of them the more there was behind it. Lightning itself leaves nothing.
     */
    private static boolean fry(BoardDevice b, int pin, double joules) {
        if (joules > BOARD_GONE_JOULES) {
            b.burn();
            return true;
        }
        Board board = b.board();
        List<BoardDesign.Part> parts = b.design().parts();
        BoardDesign.Pin at = b.design().pins().get(pin);
        int most = 1 + (int) Math.max(0, Math.log10(joules / SurgeBodies.CHIP_JOULES));
        int ground = -1;
        if (board.referencePin() >= 0) {
            BoardDesign.Pin g = b.design().pins().get(board.referencePin());
            ground = board.netAt(g.x(), g.y());
        }
        Set<Integer> nets = new HashSet<>();
        nets.add(board.netAt(at.x(), at.y()));
        for (int hop = 0; hop < HOPS; hop++) {
            List<Integer> frail = new ArrayList<>(), tough = new ArrayList<>();
            Set<Integer> next = new HashSet<>(nets);
            for (int i = 0; i < parts.size(); i++) {
                BoardDesign.Part p = parts.get(i);
                if (p.kind().isTrace() || !touches(board, p, nets)) {
                    continue;
                }
                for (int[] lead : p.terminals()) {
                    int net = board.netAt(p.layer(), lead[0], lead[1]);
                    if (net >= 0 && net != ground) {
                        next.add(net);
                    }
                }
                if (!b.partFailed(i) && board.partHasState(i)) {
                    (isFrail(p.kind()) ? frail : tough).add(i);
                }
            }
            if (!frail.isEmpty() || hop == HOPS - 1 && !tough.isEmpty()) {
                List<Integer> go = frail.isEmpty() ? tough : frail;
                for (int i : go.subList(0, Math.min(most, go.size()))) {
                    b.restorePart(i, true, b.partMemory(i));
                }
                return true;
            }
            nets = next;
        }
        return false; // nothing on it that a spark could hurt: a fuse, a switch, a row of posts
    }

    /** How many parts deep a surge gets. */
    private static final int HOPS = 3;

    private static boolean touches(Board board, BoardDesign.Part p, Set<Integer> nets) {
        for (int[] lead : p.terminals()) {
            if (nets.contains(board.netAt(p.layer(), lead[0], lead[1]))) {
                return true;
            }
        }
        return false;
    }

    /** Whether a spark kills it: anything with a crystal in it, or a hair-thin wire. */
    private static boolean isFrail(BoardDesign.Kind k) {
        return k.category.equals("semiconductor") || k.isIntegrated() || k.isTransistor() || k == BoardDesign.Kind.LED
            || k == BoardDesign.Kind.CRYSTAL || k == BoardDesign.Kind.RGB_LED || k == BoardDesign.Kind.SEVEN_SEGMENT
            || k == BoardDesign.Kind.BULB || k == BoardDesign.Kind.PHOTODIODE || k == BoardDesign.Kind.PHOTOTRANSISTOR
            || k == BoardDesign.Kind.RF_AMMETER;
    }
}
