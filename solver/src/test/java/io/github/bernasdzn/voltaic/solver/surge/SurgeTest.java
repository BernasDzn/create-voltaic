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
package io.github.bernasdzn.voltaic.solver.surge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Connection;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.Frame;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.grid.device.ArresterDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthElectrodeDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.FuseDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.JunctionDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.surge.SurgeDamage.Effect;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** Lightning on and near a line from a battery (1) over two poles (2, 3) to a machine (4) and a lamp (5). */
class SurgeTest {
    static final double DT = 0.05;

    static final class Line {
        final ElectricalGrid g = new ElectricalGrid();
        final BatteryDevice battery = new BatteryDevice(1, 120, 100, 0.15, 0.9);
        final JunctionDevice near = new JunctionDevice(2), far = new JunctionDevice(3);
        final ResistorDevice machine = new ResistorDevice(4, 24);
        final LampDevice lamp = new LampDevice(5, 120, 60);
        final Frame frame;
        final List<Connection> open = new ArrayList<>();
        Connection hot;

        Line(Wire.Gauge gauge) {
            for (Device d : new Device[] {battery, near, far, machine, lamp}) {
                g.addDevice(d);
            }
            frame = g.fitFrame(machine, 120);
            frame.setFooting(400);
            for (int t = 0; t < 2; t++) {
                g.connect(battery.terminal(t), near.terminal(t), gauge, 5);
                Connection c = g.connect(near.terminal(t), far.terminal(t), gauge, 20);
                hot = hot == null ? c : hot;
                open.add(c);
                g.connect(far.terminal(t), machine.terminal(t), gauge, 5);
                g.connect(machine.terminal(t), lamp.terminal(t), gauge, 3);
            }
        }

        EarthElectrodeDevice stake(long id, double x) {
            EarthElectrodeDevice e = new EarthElectrodeDevice(id);
            e.setSoil(x, 64, 0, 3, 100);
            g.addDevice(e);
            return e;
        }

        ArresterDevice arrester(long id, double metres) {
            ArresterDevice a = new ArresterDevice(id, 120);
            g.addDevice(a);
            for (int t = 0; t < 2; t++) {
                g.connect(machine.terminal(t), a.terminal(t), Wire.Gauge.HEAVY, metres);
            }
            return a;
        }

        void run(double seconds) {
            for (int i = 0; i < Math.round(seconds / DT); i++) {
                g.tick(DT);
            }
        }

        Surge surge(Stroke s) {
            g.tick(DT);
            Surge u = new Surge(s);
            for (Network n : g.networks()) {
                u.add(n, d -> 500);
            }
            return u;
        }

        SurgeDamage.Report hit() {
            Surge u = surge(Stroke.TYPICAL);
            u.strike(hot, 0.4);
            return finish(u);
        }

        SurgeDamage.Report passing(double metres) {
            Surge u = surge(Stroke.TYPICAL);
            for (Connection c : open) {
                u.induce(c, 5, c.length(), metres);
            }
            return finish(u);
        }

        SurgeDamage.Report finish(Surge u) {
            Surge.Outcome o = u.run();
            assertTrue(o.complete(), "solved to the end, " + o.steps() + " steps, " + o.retries() + " retries");
            SurgeDamage.Report r = SurgeDamage.apply(g, o);
            return r;
        }
    }

    @Test
    void aStrokeHasItsCrestAndItsTail() {
        Stroke s = Stroke.TYPICAL;
        double most = 0, at = 0, half = 0;
        for (double t = 0; t < 1e-3; t += 1e-7) {
            double i = s.current(t);
            if (i > most) {
                most = i;
                at = t;
            }
            if (i > s.peak() / 2) {
                half = t;
            }
        }
        assertEquals(30e3, most, 1500);
        assertTrue(at > 5e-6 && at < 25e-6, "crest at " + at);
        assertEquals(75e-6, half, 15e-6);
        // CIGRE: the action integral of a median negative stroke is some 5.5e4 A2s
        assertTrue(s.specificEnergy() > 3e4 && s.specificEnergy() < 1e5, "" + s.specificEnergy());
        SplittableRandom r = new SplittableRandom(1);
        int strong = 0;
        for (int i = 0; i < 1000; i++) {
            Stroke n = Stroke.natural(r::nextDouble);
            strong += n.peak() > 30e3 ? 1 : 0;
        }
        assertEquals(500, strong, 60);
    }

    @Test
    void aHitOnABareLineBurnsWhatIsOnIt() {
        Line l = new Line(Wire.Gauge.MEDIUM);
        SurgeDamage.Report r = l.hit();
        assertTrue(l.frame.isFaulted(), "the machine's winding is burnt through");
        assertTrue(r.has(4, Effect.BURNT));
        assertTrue(r.has(2, Effect.FLASH) && r.has(3, Effect.FLASH), "the poles flash over");
        l.run(0.5);
        assertTrue(l.g.networks().get(0).lastResult().ok());
    }

