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
import io.github.bernasdzn.voltaic.solver.element.ControlledCurrentSource;
import io.github.bernasdzn.voltaic.solver.element.CurrentSource;
import io.github.bernasdzn.voltaic.solver.element.Diode;
import io.github.bernasdzn.voltaic.solver.element.IdealTransformer;
import io.github.bernasdzn.voltaic.solver.element.Mosfet;
import io.github.bernasdzn.voltaic.solver.element.Polyfuse;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.SaturableInductor;
import io.github.bernasdzn.voltaic.solver.element.Switch;
import io.github.bernasdzn.voltaic.solver.element.Thyristor;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import io.github.bernasdzn.voltaic.solver.rf.DiodeLaw;
import io.github.bernasdzn.voltaic.solver.rf.EnvQuartz;
import java.util.ArrayList;
import java.util.List;

/**
 * The everyday components of a board, each built of what it is made of: an electrolytic is
 * a capacitor with its foil's resistance and an oxide film that is a poor diode, a Darlington
 * two transistors and their resistors, an optocoupler an LED, a gap and a phototransistor.
 * Their ratings are their own physics (heat, breakdown), kept by the {@link PartModel}s below.
 */
final class Components {
    private Components() {}

    /** Rated voltage of an electrolytic capacitor. */
    static final double ELECTROLYTIC_VOLTS = 63;
    /** Series resistance times capacitance of an electrolytic, s: 0.2 ohm at 1000 uF. */
    private static final double ELECTROLYTIC_RC = 2e-4;
    /** Loss resistance of a ferrite bead peaks here; below, it is a small choke. */
    private static final double FERRITE_HZ = 100e6;
    /** A small mains transformer: 5 VA, its core saturating a little above 240 V at 50 Hz. */
    private static final double TRANSFORMER_HENRIES = 20, TRANSFORMER_KNEE = 1.3, TRANSFORMER_OHMS = 120;
    private static final double TRANSFORMER_COPPER_WATTS = 1.5;
    /** Motional capacitance and quality factor of a quartz crystal, and the capacitance of its electrodes. */
    private static final double QUARTZ_MOTIONAL_FARADS = 12e-15, QUARTZ_Q = 50_000, QUARTZ_SHUNT_FARADS = 5e-12;
    /** Saturation current of a power transistor's junctions: 0.65 V at an amp. */
    private static final double POWER_IS = 1e-11;
    /** What a part in a power package loses heat by, without a heatsink, W. */
    private static final double POWER_PACKAGE_WATTS = 8;
    /** A coin cell: volts, internal resistance fresh, ampere-hours. */
    static final double CELL_VOLTS = 3.0, CELL_OHMS = 12, CELL_AMP_HOURS = 0.225;
    /** Junction FET: drain current with the gate at the source, per volt of pinch-off. */
    private static final double JFET_IDSS_PER_VOLT = 5e-3;

    /** Whether this class builds parts of {@code kind}. */
    static boolean builds(BoardDesign.Kind kind) {
        return kind.ordinal() >= BoardDesign.Kind.ELECTROLYTIC.ordinal()
            && kind.ordinal() <= BoardDesign.Kind.COIN_CELL.ordinal();
    }

