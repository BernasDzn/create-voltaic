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
package io.github.bernasdzn.voltaic.solver.reactor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A reactor from a cold start to full power, and what it does when one leaves it alone. */
class ReactorTest {
    private static final double TICK = 0.05;

    private final Vessel vessel = new Vessel();
    private final Core core = vessel.core();
    private double rods, pump, sink, demand, taken;

    // ---- a man at the levers and a plant around it -------------------------------------------------

    private void fuelled() {
        fuelled(14_000, 20);
    }

    private void fuelled(double kg, double celsius) {
        for (int p = 0; p < Core.PLACES; p++) {
            vessel.setFuel(p, Fuel.fresh());
        }
        vessel.pour(kg, celsius);
        pump = 2560;
        sink = 9e6;
    }

    private void rods(double out) {
        rods = Math.max(0, Math.min(1, out));
        for (int b = 0; b < Core.BANKS; b++) {
            core.setOut(b, rods);
        }
    }

    private void steer(double celsius, double most) {
        double want = Math.max(2e6, Math.min(most, taken + 10e6 * (celsius - vessel.hot())));
        double dollars = Math.max(-0.4, Math.min(0.2, 0.3 * Math.log(want / vessel.watts())));
        double error = (dollars - core.dollars()) * 0.002, speed = (core.dollars() < -1 ? 0.011 : 0.0044) * TICK;
        rods(rods + Math.max(-speed, Math.min(speed, error)));
    }

    private void step() {
        taken = 0;
        double flow = 0;
        if (pump > 0) {
            double hot = vessel.hot(), kg = vessel.draw(pump * TICK), carries = kg / TICK * Steam.capacity(hot);
            if (kg > 0) {
                taken = Math.min(demand, Math.max(0, carries * (hot - 180) * (1 - Math.exp(-sink / carries))));
                vessel.pour(kg, hot - taken / carries);
            }
            flow = kg / TICK;
        }
        vessel.setFlow(flow);
        vessel.step(TICK);
    }

    private void run(double seconds, double most) {
        for (int k = 0; k < seconds / TICK; k++) {
            if (most > 0) {
                steer(275, most);
            }
            step();
        }
    }

    private void hotAndCritical() {
        fuelled();
        run(1000, 120e6);
        demand = 1e12;
    }

    // ---- tests ---------------------------------------------------------------------------------------

    @Test
    void steamIsAsInTheTables() {
        assertEquals(1.0142e5, Steam.pressure(100), 200);
        assertEquals(69.15e5, Steam.pressure(285), 1e4);
        assertEquals(741.4, Steam.water(285), 1.5);
        assertEquals(998, Steam.water(20), 1);
        assertEquals(1510e3, Steam.latent(285), 6e3);
        assertEquals(233, Steam.celsius(Steam.heat(233)), 0.05);
        assertEquals(150, Steam.boilingPoint(Steam.pressure(150)), 0.05);
    }

    @Test
    void aFewAssembliesAreNotEnough() {
        // with every rod out: loaded from the middle, it takes some to keep a chain reaction going
        vessel.pour(14_000, 20);
        rods(1);
        int needed = 0;
        for (int d = 0; d < 9 && needed == 0; d++) {
            for (int p = 0; p < Core.PLACES; p++) {
                if (Math.abs(Core.column(p) - 3) + Math.abs(Core.row(p) - 3) == d && needed == 0) {
                    vessel.setFuel(p, Fuel.fresh());
                    vessel.step(TICK);
                    core.settle();
                    needed = core.multiplication() > 1 ? core.loaded() : 0;
                }
            }
        }
        assertTrue(needed >= 5 && needed <= 12, "critical with " + needed);
    }

    @Test
    void theRodsHoldAFullCore() {
        fuelled();
        rods(0);
        step();
        core.settle();
        assertTrue(core.multiplication() < 0.95, "all in: " + core.multiplication());
        // and with the best of them stuck outside
        core.setOut(0, 1);
        step();
        core.settle();
        assertTrue(core.multiplication() < 1.06, "one out: " + core.multiplication());
        rods(1);
        step();
        core.settle();
        assertTrue(core.multiplication() > 1.08, "all out: " + core.multiplication());
    }

    @Test
    void itHeatsItsWaterAndCarriesFullPower() {
        hotAndCritical();
        assertTrue(vessel.hot() > 255 && vessel.hot() < 292, "hot " + vessel.hot());
        assertEquals(0, vessel.damage());
        for (sink = 2e6; sink < 14e6; sink += 2e6) {
            run(30, 1.05e9);
        }
        run(500, 1.05e9);
        assertTrue(taken > 800e6, "carries " + taken / 1e6 + " MW");
        assertEquals(taken, vessel.watts(), 0.15 * taken);
        assertEquals(0, vessel.damage());
        assertTrue(vessel.hottestTube() < 330, "tubes " + vessel.hottestTube());
        assertTrue(vessel.hottestPellet() > 800 && vessel.hottestPellet() < 2300, "pellets " + vessel.hottestPellet());

        // less steam is drawn, and with nobody at the rods it makes less heat by itself
        double before = vessel.watts();
        demand = taken / 2;
        run(120, 0);
        assertTrue(vessel.watts() < 0.7 * before, "follows: " + vessel.watts() / before);

        // the current fails: the rods fall, the pumps stop, and its ash goes on boiling the water off
        double full = before;
        rods(0);
        pump = 0;
        run(20, 0);
        assertTrue(vessel.watts() < 0.09 * full && vessel.watts() > 0.005 * full, "afterglow " + vessel.watts() / full);
        double water = vessel.water();
        run(120, 0);
        assertTrue(vessel.water() < water - 200, "boils off " + (water - vessel.water()));
        assertTrue(vessel.pressure() < 90e5, "bar " + vessel.pressure() / 1e5);
        assertFalse(vessel.isBreached());
    }