    @Test
    void aBulbGoesWhenOneSideOfTheLineIsEarthed() {
        Line l = new Line(Wire.Gauge.MEDIUM);
        l.g.connect(l.battery.terminal(0), l.stake(7, 0).terminal(0), Wire.Gauge.MEDIUM, 2);
        l.run(0.5);
        SurgeDamage.Report r = l.hit();
        assertTrue(l.lamp.isBurnt(), "the two wires go up apart from each other, and it arcs inside the bulb");
        assertTrue(r.has(5, Effect.BURNT));
    }

    @Test
    void anArresterOnTheMachinesOwnEarthSavesIt() {
        Line l = new Line(Wire.Gauge.MEDIUM);
        ArresterDevice a = l.arrester(6, 1);
        EarthElectrodeDevice stake = l.stake(7, 0);
        l.g.connect(a.terminal(ArresterDevice.EARTH), stake.terminal(0), Wire.Gauge.HEAVY, 2);
        l.g.connect(l.machine.terminal(l.machine.frameTerminal()), a.terminal(ArresterDevice.EARTH), Wire.Gauge.HEAVY, 1);
        SurgeDamage.Report r = l.hit();
        assertFalse(l.frame.isFaulted(), "the machine is whole");
        assertFalse(l.lamp.isBurnt(), "and the lamp");
        assertTrue(r.has(6, Effect.ARRESTED));
        assertEquals(1, a.surges());
        assertTrue(a.lastSurge() > 2000, "took " + a.lastSurge());
        assertFalse(a.isSpent());
        assertTrue(a.wear() > 0);
        l.run(0.5);
        assertEquals(120, Math.abs(l.lamp.voltage()), 10);
    }

    @Test
    void anArresterFarFromTheMachineComesTooLate() {
        Line l = new Line(Wire.Gauge.MEDIUM);
        ArresterDevice a = l.arrester(6, 15);
        EarthElectrodeDevice stake = l.stake(7, 0);
        l.g.connect(a.terminal(ArresterDevice.EARTH), stake.terminal(0), Wire.Gauge.HEAVY, 2);
        l.g.connect(l.machine.terminal(l.machine.frameTerminal()), a.terminal(ArresterDevice.EARTH), Wire.Gauge.HEAVY, 15);
        l.hit();
        assertTrue(l.frame.isFaulted(), "fifteen metres of wire are too much of a coil");
    }

    @Test
    void anArresterDoesLittleForAMachineThatIsEarthedElsewhere() {
        Line l = new Line(Wire.Gauge.MEDIUM);
        ArresterDevice a = l.arrester(6, 1);
        EarthElectrodeDevice stake = l.stake(7, 0), other = l.stake(8, 40);
        l.g.connect(a.terminal(ArresterDevice.EARTH), stake.terminal(0), Wire.Gauge.HEAVY, 2);
        l.g.connect(l.machine.terminal(l.machine.frameTerminal()), other.terminal(0), Wire.Gauge.HEAVY, 2);
        l.hit();
        assertTrue(l.frame.isFaulted(), "the arrester's earth rises by its amps times its ohms, the frame's doesn't");
    }

    @Test
    void aStrokeNearbyScarsAnUnearthedLineAndAnArresterStopsThat() {
        Line bare = new Line(Wire.Gauge.MEDIUM);
        SurgeDamage.Report r = bare.passing(20);
        assertFalse(bare.frame.isFaulted(), "it isn't enough to burn a machine");
        assertTrue(bare.frame.damageFraction() > 0, "but it leaves its mark: " + r);

        Line kept = new Line(Wire.Gauge.MEDIUM);
        ArresterDevice a = kept.arrester(6, 1);
        EarthElectrodeDevice stake = kept.stake(7, 0);
        kept.g.connect(a.terminal(ArresterDevice.EARTH), stake.terminal(0), Wire.Gauge.HEAVY, 2);
        kept.passing(20);
        assertEquals(0, kept.frame.damageFraction(), 1e-3);

        Line distant = new Line(Wire.Gauge.MEDIUM);
        distant.passing(500);
        assertEquals(0, distant.frame.damageFraction(), 1e-3);
    }

    @Test
    void anEarthedNeutralAloneTakesTheEdgeOffAStrokeNearby() {
        Line l = new Line(Wire.Gauge.MEDIUM);
        EarthElectrodeDevice stake = l.stake(7, 0);
        l.g.connect(l.battery.terminal(1), stake.terminal(0), Wire.Gauge.MEDIUM, 2);
        l.passing(60);
        assertEquals(0, l.frame.damageFraction(), 1e-3);
    }

