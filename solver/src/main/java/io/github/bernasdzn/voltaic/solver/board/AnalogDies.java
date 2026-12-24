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
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.element.Bjt;
import io.github.bernasdzn.voltaic.solver.element.Diode;
import io.github.bernasdzn.voltaic.solver.element.Mosfet;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import java.util.List;

/**
 * The dies of the analog chips: timers, op-amps, comparators, an audio amplifier, a
 * thermometer, a level meter and analog switches, each its transistors, resistors and
 * capacitors between its leads. A timer times because two comparators watch a divider and
 * set and reset a latch; an op-amp's gain, speed and limits are its transistors'.
 */
final class AnalogDies {
    private AnalogDies() {}

    /** Whether this class has a die for {@code kind}. */
    static boolean builds(Kind kind) {
        return kind.ordinal() >= Kind.TIMER.ordinal() && kind.ordinal() <= Kind.ANALOG_MUX.ordinal();
    }

    /** What the plastic of a small package sheds, W. */
    private static final double SMALL_WATTS = 0.6;

    static Element build(Board b, Kind kind, int index, int[] n) {
        Circuit c = b.circuit();
        Leads l = new Leads(kind, n);
        double supply = b.supplyVoltage();
        return switch (kind) {
            case TIMER -> {
                LogicIc ic = new LogicIc(c, l.at("VCC"), l.at("GND"), supply);
                timer(ic, l, "");
                yield packaged(b, index, ic, ic.vcc, ic.gnd, LogicIc.MAX_SUPPLY, SMALL_WATTS);
            }
            case DUAL_TIMER -> {
                LogicIc ic = new LogicIc(c, l.at("VCC"), l.at("GND"), supply);
                timer(ic, l, "1");
                timer(ic, l, "2");
                yield packaged(b, index, ic, ic.vcc, ic.gnd, LogicIc.MAX_SUPPLY, 2 * SMALL_WATTS);
            }
            case OPAMP_SINGLE -> {
                LinearIc ic = new LinearIc(c, l.at("V+"), l.at("V-"));
                classicAmplifier(ic, l.at("IN+"), l.at("IN-"), l.at("OUT"), l.at("NUL1"), l.at("NUL2"));
                yield packaged(b, index, ic, ic.vcc, ic.gnd, 44, SMALL_WATTS);
            }
            case OPAMP_QUAD -> {
                LinearIc ic = new LinearIc(c, l.at("VCC"), l.at("GND"));
                for (int i = 1; i <= 4; i++) {
                    ic.amplifier(l.at(i + "IN+"), l.at(i + "IN-"), l.at(i + "OUT"));
                }
                yield packaged(b, index, ic, ic.vcc, ic.gnd, LinearIc.MAX_SUPPLY, SMALL_WATTS);
            }
            case OPAMP_JFET -> {
                LinearIc ic = new LinearIc(c, l.at("V+"), l.at("V-"));
                for (int i = 1; i <= 2; i++) {
                    jfetAmplifier(ic, l.at(i + "IN+"), l.at(i + "IN-"), l.at(i + "OUT"));
                }
                yield packaged(b, index, ic, ic.vcc, ic.gnd, LinearIc.MAX_SUPPLY, SMALL_WATTS);
            }
            case COMPARATOR_DUAL, COMPARATOR_QUAD -> {
                LinearIc ic = new LinearIc(c, l.at("VCC"), l.at("GND"));
                for (int i = 1; i <= (kind == Kind.COMPARATOR_QUAD ? 4 : 2); i++) {
                    comparator(ic, l.at(i + "IN+"), l.at(i + "IN-"), l.at(i + "OUT"));
                }
                yield packaged(b, index, ic, ic.vcc, ic.gnd, LinearIc.MAX_SUPPLY, SMALL_WATTS);
            }
            case AUDIO_AMP -> {
                LinearIc ic = new LinearIc(c, l.at("VS"), l.at("GND"));
                audioAmplifier(ic, l);
                yield packaged(b, index, ic, ic.vcc, ic.gnd, 18, 1.2);
            }
            case TEMP_SENSOR -> {
                LinearIc ic = new LinearIc(c, l.at("VS"), l.at("GND"));
                Bjt[] sense = thermometer(ic, l.at("OUT"));
                b.airSensors.add(celsius -> {
                    for (Bjt q : sense) {
                        q.setTemperature(celsius + 273.15);
                    }
                });
                yield packaged(b, index, ic, ic.vcc, ic.gnd, LinearIc.MAX_SUPPLY, 0.3);
            }
            case BAR_DRIVER -> {
                LinearIc ic = new LinearIc(c, l.at("V+"), l.at("V-"));
                barDriver(ic, l);
                yield packaged(b, index, ic, ic.vcc, ic.gnd, 25, 1.4);
            }
            case ANALOG_SWITCH -> {
                LogicIc ic = new LogicIc(c, l.at("VCC"), l.at("GND"), supply);
                for (int i = 1; i <= 4; i++) {
                    int off = ic.inverter(l.at(i + "C"), true), on = ic.inverter(off, false);
                    pass(ic, l.at(i + "A"), l.at(i + "B"), on, off);
                    clamps(ic, l.at(i + "A"));
                    clamps(ic, l.at(i + "B"));
                }
                yield packaged(b, index, ic, ic.vcc, ic.gnd, LogicIc.MAX_SUPPLY, SMALL_WATTS);
            }
            case ANALOG_MUX -> {
                LogicIc ic = analogSelector(c, l, supply);
                yield packaged(b, index, ic, ic.vcc, ic.gnd, LogicIc.MAX_SUPPLY, SMALL_WATTS);
            }
            default -> throw new IllegalStateException("no die for " + kind);
        };
    }

