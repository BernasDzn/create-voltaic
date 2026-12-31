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

import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import io.github.bernasdzn.voltaic.content.bus.KeyboardBlockEntity;
import io.github.bernasdzn.voltaic.content.bus.LedScreenBlockEntity;
import io.github.bernasdzn.voltaic.content.bus.LinkPortBlockEntity;
import io.github.bernasdzn.voltaic.content.bus.MagneticDrumBlockEntity;
import io.github.bernasdzn.voltaic.content.bus.MeterPortBlockEntity;
import io.github.bernasdzn.voltaic.content.bus.NetworkPortBlockEntity;
import io.github.bernasdzn.voltaic.content.bus.StockPortBlockEntity;
import io.github.bernasdzn.voltaic.content.electrolysis.ElectrodeBlockEntity;
import io.github.bernasdzn.voltaic.content.legacy.LegacyMachineBlockEntity;

import io.github.bernasdzn.voltaic.content.creative.CreativeSourceBlockEntity;

import io.github.bernasdzn.voltaic.content.board.CardFrameBlockEntity;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.content.board.DraftingTableBlockEntity;
import io.github.bernasdzn.voltaic.content.board.fab.CncRouterBlockEntity;
import io.github.bernasdzn.voltaic.content.capacitor.CapacitorBankBlockEntity;
import io.github.bernasdzn.voltaic.content.board.fab.TestFixtureBlockEntity;
import io.github.bernasdzn.voltaic.content.board.fab.AssemblyBenchBlockEntity;
import io.github.bernasdzn.voltaic.content.board.fab.UvExposureBlockEntity;
import io.github.bernasdzn.voltaic.client.render.FabMachineRenderer;
import io.github.bernasdzn.voltaic.content.alternator.AlternatorBlockEntity;
import io.github.bernasdzn.voltaic.content.transformer.PowerTransformerBlockEntity;
import io.github.bernasdzn.voltaic.client.render.ArcFurnaceRenderer;
import io.github.bernasdzn.voltaic.client.render.PowerTransformerRenderer;
import io.github.bernasdzn.voltaic.content.acmachines.InductionMotorBlockEntity;
import io.github.bernasdzn.voltaic.content.acmachines.RectifierBlockEntity;
import io.github.bernasdzn.voltaic.content.arcfurnace.ArcFurnaceBlockEntity;
import io.github.bernasdzn.voltaic.content.switchboard.SynchroscopeBlockEntity;
import io.github.bernasdzn.voltaic.content.switchboard.CircuitBreakerBlockEntity;
import io.github.bernasdzn.voltaic.content.switchboard.RelayBlockEntity;
import io.github.bernasdzn.voltaic.content.switchboard.SolenoidSwitchBlockEntity;
import io.github.bernasdzn.voltaic.client.render.SynchroscopeRenderer;
import io.github.bernasdzn.voltaic.client.render.CircuitBreakerRenderer;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import io.github.bernasdzn.voltaic.client.render.BatteryRenderer;
import io.github.bernasdzn.voltaic.client.render.MeterRenderer;
import io.github.bernasdzn.voltaic.client.render.RotorRenderer;
import io.github.bernasdzn.voltaic.client.render.KnifeSwitchRenderer;
import io.github.bernasdzn.voltaic.content.battery.BatteryBlockEntity;
import io.github.bernasdzn.voltaic.content.dynamo.DynamoBlockEntity;
import io.github.bernasdzn.voltaic.content.fuse.FuseBoxBlockEntity;
import io.github.bernasdzn.voltaic.content.motor.DcMotorBlockEntity;
import io.github.bernasdzn.voltaic.content.heater.ElectricHeaterBlockEntity;
import io.github.bernasdzn.voltaic.content.thermopile.ThermopileBlockEntity;
import io.github.bernasdzn.voltaic.content.lamp.LampBlockEntity;
import io.github.bernasdzn.voltaic.content.lamp.LedPilotLightBlockEntity;
import io.github.bernasdzn.voltaic.content.meter.MeterBlockEntity;
import io.github.bernasdzn.voltaic.content.resistor.ResistorBankBlockEntity;
import io.github.bernasdzn.voltaic.content.switches.KnifeSwitchBlockEntity;
import io.github.bernasdzn.voltaic.content.wire.WireConnectorBlockEntity;

public final class VoltaicBlockEntityTypes {
    private static final CreateRegistrate REGISTRATE = Voltaic.registrate();

