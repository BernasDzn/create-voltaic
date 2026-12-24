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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Copper as metal: currents in traces, vias and planes, heating, and traces melting open. */
class CopperTest {
    private static final double DT = 0.05;

    /**
     * VCC at (0,5), a trace to (3,5), a resistor of {@code ohms} to (4,5), a trace on to
     * GND at (8,5); on {@code layer}, of a board with {@code layers} layers.
     */
    static BoardDesign load(double ohms, int layers, int... traceLayers) {
        BoardDesign d = new BoardDesign();
        d.setLayers(layers);
        d.setSupplyVoltage(12);
        for (int layer : traceLayers) {
            for (int x = 0; x < 3; x++) {
                d.addPart(new Part(Kind.WIRE, x, 5, 0, 0, layer));
            }
            for (int x = 4; x < 8; x++) {
                d.addPart(new Part(Kind.WIRE, x, 5, 0, 0, layer));
            }
        }
        d.addPart(new Part(Kind.RESISTOR, 3, 5, 0, ohms));
        d.addPin(new Pin(PinKind.VCC, 0, 0, 5));
        d.addPin(new Pin(PinKind.GND, 0, 8, 5));
        return d;
    }

    /** Runs the board for {@code seconds} on its supply, updating its copper each tick; returns the parts that melted. */
    static List<Integer> run(Board b, double seconds) {
        List<Integer> melted = new ArrayList<>();
        b.setSupplyVoltage(b.design().supplyVoltage());
        for (double t = 0; t < seconds - 1e-9; t += DT) {
            b.circuit().advance(DT, Long.MAX_VALUE);
            for (int p : b.copper().update(DT)) {
                melted.add(p);
            }
        }
        return melted;
    }

    /**
     * The intercom's lodge while its bell rings: 40 mA at most. A buzzer's contact that closed under
     * the coil's 120 V was read as carrying 2 kA, for one sample, and the board's copper melted.
     */
    @Test
    void aRingingBellLeavesItsCopperCold() throws java.io.IOException {
        Board b = new Board(BoardDesign.decode(java.nio.file.Files.readString(
            java.nio.file.Path.of("..", "docs", "layouts", "machines", "intercom_lodge.pcb")).trim()));
        for (int i = 0; i < b.design().pins().size(); i++) {
            if (b.design().pins().get(i).name().equals("CALL")) {
                b.setPinDrive(i, 12, 1);
            }
        }
        assertEquals(List.of(), run(b, 5), "copper that melted");
        assertTrue(b.copper().hottest().temperature() < Copper.AMBIENT + 1,
            "its hottest copper is at " + b.copper().hottest().temperature());
    }

    @Test
    void everyTraceInSeriesCarriesTheLoadCurrent() {
        Board b = new Board(load(12, 1, 0));
        run(b, 0.5);
        Copper c = b.copper();
        assertNotNull(c);
        int traces = 0;
        for (Copper.Segment s : c.segments()) {
            assertEquals(Copper.Kind.TRACE, s.kind);
            assertEquals(1.0, s.current(), 0.01, "a 12 ohm load on 12 V");
            traces++;
        }
        assertEquals(7, traces);
        // one amp is nothing to a 0.6 mm trace: a degree or so
        assertTrue(c.hottest().temperature() < Copper.AMBIENT + 3, "temp " + c.hottest().temperature());
    }

    @Test
    void theSameTraceOnBothSidesSharesTheCurrent() {
        Board b = new Board(load(12, 2, 0, 1));
        run(b, 0.5);
        for (Copper.Segment s : b.copper().segments()) {
            assertEquals(0.5, s.current(), 0.01, "two equal plated traces in parallel");
        }
    }