    /** The part a die makes: it fails short across its supply leads from heat or from more than {@code maxVolts}. */
    static Element packaged(Board b, int index, Dissipates die, int vcc, int gnd, double maxVolts, double watts) {
        Resistor leak = b.circuit().add(new Resistor(vcc, gnd, PartModel.Chip.HEALTHY));
        return b.model(index, new PartModel.Packaged(leak, die, maxVolts, watts));
    }

    // ---- the timer ------------------------------------------------------------------------

    /** Transconductance of a timer's output and discharge transistors: about 6 ohms on at 5 V. */
    private static final double TIMER_OUT_BETA = 0.04;

    /**
     * One timer, in CMOS as a 7555: three equal resistors put CTRL at two thirds of the supply
     * and a tap at one third; a comparator with an N-channel pair watches THR against CTRL, one
     * with a P-channel pair (which works down to ground) TRIG against the tap; they reset and
     * set a latch, set winning, and /RST winning over both; the latch drives a wide output pair
     * and the open-drain discharge transistor.
     */
    private static void timer(LogicIc ic, Leads l, String half) {
        double pair = 1e-3, load = 1e-3, small = 5e-4;
        int ctrl = l.at(half + "CTRL"), low = ic.node();
        ic.resistor(ic.vcc, ctrl, 100e3);
        ic.resistor(ctrl, low, 100e3);
        ic.resistor(low, ic.gnd, 100e3);
        // bias: a resistor sets one current, mirrors copy it into both comparators
        int nb = ic.node(), pb = ic.node(true);
        ic.resistor(ic.vcc, nb, 100e3);
        ic.fet(false, nb, nb, ic.gnd, small);
        ic.fet(false, nb, pb, ic.gnd, small);
        ic.fet(true, pb, pb, ic.vcc, small);
        // threshold: y1 falls, and r rises, as THR passes CTRL
        int tail1 = ic.node(), y1 = ic.node(true), m1 = ic.node(true), r = ic.node();
        ic.fet(false, nb, tail1, ic.gnd, 4 * small);
        ic.fet(false, l.at(half + "THR"), y1, tail1, pair);
        ic.fet(false, ctrl, m1, tail1, pair);
        ic.fet(true, m1, m1, ic.vcc, load);
        ic.fet(true, m1, y1, ic.vcc, load);
        ic.fet(true, y1, r, ic.vcc, load);
        ic.fet(false, nb, r, ic.gnd, 2 * small);
        // trigger: y2 rises, and sN falls, as TRIG passes below the tap
        int tail2 = ic.node(true), y2 = ic.node(), m2 = ic.node(), sN = ic.node(true);
        ic.fet(true, pb, tail2, ic.vcc, 4 * small);
        ic.fet(true, l.at(half + "TRIG"), y2, tail2, pair);
        ic.fet(true, low, m2, tail2, pair);
        ic.fet(false, m2, m2, ic.gnd, load);
        ic.fet(false, m2, y2, ic.gnd, load);
        ic.fet(false, y2, sN, ic.gnd, load);
        ic.fet(true, pb, sN, ic.vcc, 2 * small);
        // the latch: idle (output low) while qN is high
        int qN = ic.node(true);
        int hold = ic.nor(false, qN, r);
        int set = ic.nand(sN, ic.inverter(hold, true));
        ic.inverter(ic.and(ic.delayed(l.at(half + "/RST")), set), qN, LogicIc.OUT_BETA);
        ic.inverter(qN, l.at(half + "OUT"), TIMER_OUT_BETA);
        ic.fet(false, qN, l.at(half + "DIS"), ic.gnd, TIMER_OUT_BETA);
    }

