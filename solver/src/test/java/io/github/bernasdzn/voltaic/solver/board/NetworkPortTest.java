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
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Connection;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.NetworkLineDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Voltaic-65s on one cable, each with a network port, and what the ports' chips do by themselves. */
class NetworkPortTest {
    private static final Path BOARDS = Path.of("..", "docs", "layouts", "machines");

    private final ElectricalGrid grid = new ElectricalGrid();
    private final BoardHost host = new BoardHost(grid);
    private long ids = 1;
    private final List<Computer> all = new ArrayList<>();
    private Runnable beforeTick = () -> {};

    NetworkPortTest() {
        host.simulator().setBudgetNanos(Long.MAX_VALUE);
    }

    private <D extends Device> D add(D device) {
        grid.addDevice(device);
        return device;
    }

    private static int pin(BoardDevice b, String name) {
        for (int i = 0; i < b.design().pins().size(); i++) {
            if (b.design().pins().get(i).name().equals(name)) {
                return i;
            }
        }
        throw new AssertionError(name);
    }

    /** One computer and its port. */
    private final class Computer {
        final LedScreen screen = new LedScreen(2, 2, Programs.font());
        final Keyboard keyboard = new Keyboard();
        final NetworkPort port = new NetworkPort();
        final NetworkLineDevice line;
        final List<BoardDevice> on = new ArrayList<>();
        final SignalSourceDevice supply;

        Computer(int station, double speed) throws IOException {
            this(station, speed, "BASIC", null);
        }

        Computer(int station, double speed, String program, DrumPort drum) throws IOException {
            all.add(this);
            line = add(new NetworkLineDevice(ids++));
            port.attach(line);
            line.setStation(station);
            List<BoardDesign> boards = new ArrayList<>();
            for (String n : List.of("processor", "memory", "program", "clock")) {
                boards.add(BoardDesign.decode(Files.readString(BOARDS.resolve("voltaic65_" + n + ".pcb")).trim()
                    .replace(",BASIC;", "," + program + ";")));
            }
            BoardBus bus = new BoardBus(5, boards, drum == null ? List.of(screen, keyboard, port) : List.of(screen, port, drum));
            for (int i = 0; i < boards.size(); i++) {
                on.add(add(bus.device(ids++, i)));
            }
            bus.joinRails(grid);
            supply = add(new SignalSourceDevice(ids++, Waveform.dc(5), 0.02, Device.Domain.DC));
            BoardDevice first = on.get(1), clock = on.get(3);
            grid.connect(supply.terminal(0), first.terminal(pin(first, "VCC")), Wire.Gauge.LIGHT, 2);
            grid.connect(supply.terminal(1), first.terminal(pin(first, "GND")), Wire.Gauge.LIGHT, 2);
            for (int i = 0; i < clock.design().parts().size(); i++) {
                if (clock.design().parts().get(i).kind() == Kind.POT) {
                    clock.setControl(i, speed);
                }
            }
        }

        void type(String line) {
            keyboard.feed(line + "\r");
        }

        /** Puts {@code pages} pages of anything into its memory. */
        byte[] fill(int page, int pages) {
            byte[] b = new byte[pages * 64];
            random.nextBytes(b);
            for (int i = 0; i < b.length; i++) {
                port.put(page * 64 + i, b[i]);
            }
            return b;
        }

        boolean has(int page, byte[] b) {
            for (int i = 0; i < b.length; i++) {
                if (port.get(page * 64 + i) != (b[i] & 255)) {
                    return false;
                }
            }
            return true;
        }

        private int done;

        /** Runs a line, and waits until it is through with it; returns what that says. */
        String does(String line) {
            type("cls:" + line + ";\"ok" + ++done + ".\"");
            String end = "OK" + done + ".";
            for (int i = 0; i < 400; i++) {
                run(1);
                String text = screen.text();
                if (text.lines().anyMatch(l -> l.endsWith(end) && !l.contains("\""))) {
                    return text.lines().filter(l -> l.endsWith(end) && !l.contains("\"")).findFirst().get().replace(end, "");
                }
            }
            throw new AssertionError(screen.text());
        }

