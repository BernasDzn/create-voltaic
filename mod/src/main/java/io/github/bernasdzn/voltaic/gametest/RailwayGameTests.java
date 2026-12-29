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
package io.github.bernasdzn.voltaic.gametest;

import com.simibubi.create.content.trains.entity.Train;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.content.railway.GuidewayPower;
import io.github.bernasdzn.voltaic.content.railway.OverheadLine;
import io.github.bernasdzn.voltaic.content.railway.Railways;
import io.github.bernasdzn.voltaic.content.railway.OverheadPower;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.GuidewayStationDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Create trains under a contact wire, sent from one station to the other. */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RailwayGameTests {
    private RailwayGameTests() {}

    private static final int LENGTH = 76, FROM = 1, TO = 71, SPAN = 14;

    /** One trip of a train with two motors. */
    private static final class Trip {
        final RailwayYard yard;
        final LevelGrid grid;
        final double volts;
        Train train;
        int ticks = -1;
        double fastest, taken, given, hardest;
        OverheadPower.State state;

        Trip(GameTestHelper h, double volts) {
            yard = new RailwayYard(h.getLevel(), h.absolutePos(new BlockPos(1, 3, 12)), LENGTH);
            grid = LevelGrid.get(h.getLevel());
            this.volts = volts;
            yard.track();
            yard.wire(FROM, TO, SPAN);
            yard.feed(TO, volts);
            yard.station(yard.west(), "West " + volts);
            yard.station(yard.east(10), "East " + volts);
            yard.train(yard.east(10), 1, 2);
        }

        /** One tick; true once the train has arrived. */
        boolean tick(GameTestHelper h) {
            if (train == null) {
                train = h.getTick() < 10 ? null : yard.assemble(yard.east(10));
                return false;
            }
            OverheadPower p = (OverheadPower) Railways.power(train);
            h.assertTrue(p != null && p.motors() == 2, "the train has two motors and a pantograph");
            if (ticks < 0) {
                // the rails are looked at once a second
                if (volts > 0 ? p.state() == OverheadPower.State.ON_LINE : h.getTick() > 60) {
                    state = p.state();
                    yard.send(train, yard.west());
                    ticks = 0;
                }
                return false;
            }
            ticks++;
            fastest = Math.max(fastest, p.speed());
            hardest = Math.max(hardest, p.force());
            if (p.device() != null) {
                double joules = p.device().watts() * LevelGrid.TICK_SECONDS;
                taken += Math.max(0, joules);
                given += Math.max(0, -joules);
            }
            return ticks > 20 && train.speed == 0 && train.navigation.destination == null;
        }

        String said() {
            return String.format(java.util.Locale.ROOT, "%.0f V: %.2f s, fastest %.1f blocks/s, %.0f N, took %.1f kJ, gave back %.1f kJ",
                volts, ticks / 20.0, fastest, hardest, taken / 1000, given / 1000);
        }
    }

    /** Under a live wire the motors get the train there sooner, and it gives part of what it took back as it brakes. */
    @GameTest(template = "machine_yard", timeoutTicks = 1200, batch = "railway")
    public static void motorsPullATrain(GameTestHelper h) {
        Trip t = new Trip(h, 240);
        h.onEachTick(() -> {
            if (!h.testInfo.isDone() && t.tick(h)) {
                RadioGameTests.log(h, t.said());
                h.assertTrue(t.fastest > 14 && t.hardest > 1000, "pulled: " + t.said());
                h.assertTrue(t.given > 0.02 * t.taken && t.given < 0.7 * t.taken, "gave back: " + t.said());
                h.assertTrue(t.ticks < 200, "in time: " + t.said());
                // the line comes back from a save where it hung
                BlockPos at = t.yard.bracket(0);
                Vec3 foot = Vec3.atBottomCenterOf(at).add(5, -2, -1);
                LevelGrid back = LevelGrid.reloaded(t.grid, h.getLevel().registryAccess());
                OverheadLine.Touch<CableLink> was = t.grid.overhead().above(foot), is = back.overhead().above(foot);
                h.assertTrue(was != null && is != null && Math.abs(was.along() - is.along()) < 1e-6 && Math.abs(was.height() - is.height()) < 1e-6,
                    "the contact wire is saved with its place");
                t.yard.clear(t.train);
                h.succeed();
            }
        });
    }

    /** With no volts on the wire it is the train it would be without any of this. */
    @GameTest(template = "machine_yard", timeoutTicks = 1200, batch = "railwayDead")
    public static void aDeadWireLeavesAnOrdinaryTrain(GameTestHelper h) {
        Trip t = new Trip(h, 0);
        h.onEachTick(() -> {
            if (!h.testInfo.isDone() && t.tick(h)) {
                RadioGameTests.log(h, t.said());
                h.assertTrue(t.state == OverheadPower.State.NO_VOLTS, "it finds the wire dead: " + t.state);
                h.assertTrue(t.taken < 1 && t.hardest == 0, "nothing pulls: " + t.said());
                h.assertTrue(t.fastest > 8 && t.fastest <= 28.01, "it runs all the same: " + t.said());
                t.yard.clear(t.train);
                h.succeed();
            }
        });
    }

    /** One trip of a maglev train from the guideway's eastern station to its western one. */
    private static final class Flight {
        final RailwayYard yard;
        final double volts;
        final BlockPos power;
        Train train;
        int ticks = -1;
        double fastest, hardest, taken, given;

        Flight(GameTestHelper h, double volts) {
            yard = new RailwayYard(h.getLevel(), h.absolutePos(new BlockPos(1, 3, 12)), LENGTH, true);
            this.volts = volts;
            yard.track();
            power = yard.power(40, volts);
            yard.station(yard.west(), "West maglev " + volts);
            yard.station(yard.east(10), "East maglev " + volts);
            yard.train(yard.east(10), 1, 0);
        }

        GuidewayStationDevice device() {
            return (GuidewayStationDevice) LevelGrid.get(yard.level()).device(power);
        }

        /** One tick; true once the train has arrived. */
        boolean tick(GameTestHelper h) {
            if (train == null) {
                train = h.getTick() < 10 ? null : yard.assemble(yard.east(10));
                return false;
            }
            GuidewayPower p = (GuidewayPower) Railways.power(train);
            h.assertTrue(p != null && p.magnets() == 2, "the train has two bogeys with magnets");
            GuidewayStationDevice d = device();
            if (ticks < 0) {
                if (volts > 0 ? d.isLive() && p.station() == d : h.getTick() > 60) {
                    yard.send(train, yard.west());
                    ticks = 0;
                }
                return false;
            }
            ticks++;
            fastest = Math.max(fastest, p.speed());
            hardest = Math.max(hardest, p.force());
            double joules = d.watts() * LevelGrid.TICK_SECONDS;
            taken += Math.max(0, joules);
            given += Math.max(0, -joules);
            return ticks > 20 && train.speed == 0 && train.navigation.destination == null;
        }

        String said() {
            return String.format(java.util.Locale.ROOT, "maglev, %.0f V: %.2f s, fastest %.1f blocks/s, %.0f N, took %.1f kJ, gave back %.1f kJ",
                volts, ticks / 20.0, fastest, hardest, taken / 1000, given / 1000);
        }
    }

    /** The power station beside the guideway drives the train there and gives part of what it took back as it brakes. */
    @GameTest(template = "machine_yard", timeoutTicks = 1200, batch = "railwayMaglev")
    public static void aGuidewayDrivesATrain(GameTestHelper h) {
        Flight t = new Flight(h, 1000);
        h.onEachTick(() -> {
            if (!h.testInfo.isDone() && t.tick(h)) {
                RadioGameTests.log(h, t.said());
                h.assertTrue(t.fastest > 14 && t.hardest > 1000, "driven: " + t.said());
                h.assertTrue(t.given > 0.02 * t.taken && t.given < 0.8 * t.taken, "gave back: " + t.said());
                h.assertTrue(t.ticks < 200, "in time: " + t.said());
                t.yard.clear(t.train);
                h.succeed();
            }
        });
    }

    /** Without power in the guideway it is the train it would be without any of this. */
    @GameTest(template = "machine_yard", timeoutTicks = 1200, batch = "railwayMaglevDead")
    public static void aDeadGuidewayLeavesAnOrdinaryTrain(GameTestHelper h) {
        Flight t = new Flight(h, 0);
        h.onEachTick(() -> {
            if (!h.testInfo.isDone() && t.tick(h)) {
                RadioGameTests.log(h, t.said());
                h.assertTrue(t.taken < 1 && t.hardest == 0, "nothing drives it: " + t.said());
                h.assertTrue(t.fastest > 8 && t.fastest <= 28.01, "it runs all the same: " + t.said());
                t.yard.clear(t.train);
                h.succeed();
            }
        });
    }
}