    // ---- op-amps and comparators --------------------------------------------------------------

    /**
     * The classic op-amp (a 741): NPN followers into common-base PNPs, whose bias loop keeps the
     * input pair's current steady; a mirror with its two emitter resistors on the offset-null
     * leads; a Darlington gain stage with 30 pF round it; and a class AB output.
     */
    private static void classicAmplifier(LinearIc ic, int inP, int inN, int out, int nul1, int nul2) {
        int vp = ic.vcc, vn = ic.gnd;
        int n11 = ic.node(), n12 = ic.node(), n10 = ic.node(), e10 = ic.node(), n8 = ic.node();
        // reference: a resistor between a PNP and an NPN diode, and a small current off it (Widlar's)
        ic.pnp(n12, n12, vp, 1);
        ic.resistor(n12, n11, 39e3);
        ic.npn(n11, n11, vn, 1);
        ic.npn(n11, n10, e10, 1);
        ic.resistor(e10, vn, 5e3);
        // input: followers, common-base PNPs, and the loop that makes their sum the small current
        int e1 = ic.node(), e2 = ic.node(), c3 = ic.node(), s = ic.node(), mb = ic.node();
        ic.npn(inP, n8, e1, 1);
        ic.npn(inN, n8, e2, 1);
        ic.pnp(n8, n8, vp, 1);
        ic.pnp(n8, n10, vp, 1);
        ic.pnp(n10, c3, e1, 1);
        ic.pnp(n10, s, e2, 1);
        ic.npn(mb, c3, nul1, 1);
        ic.npn(mb, s, nul2, 1);
        ic.npn(c3, vp, mb, 1);
        ic.resistor(mb, vn, 50e3);
        ic.resistor(nul1, vn, 1e3);
        ic.resistor(nul2, vn, 1e3);
        gainAndOutput(ic, s, out, n12, 1, LinearIc.COMPENSATION, 27);
    }

    /**
     * What a {@code 741} and a {@code 072} share after their input stage: a Darlington gain
     * stage on {@code s} loaded by a PNP source (from the bias line {@code pb}), a Miller
     * capacitor, and a class AB pair of followers biased by two diodes, each limited by a
     * transistor across its {@code sense} ohms.
     */
    private static void gainAndOutput(LinearIc ic, int s, int out, int pb, double load, double farads, double sense) {
        int vp = ic.vcc, vn = ic.gnd;
        int e16 = ic.node(), x = ic.node(), top = ic.node(), mid = ic.node();
        ic.npn(s, vp, e16, 1);
        ic.resistor(e16, vn, 50e3);
        int e17 = ic.node();
        ic.npn(e16, x, e17, 4);
        ic.resistor(e17, vn, 100);
        ic.pnp(pb, top, vp, load);
        ic.npn(top, top, mid, 2);
        ic.npn(mid, mid, x, 2);
        ic.capacitor(s, x, farads);
        int eN = ic.node(), eP = ic.node(), lim = ic.node();
        ic.npn(top, vp, eN, 3);
        ic.resistor(eN, out, sense);
        ic.npn(eN, top, out, 1);
        ic.pnp(x, vn, eP, 3);
        ic.resistor(eP, out, sense);
        // sinking too much: a mirror takes the gain stage's drive away
        ic.pnp(eP, lim, out, 1);
        ic.npn(lim, lim, vn, 1);
        ic.npn(lim, s, vn, 1);
    }

