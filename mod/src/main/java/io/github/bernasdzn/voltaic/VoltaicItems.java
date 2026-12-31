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
package io.github.bernasdzn.voltaic;

import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.util.entry.ItemEntry;
import io.github.bernasdzn.voltaic.content.board.CircuitCardItem;
import io.github.bernasdzn.voltaic.content.board.DesignItem;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.content.fuse.FuseItem;
import io.github.bernasdzn.voltaic.content.tools.MultimeterItem;
import io.github.bernasdzn.voltaic.content.wire.WireSpoolItem;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.item.Item;

public final class VoltaicItems {
    private static final CreateRegistrate REGISTRATE = Voltaic.registrate();

    public static final ItemEntry<WireSpoolItem> COPPER_WIRE_LIGHT = spool("copper_wire_light", Wire.Gauge.LIGHT);
    public static final ItemEntry<WireSpoolItem> COPPER_WIRE_MEDIUM = spool("copper_wire_medium", Wire.Gauge.MEDIUM);
    public static final ItemEntry<WireSpoolItem> COPPER_WIRE_HEAVY = spool("copper_wire_heavy", Wire.Gauge.HEAVY);
    public static final ItemEntry<WireSpoolItem> CONTACT_WIRE = spool("contact_wire", Wire.Gauge.CONTACT);
    public static final ItemEntry<WireSpoolItem> MAGLEV_CABLE = spool("maglev_cable", Wire.Gauge.GUIDEWAY);

    public static final ItemEntry<FuseItem> FUSE = REGISTRATE.item("fuse", FuseItem::new)
        .model((c, p) -> {})
        .register();

    public static final ItemEntry<io.github.bernasdzn.voltaic.content.wire.WireCutterItem> WIRE_CUTTER =
        REGISTRATE.item("wire_cutter", io.github.bernasdzn.voltaic.content.wire.WireCutterItem::new)
            .properties(p -> p.durability(238))
            .model((c, p) -> {})
            .register();

    public static final ItemEntry<MultimeterItem> MULTIMETER = REGISTRATE.item("multimeter", MultimeterItem::new)
        .model((c, p) -> {})
        .register();

    public static final ItemEntry<io.github.bernasdzn.voltaic.content.scope.ScopeProbeItem> SCOPE_PROBE =
        REGISTRATE.item("scope_probe", io.github.bernasdzn.voltaic.content.scope.ScopeProbeItem::new)
            .model((c, p) -> {})
            .register();

    public static final ItemEntry<Item> BLANK_CIRCUIT_CARD = REGISTRATE.item("blank_circuit_card", Item::new)
        .model((c, p) -> {})
        .register();

    /** Glass-epoxy (FR-4) with copper on both faces: the stock for double-sided boards and multilayer cores. */
    public static final ItemEntry<Item> DOUBLE_SIDED_LAMINATE = REGISTRATE.item("double_sided_laminate", Item::new)
        .model((c, p) -> {})
        .register();
    /** Prepreg (glass cloth in half-cured resin) with a copper foil: bonds outer copper onto an inner core. */
    public static final ItemEntry<Item> BONDING_SHEET = REGISTRATE.item("bonding_sheet", Item::new)
        .model((c, p) -> {})
        .register();

    public static final ItemEntry<CircuitCardItem> CIRCUIT_CARD = REGISTRATE.item("circuit_card", CircuitCardItem::new)
        .properties(p -> p.stacksTo(1))
        .model((c, p) -> {})
        .register();

    // ---- PCB fabrication: materials, the photomask, boards by stage, components ----