    /** Builds part {@code index}, of nodes {@code n} and value {@code v}; {@code ctl} is where its hand control stands. */
    static Element build(Board b, BoardDesign.Kind kind, int index, int[] n, double v, double ctl) {
        Circuit c = b.circuit();
        CarrierPlane plane = b.plane();
        return switch (kind) {
            case ELECTROLYTIC -> {
                if (n[0] == n[1]) {
                    yield null;
                }
                int film = c.addNode();
                Resistor esr = b.res(n[0], film, ELECTROLYTIC_RC / v);
                Capacitor cap = b.cap(film, n[1], v, -1);
                // the oxide blocks one way: backwards it is a diode with a soft knee, and past its
                // forming voltage (a fifth over the rating) it breaks down
                Diode oxide = c.add(new Diode(n[1], film, 1e-9, 3, 1.2 * ELECTROLYTIC_VOLTS));
                yield b.model(index, new Can(cap, esr, oxide, v));
            }
            case RESISTOR_NETWORK -> {
                Element first = null;
                for (int i = 1; i < n.length; i++) {
                    if (n[i] != n[0]) {
                        Element r = b.res(n[0], n[i], v);
                        first = first == null ? r : first;
                    }
                }
                yield first;
            }
            case FERRITE -> {
                if (n[0] == n[1]) {
                    yield null;
                }
                // a turn through ferrite: inductance below, the core's loss across it above
                int mid = c.addNode();
                Resistor wire = b.res(n[0], mid, 0.05 + v * 2e-4);
                b.ind(mid, n[1], v / (2 * Math.PI * FERRITE_HZ), -1);
                b.res(mid, n[1], v);
                yield wire;
            }
            case TRANSFORMER -> {
                int p = c.addNode(), s = c.addNode();
                Resistor primary = c.add(new Resistor(n[0], p, TRANSFORMER_OHMS));
                Resistor secondary = c.add(new Resistor(s, n[2], TRANSFORMER_OHMS / (v * v)));
                SaturableInductor core = c.add(new SaturableInductor(p, n[1], TRANSFORMER_HENRIES, TRANSFORMER_KNEE, 10, 0));
                c.add(new IdealTransformer(p, n[1], s, n[3], v));
                yield b.model(index, new Windings(primary, secondary, core));
            }
            case QUARTZ -> {
                if (n[0] == n[1] || plane == null) {
                    yield null;
                }
                b.cap(n[0], n[1], QUARTZ_SHUNT_FARADS, -1);
                // the motional arm exists on the carrier band alone: at baseband its femtofarads
                // pass nothing
                int[] pa = plane.of(n[0]), pb = plane.of(n[1]);
                EnvQuartz arm = c.add(new EnvQuartz(pa[1], pb[1], pa[2], pb[2], v, QUARTZ_MOTIONAL_FARADS, QUARTZ_Q, plane.band));
                plane.crystal(v, arm, pa, pb);
                plane.tank(pa);
                plane.tank(pb);
                plane.noise(pa);
                plane.noise(pb);
                yield null;
            }
            case SCHOTTKY -> n[0] == n[1] ? null : junction(b, n[0], n[1], SCHOTTKY_IS, SCHOTTKY_N, v);
            case BRIDGE -> {
                // + 0, ~ 1, ~ 2, - 3
                List<Element> four = List.of(silicon(b, n[1], n[0]), silicon(b, n[2], n[0]), silicon(b, n[3], n[1]),
                    silicon(b, n[3], n[2]));
                yield plane != null ? four.get(0) : b.model(index, new Power(four, POWER_PACKAGE_WATTS / 2, n[1], n[2], c)
                    .carrying(new Object[][] {{four.get(0), 1, 0}, {four.get(1), 2, 0}, {four.get(2), 3, 1}, {four.get(3), 3, 2}}));
            }
            case JFET -> {
                Mosfet channel = Mosfet.junction(n[0], n[1], n[2], false, v, JFET_IDSS_PER_VOLT * v);
                Element ch = plane != null ? b.sampled(channel.law(), 1, n[0], n[1], n[2]) : c.add(channel);
                junction(b, n[0], n[1], 1e-14, 1, 0);
                junction(b, n[0], n[2], 1e-14, 1, 0);
                yield ch;
            }
            case DARLINGTON -> {
                // TIP120: the pair, a resistor across each base-emitter junction, a diode back
                double each = Math.sqrt(v);
                int mid = c.addNode();
                int die = plane != null ? n[1] : c.addNode();
                Bjt driver = new Bjt(n[0], die, mid, false, POWER_IS / 10, each, 1, 100);
                Bjt output = new Bjt(mid, die, n[2], false, POWER_IS, each, 1, 100);
                if (plane != null) {
                    b.sampled(driver.law(), 1, n[0], n[1], mid);
                    Element out = b.sampled(output.law(), 1, mid, n[1], n[2]);
                    b.res(n[0], mid, 8e3);
                    b.res(mid, n[2], 120);
                    yield out;
                }
                c.add(driver);
                c.add(output);
                c.add(new Resistor(n[0], mid, 8e3));
                c.add(new Resistor(mid, n[2], 120));
                Element back = silicon(b, n[2], die);
                Element bond = c.add(new Resistor(n[1], die, BOND_OHMS));
                yield b.model(index, new Power(List.of(bond, output, driver, back), POWER_PACKAGE_WATTS, n[1], n[2], c)
                    .carrying(new Object[][] {{bond, 1, 2}}));
            }
            case IGBT -> {
                // a MOSFET feeding the base of a PNP whose collector is the emitter lead
                int base = c.addNode(), die = c.addNode();
                Element bond = c.add(new Resistor(n[1], die, BOND_OHMS));
                Mosfet gate = c.add(Mosfet.nChannel(n[0], base, n[2], v, 2));
                Bjt wide = c.add(new Bjt(base, n[2], die, true, POWER_IS, 4, 0.1, 200));
                c.add(new Resistor(die, base, 200));
                c.add(new Capacitor(n[0], n[2], 1e-9));
                yield b.model(index, new Power(List.of(bond, wide, gate), POWER_PACKAGE_WATTS, n[1], n[2], c)
                    .carrying(new Object[][] {{bond, 1, 2}}));
            }
            case SCR, TRIAC -> {
                boolean both = kind == BoardDesign.Kind.TRIAC;
                // the gate's junction, with the emitter short that sets the trigger current's floor
                int g = c.addNode();
                Resistor lead = c.add(new Resistor(n[0], g, 20));
                Element j = c.add(new Diode(g, n[2], 1e-13, 1.2, 0));
                if (both) {
                    c.add(new Diode(n[2], g, 1e-13, 1.2, 0));
                }
                c.add(new Resistor(g, n[2], both ? 1000 : 2000));
                Thyristor path = c.add(new Thyristor(n[1], n[2], both, v, v, 600, lead::current));
                yield b.model(index, new Power(List.of(path, j, lead), POWER_PACKAGE_WATTS, n[1], n[2], c)
                    .carrying(new Object[][] {{path, 1, 2}, {lead, 0, 2}}));
            }
            case TVS -> {
                if (n[0] == n[1]) {
                    yield null;
                }
                int mid = c.addNode();
                Element a = c.add(new Diode(mid, n[0], 1e-12, 1, v - 0.6)), z = c.add(new Diode(mid, n[1], 1e-12, 1, v - 0.6));
                yield b.model(index, new Power(List.of(a, z), 1.5, n[0], n[1], c));
            }
            case POLYFUSE -> {
                Polyfuse f = c.add(new Polyfuse(n[0], n[1], v));
                if (plane != null) {
                    plane.follow(n[0], n[1], f::resistance);
                }
                yield b.model(index, new Resettable(f));
            }
            case OPTOCOUPLER -> {
                // A K E C: an infrared LED, whose light makes base current in the transistor
                int bulk = c.addNode(), base = c.addNode();
                Diode led = c.add(new Diode(n[0], bulk, 1e-14, 1.6, 6));
                Resistor r = c.add(new Resistor(bulk, n[1], OPTO_BULK_OHMS));
                ControlledCurrentSource light = c.add(new ControlledCurrentSource(n[3], base, bulk, n[1],
                    v / 100 / (OPTO_BETA * OPTO_BULK_OHMS)));
                Bjt q = c.add(Bjt.smallSignal(base, n[3], n[2], false, OPTO_BETA));
                c.add(new Resistor(base, n[2], 5e6));
                yield b.model(index, new Coupler(q, led, r, light));
            }
            case PHOTOTRANSISTOR -> {
                int base = c.addNode();
                Bjt q = c.add(Bjt.smallSignal(base, n[0], n[1], false, 400));
                c.add(new Resistor(base, n[1], 10e6));
                PhotoBase p = new PhotoBase(q, c.add(new CurrentSource(n[0], base, 0)));
                b.lightSensors.add(p::setLux);
                yield b.model(index, p);
            }
            case RGB_LED -> {
                Segments s = new Segments(8);
                Element first = null;
                int[] anodes = {n[0], n[2], n[3]}, colours = {1, 3, 4};
                for (int i = 0; i < 3; i++) {
                    Element e = s.add(c, anodes[i], n[1], colours[i]);
                    first = first == null ? e : first;
                }
                yield b.model(index, s.on(first));
            }
            case SEVEN_SEGMENT -> {
                // leads e d CC c DP b a CC f g; the two CC leads are one piece of metal
                if (n[2] != n[7]) {
                    c.add(new Resistor(n[2], n[7], 0.05));
                }
                Segments s = new Segments(3);
                int[] order = {n[6], n[5], n[3], n[1], n[0], n[8], n[9], n[4]}; // a b c d e f g DP
                Element first = null;
                for (int a : order) {
                    Element e = s.add(c, a, n[2], (int) v);
                    first = first == null ? e : first;
                }
                yield b.model(index, s.on(first));
            }
            case SLIDE_SWITCH -> {
                b.farThrow[index] = b.sw(n[1], n[2], ctl >= 0.5, Switch.DEFAULT_ON_RESISTANCE, Switch.DEFAULT_OFF_RESISTANCE);
                yield b.sw(n[1], n[0], ctl < 0.5, Switch.DEFAULT_ON_RESISTANCE, Switch.DEFAULT_OFF_RESISTANCE);
            }
            case COIN_CELL -> {
                int inside = c.addNode();
                VoltageSource emf = c.add(new VoltageSource(n[1], inside, CELL_VOLTS));
                Resistor r = c.add(new Resistor(inside, n[0], CELL_OHMS));
                yield b.model(index, new Cell(emf, r));
            }
            default -> throw new IllegalStateException("no such component: " + kind);
        };
    }

