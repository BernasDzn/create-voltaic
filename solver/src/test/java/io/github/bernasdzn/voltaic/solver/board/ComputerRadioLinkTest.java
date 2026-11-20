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

import static io.github.bernasdzn.voltaic.solver.board.AmplifierLayoutTest.index;
import static io.github.bernasdzn.voltaic.solver.board.AmplifierLayoutTest.pin;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.element.VacuumTube;
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Connection;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A Voltaic-4 computer sending its results to a far station, as the guide wires it: the
 * accumulator's A0-3 on the data sender's IN 1-4 and the OUT instruction's line (memory D4)
 * on SEND, so every OUT also sends A. The program pads each OUT with idle steps (00) so a
 * word has time to go out before the next. At the far end the data receiver's OUT 1-4 feed
 * a second output board, clocked by READY, which keeps and shows each word.
 */
class ComputerRadioLinkTest {
    private static final double DT = 0.05;
    private static final Path COMPUTER = Path.of("..", "docs", "layouts", "computer");
    /** 0: A = 0. 1: A += 3. 2: OUT (and send). 3-10: idle. 11: jump to 1. Eleven steps a word. */
    static final String PROGRAM = "604310000000000000000081";

    private final ElectricalGrid g = new ElectricalGrid();
    private long ids = 1000;

    private BoardDevice add(BoardDesign d) {
        BoardDevice b = new BoardDevice(ids++, d, false);
        g.addDevice(b);
        return b;
    }

    private static BoardDesign computerBoard(String file) throws IOException {
        String text = Files.readString(COMPUTER.resolve(file)).trim();
        return BoardDesign.decode(text.replace("60104381", PROGRAM));
    }

    private static int pinOf(BoardDevice b, PinKind kind, int index) {
        List<BoardDesign.Pin> pins = b.board().design().pins();
        for (int i = 0; i < pins.size(); i++) {
            if (pins.get(i).kind() == kind && pins.get(i).index() == index) {
                return i;
            }
        }
        throw new AssertionError("no " + kind + index);
    }

    private void wire(Device a, int ta, BoardDevice b, PinKind kind, int index) {
        g.connect(a.terminal(ta), b.terminal(pinOf(b, kind, index)), Wire.Gauge.LIGHT, 3);
    }

    private void pins(BoardDevice a, int out, BoardDevice b, int in) {
        g.connect(a.terminal(pinOf(a, PinKind.OUT, out)), b.terminal(pinOf(b, PinKind.IN, in)), Wire.Gauge.LIGHT, 3);
    }

    private SignalSourceDevice source(Waveform w) {
        SignalSourceDevice s = new SignalSourceDevice(ids++, w, 0.01, Device.Domain.DC);
        g.addDevice(s);
        return s;
    }

    private static int word(BoardDevice b) {
        int w = 0;
        for (int i = 0; i < 4; i++) {
            double v = b.pinVoltage(pinOf(b, PinKind.OUT, 1 + i));
            if (v > 0.5 && v < 4.5) {
                return -1;
            }
            w |= (v > 2.5 ? 1 : 0) << i;
        }
        return w;
    }

    /** The sending station: the computer and its data sender. */
    private record Station(List<BoardDevice> boards, BoardDevice sender, SignalSourceDevice clear) {
    }

