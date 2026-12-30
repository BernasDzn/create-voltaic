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
package io.github.bernasdzn.voltaic.solver.grid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.BreakerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.telecontrol.ControlRoomLink;
import io.github.bernasdzn.voltaic.solver.telecontrol.ControlRoomLink.Status;
import io.github.bernasdzn.voltaic.solver.telecontrol.Order;
import io.github.bernasdzn.voltaic.solver.telecontrol.OutstationDevice;
import io.github.bernasdzn.voltaic.solver.telecontrol.Reading;
import io.github.bernasdzn.voltaic.solver.telecontrol.SenseDevice;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** A control room and its outstations on one pair of wires: finding them, asking them, ordering them about, and losing them. */
class TelecontrolTest {
    private static final double TICK = 0.05;

    private final ElectricalGrid grid = new ElectricalGrid();
    private long nextId = 100;
    private final ControlRoomLink room = new ControlRoomLink(nextId++, nextId++);
    private final List<OutstationDevice> stations = new ArrayList<>();

    TelecontrolTest() {
        grid.addDevice(room.line());
        grid.addDevice(room.supply());
        room.supply().restore(1);
    }

    private Connection wire(Device a, int s, Device b, int t, double metres) {
        return grid.connect(a.terminal(s), b.terminal(t), Wire.Gauge.LIGHT, metres);
    }

    /** One more outstation down the line, {@code metres} from the last; every other one the wrong way round. */
    private OutstationDevice station(double metres) {
        OutstationDevice o = new OutstationDevice(nextId++);
        grid.addDevice(o);
        Device from = stations.isEmpty() ? room.line() : stations.get(stations.size() - 1);
        int cross = stations.size() % 2;
        wire(from, 0, o, cross, metres);
        wire(from, 1, o, 1 - cross, metres);
        stations.add(o);
        return o;
    }

    private static Reading reading(int flags, double volts, double amps) {
        return new Reading(Reading.Kind.SWITCH, flags, volts, volts, amps, volts * amps, Double.NaN, Double.NaN, 3, 9, 60, Double.NaN, Double.NaN);
    }

    private void run(double seconds) {
        for (int i = 0; i < seconds / TICK; i++) {
            grid.tick(TICK);
        }
    }

    private ControlRoomLink.Station heard(OutstationDevice o) {
        ControlRoomLink.Station s = room.line().station(o.number());
        assertNotNull(s);
        assertEquals(o.serial(), s.serial());
        return s;
    }

    @Test
    void findsThemAndHearsWhatTheySay() {
        for (int i = 0; i < 12; i++) {
            station(40).observe(reading(Reading.CLOSED, 118.5 - i, 3 + i));
        }
        run(20);
        Set<Integer> numbers = new HashSet<>();
        for (int i = 0; i < 12; i++) {
            OutstationDevice o = stations.get(i);
            assertTrue(o.number() > 0 && numbers.add(o.number()), "number " + o.number());
            Reading r = heard(o).reading();
            assertEquals(118.5 - i, r.volts(), 0.2);
            assertEquals(3 + i, r.amps(), 0.02);
            assertEquals(Reading.Kind.SWITCH, r.kind());
            assertEquals(60, r.rated(), 0.1);
            assertEquals(3, r.dial());
            assertEquals(9, r.dialLast());
        }
        assertEquals(Status.RUNNING, room.status());
        assertEquals(12, room.line().stations().size());
        assertTrue(room.line().roundSeconds() < 1.5, "a round takes " + room.line().roundSeconds() + " s");
        System.out.printf("round %.2f s, line %.1f V %.1f mA%n", room.line().roundSeconds(), room.line().lineVolts(), room.line().lineAmps() * 1000);
    }

    @Test
    void newsComesQuicklyAndOrdersGoOut() {
        for (int i = 0; i < 10; i++) {
            station(30).observe(reading(Reading.CLOSED, 120, 5));
        }
        run(12);
        OutstationDevice far = stations.get(9);
        far.observe(reading(Reading.TRIPPED, 120, 0));
        double t = 0;
        while (!heard(far).reading().is(Reading.TRIPPED) && t < 3) {
            run(TICK);
            t += TICK;
        }
        assertTrue(t <= 1, "a trip is known after " + t + " s");

        room.line().order(far.number(), new Order(Order.What.CLOSE, 0));
        room.line().order(far.number(), new Order(Order.What.TURN, 700));
        List<Order> got = new ArrayList<>();
        t = 0;
        double first = 0;
        while (got.size() < 2 && t < 3) {
            run(TICK);
            t += TICK;
            Order o = far.takeOrder();
            if (o != null) {
                first = first == 0 ? t : first;
                got.add(o);
            }
        }
        assertEquals(List.of(new Order(Order.What.CLOSE, 0), new Order(Order.What.TURN, 700)), got);
        assertTrue(first <= 0.5, "an order takes " + first + " s");
    }