    /** Schottky barrier: 0.35 V at 1 A, microamps of leakage. */
    private static final double SCHOTTKY_N = 1.05;
    private static final double SCHOTTKY_IS = 1 / (Math.exp(0.35 / (SCHOTTKY_N * Diode.VT)) - 1);
    /** The bond wire from a power part's lead to its die. */
    static final double BOND_OHMS = 5e-3;
    private static final double OPTO_BULK_OHMS = 2, OPTO_BETA = 400;

    private static Element junction(Board b, int anode, int cathode, double is, double n, double breakdown) {
        return b.plane() != null ? b.sampled(new DiodeLaw(is, n, 50, breakdown), 0, anode, cathode)
            : b.circuit().add(new Diode(anode, cathode, is, n, breakdown));
    }

    private static Element silicon(Board b, int anode, int cathode) {
        return junction(b, anode, cathode, 1 / (Math.exp(0.7 / Diode.VT) - 1), 1, 0);
    }

    // ---- how they wear, fail and show --------------------------------------------------

    /** An electrolytic: leakage through its oxide boils the electrolyte. It vents and fails open-ish, leaking. */
    static final class Can extends PartModel {
        private final Resistor esr;
        private final Diode oxide;

        Can(Element cap, Resistor esr, Diode oxide, double farads) {
            super(cap);
            this.esr = esr;
            this.oxide = oxide;
            ratedPower = Math.max(0.1, Math.min(3, 0.4 * Math.pow(farads / 1e-4, 0.4))); // a bigger can sheds more
            burnRatio = 1.5;
            wearSeconds = 3;
        }

