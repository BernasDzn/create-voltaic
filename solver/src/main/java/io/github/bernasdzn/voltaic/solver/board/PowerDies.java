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

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.board.AnalogDies.Leads;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.element.Bjt;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import java.util.ArrayList;
import java.util.List;

/**
 * The dies that handle power: voltage regulators, a shunt reference, seven Darlington
 * switches and a motor driver.
 *
 * <p>The regulators are all one circuit. A <b>bandgap cell</b> ({@link #cell}) compares its
 * base voltage with a sum of two silicon voltages whose drifts with temperature cancel (1.25 V
 * in all); an <b>amplifier</b> turns the difference into drive for a <b>pass transistor</b>
 * between IN and OUT; a resistor in the pass transistor's emitter and a small transistor across
 * it make the <b>current limit</b>; and a transistor that a hot die turns on makes the
 * <b>thermal shutdown</b>, so a regulator asked for more than its package can shed holds its
 * temperature near 165 degrees C instead of its voltage.
 */
final class PowerDies {
    private PowerDies() {}

    /** Whether this class has a die for {@code kind}. */
    static boolean builds(Kind kind) {
        return kind.ordinal() >= Kind.REGULATOR_5V.ordinal() && kind.ordinal() <= Kind.MOTOR_DRIVER.ordinal();
    }

    /** The bandgap cell's voltage. */
    static final double BANDGAP_VOLTS = 1.25;

    static Element build(Board b, Kind kind, int index, int[] n) {
        Circuit c = b.circuit();
        Leads l = new Leads(kind, n);
        return switch (kind) {
            case REGULATOR_5V -> fixed(b, index, l, 5, false);
            case REGULATOR_12V -> fixed(b, index, l, 12, false);
            case REGULATOR_NEG5V -> fixed(b, index, l, 5, true);
            case REGULATOR_ADJ -> {
                // the cell stands on ADJ with its base on OUT, and the amplifier's current leaves by
                // OUT as well: nothing goes to ground, so it floats at whatever ADJ is held at
                LinearIc ic = new LinearIc(c, l.at("IN"), l.at("OUT"));
                yield regulator(b, index, ic, l.at("OUT"), l.at("OUT"), l.at("ADJ"), false, 40);
            }
            case REGULATOR_3V3 -> {
                LinearIc ic = new LinearIc(c, l.at("IN"), l.at("GND"));
                int fb = ic.node();
                ic.resistor(l.at("OUT"), fb, 5e3 * (3.3 / BANDGAP_VOLTS - 1));
                ic.resistor(fb, ic.gnd, 5e3);
                yield regulator(b, index, ic, l.at("OUT"), fb, ic.gnd, true, 20);
            }
            case SHUNT_REFERENCE -> shunt(b, index, l);
            case DARLINGTON_ARRAY -> darlingtons(b, index, l);
            case MOTOR_DRIVER -> motorDriver(b, index, l);
            default -> throw new IllegalStateException("no die for " + kind);
        };
    }

    // ---- regulators -----------------------------------------------------------------------

    /** The cell's resistors: 50 uA a side, and 1.25 V on the bases. */
    private static final double DELTA_OHMS = 1075, TAIL_OHMS = 6.15e3, SIDE_OHMS = 30e3;

    /**
     * A bandgap cell: two NPNs on one base, the second eight times the first with a resistor in
     * its emitter, their joined current through a second resistor to {@code foot}. At 1.25 V they
     * carry equal currents; above it the first carries more, below it less, which shows on their
     * collectors {@code c1} and {@code c2}. Returns the two, which feel the die's temperature.
     */
    static Bjt[] cell(LinearIc ic, int base, int foot, int rail, int c1, int c2, int e, int e2) {
        Bjt one = ic.npn(base, c1, e, 1), eight = ic.npn(base, c2, e2, 8);
        ic.resistor(e2, e, DELTA_OHMS);
        ic.resistor(e, foot, TAIL_OHMS);
        ic.resistor(rail, c1, SIDE_OHMS);
        ic.resistor(rail, c2, SIDE_OHMS);
        return new Bjt[] {one, eight};
    }