    // The machines have no Flywheel visual: the renderer draws both Create's shaft and the armature.
    public static final BlockEntityEntry<DynamoBlockEntity> DYNAMO = REGISTRATE
        .blockEntity("dynamo", DynamoBlockEntity::new)
        .validBlocks(VoltaicBlocks.DYNAMO)
        .renderer(() -> RotorRenderer::dynamo)
        .register();

    public static final BlockEntityEntry<DynamoBlockEntity> STATION_DYNAMO = REGISTRATE
        .blockEntity("station_dynamo", DynamoBlockEntity::new)
        .validBlocks(VoltaicBlocks.STATION_DYNAMO)
        .renderer(() -> RotorRenderer::stationDynamo)
        .register();

    public static final BlockEntityEntry<DcMotorBlockEntity> DC_MOTOR = REGISTRATE
        .blockEntity("dc_motor", DcMotorBlockEntity::new)
        .validBlocks(VoltaicBlocks.DC_MOTOR)
        .renderer(() -> RotorRenderer::dcMotor)
        .register();

    public static final BlockEntityEntry<BatteryBlockEntity> BATTERY = REGISTRATE
        .blockEntity("lead_acid_battery", BatteryBlockEntity::new)
        .validBlocks(VoltaicBlocks.LEAD_ACID_BATTERY, VoltaicBlocks.NICKEL_IRON_BATTERY)
        .renderer(() -> BatteryRenderer::new)
        .register();

    public static final BlockEntityEntry<CardFrameBlockEntity> CARD_FRAME = REGISTRATE
        .blockEntity("card_frame", CardFrameBlockEntity::new)
        .validBlocks(VoltaicBlocks.CARD_FRAME)
        .register();

    public static final BlockEntityEntry<CircuitBoardBlockEntity> CIRCUIT_BOARD = REGISTRATE
        .blockEntity("circuit_board", CircuitBoardBlockEntity::new)
        .validBlocks(VoltaicBlocks.CIRCUIT_BOARD)
        .renderer(() -> io.github.bernasdzn.voltaic.client.render.CircuitBoardRenderer::new)
        .register();

    public static final BlockEntityEntry<LedScreenBlockEntity> LED_SCREEN = REGISTRATE
        .blockEntity("led_screen", LedScreenBlockEntity::new)
        .validBlocks(VoltaicBlocks.LED_SCREEN)
        .renderer(() -> io.github.bernasdzn.voltaic.client.render.LedScreenRenderer::new)
        .register();

    public static final BlockEntityEntry<KeyboardBlockEntity> KEYBOARD = REGISTRATE
        .blockEntity("keyboard", KeyboardBlockEntity::new)
        .validBlocks(VoltaicBlocks.KEYBOARD)
        .register();

    public static final BlockEntityEntry<MeterPortBlockEntity> METER_PORT = REGISTRATE
        .blockEntity("meter_port", MeterPortBlockEntity::new)
        .validBlocks(VoltaicBlocks.METER_PORT)
        .register();

    public static final BlockEntityEntry<LinkPortBlockEntity> LINK_PORT = REGISTRATE
        .blockEntity("link_port", LinkPortBlockEntity::new)
        .validBlocks(VoltaicBlocks.LINK_PORT)
        .renderer(() -> SmartBlockEntityRenderer::new)
        .register();

    public static final BlockEntityEntry<StockPortBlockEntity> STOCK_PORT = REGISTRATE
        .blockEntity("stock_port", StockPortBlockEntity::new)
        .validBlocks(VoltaicBlocks.STOCK_PORT)
        .register();

    public static final BlockEntityEntry<NetworkPortBlockEntity> NETWORK_PORT = REGISTRATE
        .blockEntity("network_port", NetworkPortBlockEntity::new)
        .validBlocks(VoltaicBlocks.NETWORK_PORT)
        .renderer(() -> io.github.bernasdzn.voltaic.client.render.NetworkPortRenderer::new)
        .register();

    public static final BlockEntityEntry<MagneticDrumBlockEntity> MAGNETIC_DRUM = REGISTRATE
        .blockEntity("magnetic_drum", MagneticDrumBlockEntity::new)
        .validBlocks(VoltaicBlocks.MAGNETIC_DRUM)
        .renderer(() -> io.github.bernasdzn.voltaic.client.render.MagneticDrumRenderer::new)
        .register();