        @Override
        double dissipation() {
            return esr.power() + Math.abs(oxide.power());
        }

        @Override
        void breakIt() {
            esr.setResistance(1e8);
        }
    }

    /** A power semiconductor: heats by what it drops, and fails short from {@code a} to {@code b}. */
    static final class Power extends PartModel {
        private final List<Element> parts;
        private final Resistor across;
        private Object[][] flows;

        Power(List<Element> parts, double watts, int a, int b, Circuit c) {
            super(parts.get(0));
            this.parts = parts;
            this.across = c.add(new Resistor(a, b, 1e10));
            ratedPower = watts;
            burnRatio = 1.5;
            wearSeconds = 4;
        }

        /** Tells the board's copper which elements carry the current between which leads: {element, from, to}. */
        Power carrying(Object[][] flows) {
            this.flows = flows;
            return this;
        }

        @Override
        Object[][] flows() {
            return flows;
        }

        @Override
        double dissipation() {
            double w = 0;
            for (Element e : parts) {
                w += Math.abs(e.power());
            }
            return w;
        }

        @Override
        void update(double dt) {
            showA = dissipation() / ratedPower;
        }

        @Override
        void breakIt() {
            across.setResistance(0.1);
        }
    }

    /** A transformer's windings: too much current (a saturated core, a shorted secondary) burns the primary open. */
    static final class Windings extends PartModel {
        private final Resistor primary;
        private final Resistor secondary;