    public static final ItemEntry<Item> PHENOLIC_RESIN = simple("phenolic_resin");
    public static final ItemEntry<Item> ACETATE_FILM = simple("acetate_film");
    /** Dry film photoresist: one sheet covers one board in heated compacting. */
    public static final ItemEntry<Item> PHOTORESIST_ROLL = simple("photoresist_roll");
    /** From the anode mud of copper refining; plates of the nickel-iron battery. */
    public static final ItemEntry<Item> NICKEL_INGOT = simple("nickel_ingot");
    public static final ItemEntry<Item> NICKEL_NUGGET = simple("nickel_nugget");
    /** Dried kelp burnt down: soda and potash, with the chlorides of the sea. */
    public static final ItemEntry<Item> KELP_ASH = simple("kelp_ash");
    /** Sodium carbonate leached from kelp ash. */
    public static final ItemEntry<Item> SODA_ASH = simple("soda_ash");
    public static final ItemEntry<DesignItem> PHOTOMASK = design("photomask", 1);
    /** An inner core bonded between outer copper: a 4-layer board ready to drill. */
    public static final ItemEntry<DesignItem> MULTILAYER_BLANK = design("multilayer_blank", 16);
    /** A layered board drilled but not yet plated: its holes don't join its layers until they are. */
    public static final ItemEntry<DesignItem> DRILLED_PANEL = design("drilled_panel", 16);
    // a 4-layer board's inner core, imaged and etched with the inner layers before it is bonded
    public static final ItemEntry<DesignItem> LAMINATED_CORE = design("laminated_core", 16);
    public static final ItemEntry<DesignItem> EXPOSED_CORE = design("exposed_core", 16);
    public static final ItemEntry<DesignItem> DEVELOPED_CORE = design("developed_core", 16);
    public static final ItemEntry<DesignItem> ETCHED_CORE = design("etched_core", 16);
    public static final ItemEntry<DesignItem> INNER_CORE = design("inner_core", 16);
    public static final ItemEntry<DesignItem> DRILLED_BOARD = design("drilled_board", 16);
    public static final ItemEntry<DesignItem> LAMINATED_BOARD = design("laminated_board", 16);
    public static final ItemEntry<DesignItem> EXPOSED_BOARD = design("exposed_board", 16);
    public static final ItemEntry<DesignItem> DEVELOPED_BOARD = design("developed_board", 16);
    public static final ItemEntry<DesignItem> ETCHED_BOARD = design("etched_board", 16);
    public static final ItemEntry<DesignItem> BARE_BOARD = design("bare_board", 16);
    public static final ItemEntry<DesignItem> MASKED_BOARD = design("masked_board", 16);
    public static final ItemEntry<CircuitCardItem> ASSEMBLED_CARD = REGISTRATE.item("assembled_card", CircuitCardItem::new)
        .properties(p -> p.stacksTo(1))
        .model((c, p) -> {})
        .register();

    public static final ItemEntry<Item> RESISTOR = simple("resistor");
    public static final ItemEntry<Item> CAPACITOR = simple("capacitor");
    public static final ItemEntry<Item> INDUCTOR = simple("inductor");
    public static final ItemEntry<Item> DIODE = simple("diode");
    public static final ItemEntry<Item> N_MOSFET = simple("n_mosfet");
    public static final ItemEntry<Item> P_MOSFET = simple("p_mosfet");
    public static final ItemEntry<Item> TOGGLE_SWITCH = simple("toggle_switch");
    public static final ItemEntry<Item> PUSH_BUTTON = simple("push_button");
    public static final ItemEntry<Item> POTENTIOMETER = simple("potentiometer");
    public static final ItemEntry<Item> JUMPER = simple("jumper");
    public static final ItemEntry<Item> LED = simple("led");
    public static final ItemEntry<Item> NPN_TRANSISTOR = simple("npn_transistor");
    public static final ItemEntry<Item> PNP_TRANSISTOR = simple("pnp_transistor");
    public static final ItemEntry<Item> VFET = simple("vfet");
    public static final ItemEntry<Item> TRIODE = simple("triode");
    public static final ItemEntry<Item> PENTODE = simple("pentode");
    public static final ItemEntry<Item> THYRATRON = simple("thyratron");
    public static final ItemEntry<Item> NEON_BULB = simple("neon_bulb");
    public static final ItemEntry<Item> REGULATOR_TUBE = simple("regulator_tube");
    public static final ItemEntry<Item> BARRETTER = simple("barretter");
    public static final ItemEntry<Item> MINIATURE_BULB = simple("miniature_bulb");
    public static final ItemEntry<Item> VARISTOR = simple("varistor");
    public static final ItemEntry<Item> GLASS_FUSE = simple("glass_fuse");
    public static final ItemEntry<Item> SIGNAL_RELAY = simple("signal_relay");
    public static final ItemEntry<Item> DPDT_RELAY = simple("dpdt_relay");
    public static final ItemEntry<Item> REED_RELAY = simple("reed_relay");
    public static final ItemEntry<Item> PANEL_VOLTMETER = simple("panel_voltmeter");
    public static final ItemEntry<Item> PANEL_AMMETER = simple("panel_ammeter");
    public static final ItemEntry<Item> DIGIT_STEPPER = simple("digit_stepper");
    public static final ItemEntry<Item> BUZZER = simple("buzzer");
    // radio
    public static final ItemEntry<Item> VARIABLE_CAPACITOR = simple("variable_capacitor");
    public static final ItemEntry<Item> TUNING_COIL = simple("tuning_coil");
    public static final ItemEntry<Item> RF_COUPLER = simple("rf_coupler");
    public static final ItemEntry<Item> CRYSTAL_DETECTOR = simple("crystal_detector");
    public static final ItemEntry<Item> HEADPHONES = simple("headphones");
    public static final ItemEntry<Item> BOARD_SPEAKER = simple("board_speaker");
    public static final ItemEntry<Item> RF_AMMETER = simple("rf_ammeter");
    public static final ItemEntry<Item> TELEGRAPH_KEY = simple("telegraph_key");