    @Test
    void aThinDownConductorMeltsAndAThickOneDoesNot() {
        for (Wire.Gauge gauge : Wire.Gauge.values()) {
            ElectricalGrid g = new ElectricalGrid();
            JunctionDevice rod = new JunctionDevice(1);
            EarthElectrodeDevice e = new EarthElectrodeDevice(2);
            e.setSoil(0, 64, 0, 3, 100);
            g.addDevice(rod);
            g.addDevice(e);
            Connection c = g.connect(rod.terminal(0), e.terminal(0), gauge, 10);
            g.tick(DT);
            Surge u = new Surge(new Stroke(50e3, 5e-6, 75e-6, 4));
            u.add(g.networks().get(0), d -> 20e3);
            u.strike(rod.terminal(0));
            SurgeDamage.Report r = SurgeDamage.apply(g, u.run());
            assertEquals(gauge == Wire.Gauge.LIGHT, c.temperatureC() > 300, gauge + " " + c.temperatureC());
            assertTrue(r.grounds().get(0).amps() > 0.5 * 50e3, "most of it goes down the wire: " + r.grounds());
            // 40 ohms of stake would be two million volts: the soil sparks and it is far less
            assertTrue(r.grounds().get(0).volts() < 0.6 * 50e3 * e.resistance(), "" + r.grounds());
        }
    }

    @Test
    void aBoardOnTheLineLosesAChipUnlessAVaristorIsAcrossItsPins() {
        for (boolean kept : new boolean[] {false, true}) {
            BoardDesign d = new BoardDesign();
            d.addPin(new BoardDesign.Pin(BoardDesign.PinKind.VCC, 0, 0, 0, 12));
            d.addPin(new BoardDesign.Pin(BoardDesign.PinKind.GND, 0, 0, 1));
            d.addPart(new Part(Kind.LED, 0, 0, 1, 1)); // straight across: a chip like any other
            if (kept) {
                d.addPart(new Part(Kind.VARISTOR, 0, 0, 1, 18));
            }
            ElectricalGrid g = new ElectricalGrid();
            BoardDevice b = new BoardDevice(1, d, false);
            EarthElectrodeDevice e = new EarthElectrodeDevice(2);
            JunctionDevice pole = new JunctionDevice(3);
            g.addDevice(b);
            g.addDevice(e);
            g.addDevice(pole);
            Connection c = g.connect(b.terminal(0), pole.terminal(0), Wire.Gauge.LIGHT, 20);
            g.connect(b.terminal(1), e.terminal(0), Wire.Gauge.LIGHT, 2);
            g.tick(DT);
            Surge u = new Surge(Stroke.TYPICAL);
            u.add(g.networks().get(0), x -> 500);
            u.induce(c, 6, 20, 15);
            SurgeDamage.Report r = SurgeDamage.apply(g, u.run());
            assertEquals(!kept, r.has(1, Effect.BURNT), "varistor " + kept + ": " + r);
        }
    }

    @Test
    void lightningJumpsFromAnUnwiredRodToALineCloseBy() {
        for (double metres : new double[] {1, 12}) {
            Line l = new Line(Wire.Gauge.MEDIUM);
            Surge u = l.surge(Stroke.TYPICAL);
            u.strikeEarth(100, 150, 0);
            u.airFromStroke(l.machine.terminal(0), metres);
            SurgeDamage.Report r = l.finish(u);
            assertEquals(metres == 1, !r.jumps().isEmpty());
            assertEquals(metres == 1, l.frame.isFaulted());
        }
    }

    @Test
    void aFuseGoesWithALineThatIsHit() {
        Line l = new Line(Wire.Gauge.MEDIUM);
        FuseDevice fuse = new FuseDevice(9, 6);
        ResistorDevice load = new ResistorDevice(10, 24);
        l.g.addDevice(fuse);
        l.g.addDevice(load);
        l.g.connect(l.near.terminal(0), fuse.terminal(0), Wire.Gauge.MEDIUM, 2);
        l.g.connect(fuse.terminal(1), load.terminal(0), Wire.Gauge.MEDIUM, 2);
        l.g.connect(load.terminal(1), l.near.terminal(1), Wire.Gauge.MEDIUM, 2);
        l.g.fitFrame(load, 120).setFooting(20);
        l.hit();
        assertTrue(fuse.isBlown(), "heat " + fuse.heatFraction());
    }

    @Test
    void aTownIsSolvedInAMomentToo() {
        ElectricalGrid g = new ElectricalGrid();
        g.addDevice(new BatteryDevice(1, 120, 100, 0.15, 0.9));
        List<Connection> lines = new ArrayList<>();
        for (int k = 0; k < 100; k++) {
            JunctionDevice pole = new JunctionDevice(100 + k);
            ResistorDevice load = new ResistorDevice(300 + k, 100);
            g.addDevice(pole);
            g.addDevice(load);
            g.fitFrame(load, 120).setFooting(400);
            for (int t = 0; t < 2; t++) {
                lines.add(g.connect(k == 0 ? g.device(1).terminal(t) : g.device(100 + (k - 1) / 2).terminal(t), pole.terminal(t), Wire.Gauge.MEDIUM, 15));
                g.connect(pole.terminal(t), load.terminal(t), Wire.Gauge.LIGHT, 5);
            }
        }
        g.tick(DT);
        for (int round = 0; round < 3; round++) {
            Surge u = new Surge(Stroke.TYPICAL);
            u.add(g.networks().get(0), d -> 500);
            lines.forEach(c -> u.induce(c, 5, 15, 40));
            if (round == 2) {
                u.strike(lines.get(40), 0.5);
            }
            Surge.Outcome o = u.run();
            assertTrue(o.complete());
        }
    }
}
