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
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import io.github.bernasdzn.voltaic.solver.rf.AerialGeometry;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Voltaic-65s on the air: each with a radio card on its bus, a sender and a receiver on one mast, and nothing between them but that. */
class ComputerRadioTest {
    private static final Path BOARDS = Path.of("..", "docs", "layouts", "machines");
    /** Where the knobs of the two radio boards are in tune with a mast of 12 blocks. */
    private static final double SEND_AT = 0.66;
    private static final double HEAR_AT = 0.49;

    private final ElectricalGrid grid = new ElectricalGrid();
    private final BoardHost host = new BoardHost(grid);
    private long ids = 1;
    private final List<Computer> all = new ArrayList<>();

    ComputerRadioTest() {
        host.simulator().setBudgetNanos(Long.MAX_VALUE);
    }

    private static BoardDesign design(String name) throws IOException {
        return design(name, "BASIC");
    }

    private static BoardDesign design(String name, String program) throws IOException {
        String of = List.of("radio", "sender", "receiver").contains(name) ? "radio65_" : "voltaic65_";
        return BoardDesign.decode(Files.readString(BOARDS.resolve(of + name + ".pcb")).trim().replace("BASIC", program));
    }

    private <D extends Device> D add(D device) {
        grid.addDevice(device);
        return device;
    }

    private static int pin(BoardDevice b, String name) {
        List<BoardDesign.Pin> pins = b.design().pins();
        for (int i = 0; i < pins.size(); i++) {
            if (pins.get(i).name().equals(name)) {
                return i;
            }
        }
        throw new AssertionError(name);
    }

    private void wire(Device a, int terminal, BoardDevice b, String pin) {
        grid.connect(a.terminal(terminal), b.terminal(pin(b, pin)), Wire.Gauge.LIGHT, 2);
    }

    /** One computer and its radio. */
    private final class Computer {
        final LedScreen screen = new LedScreen(2, 2, Programs.font());
        final Keyboard keyboard = new Keyboard();
        final List<BoardDevice> on = new ArrayList<>();
        final BoardDevice card, sender, receiver;

        Computer(double x, int mast) throws IOException {
            this(x, mast, "BASIC");
        }

        Computer(double x, int mast, String program) throws IOException {
            all.add(this);
            List<BoardDesign> boards = new ArrayList<>();
            for (String n : List.of("processor", "memory", "program", "clock", "radio")) {
                boards.add(design(n, program));
            }
            BoardBus bus = new BoardBus(5, boards, List.of(screen, keyboard));
            for (int i = 0; i < boards.size(); i++) {
                on.add(add(bus.device(ids++, i)));
            }
            bus.joinRails(grid);
            card = on.get(4);
            sender = add(new BoardDevice(ids++, design("sender"), false));
            receiver = add(new BoardDevice(ids++, design("receiver"), false));
            on.add(sender);
            on.add(receiver);
            SignalSourceDevice five = add(new SignalSourceDevice(ids++, Waveform.dc(5), 0.02, Device.Domain.DC));
            SignalSourceDevice twelve = add(new SignalSourceDevice(ids++, Waveform.dc(12), 0.02, Device.Domain.DC));
            wire(five, 0, on.get(1), "VCC");
            wire(five, 1, on.get(1), "GND");
            for (BoardDevice b : List.of(sender, receiver)) {
                wire(twelve, 0, b, "VCC");
                wire(twelve, 1, b, "GND");
                b.setAerial(pin(b, "AERIAL"), AerialGeometry.fedAt(x, 1, 0, 0, 1e-3).wire(x, 1, 0, x, 1 + mast, 0).build(), 25, 1e-6);
            }
            wire(five, 1, sender, "GND");
            join(card, "TALK", sender);
            join(card, "SEND", sender);
            join(card, "HUSH", receiver);
            join(card, "SOUND", receiver);
            join(card, "HEARD", receiver);
            turn(on.get(3), Kind.POT, 0.8);
            turn(sender, Kind.COIL, SEND_AT);
            turn(receiver, Kind.VARCAP, HEAR_AT);
        }

        void join(BoardDevice a, String pin, BoardDevice b) {
            wire(a, pin(a, pin), b, pin);
        }

        void turn(BoardDevice b, Kind knob, double to) {
            for (int i = 0; i < b.design().parts().size(); i++) {
                if (b.design().parts().get(i).kind() == knob) {
                    b.setControl(i, to);
                }
            }
        }

        void type(String... lines) {
            for (String l : lines) {
                keyboard.feed(l + "\r");
            }
        }

        boolean shows(String line) {
            return screen.text().lines().anyMatch(line::equals);
        }

        double volts(BoardDevice b, String pin) {
            return b.pinVoltage(pin(b, pin));
        }

        void whole() {
            on.forEach(b -> assertFalse(b.burnt(), () -> b.design().name() + ": " + b.burnCause()));
        }
    }