    @Test
    void currentChangesSideThroughAVia() {
        // top from the supply to (2,5), a via, then the bottom on to the resistor
        BoardDesign d = new BoardDesign();
        d.setLayers(2);
        d.setSupplyVoltage(12);
        d.addPart(new Part(Kind.WIRE, 0, 5, 0, 0, 0));
        d.addPart(new Part(Kind.WIRE, 1, 5, 0, 0, 0));
        d.addPart(new Part(Kind.VIA, 2, 5, 0, 0));
        d.addPart(new Part(Kind.WIRE, 2, 5, 0, 0, 1));
        d.addPart(new Part(Kind.RESISTOR, 3, 5, 0, 6));
        d.addPart(new Part(Kind.WIRE, 4, 5, 0, 0, 0));
        d.addPin(new Pin(PinKind.VCC, 0, 0, 5));
        d.addPin(new Pin(PinKind.GND, 0, 5, 5));
        Board b = new Board(d);
        assertTrue(b.runnable());
        run(b, 0.5);
        int barrels = 0;
        for (Copper.Segment s : b.copper().segments()) {
            assertEquals(2.0, s.current(), 0.02, s.kind + " at " + s.x0 + "," + s.y0);
            barrels += s.kind == Copper.Kind.VIA ? 1 : 0;
        }
        assertEquals(1, barrels);
    }

    @Test
    void alternatingCurrentHeatsByItsRmsNotItsMean() {
        Board b = new Board(load(12, 1, 0));
        b.setSupplyVoltage(12);
        b.circuit().advance(DT, Long.MAX_VALUE);
        b.copper().update(DT);
        double[] sample = b.portCurrents().clone();
        double[] reversed = sample.clone();
        for (int i = 0; i < reversed.length; i++) {
            reversed[i] = -reversed[i];
        }
        b.copper().accumulate(sample, 0.01);
        b.copper().accumulate(reversed, 0.01);
        b.copper().update(DT);
        for (Copper.Segment s : b.copper().segments()) {
            assertEquals(1.0, s.current(), 0.01, "a square wave of 1 A heats like 1 A");
        }
    }

    @Test
    void anOverloadedTraceMeltsOpenAndAModestOneDoesNot() {
        // 12 V across half an ohm: 24 A through a trace good for about 2
        Board hot = new Board(load(0.5, 1, 0));
        List<Integer> melted = run(hot, 10);
        assertFalse(melted.isEmpty(), "24 A melts a 0.6 mm trace within seconds");
        for (int p : melted) {
            assertEquals(Kind.WIRE, hot.design().parts().get(p).kind());
            assertTrue(hot.copper().partBurnt(p));
        }

        // 2 A for a minute warms it, but nowhere near trouble
        Board warm = new Board(load(6, 1, 0));
        assertTrue(run(warm, 60).isEmpty());
        double t = warm.copper().hottest().temperature();
        assertTrue(t > Copper.AMBIENT + 5 && t < 60, "2 A on a base trace: " + t);
    }

    @Test
    void platedCopperRunsCoolerThanBareFoil() {
        Board single = new Board(load(6, 1, 0));
        Board plated = new Board(load(6, 2, 0));
        run(single, 30);
        run(plated, 30);
        assertTrue(plated.copper().hottest().temperature() < single.copper().hottest().temperature());
    }

    /** A 4-layer board: GND plane on layer 1, the supply and load joined only through it. */
    static BoardDesign planeBoard() {
        BoardDesign d = new BoardDesign();
        d.setLayers(4);
        d.setSupplyVoltage(12);
        assertTrue(d.setPlane(1, true));
        d.addPin(new Pin(PinKind.VCC, 0, 2, 2));
        d.addPin(new Pin(PinKind.GND, 0, 12, 12));
        // the load from VCC to (3,2); its far lead ties into the plane, as does the GND pin
        d.addPart(new Part(Kind.RESISTOR, 2, 2, 0, 12));
        d.addPart(new Part(Kind.TIE, 3, 2, 0, 0, 1));
        d.addPart(new Part(Kind.TIE, 12, 12, 0, 0, 1));
        // an input pin standing in the plane, not tied: it must pass through untouched
        d.addPin(new Pin(PinKind.IN, 0, 7, 7));
        return d;
    }