    /** A 072's amplifier: a P-channel junction FET pair, whose gates draw only leakage, and ten times a 741's speed. */
    private static void jfetAmplifier(LinearIc ic, int inP, int inN, int out) {
        int vp = ic.vcc, vn = ic.gnd;
        int pb = ic.node(), tail = ic.node(), d = ic.node(), s = ic.node(), r1 = ic.node(), r2 = ic.node();
        ic.pnp(pb, pb, vp, 1);
        ic.resistor(pb, vn, 100e3);
        ic.pnp(pb, tail, vp, 1);
        for (int k = 0; k < 2; k++) {
            int gate = k == 0 ? inP : inN;
            ic.heats(ic.circuit.add(Mosfet.junction(gate, k == 0 ? s : d, tail, true, 1.5, 600e-6)));
            ic.circuit.add(new Diode(tail, gate, 1e-14, 1, 0));
        }
        ic.npn(d, d, r1, 1);
        ic.npn(d, s, r2, 1);
        ic.resistor(r1, vn, 1e3);
        ic.resistor(r2, vn, 1e3);
        gainAndOutput(ic, s, out, pb, 3, 15e-12, 30);
    }

    /**
     * A 393's comparator: the 358's input stage with nothing to slow it, then a transistor from
     * the output to ground and none to the supply: OUT needs a pull-up resistor.
     */
    private static void comparator(LinearIc ic, int inP, int inN, int out) {
        int vp = ic.vcc, vn = ic.gnd;
        int ref = ic.node(), tail = ic.node(), bufP = ic.node(), bufN = ic.node();
        ic.pnp(ref, ref, vp, 1);
        ic.resistor(ref, vn, 400e3);
        ic.pnp(ref, tail, vp, 2);
        ic.pnp(inP, vn, bufP, 0.25);
        ic.pnp(ref, bufP, vp, 0.5);
        ic.pnp(inN, vn, bufN, 0.25);
        ic.pnp(ref, bufN, vp, 0.5);
        int m = ic.node(), s = ic.node(), x = ic.node();
        ic.pnp(bufP, m, tail, 1);
        ic.pnp(bufN, s, tail, 1);
        ic.npn(m, m, vn, 8);
        ic.npn(m, s, vn, 8);
        ic.npn(s, x, vn, 8);
        ic.pnp(ref, x, vp, 10);
        ic.npn(x, out, vn, 20);
        ic.capacitor(s, vn, 5e-12);
        ic.capacitor(x, vn, 10e-12);
    }

    // ---- the audio amplifier ----------------------------------------------------------------------

    /**
     * A 386: PNP followers into a PNP pair whose emitters join through 1.5 k (150 ohms of it
     * short of GAIN2, the rest between the GAIN leads), one emitter fed from the supply through
     * 30 k and the other from the output through 15 k. The two currents balance with the output
     * at half the supply, and the resistors make the gain: 20, or 200 with the 1.35 k bypassed.
     */
    private static void audioAmplifier(LinearIc ic, Leads l) {
        int vs = ic.vcc, gnd = ic.gnd, out = l.at("OUT"), byp = l.at("BYP");
        int inP = l.at("IN+"), inN = l.at("IN-"), g1 = l.at("GAIN1"), g2 = l.at("GAIN2");
        ic.resistor(inP, gnd, 50e3);
        ic.resistor(inN, gnd, 50e3);
        int b2 = ic.node(), b3 = ic.node(), e2 = ic.node(), m = ic.node(), s = ic.node();
        ic.pnp(inN, gnd, b2, 1);
        ic.pnp(b2, m, e2, 2);
        ic.pnp(inP, gnd, b3, 1);
        ic.pnp(b3, s, g1, 2);
        ic.resistor(vs, byp, 15e3);
        ic.resistor(byp, e2, 15e3);
        ic.resistor(e2, g2, 150);
        ic.resistor(g2, g1, 1350);
        ic.resistor(g1, out, 15e3);
        ic.npn(m, m, gnd, 4);
        ic.npn(m, s, gnd, 4);
        // gain stage, its load a mirrored current, and a class AB output: an NPN above, a PNP
        // and an NPN acting as one wide PNP below
        int x = ic.node(), top = ic.node(), mid = ic.node(), ref = ic.node(), low = ic.node();
        ic.npn(s, x, gnd, 8);
        ic.pnp(ref, ref, vs, 1);
        ic.resistor(ref, gnd, 12e3);
        ic.pnp(ref, top, vs, 4);
        // (the two diodes half the size of the output: some 7 mA idles through it)
        ic.npn(top, top, mid, 100);
        ic.npn(mid, mid, x, 100);
        ic.npn(top, vs, out, 200);
        ic.pnp(x, low, out, 8);
        ic.npn(low, out, gnd, 200);
        ic.resistor(low, gnd, 5e3);
        ic.capacitor(s, x, 50e-12);
    }