    // Morse tape: blank rolls, the hand perforator, and tapes to read
    public static final ItemEntry<Item> PAPER_TAPE = simple("paper_tape");
    public static final ItemEntry<io.github.bernasdzn.voltaic.content.telegraph.TapePunchItem> TAPE_PUNCH =
        REGISTRATE.item("tape_punch", io.github.bernasdzn.voltaic.content.telegraph.TapePunchItem::new)
            .model((c, p) -> {})
            .register();
    public static final ItemEntry<io.github.bernasdzn.voltaic.content.telegraph.TapeItem> PUNCHED_TAPE =
        REGISTRATE.item("punched_tape", io.github.bernasdzn.voltaic.content.telegraph.TapeItem::punched)
            .model((c, p) -> {})
            .register();
    public static final ItemEntry<io.github.bernasdzn.voltaic.content.telegraph.TapeItem> INKED_TAPE =
        REGISTRATE.item("inked_tape", io.github.bernasdzn.voltaic.content.telegraph.TapeItem::inked)
            .model((c, p) -> {})
            .register();
    public static final ItemEntry<io.github.bernasdzn.voltaic.content.recorder.MagneticTapeItem> MAGNETIC_TAPE =
        REGISTRATE.item("magnetic_tape", io.github.bernasdzn.voltaic.content.recorder.MagneticTapeItem::new)
            .model((c, p) -> {})
            .register();

    public static final ItemEntry<Item> SPARK_GAP = simple("spark_gap");
    public static final ItemEntry<Item> COHERER = simple("coherer");
    // sensors
    public static final ItemEntry<Item> THERMISTOR = simple("thermistor");
    public static final ItemEntry<Item> PHOTOCELL = simple("photocell");
    public static final ItemEntry<Item> PHOTODIODE = simple("photodiode");
    public static final ItemEntry<Item> CARBON_MICROPHONE = simple("carbon_microphone");
    public static final ItemEntry<Item> SEARCH_COIL = simple("search_coil");

    // dies come as wafers, one of MOSFETs and one of bipolar transistors, and a saw cuts out the chips
    public static final ItemEntry<Item> CMOS_WAFER = simple("cmos_wafer");
    public static final ItemEntry<Item> BIPOLAR_WAFER = simple("bipolar_wafer");
    /** What solar panels are made of: a wafer with one junction as large as itself. */
    public static final ItemEntry<Item> SOLAR_CELL = simple("solar_cell");

    // a chip of one's own: sand to silicon, silicon to wafers, a wafer through the steps a board takes
    /** Sand and the carbon that takes its oxygen from it, for the arc furnace. */
    public static final ItemEntry<Item> SILICA_CHARGE = simple("silica_charge");
    public static final ItemEntry<Item> RAW_SILICON = simple("raw_silicon");
    /** One crystal, drawn from the melt. */
    public static final ItemEntry<Item> SILICON_BOULE = simple("silicon_boule");
    public static final ItemEntry<Item> SILICON_WAFER = simple("silicon_wafer");
    public static final ItemEntry<Item> COATED_WAFER = simple("coated_wafer");
    public static final ItemEntry<DesignItem> EXPOSED_WAFER = design("exposed_wafer", 16);
    public static final ItemEntry<DesignItem> ETCHED_WAFER = design("etched_wafer", 16);
    public static final ItemEntry<DesignItem> DOPED_WAFER = design("doped_wafer", 16);
    /** With its metal on: many times the same chip, for a saw to part. */
    public static final ItemEntry<DesignItem> CHIP_WAFER = design("chip_wafer", 16);
    public static final ItemEntry<DesignItem> CHIP_DIE = design("chip_die", 64);
    public static final ItemEntry<io.github.bernasdzn.voltaic.content.board.CustomChipItem> CUSTOM_CHIP =
        REGISTRATE.item("custom_chip", io.github.bernasdzn.voltaic.content.board.CustomChipItem::new).model((c, p) -> {}).register();