    @Test
    void aPlaneJoinsWhatIsTiedToItAndPassesTheRest() {
        BoardDesign d = planeBoard();
        BoardDesign back = BoardDesign.decode(d.encode());
        assertEquals(d.encode(), back.encode());
        assertTrue(back.isPlane(1));
        Board b = new Board(d);
        assertTrue(b.runnable(), String.valueOf(b.problems()));
        assertEquals(b.netAt(0, 3, 2), b.netAt(0, 12, 12), "the load's lead reaches ground through the plane");
        assertTrue(b.netAt(0, 7, 7) != b.netAt(0, 12, 12), "an untied pin passes the plane");
        assertEquals(-1, b.netAt(1, 7, 7), "a clearance ring round the untied hole");
        assertEquals(b.netAt(0, 12, 12), b.netAt(1, 9, 9), "the plane is ground everywhere else");
        run(b, 0.5);
        double total = 0;
        int squares = 0;
        for (Copper.Segment s : b.copper().segments()) {
            if (s.kind == Copper.Kind.PLANE) {
                squares++;
                total = Math.max(total, s.current());
            }
        }
        assertTrue(squares > 400);
        // an amp spreads out over the plane: no square carries all of it
        assertTrue(total > 0.05 && total < 1.0, "largest share " + total);
    }

    @Test
    void planesRefuseTracesAndOnlyInnerLayersOfFourLayerBoardsArePlanes() {
        BoardDesign d = new BoardDesign();
        d.setLayers(2);
        assertFalse(d.setPlane(1, true));
        d.setLayers(4);
        assertFalse(d.setPlane(0, true));
        assertFalse(d.setPlane(3, true));
        d.addPart(new Part(Kind.WIRE, 1, 1, 0, 0, 2));
        assertFalse(d.setPlane(2, true), "a trace is drawn there");
        assertTrue(d.setPlane(1, true));
        d.addPart(new Part(Kind.TIE, 4, 4, 0, 0, 1));
        assertFalse(d.setPlane(1, false), "a tie is on it");
        assertThrows(IllegalArgumentException.class, () -> BoardDesign.decode(
            "VB2|12||2/2||G,1,0,0"));
        assertThrows(IllegalArgumentException.class, () -> BoardDesign.decode(
            "VB2|12||4/2|W,1,1,0,0.0,1|G,1,0,0"));
        assertThrows(IllegalArgumentException.class, () -> new Part(Kind.VIA, 1, 1, 0, 0, 1));
    }

    @Test
    void aDenseFourLayerBoardBuildsItsCopperQuickly() {
        // every row a trace across on alternate signal layers, both planes tied at each end
        BoardDesign d = new BoardDesign();
        d.setLayers(4);
        d.setSupplyVoltage(5);
        d.setPlane(1, true);
        d.setPlane(2, true);
        for (int y = 1; y < 15; y++) {
            int layer = y % 2 == 0 ? 0 : 3;
            for (int x = 1; x < 13; x++) {
                d.addPart(new Part(Kind.WIRE, x, y, 0, 0, layer));
            }
            d.addPart(new Part(Kind.RESISTOR, 13, y, 0, 1000));
            d.addPart(new Part(Kind.TIE, 1, y, 0, 0, 1));
            d.addPart(new Part(Kind.TIE, 14, y, 0, 0, 2));
        }
        d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
        d.addPart(new Part(Kind.TIE, 0, 0, 0, 0, 1));
        d.addPin(new Pin(PinKind.GND, 0, 15, 15));
        d.addPart(new Part(Kind.TIE, 15, 15, 0, 0, 2));
        Board b = new Board(d);
        assertTrue(b.runnable(), String.valueOf(b.problems()));
        run(b, 0.2);
        double sum = 0;
        for (Copper.Segment s : b.copper().segments()) {
            if (s.kind == Copper.Kind.TRACE) {
                sum = Math.max(sum, s.current());
            }
        }
        // each row draws 5 mA through its 1k
        assertEquals(0.005, sum, 0.0005);
    }
}
