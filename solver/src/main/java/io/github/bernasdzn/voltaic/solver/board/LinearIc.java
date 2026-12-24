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
import io.github.bernasdzn.voltaic.solver.element.Bjt;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Diode;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import java.util.ArrayList;
import java.util.List;

/**
 * The inside of a bipolar linear chip (the dual op-amp): the transistors, resistors and
 * compensation capacitor of its die, wired between its leads. As with {@link LogicIc}
 * nothing here computes a gain or a swing: an amplifier is {@link Bjt}s, and its gain,
 * bandwidth, slew rate, input range, output swing and current limit are what those
 * transistors make of the supply.
 *
 * <p>Each of the two amplifiers is a simplified LM358, five blocks:
 * <ol>
 *   <li><b>Bias.</b> A diode-connected PNP from VCC with a resistor to ground sets a
 *       reference current (about 6 &micro;A at 5 V, in proportion to the supply: this die
 *       has no regulator); PNP mirrors copy it into the input pair's tail (1x), the input
 *       buffers (0.5x each), the gain stage's load (4x) and the output's resting pull-down.</li>
 *   <li><b>Input.</b> A PNP emitter follower on each input feeding a PNP differential pair.
 *       PNPs take their bases down to the negative rail, so the common-mode range includes
 *       ground and the chip works on one supply (the price is a base current of tens of
 *       nanoamps flowing out of the inputs, and an input range that ends a volt and a half
 *       below VCC). An NPN mirror loads the pair and turns its difference current into one
 *       signal.</li>
 *   <li><b>Gain.</b> One NPN common emitter with the PNP source as its load (a single
 *       junction: with an input at ground the pair's collectors sit a diode above ground,
 *       and one base-emitter drop is all they can drive) and a Miller capacitor from its base
 *       to its collector. The capacitor makes the stage an integrator: it sets the dominant
 *       pole, the gain-bandwidth product (input transconductance over 2&pi;Cc) and the slew
 *       rate (tail current over Cc).</li>
 *   <li><b>Pull-up.</b> An NPN Darlington emitter follower from the gain stage's collector. A
 *       15 &Omega; resistor in its emitter lets an NPN steal the Darlington's base drive when
 *       the current reaches about 40 mA: the short-circuit limit. The stealing transistor
 *       reaches the gain stage through a diode, so an output forced above the rail cannot
 *       push current back into it.</li>
 *   <li><b>Pull-down.</b> A current mirror holds a small resting sink on the output (the
 *       LM358's class A pull-down); a Darlington on the signal node takes over for heavy
 *       sinking and pulls the output down to a saturation voltage of a few millivolts. It
 *       turns on only once the signal node is two junction drops up, so with an input right at
 *       ground an output can sink only what the resting mirror and the loading allow. A
 *       15 &Omega; emitter resistor with an NPN across it limits the sink to about 40 mA.</li>
 * </ol>
 * Nodes inside the die have a 10 G&Omega; leak to ground so none is left floating, and the
 * die has a 1 nF capacitance between its supply leads, like {@link LogicIc}'s.
 */
class LinearIc implements Dissipates {
    /** Lead order of a {@link BoardDesign.Kind#OPAMP}. */
    static final int OUT1 = 0, IN1N = 1, IN1P = 2, GND = 3, IN2P = 4, IN2N = 5, OUT2 = 6, VCC = 7;
    /** Supply above which the die's junctions break down and it fails short. */
    static final double MAX_SUPPLY = 36;
    /** Capacitance of the die between its supply leads. */
    static final double DIE_CAPACITANCE = 1e-9;
    /** Miller capacitor of each amplifier, F. */
    static final double COMPENSATION = 30e-12;