    /** The items of the board parts that have no field of their own: everyday components and every chip. */
    private static final Map<BoardDesign.Kind, ItemEntry<Item>> PARTS = parts();

    private static Map<BoardDesign.Kind, ItemEntry<Item>> parts() {
        Map<BoardDesign.Kind, ItemEntry<Item>> map = new EnumMap<>(BoardDesign.Kind.class);
        for (BoardDesign.Kind kind : BoardDesign.Kind.values()) {
            String name = itemName(kind);
            if (name != null) {
                map.put(kind, simple(name));
            }
        }
        return map;
    }

    /** The items of the everyday components and the chips, in the order of their kinds. */
    public static java.util.Collection<ItemEntry<Item>> commonParts() {
        return java.util.Collections.unmodifiableCollection(PARTS.values());
    }

    /** What the item of a kind in {@link #PARTS} is called, or null for the others. */
    @org.jetbrains.annotations.Nullable
    private static String itemName(BoardDesign.Kind kind) {
        return switch (kind) {
            case SHIFT_REGISTER -> "shift_register_chip";
            case DUAL_FLIP_FLOP -> "flip_flop_chip";
            case REGISTER -> "register_chip";
            case ADDER -> "adder_chip";
            case MUX -> "mux_chip";
            case PROM -> "prom_chip";
            case OPAMP -> "dual_op_amp";
            case ELECTROLYTIC -> "electrolytic_capacitor";
            case RESISTOR_NETWORK -> "resistor_network";
            case FERRITE -> "ferrite_bead";
            case TRANSFORMER -> "board_transformer";
            case QUARTZ -> "quartz_crystal";
            case SCHOTTKY -> "schottky_diode";
            case BRIDGE -> "bridge_rectifier";
            case JFET -> "jfet";
            case DARLINGTON -> "darlington_transistor";
            case IGBT -> "igbt";
            case SCR -> "thyristor";
            case TRIAC -> "triac";
            case TVS -> "tvs_diode";
            case POLYFUSE -> "resettable_fuse";
            case OPTOCOUPLER -> "optocoupler";
            case PHOTOTRANSISTOR -> "phototransistor";
            case RGB_LED -> "rgb_led";
            case SEVEN_SEGMENT -> "seven_segment_display";
            case SLIDE_SWITCH -> "slide_switch";
            case COIN_CELL -> "coin_cell";
            case TIMER -> "timer_chip";
            case DUAL_TIMER -> "dual_timer_chip";
            case OPAMP_SINGLE -> "op_amp";
            case OPAMP_QUAD -> "quad_op_amp";
            case OPAMP_JFET -> "jfet_op_amp";
            case COMPARATOR_DUAL -> "dual_comparator";
            case COMPARATOR_QUAD -> "quad_comparator";
            case AUDIO_AMP -> "audio_amplifier";
            case TEMP_SENSOR -> "temperature_sensor";
            case BAR_DRIVER -> "bar_driver";
            case ANALOG_SWITCH -> "analog_switch";
            case ANALOG_MUX -> "analog_selector";
            case REGULATOR_5V -> "regulator_5v";
            case REGULATOR_12V -> "regulator_12v";
            case REGULATOR_NEG5V -> "regulator_neg5v";
            case REGULATOR_ADJ -> "regulator_adjustable";
            case REGULATOR_3V3 -> "regulator_3v3";
            case SHUNT_REFERENCE -> "shunt_reference";
            case DARLINGTON_ARRAY -> "darlington_array";
            case MOTOR_DRIVER -> "motor_driver";
            case QUAD_NAND -> "quad_nand_chip";
            case QUAD_NOR -> "quad_nor_chip";
            case HEX_INVERTER -> "hex_inverter_chip";
            case QUAD_AND -> "quad_and_chip";
            case TRIPLE_NAND3 -> "triple_nand3_chip";
            case HEX_SCHMITT -> "hex_schmitt_chip";
            case DUAL_NAND4 -> "dual_nand4_chip";
            case QUAD_OR -> "quad_or_chip";
            case QUAD_XOR -> "quad_xor_chip";
            case QUAD_SCHMITT_NAND -> "quad_schmitt_nand_chip";
            case QUAD_BUFFER -> "quad_buffer_chip";
            case OCTAL_BUFFER -> "octal_buffer_chip";
            case BUS_TRANSCEIVER -> "bus_transceiver_chip";
            case DECODER_3TO8 -> "decoder_3to8_chip";
            case DUAL_DECODER_2TO4 -> "dual_decoder_2to4_chip";
            case SELECTOR_8TO1 -> "selector_8to1_chip";
            case PRIORITY_ENCODER -> "priority_encoder_chip";
            case MAGNITUDE_COMPARATOR -> "magnitude_comparator_chip";
            case SEGMENT_DRIVER -> "segment_driver_chip";
            case SHIFT_REGISTER_8 -> "shift_register_8_chip";
            case PARALLEL_LOAD_REGISTER -> "parallel_load_register_chip";
            case SERIAL_IN_REGISTER -> "serial_in_register_chip";
            case OCTAL_LATCH -> "octal_latch_chip";
            case OCTAL_FLIP_FLOP -> "octal_flip_flop_chip";
            case DUAL_JK -> "dual_jk_chip";
            case COUNTER_4BIT -> "counter_4bit_chip";
            case DECADE_COUNTER -> "decade_counter_chip";
            case JOHNSON_COUNTER -> "johnson_counter_chip";
            case RIPPLE_COUNTER -> "ripple_counter_chip";
            case OSCILLATOR_COUNTER -> "oscillator_counter_chip";
            case PROCESSOR -> "processor_chip";
            case RAM -> "ram_chip";
            case EPROM -> "eprom_chip";
            case CLOCK -> "clock_chip";
            case SERIAL_PORT -> "serial_chip";
            case MICROCONTROLLER -> "microcontroller_chip";
            default -> null;
        };
    }

