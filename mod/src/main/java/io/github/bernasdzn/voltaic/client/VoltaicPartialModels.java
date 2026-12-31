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
package io.github.bernasdzn.voltaic.client;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import io.github.bernasdzn.voltaic.Voltaic;

/** Moving parts rendered separately from their block models. */
public final class VoltaicPartialModels {
    public static final PartialModel DYNAMO_ROTOR = block("dynamo/rotor");
    public static final PartialModel STATION_DYNAMO_ROTOR = block("station_dynamo/rotor");
    public static final PartialModel DC_MOTOR_ROTOR = block("dc_motor/rotor");
    public static final PartialModel KNIFE_SWITCH_BLADE = block("knife_switch/blade");
    public static final PartialModel MAGNETIC_DRUM_ROTOR = block("magnetic_drum/rotor"), MAGNETIC_DRUM_READS = block("magnetic_drum/reads"),
        MAGNETIC_DRUM_WRITES = block("magnetic_drum/writes");
    public static final PartialModel NETWORK_PORT_SAYS = block("network_port/says"), NETWORK_PORT_HEARS = block("network_port/hears");
    public static final PartialModel TAPE_RECORDER_REEL = block("tape_recorder/reel");
    public static final PartialModel TAPE_RECORDER_PACK = block("tape_recorder/pack");
    public static final PartialModel TAPE_RECORDER_TAPE = block("tape_recorder/tape");
    public static final PartialModel[] TAPE_RECORDER_KEYS = {block("tape_recorder/key_record"), block("tape_recorder/key_rewind"),
        block("tape_recorder/key_play"), block("tape_recorder/key_forward"), block("tape_recorder/key_stop")};
    public static final PartialModel PANTOGRAPH_LOWER = block("pantograph/lower");
    public static final PartialModel PANTOGRAPH_UPPER = block("pantograph/upper");
    public static final PartialModel PANTOGRAPH_PAN = block("pantograph/pan");
    public static final PartialModel MAGLEV_TIE = block("maglev_track/tie");
    public static final PartialModel MAGLEV_RAIL = block("maglev_track/segment");
    public static final PartialModel MAGLEV_SKIDS = block("maglev_bogey/skids");
    public static final PartialModel CAMERA_HEAD = block("television_camera/head");
    public static final PartialModel CAMERA_LENS = block("television_camera/lens");
    public static final PartialModel CAMERA_LAMP = block("television_camera/lamp");
    public static final PartialModel TELEVISION_KNOB = block("television_set/knob");
    public static final PartialModel TELEPHONE_WHEEL = block("telephone/wheel");
    public static final PartialModel TELEPHONE_HANDSET = block("telephone/handset");
    public static final PartialModel LINE_SELECTOR_ARMATURE = block("line_selector/armature");
    public static final PartialModel LINE_SELECTOR_SHAFT = block("line_selector/shaft");
    public static final PartialModel LINE_SELECTOR_LAMP = block("line_selector/lamp");
    public static final PartialModel SUN_TRACKER_PANEL = block("sun_tracker/panel");
    public static final PartialModel SUN_TRACKER_BURNT = block("sun_tracker/panel_burnt");
    public static final PartialModel GAUGE_NEEDLE = block("gauge/needle");
    public static final PartialModel THREE_PHASE_MOTOR_ROTOR = block("three_phase_motor/rotor");
    public static final PartialModel INDUCTION_MOTOR_ROTOR = block("induction_motor/rotor");
    public static final PartialModel TESLA_COIL_WHEEL = block("tesla_coil/wheel"), TESLA_COIL_TAP = block("tesla_coil/tap");
    public static final PartialModel ALTERNATOR_ROTOR = block("alternator/rotor");
    public static final PartialModel TRANSFORMER_TAP_HANDLE = block("power_transformer/tap_handle");
    public static final PartialModel ARC_FURNACE_ELECTRODES = block("arc_furnace/electrodes");
    public static final PartialModel ARC_FURNACE_GLOW = block("arc_furnace/glow");
    public static final PartialModel SYNCHROSCOPE_NEEDLE = block("synchroscope/needle");
    public static final PartialModel REACTOR_GAUGE_NEEDLE = block("reactor_gauge/needle");
    public static final PartialModel ROD_DRIVE_POINTER = block("rod_drive/pointer");
    public static final PartialModel ROD_DRIVE_LAMP = block("rod_drive/lamp");
    public static final PartialModel WATT_HOUR_METER_ROTOR = block("watt_hour_meter/rotor");
    public static final PartialModel WATT_HOUR_METER_POINTER = block("watt_hour_meter/pointer");
    public static final PartialModel WATT_HOUR_METER_GLASS = block("watt_hour_meter/glass");
    public static final PartialModel CIRCUIT_BREAKER_LEVER = block("circuit_breaker/lever");
    public static final PartialModel CNC_ROUTER_SPINDLE = block("cnc_router_spindle");
    public static final PartialModel CNC_ROUTER_GANTRY = block("cnc_router_gantry");
    public static final PartialModel CNC_ROUTER_SHAFT = block("cnc_router_shaft");
    public static final PartialModel TEST_FIXTURE_PRESS = block("test_fixture/press");
    public static final PartialModel TEST_FIXTURE_LEVER = block("test_fixture/lever");
    public static final PartialModel TEST_FIXTURE_NEEDLE = block("test_fixture/needle");
    public static final PartialModel LOOP_AERIAL_FRAME = block("loop_aerial_frame");
    public static final Battery LEAD_ACID_BATTERY = battery("lead_acid_battery");
    public static final Battery NICKEL_IRON_BATTERY = battery("nickel_iron_battery");

    /** The strap to the battery behind, and the lamps of the charge gauge. */
    public record Battery(PartialModel busbar, PartialModel[] segments) {}

    private VoltaicPartialModels() {}

    private static Battery battery(String name) {
        return new Battery(block(name + "/busbar_south"), new PartialModel[] {
            block(name + "/seg_0"), block(name + "/seg_1"), block(name + "/seg_2")
        });
    }

    private static PartialModel block(String path) {
        return PartialModel.of(Voltaic.asResource("block/" + path));
    }

    /** Must run during mod construction, before models load. */
    public static void init() {}
}
