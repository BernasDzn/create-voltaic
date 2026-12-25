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

import io.github.bernasdzn.voltaic.solver.element.Polyfuse;
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.Terminal;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Boards on one supply on a server too busy to finish them: each covers a part of its tick, a
 * different part each time. Switched on like that, a lamp board and a display wired together
 * once told each other of ever higher voltages, 30 V on their 5 V supply, and burnt. Nothing
 * on them can hold a pin past the supply, however little of a tick they get.
 */
class BusyServerTest {
    private static final double DT = 0.05;
    private static final Path DIR = Path.of("..", "docs", "layouts", "machines");

    private final ElectricalGrid g = new ElectricalGrid();
    private final List<BoardDevice> boards = new ArrayList<>();
    private long ids = 1;

    private BoardDevice board(String file) throws IOException {
        BoardDevice b = new BoardDevice(ids++, BoardDesign.decode(Files.readString(DIR.resolve(file)).trim()), false);
        g.addDevice(b);
        boards.add(b);
        return b;
    }

    private static Terminal pin(BoardDevice b, String name) {
        List<BoardDesign.Pin> pins = b.design().pins();
        for (int i = 0; i < pins.size(); i++) {
            if (pins.get(i).name().equals(name)) {
                return b.terminal(i);
            }
        }
        throw new AssertionError("no pin " + name);
    }

    @Test
    void boardsThatFallBehindNeverTalkEachOtherUp() throws IOException {
        BoardDevice status = board("voltaic16_status.pcb"), sign = board("voltaic16_sign.pcb"), zero = board("voltaic16_holds.pcb");
        for (int i = 0; i < 6; i++) {
            BoardDevice display = board("common_digit.pcb");
            g.connect(pin(status, "NEG"), pin(display, "LIT"), Wire.Gauge.LIGHT, 2);
        }
        g.connect(pin(sign, "S"), pin(status, "S"), Wire.Gauge.LIGHT, 2);
        g.connect(pin(zero, "ANY"), pin(status, "ANY"), Wire.Gauge.LIGHT, 2);
        SignalSourceDevice supply = new SignalSourceDevice(ids++, Waveform.dc(5), 0.01, Device.Domain.DC);
        g.addDevice(supply);
        for (BoardDevice b : boards) {
            if (b != zero) { // nothing but diodes
                g.connect(supply.terminal(0), pin(b, "VCC"), Wire.Gauge.LIGHT, 2);
            }
            g.connect(supply.terminal(1), pin(b, "GND"), Wire.Gauge.LIGHT, 2);
        }
        BoardHost host = new BoardHost(g);
        Random part = new Random(16);
        double highest = 0;
        for (int t = 0; t < 600; t++) {
            supply.setConnected(t % 60 >= 30);
            host.simulator().setBudgetNanos((long) (part.nextDouble() * part.nextDouble() * 4_000_000));
            host.tick(DT);
            for (BoardDevice b : boards) {
                assertFalse(b.burnt(), b.design().name() + " burnt at tick " + t + ": " + b.burnCause());
                for (int i = 0; i < b.design().pins().size(); i++) {
                    highest = Math.max(highest, Math.abs(b.pinVoltage(i)));
                }
            }
        }
        assertTrue(highest < 6, "a pin stood at " + highest + " V on a 5 V supply");
    }

