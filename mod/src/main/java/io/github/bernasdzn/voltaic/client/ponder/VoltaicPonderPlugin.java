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
package io.github.bernasdzn.voltaic.client.ponder;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicItems;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.scene.PonderStoryBoard;
import net.minecraft.resources.ResourceLocation;

/** Which Ponder scenes belong to which blocks and items. The creative test equipment has none. */
public class VoltaicPonderPlugin implements PonderPlugin {
    @Override
    public String getModId() {
        return Voltaic.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        PonderSceneRegistrationHelper<String> h = helper.withKeyFunction(Voltaic::asResource);
        scene(h, "dynamo/circuit", VoltaicPonderScenes::dynamoCircuit, "dynamo", "knife_switch", "incandescent_lamp",
            "lamp_bulb_12v_10w", "lamp_bulb_120v_60w", "lamp_bulb_120v_100w", "lamp_bulb_240v_60w",
            "lamp_bulb_240v_100w", "led_pilot_light",
            "copper_wire_light", "copper_wire_medium", "copper_wire_heavy");
        scene(h, "battery/bank", VoltaicPonderScenes::battery, "lead_acid_battery", "nickel_iron_battery");
        scene(h, "battery/care", VoltaicPonderScenes::batteryCare, "lead_acid_battery", "nickel_iron_battery");
        scene(h, "wiring/terminals", VoltaicPonderScenes::wiring, "copper_wire_light", "copper_wire_medium",
            "copper_wire_heavy", "wire_connector", "wire_cutter", "lead_acid_battery");
        scene(h, "loads/electric_heater", VoltaicPonderScenes::heater, "electric_heater");
        scene(h, "generation/thermopile", VoltaicPonderScenes::thermopile, "thermopile");
        scene(h, "generation/station_dynamo", VoltaicPonderScenes::stationDynamo, "station_dynamo",
            "electric_heater");
        scene(h, "loads/dc_motor", VoltaicPonderScenes::dcMotor, "dc_motor");
        scene(h, "protection/fuse_box", VoltaicPonderScenes::fuseBox, "fuse_box", "fuse", "dc_motor");
        scene(h, "protection/circuit_breaker", VoltaicPonderScenes::circuitBreaker, "circuit_breaker");
        scene(h, "control/resistor_bank", VoltaicPonderScenes::resistorBank, "resistor_bank", "dc_motor");
        scene(h, "protection/earthing", VoltaicPonderScenes::earthing, "earth_leakage_breaker", "earth_stake");
        scene(h, "protection/lightning", VoltaicPonderScenes::lightning, "surge_arrester", "earth_stake");
        scene(h, "control/voltage_regulator", VoltaicPonderScenes::voltageRegulator, "voltage_regulator", "dynamo");
        scene(h, "control/ward_leonard", VoltaicPonderScenes::wardLeonard, "field_controller", "dc_motor");
        scene(h, "control/relay", VoltaicPonderScenes::relay, "solenoid_switch", "relay", "contactor");
        scene(h, "machines/electrodes", VoltaicPonderScenes::electrodes, "electrodes");
        scene(h, "machines/electromagnet", VoltaicPonderScenes::electromagnet, "electromagnet");
        scene(h, "machines/lifting_magnet", VoltaicPonderScenes::liftingMagnet, "lifting_magnet", "electromagnet");
        scene(h, "instruments/meters", VoltaicPonderScenes::meters, "ammeter", "voltmeter", "multimeter");
        scene(h, "instruments/watt_hour_meter", VoltaicPonderScenes::wattHourMeter, "watt_hour_meter");
        scene(h, "instruments/oscilloscope", VoltaicPonderScenes::oscilloscope, "oscilloscope", "scope_probe");
        scene(h, "alternator/ac_power", VoltaicPonderScenes::acPower, "alternator", "power_transformer",
            "induction_motor");
        scene(h, "ac/synchroscope", VoltaicPonderScenes::synchroscope, "synchroscope", "alternator",
            "frequency_meter", "circuit_breaker");
        scene(h, "ac/rectifier", VoltaicPonderScenes::rectifier, "rectifier", "capacitor_bank",
            "power_transformer");
        scene(h, "ac/arc_furnace", VoltaicPonderScenes::arcFurnace, "arc_furnace", "capacitor_bank");
        scene(h, "pcb/circuit_board", VoltaicPonderScenes::circuitBoard, "circuit_board", "circuit_card", "drafting_table",
            "creative_pcb_table", "blank_circuit_card", "toggle_switch", "push_button", "potentiometer", "led",
            "npn_transistor", "pnp_transistor", "vfet", "triode", "pentode", "thyratron", "neon_bulb", "regulator_tube",
            "barretter", "miniature_bulb", "varistor", "glass_fuse", "signal_relay", "dpdt_relay", "reed_relay",
            "panel_voltmeter", "panel_ammeter", "digit_stepper", "buzzer", "thermistor", "photocell", "photodiode",
            "carbon_microphone", "search_coil");
        scene(h, "pcb/circuit_board", VoltaicPonderScenes::circuitBoard, commonParts());
        scene(h, "radio/aerial", VoltaicPonderScenes::aerial, "aerial_mast", "aerial_insulator", "earth_stake",
            "variable_capacitor", "tuning_coil", "rf_coupler", "crystal_detector", "headphones", "board_speaker",
            "rf_ammeter", "telegraph_key", "spark_gap", "coherer");
        scene(h, "radio/loop_aerial", VoltaicPonderScenes::loopAerial, "loop_aerial");
        scene(h, "radio/horn_speaker", VoltaicPonderScenes::hornSpeaker, "horn_speaker");
        scene(h, "radio/morse_tape", VoltaicPonderScenes::morseTape, "tape_transmitter", "morse_register", "tape_punch",
            "paper_tape", "punched_tape", "inked_tape");
        scene(h, "pcb/fab_line", VoltaicPonderScenes::layeredBoards, "double_sided_laminate", "drilled_panel",
            "plating_bath_bucket", "laminated_core", "exposed_core", "developed_core", "etched_core", "inner_core",
            "bonding_sheet", "multilayer_blank", "electrodes", "photomask");
        scene(h, "pcb/fab_line", VoltaicPonderScenes::fabLine, "cnc_router", "uv_exposure_unit",
            "assembly_bench", "test_fixture", "photomask", "drilled_board",
            "laminated_board", "exposed_board", "developed_board", "etched_board", "bare_board", "masked_board",
            "assembled_card", "circuit_card", "blank_circuit_card", "phenolic_resin", "acetate_film",
            "photoresist_roll", "green_mask_ink_bucket", "white_legend_ink_bucket", "kelp_ash", "soda_ash", "resistor",
            "capacitor", "inductor", "diode", "n_mosfet", "p_mosfet", "jumper", "developer_bucket", "etchant_bucket",
            "stripper_bucket", "spent_etchant_bucket");
    }

    /** The everyday components and the chips. */
    private static String[] commonParts() {
        return VoltaicItems.commonParts().stream().map(e -> e.getId().getPath()).toArray(String[]::new);
    }

    private static void scene(PonderSceneRegistrationHelper<String> h, String schematic, PonderStoryBoard board,
                              String... items) {
        h.forComponents(items).addStoryBoard(schematic, board);
    }
}