    public static final BlockEntityEntry<DraftingTableBlockEntity> DRAFTING_TABLE = REGISTRATE
        .blockEntity("drafting_table", DraftingTableBlockEntity::new)
        .validBlocks(VoltaicBlocks.DRAFTING_TABLE, VoltaicBlocks.CREATIVE_PCB_TABLE)
        .register();

    public static final BlockEntityEntry<FuseBoxBlockEntity> FUSE_BOX = REGISTRATE
        .blockEntity("fuse_box", FuseBoxBlockEntity::new)
        .validBlocks(VoltaicBlocks.FUSE_BOX)
        .register();

    public static final BlockEntityEntry<ResistorBankBlockEntity> RESISTOR_BANK = REGISTRATE
        .blockEntity("resistor_bank", ResistorBankBlockEntity::new)
        .validBlocks(VoltaicBlocks.RESISTOR_BANK)
        .register();

    public static final BlockEntityEntry<ThermopileBlockEntity> THERMOPILE = REGISTRATE
        .blockEntity("thermopile", ThermopileBlockEntity::new)
        .validBlocks(VoltaicBlocks.THERMOPILE)
        .register();

    public static final BlockEntityEntry<ElectricHeaterBlockEntity> ELECTRIC_HEATER = REGISTRATE
        .blockEntity("electric_heater", ElectricHeaterBlockEntity::new)
        .validBlocks(VoltaicBlocks.ELECTRIC_HEATER)
        .register();

    public static final BlockEntityEntry<MeterBlockEntity> METER = REGISTRATE
        .blockEntity("meter", MeterBlockEntity::new)
        .validBlocks(VoltaicBlocks.AMMETER, VoltaicBlocks.VOLTMETER, VoltaicBlocks.FREQUENCY_METER)
        .renderer(() -> MeterRenderer::new)
        .register();

    public static final BlockEntityEntry<ElectrodeBlockEntity> ELECTRODES = REGISTRATE
        .blockEntity("electrodes", ElectrodeBlockEntity::new)
        .validBlocks(VoltaicBlocks.ELECTRODES)
        .register();

    public static final BlockEntityEntry<LegacyMachineBlockEntity> LEGACY_REFINERY = REGISTRATE
        .blockEntity("electrolytic_refinery", LegacyMachineBlockEntity::new)
        .validBlocks(VoltaicBlocks.ELECTROLYTIC_REFINERY)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.radio.LoopAerialBlockEntity> LOOP_AERIAL =
        REGISTRATE.blockEntity("loop_aerial", io.github.bernasdzn.voltaic.content.radio.LoopAerialBlockEntity::new)
            .validBlocks(VoltaicBlocks.LOOP_AERIAL)
            .renderer(() -> io.github.bernasdzn.voltaic.client.render.LoopAerialRenderer::new)
            .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.telegraph.TapeTransmitterBlockEntity> TAPE_TRANSMITTER =
        REGISTRATE.blockEntity("tape_transmitter", io.github.bernasdzn.voltaic.content.telegraph.TapeTransmitterBlockEntity::new)
            .validBlocks(VoltaicBlocks.TAPE_TRANSMITTER)
            .renderer(() -> io.github.bernasdzn.voltaic.client.render.TelegraphRenderer::tapeTransmitter)
            .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.repair.RepairOrderBlockEntity> REPAIR_ORDER =
        REGISTRATE.blockEntity("repair_order", io.github.bernasdzn.voltaic.content.repair.RepairOrderBlockEntity::new)
            .validBlocks(VoltaicBlocks.REPAIR_ORDER)
            .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.recorder.TapeRecorderBlockEntity> TAPE_RECORDER =
        REGISTRATE.blockEntity("tape_recorder", io.github.bernasdzn.voltaic.content.recorder.TapeRecorderBlockEntity::new)
            .validBlocks(VoltaicBlocks.TAPE_RECORDER)
            .renderer(() -> io.github.bernasdzn.voltaic.client.render.TapeRecorderRenderer::new)
            .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.telegraph.MorseRegisterBlockEntity> MORSE_REGISTER =
        REGISTRATE.blockEntity("morse_register", io.github.bernasdzn.voltaic.content.telegraph.MorseRegisterBlockEntity::new)
            .validBlocks(VoltaicBlocks.MORSE_REGISTER)
            .renderer(() -> io.github.bernasdzn.voltaic.client.render.TelegraphRenderer::morseRegister)
            .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.radio.HornSpeakerBlockEntity> HORN_SPEAKER =
        REGISTRATE.blockEntity("horn_speaker", io.github.bernasdzn.voltaic.content.radio.HornSpeakerBlockEntity::new)
            .validBlocks(VoltaicBlocks.HORN_SPEAKER)
            .register();