    // ---- the thermometer ------------------------------------------------------------------------------

    /**
     * A bandgap cell turned thermometer. Two NPNs, one eight times the other, held at equal
     * currents by an amplifier: the difference of their base-emitter drops, across a resistor,
     * is proportional to absolute temperature, and so is the voltage their currents make on the
     * resistor below. A second amplifier takes 2.3 base-emitter drops (which fall as it warms)
     * off that, which lands on zero at the freezing point and climbs 10 mV a degree. Returns the
     * two transistors that feel the temperature.
     */
    private static Bjt[] thermometer(LinearIc ic, int out) {
        int base = ic.node(), e = ic.node(), e2 = ic.node(), c1 = ic.node(), c2 = ic.node();
        Bjt one = ic.npn(base, c1, e, 1), eight = ic.npn(base, c2, e2, 8);
        ic.resistor(e2, e, THERMO_DELTA_OHMS);
        ic.resistor(e, ic.gnd, THERMO_TAIL_OHMS);
        ic.resistor(ic.vcc, c1, 75e3);
        ic.resistor(ic.vcc, c2, 75e3);
        ic.amplifier(c1, c2, base);
        // out = e + (e - base) x R2 / R1: e is the rising voltage, base - e one drop
        int inv = ic.node();
        ic.resistor(base, inv, 60e3);
        ic.resistor(inv, out, 60e3 * THERMO_DROPS);
        int pos = ic.node();
        ic.resistor(e, pos, 42e3); // so both inputs' bias currents see the same resistance
        ic.amplifier(pos, inv, out);
        return new Bjt[] {one, eight};
    }

    /** The cell's resistors, trimmed as a maker's laser would, and how many junction drops come off. */
    private static final double THERMO_DELTA_OHMS = 2.7e3, THERMO_TAIL_OHMS = 42.36e3, THERMO_DROPS = 2.323;

    // ---- the level meter ----------------------------------------------------------------------------------

    /**
     * A 3914: a 1.25 V reference between REF and ADJ whose load current sets the LEDs'; ten
     * equal resistors from RLO to RHI; at each tap a comparator that lets its LED's sink run
     * once SIG passes it. In dot mode (MODE left open) each comparator also puts out the LED
     * below; tied to V+, MODE switches that off and the LEDs make a bar.
     */
    private static void barDriver(LinearIc ic, Leads l) {
        int vp = ic.vcc, vn = ic.gnd, ref = l.at("REF"), adj = l.at("ADJ");
        // reference: a bandgap cell sitting on ADJ, its amplifier driving a follower, whose
        // collector current (all of what REF's load draws) a mirror hands to the LED drivers
        int e = ic.node(), e2 = ic.node(), c1 = ic.node(), c2 = ic.node(), drive = ic.node(), pm = ic.node();
        PowerDies.cell(ic, ref, adj, vp, c1, c2, e, e2);
        ic.amplifier(c1, c2, drive);
        ic.npn(drive, pm, ref, 10);
        ic.pnp(pm, pm, vp, 10);
        // bias line for the comparators, and the signal through a follower
        int bias = ic.node(), sig = ic.node();
        ic.pnp(bias, bias, vp, 1);
        ic.resistor(bias, vn, 400e3);
        ic.pnp(l.at("SIG"), vn, sig, 0.25);
        ic.pnp(bias, sig, vp, 1);
        // dots: a second bias line, for the transistors that shut each LED's neighbour below. It
        // runs through a transistor that MODE, tied high, turns off
        int db = ic.node(), dots = ic.node(), dotOn = ic.node(), mode = ic.node();
        ic.pnp(db, db, vp, 1);
        ic.resistor(db, dots, 200e3);
        ic.pnp(bias, dotOn, vp, 1);
        ic.npn(dotOn, dots, vn, 4);
        ic.resistor(l.at("MODE"), mode, 100e3);
        ic.resistor(mode, vn, 100e3);
        ic.npn(mode, dotOn, vn, 4);
        int below = l.at("RLO");
        int shut = -1;
        for (int i = 1; i <= 10; i++) {
            int tap = i == 10 ? l.at("RHI") : ic.node();
            ic.resistor(below, tap, 1e3);
            below = tap;
            int tail = ic.node(), at = ic.node(), m = ic.node(), y = ic.node(), off = ic.node(), gate = ic.node();
            ic.pnp(bias, tail, vp, 2);
            ic.pnp(tap, vn, at, 0.25);
            ic.pnp(bias, at, vp, 1);
            ic.pnp(sig, m, tail, 1);
            ic.pnp(at, y, tail, 1);
            ic.npn(m, m, vn, 8);
            ic.npn(m, y, vn, 8);
            // y is high once SIG is past the tap: then off falls, and stops shorting the sink's drive
            ic.npn(y, off, vn, 8);
            ic.pnp(bias, off, vp, 4);
            ic.npn(off, gate, vn, 4);
            ic.pnp(pm, gate, vp, 10);
            ic.npn(gate, gate, vn, 4);
            ic.npn(gate, l.at("L" + i), vn, 40);
            if (shut >= 0) {
                // (through a resistor: a saturated transistor would take all of off's current,
                // and leave none for the one that shuts this LED)
                int nb = ic.node(), into = ic.node();
                ic.pnp(db, nb, vp, 1);
                ic.resistor(off, into, 22e3);
                ic.npn(into, nb, vn, 4);
                ic.npn(nb, shut, vn, 4);
            }
            shut = gate;
        }
    }