        /** Sends, and waits for the end of it; returns whether it got there. */
        boolean send(int to, int what) {
            does("poke $9b80," + to + ":poke $9b81," + what + ":print");
            for (int i = 0; i < 100; i++) {
                int s = state();
                if ((s & 64) == 0) {
                    return (s & 32) != 0;
                }
            }
            throw new AssertionError();
        }

        int state() {
            return Integer.parseInt(does("print peek($9b80)"));
        }
    }

    private final Random random = new Random(5);

    private void run(int ticks) {
        for (int i = 0; i < ticks; i++) {
            beforeTick.run();
            host.tick(BoardDevice.EXCHANGE_SECONDS);
        }
    }

    private Connection join(Computer a, Computer b, boolean crossed) {
        Connection c = grid.connect(a.line.terminal(0), b.line.terminal(crossed ? 1 : 0), Wire.Gauge.LIGHT, 60);
        grid.connect(a.line.terminal(1), b.line.terminal(crossed ? 0 : 1), Wire.Gauge.LIGHT, 60);
        return c;
    }

    private void ready() {
        for (int i = 0; i < 200; i++) {
            run(1);
            if (all.stream().allMatch(c -> c.screen.text().contains("READY."))) {
                return;
            }
        }
        throw new AssertionError(all.stream().map(c -> c.screen.text()).collect(Collectors.joining("\n----\n")));
    }

    @Test
    void portsTalkByThemselves() throws IOException {
        Computer a = new Computer(1, 0.8), b = new Computer(2, 0.5), c = new Computer(3, 1);
        join(a, b, true);
        Connection far = join(b, c, false);
        ready();
        // from the first to the last, and nobody else takes it
        byte[] sent = a.fill(4, 1);
        run(2);
        assertTrue(a.send(3, 0x47), "sent");
        assertTrue(c.has(0, sent));
        assertFalse(b.has(0, sent));
        assertEquals(128, c.state() & 128);
        assertEquals(0, b.state() & 128);
        // it isn't read yet: no room for more
        assertFalse(b.send(3, 0x41), "no room");
        c.does("poke $9b82,0:print");
        assertEquals(0, c.state() & 128);
        // four pages at once
        sent = b.fill(4, 4);
        run(5);
        assertTrue(b.send(3, 0x60), "sent four");
        assertTrue(c.has(0, sent));
        // a page that somebody asks for
        sent = c.fill(12, 1);
        run(2);
        assertTrue(a.send(3, 0x8c), "asked");
        assertTrue(a.has(8, sent));
        // the cable cut
        grid.disconnect(far);
        run(2);
        assertFalse(a.send(3, 0x8c), "cut");
        all.forEach(q -> q.on.forEach(d -> assertFalse(d.burnt(), d::burnCause)));
    }

    /** On a server that has no time for all of it, the computers and what is on their cable fall behind together. */
    @Test
    void aBusyServerLosesNothing() throws IOException {
        Computer a = new Computer(7, 1), b = new Computer(12, 0.9);
        join(a, b, false);
        ready();
        byte[] sent = a.fill(4, 4), asked = b.fill(12, 4);
        run(3);
        a.type("poke $9b80,12:poke $9b81,$60:wait 20:poke $9b81,$ac:wait 20:print \"through\"");
        Random part = new Random(7);
        for (int i = 0; i < 4_000 && a.screen.text().lines().noneMatch("THROUGH"::equals); i++) {
            host.simulator().setBudgetNanos((long) (part.nextDouble() * part.nextDouble() * 40_000_000));
            run(1);
        }
        assertTrue(b.has(0, sent), "sent");
        assertTrue(a.has(8, asked), "asked for");
    }

