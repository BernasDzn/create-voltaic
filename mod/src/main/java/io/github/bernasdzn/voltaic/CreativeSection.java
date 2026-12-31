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

import static io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind.*;

import io.github.bernasdzn.voltaic.content.lamp.LampBulb;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

/**
 * The sections of the creative tab, in order, and what stands in each. Every item of the mod belongs to one
 * (a GameTest checks it). The tab lists its items in this order everywhere, also in the search tab and in
 * item viewers; the creative inventory itself also draws a banner above each section.
 */
public enum CreativeSection {
    GENERATORS(s -> s.add(VoltaicBlocks.DYNAMO, VoltaicBlocks.STATION_DYNAMO, VoltaicBlocks.ALTERNATOR,
        VoltaicBlocks.THERMOPILE, VoltaicBlocks.SOLAR_PANEL, VoltaicBlocks.SUN_TRACKER, VoltaicBlocks.DC_MOTOR, VoltaicBlocks.INDUCTION_MOTOR,
        VoltaicBlocks.THREE_PHASE_MOTOR, VoltaicBlocks.MOTOR_DRIVE, VoltaicBlocks.VOLTAGE_REGULATOR, VoltaicBlocks.FIELD_CONTROLLER)),
    WIRING(s -> s.add(VoltaicItems.COPPER_WIRE_LIGHT, VoltaicItems.COPPER_WIRE_MEDIUM, VoltaicItems.COPPER_WIRE_HEAVY,
        VoltaicItems.WIRE_CUTTER, VoltaicBlocks.WIRE_CONNECTOR, VoltaicBlocks.EARTH_STAKE,
        VoltaicBlocks.POWER_TRANSFORMER, VoltaicBlocks.RECTIFIER, VoltaicBlocks.INVERTER, VoltaicBlocks.SOLAR_CHARGER,
        VoltaicBlocks.LEAD_ACID_BATTERY,
        VoltaicBlocks.NICKEL_IRON_BATTERY, VoltaicBlocks.CAPACITOR_BANK)),
    SWITCHES(s -> s.add(VoltaicBlocks.KNIFE_SWITCH, VoltaicBlocks.FUSE_BOX, VoltaicItems.FUSE,
        VoltaicBlocks.CIRCUIT_BREAKER, VoltaicBlocks.EARTH_LEAKAGE_BREAKER, VoltaicBlocks.SURGE_ARRESTER, VoltaicBlocks.RELAY,
        VoltaicBlocks.CONTACTOR, VoltaicBlocks.SOLENOID_SWITCH,
        VoltaicBlocks.OUTSTATION, VoltaicBlocks.CONTROL_CABINET, VoltaicBlocks.MIMIC_BOARD)),
    LOADS(s -> {
        s.add(VoltaicBlocks.INCANDESCENT_LAMP);
        for (LampBulb bulb : LampBulb.values()) {
            if (bulb != LampBulb.NONE) {
                s.add(VoltaicItems.bulb(bulb));
            }
        }
        s.add(VoltaicItems.BURNT_OUT_BULB, VoltaicBlocks.LED_PILOT_LIGHT, VoltaicBlocks.ELECTRIC_HEATER,
            VoltaicBlocks.RESISTOR_BANK, VoltaicBlocks.ARC_FURNACE, VoltaicBlocks.ELECTRODES,
            VoltaicBlocks.ELECTROMAGNET, VoltaicBlocks.LIFTING_MAGNET, VoltaicBlocks.TESLA_COIL, VoltaicBlocks.SECONDARY_WINDING,
            VoltaicBlocks.TOROID, VoltaicBlocks.RECEIVING_COIL, VoltaicBlocks.DISCHARGE_TUBE);
    }),
    NUCLEAR(s -> s.add(VoltaicBlocks.REACTOR_VESSEL, VoltaicBlocks.ROD_DRIVE, VoltaicBlocks.HEAT_EXCHANGER, VoltaicBlocks.REACTOR_GAUGE,
        VoltaicItems.GEIGER_COUNTER, VoltaicBlocks.URANIUM_ORE, VoltaicBlocks.DEEPSLATE_URANIUM_ORE, VoltaicItems.RAW_URANIUM, VoltaicItems.YELLOWCAKE,
        VoltaicItems.ENRICHED_URANIUM, VoltaicItems.DEPLETED_URANIUM, VoltaicItems.FUEL_PELLETS, VoltaicItems.FUEL_ASSEMBLY,
        VoltaicBlocks.DEPLETED_URANIUM_BLOCK)),
    RAILWAY(s -> s.add(VoltaicItems.CONTACT_WIRE, VoltaicBlocks.CATENARY_BRACKET, VoltaicBlocks.RAIL_BOND,
        VoltaicBlocks.PANTOGRAPH, VoltaicBlocks.TRACTION_MOTOR, VoltaicBlocks.MAGLEV_TRACK,
        VoltaicBlocks.MAGLEV_TRACK_CONNECTOR, VoltaicItems.MAGLEV_CABLE, VoltaicBlocks.MAGLEV_POWER_STATION)),
    INSTRUMENTS(s -> s.add(VoltaicItems.MULTIMETER, VoltaicBlocks.VOLTMETER,
        VoltaicBlocks.AMMETER, VoltaicBlocks.FREQUENCY_METER, VoltaicBlocks.SYNCHROSCOPE,
        VoltaicBlocks.WATT_HOUR_METER, VoltaicBlocks.OSCILLOSCOPE, VoltaicItems.SCOPE_PROBE)),
    CREATIVE(s -> s.add(VoltaicBlocks.CREATIVE_DC_SOURCE, VoltaicBlocks.CREATIVE_AC_SOURCE,
        VoltaicBlocks.CREATIVE_THREE_PHASE_SOURCE, VoltaicBlocks.CREATIVE_CURRENT_SOURCE,
        VoltaicBlocks.CREATIVE_FUNCTION_GENERATOR, VoltaicBlocks.CREATIVE_RF_GENERATOR,
        VoltaicBlocks.CREATIVE_ELECTRONIC_LOAD, VoltaicBlocks.CREATIVE_PCB_TABLE)),
    RADIO(s -> s.add(VoltaicBlocks.AERIAL_MAST, VoltaicBlocks.AERIAL_INSULATOR, VoltaicBlocks.LOOP_AERIAL,
        VoltaicBlocks.HORN_SPEAKER, VoltaicBlocks.TAPE_TRANSMITTER, VoltaicBlocks.MORSE_REGISTER,
        VoltaicItems.TAPE_PUNCH, VoltaicItems.PAPER_TAPE, VoltaicItems.PUNCHED_TAPE, VoltaicItems.INKED_TAPE,
        VoltaicBlocks.TAPE_RECORDER, VoltaicItems.MAGNETIC_TAPE,
        VoltaicBlocks.TELEPHONE, VoltaicBlocks.LINE_SELECTOR, VoltaicBlocks.TELEVISION_CAMERA,
        VoltaicBlocks.TELEVISION_TRANSMITTER, VoltaicBlocks.TELEVISION_AERIAL, VoltaicBlocks.TELEVISION_SET)),