    /** A clock of some 2 Hz and a flip-flop, Q, that takes over BACK at each beat. */
    private static final String ASKS = "VB2|5.0|Asks|2|U555,5,7,3,0.0;R,4,6,1,2200.0;R,3,6,3,300000.0;C,9,7,3,1e-06;FF,11,8,3,0.0;W,3,5,0,0.0;W,3,6,0,0.0;W,4,5,0,0.0;W,"
        + "4,6,0,0.0;W,4,7,0,0.0;W,5,7,0,0.0;W,6,7,0,0.0;W,7,4,0,0.0;W,7,4,1,0.0;W,7,5,1,0.0;W,7,6,1,0.0;W,7,7,1,0.0;W,7,8,0,0.0;W,8,5,0,0."
        + "0;W,8,6,0,0.0;W,8,7,0,0.0;W,8,8,0,0.0;W,9,5,0,0.0;W,9,7,0,0.0;W,9,8,0,0.0;W,10,3,0,0.0;W,10,5,0,0.0;W,10,6,0,0.0;W,10,7,0,0.0;W,"
        + "10,8,0,0.0;W,11,7,0,0.0;W,12,7,0,0.0;W,13,2,0,0.0;W,13,2,1,0.0;W,13,3,1,0.0;W,13,4,1,0.0;W,13,5,1,0.0;W,13,6,0,0.0;W,13,7,0,0.0;"
        + "W,14,1,1,0.0;W,14,6,1,0.0;W,14,7,1,0.0;W,5,5,0,0.0,1;W,6,5,0,0.0,1;W,7,5,1,0.0,1;W,7,6,0,0.0,1|I,1,10,6,0.0,BACK;O,1,10,3,0.0,Q;"
        + "O,2,10,5,0.0,CK;V,1,8,8,0.0,VCC;G,1,14,1,0.0,GND";
    /** Hands Q back upside down, so that it turns at every beat, and is kept busy by a clock and a counter of its own. */
    private static final String ANSWERS = "VB2|5.0|Answers|2|U4014,5,6,0,0.0;R,9,10,0,10000.0;C,8,10,2,1e-05;U14040,4,12,0,0.0;W,3,6,0,0.0;W,3,6,1,0.0;W,3,7,1,0.0;W,3,8,1,"
        + "0.0;W,3,9,1,0.0;W,3,10,0,0.0;W,4,6,0,0.0;W,4,9,0,0.0;W,4,10,1,0.0;W,4,11,1,0.0;W,6,6,1,0.0;W,6,7,0,0.0;W,6,9,1,0.0;W,7,7,0,0.0;W"
        + ",7,7,1,0.0;W,7,8,1,0.0;W,7,9,1,0.0;W,8,6,1,0.0;W,8,7,0,0.0;W,8,10,0,0.0;W,9,7,0,0.0;W,9,9,1,0.0;W,9,12,1,0.0;W,9,13,0,0.0;W,10,6"
        + ",1,0.0;W,10,9,1,0.0;W,10,10,1,0.0;W,10,11,1,0.0;W,10,13,0,0.0;W,11,9,1,0.0;W,11,10,1,0.0;W,11,13,1,0.0;W,11,14,1,0.0;W,7,10,1,0."
        + "0,1;W,7,11,0,0.0,1;W,8,11,0,0.0,1;W,9,11,0,0.0,1;W,9,11,1,0.0,1;W,10,11,0,0.0,1|I,1,4,9,0.0,Q;O,1,6,10,0.0,BACK;V,1,4,6,0.0,VCC;"
        + "G,1,11,11,0.0,GND";

    /**
     * Two boards that ask and answer each other go on in step when there is time for a part of
     * their work only. Each left to itself, the one with less to do asked again before the
     * other had answered: on a busy server, a calculator divided 9876 by 7 and made it 10.
     */
    @Test
    void aMachineRunsLateButRight() {
        BoardDevice asks = new BoardDevice(ids++, BoardDesign.decode(ASKS), false);
        BoardDevice answers = new BoardDevice(ids++, BoardDesign.decode(ANSWERS), false);
        SignalSourceDevice supply = new SignalSourceDevice(ids++, Waveform.dc(5), 0.01, Device.Domain.DC);
        g.addDevice(supply);
        for (BoardDevice b : List.of(asks, answers)) {
            g.addDevice(b);
            g.connect(supply.terminal(0), pin(b, "VCC"), Wire.Gauge.LIGHT, 2);
            g.connect(supply.terminal(1), pin(b, "GND"), Wire.Gauge.LIGHT, 2);
        }
        g.connect(pin(asks, "Q"), pin(answers, "Q"), Wire.Gauge.LIGHT, 2);
        g.connect(pin(answers, "BACK"), pin(asks, "BACK"), Wire.Gauge.LIGHT, 2);
        BoardHost host = new BoardHost(g);
        Random part = new Random(7);
        int beats = 0;
        boolean high = false, was = false;
        for (int t = 0; t < 20_000 && beats < 30; t++) {
            // plenty while they start, then a different scrap of a tick each time
            host.simulator().setBudgetNanos(beats < 3 ? 1_000_000_000L : (long) (part.nextDouble() * 4_000_000));
            host.tick(DT);
            boolean now = asks.pinVoltage(pin(asks, "CK").index()) > 2.5, q = asks.pinVoltage(pin(asks, "Q").index()) > 2.5;
            if (!now && high) { // half a beat on, Q has long turned
                assertTrue(beats++ < 2 || q != was, "Q stayed " + q + " at beat " + beats + ", tick " + t);
                was = q;
            }
            high = now;
        }
        assertTrue(beats == 30, beats + " beats");
    }