    private void run(int ticks) {
        for (int i = 0; i < ticks; i++) {
            host.tick(BoardDevice.EXCHANGE_SECONDS);
        }
    }

    private void until(Computer c, String line, int ticks) {
        for (int i = 0; i < ticks; i++) {
            run(1);
            if (c.shows(line)) {
                return;
            }
        }
        throw new AssertionError("no \"" + line + "\" on the screen:\n" + c.screen.text() + "\nall of them:\n"
            + all.stream().map(q -> q.screen.text()).collect(Collectors.joining("\n----\n")));
    }

    /** What one sends is read by the other, which was busy with something else, and the first is told that it got there. */
    @ParameterizedTest
    @ValueSource(doubles = {17, 300, 3000})
    void messagesCross(double apart) throws IOException {
        Computer a = new Computer(0, 12), b = new Computer(apart, 12);
        until(a, "READY.", 100);
        until(b, "READY.", 100);
        a.type("cls:station 1");
        b.type("station 2", "10 k=k+1:a$=heard$:if from then print from;\" says \";a$", "20 goto 10", "run");
        run(60);
        a.type("send 2,\"hello\":print \"sent \";sent");
        until(a, "SENT 1", 200);
        until(b, "1 SAYS HELLO", 20);
        a.whole();
        b.whole();
    }

    /** On a server that has no time for all of it the computers and their radios fall behind together, and what they say still comes whole. */
    @Test
    void aBusyServerOnlyMakesThemSlower() throws IOException {
        Computer a = new Computer(0, 12), b = new Computer(300, 12);
        until(a, "READY.", 100);
        until(b, "READY.", 100);
        a.type("cls:station 1");
        b.type("station 2", "10 a$=heard$:if from then print from;\" says \";a$", "20 goto 10", "run");
        run(60);
        Random part = new Random(7);
        a.type("send 2,\"hello\":print \"sent \";sent");
        for (int i = 0; i < 5_000 && !(a.shows("SENT 1") && b.shows("1 SAYS HELLO")); i++) {
            // (by the boards' own clocks this has to go like on an idle server: the first try gets across)
            host.simulator().setBudgetNanos((long) (part.nextDouble() * part.nextDouble() * 40_000_000));
            run(1);
        }
        assertTrue(a.shows("SENT 1") && b.shows("1 SAYS HELLO"), () -> a.screen.text() + "\n----\n" + b.screen.text());
        a.whole();
        b.whole();
    }

    /** One asks everybody, two answer, each when the air is free; and what is as long as a text can be comes whole. */
    @Test
    void everybodyIsAsked() throws IOException {
        String text = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789ABCDEFGHIJK";
        Computer a = new Computer(0, 12);
        List<Computer> others = List.of(new Computer(400, 12), new Computer(-700, 12));
        until(a, "READY.", 100);
        a.type("cls:station 1", "10 a$=heard$:if from then print from;len(a$):print a$", "20 goto 10");
        for (int i = 0; i < 2; i++) {
            others.get(i).type("station " + (i + 2), "10 a$=heard$:if from then send from,a$:print \"told \";sent", "20 goto 10", "run");
        }
        run(100);
        a.type("send 0,\"" + text.toLowerCase(Locale.ROOT) + "\"", "run");
        run(200);
        for (Computer c : others) {
            until(c, "TOLD 1", 200);
            c.whole();
        }
        for (String from : List.of("247", "347")) {
            until(a, from, 20);
        }
        run(20);
        assertEquals(2, a.screen.text().lines().filter(l -> l.equals(text.substring(0, 32))).count(), a.screen::text);
        a.whole();
    }

    /**
     * Two too far apart to hear each other, and one between them that hands on what it hears: the first is told that its message
     * got there, and the second reads it once.
     */
    @Test
    void aRelayHandsOn() throws IOException {
        Computer a = new Computer(0, 12), b = new Computer(9000, 12), relay = new Computer(4500, 12, "RELAY");
        until(a, "READY.", 100);
        until(b, "READY.", 100);
        until(relay, "RELAY: IT SAYS AGAIN WHAT IT", 200);
        a.type("cls:station 1");
        b.type("station 2", "10 a$=heard$:if from then n=n+1:print n;from;\" says \";a$", "20 goto 10", "run");
        run(60);
        a.type("send 2,\"hello\":print \"sent \";sent");
        until(a, "SENT 1", 300);
        until(b, "11 SAYS HELLO", 20);
        run(100);
        assertTrue(relay.shows("1: HELLO") && relay.shows("2 ANSWERS"), relay.screen::text);
        assertEquals(1, b.screen.text().lines().filter(l -> l.contains("HELLO")).count(), b.screen::text);
        for (Computer c : all) {
            c.whole();
        }
    }
}
