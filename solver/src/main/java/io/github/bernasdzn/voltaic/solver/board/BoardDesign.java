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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * A circuit board as drawn on the drafting table: parts and wires laid on a grid of
 * points, and pins: points that are terminals of the placed board, as many as the
 * design needs, each where it sits on the board.
 *
 * <p>Two-terminal parts and wires lie on the edge from a point to its neighbour in
 * one of four directions; the direction also sets polarity (a diode's anode is at
 * the first point). A transistor sits on a point with its gate, drain and source on
 * three neighbours, rotated by its direction.
 *
 * <p>Designs travel as a compact text ({@link #encode}/{@link #decode}) on items and
 * in packets.
 */
public final class BoardDesign {
    public static final int WIDTH = 16;
    public static final int HEIGHT = 16;
    /** Points along each side of a chip's sheet (see {@link #forChip}). */
    public static final int DIE = 32;
    /** Most pads a chip can have: as many as its biggest package has leads. */
    public static final int MAX_PADS = 28;
    /** Most pins a board can have: each is a terminal for a wire. */
    public static final int MAX_PINS = 32;
    /** Most copper layers a board can have. */
    public static final int MAX_LAYERS = 4;
    private static final String MAGIC = "VB2";
    private static final String MAGIC_V1 = "VB1";
    private static final String MAGIC_DIE = "VD1";

    public enum Kind {
        WIRE("W", 0, "", 0, 0, "traces", TWO), RESISTOR("R", 10_000, "\u03a9", 0.1, 1e9, "passive", TWO),
        CAPACITOR("C", 1e-6, "F", 1e-12, 1, "passive", TWO),
        INDUCTOR("L", 0.1, "H", 1e-6, 10, "passive", TWO),
        /** Value: breakdown voltage, 0 for an ordinary diode, else a Zener. */
        DIODE("D", 0, "V", 0, 1000, "semiconductor", TWO),
        /** Value: transconductance parameter beta, in A/V\u00b2. */
        NMOS("N", 1e-3, "A/V\u00b2", 1e-5, 10, "semiconductor", TRANSISTOR),
        PMOS("P", 1e-3, "A/V\u00b2", 1e-5, 10, "semiconductor", TRANSISTOR),
        /** A wire link that hops over the traces between its ends. Value: its span, 2 to 5 points. */
        JUMPER("J", 2, "", 2, 5, "traces", TWO),
        /** A plated hole joining every copper layer at its point (double-sided and multilayer boards). */
        VIA("X", 0, "", 0, 0, "traces", ONE),
        /**
         * A plated hole tied to a copper plane: it joins every signal layer at its point, as a
         * via does, and also the plane on its own layer (an inner layer of a 4-layer board
         * set as a plane). Holes without a tie pass through a plane in a clearance ring.
         */
        TIE("XT", 0, "", 0, 0, "traces", ONE),
        /** A toggle switch between its two points, thrown by hand on the placed board. Starts open. */
        SWITCH("S", 0, "", 0, 0, "control", TWO),
        /** A push button between its two points: closed only while it is held down. */
        BUTTON("B", 0, "", 0, 0, "control", TWO),
        /**
         * A potentiometer: a track of {@code value} ohms from its first point to its third,
         * two steps along its direction, with the wiper on the point between. Turned by hand.
         */
        POT("T", 10_000, "\u03a9", 10, 1e7, "control", THREE_IN_LINE),
        /** A light-emitting diode, anode first. Value: its colour, 1 red, 2 yellow, 3 green, 4 blue, 5 white. */
        LED("E", 1, "", 1, 5, "output", TWO),
        /** Bipolar transistors: base, collector, emitter where a MOSFET has gate, drain, source. Value: current gain. */
        NPN("Q", 100, "hFE", 10, 1000, "semiconductor", TRANSISTOR),
        PNP("K", 100, "hFE", 10, 1000, "semiconductor", TRANSISTOR),
        /**
         * A vertical (static induction) FET: gate, drain, source like a MOSFET, but with a
         * triode's unsaturated curves. Value: its amplification factor.
         */
        VFET("F", 10, "\u03bc", 1, 100, "semiconductor", TRANSISTOR),
        /** Vacuum tubes, heated through their last two leads (6.3 V). Value: amplification factor. */
        TRIODE("TR", 20, "\u03bc", 2, 100, "tubes", TUBE),
        PENTODE("PE", 11, "\u03bc", 2, 100, "tubes", PENTODE_LEADS),
        /** A gas-filled, grid-triggered tube that latches on. Value: its control ratio. */
        THYRATRON("TY", 20, "", 5, 200, "tubes", TUBE),
        /** A neon glow lamp. Value: the voltage it strikes at. */
        NEON("NE", 90, "V", 40, 300, "output", TWO),
        /** A cold-cathode voltage regulator tube, anode first. Value: the voltage it holds. */
        REGULATOR("VR", 150, "V", 50, 500, "tubes", TWO),
        /** A barretter: an iron-wire current regulator in hydrogen. Value: the current it holds. */
        BARRETTER("BA", 0.3, "A", 0.01, 3, "tubes", SPAN_TWO),
        /** A miniature incandescent bulb. Value: its rated voltage. */
        BULB("LB", 12, "V", 1, 250, "output", SPAN_TWO),
        /** A metal-oxide varistor. Value: its voltage at 1 mA. */
        VARISTOR("MV", 33, "V", 5, 1000, "protection", TWO),
        /** A glass cartridge fuse. Value: its rated current. */
        FUSE("FU", 1, "A", 0.05, 20, "protection", SPAN_TWO),
        /**
         * A relay: coil +, coil -, common, normally open, normally closed. Value: coil voltage.
         */
        RELAY("RL", 12, "V", 1.5, 250, "control", RELAY_LEADS),
        /** A two-pole relay: coil +, coil -, then common, normally open, normally closed of each pole. */
        RELAY_DPDT("R2", 12, "V", 1.5, 250, "control", RELAY_DPDT_LEADS),
        /** A reed contact closed while the placed board gets a redstone signal. */
        REDSTONE_RELAY("RS", 0, "", 0, 0, "control", TWO),
        /** A moving-coil voltmeter, 1 k\u03a9 per volt. Value: full-scale volts. */
        VOLTMETER("VM", 15, "V", 0.1, 1000, "output", SPAN_TWO),
        /** A moving-coil ammeter on a 75 mV shunt. Value: full-scale amps. */
        AMMETER("AM", 1, "A", 1e-4, 20, "output", SPAN_TWO),
        /**
         * A stepping digit indicator: a pulse on its step coil (+ to -) moves the wheel one
         * digit on, current through its reset coil (+ to RESET) sends it home to 0.
         * Leads +, -, RESET. Value: coil voltage.
         */
        DISPLAY("DM", 12, "V", 1.5, 250, "output", DISPLAY_LEADS),
        /** A self-interrupting electromagnetic buzzer; the value is its rated voltage. */
        BUZZER("BZ", 12, "V", 1.5, 250, "output", SPAN_TWO),
        /** Silkscreen text. No leads. */
        LABEL("LA", 0, "", 0, 0, "other", NONE),
        /**
         * An air-spaced variable capacitor, turned by hand on the placed board: from a
         * twentieth of its value to its value. Value: its largest capacitance.
         */
        VARCAP("VC", 500e-12, "F", 10e-12, 10e-9, "radio", SPAN_TWO),
        /**
         * A tuning coil (a variometer), turned by hand: from a twentieth of its value to its
         * value. Value: its largest inductance.
         */
        COIL("TC", 250e-6, "H", 1e-6, 0.1, "radio", SPAN_TWO),
        /**
         * Two coupled windings of equal inductance (a loose coupler, a tickler): primary
         * 1-2, secondary 3-4, dots on 1 and 3. The hand slides the coupling from 0.02 to
         * 0.9. Value: each winding's inductance.
         */
        COUPLER("CP", 250e-6, "H", 1e-6, 0.1, "radio", FOUR_SQUARE),
        /** A crystal detector: galena under a cat's whisker, a junction with a 0.15 V knee. Anode first. */
        CRYSTAL("XD", 0, "", 0, 0, "radio", SPAN_TWO),
        /** Telephone headphones: a coil and a diaphragm. Value: their resistance. */
        HEADPHONES("HP", 2000, "\u03a9", 50, 10000, "radio", SPAN_TWO),
        /**
         * A loudspeaker, heard by everyone nearby: a voice coil on a paper cone. Value: its
         * impedance.
         */
        SPEAKER("SP", 8, "\u03a9", 2, 2000, "output", SPAN_TWO),
        /**
         * A thermocouple ammeter: a heater wire carrying the current warms a thermocouple
         * that drives the needle, so it reads radio frequency as truly as direct current.
         * Value: full-scale amps.
         */
        RF_AMMETER("RA", 1, "A", 0.01, 20, "radio", SPAN_TWO),
        /**
         * A telegraph key: a sprung lever closed while it is held down, or while the placed
         * board gets a redstone signal (a keying relay across its contacts).
         */
        KEY("KY", 0, "", 0, 0, "control", SPAN_TWO),
        /** A spark gap between two brass balls. Value: the voltage it sparks over at. */
        SPARK_GAP("SG", 3000, "V", 100, 50000, "radio", SPAN_TWO),
        /**
         * A coherer: metal filings in a glass tube (leads 1-2) that cling together and
         * conduct once radio-frequency voltage across them sparks between the grains, until
         * the tapper, whose coil is on leads 3-4, knocks them loose. Value: the voltage the
         * tapper coil is wound for.
         */
        COHERER("CH", 6, "V", 1.5, 48, "radio", FOUR_SQUARE),
        /**
         * A CMOS 4-bit shift register chip in a 14-lead DIP, built of transistors (see
         * LogicIc): on each rising CLK edge it shifts SER into Q1 and every bit up one, or
         * with LOAD high takes P1..P4; CLR high clears it. Q4 is the serial out, for the
         * next chip's SER. Runs on 3 to 15 V between VCC and GND.
         */
        SHIFT_REGISTER("SR", 0, "", 0, 0, "registers", DIP14),
        /** A CMOS dual D flip-flop in a 14-lead DIP: two rising-edge flip-flops with Q, Q-bar and clear. */
        DUAL_FLIP_FLOP("FF", 0, "", 0, 0, "registers", DIP14),
        /**
         * A CMOS 4-bit register with load enable in a 14-lead DIP: on each rising CLK edge,
         * while EN is high, Q1..Q4 take D1..D4; with EN low they hold. CLR high clears it.
         */
        REGISTER("RG", 0, "", 0, 0, "registers", DIP14),
        /** A CMOS 4-bit binary adder in a 16-lead DIP: S = A + B + CIN, carry out of the top bit at COUT. */
        ADDER("AD", 0, "", 0, 0, "decoders", DIP16),
        /** A CMOS quad 2-to-1 multiplexer in a 16-lead DIP: each Y follows its B while SEL is high, else its A. */
        MUX("MX", 0, "", 0, 0, "decoders", DIP16),
        /**
         * A 16-word by 8-bit programmable read-only memory in a 16-lead DIP: an address
         * decoder and a matrix of transistors, one where each programmed 1 bit is. D0..D7
         * show the word at address A0..A3. Its text is the program: 16 bytes in hex, address
         * 0 first ("3A01FF..."), missing bytes 00.
         */
        PROM("PR", 0, "", 0, 0, "decoders", DIP16),
        /** A glass-bead NTC thermistor. Value: its resistance at 25 \u00b0C. */
        THERMISTOR("TH", 10_000, "\u03a9", 100, 1e6, "sensors", TWO),
        /** A cadmium-sulphide photocell (LDR). Value: its resistance at 10 lux. */
        PHOTOCELL("LD", 20_000, "\u03a9", 1_000, 1e6, "sensors", TWO),
        /** A silicon PIN photodiode (also a small solar cell), anode first. Value: its active area. */
        PHOTODIODE("PD", 7.5, "mm\u00b2", 1, 10_000, "sensors", TWO),
        /** A carbon microphone: a capsule whose carbon granules change resistance with sound pressure. Value: its resistance at rest. */
        MICROPHONE("MI", 100, "\u03a9", 20, 2000, "sensors", SPAN_TWO),
        /** A search coil: a wire coil whose inductance rises near iron. Value: its inductance in free air. */
        SEARCH_COIL("SC", 0.01, "H", 1e-4, 1, "sensors", SPAN_TWO),
        /**
         * A dual operational amplifier in an 8-lead DIP, built of bipolar transistors (see
         * LinearIc). Not a logic chip: it runs on 3 to 32 V and has its own part model.
         */
        OPAMP("OA", 0, "", 0, 0, "analog", DIP8),

        // ---- everyday board components (see Components) ---------------------------------------

        /**
         * An aluminium electrolytic capacitor, + first, rated {@link Components#ELECTROLYTIC_VOLTS}: an
         * oxide film grown on foil, so it blocks one way only. Backwards or over its rating it leaks,
         * heats and vents. Value: its capacitance.
         */
        ELECTROLYTIC("EL", 100e-6, "F", 1e-7, 10, "passive", TWO, "+ -"),
        /** Eight equal resistors in one package with one end of each joined at COM. Value: each resistor. */
        RESISTOR_NETWORK("RN", 1_000, "\u03a9", 10, 1e6, "passive", inLine(9), "COM 1 2 3 4 5 6 7 8"),
        /** A ferrite bead: a lossy choke that turns radio frequency on a trace into heat. Value: its impedance at 100 MHz. */
        FERRITE("FB", 600, "\u03a9", 10, 5_000, "passive", TWO),
        /**
         * A small iron-cored transformer (5 VA): primary P1-P2, secondary S1-S2, dots on P1 and
         * S1. Value: its turns ratio, primary over secondary (10 makes 12 V of 120 V).
         */
        TRANSFORMER("XF", 10, ":1", 0.01, 100, "passive", new int[][] {{0, 0}, {0, 2}, {3, 0}, {3, 2}}, "P1 P2 S1 S2"),
        /** A quartz crystal in a can, for radio-frequency oscillators and filters. Value: its series resonance. */
        QUARTZ("QZ", 1e6, "Hz", 20e3, 30e6, "radio", SPAN_TWO),
        /** A Schottky diode, anode first: a 0.3 V knee and no stored charge, but it leaks. Value: the reverse voltage it stands. */
        SCHOTTKY("SK", 40, "V", 15, 200, "semiconductor", TWO, "A K"),
        /** Four silicon diodes in one block: AC on the two ~ leads, DC out at + and -. */
        BRIDGE("BR", 0, "", 0, 0, "semiconductor", new int[][] {{0, 0}, {2, 0}, {0, 2}, {2, 2}}, "+ ~ ~ -"),
        /**
         * An N-channel junction FET: on with its gate at its source, pinched off by a gate a few
         * volts below it. Value: its pinch-off voltage.
         */
        JFET("JF", 2, "V", 0.5, 10, "semiconductor", TRANSISTOR, "G D S"),
        /** An NPN power Darlington: two transistors in one, so a milliamp switches amps. Value: its current gain. */
        DARLINGTON("DQ", 2_000, "hFE", 200, 20_000, "semiconductor", TRANSISTOR, "B C E"),
        /** An insulated-gate bipolar transistor: a MOSFET's gate driving a bipolar's collector. Value: its gate threshold. */
        IGBT("IG", 5, "V", 2, 8, "semiconductor", TRANSISTOR, "G C E"),
        /** A silicon controlled rectifier: latches on from a gate pulse until its current stops. Value: the gate current that fires it. */
        SCR("CR", 5e-3, "A", 1e-4, 0.1, "semiconductor", TRANSISTOR, "G A K"),
        /** A triac: a silicon controlled rectifier for both directions. Value: the gate current that fires it. */
        TRIAC("TA", 10e-3, "A", 1e-3, 0.1, "semiconductor", TRANSISTOR, "G MT2 MT1"),
        /** A transient-voltage suppressor, both ways: an avalanche junction pair that clamps spikes. Value: its breakdown voltage. */
        TVS("TV", 15, "V", 5, 400, "protection", TWO),
        /** A resettable fuse: a polymer that swells and all but opens when it gets hot, and heals as it cools. Value: the current it holds. */
        POLYFUSE("PF", 0.5, "A", 0.02, 10, "protection", TWO),
        /** An optocoupler: an LED facing a phototransistor across an insulating gap, in a 4-lead DIP. Value: its current transfer ratio. */
        OPTOCOUPLER("OC", 100, "%", 20, 600, "semiconductor", DIP4, "A K E C"),
        /** An NPN phototransistor with no base lead, collector first. */
        PHOTOTRANSISTOR("PT", 0, "", 0, 0, "sensors", TWO, "C E"),
        /** Red, green and blue LEDs in one lens on a common cathode K. */
        RGB_LED("LC", 0, "", 0, 0, "output", inLine(4), "R K G B"),
        /** A one-digit LED display, common cathode: segments a to g and the decimal point. Value: its colour, as an LED's. */
        SEVEN_SEGMENT("SS", 1, "", 1, 5, "output", rows(10, 5), "e d CC c DP b a CC f g"),
        /** A slide switch: COM meets lead 1 or lead 2, worked by hand on the placed board. */
        SLIDE_SWITCH("SL", 0, "", 0, 0, "control", THREE_IN_LINE, "1 COM 2"),
        /** A 3 V lithium coin cell in a holder, + first: 225 mAh, and then it is empty. */
        COIN_CELL("BC", 0, "", 0, 0, "other", new int[][] {{0, 0}, {3, 0}}, "+ -"),

        // ---- analog chips (see AnalogDies) -----------------------------------------------------

        /** The timer everybody knows: two comparators on a divider, a latch, an output and a discharge switch. */
        TIMER("U555", "VT555", "analog", DIP8, "GND TRIG OUT /RST CTRL THR DIS VCC"),
        /** Two timers in one package. */
        DUAL_TIMER("U556", "VT556", "analog", DIP14,
            "1DIS 1THR 1CTRL 1/RST 1OUT 1TRIG GND 2TRIG 2OUT 2/RST 2CTRL 2THR 2DIS VCC"),
        /** The classic general-purpose op-amp, for split supplies, with offset-null leads. */
        OPAMP_SINGLE("U741", "VT741", "analog", DIP8, "NUL1 IN- IN+ V- NUL2 OUT V+ NC"),
        /** Four single-supply op-amps. */
        OPAMP_QUAD("U324", "VT324", "analog", DIP14,
            "1OUT 1IN- 1IN+ VCC 2IN+ 2IN- 2OUT 3OUT 3IN- 3IN+ GND 4IN+ 4IN- 4OUT"),
        /** Two fast op-amps with junction-FET inputs that draw next to no current. */
        OPAMP_JFET("U072", "VT072", "analog", DIP8, "1OUT 1IN- 1IN+ V- 2IN+ 2IN- 2OUT V+"),
        /** Two comparators whose outputs only pull down. */
        COMPARATOR_DUAL("U393", "VT393", "analog", DIP8, "1OUT 1IN- 1IN+ GND 2IN+ 2IN- 2OUT VCC"),
        /** Four comparators whose outputs only pull down. */
        COMPARATOR_QUAD("U339", "VT339", "analog", DIP14,
            "2OUT 1OUT VCC 1IN- 1IN+ 2IN- 2IN+ 3IN- 3IN+ 4IN- 4IN+ GND 4OUT 3OUT"),
        /** A half-watt audio amplifier: gain 20, or 200 with a capacitor across its two GAIN leads. */
        AUDIO_AMP("U386", "VT386", "analog", DIP8, "GAIN1 IN- IN+ GND OUT VS BYP GAIN2"),
        /** A thermometer: 10 mV per degree Celsius. */
        TEMP_SENSOR("U35", "VT35", "sensors", THREE_IN_LINE, "VS OUT GND"),
        /** A ten-step level meter: ten comparators on a divider, each sinking a steady LED current. */
        BAR_DRIVER("U3914", "VT3914", "analog", DIP18,
            "L1 V- V+ RLO SIG RHI REF ADJ MODE L10 L9 L8 L7 L6 L5 L4 L3 L2"),
        /** Four analog switches, each closed while its control is high. */
        ANALOG_SWITCH("U14066", "VT14066", "analog", DIP14, "1A 1B 2B 2A 2C 3C GND 3A 3B 4B 4A 4C 1C VCC"),
        /** An eight-way analog selector switch: COM meets the Y lead that C, B, A number. */
        ANALOG_MUX("U14051", "VT14051", "analog", DIP16, "Y4 Y6 COM Y7 Y5 INH VEE GND C B A Y3 Y0 Y1 Y2 VCC"),

        // ---- supplies and drivers (see PowerDies) ----------------------------------------------

        /** Fixed regulators in a three-lead power package. */
        REGULATOR_5V("U7805", "VT7805", "power", THREE_IN_LINE, "IN GND OUT"),
        REGULATOR_12V("U7812", "VT7812", "power", THREE_IN_LINE, "IN GND OUT"),
        /** A -5 V regulator for the negative side of a split supply. */
        REGULATOR_NEG5V("U7905", "VT7905", "power", THREE_IN_LINE, "GND IN OUT"),
        /** An adjustable regulator: it holds OUT 1.25 V above ADJ. */
        REGULATOR_ADJ("U317", "VT317", "power", THREE_IN_LINE, "ADJ OUT IN"),
        /** A 3.3 V regulator that needs little more than a volt above its output. */
        REGULATOR_3V3("U1117", "VT1117", "power", THREE_IN_LINE, "GND OUT IN"),
        /** An adjustable shunt reference: it conducts from K to A once REF passes 2.5 V. */
        SHUNT_REFERENCE("U431", "VT431", "power", THREE_IN_LINE, "REF A K"),
        /** Seven Darlington switches with clamp diodes to COM, for relays, lamps and steppers. */
        DARLINGTON_ARRAY("U2003", "VT2003", "power", DIP16, "1B 2B 3B 4B 5B 6B 7B GND COM 7C 6C 5C 4C 3C 2C 1C"),
        /** Four half-bridges with clamp diodes: two motors both ways, on a supply of their own (VCC2). */
        MOTOR_DRIVER("U293", "VT293", "power", DIP16,
            "EN12 1A 1Y GND GND 2Y 2A VCC2 EN34 3A 3Y GND GND 4Y 4A VCC1"),

        // ---- logic chips (see LogicDies) -------------------------------------------------------

        QUAD_NAND("U4000", "VT4000", "logic", DIP14, "1A 1B 1Y 2A 2B 2Y GND 3Y 3A 3B 4Y 4A 4B VCC"),
        QUAD_NOR("U4002", "VT4002", "logic", DIP14, "1Y 1A 1B 2Y 2A 2B GND 3A 3B 3Y 4A 4B 4Y VCC"),
        HEX_INVERTER("U4004", "VT4004", "logic", DIP14, "1A 1Y 2A 2Y 3A 3Y GND 4Y 4A 5Y 5A 6Y 6A VCC"),
        QUAD_AND("U4008", "VT4008", "logic", DIP14, "1A 1B 1Y 2A 2B 2Y GND 3Y 3A 3B 4Y 4A 4B VCC"),
        TRIPLE_NAND3("U4010", "VT4010", "logic", DIP14, "1A 1B 2A 2B 2C 2Y GND 3Y 3A 3B 3C 1Y 1C VCC"),
        /** Six inverters with Schmitt-trigger inputs: slow or noisy edges come out clean. */
        HEX_SCHMITT("U4014", "VT4014", "logic", DIP14, "1A 1Y 2A 2Y 3A 3Y GND 4Y 4A 5Y 5A 6Y 6A VCC"),
        DUAL_NAND4("U4020", "VT4020", "logic", DIP14, "1A 1B NC 1C 1D 1Y GND 2Y 2A 2B NC 2C 2D VCC"),
        QUAD_OR("U4032", "VT4032", "logic", DIP14, "1A 1B 1Y 2A 2B 2Y GND 3Y 3A 3B 4Y 4A 4B VCC"),
        QUAD_XOR("U4086", "VT4086", "logic", DIP14, "1A 1B 1Y 2A 2B 2Y GND 3Y 3A 3B 4Y 4A 4B VCC"),
        QUAD_SCHMITT_NAND("U4132", "VT4132", "logic", DIP14, "1A 1B 1Y 2A 2B 2Y GND 3Y 3A 3B 4Y 4A 4B VCC"),
        /** Four buffers, each letting go of its output while its /OE is high. */
        QUAD_BUFFER("U4125", "VT4125", "logic", DIP14, "1/OE 1A 1Y 2/OE 2A 2Y GND 3Y 3A 3/OE 4Y 4A 4/OE VCC"),
        /** Eight bus buffers in two halves of four. */
        OCTAL_BUFFER("U4244", "VT4244", "logic", DIP20,
            "1/OE 1A1 2Y4 1A2 2Y3 1A3 2Y2 1A4 2Y1 GND 2A1 1Y4 2A2 1Y3 2A3 1Y2 2A4 1Y1 2/OE VCC"),
        /** Eight two-way bus buffers: A drives B while DIR is high, B drives A while it is low. */
        BUS_TRANSCEIVER("U4245", "VT4245", "logic", DIP20,
            "DIR A1 A2 A3 A4 A5 A6 A7 A8 GND B8 B7 B6 B5 B4 B3 B2 B1 /OE VCC"),
        /** A 3-to-8 line decoder: the /Y lead that C, B, A number goes low while G1 is high and both /G2 are low. */
        DECODER_3TO8("U4138", "VT4138", "decoders", DIP16, "A B C /G2A /G2B G1 /Y7 GND /Y6 /Y5 /Y4 /Y3 /Y2 /Y1 /Y0 VCC"),
        DUAL_DECODER_2TO4("U4139", "VT4139", "decoders", DIP16,
            "1/G 1A 1B 1/Y0 1/Y1 1/Y2 1/Y3 GND 2/Y3 2/Y2 2/Y1 2/Y0 2B 2A 2/G VCC"),
        /** An 8-to-1 selector: Y follows the D lead that C, B, A number, /W its inverse. */
        SELECTOR_8TO1("U4151", "VT4151", "decoders", DIP16, "D3 D2 D1 D0 Y /W /G GND C B A D7 D6 D5 D4 VCC"),
        /** An 8-to-3 priority encoder: the number (inverted) of the highest input pulled low. */
        PRIORITY_ENCODER("U4148", "VT4148", "decoders", DIP16, "/4 /5 /6 /7 /EI /A2 /A1 GND /A0 /0 /1 /2 /3 /GS /EO VCC"),
        /** A 4-bit magnitude comparator, chained through its IN leads. */
        MAGNITUDE_COMPARATOR("U4085", "VT4085", "decoders", DIP16,
            "B3 IN< IN= IN> OUT> OUT= OUT< GND B0 A0 B1 A1 A2 B2 A3 VCC"),
        /** A BCD to seven-segment latch and driver for common-cathode displays: DCBA in, a to g out. */
        SEGMENT_DRIVER("U14511", "VT14511", "decoders", DIP16, "B C /LT /BL LE D A GND e d c b a g f VCC"),
        /** An 8-bit shift register with an output latch: clock bits in at SER, show them all at once with RCLK. */
        SHIFT_REGISTER_8("U4595", "VT4595", "registers", DIP16, "QB QC QD QE QF QG QH GND QH' /CLR SRCLK RCLK /OE SER QA VCC"),
        /** An 8-bit shift register that loads A to H side by side and clocks them out at QH. */
        PARALLEL_LOAD_REGISTER("U4165", "VT4165", "registers", DIP16, "/LD CLK E F G H /QH GND QH SER A B C D INH VCC"),
        /** An 8-bit shift register with every bit on a lead; A AND B is the serial input. */
        SERIAL_IN_REGISTER("U4164", "VT4164", "registers", DIP14, "A B QA QB QC QD GND CLK /CLR QE QF QG QH VCC"),
        /** Eight transparent latches with outputs that can let go. */
        OCTAL_LATCH("U4373", "VT4373", "registers", DIP20,
            "/OE Q1 D1 D2 Q2 Q3 D3 D4 Q4 GND LE Q5 D5 D6 Q6 Q7 D7 D8 Q8 VCC"),
        /** Eight D flip-flops on one clock with outputs that can let go. */
        OCTAL_FLIP_FLOP("U4374", "VT4374", "registers", DIP20,
            "/OE Q1 D1 D2 Q2 Q3 D3 D4 Q4 GND CLK Q5 D5 D6 Q6 Q7 D7 D8 Q8 VCC"),
        /** Two J-K flip-flops: set, clear, hold or toggle on each rising clock. */
        DUAL_JK("U14027", "VT14027", "registers", DIP16, "Q1 /Q1 CLK1 RST1 K1 J1 SET1 GND SET2 J2 K2 RST2 CLK2 /Q2 Q2 VCC"),
        /** A 4-bit binary counter that loads, clears and chains. */
        COUNTER_4BIT("U4161", "VT4161", "counters", DIP16, "/CLR CLK A B C D ENP GND /LOAD ENT QD QC QB QA RCO VCC"),
        /** A decade counter: divide by two (CKA to QA) and by five (CKB to QB..QD); QA to CKB counts BCD. */
        DECADE_COUNTER("U4090", "VT4090", "counters", DIP14, "CKB R01 R02 NC VCC R91 R92 QC QB GND QD QA NC CKA"),
        /** A decade counter with ten outputs, high one after another. */
        JOHNSON_COUNTER("U14017", "VT14017", "counters", DIP16, "Q5 Q1 Q0 Q2 Q6 Q7 Q3 GND Q8 Q4 Q9 CO /CE CLK RST VCC"),
        /** A 12-stage binary ripple counter. */
        RIPPLE_COUNTER("U14040", "VT14040", "counters", DIP16, "Q12 Q6 Q5 Q7 Q4 Q3 Q2 GND Q1 CLK RST Q9 Q8 Q10 Q11 VCC"),
        /** A 14-stage binary ripple counter with its own oscillator: a resistor and a capacitor make it a slow clock. */
        OSCILLATOR_COUNTER("U14060", "VT14060", "counters", DIP16,
            "Q12 Q13 Q14 Q6 Q5 Q7 Q4 GND CTC RTC RS RST Q9 Q8 Q10 VCC"),

        // ---- a computer's chips (see BigChips) -----------------------------------------------------

        /** An 8-bit processor that runs the 65C02's instructions, one bus cycle a clock. */
        PROCESSOR("U6502", "VT65C02", "computer", rows(32, 6),
            "A0 A1 A2 A3 A4 A5 A6 A7 A8 A9 A10 A11 A12 A13 A14 GND"
                + " A15 D0 D1 D2 D3 D4 D5 D6 D7 R/W PHI2 SYNC /IRQ /NMI /RES VCC"),
        /** 32 kilobytes of static memory: what is written stays while there is power. */
        RAM("U62256", "VT62256", "computer", rows(28, 6),
            "A14 A12 A7 A6 A5 A4 A3 A2 A1 A0 D0 D1 D2 GND D3 D4 D5 D6 D7 /CE A10 /OE A11 A9 A8 A13 /WE VCC"),
        /** 32 kilobytes of program memory under a quartz window. Its text names the program burnt into it. */
        EPROM("U27256", "VT27256", "computer", rows(28, 6),
            "VPP A12 A7 A6 A5 A4 A3 A2 A1 A0 D0 D1 D2 GND D3 D4 D5 D6 D7 /CE A10 /OE A11 A9 A8 A13 A14 VCC"),
        /** A clock whose speed one resistor from SET to ground sets: 200 megahertz-ohms over the resistance. */
        CLOCK("U1799", "VT1799", "computer", inLine(4), "VCC GND SET OUT"),
        /** A serial port: bytes in and out over one wire each way, at 25 megahertz-ohms over the resistance from SET to ground. */
        SERIAL_PORT("U6850", "VT6850", "computer", DIP18, "D0 D1 D2 D3 D4 D5 D6 D7 GND A0 R/W /CS PHI2 /RES SET RX TX VCC"),
        /**
         * A whole small computer on one chip: a processor, 2048 words of program, 128 of memory, clocks, eleven pins, a tone. Its
         * text is its program (see {@link ChipProgram}).
         */
        MICROCONTROLLER("U430", "VT430", "computer", DIP14, "P1 P2 P3 P4 P5 P6 GND P7 P8 P9 P10 P11 SPK VCC"),

        // ---- a player's own chips (see ChipDesign) --------------------------------------------------

        /** A chip of the player's own in the smallest package its pads fit. Its text is what is etched on it, packed. */
        CUSTOM_8("CC8", "CUSTOM", "custom", DIP8, null),
        CUSTOM_14("CC14", "CUSTOM", "custom", DIP14, null),
        CUSTOM_20("CC20", "CUSTOM", "custom", DIP20, null),
        CUSTOM_28("CC28", "CUSTOM", "custom", rows(28, 6), null),

        // ---- cells, which are only drawn on a chip's sheet (see Cells). The chip's own rails feed them. ---------

        CELL_NOT("GI", IN_OUT, "A Y"),
        /** An inverter and a wide one after it: for a pad with a load on it. */
        CELL_BUFFER("GB", IN_OUT, "A Y"),
        /** An inverter whose thresholds lie apart: slow and noisy edges come out clean. */
        CELL_SCHMITT("GS", IN_OUT, "A Y"),
        CELL_NAND("GN", TWO_IN, "A B Y"),
        CELL_NOR("GR", TWO_IN, "A B Y"),
        CELL_AND("GA", TWO_IN, "A B Y"),
        CELL_OR("GO", TWO_IN, "A B Y"),
        CELL_XOR("GX", TWO_IN, "A B Y"),
        CELL_NAND3("GN3", THREE_IN, "A B C Y"),
        CELL_NOR3("GR3", THREE_IN, "A B C Y"),
        /** Y follows B while S is high, else A. */
        CELL_MUX("GM", THREE_IN, "A B S Y"),
        /** Y follows A while EN is high, and is let go while it is low. */
        CELL_TRISTATE("GT", GATED, "A EN Y"),
        /** Two transistors side by side that join A and B while EN is high, either way. */
        CELL_SWITCH("GW", GATED, "A EN B"),
        /** Q follows D while EN is high, and holds while it is low. */
        CELL_LATCH("GL", new int[][] {{0, 0}, {0, 2}, {3, 0}, {3, 2}}, "D EN Q /Q"),
        /** Q takes D as CLK rises; CLR high clears it. */
        CELL_FLIP_FLOP("GF", new int[][] {{0, 0}, {0, 1}, {0, 2}, {3, 0}, {3, 2}}, "D CLK CLR Q /Q"),
        /** One bit of an adder: A, B and the carry from below, their sum and the carry to the next. */
        CELL_ADDER("GD", new int[][] {{0, 0}, {0, 1}, {0, 2}, {3, 0}, {3, 2}}, "A B CIN SUM COUT");

        public final String code;
        public final double defaultValue;
        /** Unit of the value, for display. */
        public final String unit;
        public final double minValue;
        public final double maxValue;
        /** Category in the drafting table's part list (lang key voltaic.drafting.category.&lt;category&gt;). */
        public final String category;
        /**
         * Where each lead sits, as {along, across} steps from the part's point, turned by its
         * direction (along is the direction, across is a quarter turn clockwise from it).
         */
        private final int[][] footprint;

        /** What is printed on a chip's package, or null. */
        private final String marking;
        /** Lead names in terminal order, or null for the older kinds {@link #leadNames} lists itself. */
        private final String[] leads;

        /** A cell of a chip. */
        Kind(String code, int[][] footprint, String leads) {
            this(code, 0, "", 0, 0, "cells", footprint, null, leads);
        }

        /** A chip: what is printed on it, its package and its leads' names in terminal order. */
        Kind(String code, String marking, String category, int[][] footprint, String leads) {
            this(code, 0, "", 0, 0, category, footprint, marking, leads);
        }

        Kind(String code, double defaultValue, String unit, double minValue, double maxValue, String category,
             int[][] footprint) {
            this(code, defaultValue, unit, minValue, maxValue, category, footprint, null, null);
        }

        Kind(String code, double defaultValue, String unit, double minValue, double maxValue, String category,
             int[][] footprint, String leads) {
            this(code, defaultValue, unit, minValue, maxValue, category, footprint, null, leads);
        }

        Kind(String code, double defaultValue, String unit, double minValue, double maxValue, String category,
             int[][] footprint, String marking, String leads) {
            this.marking = marking;
            this.leads = leads == null ? null : leads.split(" ");
            if (this.leads != null && this.leads.length != footprint.length) {
                throw new IllegalArgumentException(code + " has " + footprint.length + " leads, not " + this.leads.length);
            }
            this.code = code;
            this.defaultValue = defaultValue;
            this.unit = unit;
            this.minValue = minValue;
            this.maxValue = maxValue;
            this.category = category;
            this.footprint = footprint;
        }

        /** Lang key of the part's name. */
        public String displayName() {
            return "voltaic.drafting.tool." + name().toLowerCase(Locale.ROOT);
        }

        /** Whether the part has a value to set. */
        public boolean hasValue() {
            return maxValue > 0 && this != JUMPER;
        }

        /** Whether the part carries text (a label's words, a PROM's or a microcontroller's program). */
        public boolean hasText() {
            return this == LABEL || this == PROM || this == EPROM || this == MICROCONTROLLER || isCustom();
        }

        /** Whether it is a chip that a player drew. */
        public boolean isCustom() {
            return category.equals("custom");
        }

        /** Whether it is a cell, which there is only on a chip. */
        public boolean isCell() {
            return category.equals("cells");
        }

        /**
         * Whether it can be etched on a chip: what is made of silicon, oxide and metal alone, and draws little. No coils, no
         * lamps, nothing that moves; nor a whole computer's chip, which fills a die by itself.
         */
        public boolean isOnDie() {
            return switch (this) {
                case WIRE, VIA, LABEL, RESISTOR, CAPACITOR, DIODE, SCHOTTKY, NMOS, PMOS, NPN, PNP, JFET, SHUNT_REFERENCE -> true;
                case AUDIO_AMP, BAR_DRIVER -> false;
                default -> switch (category) {
                    case "cells", "custom", "logic", "decoders", "registers", "counters", "analog" -> true;
                    default -> false;
                };
            };
        }

        /** {@link #clampValue} for a part etched on a chip, where there is no room for much. */
        public double clampOnDie(double v) {
            double c = clampValue(v);
            return switch (this) {
                case RESISTOR -> Math.max(10, Math.min(10e6, c));
                case CAPACITOR -> Math.max(1e-12, Math.min(DIE_FARADS, c));
                case DIODE -> Math.min(30, c);
                case NMOS, PMOS -> Math.min(0.05, c);
                default -> c;
            };
        }

        /** The largest capacitor a die has room for. */
        public static final double DIE_FARADS = 10e-9;

        /** The longest text it may carry. */
        public int maxText() {
            return this == MICROCONTROLLER ? ChipProgram.MAX_PACKED : isCustom() ? ChipDesign.MAX_PACKED : Part.MAX_TEXT;
        }

        /** What is printed on a chip's package. */
        public String marking() {
            if (marking != null) {
                return marking;
            }
            return switch (this) {
                case SHIFT_REGISTER -> "VT4194";
                case DUAL_FLIP_FLOP -> "VT4074";
                case REGISTER -> "VT4173";
                case ADDER -> "VT4283";
                case MUX -> "VT4157";
                case PROM -> "VT7416";
                case OPAMP -> "VT358";
                default -> code;
            };
        }

        /** Whether a hand works it on the placed board (a switch, button or potentiometer). */
        public boolean isControl() {
            return this == SWITCH || this == BUTTON || this == POT || this == KEY || this == SLIDE_SWITCH
                || isContinuousControl();
        }

        /** Whether the hand sets it anywhere from 0 to 1 (a potentiometer, a tuning knob) rather than on or off. */
        public boolean isContinuousControl() {
            return this == POT || this == VARCAP || this == COIL || this == COUPLER;
        }

        /** Whether it is closed only while held (a push button, a telegraph key). */
        public boolean isMomentary() {
            return this == BUTTON || this == KEY;
        }

        /** Whether this part only works at radio frequency: a board with one runs a carrier band. */
        public boolean isRadio() {
            return this == VARCAP || this == COIL || this == COUPLER || this == CRYSTAL || this == RF_AMMETER
                || this == SPARK_GAP || this == COHERER || this == QUARTZ;
        }

        /**
         * Whether the part is copper on one layer (a trace). Everything else goes through
         * the board, so its leads touch every layer at their points.
         */
        public boolean isTrace() {
            return this == WIRE;
        }

        /** Whether the part belongs to one copper layer: a trace, or a tie to the plane on its layer. */
        public boolean isLayered() {
            return this == WIRE || this == TIE;
        }

        /** Whether the part is a plated hole of its own (a via or a plane tie). */
        public boolean isHole() {
            return this == VIA || this == TIE;
        }


        /** Clamps a value into this kind's range (a Zener below 1 V is an ordinary diode). */
        public double clampValue(double v) {
            if (this == DIODE && v < 1) {
                return 0;
            }
            double c = Math.max(minValue, Math.min(maxValue, v));
            return this == LED || this == SEVEN_SEGMENT ? Math.round(c) : c;
        }

        /** Three leads round a body point: gate (base), drain (collector), source (emitter). */
        public boolean isTransistor() {
            return footprint == TRANSISTOR;
        }

        /** Whether the part senses the world around the board (see {@link Surroundings}). */
        public boolean isSensor() {
            return this == THERMISTOR || this == PHOTOCELL || this == PHOTODIODE || this == MICROPHONE
                || this == SEARCH_COIL || this == PHOTOTRANSISTOR || this == TEMP_SENSOR;
        }

        /** Whether the light on the board matters to the part. */
        public boolean sensesLight() {
            return this == PHOTOCELL || this == PHOTODIODE || this == PHOTOTRANSISTOR;
        }

        /** Whether the air's temperature round the board matters to the part. */
        public boolean sensesTemperature() {
            return this == THERMISTOR || this == TEMP_SENSOR;
        }

        /** Whether the part is a voltage regulator chip: it shows how hot it runs. */
        public boolean isRegulator() {
            return this == REGULATOR_5V || this == REGULATOR_12V || this == REGULATOR_NEG5V || this == REGULATOR_ADJ
                || this == REGULATOR_3V3;
        }

        /**
         * Whether what the part shows is several LEDs' brightness packed into one number (see
         * {@link Components.Lit}): eight bits each of red, green and blue, or three bits a segment.
         */
        public boolean showsPacked() {
            return this == RGB_LED || this == SEVEN_SEGMENT;
        }

        /** Whether the part is a logic chip (a die of CMOS gates that switches rail to rail). */
        public boolean isChip() {
            return switch (category) {
                case "logic", "decoders", "registers", "counters", "computer", "custom", "cells" -> true;
                default -> false;
            };
        }

        /** Whether the part is an integrated circuit of any sort: something with a type number on its package. */
        public boolean isIntegrated() {
            return marking != null || isChip() && !isCell() || this == OPAMP;
        }

        /** Whether the part's point is its body rather than one of its leads. */
        public boolean hasBody() {
            for (int[] f : footprint) {
                if (f[0] == 0 && f[1] == 0) {
                    return false;
                }
            }
            return true;
        }

        /** Number of leads. */
        public int leads() {
            return footprint.length;
        }

        /** Names of the leads, in terminal order, for display. */
        public String[] leadNames() {
            if (leads != null) {
                return leads.clone();
            }
            return switch (this) {
                case NMOS, PMOS, VFET -> new String[] {"G", "D", "S"};
                case NPN, PNP -> new String[] {"B", "C", "E"};
                case TRIODE, THYRATRON -> new String[] {"A", "G", "K", "H", "H"};
                case PENTODE -> new String[] {"A", "G2", "G1", "K", "H", "H"};
                case RELAY -> new String[] {"+", "-", "COM", "NO", "NC"};
                case RELAY_DPDT -> new String[] {"+", "-", "COM", "NO", "NC", "COM", "NO", "NC"};
                case DISPLAY -> new String[] {"+", "-", "RST"};
                case DIODE, LED, REGULATOR -> new String[] {"A", "K"};
                case POT -> new String[] {"1", "W", "2"};
                case CRYSTAL -> new String[] {"A", "K"};
                case COUPLER -> new String[] {"1", "2", "3", "4"};
                case COHERER -> new String[] {"1", "2", "T+", "T-"};
                case SHIFT_REGISTER -> new String[] {"SER", "P1", "P2", "P3", "P4", "LOAD", "GND", "CLK", "CLR", "Q4",
                    "Q3", "Q2", "Q1", "VCC"};
                case DUAL_FLIP_FLOP -> new String[] {"CLR1", "D1", "CLK1", "NC", "Q1", "/Q1", "GND", "/Q2", "Q2", "NC",
                    "CLK2", "D2", "CLR2", "VCC"};
                case REGISTER -> new String[] {"NC", "D1", "D2", "D3", "D4", "EN", "GND", "CLK", "CLR", "Q4", "Q3", "Q2",
                    "Q1", "VCC"};
                case ADDER -> new String[] {"A1", "B1", "A2", "B2", "A3", "B3", "A4", "GND", "B4", "CIN", "S1", "S2", "S3",
                    "S4", "COUT", "VCC"};
                case MUX -> new String[] {"SEL", "A1", "B1", "Y1", "A2", "B2", "Y2", "GND", "Y3", "B3", "A3", "Y4", "B4",
                    "A4", "NC", "VCC"};
                case OPAMP -> new String[] {"1OUT", "1IN-", "1IN+", "GND", "2IN+", "2IN-", "2OUT", "VCC"};
                case PROM -> new String[] {"A0", "A1", "A2", "A3", "D0", "D1", "D2", "GND", "D3", "D4", "D5", "D6", "D7",
                    "NC", "NC", "VCC"};
                default -> footprint.length == 2 ? new String[] {"1", "2"} : new String[footprint.length];
            };
        }

        public static Kind of(String code) {
            for (Kind k : values()) {
                if (k.code.equals(code)) {
                    return k;
                }
            }
            throw new IllegalArgumentException("unknown part " + code);
        }
    }

    // footprints, as {along, across} steps (see Kind#footprint)
    private static final int[][] NONE = {};
    private static final int[][] ONE = {{0, 0}};
    private static final int[][] TWO = {{0, 0}, {1, 0}};
    private static final int[][] SPAN_TWO = {{0, 0}, {2, 0}};
    private static final int[][] THREE_IN_LINE = {{0, 0}, {1, 0}, {2, 0}};
    /** Gate, drain, source: left, up and down of the body when the direction is right. */
    private static final int[][] TRANSISTOR = {{-1, 0}, {0, -1}, {0, 1}};
    /** Anode above, grid left, cathode below, heater right and right-below. */
    private static final int[][] TUBE = {{0, -1}, {-1, 0}, {0, 1}, {1, 0}, {1, 1}};
    /** As {@link #TUBE}, with the screen grid right of the anode. */
    private static final int[][] PENTODE_LEADS = {{0, -1}, {1, -1}, {-1, 0}, {0, 1}, {1, 0}, {1, 1}};
    /** Coil down the left, the contacts down the right: NC, COM, NO from the top. */
    private static final int[][] RELAY_LEADS = {{-1, -1}, {-1, 1}, {1, 0}, {1, 1}, {1, -1}};
    private static final int[][] RELAY_DPDT_LEADS = {{-1, -1}, {-1, 1}, {1, 0}, {1, 1}, {1, -1}, {2, 0}, {2, 1}, {2, -1}};
    /** +, -, RESET down the left; the window is at the body. */
    /** Four leads at the corners of a 2 x 1 block: 1, 2 along the top, 3, 4 below them. */
    private static final int[][] FOUR_SQUARE = {{0, 0}, {2, 0}, {0, 1}, {2, 1}};
    private static final int[][] DISPLAY_LEADS = {{-1, -1}, {-1, 1}, {-1, 0}};
    /**
     * A 14-lead dual in-line package, its rows three points apart: leads 1-7 along the far
     * row from the part's point, 8-14 back along the near row, so lead 14 is at the point
     * and the notch end is the first column.
     */
    private static final int[][] DIP14 = rows(14, 3);
    private static final int[][] DIP16 = rows(16, 3);
    private static final int[][] DIP8 = rows(8, 3);
    private static final int[][] DIP4 = rows(4, 3);
    private static final int[][] DIP18 = rows(18, 3);
    private static final int[][] DIP20 = rows(20, 3);

    // cells: inputs down the left, outputs down the right
    private static final int[][] IN_OUT = {{0, 0}, {2, 0}};
    private static final int[][] TWO_IN = {{0, 0}, {0, 2}, {2, 1}};
    private static final int[][] THREE_IN = {{0, 0}, {0, 1}, {0, 2}, {2, 1}};
    /** What goes through it left and right, what lets it through below. */
    private static final int[][] GATED = {{0, 0}, {1, 1}, {2, 0}};

    /** Two rows of leads {@code apart} points apart, numbered as a dual in-line package is. */
    private static int[][] rows(int leads, int apart) {
        int half = leads / 2;
        int[][] f = new int[leads][];
        for (int i = 0; i < half; i++) {
            f[i] = new int[] {i, apart};
            f[half + i] = new int[] {half - 1 - i, 0};
        }
        return f;
    }

    /** One row of leads, a point apart. */
    private static int[][] inLine(int leads) {
        int[][] f = new int[leads][];
        for (int i = 0; i < leads; i++) {
            f[i] = new int[] {i, 0};
        }
        return f;
    }

    public enum PinKind {
        VCC("V"), GND("G"), IN("I"), OUT("O"),
        /**
         * An aerial post: where the lead-in from an aerial in the world lands. It carries no
         * baseband current to the grid; the aerial itself is a circuit element between it
         * and the earth post (or the board's ground).
         */
        AERIAL("A"),
        /** An earth post: where the wire to an earth stake (or a counterpoise) lands. */
        EARTH("E");

        public final String code;

        PinKind(String code) {
            this.code = code;
        }

        static PinKind of(String code) {
            for (PinKind k : values()) {
                if (k.code.equals(code)) {
                    return k;
                }
            }
            throw new IllegalArgumentException("unknown pin " + code);
        }
    }

    /** Unit steps for directions 0..3: right, down, left, up. */
    public static final int[] DX = {1, 0, -1, 0};
    public static final int[] DY = {0, 1, 0, -1};

    /**
     * A part. Its leads sit by its kind's footprint around (x, y), turned by {@code dir}:
     * for a two-terminal part, terminal 0 is at (x, y) and terminal 1 one step (two for the
     * longer parts) in direction {@code dir}; for a transistor, (x, y) is its body and its
     * gate, drain and source are the neighbours at directions dir+2, dir+3 and dir+1 (left,
     * up and down when dir is 0). A potentiometer's ends are at (x, y) and two steps along
     * {@code dir}, its wiper one step along. {@code text} is a label's words, else empty.
     */
    public record Part(Kind kind, int x, int y, int dir, double value, int layer, String text) {
        /** Longest text a part holds (a PROM's 16 bytes in hex). */
        public static final int MAX_TEXT = 32;

        public Part {
            if (dir < 0 || dir > 3) {
                throw new IllegalArgumentException("direction " + dir);
            }
            if (layer < 0 || layer >= MAX_LAYERS || layer > 0 && !kind.isLayered()) {
                throw new IllegalArgumentException("layer " + layer);
            }
            text = kind.hasText() ? cleanText(text, kind.maxText()) : "";
        }

        /** A part on layer 0 (the only layer of a single-sided board). */
        public Part(Kind kind, int x, int y, int dir, double value) {
            this(kind, x, y, dir, value, 0, "");
        }

        public Part(Kind kind, int x, int y, int dir, double value, int layer) {
            this(kind, x, y, dir, value, layer, "");
        }

        /** Names of its leads, in terminal order: its kind's, or for a player's own chip those of its pads (null: none there). */
        public String[] leadNames() {
            if (kind.isCustom()) {
                ChipDesign chip = ChipDesign.of(text);
                return chip != null && chip.kind() == kind ? chip.leadNames() : new String[kind.leads()];
            }
            return kind.leadNames();
        }

        /** What is printed on its package: its kind's marking, or the name a player gave a chip. */
        public String marking() {
            ChipDesign chip = kind.isCustom() ? ChipDesign.of(text) : null;
            return chip == null || chip.name().isBlank() ? kind.marking() : chip.name();
        }

        /** The same part with another value. */
        public Part withValue(double v) {
            return new Part(kind, x, y, dir, v, layer, text);
        }

        /** The same part turned a quarter clockwise about its point. */
        public Part turned() {
            return new Part(kind, x, y, (dir + 1) & 3, value, layer, text);
        }

        /** The same label with other words. */
        public Part withText(String t) {
            return new Part(kind, x, y, dir, value, layer, t);
        }

        /** Grid point {@code along} steps in its direction and {@code across} a quarter turn clockwise from it. */
        public int[] point(int along, int across) {
            int r = (dir + 1) & 3;
            return new int[] {x + along * DX[dir] + across * DX[r], y + along * DY[dir] + across * DY[r]};
        }

        /** Grid points of its terminals, in the order its kind lists its leads. */
        public int[][] terminals() {
            if (kind == Kind.JUMPER) {
                int span = (int) Math.round(kind.clampValue(value));
                return new int[][] {{x, y}, {x + DX[dir] * span, y + DY[dir] * span}};
            }
            int[][] f = kind.footprint;
            int[][] out = new int[f.length][];
            for (int i = 0; i < f.length; i++) {
                out[i] = point(f[i][0], f[i][1]);
            }
            return out;
        }
    }

    /** A PROM's 16 words from its part text: pairs of hex digits from address 0. Anything unreadable reads as 0. */
    public static int[] promWords(String text) {
        int[] words = new int[16];
        String t = text == null ? "" : text.replaceAll("[^0-9A-Fa-f]", "");
        for (int w = 0; w < 16 && 2 * w + 1 < t.length(); w++) {
            words[w] = Integer.parseInt(t.substring(2 * w, 2 * w + 2), 16);
        }
        return words;
    }

    /** Text as a label may hold it: printable, without the design format's separators, at most {@link Part#MAX_TEXT} long. */
    public static String cleanText(String t) {
        return cleanText(t, Part.MAX_TEXT);
    }

    private static String cleanText(String t, int most) {
        StringBuilder sb = new StringBuilder();
        for (char c : (t == null ? "" : t).toCharArray()) {
            if (c >= 0x20 && c != ',' && c != ';' && c != '|' && c != 0x7f && sb.length() < most) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * A pin: a terminal on the placed board at point (x, y), where wires attach.
     * {@code index} numbers the pins of each kind from 1, for their labels ("IN 2").
     * {@code name} is what the player called it ("CLK", "SEND"), or empty.
     */
    public record Pin(PinKind kind, int index, int x, int y, double volts, String name) {
        /** Longest pin name. */
        public static final int MAX_NAME = 12;

        public Pin {
            name = cleanText(name);
            if (name.length() > MAX_NAME) {
                name = name.substring(0, MAX_NAME);
            }
            name = name.strip();
        }

        public Pin(PinKind kind, int index, int x, int y, double volts) {
            this(kind, index, x, y, volts, "");
        }

        /** A pin on the board's own supply voltage (for a VCC pin). */
        public Pin(PinKind kind, int index, int x, int y) {
            this(kind, index, x, y, 0, "");
        }

        /** Its label: the kind, and its number when it has one ("IN 2"). */
        public String label() {
            return index > 0 ? kind.name() + " " + index : kind.name();
        }

        /** Its name if it has one, with its label: "CLK (IN 1)"; else just the label. */
        public String title() {
            return name.isEmpty() ? label() : name + " (" + label() + ")";
        }

        /**
         * This VCC pin with a supply of its own of {@code v} volts (a valve heater's 6.3 V
         * beside the board's B+), or 0 to put it back on the board's supply voltage.
         */
        public Pin withVolts(double v) {
            return new Pin(kind, index, x, y, v, name);
        }

        /** The same pin under another name (empty for none). */
        public Pin withName(String n) {
            return new Pin(kind, index, x, y, volts, n);
        }
    }

    private final List<Part> parts = new ArrayList<>();
    private final List<Pin> pins = new ArrayList<>();
    private double supplyVoltage = 12;
    private int layers = 1;
    private boolean die;
    /** Inner layers poured as solid copper planes, one bit per layer (bits 1 and 2 of a 4-layer board). */
    private int planes;
    private String name = "";

    /** An empty sheet for a chip: finer than a board's, two layers of metal over the silicon, on 5 V. */
    public static BoardDesign forChip() {
        BoardDesign d = new BoardDesign();
        d.die = true;
        d.layers = 2;
        d.supplyVoltage = LogicIc.RATED_SUPPLY;
        return d;
    }

    /** Whether this is what is etched on a chip, not a board. */
    public boolean isDie() {
        return die;
    }

    /** Whether a design's text is a chip's. */
    public static boolean isDie(String text) {
        return text.startsWith(MAGIC_DIE);
    }

    /** Points along each side. */
    public int size() {
        return die ? DIE : WIDTH;
    }

    /** Whether a part of this kind can be on it. */
    public boolean takes(Kind kind) {
        return die ? kind.isOnDie() : !kind.isCell();
    }

    /** The nearest value to {@code v} that a part of this kind can have on it. */
    public double clampValue(Kind kind, double v) {
        return die ? kind.clampOnDie(v) : kind.clampValue(v);
    }

    /** What a part of this kind starts with on it. */
    public double defaultValue(Kind kind) {
        return die && kind == Kind.CAPACITOR ? 1e-9 : clampValue(kind, kind.defaultValue);
    }

    /** Whether the point (x, y) is on it. */
    public boolean holds(int x, int y) {
        return x >= 0 && y >= 0 && x < size() && y < size();
    }

    /** Whether every terminal of a part lands on it. */
    public boolean holds(Part p) {
        for (int[] t : p.terminals()) {
            if (!holds(t[0], t[1])) {
                return false;
            }
        }
        return holds(p.x(), p.y());
    }

    public List<Part> parts() {
        return Collections.unmodifiableList(parts);
    }

    public List<Pin> pins() {
        return Collections.unmodifiableList(pins);
    }

    public void addPart(Part p) {
        parts.add(p);
    }

    public boolean removePart(Part p) {
        return parts.remove(p);
    }

    /** Puts {@code p} in place of part {@code index}, keeping the parts' order (and so their indices). */
    public void setPart(int index, Part p) {
        parts.set(index, p);
    }

    /**
     * Adds a pin, replacing any pin at its point. A pin numbered 0 takes the lowest
     * number its kind hasn't used. Returns the pin as added, or null when the board
     * already has {@link #MAX_PINS} pins.
     */
    public Pin addPin(Pin p) {
        int px = p.x(), py = p.y();
        pins.removeIf((q) -> q.x() == px && q.y() == py);
        if (pins.size() >= maxPins()) {
            return null;
        }
        if (p.index() <= 0) {
            int n = 1;
            while (pinNumbered(p.kind(), n)) {
                n++;
            }
            p = new Pin(p.kind(), n, p.x(), p.y(), p.volts(), p.name());
        }
        pins.add(p);
        return p;
    }

    /** Most pins it can have. */
    public int maxPins() {
        return die ? MAX_PADS : MAX_PINS;
    }

    private boolean pinNumbered(PinKind kind, int n) {
        for (Pin q : pins) {
            if (q.kind() == kind && q.index() == n) {
                return true;
            }
        }
        return false;
    }

    /** Names pin {@code p} (empty clears it), keeping its place, number and point. Returns the renamed pin, or null. */
    public Pin renamePin(Pin p, String name) {
        int i = pins.indexOf(p);
        if (i < 0) {
            return null;
        }
        Pin q = p.withName(name);
        pins.set(i, q);
        return q;
    }

    public boolean removePin(Pin p) {
        return pins.remove(p);
    }

    /**
     * Moves a pin to another free point, keeping its place in the pin list (and so the
     * terminal post a placed board's wire is on) and its number. Returns whether it moved.
     */
    public boolean movePin(Pin p, int x, int y) {
        int i = pins.indexOf(p);
        Pin there = pinAt(x, y);
        if (i < 0 || !holds(x, y) || (there != null && !there.equals(p))) {
            return false;
        }
        pins.set(i, new Pin(p.kind(), p.index(), x, y, p.volts(), p.name()));
        return true;
    }

    /** The supply voltage the board is designed for: every VCC pin's but those with a voltage of their own. */
    public double supplyVoltage() {
        return supplyVoltage;
    }

    /** The voltage the design expects on pin {@code p}: its own supply for a VCC pin, else 0. */
    public double supplyOf(Pin p) {
        if (p.kind() != PinKind.VCC) {
            return 0;
        }
        return p.volts() > 0 ? p.volts() : supplyVoltage;
    }

    /** The highest voltage the design expects on any pin. */
    public double highestSupply() {
        double v = supplyVoltage;
        for (Pin p : pins) {
            v = Math.max(v, supplyOf(p));
        }
        return v;
    }

    /** Gives VCC pin {@code p} a supply of its own ({@code v} volts; 0 puts it back on the board's). */
    public boolean setPinVolts(Pin p, double v) {
        int i = pins.indexOf(p);
        if (i < 0 || p.kind() != PinKind.VCC || !(v >= 0) || v > 1000) {
            return false;
        }
        pins.set(i, p.withVolts(v == supplyVoltage ? 0 : v));
        return true;
    }

    public void setSupplyVoltage(double v) {
        this.supplyVoltage = v;
    }

    /** Copper layers: 1 (single-sided), 2 (double-sided) or 4 (multilayer). */
    public int layers() {
        return layers;
    }

    public void setLayers(int layers) {
        if (layers != 1 && layers != 2 && layers != MAX_LAYERS || die && layers != 2) {
            throw new IllegalArgumentException("layers " + layers);
        }
        this.layers = layers;
        if (layers != MAX_LAYERS) {
            planes = 0;
        }
    }

    private int maxLayers() {
        return die ? layers : MAX_LAYERS;
    }

    /** Whether {@code layer} is an inner layer poured as a copper plane (4-layer boards only). */
    public boolean isPlane(int layer) {
        return layer >= 0 && layer < 32 && (planes >> layer & 1) != 0;
    }

    /** The plane layers, one bit per layer. */
    public int planeMask() {
        return planes;
    }

    /** Whether {@code layer} can be poured as a plane: an inner layer of a 4-layer board. */
    public boolean canBePlane(int layer) {
        return layers == MAX_LAYERS && layer > 0 && layer < layers - 1;
    }

    /**
     * Pours an inner layer as a plane, or makes it a signal layer again. Refused (false)
     * for an outer layer, for a plane over traces still drawn on that layer, and for a
     * signal layer with plane ties still on it.
     */
    public boolean setPlane(int layer, boolean plane) {
        if (!canBePlane(layer)) {
            return !plane;
        }
        for (Part p : parts) {
            if (p.layer() == layer && (plane ? p.kind() == Kind.WIRE : p.kind() == Kind.TIE)) {
                return false;
            }
        }
        planes = plane ? planes | 1 << layer : planes & ~(1 << layer);
        return true;
    }

    /** Whether a design with this many layers has room for every part (no part on a layer it would drop). */
    public boolean fitsLayers(int count) {
        for (Part p : parts) {
            if (p.layer() >= count) {
                return false;
            }
        }
        return true;
    }

    public String name() {
        return name;
    }

    public void setName(String name) {
        this.name = name.replace("|", "").replace(";", "");
    }

    /**
     * Whether another drawing asks for the same work: the same parts, traces and pins in the same
     * places. Names, labels, colours, programs and values may differ; they cost nothing.
     */
    public boolean sameLayout(BoardDesign other) {
        return die == other.die && layers == other.layers && planes == other.planes && layout().equals(other.layout());
    }

    private Set<String> layout() {
        Set<String> out = new HashSet<>();
        for (Part p : parts) {
            if (p.kind() != Kind.LABEL) {
                // (what is etched on a chip of one's own is no program that anyone could put into another)
                out.add(p.kind().code + p.layer() + Arrays.deepToString(p.terminals()) + (p.kind().isCustom() ? p.text() : ""));
            }
        }
        for (Pin p : pins) {
            out.add("pin " + p.kind() + " " + p.x() + " " + p.y());
        }
        return out;
    }

    public static boolean inBounds(int x, int y) {
        return x >= 0 && y >= 0 && x < WIDTH && y < HEIGHT;
    }

    /** Whether every terminal of a part lands on the board. */
    public static boolean fits(Part p) {
        for (int[] t : p.terminals()) {
            if (!inBounds(t[0], t[1])) {
                return false;
            }
        }
        return inBounds(p.x(), p.y());
    }

    /** Pin at a point, or null. */
    public Pin pinAt(int x, int y) {
        for (Pin p : pins) {
            if (p.x() == x && p.y() == y) {
                return p;
            }
        }
        return null;
    }

    /** Whether any part senses the board's surroundings (see {@link Surroundings}). */
    public boolean hasSensors() {
        for (Part p : parts) {
            if (p.kind().isSensor()) {
                return true;
            }
        }
        return false;
    }

    /** Whether the board has a microphone, which hears {@link Board#hearSound}. */
    public boolean hasMicrophone() {
        return partCount(Kind.MICROPHONE) > 0;
    }

    /** Whether any part is of a kind that {@code test} picks. */
    public boolean has(java.util.function.Predicate<Kind> test) {
        for (Part p : parts) {
            if (test.test(p.kind())) {
                return true;
            }
        }
        return false;
    }

    public int partCount(Kind kind) {
        int n = 0;
        for (Part p : parts) {
            if (p.kind() == kind) {
                n++;
            }
        }
        return n;
    }

    private static final String PREFIXES = "pnum kMG";
    private static final double[] SCALES = {1e-12, 1e-9, 1e-6, 1e-3, 1, 1e3, 1e6, 1e9};

    /**
     * Reads a value with an optional SI prefix, as engineers write them: "4.7k", "100n",
     * "2u2" (2.2 micro), "1M". Unit letters after the prefix are ignored. Returns NaN if
     * it can't be read.
     */
    public static double parseValue(String text) {
        String t = text.trim().replace("\u00b5", "u").replace(" ", "");
        int i = 0;
        while (i < t.length() && (Character.isDigit(t.charAt(i)) || t.charAt(i) == '.')) {
            i++;
        }
        if (i == 0) {
            return Double.NaN;
        }
        String number = t.substring(0, i);
        double scale = 1;
        if (i < t.length()) {
            int p = PREFIXES.indexOf(t.charAt(i));
            if (p >= 0 && t.charAt(i) != ' ') {
                scale = SCALES[p];
                // "4k7" style: digits after the prefix are the decimals
                int j = i + 1;
                while (j < t.length() && Character.isDigit(t.charAt(j))) {
                    j++;
                }
                if (j > i + 1 && !number.contains(".")) {
                    number = number + "." + t.substring(i + 1, j);
                }
            }
        }
        try {
            return Double.parseDouble(number) * scale;
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    /** Formats a value with an SI prefix and three significant figures: 4700 -> "4.7k". */
    public static String formatValue(double v) {
        if (v == 0) {
            return "0";
        }
        double a = Math.abs(v);
        int p = 4;
        while (p > 0 && a < SCALES[p] * 0.9995) {
            p--;
        }
        while (p < SCALES.length - 1 && a >= SCALES[p + 1] * 0.9995) {
            p++;
        }
        String n = String.format(Locale.ROOT, "%.3g", v / SCALES[p]);
        if (n.contains(".")) {
            n = n.replaceAll("0+$", "").replaceAll("\\.$", "");
        }
        return n + (p == 4 ? "" : String.valueOf(PREFIXES.charAt(p)));
    }

    public BoardDesign copy() {
        return decode(encode());
    }

    public String encode() {
        StringBuilder sb = new StringBuilder(die ? MAGIC_DIE : MAGIC).append('|')
            .append(String.format(Locale.ROOT, "%s", supplyVoltage)).append('|').append(name).append('|')
            .append(layers).append(planes != 0 ? "/" + planes : "").append('|');
        for (int i = 0; i < parts.size(); i++) {
            Part p = parts.get(i);
            if (i > 0) {
                sb.append(';');
            }
            if (die && p.kind() == Kind.WIRE) {
                // a run of traces, one after another as they were laid: how many of them
                int run = 1;
                while (i + run < parts.size() && parts.get(i + run).equals(new Part(Kind.WIRE, p.x() + run * DX[p.dir()], p.y() + run * DY[p.dir()],
                    p.dir(), p.value(), p.layer()))) {
                    run++;
                }
                sb.append("W,").append(p.x()).append(',').append(p.y()).append(',').append(p.dir()).append(',').append(run);
                if (p.layer() != 0) {
                    sb.append(',').append(p.layer());
                }
                i += run - 1;
                continue;
            }
            sb.append(p.kind().code).append(',').append(p.x()).append(',').append(p.y()).append(',')
                .append(p.dir()).append(',').append(String.format(Locale.ROOT, "%s", p.value()));
            if (p.layer() != 0 || !p.text().isEmpty()) {
                sb.append(',').append(p.layer());
            }
            if (!p.text().isEmpty()) {
                sb.append(',').append(p.text());
            }
        }
        sb.append('|');
        for (int i = 0; i < pins.size(); i++) {
            Pin p = pins.get(i);
            if (i > 0) {
                sb.append(';');
            }
            sb.append(p.kind().code).append(',').append(p.index()).append(',').append(p.x()).append(',').append(p.y());
            if (p.volts() > 0 || !p.name().isEmpty()) {
                sb.append(',').append(String.format(Locale.ROOT, "%s", p.volts()));
            }
            if (!p.name().isEmpty()) {
                sb.append(',').append(p.name());
            }
        }
        return sb.toString();
    }

    /** Reads {@link #encode}'s text. Throws IllegalArgumentException on anything malformed. */
    public static BoardDesign decode(String text) {
        String[] f = text.split("\\|", -1);
        if (f.length == 5 && f[0].equals(MAGIC_V1)) {
            // version 1 had no layer count: insert it
            f = new String[] {MAGIC, f[1], f[2], "1", f[3], f[4]};
        }
        boolean die = f[0].equals(MAGIC_DIE);
        if (f.length != 6 || !die && !f[0].equals(MAGIC)) {
            throw new IllegalArgumentException("not a board design");
        }
        BoardDesign d = die ? forChip() : new BoardDesign();
        int most = d.size() * d.size() * 2 * d.maxLayers();
        try {
            d.supplyVoltage = Double.parseDouble(f[1]);
            d.name = f[2];
            String[] stack = f[3].split("/");
            d.setLayers(Integer.parseInt(stack[0]));
            if (stack.length > 1) {
                int mask = Integer.parseInt(stack[1]);
                for (int l = 0; l < MAX_LAYERS; l++) {
                    if ((mask >> l & 1) != 0 && !d.canBePlane(l)) {
                        throw new IllegalArgumentException("plane on layer " + l);
                    }
                }
                d.planes = mask & ((1 << MAX_LAYERS) - 1);
            }
            f = new String[] {f[0], f[1], f[2], f[4], f[5]};
            if (!f[3].isEmpty()) {
                for (String s : f[3].split(";")) {
                    String[] p = s.split(",");
                    if (die && p[0].equals(Kind.WIRE.code)) {
                        int x = Integer.parseInt(p[1]), y = Integer.parseInt(p[2]), dir = Integer.parseInt(p[3]), run = (int) Double.parseDouble(p[4]);
                        for (int i = 0; i < Math.max(1, run); i++) {
                            Part wire = new Part(Kind.WIRE, x + i * DX[dir], y + i * DY[dir], dir, 0, p.length > 5 ? Integer.parseInt(p[5]) : 0);
                            if (!d.holds(wire) || wire.layer() >= d.layers || d.parts.size() >= most) {
                                throw new IllegalArgumentException("part off the chip: " + s);
                            }
                            d.parts.add(wire);
                        }
                        continue;
                    }
                    Part part = new Part(Kind.of(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]),
                        Integer.parseInt(p[3]), Double.parseDouble(p[4]), p.length > 5 ? Integer.parseInt(p[5]) : 0,
                        p.length > 6 ? p[6] : "");
                    if (part.layer() >= d.layers) {
                        throw new IllegalArgumentException("part on a missing layer: " + s);
                    }
                    if (part.kind() == Kind.WIRE && d.isPlane(part.layer())
                        || part.kind() == Kind.TIE && !d.isPlane(part.layer())) {
                        throw new IllegalArgumentException("part on the wrong kind of layer: " + s);
                    }
                    if (!d.takes(part.kind())) {
                        throw new IllegalArgumentException("part in the wrong place: " + s);
                    }
                    if (die && part.kind().hasValue()) {
                        part = part.withValue(part.kind().clampOnDie(part.value()));
                    }
                    if (!d.holds(part) || !(part.value() >= 0) || Double.isInfinite(part.value())) {
                        throw new IllegalArgumentException("part off the board: " + s);
                    }
                    d.parts.add(part);
                }
            }
            if (!f[4].isEmpty()) {
                for (String s : f[4].split(";")) {
                    String[] p = s.split(",");
                    Pin pin = new Pin(PinKind.of(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]),
                        p.length > 4 ? Double.parseDouble(p[4]) : 0, p.length > 5 ? p[5] : "");
                    if (!d.holds(pin.x(), pin.y()) || die && (pin.kind() == PinKind.AERIAL || pin.kind() == PinKind.EARTH) || pin.index() < 0 || pin.index() > 999
                        || !(pin.volts() >= 0) || pin.volts() > 1000 || (pin.volts() > 0 && pin.kind() != PinKind.VCC)
                        || d.pins.size() >= d.maxPins() || d.pinAt(pin.x(), pin.y()) != null) {
                        throw new IllegalArgumentException("bad pin: " + s);
                    }
                    d.pins.add(pin);
                }
            }
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("malformed board design: " + e.getMessage(), e);
        }
        if (!(d.supplyVoltage > 0) || d.supplyVoltage > 1000 || d.parts.size() > most) {
            throw new IllegalArgumentException("malformed board design");
        }
        return d;
    }
}
