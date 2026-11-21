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
import static io.github.bernasdzn.voltaic.solver.board.DataLinkLayoutsTest.WORDS;
import static io.github.bernasdzn.voltaic.solver.board.DataLinkLayoutsTest.design;
import static io.github.bernasdzn.voltaic.solver.board.DataLinkLayoutsTest.pinOf;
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
import java.util.List;
import org.junit.jupiter.api.Test;

/** The Crystal Carrier Receiver (docs/layouts/radio/crystal_receiver.pcb) over the air. */
class CrystalReceiverLayoutTest {
    private static final double DT = 0.05;
    /** Blocks between the masts: well inside a crystal set's range. */
    private static final double DISTANCE = 60;

    /** Turns the dial for the most carrier on the board: a coarse sweep, then a fine one. */
    private static void tune(BoardHost host, BoardDevice rx, BoardDesign rd) {
        int dial = index(rd, Kind.VARCAP);
        double best = -1, bestC = 0;
        for (double c = 0; c <= 1.0001; c += 0.02) {
            rx.setControl(dial, c);
            host.tick(DT);
            if (rx.board().largestCarrier() > best) {
                best = rx.board().largestCarrier();
                bestC = c;
            }
        }
        double c0 = bestC;
        for (double c = c0 - 0.02; c <= c0 + 0.02; c += 0.002) {
            rx.setControl(dial, c);
            host.tick(DT);
            host.tick(DT);
            if (rx.board().largestCarrier() > best) {
                best = rx.board().largestCarrier();
                bestC = c;
            }
        }
        rx.setControl(dial, bestC);
        for (int k = 0; k < 10; k++) {
            host.tick(DT);
        }
    }

    /** OUT follows the key, and the board takes few steps doing it: no beat note, no hiss to follow. */
    @Test
    void outFollowsTheCarrier() throws IOException {
        ElectricalGrid g = new ElectricalGrid();
        BoardDesign td = MorseLayoutsTest.keyedTransmitter(), rd = design("crystal_receiver.pcb");
        BoardDevice tx = new BoardDevice(1, td, false), rx = new BoardDevice(2, rd, false);
        g.addDevice(tx);
        g.addDevice(rx);
        MorseLayoutsTest.supply(g, tx, td, 1, 90);
        MorseLayoutsTest.supply(g, tx, td, 2, 6.3);
        MorseLayoutsTest.supply(g, rx, rd, 1, 5);
        SignalSourceDevice key = new SignalSourceDevice(20, Waveform.dc(5), 100, Device.Domain.ANY);
        key.setKeyed(true);
        g.addDevice(key);
        g.connect(key.terminal(0), tx.terminal(pin(td, PinKind.IN)), Wire.Gauge.LIGHT, 2);
        g.connect(key.terminal(1), tx.terminal(pin(td, PinKind.GND)), Wire.Gauge.LIGHT, 2);
        tx.setAerial(pin(td, PinKind.AERIAL), MorseLayoutsTest.mast(0), 25, 1e-6);
        rx.setAerial(pin(rd, PinKind.AERIAL), MorseLayoutsTest.mast(DISTANCE), 25, 1e-6);
        BoardHost host = new BoardHost(g);
        host.tick(DT);
        assertTrue(rx.running(), "runs: " + rx.board().problems());
        ((VacuumTube) tx.board().element(index(td, Kind.TRIODE))).setHeat(1);
        for (int k = 0; k < 20; k++) {
            host.tick(DT);
        }
        tune(host, rx, rd);
        int out = pin(rd, PinKind.OUT);
        long steps = 0;
        for (int round = 0; round < 3; round++) {
            key.setWaveform(Waveform.dc(5));
            for (int k = 0; k < 10; k++) {
                host.tick(DT);
                steps += host.entry(rx).lastAdvance().steps();
            }
            assertTrue(rx.board().pinVoltage(out) > 4, "carrier on: OUT high, " + rx.board().pinVoltage(out));
            key.setWaveform(Waveform.dc(0));
            for (int k = 0; k < 10; k++) {
                host.tick(DT);
                steps += host.entry(rx).lastAdvance().steps();
            }
            assertTrue(rx.board().pinVoltage(out) < 0.5, "carrier off: OUT low, " + rx.board().pinVoltage(out));
        }
        System.out.println("crystal receiver at " + DISTANCE + " blocks: " + steps / 60 + " steps a tick");
        // the one-valve set alone took 800 a tick (its beat note); this follows only the keying
        assertTrue(steps / 60 < 200, steps / 60 + " steps a tick");
    }