    private static final double IS = 1e-15;
    private static final double NPN_BETA = 200, NPN_EARLY = 100;
    private static final double PNP_BETA = 50, PNP_EARLY = 50;
    /** Bias resistor: (5 V - Vbe) / 725 k = 6 uA. */
    private static final double BIAS_OHMS = 725e3;
    /** Gain-stage load current over the input pair's tail current. */
    private static final double LOAD_RATIO = 4;
    /** Each input buffer's current source over the reference. */
    private static final double BUFFER_RATIO = 0.5;
    /**
     * Junction areas: the buffers are small and the mirror and gain transistors wide, so at
     * their currents the buffers' base-emitter drop (about 0.6 V) is a little above the
     * mirror's and the gain transistor's (about 0.55 V): with an input at ground the pair's
     * collectors stay below its bases.
     */
    private static final double BUFFER_AREA = 0.25, WIDE = 8;
    /** The output's resting pull-down, over the reference current: a mirror, as the LM358's class A sink. */
    private static final double REST_SINK = 8;
    /**
     * In series with the gain transistor's base: when the output must sink hard the signal
     * node is driven up to two junction drops, to turn on the pull-down Darlington, and the
     * gain transistor (saturated by then) must not swallow all the drive the input stage has.
     */
    private static final double BASE_OHMS = 100e3;
    private static final double SENSE_OHMS = 15;
    private static final double LEAK_OHMS = 1e10;

    final Circuit circuit;
    final int vcc;
    final int gnd;
    /** Built upside down: every NPN a PNP and the other way round, with vcc the negative rail (a negative regulator). */
    private final boolean flipped;
    /** Everything on the die that dissipates power. */
    private final List<Element> dissipators = new ArrayList<>();
    /** The same, by kind, once they are all there: asked at every step. */
    private Bjt[] transistors;
    private Element[] others;

    LinearIc(Circuit circuit, int vcc, int gnd) {
        this(circuit, vcc, gnd, false);
    }

    LinearIc(Circuit circuit, int vcc, int gnd, boolean flipped) {
        this.circuit = circuit;
        this.vcc = vcc;
        this.gnd = gnd;
        this.flipped = flipped;
        circuit.add(new Capacitor(vcc, gnd, DIE_CAPACITANCE, 0));
    }

    /** Both amplifiers of an op-amp chip; {@code n} are the nodes of its 8 leads. */
    static LinearIc dualOpamp(Circuit c, int[] n) {
        LinearIc ic = new LinearIc(c, n[VCC], n[GND]);
        ic.amplifier(n[IN1P], n[IN1N], n[OUT1]);
        ic.amplifier(n[IN2P], n[IN2N], n[OUT2]);
        return ic;
    }

    void amplifier(int inP, int inN, int out) {
        amplifier(inP, inN, out, COMPENSATION);
    }

    /** One amplifier, with a Miller capacitor of {@code compensation} farads. */
    void amplifier(int inP, int inN, int out, double compensation) {
        int ref = node(), tail = node(), c1 = node(), s1 = node(), x = node();
        int u1 = node(), u2 = node(), ed = node();
        // bias
        npnOrPnp(true, ref, ref, vcc, 1);
        resistor(ref, gnd, BIAS_OHMS);
        npnOrPnp(true, ref, tail, vcc, 1);
        // input buffers: PNP emitter followers (collector to ground) with a small current source
        // each, so the pair's bases sit a diode above the inputs and its collectors (a diode
        // above ground, at the mirror) stay reverse biased with an input at ground
        int bufN = node(), bufP = node();
        npnOrPnp(true, inN, gnd, bufN, BUFFER_AREA);
        npnOrPnp(true, ref, bufN, vcc, BUFFER_RATIO);
        npnOrPnp(true, inP, gnd, bufP, BUFFER_AREA);
        npnOrPnp(true, ref, bufP, vcc, BUFFER_RATIO);
        // input pair, NPN mirror load: the mirror's diode side is the inverting input's
        npnOrPnp(true, bufN, c1, tail, 1);
        npnOrPnp(true, bufP, s1, tail, 1);
        npnOrPnp(false, c1, c1, gnd, WIDE);
        npnOrPnp(false, c1, s1, gnd, WIDE);
        // gain: one NPN (the input pair's collectors sit a diode above ground with an input at
        // ground, so one Vbe is all they can drive), PNP load, Miller capacitor
        int bb = node();
        resistor(s1, bb, BASE_OHMS);
        npnOrPnp(false, bb, x, gnd, WIDE);
        npnOrPnp(true, ref, x, vcc, LOAD_RATIO);
        circuit.add(new Capacitor(s1, x, compensation, 0));
        // pull-up: Darlington follower, current limit by a sense resistor and an NPN
        npnOrPnp(false, x, vcc, u1, 1);
        npnOrPnp(false, u1, vcc, u2, 4);
        resistor(u1, out, 30e3);
        resistor(u2, out, SENSE_OHMS);
        // (through a diode: an output forced above the rail must not push current back into the gain stage)
        int cl = node();
        npnOrPnp(false, x, x, cl, 1);
        npnOrPnp(false, u2, cl, out, 1);
        // pull-down: shares the gain transistor's base, limited the same way
        // (a Darlington: one transistor's base would take all the drive the input stage has)
        int e1 = node();
        npnOrPnp(false, s1, vcc, e1, 1);
        resistor(e1, gnd, 20e3);
        npnOrPnp(false, e1, out, ed, WIDE);
        int rest = node();
        npnOrPnp(true, ref, rest, vcc, 1);
        npnOrPnp(false, rest, rest, gnd, 1);
        npnOrPnp(false, rest, out, gnd, REST_SINK);
        resistor(ed, gnd, SENSE_OHMS);
        npnOrPnp(false, ed, s1, gnd, 1);
    }