    // ---- analog switches ---------------------------------------------------------------------------------------

    /** Transconductance of an analog switch's two transistors: some 50 ohms on at 5 V. */
    private static final double PASS_BETA = 5e-3;

    private static void pass(LogicIc ic, int a, int b, int on, int off) {
        ic.fet(false, on, a, b, PASS_BETA);
        ic.fet(true, off, a, b, PASS_BETA);
    }

    /** The junctions between a switch's leads and the die, which conduct when a signal leaves the supply's range. */
    private static void clamps(LogicIc ic, int lead) {
        ic.clamp(lead, ic.vcc);
        ic.clamp(ic.gnd, lead);
    }

    /**
     * A 4051: the logic leads swing between GND and VCC, the switches between VEE and VCC, so
     * each logic level passes through a cross-coupled pair that stretches it down to VEE.
     */
    private static LogicIc analogSelector(Circuit c, Leads l, double supply) {
        LogicIc logic = new LogicIc(c, l.at("VCC"), l.at("GND"), supply);
        LogicIc ic = new LogicIc(c, l.at("VCC"), l.at("VEE"), supply);
        ic.shares(logic);
        String[] names = {"A", "B", "C", "INH"};
        int[][] wide = new int[4][2];
        for (int i = 0; i < 4; i++) {
            int low = logic.inverter(l.at(names[i]), true), high = logic.inverter(low, false);
            int y = ic.node(false), yN = ic.node(true);
            ic.fet(true, low, y, ic.vcc, 2 * LogicIc.BETA);
            ic.fet(true, high, yN, ic.vcc, 2 * LogicIc.BETA);
            ic.fet(false, yN, y, ic.gnd, LogicIc.BETA / 8);
            ic.fet(false, y, yN, ic.gnd, LogicIc.BETA / 8);
            wide[i][0] = ic.inverter(yN, false);
            wide[i][1] = ic.inverter(y, true);
        }
        clamps(ic, l.at("COM"));
        for (int k = 0; k < 8; k++) {
            int off = ic.nand(wide[3][1], wide[0][1 - (k & 1)], wide[1][1 - (k >> 1 & 1)], wide[2][1 - (k >> 2)]);
            pass(ic, l.at("Y" + k), l.at("COM"), ic.inverter(off, k == 0), off);
            clamps(ic, l.at("Y" + k));
        }
        return ic;
    }

    /** The nodes of a chip's leads, by name. */
    record Leads(Kind kind, int[] nodes) {
        int at(String name) {
            return nodes[index(name)];
        }

        /** Which lead has that name, counted from 0. */
        int index(String name) {
            int i = List.of(kind.leadNames()).indexOf(name);
            if (i < 0) {
                throw new IllegalStateException(kind + " has no lead " + name);
            }
            return i;
        }
    }
}
