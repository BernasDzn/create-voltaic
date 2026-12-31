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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.element.MagneticTape;
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TapeHeadDevice;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Boards on a bus are one circuit: pins of one name are one wire, with no tick between them, and the rest are posts. */
class BoardBusTest {
    private static final Path COMPUTER = Path.of("..", "docs", "layouts", "machines");
    private static final int SUPPLY = 1000;

    private ElectricalGrid grid;
    private BoardHost host;
    private Device supply;
    private final List<BoardDevice> on = new ArrayList<>();
    private BoardBus bus;

    BoardBusTest() {
        world();
    }

    /** An empty world but for a supply of 5 V. */
    private void world() {
        grid = new ElectricalGrid();
        host = new BoardHost(grid);
        host.simulator().setBudgetNanos(Long.MAX_VALUE);
        supply = add(new SignalSourceDevice(SUPPLY, Waveform.dc(5), 0.02, Device.Domain.DC));
        on.clear();
    }

    /** A transistor that turns {@code in} over: 1k up to the supply. */
    private static BoardDesign inverter(String in, String out, double volts) {
        BoardDesign d = new BoardDesign();
        d.setSupplyVoltage(volts);
        d.addPart(new BoardDesign.Part(Kind.NMOS, 4, 4, 0, 0.5)); // gate, drain, source
        int[][] t = d.parts().get(0).terminals();
        d.addPin(new BoardDesign.Pin(PinKind.IN, 1, t[0][0], t[0][1], 0, in));
        d.addPin(new BoardDesign.Pin(PinKind.OUT, 1, t[1][0], t[1][1], 0, out));
        d.addPin(new BoardDesign.Pin(PinKind.GND, 1, t[2][0], t[2][1]));
        int[][] r = new BoardDesign.Part(Kind.RESISTOR, 8, 8, 0, 1000).terminals(); // its first lead goes on the drain
        BoardDesign.Part pull = new BoardDesign.Part(Kind.RESISTOR, 8 + t[1][0] - r[0][0], 8 + t[1][1] - r[0][1], 0, 1000);
        d.addPart(pull);
        d.addPin(new BoardDesign.Pin(PinKind.VCC, 1, pull.terminals()[1][0], pull.terminals()[1][1]));
        return d;
    }

    private <D extends Device> D add(D device) {
        grid.addDevice(device);
        return device;
    }

    private static int pin(BoardDevice b, String name) {
        List<BoardDesign.Pin> pins = b.design().pins();
        for (int i = 0; i < pins.size(); i++) {
            if (pins.get(i).name().equals(name) || pins.get(i).label().equals(name) || pins.get(i).kind().name().equals(name)) {
                return i;
            }
        }
        throw new AssertionError(name);
    }

    private void plugIn(List<BoardDesign> boards, BoardBus.Fitting... fittings) {
        plugIn(null, boards, fittings);
    }

    /** As a world does that is loaded again: {@code standing} (if any) first, then the devices. */
    private void plugIn(byte[] standing, List<BoardDesign> boards, BoardBus.Fitting... fittings) {
        bus = new BoardBus(BoardBus.volts(boards), boards, List.of(fittings));
        assertTrue(standing == null || bus.goOnFrom(standing));
        for (int i = 0; i < boards.size(); i++) {
            on.add(add(bus.device(i + 1, i)));
        }
        bus.joinRails(grid);
    }

    private void wire(Device a, int terminal, BoardDevice b, String pin) {
        grid.connect(a.terminal(terminal), b.terminal(pin(b, pin)), Wire.Gauge.LIGHT, 2);
    }

    private void run(int ticks) {
        for (int i = 0; i < ticks; i++) {
            beforeTick.run();
            host.tick(BoardDevice.EXCHANGE_SECONDS);
        }
    }

    private Runnable beforeTick = () -> {};
    /** Ticks to wait for a line on the screen. */
    private int patience = 200;