    FABRICATION(s -> {
        s.add(VoltaicBlocks.DRAFTING_TABLE, VoltaicBlocks.UV_EXPOSURE_UNIT, VoltaicBlocks.CNC_ROUTER,
            VoltaicBlocks.ASSEMBLY_BENCH, VoltaicBlocks.TEST_FIXTURE, VoltaicItems.PHENOLIC_RESIN,
            VoltaicItems.BLANK_CIRCUIT_CARD, VoltaicItems.DOUBLE_SIDED_LAMINATE, VoltaicItems.BONDING_SHEET,
            VoltaicItems.ACETATE_FILM, VoltaicItems.PHOTORESIST_ROLL, VoltaicItems.KELP_ASH, VoltaicItems.SODA_ASH,
            VoltaicItems.NICKEL_INGOT, VoltaicItems.NICKEL_NUGGET);
        for (var fluid : List.of(VoltaicFluids.DEVELOPER, VoltaicFluids.ETCHANT, VoltaicFluids.STRIPPER,
            VoltaicFluids.SPENT_ETCHANT, VoltaicFluids.PLATING_BATH, VoltaicFluids.GREEN_MASK_INK,
            VoltaicFluids.WHITE_LEGEND_INK)) {
            s.add(fluid.get().getBucket());
        }
        s.add(VoltaicItems.CMOS_WAFER, VoltaicItems.BIPOLAR_WAFER, VoltaicItems.SOLAR_CELL);
    }),
    CHIPMAKING(s -> s.add(VoltaicItems.SILICA_CHARGE, VoltaicItems.RAW_SILICON, VoltaicItems.SILICON_BOULE, VoltaicItems.SILICON_WAFER,
        VoltaicItems.COATED_WAFER, VoltaicItems.EXPOSED_WAFER, VoltaicItems.ETCHED_WAFER, VoltaicItems.DOPED_WAFER,
        VoltaicItems.CHIP_WAFER, VoltaicItems.CHIP_DIE, VoltaicItems.CUSTOM_CHIP)),
    STAGES(s -> s.add(VoltaicItems.PHOTOMASK, VoltaicItems.LAMINATED_BOARD, VoltaicItems.EXPOSED_BOARD,
        VoltaicItems.DEVELOPED_BOARD, VoltaicItems.ETCHED_BOARD, VoltaicItems.BARE_BOARD, VoltaicItems.DRILLED_BOARD,
        VoltaicItems.MASKED_BOARD, VoltaicItems.LAMINATED_CORE, VoltaicItems.EXPOSED_CORE, VoltaicItems.DEVELOPED_CORE,
        VoltaicItems.ETCHED_CORE, VoltaicItems.INNER_CORE, VoltaicItems.MULTILAYER_BLANK, VoltaicItems.DRILLED_PANEL,
        VoltaicItems.ASSEMBLED_CARD, VoltaicItems.CIRCUIT_CARD)),

