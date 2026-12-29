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
package io.github.bernasdzn.voltaic.solver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Battery;
import io.github.bernasdzn.voltaic.solver.element.BatteryRating;
import io.github.bernasdzn.voltaic.solver.element.BatteryState;
import io.github.bernasdzn.voltaic.solver.element.Chemistry;
import io.github.bernasdzn.voltaic.solver.element.CurrentSource;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import org.junit.jupiter.api.Test;

/** What comes out of the cells' chemistry, against what real cells do. */
class BatteryTest {
    static final int G = Circuit.GROUND;
    /** The mod's two batteries. */
    static final BatteryRating LEAD = new BatteryRating(Chemistry.LEAD_ACID, 60, 40, 0.15, 2000);
    static final BatteryRating IRON = new BatteryRating(Chemistry.NICKEL_IRON, 95, 30, 0.35, 2000);

    /** A battery with a current drawn from it, or driven into it if negative. */
    static class Rig {
        final Circuit c = new Circuit();
        final int pos = c.addNode();
        final BatteryRating rating;
        final BatteryState state;
        final Battery bat;
        final CurrentSource draw;

        Rig(BatteryRating rating, double charge, double amps) {
            this.rating = rating;
            state = new BatteryState(charge);
            bat = c.add(new Battery(G, pos, rating, state));
            draw = c.add(new CurrentSource(pos, G, amps));
            c.add(new Resistor(pos, G, 1e6));
        }

        /** Runs it on a supply of {@code volts} instead. */
        static Rig on(BatteryRating rating, double charge, double volts) {
            Rig r = new Rig(rating, charge, 0);
            int supply = r.c.addNode();
            r.c.add(new VoltageSource(G, supply, volts));
            r.c.add(new Resistor(supply, r.pos, 0.05));
            return r;
        }

        void run(double seconds, double dt) {
            for (int i = 0, n = (int) Math.round(seconds / dt); i < n; i++) {
                StepResult r = c.step(dt);
                assertTrue(r.ok(), () -> r + " at " + bat.terminalVoltage() + " V, charge " + bat.stateOfCharge());
            }
        }

        /** Joules that go in or out until {@code done}. */
        double energyUntil(java.util.function.BooleanSupplier done) {
            double joules = 0;
            do {
                run(10, 1);
                joules += Math.abs(bat.terminalVoltage() * bat.current()) * 10;
            } while (!done.getAsBoolean());
            return joules;
        }

        double cellVolts() {
            return bat.terminalVoltage() / rating.cells();
        }
    }

    /** Ah out of a full battery until its cells fall to {@code cut} volts. */
    static double capacity(Rig r, double amps, double cut) {
        double ah = 0;
        r.draw.setCurrent(amps);
        r.run(1, 0.5);
        while (r.cellVolts() > cut) {
            r.run(5, 0.5);
            ah += amps * 5 / 3600;
        }
        return ah;
    }

    @Test
    void aHeavyLoadGetsLessOutAndRestBringsItBack() {
        double slow = capacity(new Rig(LEAD, 1, 0), 4, 1.75);
        Rig r = new Rig(LEAD, 1, 0);
        double fast = capacity(r, 40, 1.75);
        assertEquals(37, slow, 2, "at the 10 hour rate");
        assertEquals(0.53 * 40, fast, 3, "in an hour, as lead cells do");
        double spent = r.cellVolts();
        r.draw.setCurrent(0);
        r.run(1800, 1);
        assertTrue(r.cellVolts() > spent + 0.2, "rest brings the voltage back: " + r.cellVolts());
        double more = capacity(r, 10, 1.75);
        assertTrue(more > 8, "and there is more in it for a lighter load: " + more + " Ah");
        // nickel-iron minds a heavy current much less in charge, but more in voltage
        assertTrue(capacity(new Rig(IRON, 1, 0), 30, 0.9) > 0.75 * 30);
    }

    @Test
    void itGivesNoMoreThanItHeld() {
        Rig r = new Rig(LEAD, 0.3, 0);
        Resistor load = r.c.add(new Resistor(r.pos, G, 6));
        double joules = 0;
        for (int i = 0; i < 4 * 3600 * 5; i++) {
            r.run(0.2, 0.2);
            joules += load.current() * load.current() * 6 * 0.2;
        }
        double held = 0.3 * 40 * 3600 * 118;
        assertTrue(joules < held && joules > 0.5 * held, "gave " + joules / held + " of what it held");
        assertTrue(r.bat.terminalVoltage() < 20, "and is dead: " + r.bat.terminalVoltage() + " V");
        assertTrue(r.bat.stateOfCharge() >= 0 && r.bat.stateOfCharge() < 0.06);
    }