    private static Element fixed(Board b, int index, Leads l, double volts, boolean negative) {
        LinearIc ic = new LinearIc(b.circuit(), l.at("IN"), l.at("GND"), negative);
        int fb = ic.node();
        ic.resistor(l.at("OUT"), fb, 5e3 * (volts / BANDGAP_VOLTS - 1));
        ic.resistor(fb, ic.gnd, 5e3);
        return regulator(b, index, ic, l.at("OUT"), fb, ic.gnd, false, 40);
    }

    /** Sense resistor of the current limit: it starts at about 2.2 A. */
    private static final double LIMIT_OHMS = 0.35;

    /**
     * The regulator round a die: the cell between {@code sense} and {@code foot}, the amplifier
     * and the pass transistor. {@code low}: the pass transistor is driven by a PNP mirror from
     * the input rather than by the amplifier itself, so it needs a volt less above the output.
     */
    private static Element regulator(Board b, int index, LinearIc ic, int out, int sense, int foot, boolean low,
                                     double maxVolts) {
        int in = ic.vcc;
        int e = ic.node(), e2 = ic.node(), c1 = ic.node(), c2 = ic.node(), drive = ic.node(), em = ic.node();
        Bjt[] pair = cell(ic, sense, foot, in, c1, c2, e, e2);
        if (foot != ic.gnd) {
            // An adjustable one whose ADJ is turned down while something (a capacitor will do) still
            // holds OUT up has volts across the cell: both its collectors fall below OUT, which is the
            // amplifier's ground, and down there its inputs can't tell them apart and it leaves the pass
            // transistor on for good. Two followers, on one junction and on one and a half, keep them up
            // where the amplifier sees them, the first still the lower, and it lets go of the output.
            int one = ic.node(), more = ic.node();
            ic.resistor(in, more, 47e3);
            ic.resistor(more, one, 20e3);
            ic.resistor(one, ic.gnd, 40e3);
            ic.npn(one, more, ic.gnd, 1);
            ic.npn(one, in, c1, 1);
            ic.npn(more, in, c2, 1);
        }
        int base = drive;
        if (low) {
            base = ic.node();
            int m = ic.node(), re = ic.node();
            ic.amplifier(c1, c2, drive, 4 * LinearIc.COMPENSATION);
            ic.npn(drive, m, re, 4);
            ic.resistor(re, ic.gnd, 150);
            ic.pnp(m, m, in, 10);
            ic.pnp(m, base, in, 100);
            ic.resistor(base, out, 200);
        } else {
            ic.amplifier(c1, c2, drive);
        }
        ic.npn(base, in, em, 1000);
        Resistor limit = ic.resistor(em, out, LIMIT_OHMS);
        ic.npn(em, base, out, 4);
        // thermal shutdown: a third of a junction's drop on the base of a transistor. Its own drop
        // falls as the die warms, and at about 165 degrees C it carries enough to turn on two
        // more, which pull the amplifier's input down and hold it there until it has cooled some
        // fifteen degrees
        int z = ic.node(), hot = ic.node(), g = ic.node(), p = ic.node(), pull = ic.node();
        ic.resistor(in, z, 100e3);
        ic.npn(z, z, ic.gnd, 1);
        ic.resistor(z, hot, 20e3);
        ic.resistor(hot, ic.gnd, 10e3);
        Bjt guard = ic.npn(hot, g, ic.gnd, 40);
        ic.resistor(in, g, 20e3);
        ic.pnp(g, p, in, 1);
        ic.resistor(p, pull, 50e3);
        ic.resistor(pull, ic.gnd, 50e3);
        ic.resistor(pull, hot, 100e3);
        ic.npn(pull, c1, ic.gnd, 4);
        // it snaps over by feeding itself: these are what sets how fast
        ic.capacitor(hot, ic.gnd, 50e-12);
        ic.capacitor(pull, ic.gnd, 50e-12);
        Resistor broken = b.circuit().add(new Resistor(in, out, 1e9));
        Regulator m = new Regulator(limit, broken, ic, List.of(pair[0], pair[1], guard), maxVolts,
            l -> new Object[][] {{limit, l[0], l[1]}}, leadOf(b, index, in), leadOf(b, index, out));
        b.airSensors.add(m::air);
        return b.model(index, m);
    }