    private Station computerWithSender() throws IOException {
        BoardDevice pc = add(computerBoard("program_counter.pcb")), rom = add(computerBoard("program_memory.pcb")),
            acc = add(computerBoard("accumulator.pcb")), out = add(computerBoard("output.pcb")),
            snd = add(DataLinkLayoutsTest.design("data_sender.pcb"));
        SignalSourceDevice supply = source(Waveform.dc(5));
        Waveform square = new Waveform();
        square.shape = Waveform.Shape.SQUARE;
        square.frequency = 2;
        square.amplitude = 2.5;
        square.offset = 2.5;
        SignalSourceDevice clock = new SignalSourceDevice(ids++, square, 50, Device.Domain.DC);
        g.addDevice(clock);
        SignalSourceDevice clear = source(Waveform.dc(5));
        for (BoardDevice b : List.of(pc, rom, acc, out, snd)) {
            wire(supply, 0, b, PinKind.VCC, 1);
            wire(supply, 1, b, PinKind.GND, 1);
        }
        g.connect(clock.terminal(1), supply.terminal(1), Wire.Gauge.LIGHT, 3);
        g.connect(clear.terminal(1), supply.terminal(1), Wire.Gauge.LIGHT, 3);
        for (BoardDevice b : List.of(pc, acc, out)) {
            wire(clock, 0, b, PinKind.IN, 1);
            wire(clear, 0, b, PinKind.IN, 2);
        }
        for (int i = 0; i < 4; i++) {
            pins(rom, 1 + i, pc, 4 + i);
            pins(rom, 1 + i, acc, 5 + i);
            pins(pc, 1 + i, rom, 1 + i);
            pins(acc, 1 + i, out, 4 + i);
            pins(acc, 1 + i, snd, 1 + i);  // A0-3 to the sender's IN 1-4
        }
        pins(rom, 8, pc, 3);
        pins(rom, 7, acc, 3);
        pins(rom, 6, acc, 4);
        pins(rom, 5, out, 3);
        pins(rom, 5, snd, 5);  // D4 (OUT) is SEND too
        return new Station(List.of(pc, rom, acc, out, snd), snd, clear);
    }

    /** The far end: a data receiver and an output board that READY clocks. */
    private record Far(BoardDevice receiver, BoardDevice display) {
    }

    private Far receiverWithDisplay() throws IOException {
        BoardDevice rcv = add(DataLinkLayoutsTest.design("data_receiver.pcb")), show = add(computerBoard("output.pcb"));
        SignalSourceDevice supply = source(Waveform.dc(5));
        for (BoardDevice b : List.of(rcv, show)) {
            wire(supply, 0, b, PinKind.VCC, 1);
            wire(supply, 1, b, PinKind.GND, 1);
        }
        pins(rcv, 5, show, 1);  // READY clocks the display
        wire(supply, 0, show, PinKind.IN, 3);  // OUT held high: every READY takes the word
        for (int i = 0; i < 4; i++) {
            pins(rcv, 1 + i, show, 4 + i);
        }
        return new Far(rcv, show);
    }

    /**
     * Lets the computer run (CLR released) until the far display shows 12, the fourth word it
     * sends (3, 6, 9, 12), or time runs out; returns each new word the display showed.
     */
    private static List<Integer> run(BoardHost host, Station st, Far far, List<BoardDevice> all) {
        List<Integer> shown = new ArrayList<>();
        int last = -2;
        for (int t = 0; t < 700 && last != 12; t++) {
            if (t == 17) {
                st.clear().setWaveform(Waveform.dc(0));
            }
            host.tick(DT);
            for (BoardDevice b : all) {
                assertFalse(b.burnt(), b.board().design().name() + " burnt at tick " + t + ": " + b.burnCause());
            }
            int w = word(far.display());
            if (t > 22 && w >= 0 && w != last) {
                shown.add(w);
                last = w;
            }
        }
        return shown;
    }

    /** The first word after power-up may be garbled; after it the far end follows the count. */
    private static void assertCounts(List<Integer> shown) {
        assertTrue(shown.size() >= 3, "words: " + shown);
        assertEquals(List.of(6, 9, 12), shown.subList(shown.size() - 3, shown.size()), "counts in threes: " + shown);
    }

    @Test
    void theComputerSendsItsResultsByWire() throws IOException {
        Station st = computerWithSender();
        Far far = receiverWithDisplay();
        g.connect(st.sender().terminal(pinOf(st.sender(), PinKind.OUT, 1)),
            far.receiver().terminal(pinOf(far.receiver(), PinKind.IN, 1)), Wire.Gauge.LIGHT, 3);
        g.connect(st.sender().terminal(pinOf(st.sender(), PinKind.GND, 1)),
            far.receiver().terminal(pinOf(far.receiver(), PinKind.GND, 1)), Wire.Gauge.LIGHT, 3);
        List<BoardDevice> all = new ArrayList<>(st.boards());
        all.addAll(List.of(far.receiver(), far.display()));
        assertCounts(run(new BoardHost(g), st, far, all));
    }

