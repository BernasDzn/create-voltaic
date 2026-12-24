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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.board.LogicChipsTest.Rig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** The gates inside chips, solved group by group on clocks of their own, against the same transistors in one matrix. */
class GatesApartTest {
    private static final double TICK = 0.05;

    /** Two boards with the same chip: one solved by groups, one as a whole. */
    private static final class Pair {
        final Rig apart;
        final Rig whole;
        double joulesApart;
        double joulesWhole;

        Pair(Kind kind) {
            apart = new Rig(kind);
            whole = new Rig(kind);
        }

        void set(String pin, boolean high) {
            apart.set(pin, high);
            whole.set(pin, high);
            whole.board.circuit().setGatesApart(Map.of());
        }

        void tick() {
            joulesApart += joules(apart);
            joulesWhole += joules(whole);
        }

        private static double joules(Rig r) {
            r.tick();
            r.board.takePinEquivalents(1);
            return r.board.meanPinPower(r.pin.get("VCC")) * TICK;
        }
    }

    @Test
    void theGatesOfAChipAreSolvedApart() {
        Pair p = new Pair(Kind.DECADE_COUNTER);
        p.set("CKA", true);
        p.tick();
        assertTrue(apart(p.apart.board) > 30, "nodes solved apart: " + apart(p.apart.board));
        assertEquals(0, apart(p.whole.board));
        for (int i = 0; i < 4; i++) {
            p.tick();
        }
        assertTrue(p.apart.board.circuit().gatesAwake() < 6, "at rest again: " + p.apart.board.circuit().gatesAwake());
    }

    private static int apart(Board b) {
        int n = 0;
        for (int i = 0; i < b.circuit().nodeCount(); i++) {
            n += b.circuit().isApart(i) ? 1 : 0;
        }
        return n;
    }

    /** Whatever the leads do, in whatever order, both come to the same levels at every output. */
    @Test
    void theyDoWhatTheWholeMatrixDoes() {
        for (Kind kind : List.of(Kind.DECADE_COUNTER, Kind.SHIFT_REGISTER, Kind.DUAL_JK, Kind.ADDER, Kind.HEX_SCHMITT)) {
            Pair p = new Pair(kind);
            Random random = new Random(7);
            List<String> in = new ArrayList<>(), out = new ArrayList<>();
            for (String lead : p.apart.pin.keySet()) {
                PinKind k = p.apart.board.design().pins().get(p.apart.pin.get(lead)).kind();
                if (k == PinKind.IN) {
                    in.add(lead);
                } else if (k == PinKind.OUT) {
                    out.add(lead);
                }
            }
            in.sort(null);
            for (int i = 0; i < 60; i++) {
                p.set(in.get(random.nextInt(in.size())), random.nextInt(3) > 0 || kind == Kind.ADDER && random.nextBoolean());
                p.tick();
                for (String o : out) {
                    assertEquals(p.whole.board.pinVoltage(p.whole.pin.get(o)), p.apart.board.pinVoltage(p.apart.pin.get(o)), 0.05,
                        kind + " " + o + " after " + i);
                }
            }
        }
    }

    /** The charge every switching gate takes comes out of the supply all the same. */
    @Test
    void theyDrawTheSameFromTheSupply() {
        Pair p = new Pair(Kind.DECADE_COUNTER);
        for (int i = -5; i < 80; i++) {
            if (i == 0) {
                p.joulesApart = 0; // the power-up aside
                p.joulesWhole = 0;
            } else if (i == 40) {
                p.joulesApart *= -1; // at rest: what is over at the end is what the switching took
                p.joulesWhole *= -1;
            }
            p.set("CKA", i >= 40 && i % 2 == 0);
            p.whole.board.circuit().setLatencyEnabled(false); // (nodes held still leave their supply current out by a hair)
            p.tick();
        }
        assertTrue(p.joulesWhole > 1e-7, "it draws something: " + p.joulesWhole);
        assertEquals(p.joulesWhole, p.joulesApart, 0.05 * p.joulesWhole);
    }

    /**
     * As the supply comes on, and on a supply with ohms behind it, the gates move the rail as much as it moves
     * them: solved apart there, they put it at 20 V and every chip on the board failed.
     */
    @Test
    void theRailStaysWithinTheSupply() throws Exception {
        for (double ohms : new double[] {0.05, 5, 900}) {
            BoardDesign d = BoardDesign.decode(Files.readString(Path.of("../docs/layouts/machines/voltaic16_entry_register.pcb")).trim());
            Board b = new Board(d);
            b.openAllPins();
            advance(b, 3);
            int vcc = 0;
            while (d.pins().get(vcc).kind() != PinKind.VCC) {
                vcc++;
            }
            int pin = vcc;
            double[] most = {0};
            b.circuit().addStepListener((t, dt) -> most[0] = Math.max(most[0], b.pinVoltage(pin)));
            for (int i = 0; i < 4; i++) {
                b.setPinDrive(vcc, 5, ohms);
                advance(b, 6);
                b.setPinDrive(vcc, 0, i % 2 == 0 ? ohms : 1e9);
                advance(b, 3);
            }
            assertTrue(most[0] > 4.5 && most[0] < 5.1, "rail at " + most[0] + " V behind " + ohms + " ohms");
            for (int i = 0; i < d.parts().size(); i++) {
                assertFalse(b.partFailed(i), d.parts().get(i).kind() + " failed");
            }
        }
    }