    COMPUTERS(s -> s.add(VoltaicBlocks.BACKPLANE, VoltaicBlocks.BUS_DUCT, VoltaicBlocks.LED_SCREEN, VoltaicBlocks.KEYBOARD,
            VoltaicBlocks.METER_PORT, VoltaicBlocks.LINK_PORT, VoltaicBlocks.STOCK_PORT,
            VoltaicBlocks.NETWORK_PORT, VoltaicBlocks.MAGNETIC_DRUM)
        .parts(MICROCONTROLLER, PROCESSOR, RAM, EPROM, CLOCK, SERIAL_PORT)),

    PASSIVES(s -> s.parts(RESISTOR, POT, RESISTOR_NETWORK, VARISTOR, CAPACITOR, ELECTROLYTIC, INDUCTOR, FERRITE,
        TRANSFORMER, QUARTZ, COIN_CELL, FUSE, POLYFUSE, JUMPER)),
    SEMICONDUCTORS(s -> s.parts(DIODE, SCHOTTKY, TVS, BRIDGE, NPN, PNP, DARLINGTON, NMOS, PMOS, VFET, JFET, IGBT, SCR,
        TRIAC, OPTOCOUPLER)),
    INDICATORS(s -> s.parts(LED, RGB_LED, SEVEN_SEGMENT, BULB, NEON, DISPLAY, VOLTMETER, AMMETER, BUZZER)),
    CONTROLS(s -> s.parts(SWITCH, SLIDE_SWITCH, BUTTON, RELAY, RELAY_DPDT, REDSTONE_RELAY)),
    SENSORS(s -> s.parts(THERMISTOR, PHOTOCELL, PHOTODIODE, PHOTOTRANSISTOR, MICROPHONE, SEARCH_COIL)),
    VALVES(s -> s.parts(TRIODE, PENTODE, THYRATRON, REGULATOR, BARRETTER)),
    RADIO_PARTS(s -> s.parts(VARCAP, COIL, COUPLER, CRYSTAL, COHERER, SPARK_GAP, KEY, HEADPHONES, SPEAKER, RF_AMMETER)),

    ANALOG(s -> s.parts(TIMER, DUAL_TIMER, OPAMP, OPAMP_SINGLE, OPAMP_QUAD, OPAMP_JFET, COMPARATOR_DUAL,
        COMPARATOR_QUAD, AUDIO_AMP, TEMP_SENSOR, BAR_DRIVER, ANALOG_SWITCH, ANALOG_MUX)),
    POWER(s -> s.parts(REGULATOR_5V, REGULATOR_12V, REGULATOR_NEG5V, REGULATOR_3V3, REGULATOR_ADJ, SHUNT_REFERENCE,
        DARLINGTON_ARRAY, MOTOR_DRIVER)),
    GATES(s -> s.parts(QUAD_NAND, QUAD_NOR, QUAD_AND, QUAD_OR, QUAD_XOR, TRIPLE_NAND3, DUAL_NAND4, HEX_INVERTER,
        HEX_SCHMITT, QUAD_SCHMITT_NAND)),
    ROUTING(s -> s.parts(QUAD_BUFFER, OCTAL_BUFFER, BUS_TRANSCEIVER, DECODER_3TO8, DUAL_DECODER_2TO4, SELECTOR_8TO1,
        MUX, PRIORITY_ENCODER, MAGNITUDE_COMPARATOR, ADDER, SEGMENT_DRIVER)),
    REGISTERS(s -> s.parts(DUAL_FLIP_FLOP, DUAL_JK, REGISTER, OCTAL_FLIP_FLOP, OCTAL_LATCH, SHIFT_REGISTER,
        SHIFT_REGISTER_8, SERIAL_IN_REGISTER, PARALLEL_LOAD_REGISTER, PROM)),
    COUNTERS(s -> s.parts(COUNTER_4BIT, DECADE_COUNTER, JOHNSON_COUNTER, RIPPLE_COUNTER, OSCILLATOR_COUNTER));