    /**
     * However often the wires between them get no time at all, an answer comes back after as many ticks of the
     * boards' own. They went on without the wires, with what they had last heard: a calculator's key had
     * long been told to its register when the digit that went with it was still on its way, and 12 - 34 made 24.
     */
    @Test
    void anAnswerTakesAsLongWhateverTimeTheWiresGet() {
        assertEquals(answerTimes(0), answerTimes(0.5), "ticks from each turn of Q to that of BACK");
    }

    /** How many of its own ticks {@link #ASKS} waits for each answer, when the wires get no time in {@code none} of the game's. */
    private static List<Long> answerTimes(double none) {
        ElectricalGrid grid = new ElectricalGrid();
        BoardDevice asks = new BoardDevice(1, BoardDesign.decode(ASKS), false);
        BoardDevice answers = new BoardDevice(2, BoardDesign.decode(ANSWERS), false);
        SignalSourceDevice supply = new SignalSourceDevice(3, Waveform.dc(5), 0.01, Device.Domain.DC);
        grid.addDevice(supply);
        for (BoardDevice b : List.of(asks, answers)) {
            grid.addDevice(b);
            grid.connect(supply.terminal(0), pin(b, "VCC"), Wire.Gauge.LIGHT, 2);
            grid.connect(supply.terminal(1), pin(b, "GND"), Wire.Gauge.LIGHT, 2);
        }
        grid.connect(pin(asks, "Q"), pin(answers, "Q"), Wire.Gauge.LIGHT, 2);
        grid.connect(pin(answers, "BACK"), pin(asks, "BACK"), Wire.Gauge.LIGHT, 2);
        BoardHost host = new BoardHost(grid);
        long plenty = 1_000_000_000_000L;
        host.simulator().setBudgetNanos(plenty);
        Random part = new Random(12);
        List<Long> times = new ArrayList<>();
        boolean q = false, back = false;
        long asked = 0;
        for (int t = 0; t < 2000 && times.size() < 24; t++) {
            grid.beginTick();
            host.beginTick();
            boolean qNow = asks.pinVoltage(pin(asks, "Q").index()) > 2.5, backNow = asks.pinVoltage(pin(asks, "BACK").index()) > 2.5;
            if (qNow != q) {
                asked = asks.exchangeCount();
            }
            if (backNow != back) {
                times.add(asks.exchangeCount() - asked);
            }
            q = qNow;
            back = backNow;
            grid.setBudgetNanos(part.nextDouble() < none ? 0 : plenty);
            grid.endTick(DT, Runnable::run);
            host.endTick(DT, Runnable::run);
        }
        assertEquals(24, times.size(), "answers");
        return times;
    }

