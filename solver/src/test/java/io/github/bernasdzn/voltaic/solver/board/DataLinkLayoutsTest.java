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
 * The radio data link: a 4-bit word from the data sender's IN pins to the data receiver's
 * OUT pins, as a start bit and four data bits keyed onto a line, and that line sent over
 * the air (keyed transmitter, one-valve set, amplifier, tone detector).
 *
 * <p>Sender: a transistor astable (about 0.45 s a bit) squared by a Schmitt trigger clocks a
 * dual flip-flop and a shift register. A rising SEND is caught by the two flip-flops as a
 * one-period LOAD pulse, which is the start bit on the line and loads IN 1..4 into the
 * register; the register then shifts them onto the line, IN 1 first.
 *
 * <p>Receiver: the same clock, but stopped while READY: a start bit while READY clears both
 * chips, which drops READY and lets the clock run, its first rising edge about half a bit
 * later, in the middle of the start bit. Six edges shift the line through the register and
 * the two flip-flops; the start bit reaching the last one is READY, which stops the clock
 * with the word on OUT 1..4 (OUT 1 = the sender's IN 1) until the next start bit. The first
 * word after power-up may be garbled (the clock runs free until a word completes).
 */
class DataLinkLayoutsTest {
    private static final double DT = 0.05;
    private static final Path DIR = Path.of("..", "docs", "layouts", "radio");
    private static final int[] WORDS = {0b1011, 0b0110, 0b1001, 0b1111, 0b0000, 0b0101};

    private static Board board(String file) throws IOException {
        Board b = new Board(design(file));
        assertTrue(b.runnable(), file + ": " + b.problems());
        b.setSupplyVoltage(5);
        return b;
    }

    static BoardDesign design(String file) throws IOException {
        return BoardDesign.decode(Files.readString(DIR.resolve(file)).trim());
    }

    private static int pinOf(BoardDesign d, PinKind kind, int index) {
        for (int i = 0; i < d.pins().size(); i++) {
            if (d.pins().get(i).kind() == kind && d.pins().get(i).index() == index) {
                return i;
            }
        }
        throw new AssertionError("no " + kind + " " + index);
    }

    /** OUT 1..4 as a word (OUT 1 the lowest bit); each must be clearly high or low. */
    private static int word(Board b) {
        int w = 0;
        for (int i = 1; i <= 4; i++) {
            double v = b.pinVoltage(pinOf(b.design(), PinKind.OUT, i));
            assertTrue(v > 4 || v < 1, "OUT " + i + " undecided at " + v);
            w |= (v > 2.5 ? 1 : 0) << (i - 1);
        }
        return w;
    }

    /**
     * Sends {@link #WORDS} one after another (SEND held for {@code hold} ticks, a word every
     * 120) and returns what the receiver shows each time READY rises. {@code setIn} drives the
     * sender's IN pin {@code i} to {@code v}; {@code tick} advances everything one tick.
     */
    private static List<Integer> sendAll(InDriver setIn, Runnable tick, Board rx, int hold) {
        int ready = pinOf(rx.design(), PinKind.OUT, 5);
        List<Integer> got = new ArrayList<>();
        boolean was = false;
        for (int t = 0; t < 120 * WORDS.length + 80; t++) {
            int w = t / 120;
            if (w < WORDS.length && t % 120 == 0) {
                for (int i = 1; i <= 4; i++) {
                    setIn.set(i, (WORDS[w] >> (i - 1) & 1) * 5);
                }
                setIn.set(5, 5);
            } else if (t % 120 == hold) {
                setIn.set(5, 0);
            }
            tick.run();
            boolean now = rx.pinVoltage(ready) > 2.5;
            if (now && !was) {
                got.add(word(rx));
            }
            was = now;
        }
        return got;
    }

    @FunctionalInterface
    private interface InDriver {
        void set(int in, double volts);
    }

    @Test
    void aWordCrossesFromTheSenderToTheReceiverByWire() throws IOException {
        Board tx = board("data_sender.pcb"), rx = board("data_receiver.pcb");
        int out = pinOf(tx.design(), PinKind.OUT, 1), in = pinOf(rx.design(), PinKind.IN, 1);
        List<Integer> got = sendAll((i, v) -> tx.setInput(pinOf(tx.design(), PinKind.IN, i), v), () -> {
            rx.setInput(in, tx.pinVoltage(out));
            tx.circuit().advance(DT, Long.MAX_VALUE);
            rx.circuit().advance(DT, Long.MAX_VALUE);
        }, rx, 20);
        assertEquals(WORDS.length, got.size(), "one READY a word: " + got);
        for (int k = 1; k < WORDS.length; k++) {
            assertEquals(WORDS[k], (int) got.get(k), "word " + k);
        }
    }

    /**
     * The whole radio link: the sender keys the keyed transmitter; 200 blocks off the
     * one-valve set, the amplifier and the tone detector give the line back to the receiver.
     */
    @Test
    void aWordCrossesFromTheSenderToTheReceiverOverTheAir() throws IOException {
        ElectricalGrid g = new ElectricalGrid();
        BoardDesign sd = design("data_sender.pcb"), td = MorseLayoutsTest.keyedTransmitter(),
            rd = RadioLayoutsTest.oneValveReceiver(), ad = AmplifierLayoutTest.amplifier(),
            dd = MorseLayoutsTest.toneDetector(), qd = design("data_receiver.pcb");
        BoardDevice snd = new BoardDevice(1, sd, false), tx = new BoardDevice(2, td, false),
            rx = new BoardDevice(3, rd, false), amp = new BoardDevice(4, ad, false),
            det = new BoardDevice(5, dd, false), rcv = new BoardDevice(6, qd, false);
        SignalSourceDevice[] ins = new SignalSourceDevice[5];
        for (Device dv : List.of(snd, tx, rx, amp, det, rcv)) {
            g.addDevice(dv);
        }
        for (int i = 0; i < 5; i++) {
            ins[i] = new SignalSourceDevice(10 + i, Waveform.dc(0), 100, Device.Domain.ANY);
            ins[i].setKeyed(true);
            g.addDevice(ins[i]);
            g.connect(ins[i].terminal(0), snd.terminal(pinOf(sd, PinKind.IN, i + 1)), Wire.Gauge.LIGHT, 2);
            g.connect(ins[i].terminal(1), snd.terminal(pin(sd, PinKind.GND)), Wire.Gauge.LIGHT, 2);
        }
        MorseLayoutsTest.supply(g, snd, sd, 1, 5);
        MorseLayoutsTest.supply(g, tx, td, 1, 90);
        MorseLayoutsTest.supply(g, tx, td, 2, 6.3);
        MorseLayoutsTest.supply(g, rx, rd, 1, 22.5);
        MorseLayoutsTest.supply(g, rx, rd, 2, 6.3);
        MorseLayoutsTest.supply(g, amp, ad, 1, 12);
        MorseLayoutsTest.supply(g, det, dd, 1, 12);
        MorseLayoutsTest.supply(g, rcv, qd, 1, 5);
        // a steady key for tuning in, swapped for the sender's line afterwards
        SignalSourceDevice key = new SignalSourceDevice(20, Waveform.dc(5), 100, Device.Domain.ANY);
        key.setKeyed(true);
        g.addDevice(key);
        Connection keyLine = g.connect(key.terminal(0), tx.terminal(pin(td, PinKind.IN)), Wire.Gauge.LIGHT, 2);
        g.connect(key.terminal(1), tx.terminal(pin(td, PinKind.GND)), Wire.Gauge.LIGHT, 2);
        g.connect(rx.terminal(pin(rd, PinKind.OUT)), amp.terminal(pin(ad, PinKind.IN)), Wire.Gauge.LIGHT, 2);
        g.connect(rx.terminal(pin(rd, PinKind.GND)), amp.terminal(pin(ad, PinKind.GND)), Wire.Gauge.LIGHT, 2);
        g.connect(amp.terminal(pin(ad, PinKind.OUT)), det.terminal(pin(dd, PinKind.IN)), Wire.Gauge.LIGHT, 2);
        g.connect(amp.terminal(pin(ad, PinKind.GND)), det.terminal(pin(dd, PinKind.GND)), Wire.Gauge.LIGHT, 2);
        g.connect(det.terminal(pin(dd, PinKind.OUT)), rcv.terminal(pinOf(qd, PinKind.IN, 1)), Wire.Gauge.LIGHT, 2);
        g.connect(det.terminal(pin(dd, PinKind.GND)), rcv.terminal(pin(qd, PinKind.GND)), Wire.Gauge.LIGHT, 2);
        tx.setAerial(pin(td, PinKind.AERIAL), MorseLayoutsTest.mast(0), 25, 1e-6);
        rx.setAerial(pin(rd, PinKind.AERIAL), MorseLayoutsTest.mast(200), 25, 1e-6);
        BoardHost host = new BoardHost(g);
        host.tick(DT);
        assertTrue(snd.running() && tx.running() && rx.running() && amp.running() && det.running() && rcv.running(),
            "all run: " + snd.board().problems() + rcv.board().problems());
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
        g.connect(snd.terminal(pinOf(sd, PinKind.OUT, 1)), tx.terminal(pin(td, PinKind.IN)), Wire.Gauge.LIGHT, 2);
        g.connect(snd.terminal(pin(sd, PinKind.GND)), tx.terminal(pin(td, PinKind.GND)), Wire.Gauge.LIGHT, 2);
        for (int k = 0; k < 20; k++) {
            host.tick(DT);
        }
        List<Integer> got = sendAll((i, v) -> ins[i - 1].setWaveform(Waveform.dc(v)), () -> host.tick(DT), rcv.board(),
                // A short press, as the computer's OUT gives. Open issue: over the air a 20-tick
                // hold sometimes makes the sender add one stray pulse a few bits after a word.
                10);
        System.out.println("over the air, sent " + toBinary(WORDS) + ", received " + got);
        assertTrue(!tx.burnt() && !det.burnt() && !snd.burnt() && !rcv.burnt(), "nothing burns: tx " + tx.burnCause() + " det " + det.burnCause() + " snd " + snd.burnCause() + " rcv " + rcv.burnCause());
        // one READY a word, and perhaps one more as the receiver powers up on the line's
        // settling (as the first word after power-up can come out garbled)
        int extra = got.size() - WORDS.length;
        assertTrue(extra == 0 || extra == 1, "one READY a word: " + got);
        for (int k = 1; k < WORDS.length; k++) {
            assertEquals(WORDS[k], (int) got.get(k + extra), "word " + k + " of " + got);
        }
    }

    private static List<String> toBinary(int[] words) {
        List<String> s = new ArrayList<>();
        for (int w : words) {
            s.add(Integer.toBinaryString(w));
        }
        return s;
    }
}