    /** As if it had run for weeks. */
    private void old(double watts) {
        double[] glow = new double[Afterglow.SORTS];
        for (int k = 0; k < 200; k++) {
            Afterglow.decay(glow, watts / Core.PLACES, 3600);
        }
        for (int p = 0; p < Core.PLACES; p++) {
            System.arraycopy(glow, 0, core.fuel(p).afterglow, 0, glow.length);
        }
    }

    @Test
    void leftAloneItMelts() {
        fuelled(11_000, 280);
        pump = 0;
        old(1e9);
        rods(0);
        double hydrogen = 0, minutes = 0;
        while (!vessel.isBreached() && minutes < 90) {
            for (int k = 0; k < 600; k++) {
                vessel.step(0.1);
            }
            minutes++;
            hydrogen = Math.max(hydrogen, vessel.hydrogen());
        }
        assertTrue(vessel.isBreached(), "breached; tubes " + vessel.hottestTube() + " pellets " + vessel.hottestPellet());
        assertTrue(minutes > 12, "after " + minutes);
        assertTrue(hydrogen > 10, "hydrogen " + hydrogen);
        assertTrue(vessel.damage() > 0.3);
        assertFalse(vessel.isBurst());
    }

    @Test
    void waterInTimeSavesIt() {
        fuelled(11_000, 280);
        pump = 0;
        old(1e9);
        rods(0);
        for (int k = 0; k < 60_000 && vessel.level() > 0.8; k++) {
            vessel.step(TICK);
        }
        assertTrue(vessel.level() <= 0.8, "level " + vessel.level());
        assertEquals(0, vessel.damage());
        // 20 kg/s of cold water is more than it boils off
        for (int k = 0; k < 12_000; k++) {
            vessel.pour(Math.min(1, vessel.takes()), 20);
            vessel.step(TICK);
        }
        assertEquals(0, vessel.damage());
        assertTrue(vessel.level() > 3, "level " + vessel.level());
        assertTrue(vessel.hottestTube() < 330, "tubes " + vessel.hottestTube());
    }

    @Test
    void tooFastTearsItApart() {
        fuelled();
        run(60, 1e6);
        rods(1);
        run(5, 0);
        assertTrue(vessel.isBreached());
        assertTrue(vessel.isBurst());
    }

    @Test
    void canBeSetGoing() {
        for (int p = 0; p < Core.PLACES; p++) {
            vessel.setFuel(p, Fuel.fresh());
        }
        vessel.settle(330e6, 260, 2560);
        double out = core.out(0);
        assertTrue(out > 0.1 && out < 0.7, "rods " + out);
        pump = 2560;
        sink = 9.6e6;
        demand = 330e6;
        run(60, 0);
        assertEquals(330e6, vessel.watts(), 40e6);
        assertEquals(250, vessel.hot(), 15);
        // what has run for long carries all of its afterglow: some 13 MeV of the 200 of each splitting (ANSI 5.1: 6.6 %, and 0.4 % of the heavy ones)
        assertEquals(0.068, core.afterglow() / core.watts(), 0.008);
    }

    @Test
    void xenonComesAfterAShutdown() {
        fuelled();
        for (int p = 0; p < Core.PLACES; p++) {
            Fuel f = core.fuel(p);
            f.iodine = 3e-9;
            f.xenon = 1e-9;
        }
        step();
        double at = core.xenon(), most = at;
        for (int k = 0; k < 60; k++) {
            run(60, 0);
            most = Math.max(most, core.xenon());
        }
        assertTrue(most > 1.3 * at, "peak " + most / at);
        assertTrue(core.xenon() < most * 0.7, "and goes: " + core.xenon() / most);
    }

    @Test
    void fuelLies() {
        Fuel f = Fuel.fresh();
        assertFalse(f.isSpent());
        for (int k = 0; k < 100; k++) {
            Afterglow.decay(f.afterglow, 20e6, 3600);
        }
        double hot = f.glow();
        f.lie(600);
        assertTrue(f.glow() < 0.5 * hot && f.glow() > 0, "glow " + f.glow() / hot);
        assertArrayEquals(f.save(), Fuel.load(f.save()).save(), 1e-12);
    }

    @Test
    void isSavedWhole() {
        hotAndCritical();
        run(30, 200e6);
        Vessel other = new Vessel();
        for (int p = 0; p < Core.PLACES; p++) {
            other.setFuel(p, Fuel.load(core.fuel(p).save()));
        }
        other.load(vessel.save());
        assertEquals(vessel.watts(), other.watts(), 1e-6 * vessel.watts());
        assertEquals(vessel.pressure(), other.pressure(), 1);
        assertEquals(vessel.level(), other.level(), 1e-6);
        for (int k = 0; k < 100; k++) {
            vessel.step(TICK);
            other.step(TICK);
        }
        assertEquals(vessel.watts(), other.watts(), 0.05 * vessel.watts());
    }
}