    private Bjt npnOrPnp(boolean pnp, int base, int collector, int emitter, double area) {
        Bjt q = pnp ? new Bjt(base, collector, emitter, !flipped, IS * area, PNP_BETA, 1, PNP_EARLY)
            : new Bjt(base, collector, emitter, flipped, IS * area, NPN_BETA, 2, NPN_EARLY);
        dissipators.add(circuit.add(q));
        return q;
    }

    /** An NPN of {@code area} times the smallest one (a PNP on a flipped die). */
    Bjt npn(int base, int collector, int emitter, double area) {
        return npnOrPnp(false, base, collector, emitter, area);
    }

    /** A PNP of {@code area} times the smallest one (an NPN on a flipped die). */
    Bjt pnp(int base, int collector, int emitter, double area) {
        return npnOrPnp(true, base, collector, emitter, area);
    }

    /** A junction that clamps: 0.7 V at {@code amps}, from {@code anode} to {@code cathode} (turned round on a flipped die). */
    Diode clamp(int anode, int cathode, double amps) {
        double is = amps / (Math.exp(0.7 / Diode.VT) - 1);
        Diode d = circuit.add(flipped ? new Diode(cathode, anode, is, 1, 0) : new Diode(anode, cathode, is, 1, 0));
        dissipators.add(d);
        return d;
    }

    Resistor resistor(int a, int b, double ohms) {
        Resistor r = circuit.add(new Resistor(a, b, ohms));
        dissipators.add(r);
        return r;
    }

    void capacitor(int a, int b, double farads) {
        circuit.add(new Capacitor(a, b, farads, 0));
    }

    /** Counts {@code e}'s heat with the die's. */
    <T extends Element> T heats(T e) {
        dissipators.add(e);
        return e;
    }

    /** A new node on the die, leaking to the chip's ground so it is never left floating. */
    int node() {
        int n = circuit.addNode();
        circuit.add(new Resistor(n, gnd, LEAK_OHMS));
        circuit.keepAwake(n); // beside logic chips on a board: its millivolts matter
        return n;
    }

    /** Power the chip dissipates now: every transistor's and resistor's. */
    @Override
    public double dissipation() {
        if (transistors == null || transistors.length + others.length != dissipators.size()) {
            transistors = dissipators.stream().filter(e -> e instanceof Bjt).toArray(Bjt[]::new);
            others = dissipators.stream().filter(e -> !(e instanceof Bjt)).toArray(Element[]::new);
        }
        double w = 0;
        for (Bjt q : transistors) {
            w += Math.abs(q.power());
        }
        for (Element e : others) {
            w += Math.abs(e.power());
        }
        return w;
    }
}