    /** Which lead of part {@code index} sits on circuit node {@code node}. */
    private static int leadOf(Board b, int index, int node) {
        int[][] t = b.design().parts().get(index).terminals();
        for (int i = 0; i < t.length; i++) {
            if (b.nodeAt(t[i][0], t[i][1]) == node) {
                return i;
            }
        }
        return 0;
    }

    /** Kelvins the die warms per watt, in a power package standing on a board, and how fast. */
    static final double THERMAL_RESISTANCE = 15, THERMAL_SECONDS = 6;

    /** A regulator: its die has a temperature, which its own transistors feel. Too much voltage across it shorts it. */
    static final class Regulator extends PartModel {
        private final Resistor broken;
        private final LinearIc die;
        private final List<Bjt> warm;
        private final double maxVolts;
        private final Object[][] flows;
        private double air = 25;
        private double celsius = 25;
        private double applied = Double.NaN;

        Regulator(Resistor limit, Resistor broken, LinearIc die, List<Bjt> warm, double maxVolts,
                  java.util.function.Function<int[], Object[][]> flows, int in, int out) {
            super(limit);
            this.broken = broken;
            this.die = die;
            this.warm = warm;
            this.maxVolts = maxVolts;
            this.flows = flows.apply(new int[] {in, out});
            meanA = false;
        }

        void air(double celsius) {
            this.celsius += celsius - air;
            air = celsius;
        }

        @Override
        Object[][] flows() {
            return flows;
        }

        /** The die's temperature, degrees C. */
        double celsius() {
            return celsius;
        }

        @Override
        double dissipation() {
            return die.dissipation();
        }

        @Override
        void update(double dt) {
            double k = dt / THERMAL_SECONDS;
            celsius = (celsius + k * (air + THERMAL_RESISTANCE * dissipation())) / (1 + k);
            if (!(Math.abs(celsius - applied) < 0.25)) {
                applied = celsius;
                for (Bjt q : warm) {
                    q.setTemperature(celsius + 273.15);
                }
            }
            showA = celsius / 100;
        }

        @Override
        boolean brokeItself() {
            if (Math.abs(broken.voltageDiff()) > maxVolts || celsius > 250) {
                breakIt();
                return true;
            }
            return false;
        }

        @Override
        void breakIt() {
            broken.setResistance(0.5);
        }
    }

    // ---- the shunt reference -----------------------------------------------------------------

    /**
     * A 431: a bandgap cell fed from K, its base a follower and a divider below REF; when REF
     * passes 2.5 V the cell's balance tips and a PNP drives a Darlington that pulls K down.
     */
    private static Element shunt(Board b, int index, Leads l) {
        int k = l.at("K"), a = l.at("A");
        LinearIc ic = new LinearIc(b.circuit(), k, a);
        int follow = ic.node(), base = ic.node(), e = ic.node(), e2 = ic.node(), c1 = ic.node(), c2 = ic.node();
        ic.npn(l.at("REF"), k, follow, 1);
        ic.resistor(follow, base, SHUNT_TOP_OHMS);
        ic.resistor(base, a, 12e3);
        ic.npn(base, c1, e, 1);
        ic.npn(base, c2, e2, 8);
        ic.resistor(e2, e, DELTA_OHMS);
        ic.resistor(e, a, TAIL_OHMS);
        ic.pnp(c2, c2, k, 2);
        ic.pnp(c2, c1, k, 2);
        int d = ic.node(), d2 = ic.node();
        ic.pnp(c1, d, k, 4);
        ic.resistor(d, a, 20e3);
        ic.npn(d, k, d2, 4);
        ic.resistor(d2, a, 2e3);
        Bjt out = ic.npn(d2, k, a, 100);
        ic.capacitor(c1, k, 200e-12);
        ic.clamp(a, k, 0.1);
        Resistor leak = b.circuit().add(new Resistor(k, a, PartModel.Chip.HEALTHY));
        return b.model(index, new PartModel.Packaged(leak, ic, 40, 0.8).carrying(new Object[][] {{out, 2, 1}}));
    }