    /** Slots in a row of the creative inventory. */
    public static final int ROW = 9;

    private final Consumer<Contents> contents;

    CreativeSection(Consumer<Contents> contents) {
        this.contents = contents;
    }

    private static final class Contents {
        private final List<Item> items = new ArrayList<>();

        Contents add(ItemLike... more) {
            for (ItemLike item : more) {
                items.add(item.asItem());
            }
            return this;
        }

        void parts(Kind... kinds) {
            for (Kind kind : kinds) {
                items.add(VoltaicItems.component(kind));
            }
        }
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public Component title() {
        return Component.translatable("itemGroup.voltaic.section." + id());
    }

    /** The banner above the section, 162x18, in the GUI atlas. */
    public ResourceLocation banner() {
        return Voltaic.asResource("section/" + id());
    }

    /** What stands in the section, in order. */
    public List<Item> items() {
        Contents c = new Contents();
        contents.accept(c);
        return c.items;
    }

    private record Place(CreativeSection section, int order) {}

    /** Where each item stands. Built once the registries are filled. */
    private static final class Places {
        static final Map<Item, Place> OF = new IdentityHashMap<>();

        static {
            for (CreativeSection section : values()) {
                for (Item item : section.items()) {
                    OF.put(item, new Place(section, OF.size()));
                }
            }
        }
    }

    /** The section an item stands in, or null for one that was given none. */
    @org.jetbrains.annotations.Nullable
    public static CreativeSection of(ItemStack stack) {
        Place place = Places.OF.get(stack.getItem());
        return place == null ? null : place.section;
    }

    private static int order(ItemStack stack) {
        Place place = Places.OF.get(stack.getItem());
        return place == null ? Integer.MAX_VALUE : place.order;
    }

    /** Puts the tab's items in the order of the sections, after everything has been added to it. */
    static void sort(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().equals(VoltaicCreativeTabs.MAIN.getKey())) {
            return;
        }
        sort(event, event.getParentEntries(), CreativeModeTab.TabVisibility.PARENT_TAB_ONLY);
        sort(event, event.getSearchEntries(), CreativeModeTab.TabVisibility.SEARCH_TAB_ONLY);
    }

    private static void sort(BuildCreativeModeTabContentsEvent event, Collection<ItemStack> entries,
                             CreativeModeTab.TabVisibility where) {
        List<ItemStack> sorted = new ArrayList<>(entries);
        sorted.forEach(stack -> event.remove(stack, where));
        sorted.sort(Comparator.comparingInt(CreativeSection::order));
        sorted.forEach(stack -> event.accept(stack, where));
    }

    /**
     * The tab as the creative inventory shows it: each section starts with a row left free for its banner and
     * ends on a full row. The first slot of a banner's row holds one of the empty stacks in {@code banners}, which
     * is how the screen finds the banners again wherever the list is scrolled to.
     */
    public record Layout(List<ItemStack> slots, Map<ItemStack, CreativeSection> banners) {
        public static Layout of(Collection<ItemStack> sorted) {
            Layout layout = new Layout(new ArrayList<>(), new IdentityHashMap<>());
            CreativeSection current = null;
            for (ItemStack stack : sorted) {
                CreativeSection section = CreativeSection.of(stack);
                if (section != current) {
                    layout.fillRow();
                    if (section != null) {
                        ItemStack marker = new ItemStack(Items.AIR);
                        layout.banners.put(marker, section);
                        layout.slots.add(marker);
                        layout.slots.add(ItemStack.EMPTY);
                        layout.fillRow();
                    }
                    current = section;
                }
                layout.slots.add(stack);
            }
            return layout;
        }

        private void fillRow() {
            while (slots.size() % ROW != 0) {
                slots.add(ItemStack.EMPTY);
            }
        }
    }
}