    @Test
    void aCutLineLosesThoseBeyondIt() {
        for (int i = 0; i < 4; i++) {
            station(50).observe(reading(Reading.CLOSED, 120, 5));
        }
        run(6);
        OutstationDevice last = stations.get(3);
        int number = last.number();
        Connection cut = grid.connectionsOf(last.id()).get(0);
        grid.disconnect(cut);
        run(5);
        assertTrue(room.line().station(number).lost());
        assertTrue(!heard(stations.get(2)).lost());
        wire(stations.get(2), 0, last, 1, 50);
        run(5);
        assertTrue(!heard(last).lost());
        assertEquals(number, last.number());
    }

    @Test
    void aShortedPairSaysSoAndComesBack() {
        station(20).observe(reading(Reading.CLOSED, 120, 5));
        run(3);
        assertEquals(Status.RUNNING, room.status());
        Connection drop = wire(room.line(), 0, room.line(), 1, 1);
        run(2);
        assertEquals(Status.SHORTED, room.status());
        grid.disconnect(drop);
        run(8);
        assertEquals(Status.RUNNING, room.status());
        assertTrue(!heard(stations.get(0)).lost());
    }

    @Test
    void carriesOnThroughABlackout() {
        room.supply().restore(0);
        station(20).observe(reading(Reading.CLOSED, 120, 5));
        run(2);
        assertEquals(Status.OFF, room.status());
        assertTrue(!stations.get(0).isAwake());
        BatteryDevice b = new BatteryDevice(nextId++, 120, 40, 0.15, 0.8);
        grid.addDevice(b);
        Connection plus = grid.connect(b.terminal(b.positiveTerminal(0)), room.supply().terminal(1), Wire.Gauge.LIGHT, 2);
        grid.connect(b.terminal(b.negativeTerminal(0)), room.supply().terminal(0), Wire.Gauge.LIGHT, 2);
        run(60);
        assertEquals(Status.RUNNING, room.status());
        assertEquals(80, room.supply().watts(), 5);
        double full = room.supply().reserve();
        assertTrue(full > 0.1);
        grid.disconnect(plus);
        run(30);
        assertEquals(Status.RUNNING, room.status());
        assertEquals(full - 30 * ControlRoomLink.WATTS / ControlRoomLink.RESERVE, room.supply().reserve(), 0.01);
    }

    @Test
    void measuresALineAndHowFarOffItsFaultIs() {
        BatteryDevice b = new BatteryDevice(nextId++, 120, 200, 0.02, 0.8);
        BreakerDevice breaker = new BreakerDevice(nextId++, 40, true);
        ResistorDevice load = new ResistorDevice(nextId++, 12);
        SenseDevice sense = new SenseDevice(nextId++);
        for (Device d : List.of(b, breaker, load, sense)) {
            grid.addDevice(d);
        }
        Terminal minus = b.terminal(b.negativeTerminal(0));
        grid.connect(b.terminal(b.positiveTerminal(0)), breaker.terminal(0), Wire.Gauge.HEAVY, 2);
        grid.connect(breaker.terminal(2), load.terminal(0), Wire.Gauge.MEDIUM, 80);
        grid.connect(minus, load.terminal(1), Wire.Gauge.MEDIUM, 80);
        grid.connect(minus, sense.terminal(0), Wire.Gauge.LIGHT, 1);
        assertTrue(sense.aim(breaker));
        grid.relink(List.of(sense));
        run(1);
        assertEquals(breaker.current() * sense.volts(), sense.watts(), 1);
        assertTrue(sense.volts() > 110 && Math.abs(sense.beyond() - sense.volts()) < 1, sense.volts() + " V");
        assertTrue(Double.isNaN(sense.faultAmps()));

        // the load's two wires touch
        grid.connect(load.terminal(0), load.terminal(1), Wire.Gauge.HEAVY, 0.5);
        run(0.5);
        assertTrue(breaker.isTripped());
        assertTrue(sense.faultAmps() > 200, sense.faultAmps() + " A");
        assertEquals(80, sense.faultOhms() / 2 / Wire.Gauge.MEDIUM.resistancePerMetre(), 4);
        assertTrue(sense.volts() > 110 && Math.abs(sense.beyond()) < 1);
    }

    @Test
    void costsLittle() {
        for (int i = 0; i < 40; i++) {
            station(30).observe(reading(Reading.CLOSED, 120, 5));
        }
        run(60);
        long t0 = System.nanoTime();
        int steps = 0;
        for (int i = 0; i < 400; i++) {
            for (int k = 0; k < 40; k++) {
                stations.get(k).observe(reading(Reading.CLOSED, 120 + Math.sin(i * 0.1 + k), 5 + Math.sin(i * 0.3 + k)));
            }
            grid.tick(TICK);
            steps += room.line().network().subSteps();
        }
        double ms = (System.nanoTime() - t0) / 1e6 / 400;
        System.out.printf("40 stations: %.2f ms a tick, %d steps, round %.2f s%n", ms, steps / 400, room.line().roundSeconds());
        assertEquals(40, stations.stream().filter(s -> !heard(s).lost()).count());
    }
}