    /** A supply that wanders by millivolts from tick to tick takes no charge for that, to come out in the next edge's first nanosecond. */
    @Test
    void aWanderingSupplyKeepsItsRail() throws Exception {
        BoardDesign d = BoardDesign.decode(Files.readString(Path.of("../docs/layouts/machines/voltaic16_sequencer.pcb")).trim());
        Board b = new Board(d);
        b.setSupplyVoltage(5);
        advance(b, 10);
        double[] range = {5, 5};
        List<Integer> in = new ArrayList<>();
        int vcc = -1;
        for (int i = 0; i < d.pins().size(); i++) {
            if (d.pins().get(i).kind() == PinKind.IN) {
                in.add(i);
            } else if (d.pins().get(i).kind() == PinKind.VCC) {
                vcc = i;
            }
        }
        int pin = vcc;
        b.circuit().addStepListener((t, dt) -> {
            range[0] = Math.min(range[0], b.pinVoltage(pin));
            range[1] = Math.max(range[1], b.pinVoltage(pin));
        });
        Random random = new Random(5);
        for (int k = 0; k < 60; k++) {
            b.setPinDrive(vcc, 5 + 0.02 * random.nextGaussian(), 0.2);
            for (int i : in) {
                if (random.nextInt(4) == 0) {
                    b.setInput(i, random.nextBoolean() ? 5 : 0);
                }
            }
            advance(b, 1);
        }
        assertTrue(range[0] > 4.5 && range[1] < 5.5, "rail from " + range[0] + " to " + range[1] + " V");
    }

    /** With nothing to hold the supply up the gates go back into the matrix, and come out of it again as they were. */
    @Test
    void theyGoBackIntoTheMatrixWithoutASupply() {
        Rig r = new Rig(Kind.DECADE_COUNTER);
        for (int i = 0; i < 3; i++) {
            r.pulse("CKA");
        }
        boolean was = r.read("QA");
        int vcc = r.pin.get("VCC");
        r.board.setPinDrive(vcc, 0, 1e9);
        r.board.circuit().advance(1e-6, Long.MAX_VALUE);
        assertEquals(0, apart(r.board));
        r.board.setSupplyVoltage(5);
        r.tick();
        assertTrue(apart(r.board) > 30);
        assertEquals(was, r.read("QA"), "the counter still knows");
    }

    /**
     * A timer's capacitor is on the board and its comparators are in the chip: the gates have to see it reach
     * the threshold when it does, and what a flip-flop's supply shakes in the nanoseconds of an edge
     * isn't a slope that goes on until the flip-flop is reset.
     */
    @Test
    void aTimerKeepsItsTime() throws Exception {
        // two flip-flops, six Schmitt triggers and a timer that beats ten times a second
        BoardDesign d = BoardDesign.decode(Files.readString(Path.of("../docs/layouts/machines/stopwatch_brain.pcb")).trim());
        Board b = new Board(d);
        b.openAllPins();
        b.setSupplyVoltage(5);
        int start = -1, beat = -1;
        for (int i = 0; i < d.pins().size(); i++) {
            if (d.pins().get(i).kind() == PinKind.IN) {
                b.setInput(i, 0);
            }
            start = d.pins().get(i).kind() == PinKind.IN && d.pins().get(i).index() == 1 ? i : start;
            beat = d.pins().get(i).kind() == PinKind.OUT && d.pins().get(i).index() == 1 ? i : beat;
        }
        advance(b, 20);
        b.setInput(start, 5);
        advance(b, 5);
        b.setInput(start, 0);
        List<Double> rises = new ArrayList<>();
        boolean[] was = {true};
        int out = beat;
        b.circuit().addStepListener((t, dt) -> {
            boolean high = b.pinVoltage(out) > 2.5;
            if (high && !was[0]) {
                rises.add(t);
            }
            was[0] = high;
        });
        advance(b, 200);
        assertFalse(rises.size() < 80, "it stopped after " + rises.size() + " beats");
        double period = (rises.get(rises.size() - 1) - rises.get(1)) / (rises.size() - 2);
        assertEquals(0.693 * (6.8e3 + 2 * 75e3) * 1e-6, period, 0.05 * 0.1087);
    }

    private static void advance(Board b, int ticks) {
        for (int i = 0; i < ticks; i++) {
            b.circuit().advance(TICK, Long.MAX_VALUE);
        }
    }
}
