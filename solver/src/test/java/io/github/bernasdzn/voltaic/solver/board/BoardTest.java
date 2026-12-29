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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SwitchDevice;
import java.util.List;
import org.junit.jupiter.api.Test;

class BoardTest {
    private static final double DT = 0.05;

    /**
     * A CMOS inverter: VCC at (5,1), PMOS on (5,2), output (5,3), NMOS on (5,4), GND at
     * (5,5). The gates are joined down column 4, with the input pin at (4,3).
     */
    static BoardDesign inverter() {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.PMOS, 5, 2, 0, Kind.PMOS.defaultValue)); // gate (4,2), drain (5,1), source (5,3)
        d.addPart(new Part(Kind.NMOS, 5, 4, 0, Kind.NMOS.defaultValue)); // gate (4,4), drain (5,3), source (5,5)
        d.addPart(new Part(Kind.WIRE, 4, 2, 1, 0));
        d.addPart(new Part(Kind.WIRE, 4, 3, 1, 0));
        d.addPin(new Pin(PinKind.VCC, 0, 5, 1));
        d.addPin(new Pin(PinKind.GND, 0, 5, 5));
        d.addPin(new Pin(PinKind.IN, 1, 4, 3));
        d.addPin(new Pin(PinKind.OUT, 2, 5, 3));
        return d;
    }

    @Test
    void designsSurviveTheTripThroughText() {
        BoardDesign d = inverter();
        d.setName("not gate");
        String text = d.encode();
        BoardDesign back = BoardDesign.decode(text);
        assertEquals(text, back.encode());
        assertEquals(4, back.parts().size());
        assertEquals(new Pin(PinKind.IN, 1, 4, 3), back.pinAt(4, 3));
        assertEquals("OUT 2", back.pinAt(5, 3).label());
        assertThrows(IllegalArgumentException.class, () -> BoardDesign.decode("VB1|12||R,15,0,0,10|"));
        assertThrows(IllegalArgumentException.class, () -> BoardDesign.decode("hello"));
    }

    @Test
    void valuesReadAndWriteLikeEngineersWriteThem() {
        assertEquals(4700, BoardDesign.parseValue("4.7k"), 1e-9);
        assertEquals(4700, BoardDesign.parseValue("4k7"), 1e-9);
        assertEquals(2.2e-6, BoardDesign.parseValue("2u2"), 1e-15);
        assertEquals(1e-7, BoardDesign.parseValue("100nF"), 1e-18);
        assertEquals(1e6, BoardDesign.parseValue("1M"), 1e-6);
        assertEquals(1e-3, BoardDesign.parseValue("1m"), 1e-12);
        assertEquals(12, BoardDesign.parseValue("12"), 1e-12);
        assertTrue(Double.isNaN(BoardDesign.parseValue("k")));
        assertEquals("4.7k", BoardDesign.formatValue(4700));
        assertEquals("100n", BoardDesign.formatValue(1e-7));
        assertEquals("1m", BoardDesign.formatValue(1e-3));
        assertEquals("12", BoardDesign.formatValue(12));
        assertEquals("1M", BoardDesign.formatValue(1e6));
        assertEquals(0, Kind.DIODE.clampValue(0.5));
    }

    @Test
    void wiresJoinPointsIntoNets() {
        Board b = new Board(inverter());
        assertTrue(b.runnable(), b.problems().toString());
        assertEquals(b.netAt(4, 2), b.netAt(4, 4));
        assertEquals(-1, b.netAt(0, 0));
        assertEquals(4, b.netCount()); // VCC, gates, output, GND
    }

    @Test
    void jumpersHopOverTracesAndLayersOnlyMeetAtHoles() {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.WIRE, 3, 2, 1, 0));   // a trace down column 3, rows 2 to 4
        d.addPart(new Part(Kind.WIRE, 3, 3, 1, 0));
        d.addPart(new Part(Kind.JUMPER, 2, 3, 0, 2)); // from (2,3) over (3,3) to (4,3)
        Board b = new Board(d);
        assertEquals(b.netAt(2, 3), b.netAt(4, 3));
        assertTrue(b.netAt(3, 3) != b.netAt(2, 3), "the jumper does not touch the trace it crosses");

        BoardDesign two = new BoardDesign();
        two.setLayers(2);
        two.addPart(new Part(Kind.WIRE, 1, 5, 0, 0, 0)); // (1,5)-(2,5) on the top
        two.addPart(new Part(Kind.WIRE, 2, 4, 1, 0, 1)); // (2,4)-(2,5) on the bottom: crosses at (2,5)
        Board crossed = new Board(two);
        assertTrue(crossed.netAt(0, 2, 5) != crossed.netAt(1, 2, 5), "traces on different layers don't meet");
        two.addPart(new Part(Kind.VIA, 2, 5, 0, 0));
        Board joined = new Board(two);
        assertEquals(joined.netAt(0, 1, 5), joined.netAt(1, 2, 4));
        assertEquals(two.encode(), BoardDesign.decode(two.encode()).encode());
        assertThrows(IllegalArgumentException.class, () -> new Part(Kind.RESISTOR, 0, 0, 0, 1, 1));
    }

    @Test
    void firstVersionDesignsStillRead() {
        BoardDesign d = BoardDesign.decode("VB1|12.0|old|R,2,2,1,1000.0|V,0,2,2;G,0,2,3");
        assertEquals(1, d.layers());
        assertEquals(1, d.parts().size());
        assertTrue(new Board(d).runnable());
    }

    @Test
    void mistakesAreReported() {
        BoardDesign d = inverter();
        d.addPart(new Part(Kind.WIRE, 5, 3, 1, 0));
        d.addPart(new Part(Kind.WIRE, 5, 4, 1, 0)); // output to GND: allowed
        assertTrue(new Board(d).runnable());
        d.addPart(new Part(Kind.WIRE, 5, 2, 1, 0));
        d.addPart(new Part(Kind.WIRE, 5, 1, 1, 0)); // now VCC to GND
        assertEquals(List.of(Board.Problem.SUPPLY_SHORTED), new Board(d).problems());

        BoardDesign e = new BoardDesign();
        e.addPart(new Part(Kind.RESISTOR, 0, 0, 0, 1000));
        Board none = new Board(e);
        assertFalse(none.runnable());
        assertEquals(List.of(Board.Problem.NO_GROUND), none.problems());
    }

    @Test
    void anInverterInverts() {
        Board b = new Board(inverter());
        b.setSupplyVoltage(12);
        settleOpen(b);
        assertEquals(12, b.pinVoltage(3), 0.05);
        assertEquals(12, b.probe(5, 3), 0.05);
        b.setInput(2, 12);
        settleOpen(b);
        assertEquals(0, b.pinVoltage(3), 0.05);
        assertTrue(Double.isNaN(b.probe(0, 0)));
    }

    private static void settleOpen(Board b) {
        b.circuit().advance(DT, Long.MAX_VALUE);
    }

    @Test
    void aShortedOutputIsLimitedByItsResistance() {
        Board b = new Board(inverter());
        b.setSupplyVoltage(12);
        b.setPinDrive(3, 0, 0);
        b.circuit().advance(DT, Long.MAX_VALUE);
        // the outside holds the pin at 0 V: the PMOS saturates near beta/2 (12 - 1)^2, about 60 mA
        double i = b.pinCurrent(3);
        assertTrue(i > 0.04 && i < 0.2, "current " + i);
        assertEquals(b.pinVoltage(3) / (Board.OUTPUT_RESISTANCE + Board.SHORT), i, 1e-6);
    }

    /** The inverter on a card, fed by a battery, read by a switch and driving a 1 kΩ load. */
    @Test
    void aCardInTheGridFollowsItsInput() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 12, 10, 0.01, 1);
        SwitchDevice sw = new SwitchDevice(2, false, true);
        BoardDevice card = new BoardDevice(3, inverter(), false);
        ResistorDevice load = new ResistorDevice(4, 1000);
        g.addDevice(bat);
        g.addDevice(sw);
        g.addDevice(card);
        g.addDevice(load);
        // power
        g.connect(bat.terminal(1), card.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(bat.terminal(0), card.terminal(1), Wire.Gauge.LIGHT, 2);
        // input 1 through the switch
        g.connect(bat.terminal(1), sw.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(bat.terminal(0), sw.terminal(1), Wire.Gauge.LIGHT, 2);
        g.connect(sw.terminal(2), card.terminal(2), Wire.Gauge.LIGHT, 2);
        // output 2 (the fourth pin) into the load, back to the battery
        g.connect(card.terminal(3), load.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(load.terminal(1), bat.terminal(0), Wire.Gauge.LIGHT, 2);

        BoardHost host = new BoardHost(g);
        for (int i = 0; i < 10; i++) {
            host.tick(DT);
        }
        assertTrue(card.running());
        // the PMOS (about 75 ohm on), the output resistance and the load share the supply
        double high = Math.abs(load.voltage());
        assertTrue(high > 10.8 && high < 12.2, "input low: output high, " + high);
        assertEquals(load.voltage() / 1000, -card.pinCurrent(3), 1e-3);

        sw.setClosed(true);
        for (int i = 0; i < 10; i++) {
            host.tick(DT);
        }
        assertEquals(0, Math.abs(load.voltage()), 0.1, "input high: output low");
        assertEquals(bat.terminalVoltage(), card.pinVoltage(2), 0.05);
    }

    /** VCC at (2,1), a 1k-1k divider down column 2 to GND at (2,3), the midpoint an output. */
    private static BoardDesign dividerOutput() {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.RESISTOR, 2, 1, 1, 1000));
        d.addPart(new Part(Kind.RESISTOR, 2, 2, 1, 1000));
        d.addPin(new Pin(PinKind.VCC, 0, 2, 1));
        d.addPin(new Pin(PinKind.OUT, 1, 2, 2));
        d.addPin(new Pin(PinKind.GND, 0, 2, 3));
        return d;
    }

    /** An analog level crosses out of the board as its Thevenin equivalent: 6 V behind 510 ohms. */
    @Test
    void anAnalogOutputDrivesALoadAsOneCircuitWould() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 12, 10, 0.01, 1);
        BoardDevice card = new BoardDevice(2, dividerOutput(), false);
        ResistorDevice load = new ResistorDevice(3, 1000);
        g.addDevice(bat);
        g.addDevice(card);
        g.addDevice(load);
        // pins in order: VCC, OUT, GND
        g.connect(bat.terminal(1), card.terminal(0), Wire.Gauge.LIGHT, 1);
        g.connect(bat.terminal(0), card.terminal(2), Wire.Gauge.LIGHT, 1);
        g.connect(card.terminal(1), load.terminal(0), Wire.Gauge.LIGHT, 1);
        g.connect(load.terminal(1), card.terminal(2), Wire.Gauge.LIGHT, 1);
        BoardHost host = new BoardHost(g);
        for (int i = 0; i < 12; i++) {
            host.tick(DT);
        }
        double vcc = card.supplyVoltage();
        double expected = vcc / 2 * 1000 / (1000 + 500 + Board.OUTPUT_RESISTANCE);
        assertEquals(expected, Math.abs(load.voltage()), 0.02);
        // and it stays put: the exchange has settled, not merely passed through
        double before = load.voltage();
        host.tick(DT);
        assertEquals(before, load.voltage(), 1e-4);
    }

    /**
     * A board laid down before its card arrives is an empty two-post device; the card's
     * design may have more pins. Swapping in a card with three pins must work (it crashed
     * the game), and a card with fewer pins takes off only the wires on posts it lost.
     */
    @Test
    void aCardWithMorePinsOrFewerReplacesTheBoardsDevice() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 12, 10, 0.01, 1);
        g.addDevice(bat);
        g.addDevice(new BoardDevice(2, new BoardDesign(), false));
        BoardDevice card = new BoardDevice(2, dividerOutput(), false);
        assertEquals(4, card.terminalCount());
        g.replaceDevice(card);
        g.connect(bat.terminal(1), card.terminal(0), Wire.Gauge.LIGHT, 1);
        g.connect(bat.terminal(0), card.terminal(2), Wire.Gauge.LIGHT, 1);
        assertEquals(2, g.connectionsOf(2).size());
        g.replaceDevice(new BoardDevice(2, new BoardDesign(), false));
        assertEquals(1, g.connectionsOf(2).size(), "the wire on post 3 comes off, the one on post 1 stays");
    }

    /** A divider on the grid feeding an input: the board's pull-down loads it, as it would. */
    @Test
    void anAnalogInputIsLoadedByTheBoard() {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.RESISTOR, 2, 1, 1, 10_000)); // a 10k load across the supply
        d.addPin(new Pin(PinKind.VCC, 0, 2, 1));
        d.addPin(new Pin(PinKind.GND, 0, 2, 2));
        d.addPin(new Pin(PinKind.IN, 1, 5, 5));
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 12, 10, 0.01, 1);
        BoardDevice card = new BoardDevice(2, d, false);
        ResistorDevice upper = new ResistorDevice(3, 10_000), lower = new ResistorDevice(4, 10_000);
        g.addDevice(bat);
        g.addDevice(card);
        g.addDevice(upper);
        g.addDevice(lower);
        g.connect(bat.terminal(1), card.terminal(0), Wire.Gauge.LIGHT, 1);
        g.connect(bat.terminal(0), card.terminal(1), Wire.Gauge.LIGHT, 1);
        g.connect(bat.terminal(1), upper.terminal(0), Wire.Gauge.LIGHT, 1);
        g.connect(upper.terminal(1), card.terminal(2), Wire.Gauge.LIGHT, 1);
        g.connect(card.terminal(2), lower.terminal(0), Wire.Gauge.LIGHT, 1);
        g.connect(lower.terminal(1), bat.terminal(0), Wire.Gauge.LIGHT, 1);
        BoardHost host = new BoardHost(g);
        for (int i = 0; i < 6; i++) {
            host.tick(DT);
        }
        double v = bat.terminalVoltage();
        double rLow = 1 / (1 / 10_000.0 + 1 / Board.INPUT_PULLDOWN);
        double expected = v * rLow / (10_000 + rLow);
        assertEquals(expected, card.board().probe(5, 5), 0.02);
        assertEquals(card.board().probe(5, 5), card.pinVoltage(2), 0.01);
    }

    /** A supply with internal resistance sags under the board's load, inside the board too. */
    @Test
    void theBoardRunsOnTheVoltageItsSupplyCanHold() {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.RESISTOR, 2, 2, 1, 100)); // (2,2) to (2,3)
        d.addPin(new Pin(PinKind.VCC, 0, 2, 2));
        d.addPin(new Pin(PinKind.GND, 0, 2, 3));
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 12, 10, 2, 1);
        BoardDevice card = new BoardDevice(2, d, false);
        g.addDevice(bat);
        g.addDevice(card);
        g.connect(bat.terminal(1), card.terminal(0), Wire.Gauge.LIGHT, 1);
        g.connect(bat.terminal(0), card.terminal(1), Wire.Gauge.LIGHT, 1);
        BoardHost host = new BoardHost(g);
        for (int i = 0; i < 12; i++) {
            host.tick(DT);
        }
        double inside = card.board().probe(2, 2);
        // 2 ohms inside the battery: the terminals sit 2 x I below its open-circuit voltage
        assertEquals(bat.terminalVoltage(), inside, 0.02);
        assertEquals(card.supplyVoltage(), inside, 0.01);
        assertEquals(inside / 100, Math.abs(bat.current()), 1e-3);
    }

    /**
     * Two inverters on one board, each with its own VCC, GND, IN and OUT pins where it
     * sits: any number of pins of each kind, and each is a terminal of its own.
     */
    @Test
    void manyPinsOfEachKindEachWhereItSits() {
        BoardDesign d = inverter();
        for (Part p : inverter().parts()) {
            d.addPart(new Part(p.kind(), p.x() + 6, p.y() + 4, p.dir(), p.value()));
        }
        assertEquals(new Pin(PinKind.VCC, 2, 11, 5), d.addPin(new Pin(PinKind.VCC, 0, 11, 5)));
        assertEquals(new Pin(PinKind.GND, 2, 11, 9), d.addPin(new Pin(PinKind.GND, 0, 11, 9)));
        assertEquals(new Pin(PinKind.IN, 2, 10, 7), d.addPin(new Pin(PinKind.IN, 0, 10, 7)));
        assertEquals(new Pin(PinKind.OUT, 1, 11, 7), d.addPin(new Pin(PinKind.OUT, 0, 11, 7)));
        assertEquals(d.encode(), BoardDesign.decode(d.encode()).encode());
        // pins in order: VCC 1, GND 1, IN 1, OUT 2, VCC 2, GND 2, IN 2, OUT 1 (the lowest free number)
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 12, 10, 0.01, 1);
        BoardDevice card = new BoardDevice(2, d, false);
        ResistorDevice load1 = new ResistorDevice(3, 1000), load2 = new ResistorDevice(4, 1000);
        g.addDevice(bat);
        g.addDevice(card);
        g.addDevice(load1);
        g.addDevice(load2);
        assertEquals(8, card.terminalCount());
        for (int vcc : new int[] {0, 4}) {
            g.connect(bat.terminal(1), card.terminal(vcc), Wire.Gauge.LIGHT, 1);
        }
        for (int gnd : new int[] {1, 5}) {
            g.connect(bat.terminal(0), card.terminal(gnd), Wire.Gauge.LIGHT, 1);
        }
        g.connect(bat.terminal(1), card.terminal(6), Wire.Gauge.LIGHT, 1); // IN 2 high, IN 1 pulled low
        g.connect(card.terminal(3), load1.terminal(0), Wire.Gauge.LIGHT, 1);
        g.connect(load1.terminal(1), bat.terminal(0), Wire.Gauge.LIGHT, 1);
        g.connect(card.terminal(7), load2.terminal(0), Wire.Gauge.LIGHT, 1);
        g.connect(load2.terminal(1), bat.terminal(0), Wire.Gauge.LIGHT, 1);
        BoardHost host = new BoardHost(g);
        for (int i = 0; i < 10; i++) {
            host.tick(DT);
        }
        assertTrue(card.running());
        assertTrue(Math.abs(load1.voltage()) > 10.5, "inverter 1 high: " + load1.voltage());
        assertEquals(0, Math.abs(load2.voltage()), 0.1, "inverter 2 low");
    }

    /** Two pins on one net: current passes through the board's copper from one to the other. */
    @Test
    void pinsOnOneNetPassCurrentThrough() {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.WIRE, 1, 1, 0, 0)); // (1,1) to (2,1)
        d.addPin(new Pin(PinKind.IN, 0, 1, 1));
        d.addPin(new Pin(PinKind.OUT, 0, 2, 1));
        d.addPin(new Pin(PinKind.GND, 0, 8, 8));
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 12, 10, 0.01, 1);
        BoardDevice card = new BoardDevice(2, d, false);
        ResistorDevice load = new ResistorDevice(3, 100);
        g.addDevice(bat);
        g.addDevice(card);
        g.addDevice(load);
        g.connect(bat.terminal(0), card.terminal(2), Wire.Gauge.LIGHT, 1);
        g.connect(bat.terminal(1), card.terminal(0), Wire.Gauge.LIGHT, 1);
        g.connect(card.terminal(1), load.terminal(0), Wire.Gauge.LIGHT, 1);
        g.connect(load.terminal(1), bat.terminal(0), Wire.Gauge.LIGHT, 1);
        BoardHost host = new BoardHost(g);
        for (int i = 0; i < 4; i++) {
            host.tick(DT);
        }
        assertTrue(card.board().runnable(), "a board needs no VCC pin: " + card.board().problems());
        assertEquals(bat.terminalVoltage(), Math.abs(load.voltage()), 0.05);
        assertEquals(bat.terminalVoltage(), card.board().probe(1, 1), 0.05);
    }

    /** Wires saved on the old terminal strip move onto the post of the pin they were on. */
    @Test
    void oldStripTerminalsMoveToTheirPins() {
        BoardDesign d = inverter(); // pins: VCC, GND, IN 1, OUT 2
        assertEquals(0, BoardDevice.legacyTerminal(d, 0)); // VCC
        assertEquals(1, BoardDevice.legacyTerminal(d, 1)); // GND
        assertEquals(2, BoardDevice.legacyTerminal(d, 2)); // signal pin 1
        assertEquals(1, BoardDevice.legacyTerminal(d, 3)); // pin 1's return: the ground
        assertEquals(3, BoardDevice.legacyTerminal(d, 4)); // signal pin 2
        assertEquals(-1, BoardDevice.legacyTerminal(d, 6)); // signal pin 3: not on this card
    }

    @Test
    void theGridSeesWhatTheBoardDraws() {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.RESISTOR, 2, 2, 1, 1000)); // (2,2) to (2,3)
        d.addPin(new Pin(PinKind.VCC, 0, 2, 2));
        d.addPin(new Pin(PinKind.GND, 0, 2, 3));
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 12, 10, 0.01, 1);
        BoardDevice card = new BoardDevice(2, d, false);
        g.addDevice(bat);
        g.addDevice(card);
        g.connect(bat.terminal(1), card.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(bat.terminal(0), card.terminal(1), Wire.Gauge.LIGHT, 2);
        BoardHost host = new BoardHost(g);
        for (int i = 0; i < 5; i++) {
            host.tick(DT);
        }
        double v = card.supplyVoltage();
        assertEquals(v * v / 1000, card.supplyPower(), 0.01);
        assertEquals(v / 1000, Math.abs(bat.current()), 1e-3);
    }

    @Test
    void overvoltageBurnsTheCard() {
        BoardDesign d = inverter();
        d.setSupplyVoltage(5);
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 12, 10, 0.01, 1);
        BoardDevice card = new BoardDevice(2, d, false);
        g.addDevice(bat);
        g.addDevice(card);
        g.connect(bat.terminal(1), card.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(bat.terminal(0), card.terminal(1), Wire.Gauge.LIGHT, 2);
        BoardHost host = new BoardHost(g);
        host.tick(DT);
        host.tick(DT);
        assertTrue(card.burnt());
        assertEquals(null, host.entry(card));
    }

    /** Ticks until a card that is only a resistor of {@code ohms} across a 12 V supply burns, or -1 within {@code ticks}. */
    private static int ticksToBurnWithLoad(double ohms, int ticks) {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.RESISTOR, 2, 1, 1, ohms));
        d.addPin(new Pin(PinKind.VCC, 0, 2, 1));
        d.addPin(new Pin(PinKind.GND, 0, 2, 2));
        d.setSupplyVoltage(12);
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 12, 10, 0.01, 1);
        BoardDevice card = new BoardDevice(2, d, false);
        g.addDevice(bat);
        g.addDevice(card);
        g.connect(bat.terminal(1), card.terminal(0), Wire.Gauge.LIGHT, 1);
        g.connect(bat.terminal(0), card.terminal(1), Wire.Gauge.LIGHT, 1);
        BoardHost host = new BoardHost(g);
        for (int k = 1; k <= ticks; k++) {
            host.tick(DT);
            if (card.burnt()) {
                return k;
            }
        }
        return -1;
    }

    @Test
    void tooMuchPowerBurnsOnlyOnceTheCardHasHeated() {
        // ~70 W in a card good for 25: not in its first tick, but well within a second
        int k = ticksToBurnWithLoad(2, 40);
        assertTrue(k > 2 && k <= 20, "70 W burnt it at tick " + k);
        // 14 W it carries for as long as it likes
        assertEquals(-1, ticksToBurnWithLoad(10, 100));
    }

    /** A 5 V inverter card on its own 5 V, its input taken to 24 V through {@code ohms}. */
    private static boolean burnsWithInputAt24Through(double ohms) {
        return burnsWithInputAt24Through(inverter(), ohms);
    }

    private static boolean burnsWithInputAt24Through(BoardDesign d, double ohms) {
        d.setSupplyVoltage(5);
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice supply = new BatteryDevice(1, 5, 10, 0.01, 1);
        BatteryDevice high = new BatteryDevice(2, 24, 10, 0.01, 1);
        ResistorDevice r = new ResistorDevice(3, ohms);
        BoardDevice card = new BoardDevice(4, d, false);
        g.addDevice(supply);
        g.addDevice(high);
        g.addDevice(r);
        g.addDevice(card);
        g.connect(supply.terminal(1), card.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(supply.terminal(0), card.terminal(1), Wire.Gauge.LIGHT, 2);
        g.connect(high.terminal(0), card.terminal(1), Wire.Gauge.LIGHT, 2);
        g.connect(high.terminal(1), r.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(r.terminal(1), card.terminal(2), Wire.Gauge.LIGHT, 2);
        BoardHost host = new BoardHost(g);
        for (int k = 0; k < 4; k++) {
            host.tick(DT);
        }
        return card.burnt();
    }

    @Test
    void anInputOverDrivenThroughAHighResistanceSurvives() {
        // 24 V on a 5 V card's input: through 100k only a fifth of a milliamp could flow into
        // its protection, harmless; through 10 ohms, amps
        assertFalse(burnsWithInputAt24Through(100_000), "24 V through 100k");
        assertTrue(burnsWithInputAt24Through(10), "24 V through 10 ohms");
    }

    /** The inverter with {@code ohms} on the card between its input pin and the gates. */
    private static BoardDesign inverterBehind(double ohms) {
        BoardDesign d = new BoardDesign();
        for (Part p : inverter().parts()) {
            d.addPart(p);
        }
        d.addPart(new Part(Kind.RESISTOR, 2, 3, 0, ohms)); // (2,3) to the gates' (4,3)
        d.addPart(new Part(Kind.WIRE, 3, 3, 0, 0));
        d.addPin(new Pin(PinKind.VCC, 0, 5, 1));
        d.addPin(new Pin(PinKind.GND, 0, 5, 5));
        d.addPin(new Pin(PinKind.IN, 1, 2, 3));
        d.addPin(new Pin(PinKind.OUT, 2, 5, 3));
        return d;
    }

    @Test
    void theCardsOwnResistorProtectsItsInput() {
        // the same on the card: a divider or a series resistor is how an input takes more than
        // the supply (a speed governor's 24 V tacho on its 12 V board)
        assertFalse(burnsWithInputAt24Through(inverterBehind(10_000), 0.1), "24 V straight on a 10k input");
        assertTrue(burnsWithInputAt24Through(inverterBehind(100), 0.1), "24 V straight on a 100 ohm input");
    }

    @Test
    void aWellMadeBoardIsTheDesign() {
        BoardDesign d = inverter();
        BoardDesign made = BoardFaults.apply(d, 0, 0, 0);
        assertEquals(d.encode(), made.encode());
        assertTrue(BoardFaults.compare(d, made).pass());
    }

    @Test
    void faultsAreTheSameEveryTimeForTheSameCard() {
        BoardDesign d = inverter();
        assertEquals(BoardFaults.apply(d, 0.5, 0.5, 0.5).encode(), BoardFaults.apply(d, 0.5, 0.5, 0.5).encode());
    }

    @Test
    void badFabricationShowsUpAsOpensShortsAndBadJoints() {
        int opens = 0;
        int shorts = 0;
        int joints = 0;
        for (int i = 0; i < 40; i++) {
            BoardDesign d = inverter();
            d.setName("card " + i);
            BoardDesign lifted = BoardFaults.apply(d, 1, 0, 0);
            BoardFaults.Report r = BoardFaults.compare(d, lifted);
            // only traces go, and every lost segment of this design splits a net
            assertEquals(0, r.shorts());
            assertEquals(0, r.badJoints());
            assertEquals(d.parts().size() - lifted.parts().size(), r.opens());
            opens += r.opens();

            BoardDesign residue = BoardFaults.apply(d, 0, 1, 0);
            r = BoardFaults.compare(d, residue);
            assertEquals(0, r.opens());
            assertEquals(residue.parts().size() > d.parts().size(), r.shorts() > 0);
            shorts += r.shorts();

            BoardDesign cold = BoardFaults.apply(d, 0, 0, 1);
            r = BoardFaults.compare(d, cold);
            assertEquals(d.parts().size() - cold.parts().size(), r.badJoints());
            joints += r.badJoints();
        }
        assertTrue(opens > 0 && shorts > 0 && joints > 0, opens + " " + shorts + " " + joints);
    }

    @Test
    void aBridgedInverterMisbehaves() {
        // copper left between the input and output pins: the output follows the input
        BoardDesign d = inverter();
        d.addPart(new Part(Kind.WIRE, 4, 3, 0, 0));
        assertEquals(1, BoardFaults.compare(inverter(), d).shorts());
    }

    /**
     * A switch from VCC (0,0) to (1,0), then a 10 k potentiometer from (1,0) down to GND at
     * (1,2), its wiper (1,1) on output pin 1. Flipping the switch and turning
     * the knob must move the wiper's voltage as a real divider would.
     */
    @Test
    void handControlsSwitchAndDivide() {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.SWITCH, 0, 0, 0, 0));
        d.addPart(new Part(Kind.POT, 1, 0, 1, 10_000));
        d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
        d.addPin(new Pin(PinKind.GND, 0, 1, 2));
        d.addPin(new Pin(PinKind.OUT, 1, 1, 1));
        BoardDesign back = BoardDesign.decode(d.encode());
        assertEquals(d.encode(), back.encode());
        assertEquals(3, back.parts().get(1).terminals().length);

        Board b = new Board(back);
        assertTrue(b.runnable());
        b.circuit().advance(DT, Long.MAX_VALUE);
        assertEquals(0, b.pinVoltage(2), 1e-3); // switch open
        b.setControl(0, 1);
        b.circuit().advance(DT, Long.MAX_VALUE);
        assertEquals(6, b.pinVoltage(2), 0.05); // knob at half way
        b.setControl(1, 0.25);
        b.circuit().advance(DT, Long.MAX_VALUE);
        assertEquals(9, b.pinVoltage(2), 0.05); // wiper a quarter from the top
        assertEquals(1, b.control(0));
        assertEquals(1, b.partIndexAt(Kind.POT, 1, 0));
        assertFalse(Kind.SWITCH.hasValue());
    }

    @Test
    void pinsKeepTheirNames() {
        BoardDesign d = new BoardDesign();
        d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
        Pin clk = d.addPin(new Pin(PinKind.IN, 0, 3, 0));
        Pin heater = d.addPin(new Pin(PinKind.VCC, 0, 5, 0));
        d.setPinVolts(heater, 6.3);
        clk = d.renamePin(clk, "CLK");
        d.renamePin(d.pinAt(5, 0), "Heater; 6,3|V");
        assertEquals("CLK (IN 1)", clk.title());
        assertEquals("IN 1", clk.label());
        BoardDesign back = BoardDesign.decode(d.encode());
        assertEquals(d.encode(), back.encode());
        assertEquals("CLK", back.pinAt(3, 0).name());
        // the format's separators are dropped, and names are at most 12 characters
        assertEquals("Heater 63V", back.pinAt(5, 0).name());
        assertEquals(6.3, back.pinAt(5, 0).volts());
        assertEquals("", back.pinAt(0, 0).name());
        assertEquals("ABCDEFGHIJKL", new Pin(PinKind.OUT, 1, 0, 0, 0, "ABCDEFGHIJKLMNOP").name());
        // a design written before names reads as before
        assertEquals(clk.withName("").title(), BoardDesign.decode(d.encode().replace(",0.0,CLK", "")).pinAt(3, 0).title());
    }
}