    /**
     * A power supply on mains, its transformer, bridge and smoothing on one board and what it feeds on
     * others, while the grid and the boards each get a scrap of their tick. The boards were told that
     * the capacitors stood as much higher as a whole tick of the load would have drained them, up to
     * 178 V on 17, and burnt; and the transformer was given the mains in broken pieces.
     */
    @Test
    void aPowerSupplyThatFallsBehindKeepsItsVoltage() throws IOException {
        BoardDevice plus = board("supply_plus.pcb"), minus = board("supply_minus.pcb");
        BoardDevice regulators = board("supply_regulators.pcb"), adjust = board("supply_adjust.pcb");
        SignalSourceDevice mains = new SignalSourceDevice(ids++, Waveform.sineRms(120, 50, 0), 0.01, Device.Domain.AC);
        g.addDevice(mains);
        for (BoardDevice b : boards) {
            g.connect(mains.terminal(1), pin(b, "GND"), Wire.Gauge.LIGHT, 2);
        }
        g.connect(mains.terminal(0), pin(plus, "LIVE"), Wire.Gauge.LIGHT, 2);
        g.connect(mains.terminal(0), pin(minus, "LIVE"), Wire.Gauge.LIGHT, 2);
        g.connect(pin(plus, "RAW"), pin(regulators, "RAW"), Wire.Gauge.LIGHT, 2);
        g.connect(pin(plus, "RAW"), pin(adjust, "RAW"), Wire.Gauge.LIGHT, 2);
        g.connect(pin(minus, "RAW"), pin(regulators, "NEG"), Wire.Gauge.LIGHT, 2);
        BoardHost host = new BoardHost(g);
        Random part = new Random(120);
        double highest = 0;
        for (int t = 0; t < 900; t++) {
            boolean busy = t >= 60 && t < 600;
            g.setBudgetNanos(busy ? (long) (part.nextDouble() * 1_000_000) : 1_000_000_000_000L);
            host.simulator().setBudgetNanos(busy ? (long) (part.nextDouble() * 1_000_000) : 1_000_000_000_000L);
            host.tick(DT);
            for (BoardDevice b : boards) {
                assertFalse(b.burnt(), b.design().name() + " burnt at tick " + t + ": " + b.burnCause());
            }
            highest = Math.max(highest, Math.max(Math.abs(plus.pinVoltage(pin(plus, "RAW").index())),
                Math.abs(minus.pinVoltage(pin(minus, "RAW").index()))));
        }
        assertTrue(highest < 25, "the smoothing capacitors stood at " + highest + " V");
        double raw = plus.pinVoltage(pin(plus, "RAW").index()), neg = minus.pinVoltage(pin(minus, "RAW").index());
        assertTrue(raw > 16 && neg < -16, "it stands at " + raw + " and " + neg + " V with time enough");
    }

    /**
     * The same supply on wires that cover less than a millisecond of a tick. In such a scrap of the wave
     * there is no mains to be seen, and the boards took the volts it ended at for direct current. A
     * transformer is a short circuit to that, and their fuses tripped for good.
     */
    @Test
    void aPowerSupplyWaitsForAWholeCycleOfItsMains() throws IOException {
        BoardDevice plus = board("supply_plus.pcb");
        SignalSourceDevice mains = new SignalSourceDevice(ids++, Waveform.sineRms(120, 50, 0), 0.01, Device.Domain.AC);
        g.addDevice(mains);
        g.connect(mains.terminal(1), pin(plus, "GND"), Wire.Gauge.LIGHT, 2);
        g.connect(mains.terminal(0), pin(plus, "LIVE"), Wire.Gauge.LIGHT, 2);
        BoardHost host = new BoardHost(g);
        for (int t = 0; t < 40; t++) {
            host.tick(DT);
        }
        Polyfuse fuse = plus.board().circuit().elements().stream().filter(e -> e instanceof Polyfuse)
            .map(e -> (Polyfuse) e).findFirst().orElseThrow();
        double warm = fuse.celsius();
        for (int t = 0; t < 200; t++) {
            g.tick(0.0007);
            host.beginTick();
            host.simulator().tick(DT);
            assertFalse(plus.burnt(), "burnt at tick " + t + ": " + plus.burnCause());
        }
        assertTrue(fuse.celsius() < warm + 2, "its fuse went from " + warm + " to " + fuse.celsius() + " degrees");
    }
}