        Windings(Resistor primary, Resistor secondary, SaturableInductor core) {
            super(primary);
            this.primary = primary;
            this.secondary = secondary;
            ratedPower = TRANSFORMER_COPPER_WATTS;
            burnRatio = 2.5;
            wearSeconds = 15;
        }

        @Override
        Object[][] flows() {
            return new Object[][] {{primary, 0, 1}, {secondary, 3, 2}};
        }

        @Override
        double dissipation() {
            return primary.power() + secondary.power();
        }

        @Override
        void breakIt() {
            primary.setResistance(1e9);
        }
    }

    /** A polyfuse shows 1 while it is tripped; only far more power than its polymer sheds burns it. */
    static final class Resettable extends PartModel {
        private final Polyfuse fuse;

        Resettable(Polyfuse fuse) {
            super(fuse);
            this.fuse = fuse;
            ratedPower = 6;
            burnRatio = 4;
            wearSeconds = 2;
            meanA = false;
        }

        @Override
        void update(double dt) {
            showA = fuse.tripped() ? 1 : 0;
        }

        @Override
        void breakIt() {
            fuse.breakOpen();
        }
    }

    /** An optocoupler: its LED burns open past 60 mA or so, its transistor past 150 mW. */
    static final class Coupler extends PartModel {
        private final Bjt q;
        private final Diode led;
        private final Resistor bulk;
        private final ControlledCurrentSource light;

        Coupler(Bjt q, Diode led, Resistor bulk, ControlledCurrentSource light) {
            super(q);
            this.q = q;
            this.led = led;
            this.bulk = bulk;
            this.light = light;
            ratedPower = 0.2;
            burnRatio = 1.5;
            wearSeconds = 1;
        }

        @Override
        double dissipation() {
            return Math.abs(q.power()) + Math.abs(led.power()) + bulk.power();
        }

        @Override
        void update(double dt) {
            showA = Math.max(0, led.current()) / 0.02;
        }

        @Override
        void breakIt() {
            light.setGain(0);
            bulk.setResistance(1e9);
        }
    }

    /** A phototransistor: light on half a square millimetre of base, times the transistor's gain. */
    static final class PhotoBase extends PartModel {
        private static final double AREA_MM2 = 0.5;
        private final CurrentSource light;

        PhotoBase(Bjt q, CurrentSource light) {
            super(q);
            this.light = light;
            ratedPower = 0.1;
            burnRatio = 2;
            wearSeconds = 1;
            meanA = false;
        }

        @Override
        Object[][] flows() {
            return new Object[][] {{main, 0, 1}};
        }

        void setLux(double lux) {
            light.setCurrent(Photo.AMPS_PER_LUX_MM2 * Math.max(0, lux) * AREA_MM2);
        }

        @Override
        void update(double dt) {
            showA = main.current() * 1e3;
        }

        @Override
        void breakIt() {
            light.setCurrent(0);
        }
    }

    /**
     * Several LEDs in one package. What they show goes out as one number: each LED's mean
     * brightness in {@code bits} bits, the first in the lowest, as an integer a float holds
     * exactly (24 bits).
     */
    static final class Segments {
        private final int bits;
        private final List<Diode> junctions = new ArrayList<>();
        private final List<Resistor> bulks = new ArrayList<>();
        private double drop;