    /** Sender, keyed transmitter, crystal receiver, Data Receiver: words cross with no audio stage. */
    @Test
    void aWordCrossesOverTheAir() throws IOException {
        ElectricalGrid g = new ElectricalGrid();
        BoardDesign sd = design("data_sender.pcb"), td = MorseLayoutsTest.keyedTransmitter(),
            rd = design("crystal_receiver.pcb"), qd = design("data_receiver.pcb");
        BoardDevice snd = new BoardDevice(1, sd, false), tx = new BoardDevice(2, td, false),
            rx = new BoardDevice(3, rd, false), rcv = new BoardDevice(6, qd, false);
        SignalSourceDevice[] ins = new SignalSourceDevice[5];
        for (Device dv : List.of(snd, tx, rx, rcv)) {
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
        MorseLayoutsTest.supply(g, rx, rd, 1, 5);
        MorseLayoutsTest.supply(g, rcv, qd, 1, 5);
        SignalSourceDevice key = new SignalSourceDevice(20, Waveform.dc(5), 100, Device.Domain.ANY);
        key.setKeyed(true);
        g.addDevice(key);
        Connection keyLine = g.connect(key.terminal(0), tx.terminal(pin(td, PinKind.IN)), Wire.Gauge.LIGHT, 2);
        g.connect(key.terminal(1), tx.terminal(pin(td, PinKind.GND)), Wire.Gauge.LIGHT, 2);
        g.connect(rx.terminal(pin(rd, PinKind.OUT)), rcv.terminal(pinOf(qd, PinKind.IN, 1)), Wire.Gauge.LIGHT, 2);
        g.connect(rx.terminal(pin(rd, PinKind.GND)), rcv.terminal(pin(qd, PinKind.GND)), Wire.Gauge.LIGHT, 2);
        tx.setAerial(pin(td, PinKind.AERIAL), MorseLayoutsTest.mast(0), 25, 1e-6);
        rx.setAerial(pin(rd, PinKind.AERIAL), MorseLayoutsTest.mast(DISTANCE), 25, 1e-6);
        BoardHost host = new BoardHost(g);
        host.tick(DT);
        assertTrue(snd.running() && tx.running() && rx.running() && rcv.running(), "all run");
        ((VacuumTube) tx.board().element(index(td, Kind.TRIODE))).setHeat(1);
        for (int k = 0; k < 20; k++) {
            host.tick(DT);
        }
        tune(host, rx, rd);
        g.disconnect(keyLine);
        g.removeDevice(key.id());
        g.connect(snd.terminal(pinOf(sd, PinKind.OUT, 1)), tx.terminal(pin(td, PinKind.IN)), Wire.Gauge.LIGHT, 2);
        g.connect(snd.terminal(pin(sd, PinKind.GND)), tx.terminal(pin(td, PinKind.GND)), Wire.Gauge.LIGHT, 2);
        for (int k = 0; k < 20; k++) {
            host.tick(DT);
        }
        List<Integer> got = DataLinkLayoutsTest.sendAll((i, v) -> ins[i - 1].setWaveform(Waveform.dc(v)), () -> host.tick(DT),
            rcv.board(), 10);
        System.out.println("crystal link, sent " + DataLinkLayoutsTest.toBinary(WORDS) + ", received " + got);
        assertTrue(!tx.burnt() && !rx.burnt() && !snd.burnt() && !rcv.burnt(), "nothing burns");
        // the middle words in order, each once. The first after power-up can be garbled (as
        // with the one-valve chain), and the last lands close to the end of the run: on some
        // machines' floating point it arrives a few ticks after it (seen on CI)
        List<Integer> middle = new java.util.ArrayList<>();
        for (int k = 1; k < WORDS.length - 1; k++) {
            middle.add(WORDS[k]);
        }
        assertTrue(java.util.Collections.indexOfSubList(got, middle) >= 0 && got.size() <= WORDS.length + 1,
            "words " + middle + " in a row, one READY a word: " + got);
    }
}