    /** The item a board part is made from, or null for copper (traces, vias). */
    @org.jetbrains.annotations.Nullable
    public static Item component(BoardDesign.Kind kind) {
        return switch (kind) {
            case RESISTOR -> RESISTOR.get();
            case CAPACITOR -> CAPACITOR.get();
            case INDUCTOR -> INDUCTOR.get();
            case DIODE -> DIODE.get();
            case NMOS -> N_MOSFET.get();
            case PMOS -> P_MOSFET.get();
            case JUMPER -> JUMPER.get();
            case SWITCH -> TOGGLE_SWITCH.get();
            case BUTTON -> PUSH_BUTTON.get();
            case POT -> POTENTIOMETER.get();
            case LED -> LED.get();
            case NPN -> NPN_TRANSISTOR.get();
            case PNP -> PNP_TRANSISTOR.get();
            case VFET -> VFET.get();
            case TRIODE -> TRIODE.get();
            case PENTODE -> PENTODE.get();
            case THYRATRON -> THYRATRON.get();
            case NEON -> NEON_BULB.get();
            case REGULATOR -> REGULATOR_TUBE.get();
            case BARRETTER -> BARRETTER.get();
            case BULB -> MINIATURE_BULB.get();
            case VARISTOR -> VARISTOR.get();
            case FUSE -> GLASS_FUSE.get();
            case RELAY -> SIGNAL_RELAY.get();
            case RELAY_DPDT -> DPDT_RELAY.get();
            case REDSTONE_RELAY -> REED_RELAY.get();
            case VOLTMETER -> PANEL_VOLTMETER.get();
            case AMMETER -> PANEL_AMMETER.get();
            case DISPLAY -> DIGIT_STEPPER.get();
            case BUZZER -> BUZZER.get();
            case VARCAP -> VARIABLE_CAPACITOR.get();
            case COIL -> TUNING_COIL.get();
            case COUPLER -> RF_COUPLER.get();
            case CRYSTAL -> CRYSTAL_DETECTOR.get();
            case HEADPHONES -> HEADPHONES.get();
            case SPEAKER -> BOARD_SPEAKER.get();
            case RF_AMMETER -> RF_AMMETER.get();
            case KEY -> TELEGRAPH_KEY.get();
            case SPARK_GAP -> SPARK_GAP.get();
            case COHERER -> COHERER.get();
            case THERMISTOR -> THERMISTOR.get();
            case PHOTOCELL -> PHOTOCELL.get();
            case PHOTODIODE -> PHOTODIODE.get();
            case MICROPHONE -> CARBON_MICROPHONE.get();
            case SEARCH_COIL -> SEARCH_COIL.get();
            case WIRE, VIA, TIE, LABEL -> null;
            case CUSTOM_8, CUSTOM_14, CUSTOM_20, CUSTOM_28 -> CUSTOM_CHIP.get();
            default -> kind.isCell() ? null : PARTS.get(kind).get();
        };
    }