    @Test
    void theVoltageClimbsAndItGassesOnceItIsFull() {
        Rig r = new Rig(LEAD, 0, -8);
        r.run(0.5 * 40 / 8 * 3600, 1);
        double half = r.cellVolts();
        assertEquals(0.5, r.bat.stateOfCharge(), 0.01, "nearly all of the current charges it");
        r.run(0.6 * 40 / 8 * 3600, 1);
        assertTrue(half > 2.08 && half < 2.2, "half charged at " + half);
        assertTrue(r.cellVolts() > 2.5 && r.cellVolts() < 2.75, "full at " + r.cellVolts());
        assertTrue(r.bat.stateOfCharge() > 0.95);
        assertTrue(r.bat.gassingCurrent() > 0.6 * 8, "most of it is gas now: " + r.bat.gassingCurrent());
        // Faraday: 0.336 ml an Ah in every cell
        double water = r.state.water();
        r.run(3600, 1);
        assertEquals(8 * 60 * 0.336 / 2000, water - r.state.water(), 0.15 * 8 * 60 * 0.336 / 2000);
    }

    /** Empties it at a fifth of the capacity, then what one more charge and discharge gives back, 0 to 1. */
    static double efficiency(BatteryRating rating, double cut) {
        double amps = rating.ampHours() / 5;
        Rig r = new Rig(rating, 0.95, amps);
        r.energyUntil(() -> r.cellVolts() < cut);
        r.draw.setCurrent(-amps);
        double in = r.energyUntil(() -> r.bat.stateOfCharge() > 0.95);
        r.draw.setCurrent(amps);
        return r.energyUntil(() -> r.cellVolts() < cut) / in;
    }

    @Test
    void leadGivesBackMoreOfItThanIron() {
        double lead = efficiency(LEAD, 1.7), iron = efficiency(IRON, 0.9);
        assertTrue(lead > 0.75 && lead < 0.93, "lead-acid " + lead);
        assertTrue(iron > 0.6 && iron < 0.8, "nickel-iron " + iron);
        assertTrue(iron < lead - 0.08, "nickel-iron " + iron + ", lead-acid " + lead);
    }

    @Test
    void aDynamoTurnedUpFillsLeadButHardlyIron() {
        Rig lead = Rig.on(LEAD, 0.5, 132), iron = Rig.on(IRON, 0.5, 132), up = Rig.on(IRON, 0.5, 144);
        lead.run(5, 0.5);
        iron.run(5, 0.5);
        up.run(5, 0.5);
        assertTrue(-lead.bat.current() > 15, "lead takes " + -lead.bat.current());
        assertTrue(-iron.bat.current() < 6, "iron takes " + -iron.bat.current());
        assertTrue(-up.bat.current() > 8, "and at 144 V " + -up.bat.current());
        lead.run(6 * 3600, 2);
        assertTrue(lead.bat.stateOfCharge() > 0.98, "full at 132 V: " + lead.bat.stateOfCharge());
        assertTrue(-lead.bat.current() < 0.5 && lead.bat.gassingCurrent() < 0.1, "and floats there, hardly gassing");
        assertTrue(lead.state.water() > 0.99);
    }

    @Test
    void leftFlatItSulphatesAndALongOverchargeCuresIt() {
        Rig flat = new Rig(LEAD, 0.02, 0), half = new Rig(LEAD, 0.6, 0), iron = new Rig(IRON, 0, 0);
        double tenDays = 10 * Chemistry.DAY;
        flat.run(tenDays, 2);
        half.run(tenDays, 2);
        iron.run(tenDays, 2);
        assertEquals(0.3, flat.state.sulphate(), 0.06);
        assertEquals(0, half.state.sulphate(), 1e-9);
        assertEquals(0, iron.state.sulphate(), 1e-9);
        assertEquals(0, flat.state.wear(), 1e-9, "none of it is lost for good");
        double had = flat.state.sulphate();
        // charged at 132 V it hardly gasses, so it hardly heals; at 144 V a few days do it
        Rig gentle = Rig.on(LEAD, 0.9, 132), hard = Rig.on(LEAD, 0.9, 144);
        gentle.state.setCondition(had, 0, 1);
        hard.state.setCondition(had, 0, 1);
        gentle.bat.stateChanged();
        hard.bat.stateChanged();
        gentle.run(4 * Chemistry.DAY, 1);
        hard.run(4 * Chemistry.DAY, 1);
        assertTrue(gentle.state.sulphate() > 0.7 * had, "132 V: " + gentle.state.sulphate());
        assertTrue(hard.state.sulphate() < 0.2 * had, "144 V: " + hard.state.sulphate());
        assertTrue(hard.state.water() > 0.97, "for a little water: " + hard.state.water());
    }

    @Test
    void weakAcidFreezesAndStrongAcidDoesNot() {
        Rig flat = new Rig(LEAD, 0.1, 0), full = new Rig(LEAD, 1, 0), iron = new Rig(IRON, 0.1, 0);
        for (Rig r : new Rig[] {flat, full, iron}) {
            r.bat.setAmbient(-15);
            r.state.setTemperature(-15);
            r.run(2 * Chemistry.DAY, 2);
            r.draw.setCurrent(10);
            r.run(1, 0.5);
        }
        assertTrue(flat.bat.frozen() > 0.9);
        assertTrue(flat.state.wear() > 0.15, "the ice cracks its plates: " + flat.state.wear());
        assertTrue(flat.bat.terminalVoltage() < 60, "and it gives nothing: " + flat.bat.terminalVoltage());
        assertEquals(0, full.state.wear() + iron.state.wear(), 1e-9);
        assertTrue(full.bat.terminalVoltage() > 108 && iron.bat.terminalVoltage() > 85);
    }