    private static final String[] PROGRAM = {
        "10 for i=1 to 3:print \"line \";i:next",
        "20 rem this one is long enough to go to the store in more than one piece, each a block of the drum",
        "30 rem which it is only if there are more than two hundred and forty letters in it, and so there is",
        "40 rem another line of this sort, that says nothing at all, and says so",
        "50 print \"through\""};

    private void until(Computer c, String line) {
        for (int i = 0; i < 1500; i++) {
            run(1);
            if (c.screen.text().lines().anyMatch(line::equalsIgnoreCase)) {
                return;
            }
        }
        throw new AssertionError(all.stream().map(q -> q.screen.text()).collect(Collectors.joining("\n----\n")));
    }

    /** A store with a drum keeps a computer's program, without power as well, and a terminal starts with it. */
    @Test
    void aStoreKeepsPrograms() throws IOException {
        DrumPort drum = new DrumPort();
        byte[] skin = new byte[DrumPort.BYTES];
        drum.load(skin);
        Computer store = new Computer(1, 1, "STORE", drum), a = new Computer(2, 1);
        join(store, a, false);
        until(a, "READY.");
        until(store, "TURN THE DRUM");
        a.type("files 1");
        until(a, "ITS DRUM STANDS STILL");
        drum.turn(64);
        until(store, "101 BLOCKS FREE");
        for (String l : PROGRAM) {
            a.type(l);
            run(20);
        }
        a.type("save \"desk9\",1");
        until(a, "DONE");
        until(store, "2 SAVES DESK9");
        assertTrue(drum.changes() > 0);
        assertEquals(0, drum.busy());
        assertEquals(List.of(new DrumFiles.Entry("DESK9", 322, 2)), DrumFiles.on(skin));
        assertEquals(99, DrumFiles.freeBlocks(skin));
        a.type("cls:keep 7,\"kept text\":print kept$(7)");
        until(a, "kept text");
        a.type("new");
        run(10);
        a.type("cls");
        run(10);
        a.type("load \"desk9\",1");
        run(200);
        a.type("cls");
        run(10);
        a.type("run");
        until(a, "through");
        // the store goes off and on again, with the drum it had
        for (Computer c : List.of(store, a)) {
            c.supply.setWaveform(Waveform.dc(0));
        }
        run(40);
        store.supply.setWaveform(Waveform.dc(5));
        Computer terminal = new Computer(9, 1, "TERMINAL", null);
        join(store, terminal, true);
        until(terminal, "WAITING FOR THE STORE");
        until(terminal, "through");
        until(store, "9 LOADS DESK9");
        assertTrue(store.screen.text().contains("99 BLOCKS FREE"), store.screen.text());
    }

    /** What is wrong with a cable is wrong with what goes over it, and only for as long. */
    @Test
    void aCableIsACable() throws IOException {
        Computer a = new Computer(1, 1), b = new Computer(2, 1);
        join(a, b, false);
        ready();
        b.fill(12, 1);
        assertTrue(a.send(2, 0x8c));
        Connection shorted = grid.connect(a.line.terminal(0), a.line.terminal(1), Wire.Gauge.HEAVY, 0.5);
        run(1);
        assertFalse(a.send(2, 0x8c), "shorted");
        grid.disconnect(shorted);
        run(1);
        assertTrue(a.send(2, 0x8c));
        SignalSourceDevice battery = add(new SignalSourceDevice(ids++, Waveform.dc(24), 0.1, Device.Domain.DC));
        List<Connection> on = List.of(grid.connect(battery.terminal(0), a.line.terminal(0), Wire.Gauge.LIGHT, 2),
            grid.connect(battery.terminal(1), a.line.terminal(1), Wire.Gauge.LIGHT, 2));
        run(5);
        assertTrue(b.line.isForeign());
        assertFalse(a.send(2, 0x8c), "24 volts on it");
        on.forEach(grid::disconnect);
        run(5);
        assertTrue(a.send(2, 0x8c));
        b.supply.setWaveform(Waveform.dc(0));
        run(20);
        assertFalse(a.send(2, 0x8c), "it is off");
    }
}