    public static final BlockEntityEntry<LampBlockEntity> LAMP = REGISTRATE
        .blockEntity("incandescent_lamp", LampBlockEntity::new)
        .validBlocks(VoltaicBlocks.INCANDESCENT_LAMP)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.magnet.ElectromagnetBlockEntity> ELECTROMAGNET =
        REGISTRATE.blockEntity("electromagnet", io.github.bernasdzn.voltaic.content.magnet.ElectromagnetBlockEntity::new)
            .validBlocks(VoltaicBlocks.ELECTROMAGNET)
            .renderer(() -> io.github.bernasdzn.voltaic.client.render.MagnetRenderer::new)
            .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.magnet.LiftingMagnetBlockEntity> LIFTING_MAGNET =
        REGISTRATE.blockEntity("lifting_magnet", io.github.bernasdzn.voltaic.content.magnet.LiftingMagnetBlockEntity::new)
            .validBlocks(VoltaicBlocks.LIFTING_MAGNET)
            .renderer(() -> io.github.bernasdzn.voltaic.client.render.MagnetRenderer::new)
            .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.meter.WattHourMeterBlockEntity> WATT_HOUR_METER =
        REGISTRATE.blockEntity("watt_hour_meter", io.github.bernasdzn.voltaic.content.meter.WattHourMeterBlockEntity::new)
            .validBlocks(VoltaicBlocks.WATT_HOUR_METER)
            .renderer(() -> io.github.bernasdzn.voltaic.client.render.WattHourMeterRenderer::new)
            .register();

    public static final BlockEntityEntry<LedPilotLightBlockEntity> LED_PILOT_LIGHT = REGISTRATE
        .blockEntity("led_pilot_light", LedPilotLightBlockEntity::new)
        .validBlocks(VoltaicBlocks.LED_PILOT_LIGHT)
        .register();

    public static final BlockEntityEntry<KnifeSwitchBlockEntity> KNIFE_SWITCH = REGISTRATE
        .blockEntity("knife_switch", KnifeSwitchBlockEntity::new)
        .validBlocks(VoltaicBlocks.KNIFE_SWITCH)
        .renderer(() -> KnifeSwitchRenderer::new)
        .register();

    public static final BlockEntityEntry<WireConnectorBlockEntity> WIRE_CONNECTOR = REGISTRATE
        .blockEntity("wire_connector", WireConnectorBlockEntity::new)
        .validBlocks(VoltaicBlocks.WIRE_CONNECTOR)
        .register();

    public static final BlockEntityEntry<WireConnectorBlockEntity> CATENARY_BRACKET = REGISTRATE
        .blockEntity("catenary_bracket", WireConnectorBlockEntity::new)
        .validBlocks(VoltaicBlocks.CATENARY_BRACKET)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.railway.RailBondBlockEntity> RAIL_BOND = REGISTRATE
        .blockEntity("rail_bond", io.github.bernasdzn.voltaic.content.railway.RailBondBlockEntity::new)
        .validBlocks(VoltaicBlocks.RAIL_BOND)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.railway.GuidewayConnectorBlockEntity> MAGLEV_TRACK_CONNECTOR = REGISTRATE
        .blockEntity("maglev_track_connector", io.github.bernasdzn.voltaic.content.railway.GuidewayConnectorBlockEntity::new)
        .validBlocks(VoltaicBlocks.MAGLEV_TRACK_CONNECTOR)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.railway.GuidewayStationBlockEntity> MAGLEV_POWER_STATION = REGISTRATE
        .blockEntity("maglev_power_station", io.github.bernasdzn.voltaic.content.railway.GuidewayStationBlockEntity::new)
        .validBlocks(VoltaicBlocks.MAGLEV_POWER_STATION)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.railway.MaglevBogeyBlock.Entity> MAGLEV_BOGEY = REGISTRATE
        .blockEntity("maglev_bogey", io.github.bernasdzn.voltaic.content.railway.MaglevBogeyBlock.Entity::new)
        .visual(() -> com.simibubi.create.content.trains.bogey.BogeyBlockEntityVisual::new, false)
        .validBlocks(VoltaicBlocks.MAGLEV_BOGEY)
        .renderer(() -> com.simibubi.create.content.trains.bogey.BogeyBlockEntityRenderer::new)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.railway.PantographBlockEntity> PANTOGRAPH = REGISTRATE
        .blockEntity("pantograph", io.github.bernasdzn.voltaic.content.railway.PantographBlockEntity::new)
        .validBlocks(VoltaicBlocks.PANTOGRAPH)
        .renderer(() -> io.github.bernasdzn.voltaic.client.render.PantographRenderer::new)
        .register();