    /** Above the cell's base in a 431, trimmed for 2.5 V at REF. */
    private static final double SHUNT_TOP_OHMS = 5.75e3;

    // ---- drivers ----------------------------------------------------------------------------------

    /** A 2003: seven Darlingtons with their base resistors, and a diode from each output to COM. */
    private static Element darlingtons(Board b, int index, Leads l) {
        int gnd = l.at("GND"), com = l.at("COM");
        LinearIc ic = new LinearIc(b.circuit(), com, gnd);
        List<Object[]> flows = new ArrayList<>();
        for (int i = 1; i <= 7; i++) {
            int base = ic.node(), mid = ic.node(), out = l.at(i + "C");
            ic.resistor(l.at(i + "B"), base, 2.7e3);
            ic.npn(base, out, mid, 20);
            Bjt q = ic.npn(mid, out, gnd, 400);
            ic.resistor(base, mid, 7.2e3);
            ic.resistor(mid, gnd, 3e3);
            ic.clamp(out, com, 0.35);
            ic.clamp(gnd, out, 0.35);
            flows.add(new Object[] {q, l.index(i + "C"), l.index("GND")});
        }
        Resistor leak = b.circuit().add(new Resistor(com, gnd, PartModel.Chip.HEALTHY));
        return b.model(index, new PartModel.Packaged(leak, ic, 60, 1.5).carrying(flows.toArray(new Object[0][])));
    }

    /**
     * A 293 with clamp diodes: CMOS logic on VCC1 decides, for each output, which of two
     * Darlingtons runs: the upper one from VCC2, fed by a PNP mirror that a level-shifting
     * transistor turns on, or the lower one to ground. With its enable low both are off.
     */
    private static Element motorDriver(Board b, int index, Leads l) {
        int gnd = l.at("GND"), vm = l.at("VCC2");
        LogicIc logic = new LogicIc(b.circuit(), l.at("VCC1"), gnd, b.supplyVoltage());
        LinearIc ic = new LinearIc(b.circuit(), vm, gnd);
        List<Object[]> flows = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            int y = l.at(i + "Y"), en = l.at(i < 3 ? "EN12" : "EN34"), a = l.at(i + "A");
            int on = logic.delayed(en), aN = logic.inverter(a, true);
            int up = logic.and(on, logic.inverter(aN, false)), down = logic.and(on, aN);
            int drive = logic.inverter(logic.inverter(up, true), false), low = logic.node();
            logic.buffer(down, low);
            // up: a current from the mirror at VCC2 into the upper Darlington
            int s = ic.node(), m = ic.node(), ub = ic.node(), ue = ic.node();
            logic.fet(false, drive, m, s, 2e-2);
            ic.resistor(s, gnd, 1e3);
            ic.pnp(m, m, vm, 10);
            ic.pnp(m, ub, vm, 20);
            ic.npn(ub, vm, ue, 20);
            Bjt high = ic.npn(ue, vm, y, 1000);
            ic.resistor(ub, ue, 10e3);
            ic.resistor(ue, y, 1e3);
            // down: straight from the logic
            int lb = ic.node(), le = ic.node();
            ic.resistor(low, lb, 1e3);
            ic.npn(lb, y, le, 20);
            Bjt sink = ic.npn(le, y, gnd, 1000);
            ic.resistor(lb, le, 10e3);
            ic.resistor(le, gnd, 1e3);
            ic.clamp(y, vm, 1);
            ic.clamp(gnd, y, 1);
            flows.add(new Object[] {high, l.index("VCC2"), l.index(i + "Y")});
            flows.add(new Object[] {sink, l.index(i + "Y"), l.index("GND")});
        }
        Resistor leak = b.circuit().add(new Resistor(vm, gnd, PartModel.Chip.HEALTHY));
        // its middle leads take the heat into the board's copper
        return b.model(index, new PartModel.Packaged(leak, () -> ic.dissipation() + logic.dissipation(), 36, 4)
            .carrying(flows.toArray(new Object[0][])));
    }
}