    @Test
    void aFlatBatteryInARowIsDrivenBackwards() {
        for (BatteryRating rating : new BatteryRating[] {LEAD, IRON}) {
            Circuit c = new Circuit();
            int mid = c.addNode(), top = c.addNode();
            BatteryState flat = new BatteryState(0.02), full = new BatteryState(1);
            Battery a = c.add(new Battery(G, mid, rating, flat));
            c.add(new Battery(mid, top, rating, full));
            c.add(new Resistor(top, G, 10));
            for (int i = 0; i < 3600; i++) {
                assertTrue(c.step(1).ok());
            }
            assertTrue(a.terminalVoltage() < 0, "its poles have changed places: " + a.terminalVoltage());
            assertEquals(rating == LEAD, flat.wear() > 0.02, "only lead suffers: " + flat.wear());
            assertEquals(0, full.wear(), 1e-9);
        }
    }

    @Test
    void aShortDrawsHundredsOfAmpsAndHeatsIt() {
        Rig r = new Rig(LEAD, 1, 0);
        r.c.add(new Resistor(r.pos, G, 0.002));
        r.run(0.05, 0.05);
        assertTrue(r.bat.current() > 500 && r.bat.current() < 1000, r.bat.current() + " A");
        r.run(30, 0.05);
        assertTrue(r.state.temperature() > 35, "warmed to " + r.state.temperature());
        assertTrue(r.bat.stateOfCharge() < 0.9);
        assertTrue(r.state.surfaceCharge() < r.bat.stateOfCharge() - 0.2, "the surface goes first");
    }

    @Test
    void theEnergyBalances() {
        // charged at 40 A and let cool nowhere: what went in is in the charge, the heat and the gas
        Rig r = new Rig(LEAD, 0.2, -40);
        double in = 0, stored = 0, gas = 0;
        for (int i = 0; i < 1200; i++) {
            r.bat.setAmbient(r.state.temperature());
            double before = r.bat.stateOfCharge(), ocv = r.bat.openCircuitVoltage();
            r.run(1, 0.05);
            in += 40 * r.bat.terminalVoltage();
            stored += (r.bat.stateOfCharge() - before) * 40 * 3600 * ocv;
            gas += r.bat.gassingCurrent() * 1.48 * 60;
        }
        double heat = (r.state.temperature() - 20) * 27 * 120 * 40;
        assertEquals(in, stored + gas + heat, 0.01 * in);
        assertTrue(heat > 0.03 * in, "some of it is heat: " + heat / in);
    }

    /** From any state, to any load, without the solver losing its way: a spent battery is all corners. */
    @Test
    void itAlwaysSettles() {
        for (BatteryRating rating : new BatteryRating[] {LEAD, IRON}) {
            for (double charge : new double[] {0, 1e-6, 1e-3, 0.02, 0.5, 0.98, 1}) {
                for (double from : new double[] {-100, -5, 0, 40, 300}) {
                    for (double to : new double[] {-100, -1, -0.01, 0, 0.01, 20, 2000}) {
                        for (double load : new double[] {1e6, 1000, 0.1}) {
                            Rig r = new Rig(rating, charge, from);
                            Resistor l = r.c.add(new Resistor(r.pos, G, 1000));
                            r.run(1e-6, 1e-6);
                            r.draw.setCurrent(to);
                            l.setResistance(load);
                            StepResult s = r.c.step(1e-6);
                            assertTrue(s.ok() && s.iterations() < 40,
                                charge + " " + from + " to " + to + " on " + load + ": " + s);
                            double out = r.bat.current() - r.bat.terminalVoltage() * (1 / load + 1e-6);
                            assertEquals(to, out, 0.05 + 1e-3 * Math.abs(to));
                        }
                    }
                }
            }
        }
    }

    @Test
    void waterCoversThePlates() {
        Rig r = new Rig(LEAD, 0.8, 10);
        r.run(1, 0.5);
        double wet = r.bat.terminalVoltage();
        r.state.setCondition(0, 0, 0.05);
        r.bat.stateChanged();
        r.run(1, 0.5);
        assertTrue(r.bat.terminalVoltage() < wet - 5, "dry plates: " + r.bat.terminalVoltage() + " after " + wet);
        r.draw.setCurrent(0);
        r.run(Chemistry.DAY, 1);
        assertTrue(r.state.wear() > 0.08, "they suffer in the air: " + r.state.wear());
        r.state.addWater(1);
        r.run(1, 0.5);
        assertEquals(1, r.state.wetted(), 1e-9);
        r.draw.setCurrent(10);
        r.run(1, 0.5);
        assertTrue(r.bat.terminalVoltage() > wet - 5, "under water again: " + r.bat.terminalVoltage());
    }
}