    public static final BlockEntityEntry<WireConnectorBlockEntity> RADIO_JUNCTION = REGISTRATE
        .<WireConnectorBlockEntity>blockEntity("radio_junction", (type, pos, state) ->
            state.getBlock() instanceof io.github.bernasdzn.voltaic.content.radio.RadioJunctionBlock j && j.isEarthStake()
                ? (WireConnectorBlockEntity) new io.github.bernasdzn.voltaic.content.earthing.EarthStakeBlockEntity(type, pos, state)
                : new WireConnectorBlockEntity(type, pos, state))
        .validBlocks(VoltaicBlocks.AERIAL_INSULATOR, VoltaicBlocks.EARTH_STAKE)
        .register();

    public static final BlockEntityEntry<SynchroscopeBlockEntity> SYNCHROSCOPE = REGISTRATE
        .blockEntity("synchroscope", SynchroscopeBlockEntity::new)
        .validBlocks(VoltaicBlocks.SYNCHROSCOPE)
        .renderer(() -> SynchroscopeRenderer::new)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.scope.OscilloscopeBlockEntity> OSCILLOSCOPE =
        REGISTRATE.blockEntity("oscilloscope", io.github.bernasdzn.voltaic.content.scope.OscilloscopeBlockEntity::new)
            .validBlocks(VoltaicBlocks.OSCILLOSCOPE)
            .renderer(() -> io.github.bernasdzn.voltaic.client.render.OscilloscopeRenderer::new)
            .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.earthing.EarthLeakageBreakerBlockEntity>
        EARTH_LEAKAGE_BREAKER = REGISTRATE
        .blockEntity("earth_leakage_breaker", io.github.bernasdzn.voltaic.content.earthing.EarthLeakageBreakerBlockEntity::new)
        .validBlocks(VoltaicBlocks.EARTH_LEAKAGE_BREAKER)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.telephone.TelephoneBlockEntity> TELEPHONE =
        REGISTRATE.blockEntity("telephone", io.github.bernasdzn.voltaic.content.telephone.TelephoneBlockEntity::new)
            .validBlocks(VoltaicBlocks.TELEPHONE)
            .renderer(() -> io.github.bernasdzn.voltaic.client.render.TelephoneRenderer::new)
            .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.television.CameraBlockEntity> TELEVISION_CAMERA =
        REGISTRATE.blockEntity("television_camera", io.github.bernasdzn.voltaic.content.television.CameraBlockEntity::new)
            .validBlocks(VoltaicBlocks.TELEVISION_CAMERA)
            .renderer(() -> io.github.bernasdzn.voltaic.client.television.CameraRenderer::new)
            .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.television.TransmitterBlockEntity> TELEVISION_TRANSMITTER =
        REGISTRATE.blockEntity("television_transmitter", io.github.bernasdzn.voltaic.content.television.TransmitterBlockEntity::new)
            .validBlocks(VoltaicBlocks.TELEVISION_TRANSMITTER)
            .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.television.AerialBlockEntity> TELEVISION_AERIAL =
        REGISTRATE.blockEntity("television_aerial", io.github.bernasdzn.voltaic.content.television.AerialBlockEntity::new)
            .validBlocks(VoltaicBlocks.TELEVISION_AERIAL)
            .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.television.SetBlockEntity> TELEVISION_SET =
        REGISTRATE.blockEntity("television_set", io.github.bernasdzn.voltaic.content.television.SetBlockEntity::new)
            .validBlocks(VoltaicBlocks.TELEVISION_SET)
            .renderer(() -> io.github.bernasdzn.voltaic.client.television.SetRenderer::new)
            .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.telephone.LineSelectorBlockEntity> LINE_SELECTOR =
        REGISTRATE.blockEntity("line_selector", io.github.bernasdzn.voltaic.content.telephone.LineSelectorBlockEntity::new)
            .validBlocks(VoltaicBlocks.LINE_SELECTOR)
            .renderer(() -> io.github.bernasdzn.voltaic.client.render.LineSelectorRenderer::new)
            .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.surge.SurgeArresterBlockEntity> SURGE_ARRESTER =
        REGISTRATE.blockEntity("surge_arrester", io.github.bernasdzn.voltaic.content.surge.SurgeArresterBlockEntity::new)
            .validBlocks(VoltaicBlocks.SURGE_ARRESTER)
            .renderer(() -> io.github.bernasdzn.voltaic.client.render.SurgeArresterRenderer::new)
            .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.fieldcontrol.VoltageRegulatorBlockEntity> VOLTAGE_REGULATOR =
        REGISTRATE.blockEntity("voltage_regulator", io.github.bernasdzn.voltaic.content.fieldcontrol.VoltageRegulatorBlockEntity::new)
            .validBlocks(VoltaicBlocks.VOLTAGE_REGULATOR)
            .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.fieldcontrol.FieldControllerBlockEntity> FIELD_CONTROLLER =
        REGISTRATE.blockEntity("field_controller", io.github.bernasdzn.voltaic.content.fieldcontrol.FieldControllerBlockEntity::new)
            .validBlocks(VoltaicBlocks.FIELD_CONTROLLER)
            .register();