        Segments(int bits) {
            this.bits = bits;
        }

        Element add(Circuit c, int anode, int cathode, int colour) {
            drop = PartModel.ledDrop(colour);
            double is = PartModel.LED_RATED / (Math.exp(drop / (2 * Diode.VT)) - 1);
            int mid = c.addNode();
            Diode j = c.add(new Diode(anode, mid, is, 2, 5));
            bulks.add(c.add(new Resistor(mid, cathode, 10)));
            junctions.add(j);
            return j;
        }

        PartModel on(Element main) {
            return new Lit(main, this);
        }
    }

    static final class Lit extends PartModel {
        private final Segments s;
        private final double[] sum;
        private double span;

        Lit(Element main, Segments s) {
            super(main);
            this.s = s;
            sum = new double[s.junctions.size()];
            ratedPower = s.drop * LED_RATED; // of each LED
            burnRatio = 2.5;
            wearSeconds = 0.4;
            meanA = false;
        }

        /** The hottest LED decides: they burn one at a time, and a display with one dead segment is a dead display. */
        @Override
        double dissipation() {
            double worst = 0;
            for (int i = 0; i < sum.length; i++) {
                worst = Math.max(worst, s.junctions.get(i).power() + s.bulks.get(i).power());
            }
            return worst;
        }

        @Override
        void update(double dt) {
            // a running mean over the last twentieth of a second: a multiplexed display's
            // segments flash too fast to see one by one
            span = Math.min(0.05, span + dt);
            double k = Math.min(1, dt / span);
            int top = (1 << s.bits) - 1;
            long packed = 0;
            for (int i = 0; i < sum.length; i++) {
                sum[i] += (Math.max(0, s.junctions.get(i).current()) / LED_RATED - sum[i]) * k;
                // the eye's response, near enough: half the current still looks three quarters as bright
                long level = Math.round(top * Math.sqrt(Math.min(1, sum[i])));
                packed |= (sum[i] < 0.01 ? 0 : Math.max(1, level)) << (i * s.bits);
            }
            showA = packed;
        }

        @Override
        void breakIt() {
            for (Resistor r : s.bulks) {
                r.setResistance(1e9);
            }
        }
    }

    /**
     * A lithium coin cell. It remembers the fraction of its charge used: the voltage holds
     * near 3 V until the last tenth, then sags as the resistance climbs, and it is dead
     * (failed: put a fresh one in) when its charge is gone.
     */
    static final class Cell extends PartModel {
        private final VoltageSource emf;
        private final Resistor inside;
        private double applied;

        Cell(VoltageSource emf, Resistor inside) {
            super(emf);
            this.emf = emf;
            this.inside = inside;
            meanA = false;
        }

        @Override
        void restore(boolean failed, double memory) {
            super.restore(failed, memory);
            if (!failed) {
                apply();
            }
            showA = 1 - this.memory;
        }

        private void apply() {
            applied = memory;
            double end = Math.max(0, (memory - 0.9) / 0.1);
            emf.setVoltage(CELL_VOLTS - 0.1 * memory - 0.9 * end * end);
            inside.setResistance(CELL_OHMS * (1 + memory + 20 * end * end));
        }

        @Override
        void update(double dt) {
            // charging it does nothing but warm it: a primary cell
            memory = Math.min(1, memory + Math.max(0, emf.current()) * dt / (3600 * CELL_AMP_HOURS));
            if (memory - applied > 0.005) {
                apply();
            }
            showA = 1 - memory;
        }

        @Override
        Object[][] flows() {
            return new Object[][] {{emf, 1, 0}};
        }

        @Override
        double dissipation() {
            return 0;
        }

        @Override
        boolean brokeItself() {
            if (memory >= 1) {
                breakIt();
                return true;
            }
            return false;
        }

        @Override
        void breakIt() {
            memory = 1;
            inside.setResistance(1e7);
        }
    }
}