    @Test
    void aSignalCrossesABusAtOnce() {
        List<BoardDesign> boards = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            boards.add(inverter(i == 0 ? "" : "S" + i, "S" + (i + 1), 5));
        }
        plugIn(boards);
        // the supply on the third board, the input on the first and the output on the last: none of them has another wire
        wire(supply, 0, on.get(2), "VCC");
        wire(supply, 1, on.get(2), "GND");
        SignalSourceDevice low = add(new SignalSourceDevice(SUPPLY + 1, Waveform.dc(0), 10, Device.Domain.DC));
        SignalSourceDevice high = add(new SignalSourceDevice(SUPPLY + 2, Waveform.dc(5), 10, Device.Domain.DC));
        wire(low, 1, on.get(0), "GND");
        wire(high, 1, on.get(0), "GND");
        var wire = grid.connect(low.terminal(0), on.get(0).terminal(pin(on.get(0), "IN 1")), Wire.Gauge.LIGHT, 2);
        run(6);
        BoardDevice last = on.get(5);
        assertEquals(0, last.pinVoltage(pin(last, "S6")), 0.2, "six times over is what went in");
        assertEquals(5, on.get(5).supplyVoltage(), 0.05, "one supply feeds them all");
        grid.disconnect(wire);
        wire(high, 0, on.get(0), "IN 1");
        run(4); // in, across, out, and read: as for one board by itself
        assertEquals(5, last.pinVoltage(pin(last, "S6")), 0.2);
    }

    @Test
    void aPinThatOnlyOneBoardHasStaysAPost() {
        plugIn(List.of(inverter("GO", "BOTH", 5), inverter("both", "", 5)));
        assertFalse(on.get(0).board().pinPlugged(pin(on.get(0), "GO")));
        assertTrue(on.get(0).board().pinCoupled(pin(on.get(0), "GO")));
        assertTrue(on.get(0).board().pinPlugged(pin(on.get(0), "BOTH")), "whatever the letters' case");
        assertFalse(on.get(0).board().pinCoupled(pin(on.get(0), "BOTH")));
        assertTrue(on.get(1).board().pinPlugged(pin(on.get(1), "both")));
        assertFalse(on.get(1).board().pinPlugged(pin(on.get(1), "OUT 1")), "a pin of no name is no wire of the bus");
    }

    @Test
    void aBusHasTheVoltsOfMostOfItsBoards() {
        BoardDesign five = inverter("A", "B", 5), twelve = inverter("B", "C", 12);
        assertEquals(5, BoardBus.volts(List.of(five, twelve, five)));
        assertEquals(12, BoardBus.volts(List.of(five, twelve, twelve)));
        assertTrue(BoardBus.fits(new Board(five), 5));
        assertFalse(BoardBus.fits(new Board(twelve), 5));
        assertFalse(BoardBus.fits(new Board(new BoardDesign()), 5), "no ground");
    }

    @Test
    void tooManyVoltsBurnWhatIsOnTheBus() {
        plugIn(List.of(inverter("", "A", 5), inverter("A", "", 5)));
        SignalSourceDevice more = add(new SignalSourceDevice(SUPPLY + 1, Waveform.dc(24), 0.1, Device.Domain.DC));
        wire(more, 0, on.get(0), "VCC");
        wire(more, 1, on.get(0), "GND");
        run(5);
        assertTrue(on.get(0).burnt());
        assertTrue(on.get(1).burnt());
    }

    @Test
    void aBoardThatLeavesTakesNothingWithIt() {
        plugIn(List.of(inverter("", "A", 5), inverter("A", "", 5), inverter("X", "Y", 5)));
        wire(supply, 0, on.get(0), "VCC");
        wire(supply, 1, on.get(0), "GND");
        run(4);
        assertEquals(0, on.get(1).pinVoltage(pin(on.get(1), "OUT 1")), 0.2);
        grid.removeDevice(on.get(2).id());
        run(4);
        assertFalse(on.get(0).burnt());
        assertEquals(0, on.get(1).pinVoltage(pin(on.get(1), "OUT 1")), 0.2);
    }

    /** The Voltaic-65 as it stands in the world: six boards, a screen and a keyboard, a supply on one, a wire from an output to an input. */
    @Test
    void theComputerRunsItsBasic() throws IOException {
        List<BoardDesign> boards = new ArrayList<>();
        for (String n : List.of("processor", "memory", "program", "clock", "outputs", "inputs", "own")) {
            boards.add(BoardDesign.decode(Files.readString(COMPUTER.resolve("voltaic65_" + n + ".pcb")).trim()));
        }
        BoardDesign lookout = new BoardDesign(); // (nothing but three pins, for a comparator to read a wire of the bus)
        lookout.setSupplyVoltage(5);
        lookout.addPin(new BoardDesign.Pin(PinKind.VCC, 1, 2, 2));
        lookout.addPin(new BoardDesign.Pin(PinKind.GND, 1, 4, 2));
        lookout.addPin(new BoardDesign.Pin(PinKind.OUT, 1, 6, 2, 0, "OUT 4"));
        boards.add(lookout);
        LedScreen screen = new LedScreen(2, 1, Programs.font());
        Keyboard keyboard = new Keyboard();
        plugIn(boards, screen, keyboard);
        BoardDevice clock = on.get(3), outputs = on.get(4), inputs = on.get(5);
        for (int i = 0; i < clock.design().parts().size(); i++) {
            if (clock.design().parts().get(i).kind() == Kind.POT) {
                clock.setControl(i, 1);
            }
        }
        wire(supply, 0, on.get(1), "VCC");
        wire(supply, 1, on.get(1), "GND");
        grid.connect(outputs.terminal(pin(outputs, "OUT 3")), inputs.terminal(pin(inputs, "IN 6")), Wire.Gauge.LIGHT, 2);
        ResistorDevice lamp = add(new ResistorDevice(SUPPLY + 1, 1000));
        wire(lamp, 0, outputs, "OUT 1");
        wire(lamp, 1, outputs, "GND");
        waitFor(screen, "READY.");
        // (letters come out as capitals, without SHIFT)
        keyboard.feed("print 6*7\r");
        waitFor(screen, "42");
        keyboard.feed("t=time: wait 16: print (time-t)/4;\" quarters\"\r"); // (its clock is the keyboard's)
        waitFor(screen, "4 QUARTERS");
        keyboard.feed("out 13: wait 4: print \"in \";in(0)\r");
        waitFor(screen, "IN 32");
        assertEquals(5, outputs.pinVoltage(pin(outputs, "OUT 1")), 0.3);
        assertEquals(0, outputs.pinVoltage(pin(outputs, "OUT 2")), 0.2);
        assertEquals(5, inputs.pinVoltage(pin(inputs, "IN 6")), 0.3);
        assertTrue(BoardBus.fits(new Board(lookout), 5));
        assertEquals(5, on.get(7).pinVoltage(pin(on.get(7), "OUT 4")), 0.3);
        // the board that players begin theirs with, which has the addresses from $9000 on, and nobody else answers there
        BoardDevice own = on.get(6);
        grid.connect(own.terminal(pin(own, "X2")), own.terminal(pin(own, "Y5")), Wire.Gauge.LIGHT, 2);
        keyboard.feed("poke $9000,$c2: wait 4: print \"own \";peek($9000);in(0)\r");
        waitFor(screen, "OWN 1632");
        assertEquals(5, own.pinVoltage(pin(own, "X8")), 0.3);
        assertEquals(0, own.pinVoltage(pin(own, "X1")), 0.2);
        on.forEach(b -> assertFalse(b.burnt(), () -> b.design().name() + ": " + b.burnCause()));
    }

    /** The three ports, as BASIC has them: lines somebody else writes, strengths each way, and a counter with a clerk. */
    @Test
    void thePortsAnswer() throws IOException {
        List<BoardDesign> boards = new ArrayList<>();
        for (String n : List.of("processor", "memory", "program", "clock", "own")) {
            boards.add(BoardDesign.decode(Files.readString(COMPUTER.resolve("voltaic65_" + n + ".pcb")).trim()));
        }
        LedScreen screen = new LedScreen(3, 2, Programs.font());
        Keyboard keyboard = new Keyboard();
        MeterPort meters = new MeterPort();
        LinkPort links = new LinkPort();
        StockPort counter = new StockPort();
        plugIn(boards, screen, keyboard, meters, links, counter);
        wire(supply, 0, on.get(1), "VCC");
        wire(supply, 1, on.get(1), "GND");
        meters.show(0, "119.6 V");
        meters.show(31, "-2.35 kW");
        links.hear(4, 9);
        List<String> asked = new ArrayList<>();
        counter.staff(new StockPort.Clerk() {
            @Override
            public int count(String thing) {
                asked.add(thing);
                return thing.equals("IRON INGOT") ? 1234 : 0;
            }

            @Override
            public int order(String thing, int many, String address) {
                asked.add(many + " " + thing + " to " + address);
                return many - 1;
            }

            @Override
            public String name(int n) {
                return n == 2 ? "BRASS SHEET" : "";
            }
        });
        waitFor(screen, "READY.");
        keyboard.feed("print meter(1);meter(32);meter$(1);\"/\";meter$(2);\"/\";meter$(32)\r");
        waitFor(screen, "120-2350119.6 V//-2.35 KW".replace("KW", "kW"));
        assertEquals(0, links.sent(2), "all are off until a program says otherwise");
        keyboard.feed("link 3,12:link 16,7:print link(5);link(6)\r");
        waitFor(screen, "90");
        run(3);
        assertEquals(12, links.sent(2));
        assertEquals(7, links.sent(15));
        assertEquals(0, links.sent(0));
        keyboard.feed("a$=\"iron\":print stock(a$+\" ingot\");stock(\"gold\");\"/\";stock$(2);stock$(3)\r");
        waitFor(screen, "12340/BRASS SHEET");
        keyboard.feed("order 300,a$+\" sheet\",\"press\":print sent;\" sent\"\r");
        waitFor(screen, "299 SENT");
        assertEquals(List.of("IRON INGOT", "GOLD", "300 IRON SHEET to PRESS"), asked);
        // what goes on while the program asks over and over: no answer is lost, none comes twice
        keyboard.feed("10 for i=1 to 60:if stock(\"iron ingot\")<>1234 or meter(1)<100 then print \"wrong\"\r20 next:print \"done\"\rrun\r");
        for (int i = 0; i < 80; i++) {
            meters.show(0, 100 + 7 * i + " V");
            run(3);
        }
        waitFor(screen, "DONE");
        assertFalse(screen.text().contains("WRONG\n"), screen.text());
        assertEquals(63, asked.size());
        // the lowest of the addresses is for boards of one's own
        BoardDevice own = on.get(4);
        grid.connect(own.terminal(pin(own, "X2")), own.terminal(pin(own, "Y5")), Wire.Gauge.LIGHT, 2);
        keyboard.feed("poke $9000,$c2: wait 4: print \"own \";peek($97ff)\r");
        waitFor(screen, "OWN 16");
        on.forEach(b -> assertFalse(b.burnt(), () -> b.design().name() + ": " + b.burnCause()));
    }

    /** Its five volts from the bus's own regulators, which get a rough ten. */
    @Test
    void theComputerRunsFromRoughVolts() throws IOException {
        List<BoardDesign> boards = new ArrayList<>();
        for (String n : List.of("processor", "memory", "program", "clock", "regulators", "regulators")) {
            boards.add(BoardDesign.decode(Files.readString(COMPUTER.resolve("voltaic65_" + n + ".pcb")).trim()));
        }
        LedScreen screen = new LedScreen(2, 1, Programs.font());
        plugIn(boards, screen, new Keyboard());
        // (the second of the regulator cards has its supply from the bus)
        ((SignalSourceDevice) supply).setWaveform(Waveform.dc(10));
        wire(supply, 0, on.get(4), "RAW");
        wire(supply, 1, on.get(4), "GND");
        waitFor(screen, "READY.");
        assertEquals(5, bus.supplyVoltage(), 0.05);
    }

    /** A dynamo takes seconds to build up its voltage: the processor is held until the bus has enough of it. */
    @Test
    void theComputerStartsOnASupplyThatRisesSlowly() throws IOException {
        List<BoardDesign> boards = new ArrayList<>();
        for (String n : List.of("processor", "memory", "program", "clock", "regulators")) {
            boards.add(BoardDesign.decode(Files.readString(COMPUTER.resolve("voltaic65_" + n + ".pcb")).trim()));
        }
        LedScreen screen = new LedScreen(2, 1, Programs.font());
        plugIn(boards, screen, new Keyboard());
        wire(supply, 0, on.get(4), "RAW");
        wire(supply, 1, on.get(4), "GND");
        for (int i = 0; i <= 60; i++) {
            ((SignalSourceDevice) supply).setWaveform(Waveform.dc(i / 6.0));
            run(1);
        }
        waitFor(screen, "READY.");
        // and when it sags, the processor starts again rather than running on at too little
        ((SignalSourceDevice) supply).setWaveform(Waveform.dc(5));
        run(10);
        ((SignalSourceDevice) supply).setWaveform(Waveform.dc(10));
        run(4);
        waitFor(screen, "READY.");
    }

    /** With a newer BASIC than it was saved with, the processor went on in the middle of something else, and the computer hung. */
    @Test
    void withAnotherProgramMemoryTheComputerStartsAfresh() throws IOException {
        List<BoardDesign> boards = new ArrayList<>();
        for (String n : List.of("processor", "memory", "program", "clock", "regulators")) {
            boards.add(BoardDesign.decode(Files.readString(COMPUTER.resolve("voltaic65_" + n + ".pcb")).trim()));
        }
        String program = boards.get(2).encode();
        BoardDesign other = BoardDesign.decode(program.replace(",BASIC;", ",OUTPOST;"));
        assertFalse(program.equals(other.encode()));
        List<BoardDesign> before = new ArrayList<>(boards);
        before.set(2, other);
        byte[] standing = null;
        for (List<BoardDesign> its : List.of(before, boards)) {
            world();
            LedScreen screen = new LedScreen(2, 1, Programs.font());
            plugIn(its, screen, new Keyboard());
            assertTrue(standing == null || !bus.goOnFrom(standing));
            ((SignalSourceDevice) supply).setWaveform(Waveform.dc(10));
            wire(supply, 0, on.get(4), "RAW");
            wire(supply, 1, on.get(4), "GND");
            if (standing == null) {
                run(20);
                standing = bus.standing();
                assertTrue(standing.length > 32768, "its memory is in it");
            } else {
                waitFor(screen, "READY.");
            }
        }
    }

    /** The volts of a factory's computer come from a dynamo, whose armature has a current that won't be stopped: not by a world loaded again either. */
    @Test
    void theComputerGoesOnOnItsDynamo() throws IOException {
        List<BoardDesign> boards = new ArrayList<>();
        for (String n : List.of("processor", "memory", "program", "clock", "regulators", "regulators")) {
            boards.add(BoardDesign.decode(Files.readString(COMPUTER.resolve("voltaic65_" + n + ".pcb")).trim()));
        }
        LedScreen screen = new LedScreen(4, 3, Programs.font());
        Keyboard keyboard = new Keyboard();
        plugIn(boards, screen, keyboard);
        WoundDcMachineDevice dynamo = dynamo(on.get(4));
        waitFor(screen, "READY.");
        keyboard.feed("cls:color 15,15:cls:for i=1 to 500:next:cls:print i\r");
        run(90);
        assertTrue(screen.amps() > 3, screen::text);
        byte[] standing = bus.standing();
        double field = dynamo.machineState().fieldCurrent, armature = dynamo.machineState().armatureCurrent;

        world();
        screen = new LedScreen(4, 3, Programs.font());
        plugIn(standing, boards, screen, new Keyboard());
        dynamo = dynamo(on.get(4));
        dynamo.machineState().fieldCurrent = field;
        dynamo.machineState().armatureCurrent = armature;
        for (int i = 0; i < 20; i++) {
            // (a server that has just come up gives a network next to no time: a few microseconds of its first ticks)
            grid.setBudgetNanos(i < 5 ? 1 : Long.MAX_VALUE);
            run(1);
            for (BoardDevice b : on) {
                assertFalse(b.burnt(), () -> b.design().name() + ": " + b.burnCause());
            }
        }
        waitFor(screen, "501");
    }

    /**
     * A screen that turns white takes ten amperes more from one moment to the next, and an armature's current takes its time. The volts
     * fell so low that the computer started over, though not at every moment within a tick: with one language it did, with the next not.
     */
    @Test
    void aWhiteScreenDoesNotStopItOnItsDynamo() throws IOException {
        List<BoardDesign> boards = new ArrayList<>();
        for (String n : List.of("processor", "memory", "program", "clock", "regulators", "regulators")) {
            boards.add(BoardDesign.decode(Files.readString(COMPUTER.resolve("voltaic65_" + n + ".pcb")).trim()));
        }
        for (String before : List.of("", "x=1:", "x=1:y=x:", "x=rnd(9):")) {
            world();
            LedScreen screen = new LedScreen(4, 3, Programs.font());
            Keyboard keyboard = new Keyboard();
            plugIn(boards, screen, keyboard);
            dynamo(on.get(4));
            waitFor(screen, "READY.");
            keyboard.feed(before + "cls:color 15,15:cls:for i=1 to 500:next:cls:print i\r");
            double low = 5;
            for (int i = 0; i < 125; i++) {
                run(1);
                low = Math.min(low, on.get(0).pinVoltage(pin(on.get(0), "VCC")));
            }
            assertTrue(low > 4.5, before + low);
            waitFor(screen, "501");
        }
    }

    /**
     * The volts of a warm regulator are a little higher than those of a cold one. So of several side by side one took all the
     * load, got warmer still, and after some minutes switched itself off, and the computer lost its supply. A small resistor
     * behind each has them share it.
     */
    @Test
    void regulatorsSideBySideShareTheLoad() throws IOException {
        BoardDesign card = BoardDesign.decode(Files.readString(COMPUTER.resolve("voltaic65_regulators.pcb")).trim());
        plugIn(List.of(card, card));
        dynamo(on.get(0));
        ResistorDevice load = add(new ResistorDevice(SUPPLY + 2, 3));
        wire(load, 0, on.get(0), "VCC");
        wire(load, 1, on.get(0), "GND");
        run(20 * 60);
        for (BoardDevice b : on) {
            assertEquals(5, b.board().pinVoltage(pin(b, "VCC")), 0.1);
            for (int i = 0; i < card.parts().size(); i++) {
                if (card.parts().get(i).kind() == Kind.REGULATOR_5V) {
                    assertEquals(50, 100 * b.indicators()[2 * i], 10, "each of the six has a sixth of 1.6 A");
                }
            }
        }
    }

    /** The noise in a screen's memory when the power comes on would take six amperes to show. */
    @Test
    void aScreenIsDarkUntilSomethingIsWritten() throws IOException {
        List<BoardDesign> boards = new ArrayList<>();
        for (String n : List.of("processor", "memory", "program", "clock")) {
            boards.add(BoardDesign.decode(Files.readString(COMPUTER.resolve("voltaic65_" + n + ".pcb")).trim()));
        }
        LedScreen screen = new LedScreen(4, 3, Programs.font());
        plugIn(boards, screen, new Keyboard());
        wire(supply, 0, on.get(1), "VCC");
        wire(supply, 1, on.get(1), "GND");
        int bright = 0;
        for (int i = 0; i < 400 && !screen.text().contains("READY."); i++) {
            run(1);
            bright += screen.amps() > 1 ? 1 : 0;
        }
        assertTrue(screen.text().contains("READY."), screen::text);
        assertTrue(bright <= 1, bright + " ticks of noise");
    }

    /** A dynamo that turns slowly, its field on the test's supply, at the RAW pin of a regulator card. */
    private WoundDcMachineDevice dynamo(BoardDevice card) {
        ((SignalSourceDevice) supply).setWaveform(Waveform.dc(120));
        WoundDcMachineDevice dynamo = add(new WoundDcMachineDevice(SUPPLY + 1, new WoundDcMachineDevice.Rating(120, 128, 20, 0.05, 0.03, 0.6, true)));
        dynamo.setRpm(12);
        for (int pole = 0; pole < 2; pole++) {
            grid.connect(supply.terminal(pole), dynamo.terminal(2 + pole), Wire.Gauge.LIGHT, 10);
            grid.connect(dynamo.terminal(pole), card.terminal(pin(card, pole == 0 ? "RAW" : "GND")), Wire.Gauge.HEAVY, 40);
        }
        return dynamo;
    }

    @Test
    void aMeterPortFindsTheNumberInAText() {
        Object[][] cases = {{"119.6 V", 120}, {"-2.35 kW", -2350}, {"2.4k", 2400}, {"1,234 Items", 1234}, {"1.234,5", 1235}, {"3,5 A", 4}, {"", 0},
            {"Off", 0}, {"250 mV", 0}, {"1500 mA", 2}, {"0.1 MW", 32767}, {"87%", 87}, {"64 RPM", 64}, {"12 Minutes", 12}, {"16,384 su", 16384},
            {"2 matters", 2}, {"No. 7", 7}, {"1\u00a0234\u00a0567 J", 32767}, {"−5 A", -5}};
        for (Object[] c : cases) {
            assertEquals(c[1], MeterPort.number((String) c[0]), (String) c[0]);
        }
    }

    /** On a server that has next to no time for it the computer is slow, but every key arrives, once and in its turn. */
    @Test
    void noKeyIsLostOnABusyServer() throws IOException {
        List<BoardDesign> boards = new ArrayList<>();
        for (String n : List.of("processor", "memory", "program", "clock")) {
            boards.add(BoardDesign.decode(Files.readString(COMPUTER.resolve("voltaic65_" + n + ".pcb")).trim()));
        }
        LedScreen screen = new LedScreen(2, 1, Programs.font());
        Keyboard keyboard = new Keyboard();
        plugIn(boards, screen, keyboard);
        wire(supply, 0, on.get(1), "VCC");
        wire(supply, 1, on.get(1), "GND");
        waitFor(screen, "READY.");
        host.simulator().setBudgetNanos(1);
        keyboard.feed("print \"sphinx of quartz\"\r");
        for (int i = 0; i < 400; i++) {
            run(1);
            keyboard.tick(true); // (an exchange in which it got no further at all)
        }
        host.simulator().setBudgetNanos(Long.MAX_VALUE);
        waitFor(screen, "SPHINX OF QUARTZ");
        // with time enough it takes them as fast as BASIC reads them
        keyboard.feed("print \"judge my vow, black sphinx\"\r");
        int ticks = 0;
        while (!screen.text().contains("\nJUDGE MY VOW, BLACK SPHINX\n")) {
            run(1);
            assertTrue(++ticks < 60, screen.text());
        }
        byte[] picture = screen.picture();
        int cursors = 0;
        for (int colours = LedScreen.PLACE - 1; colours < picture.length; colours += LedScreen.PLACE) {
            cursors += picture[colours] == (byte) 0xA0 ? 1 : 0;
        }
        assertTrue(cursors <= 1, "the cursor leaves nothing behind: " + cursors);
    }

    /** A program goes to a tape recorder's head through the tape board, and comes back: levels out, a coil's millivolts back. */
    @Test
    void aProgramComesBackFromATape() throws IOException {
        saveAndLoad(() -> {});
    }

    /**
     * Neither the computer nor the wires to the recorder get their tick done in a tick, and each a different part of it every
     * time: the tape waits for them, and not a bit is lost.
     */
    @Test
    void aBusyServerLosesNothingOfATape() throws IOException {
        Random chance = new Random(65);
        patience = 5000;
        saveAndLoad(() -> {
            host.simulator().setBudgetNanos(chance.nextInt(4) == 0 ? Long.MAX_VALUE : 1_000_000L * (1 + chance.nextInt(8)));
            grid.setBudgetNanos(chance.nextInt(4) == 0 ? 1 : Long.MAX_VALUE);
        });
    }

    /** A tape that says nothing BASIC can read: it says that it listens, and when that was all, that it found nothing. */
    @Test
    void loadingFromATapeWithoutAProgramComesToAnEnd() throws IOException {
        TapeHeadDevice head = computerWithATape();
        MagneticTape tone = new MagneticTape();
        for (int cell = 0; cell < MagneticTape.CELLS_PER_SECOND; cell++) {
            tone.write(cell, cell / 7 % 2 == 0 ? 1 : -1);
        }
        keyboard.feed("load \"sum\"\r");
        waitFor(screen, "PRESS PLAY ON THE TAPE");
        run(20);
        assertFalse(screen.text().contains("LISTENING"));
        head.run(tone, 0, MagneticTape.CELLS_PER_SECOND, false);
        waitFor(screen, "LISTENING");
        run(200);
        assertFalse(screen.text().contains("NOT FOUND"), "ten seconds are not over");
        waitFor(screen, "NOT FOUND ON THE TAPE");
        keyboard.feed("print 6*7\r");
        waitFor(screen, "42");
    }

    /**
     * Has BASIC save a program on a tape, forget it, load it and run it; {@code tick} goes before each of the game's while the tape turns.
     * There is one of its name among the computer's own, but in quotes the one on the tape is meant.
     */
    private void saveAndLoad(Runnable tick) throws IOException {
        TapeHeadDevice head = computerWithATape();
        MagneticTape tape = new MagneticTape();
        keyboard.feed("10 print 6*7\rsave \"snake\"\r");
        waitFor(screen, "PRESS RECORD, THEN RETURN");
        head.run(tape, 0, MagneticTape.CELLS_PER_SECOND, true);
        keyboard.feed("\r");
        beforeTick = tick;
        waitFor(screen, "SAVED. PRESS STOP");
        head.run(tape, 0, 0, false);
        keyboard.feed("new\rcls\rrun\rload \"snake\"\r");
        waitFor(screen, "PRESS PLAY ON THE TAPE");
        head.run(tape, 0, MagneticTape.CELLS_PER_SECOND, false);
        waitFor(screen, "LOADING.");
        head.run(tape, 0, 0, false);
        assertFalse(screen.text().contains("42"), "it was forgotten");
        keyboard.feed("run\r");
        waitFor(screen, "42");
        on.forEach(b -> assertFalse(b.burnt(), () -> b.design().name() + ": " + b.burnCause()));
    }

    private LedScreen screen;
    private Keyboard keyboard;

    /** The least of the computer's cards that BASIC and the tape need, ready for a line, and the head of a recorder on the tape's. */
    private TapeHeadDevice computerWithATape() throws IOException {
        List<BoardDesign> boards = new ArrayList<>();
        for (String n : List.of("processor", "memory", "program", "clock", "tape")) {
            boards.add(BoardDesign.decode(Files.readString(COMPUTER.resolve("voltaic65_" + n + ".pcb")).trim()));
        }
        screen = new LedScreen(2, 2, Programs.font());
        keyboard = new Keyboard();
        plugIn(boards, screen, keyboard);
        BoardDevice card = on.get(4);
        wire(supply, 0, on.get(1), "VCC");
        wire(supply, 1, on.get(1), "GND");
        TapeHeadDevice head = add(new TapeHeadDevice(SUPPLY + 1));
        wire(head, TapeHeadDevice.RECORD, card, "REC");
        wire(head, TapeHeadDevice.PLAY, card, "PLAY");
        wire(head, TapeHeadDevice.COMMON, card, "GND");
        waitFor(screen, "READY.");
        return head;
    }

    /**
     * In a tick that has no time but for a step, that may be the microsecond of a clock's edge: what the chips draw then is no
     * measure of what they draw. The supply's volts once fell for it in the next tick, and the computer started over.
     */
    @Test
    void aScrapOfATickIsNoStrainOnTheSupply() throws IOException {
        TapeHeadDevice head = computerWithATape();
        keyboard.feed("10 poke $8301,2: goto 10\rrun\r"); // (the port sends its tone)
        waitFor(screen, "RUN");
        head.run(new MagneticTape(), 0, MagneticTape.CELLS_PER_SECOND, true); // (which has the board take short steps)
        run(20);
        double least = 5;
        int scraps = 0;
        for (int i = 0; i < 2500; i++) {
            if (bus.circuit().advance(BoardDevice.EXCHANGE_SECONDS, System.nanoTime()).covered() < 1e-6) {
                scraps++;
                bus.circuit().advance(2e-5, Long.MAX_VALUE);
                least = Math.min(least, bus.wireVoltage("+5V"));
            }
        }
        assertTrue(scraps > 20, "scraps: " + scraps);
        assertEquals(5, least, 0.1);
    }

    /** The game is saved and left while a program runs, and it goes on where it was when the world is there again. */
    @Test
    void theComputerGoesOnWhereItWasSaved() throws IOException {
        List<BoardDesign> boards = new ArrayList<>();
        for (String n : List.of("processor", "memory", "program", "clock", "outputs")) {
            boards.add(BoardDesign.decode(Files.readString(COMPUTER.resolve("voltaic65_" + n + ".pcb")).trim()));
        }
        LedScreen screen = new LedScreen(2, 1, Programs.font());
        Keyboard keyboard = new Keyboard();
        MeterPort meters = new MeterPort();
        LinkPort links = new LinkPort();
        plugIn(boards, screen, keyboard, meters, links);
        meters.show(0, "119.6 V");
        links.hear(4, 9);
        wire(supply, 0, on.get(1), "VCC");
        wire(supply, 1, on.get(1), "GND");
        waitFor(screen, "READY.");
        keyboard.feed("10 out 5:link 3,12:for i=1 to 300:next:print i;\"/\";meter(1);\"/\";meter$(1);\"/\";link(5)\rrun\r");
        waitFor(screen, "RUN");
        run(20);
        assertEquals(5, on.get(4).pinVoltage(pin(on.get(4), "OUT 1")), 0.3);
        assertEquals(12, links.sent(2));
        byte[] standing = bus.standing();
        String text = screen.text();
        run(3);
        assertTrue(standing.length > 32768, "its memory is in it");

        world();
        screen = new LedScreen(2, 1, Programs.font());
        links = new LinkPort();
        plugIn(boards, screen, new Keyboard(), new MeterPort(), links);
        assertTrue(bus.goOnFrom(standing));
        // what it had switched on stays on, or a factory would stop whenever its world is loaded
        assertEquals(12, links.sent(2));
        run(10); // (what feeds it isn't there at once)
        assertEquals(12, links.sent(2));
        assertArrayEquals(standing, bus.standing(), "saved again before it went on");
        wire(supply, 0, on.get(1), "VCC");
        wire(supply, 1, on.get(1), "GND");
        for (int i = 0; i < 2; i++) {
            run(1);
            assertEquals(12, links.sent(2));
        }
        assertEquals(text, screen.text());
        waitFor(screen, "301/120/119.6 V/9"); // (and its meters said what they had said, though nobody has shown them anything yet)
        assertTrue(screen.text().contains("RUN\n301/"), "it didn't start over");
        assertEquals(5, on.get(4).pinVoltage(pin(on.get(4), "OUT 1")), 0.3);
        ((SignalSourceDevice) supply).setWaveform(Waveform.dc(0));
        run(20);
        assertEquals(0, links.sent(2), "without power it sends nothing");

        world();
        plugIn(boards.subList(0, 4), new LedScreen(2, 1, Programs.font()), new Keyboard());
        assertFalse(bus.goOnFrom(standing), "another computer");
    }

    /** Runs until {@code text} is a line on the screen. */
    private void waitFor(LedScreen screen, String text) {
        for (int i = 0; i < patience; i++) {
            run(1);
            if (screen.text().lines().anyMatch(text::equals)) {
                return;
            }
        }
        throw new AssertionError("no \"" + text + "\" on the screen:\n" + screen.text());
    }
}