    public static final BlockEntityEntry<CircuitBreakerBlockEntity> CIRCUIT_BREAKER = REGISTRATE
        .blockEntity("circuit_breaker", CircuitBreakerBlockEntity::new)
        .validBlocks(VoltaicBlocks.CIRCUIT_BREAKER)
        .renderer(() -> CircuitBreakerRenderer::new)
        .register();

    public static final BlockEntityEntry<InductionMotorBlockEntity> INDUCTION_MOTOR = REGISTRATE
        .blockEntity("induction_motor", InductionMotorBlockEntity::new)
        .validBlocks(VoltaicBlocks.INDUCTION_MOTOR)
        .renderer(() -> RotorRenderer::inductionMotor)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.solar.SolarPanelBlockEntity> SOLAR_PANEL = REGISTRATE
        .blockEntity("solar_panel", io.github.bernasdzn.voltaic.content.solar.SolarPanelBlockEntity::new)
        .validBlocks(VoltaicBlocks.SOLAR_PANEL, VoltaicBlocks.SUN_TRACKER)
        .renderer(() -> io.github.bernasdzn.voltaic.client.render.SunTrackerRenderer::new)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.control.OutstationBlockEntity> OUTSTATION = REGISTRATE
        .blockEntity("outstation", io.github.bernasdzn.voltaic.content.control.OutstationBlockEntity::new)
        .validBlocks(VoltaicBlocks.OUTSTATION)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.control.ControlCabinetBlockEntity> CONTROL_CABINET = REGISTRATE
        .blockEntity("control_cabinet", io.github.bernasdzn.voltaic.content.control.ControlCabinetBlockEntity::new)
        .validBlocks(VoltaicBlocks.CONTROL_CABINET)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.control.MimicBoardBlockEntity> MIMIC_BOARD = REGISTRATE
        .blockEntity("mimic_board", io.github.bernasdzn.voltaic.content.control.MimicBoardBlockEntity::new)
        .validBlocks(VoltaicBlocks.MIMIC_BOARD)
        .renderer(() -> io.github.bernasdzn.voltaic.client.control.MimicBoardRenderer::new)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.solar.SolarChargerBlockEntity> SOLAR_CHARGER = REGISTRATE
        .blockEntity("solar_charger", io.github.bernasdzn.voltaic.content.solar.SolarChargerBlockEntity::new)
        .validBlocks(VoltaicBlocks.SOLAR_CHARGER)
        .renderer(() -> io.github.bernasdzn.voltaic.client.render.SolarChargerRenderer::new)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.inverter.ConverterBlockEntity> CONVERTER = REGISTRATE
        .blockEntity("converter", io.github.bernasdzn.voltaic.content.inverter.ConverterBlockEntity::new)
        .validBlocks(VoltaicBlocks.INVERTER, VoltaicBlocks.MOTOR_DRIVE)
        .renderer(() -> io.github.bernasdzn.voltaic.client.render.ConverterRenderer::new)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.inverter.ThreePhaseMotorBlockEntity> THREE_PHASE_MOTOR = REGISTRATE
        .blockEntity("three_phase_motor", io.github.bernasdzn.voltaic.content.inverter.ThreePhaseMotorBlockEntity::new)
        .validBlocks(VoltaicBlocks.THREE_PHASE_MOTOR)
        .renderer(() -> RotorRenderer::threePhaseMotor)
        .register();