    // ---- light bulbs, one item per rating ------------------------------------------------
    private static final java.util.Map<io.github.bernasdzn.voltaic.content.lamp.LampBulb,
        ItemEntry<io.github.bernasdzn.voltaic.content.lamp.LampBulbItem>> LAMP_BULBS = lampBulbs();
    /** What a bulb becomes when its filament parts: the glass is blackened by evaporated tungsten. */
    public static final ItemEntry<Item> BURNT_OUT_BULB = simple("burnt_out_bulb");

    private static java.util.Map<io.github.bernasdzn.voltaic.content.lamp.LampBulb,
        ItemEntry<io.github.bernasdzn.voltaic.content.lamp.LampBulbItem>> lampBulbs() {
        var map = new java.util.EnumMap<io.github.bernasdzn.voltaic.content.lamp.LampBulb,
            ItemEntry<io.github.bernasdzn.voltaic.content.lamp.LampBulbItem>>(io.github.bernasdzn.voltaic.content.lamp.LampBulb.class);
        for (var bulb : io.github.bernasdzn.voltaic.content.lamp.LampBulb.values()) {
            if (bulb != io.github.bernasdzn.voltaic.content.lamp.LampBulb.NONE) {
                map.put(bulb, REGISTRATE.item(bulb.itemName(),
                        p -> new io.github.bernasdzn.voltaic.content.lamp.LampBulbItem(p, bulb))
                    .properties(p -> p.stacksTo(16))
                    .model((c, p) -> {})
                    .register());
            }
        }
        return map;
    }

    /** The item for a bulb rating (not {@code NONE}). */
    public static io.github.bernasdzn.voltaic.content.lamp.LampBulbItem bulb(io.github.bernasdzn.voltaic.content.lamp.LampBulb bulb) {
        return LAMP_BULBS.get(bulb).get();
    }

    private static ItemEntry<Item> simple(String name) {
        return REGISTRATE.item(name, Item::new).model((c, p) -> {}).register();
    }

    private static ItemEntry<DesignItem> design(String name, int stack) {
        return REGISTRATE.item(name, DesignItem::new).properties(p -> p.stacksTo(stack)).model((c, p) -> {}).register();
    }

    private static ItemEntry<WireSpoolItem> spool(String name, Wire.Gauge gauge) {
        return REGISTRATE.item(name, p -> new WireSpoolItem(p, gauge))
            .model((c, p) -> {})
            .register();
    }

    /** A reactor's fuel on its way from the ore to the assembly. */
    public static final ItemEntry<Item> RAW_URANIUM = simple("raw_uranium");
    public static final ItemEntry<Item> YELLOWCAKE = simple("yellowcake");
    public static final ItemEntry<Item> ENRICHED_URANIUM = simple("enriched_uranium");
    public static final ItemEntry<Item> DEPLETED_URANIUM = simple("depleted_uranium");
    public static final ItemEntry<Item> FUEL_PELLETS = simple("fuel_pellets");
    public static final ItemEntry<io.github.bernasdzn.voltaic.content.nuclear.FuelAssemblyItem> FUEL_ASSEMBLY =
        REGISTRATE.item("fuel_assembly", io.github.bernasdzn.voltaic.content.nuclear.FuelAssemblyItem::new).properties(p -> p.stacksTo(1)).model((c, p) -> {}).register();
    public static final ItemEntry<io.github.bernasdzn.voltaic.content.nuclear.GeigerCounterItem> GEIGER_COUNTER =
        REGISTRATE.item("geiger_counter", io.github.bernasdzn.voltaic.content.nuclear.GeigerCounterItem::new).properties(p -> p.stacksTo(1)).model((c, p) -> {}).register();

    private VoltaicItems() {}

    static void register() {}

    public static Item spool(Wire.Gauge gauge) {
        return switch (gauge) {
            case LIGHT -> COPPER_WIRE_LIGHT.get();
            case MEDIUM -> COPPER_WIRE_MEDIUM.get();
            case HEAVY -> COPPER_WIRE_HEAVY.get();
            case CONTACT -> CONTACT_WIRE.get();
            case GUIDEWAY -> MAGLEV_CABLE.get();
            case RAILS -> throw new IllegalArgumentException("rails don't come on a spool");
        };
    }

    /** Spools used for a cable of {@code length} metres (one spool holds 8 m). */
    public static int spoolsFor(double length) {
        return Math.max(1, (int) Math.ceil(length / WireSpoolItem.METRES_PER_SPOOL));
    }
}