    /**
     * The same over the air: the sender keys a keyed valve transmitter; 200 blocks off a
     * one-valve set, amplifier and tone detector give the line back to the data receiver.
     */
    @Test
    void theComputerSendsItsResultsOverTheAir() throws IOException {
        Station st = computerWithSender();
        Far far = receiverWithDisplay();
        BoardDesign td = MorseLayoutsTest.keyedTransmitter(), rd = RadioLayoutsTest.oneValveReceiver(),
            ad = AmplifierLayoutTest.amplifier(), dd = MorseLayoutsTest.toneDetector();
        BoardDevice tx = add(td), rx = add(rd), amp = add(ad), det = add(dd);
        MorseLayoutsTest.supply(g, tx, td, 1, 90);
        MorseLayoutsTest.supply(g, tx, td, 2, 6.3);
        MorseLayoutsTest.supply(g, rx, rd, 1, 22.5);
        MorseLayoutsTest.supply(g, rx, rd, 2, 6.3);
        MorseLayoutsTest.supply(g, amp, ad, 1, 12);
        MorseLayoutsTest.supply(g, det, dd, 1, 12);
        // a steady key for tuning in, swapped for the sender's line afterwards
        SignalSourceDevice key = new SignalSourceDevice(ids++, Waveform.dc(5), 100, Device.Domain.ANY);
        key.setKeyed(true);
        g.addDevice(key);
        Connection keyLine = g.connect(key.terminal(0), tx.terminal(pin(td, PinKind.IN)), Wire.Gauge.LIGHT, 2);
        g.connect(key.terminal(1), tx.terminal(pin(td, PinKind.GND)), Wire.Gauge.LIGHT, 2);
        g.connect(rx.terminal(pin(rd, PinKind.OUT)), amp.terminal(pin(ad, PinKind.IN)), Wire.Gauge.LIGHT, 2);
        g.connect(rx.terminal(pin(rd, PinKind.GND)), amp.terminal(pin(ad, PinKind.GND)), Wire.Gauge.LIGHT, 2);
        g.connect(amp.terminal(pin(ad, PinKind.OUT)), det.terminal(pin(dd, PinKind.IN)), Wire.Gauge.LIGHT, 2);
        g.connect(amp.terminal(pin(ad, PinKind.GND)), det.terminal(pin(dd, PinKind.GND)), Wire.Gauge.LIGHT, 2);
        g.connect(det.terminal(pin(dd, PinKind.OUT)), far.receiver().terminal(pinOf(far.receiver(), PinKind.IN, 1)),
            Wire.Gauge.LIGHT, 2);
        g.connect(det.terminal(pin(dd, PinKind.GND)), far.receiver().terminal(pinOf(far.receiver(), PinKind.GND, 1)),
            Wire.Gauge.LIGHT, 2);
        tx.setAerial(pin(td, PinKind.AERIAL), MorseLayoutsTest.mast(0), 25, 1e-6);
        rx.setAerial(pin(rd, PinKind.AERIAL), MorseLayoutsTest.mast(200), 25, 1e-6);
        BoardHost host = new BoardHost(g);
        host.tick(DT);
        ((VacuumTube) tx.board().element(index(td, Kind.TRIODE))).setHeat(1);
        ((VacuumTube) rx.board().element(index(rd, Kind.TRIODE))).setHeat(1);
        amp.setControl(index(ad, Kind.POT), 1);
        det.setControl(index(dd, Kind.POT), 0.3);
        for (int k = 0; k < 20; k++) {
            host.tick(DT);
        }
        MorseLayoutsTest.tune(host, tx, rx, rd);
        g.disconnect(keyLine);
        g.removeDevice(key.id());
        g.connect(st.sender().terminal(pinOf(st.sender(), PinKind.OUT, 1)), tx.terminal(pin(td, PinKind.IN)),
            Wire.Gauge.LIGHT, 2);
        g.connect(st.sender().terminal(pinOf(st.sender(), PinKind.GND, 1)), tx.terminal(pin(td, PinKind.GND)),
            Wire.Gauge.LIGHT, 2);
        List<BoardDevice> all = new ArrayList<>(st.boards());
        all.addAll(List.of(tx, rx, amp, det, far.receiver(), far.display()));
        List<Integer> shown = run(host, st, far, all);
        System.out.println("over the air, shown " + shown);
        assertCounts(shown);
    }
}