    public static final BlockEntityEntry<RectifierBlockEntity> RECTIFIER = REGISTRATE
        .blockEntity("rectifier", RectifierBlockEntity::new)
        .validBlocks(VoltaicBlocks.RECTIFIER)
        .register();

    public static final BlockEntityEntry<PowerTransformerBlockEntity> POWER_TRANSFORMER = REGISTRATE
        .blockEntity("power_transformer", PowerTransformerBlockEntity::new)
        .validBlocks(VoltaicBlocks.POWER_TRANSFORMER)
        .renderer(() -> PowerTransformerRenderer::new)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.tesla.TeslaCoilBlockEntity> TESLA_COIL = REGISTRATE
        .blockEntity("tesla_coil", io.github.bernasdzn.voltaic.content.tesla.TeslaCoilBlockEntity::new)
        .validBlocks(VoltaicBlocks.TESLA_COIL)
        .renderer(() -> io.github.bernasdzn.voltaic.client.tesla.TeslaCoilRenderer::new)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.tesla.ReceivingCoilBlockEntity> RECEIVING_COIL = REGISTRATE
        .blockEntity("receiving_coil", io.github.bernasdzn.voltaic.content.tesla.ReceivingCoilBlockEntity::new)
        .validBlocks(VoltaicBlocks.RECEIVING_COIL)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.tesla.DischargeTubeBlockEntity> DISCHARGE_TUBE = REGISTRATE
        .blockEntity("discharge_tube", io.github.bernasdzn.voltaic.content.tesla.DischargeTubeBlockEntity::new)
        .validBlocks(VoltaicBlocks.DISCHARGE_TUBE)
        .register();

    public static final BlockEntityEntry<AlternatorBlockEntity> ALTERNATOR = REGISTRATE
        .blockEntity("alternator", AlternatorBlockEntity::new)
        .validBlocks(VoltaicBlocks.ALTERNATOR)
        .renderer(() -> RotorRenderer::alternator)
        .register();

    public static final BlockEntityEntry<ArcFurnaceBlockEntity> ARC_FURNACE = REGISTRATE
        .blockEntity("arc_furnace", ArcFurnaceBlockEntity::new)
        .validBlocks(VoltaicBlocks.ARC_FURNACE)
        .renderer(() -> ArcFurnaceRenderer::new)
        .register();

    public static final BlockEntityEntry<RelayBlockEntity> RELAY = REGISTRATE
        .blockEntity("relay", RelayBlockEntity::new)
        .validBlocks(VoltaicBlocks.RELAY, VoltaicBlocks.CONTACTOR)
        .register();

    public static final BlockEntityEntry<SolenoidSwitchBlockEntity> SOLENOID_SWITCH = REGISTRATE
        .blockEntity("solenoid_switch", SolenoidSwitchBlockEntity::new)
        .validBlocks(VoltaicBlocks.SOLENOID_SWITCH)
        .register();

    public static final BlockEntityEntry<CncRouterBlockEntity> CNC_ROUTER = REGISTRATE
        .blockEntity("cnc_router", CncRouterBlockEntity::new)
        .validBlocks(VoltaicBlocks.CNC_ROUTER)
        .renderer(() -> FabMachineRenderer::cncRouter)
        .register();

    public static final BlockEntityEntry<LegacyMachineBlockEntity> LEGACY_LAMINATOR = REGISTRATE
        .blockEntity("laminator", LegacyMachineBlockEntity::new)
        .validBlocks(VoltaicBlocks.LAMINATOR)
        .register();

    public static final BlockEntityEntry<UvExposureBlockEntity> UV_EXPOSURE_UNIT = REGISTRATE
        .blockEntity("uv_exposure_unit", UvExposureBlockEntity::new)
        .validBlocks(VoltaicBlocks.UV_EXPOSURE_UNIT)
        .renderer(() -> FabMachineRenderer::uvExposure)
        .register();

