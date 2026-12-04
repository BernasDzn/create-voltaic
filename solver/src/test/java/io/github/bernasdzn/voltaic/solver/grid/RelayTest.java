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

import static io.github.bernasdzn.voltaic.solver.grid.ElectricalGridTest.across;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.AlternatorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.RelayLink;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SwitchDevice;
import org.junit.jupiter.api.Test;

class RelayTest {
    static final double DT = 0.05;

    static void run(ElectricalGrid g, double seconds) {
        for (int i = 0; i < Math.round(seconds / DT); i++) {
            g.tick(DT);
        }
    }

    /** A 24 V, 2 W relay with 10 A contacts and a 20 ms coil. */
    static RelayLink relay(long coilId, long contactId, boolean normallyClosed) {
        return new RelayLink(coilId, contactId, 24, 2, 0.02, 10, normallyClosed);
    }

    static void add(ElectricalGrid g, RelayLink r) {
        g.addDevice(r.coil());
        g.addDevice(r.contact());
    }

    /**
     * A 24 V control circuit (battery, push switch, coil) and a separate 120 V power
     * circuit (battery, relay contact, lamp): two networks.
     */
    private record Rig(ElectricalGrid g, SwitchDevice button, RelayLink relay, LampDevice lamp) {}

    private static Rig rig(boolean normallyClosed) {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice control = new BatteryDevice(1, 24, 20, 0.05, 1);
        SwitchDevice button = new SwitchDevice(2, false, true);
        RelayLink relay = relay(3, 4, normallyClosed);
        BatteryDevice power = new BatteryDevice(5, 120, 100, 0.05, 1);
        LampDevice lamp = new LampDevice(6, 120, 100);
        g.addDevice(control);
        g.addDevice(button);
        add(g, relay);
        g.addDevice(power);
        g.addDevice(lamp);
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.LIGHT, 5);
        g.connectPorts(2, 1, 3, 0, Wire.Gauge.LIGHT, 5);
        g.connectPorts(5, 0, 4, 0, Wire.Gauge.MEDIUM, 5);
        g.connectPorts(4, 1, 6, 0, Wire.Gauge.MEDIUM, 5);
        return new Rig(g, button, relay, lamp);
    }

    @Test
    void lowVoltageCoilSwitchesASeparateCircuit() {
        Rig r = rig(false);
        run(r.g(), 1);
        assertEquals(2, r.g().networks().size(), "control and power circuits are separate");
        assertFalse(r.relay().isPickedUp());
        assertTrue(r.lamp().power() < 0.1, "open contact: " + r.lamp().power());

        r.button().setClosed(true);
        run(r.g(), 0.5);
        assertTrue(r.relay().isPickedUp());
        assertEquals(r.relay().ratedCoilCurrent(), r.relay().coil().current(), 0.01);
        assertTrue(r.lamp().power() > 90, "lamp on: " + r.lamp().power());

        r.button().setClosed(false);
        run(r.g(), 0.5);
        assertFalse(r.relay().isPickedUp());
        assertTrue(r.lamp().power() < 0.1, "lamp off again: " + r.lamp().power());
    }

    @Test
    void normallyClosedContactOpensWhenEnergised() {
        Rig r = rig(true);
        run(r.g(), 0.5);
        assertTrue(r.lamp().power() > 90);
        r.button().setClosed(true);
        run(r.g(), 0.5);
        assertTrue(r.lamp().power() < 0.1);
    }

    @Test
    void coilCurrentRisesWithItsTimeConstant() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 24, 20, 0.01, 1);
        SwitchDevice sw = new SwitchDevice(2, false, true);
        RelayLink slow = new RelayLink(3, 4, 24, 2, 0.5, 10, false); // a slow-acting relay: 0.5 s
        g.addDevice(bat);
        g.addDevice(sw);
        add(g, slow);
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.LIGHT, 1);
        g.connectPorts(2, 1, 3, 0, Wire.Gauge.LIGHT, 1);
        run(g, 0.5);
        sw.setClosed(true);
        g.tick(DT);
        g.tick(DT);
        assertFalse(slow.isPickedUp(), "not yet: " + slow.coil().current());
        run(g, 1);
        assertTrue(slow.isPickedUp(), "after ~1.2 time constants: " + slow.coil().current());
    }

    @Test
    void armatureHoldsOnASaggingSupplyUntilDropout() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 24, 20, 0.01, 1);
        ResistorDevice rheostat = new ResistorDevice(2, 0.01, true);
        RelayLink relay = relay(3, 4, false);
        g.addDevice(bat);
        g.addDevice(rheostat);
        add(g, relay);
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.LIGHT, 1);
        g.connectPorts(2, 1, 3, 0, Wire.Gauge.LIGHT, 1);
        run(g, 0.5);
        assertTrue(relay.isPickedUp());

        double coilR = relay.coilResistance();
        rheostat.setResistance(coilR); // half the coil current: below pickup, above dropout
        run(g, 0.5);
        assertTrue(relay.isPickedUp(), "holds at half current: " + relay.coil().current());

        rheostat.setResistance(3 * coilR); // a quarter of the current
        run(g, 0.5);
        assertFalse(relay.isPickedUp(), "drops out at a quarter: " + relay.coil().current());

        rheostat.setResistance(coilR); // half again: not enough to pull back in
        run(g, 0.5);
        assertFalse(relay.isPickedUp(), "half current does not pick up: " + relay.coil().current());
    }

    @Test
    void dcCoilWillNotPullInOnAc() {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = new AlternatorDevice(1, 24, 1000, 128, 50);
        alt.setRpm(128);
        alt.excite();
        RelayLink relay = relay(2, 3, false);
        g.addDevice(alt);
        add(g, relay);
        across(g, alt, relay.coil(), Wire.Gauge.LIGHT, 1);
        run(g, 1);
        assertTrue(relay.coil().current() < RelayLink.PICKUP * relay.ratedCoilCurrent(),
            "reactance limits the current: " + relay.coil().current());
        assertFalse(relay.isPickedUp());
    }

    @Test
    void contactsSwitchAcToo() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice control = new BatteryDevice(1, 24, 20, 0.05, 1);
        RelayLink relay = relay(2, 3, false);
        AlternatorDevice alt = new AlternatorDevice(4, 240, 10_000, 128, 50);
        alt.setRpm(128);
        alt.excite();
        LampDevice lamp = new LampDevice(5, 240, 100);
        SwitchDevice button = new SwitchDevice(6, false, true);
        g.addDevice(control);
        add(g, relay);
        g.addDevice(alt);
        g.addDevice(lamp);
        g.addDevice(button);
        g.connectPorts(1, 0, 6, 0, Wire.Gauge.LIGHT, 1);
        g.connectPorts(6, 1, 2, 0, Wire.Gauge.LIGHT, 1);
        g.connectPorts(4, 0, 3, 0, Wire.Gauge.LIGHT, 1);
        g.connectPorts(3, 1, 5, 0, Wire.Gauge.LIGHT, 1);
        run(g, 1);
        assertTrue(lamp.power() < 0.1);
        button.setClosed(true);
        run(g, 1);
        assertTrue(lamp.power() > 90, "AC lamp through the contact: " + lamp.power());
    }

    @Test
    void sealInCircuitLatchesAndStopsAgain() {
        // start (normally open push) in parallel with the relay's own contact, in series
        // with stop (normally closed push), feeding the relay's coil: the textbook motor starter
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 24, 20, 0.05, 1);
        SwitchDevice stop = new SwitchDevice(2, true, true);
        SwitchDevice start = new SwitchDevice(3, false, true);
        RelayLink relay = relay(4, 5, false);
        g.addDevice(bat);
        g.addDevice(stop);
        g.addDevice(start);
        add(g, relay);
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.LIGHT, 1);
        g.connectPorts(2, 1, 3, 0, Wire.Gauge.LIGHT, 1);
        g.connectPorts(2, 1, 5, 0, Wire.Gauge.LIGHT, 1);
        g.connectPorts(3, 1, 4, 0, Wire.Gauge.LIGHT, 1);
        g.connectPorts(5, 1, 4, 0, Wire.Gauge.LIGHT, 1);
        run(g, 0.5);
        assertFalse(relay.isPickedUp());

        start.setClosed(true);
        run(g, 0.3);
        start.setClosed(false); // let go of the button
        run(g, 1);
        assertTrue(relay.isPickedUp(), "held in by its own contact");

        stop.setClosed(false);
        run(g, 0.3);
        stop.setClosed(true);
        run(g, 1);
        assertFalse(relay.isPickedUp(), "stop breaks the seal");
    }

    @Test
    void overloadWeldsTheContactShut() {
        Rig r = rig(false);
        ElectricalGrid g = r.g();
        // swap the lamp's job for a heavy load: 120 V across 4 ohm is 30 A on 10 A contacts
        ResistorDevice heavy = new ResistorDevice(7, 4);
        g.addDevice(heavy);
        g.connectPorts(4, 1, 7, 0, Wire.Gauge.HEAVY, 1);
        r.button().setClosed(true);
        run(g, 3);
        assertTrue(r.relay().contact().isWelded(), "welded after a few seconds at 3x");
        r.button().setClosed(false);
        run(g, 0.5);
        assertFalse(r.relay().isPickedUp());
        assertTrue(heavy.power() > 1000, "a welded contact keeps conducting: " + heavy.power());
        r.relay().contact().dress();
        run(g, 0.5);
        assertTrue(heavy.power() < 1, "dressed contact opens: " + heavy.power());
    }
}