    public static final BlockEntityEntry<LegacyMachineBlockEntity> LEGACY_PROCESS_TANK = REGISTRATE
        .blockEntity("process_tank", LegacyMachineBlockEntity::new)
        .validBlocks(VoltaicBlocks.PROCESS_TANK)
        .register();

    public static final BlockEntityEntry<LegacyMachineBlockEntity> LEGACY_SCREEN_PRINTER = REGISTRATE
        .blockEntity("screen_printer", LegacyMachineBlockEntity::new)
        .validBlocks(VoltaicBlocks.SCREEN_PRINTER)
        .register();

    public static final BlockEntityEntry<AssemblyBenchBlockEntity> ASSEMBLY_BENCH = REGISTRATE
        .blockEntity("assembly_bench", AssemblyBenchBlockEntity::new)
        .validBlocks(VoltaicBlocks.ASSEMBLY_BENCH)
        .renderer(() -> FabMachineRenderer::assemblyBench)
        .register();

    public static final BlockEntityEntry<TestFixtureBlockEntity> TEST_FIXTURE = REGISTRATE
        .blockEntity("test_fixture", TestFixtureBlockEntity::new)
        .validBlocks(VoltaicBlocks.TEST_FIXTURE)
        .renderer(() -> FabMachineRenderer::testFixture)
        .register();

    public static final BlockEntityEntry<CapacitorBankBlockEntity> CAPACITOR_BANK = REGISTRATE
        .blockEntity("capacitor_bank", CapacitorBankBlockEntity::new)
        .validBlocks(VoltaicBlocks.CAPACITOR_BANK)
        .register();

    public static final BlockEntityEntry<CreativeSourceBlockEntity> CREATIVE_SOURCE = REGISTRATE
        .blockEntity("creative_source", CreativeSourceBlockEntity::new)
        .validBlocks(VoltaicBlocks.CREATIVE_FUNCTION_GENERATOR, VoltaicBlocks.CREATIVE_DC_SOURCE,
            VoltaicBlocks.CREATIVE_AC_SOURCE, VoltaicBlocks.CREATIVE_THREE_PHASE_SOURCE,
            VoltaicBlocks.CREATIVE_CURRENT_SOURCE, VoltaicBlocks.CREATIVE_ELECTRONIC_LOAD,
            VoltaicBlocks.CREATIVE_RF_GENERATOR)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.nuclear.ReactorVesselBlockEntity> REACTOR_VESSEL = REGISTRATE
        .blockEntity("reactor_vessel", io.github.bernasdzn.voltaic.content.nuclear.ReactorVesselBlockEntity::new)
        .validBlocks(VoltaicBlocks.REACTOR_VESSEL)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.nuclear.ReactorPortBlockEntity> REACTOR_PORT = REGISTRATE
        .blockEntity("reactor_port", io.github.bernasdzn.voltaic.content.nuclear.ReactorPortBlockEntity::new)
        .validBlocks(VoltaicBlocks.REACTOR_SHELL)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.nuclear.RodDriveBlockEntity> ROD_DRIVE = REGISTRATE
        .blockEntity("rod_drive", io.github.bernasdzn.voltaic.content.nuclear.RodDriveBlockEntity::new)
        .validBlocks(VoltaicBlocks.ROD_DRIVE)
        .renderer(() -> io.github.bernasdzn.voltaic.client.nuclear.RodDriveRenderer::new)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.nuclear.ReactorGaugeBlockEntity> REACTOR_GAUGE = REGISTRATE
        .blockEntity("reactor_gauge", io.github.bernasdzn.voltaic.content.nuclear.ReactorGaugeBlockEntity::new)
        .validBlocks(VoltaicBlocks.REACTOR_GAUGE)
        .renderer(() -> io.github.bernasdzn.voltaic.client.nuclear.ReactorGaugeRenderer::new)
        .register();

    public static final BlockEntityEntry<io.github.bernasdzn.voltaic.content.nuclear.HeatExchangerBlockEntity> HEAT_EXCHANGER = REGISTRATE
        .blockEntity("heat_exchanger", io.github.bernasdzn.voltaic.content.nuclear.HeatExchangerBlockEntity::new)
        .validBlocks(VoltaicBlocks.HEAT_EXCHANGER)
        .register();

    private VoltaicBlockEntityTypes() {}

    static void register() {}
}
