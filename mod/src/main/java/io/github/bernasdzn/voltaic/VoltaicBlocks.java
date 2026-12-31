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

import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBlockItem;
import com.tterrag.registrate.util.nullness.NonNullBiFunction;
import io.github.bernasdzn.voltaic.content.bus.BackplaneBlock;
import io.github.bernasdzn.voltaic.content.bus.BusDuctBlock;
import io.github.bernasdzn.voltaic.content.bus.KeyboardBlock;
import io.github.bernasdzn.voltaic.content.bus.LedScreenBlock;
import io.github.bernasdzn.voltaic.content.board.CardFrameBlock;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlock;
import io.github.bernasdzn.voltaic.content.board.CreativePcbTableBlock;
import io.github.bernasdzn.voltaic.content.board.DraftingTableBlock;
import io.github.bernasdzn.voltaic.content.board.fab.CncRouterBlock;
import io.github.bernasdzn.voltaic.content.bus.LinkPortBlock;
import io.github.bernasdzn.voltaic.content.bus.MagneticDrumBlock;
import io.github.bernasdzn.voltaic.content.bus.MagneticDrumItem;
import io.github.bernasdzn.voltaic.content.bus.MeterPortBlock;
import io.github.bernasdzn.voltaic.content.bus.NetworkPortBlock;
import io.github.bernasdzn.voltaic.content.bus.PortBlock;
import io.github.bernasdzn.voltaic.content.bus.StockPortBlock;
import io.github.bernasdzn.voltaic.content.capacitor.CapacitorBankBlock;
import io.github.bernasdzn.voltaic.content.creative.CreativeFunctionGeneratorBlock;
import io.github.bernasdzn.voltaic.content.creative.CreativeKind;
import io.github.bernasdzn.voltaic.content.creative.CreativeSourceBlock;
import com.tterrag.registrate.util.nullness.NonNullFunction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import io.github.bernasdzn.voltaic.content.board.fab.TestFixtureBlock;
import io.github.bernasdzn.voltaic.content.board.fab.AssemblyBenchBlock;
import io.github.bernasdzn.voltaic.content.board.fab.UvExposureBlock;
import static com.simibubi.create.foundation.data.TagGen.axeOrPickaxe;
import static com.simibubi.create.foundation.data.TagGen.pickaxeOnly;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.simibubi.create.foundation.data.SharedProperties;
import com.tterrag.registrate.util.entry.BlockEntry;
import io.github.bernasdzn.voltaic.content.acmachines.InductionMotorBlock;
import io.github.bernasdzn.voltaic.content.acmachines.RectifierBlock;
import io.github.bernasdzn.voltaic.content.arcfurnace.ArcFurnaceBlock;
import io.github.bernasdzn.voltaic.content.alternator.AlternatorBlock;
import io.github.bernasdzn.voltaic.content.battery.BatteryBlock;
import io.github.bernasdzn.voltaic.content.transformer.PowerTransformerBlock;
import io.github.bernasdzn.voltaic.content.dynamo.DynamoBlock;
import io.github.bernasdzn.voltaic.content.dynamo.StationDynamoBlock;
import io.github.bernasdzn.voltaic.content.multiblock.RaisedMachineItem;
import io.github.bernasdzn.voltaic.content.fuse.FuseBoxBlock;
import io.github.bernasdzn.voltaic.content.motor.DcMotorBlock;
import io.github.bernasdzn.voltaic.content.heater.ElectricHeaterBlock;
import io.github.bernasdzn.voltaic.content.thermopile.ThermopileBlock;
import io.github.bernasdzn.voltaic.content.thermopile.ThermopileItem;
import io.github.bernasdzn.voltaic.content.lamp.LampBlock;
import io.github.bernasdzn.voltaic.content.lamp.LedPilotLightBlock;
import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import io.github.bernasdzn.voltaic.content.electrolysis.ElectrodeBlock;
import io.github.bernasdzn.voltaic.content.legacy.LegacyMachineBlock;
import io.github.bernasdzn.voltaic.content.meter.MeterBlock;
import io.github.bernasdzn.voltaic.content.switchboard.CircuitBreakerBlock;
import io.github.bernasdzn.voltaic.content.switchboard.RelayBlock;
import io.github.bernasdzn.voltaic.content.switchboard.SolenoidSwitchBlock;
import io.github.bernasdzn.voltaic.content.switchboard.SynchroscopeBlock;
import io.github.bernasdzn.voltaic.solver.grid.device.MeterDevice;
import io.github.bernasdzn.voltaic.content.resistor.ResistorBankBlock;
import io.github.bernasdzn.voltaic.content.switches.KnifeSwitchBlock;
import io.github.bernasdzn.voltaic.content.wire.WireConnectorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/**
 * Block registrations. Blockstates, models, loot tables and names are
 * hand-written resources, so the Registrate datagen callbacks are no-ops.
 */
public final class VoltaicBlocks {
    private static final CreateRegistrate REGISTRATE = Voltaic.registrate();

    public static final BlockEntry<DynamoBlock> DYNAMO = REGISTRATE.block("dynamo", DynamoBlock::new)
        .initialProperties(SharedProperties::stone)
        .properties(p -> p.mapColor(MapColor.COLOR_GREEN).noOcclusion().sound(SoundType.NETHERITE_BLOCK))
        .transform(pickaxeOnly())
        .blockstate((c, p) -> {})
        .item().model((c, p) -> {}).build()
        .register();

    public static final BlockEntry<DcMotorBlock> DC_MOTOR = REGISTRATE.block("dc_motor", DcMotorBlock::new)
        .initialProperties(SharedProperties::stone)
        .properties(p -> p.mapColor(MapColor.COLOR_GREEN).noOcclusion().sound(SoundType.NETHERITE_BLOCK))
        .transform(pickaxeOnly())
        .blockstate((c, p) -> {})
        .item().model((c, p) -> {}).build()
        .register();

    public static final BlockEntry<BatteryBlock> LEAD_ACID_BATTERY =
        REGISTRATE.block("lead_acid_battery", p -> new BatteryBlock(p, BatteryBlock.LEAD_ACID))
            .initialProperties(SharedProperties::wooden)
            .properties(p -> p.mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD))
            .transform(axeOrPickaxe())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<BatteryBlock> NICKEL_IRON_BATTERY =
        REGISTRATE.block("nickel_iron_battery", p -> new BatteryBlock(p, BatteryBlock.NICKEL_IRON))
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(2.0f).sound(SoundType.METAL))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<FuseBoxBlock> FUSE_BOX = REGISTRATE.block("fuse_box", FuseBoxBlock::new)
        .initialProperties(SharedProperties::softMetal)
        .properties(p -> p.mapColor(MapColor.COLOR_BLACK).noOcclusion().strength(2.0f).sound(SoundType.METAL))
        .transform(pickaxeOnly())
        .blockstate((c, p) -> {})
        .item().model((c, p) -> {}).build()
        .register();

    public static final BlockEntry<ResistorBankBlock> RESISTOR_BANK =
        REGISTRATE.block("resistor_bank", ResistorBankBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_GRAY).noOcclusion().strength(2.0f).sound(SoundType.METAL)
                .lightLevel(s -> s.getValue(ResistorBankBlock.HOT) ? 7 : 0))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<ThermopileBlock> THERMOPILE =
        REGISTRATE.block("thermopile", ThermopileBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.STONE).noOcclusion().strength(2.0f).sound(SoundType.METAL))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item(ThermopileItem::new).model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<ElectricHeaterBlock> ELECTRIC_HEATER =
        REGISTRATE.block("electric_heater", ElectricHeaterBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_BLACK).noOcclusion().strength(2.0f).sound(SoundType.METAL)
                .lightLevel(s -> switch (s.getValue(BlazeBurnerBlock.HEAT_LEVEL)) {
                    case SEETHING -> 12;
                    case KINDLED, FADING -> 8;
                    default -> 0;
                }))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<MeterBlock> AMMETER = meter("ammeter", MeterDevice.Kind.AMMETER);
    public static final BlockEntry<MeterBlock> VOLTMETER = meter("voltmeter", MeterDevice.Kind.VOLTMETER);
    public static final BlockEntry<MeterBlock> FREQUENCY_METER = meter("frequency_meter", MeterDevice.Kind.FREQUENCY);

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.meter.WattHourMeterBlock> WATT_HOUR_METER =
        REGISTRATE.block("watt_hour_meter", io.github.bernasdzn.voltaic.content.meter.WattHourMeterBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.TERRACOTTA_YELLOW).noOcclusion().strength(1.5f).sound(SoundType.METAL))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<SynchroscopeBlock> SYNCHROSCOPE =
        REGISTRATE.block("synchroscope", SynchroscopeBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_BLACK).noOcclusion().strength(1.0f).sound(SoundType.LANTERN))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.fieldcontrol.VoltageRegulatorBlock> VOLTAGE_REGULATOR =
        REGISTRATE.block("voltage_regulator", io.github.bernasdzn.voltaic.content.fieldcontrol.VoltageRegulatorBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_ORANGE).noOcclusion().strength(1.5f).sound(SoundType.METAL))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.fieldcontrol.FieldControllerBlock> FIELD_CONTROLLER =
        REGISTRATE.block("field_controller", io.github.bernasdzn.voltaic.content.fieldcontrol.FieldControllerBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_ORANGE).noOcclusion().strength(2.0f).sound(SoundType.METAL))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<CircuitBreakerBlock> CIRCUIT_BREAKER =
        REGISTRATE.block("circuit_breaker", CircuitBreakerBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.COLOR_GRAY).noOcclusion().strength(2.0f).sound(SoundType.STONE))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.scope.OscilloscopeBlock> OSCILLOSCOPE =
        REGISTRATE.block("oscilloscope", io.github.bernasdzn.voltaic.content.scope.OscilloscopeBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.TERRACOTTA_YELLOW).noOcclusion().strength(1.5f)
                .sound(SoundType.METAL).lightLevel(s -> 3))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    /** Found in the world, on machines that want repairing. */
    public static final BlockEntry<io.github.bernasdzn.voltaic.content.repair.RepairOrderBlock> REPAIR_ORDER =
        REGISTRATE.block("repair_order", io.github.bernasdzn.voltaic.content.repair.RepairOrderBlock::new)
            .initialProperties(() -> net.minecraft.world.level.block.Blocks.OAK_PLANKS)
            .properties(p -> p.mapColor(MapColor.WOOD).noOcclusion().strength(1.0f).sound(SoundType.WOOD)
                .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY).noLootTable())
            .blockstate((c, p) -> {})
            .register();

    private static BlockEntry<MeterBlock> meter(String name, MeterDevice.Kind kind) {
        return REGISTRATE.block(name, p -> new MeterBlock(p, kind))
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_BLACK).noOcclusion().strength(1.0f).sound(SoundType.LANTERN))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();
    }

    public static final BlockEntry<MachineFrameBlock> MACHINE_FRAME =
        REGISTRATE.block("machine_frame", MachineFrameBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.noOcclusion().noLootTable().strength(2.0f).sound(SoundType.METAL)
                .isViewBlocking((s, l, pos) -> false).isSuffocating((s, l, pos) -> false))
            .blockstate((c, p) -> {})
            .register();

    /** Removed: Create does this job now. Kept so old worlds load; turns into its Create replacement. */
    public static final BlockEntry<LegacyMachineBlock> ELECTROLYTIC_REFINERY =
        REGISTRATE.block("electrolytic_refinery", p -> new LegacyMachineBlock(p, LegacyMachineBlock.Kind.ELECTROLYTIC_REFINERY))
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.noOcclusion().noLootTable().strength(1.0f))
            .blockstate((c, p) -> {})
            .register();

    public static final BlockEntry<ElectrodeBlock> ELECTRODES =
        REGISTRATE.block("electrodes", ElectrodeBlock::new)
            .initialProperties(SharedProperties::copperMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_ORANGE).noOcclusion().strength(2.0f).sound(SoundType.COPPER))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<StationDynamoBlock> STATION_DYNAMO =
        REGISTRATE.block("station_dynamo", StationDynamoBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.COLOR_GREEN).noOcclusion().strength(4.0f)
                .sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item(RaisedMachineItem::new).model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<InductionMotorBlock> INDUCTION_MOTOR =
        REGISTRATE.block("induction_motor", InductionMotorBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.COLOR_LIGHT_BLUE).noOcclusion().sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.solar.SolarPanelBlock> SOLAR_PANEL =
        REGISTRATE.block("solar_panel", io.github.bernasdzn.voltaic.content.solar.SolarPanelBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_BLUE).noOcclusion().strength(2.0f).sound(SoundType.METAL))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.solar.SunTrackerBlock> SUN_TRACKER =
        REGISTRATE.block("sun_tracker", io.github.bernasdzn.voltaic.content.solar.SunTrackerBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_BLUE).noOcclusion().strength(2.0f).sound(SoundType.METAL))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.control.OutstationBlock> OUTSTATION =
        REGISTRATE.block("outstation", io.github.bernasdzn.voltaic.content.control.OutstationBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(1.5f).sound(SoundType.NETHERITE_BLOCK)
                .lightLevel(s -> s.getValue(io.github.bernasdzn.voltaic.content.control.OutstationBlock.LIT) ? 3 : 0))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.control.ControlCabinetBlock> CONTROL_CABINET =
        REGISTRATE.block("control_cabinet", io.github.bernasdzn.voltaic.content.control.ControlCabinetBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(1.5f).sound(SoundType.NETHERITE_BLOCK)
                .lightLevel(s -> s.getValue(io.github.bernasdzn.voltaic.content.control.ControlCabinetBlock.LAMP) == io.github.bernasdzn.voltaic.content.control.ControlCabinetBlock.Lamp.OFF ? 0 : 5))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.control.MimicBoardBlock> MIMIC_BOARD =
        REGISTRATE.block("mimic_board", io.github.bernasdzn.voltaic.content.control.MimicBoardBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(1.5f).sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.solar.SolarChargerBlock> SOLAR_CHARGER =
        REGISTRATE.block("solar_charger", io.github.bernasdzn.voltaic.content.solar.SolarChargerBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(2.0f).sound(SoundType.NETHERITE_BLOCK)
                .lightLevel(s -> s.getValue(io.github.bernasdzn.voltaic.content.inverter.ConverterBlock.LAMP)
                    == io.github.bernasdzn.voltaic.content.inverter.ConverterBlock.Lamp.OFF ? 0 : 4))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.inverter.InverterBlock> INVERTER =
        REGISTRATE.block("inverter", io.github.bernasdzn.voltaic.content.inverter.InverterBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(3.0f).sound(SoundType.NETHERITE_BLOCK)
                .lightLevel(s -> s.getValue(io.github.bernasdzn.voltaic.content.inverter.ConverterBlock.LAMP)
                    == io.github.bernasdzn.voltaic.content.inverter.ConverterBlock.Lamp.OFF ? 0 : 4))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.inverter.MotorDriveBlock> MOTOR_DRIVE =
        REGISTRATE.block("motor_drive", io.github.bernasdzn.voltaic.content.inverter.MotorDriveBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(3.0f).sound(SoundType.NETHERITE_BLOCK)
                .lightLevel(s -> s.getValue(io.github.bernasdzn.voltaic.content.inverter.ConverterBlock.LAMP)
                    == io.github.bernasdzn.voltaic.content.inverter.ConverterBlock.Lamp.OFF ? 0 : 4))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.inverter.ThreePhaseMotorBlock> THREE_PHASE_MOTOR =
        REGISTRATE.block("three_phase_motor", io.github.bernasdzn.voltaic.content.inverter.ThreePhaseMotorBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.COLOR_LIGHT_BLUE).noOcclusion().sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<RectifierBlock> RECTIFIER =
        REGISTRATE.block("rectifier", RectifierBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_PURPLE).noOcclusion().strength(2.0f).sound(SoundType.GLASS)
                .lightLevel(s -> s.getValue(RectifierBlock.LIT) ? 9 : 0))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<ArcFurnaceBlock> ARC_FURNACE =
        REGISTRATE.block("arc_furnace", ArcFurnaceBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.COLOR_GRAY).noOcclusion().strength(5.0f)
                .sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> s.getValue(ArcFurnaceBlock.LIT) ? 13 : 0))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<PowerTransformerBlock> POWER_TRANSFORMER =
        REGISTRATE.block("power_transformer", PowerTransformerBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.COLOR_GREEN).noOcclusion().strength(4.0f)
                .sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.tesla.TeslaCoilBlock> TESLA_COIL =
        REGISTRATE.block("tesla_coil", io.github.bernasdzn.voltaic.content.tesla.TeslaCoilBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(4.0f).sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item(io.github.bernasdzn.voltaic.content.tesla.TeslaCoilItem::new).model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.tesla.SecondaryWindingBlock> SECONDARY_WINDING =
        REGISTRATE.block("secondary_winding", io.github.bernasdzn.voltaic.content.tesla.SecondaryWindingBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_ORANGE).noOcclusion().strength(1.5f).sound(SoundType.COPPER))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.tesla.ToroidBlock> TOROID =
        REGISTRATE.block("toroid", io.github.bernasdzn.voltaic.content.tesla.ToroidBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(1.5f).sound(SoundType.METAL)
                .lightLevel(s -> s.getValue(io.github.bernasdzn.voltaic.content.tesla.ToroidBlock.LIT) ? 14 : 0))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.tesla.ReceivingCoilBlock> RECEIVING_COIL =
        REGISTRATE.block("receiving_coil", io.github.bernasdzn.voltaic.content.tesla.ReceivingCoilBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(3.0f).sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.tesla.DischargeTubeBlock> DISCHARGE_TUBE =
        REGISTRATE.block("discharge_tube", io.github.bernasdzn.voltaic.content.tesla.DischargeTubeBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.NONE).noOcclusion().strength(0.3f).sound(SoundType.GLASS)
                .lightLevel(s -> 2 * s.getValue(io.github.bernasdzn.voltaic.content.tesla.DischargeTubeBlock.GLOW)))
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<AlternatorBlock> ALTERNATOR =
        REGISTRATE.block("alternator", AlternatorBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.COLOR_LIGHT_BLUE).noOcclusion().strength(4.0f)
                .sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item(RaisedMachineItem::new).model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<LampBlock> INCANDESCENT_LAMP =
        REGISTRATE.block("incandescent_lamp", LampBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.noOcclusion().strength(0.5f).sound(SoundType.LANTERN)
                .lightLevel(s -> s.getValue(LampBlock.LIGHT)))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.magnet.ElectromagnetBlock> ELECTROMAGNET =
        REGISTRATE.block("electromagnet", io.github.bernasdzn.voltaic.content.magnet.ElectromagnetBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_GRAY).noOcclusion().strength(5.0f, 6.0f).sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.magnet.LiftingMagnetBlock> LIFTING_MAGNET =
        REGISTRATE.block("lifting_magnet", io.github.bernasdzn.voltaic.content.magnet.LiftingMagnetBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_GRAY).noOcclusion().strength(5.0f, 6.0f).sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<LedPilotLightBlock> LED_PILOT_LIGHT =
        REGISTRATE.block("led_pilot_light", LedPilotLightBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.noOcclusion().strength(0.5f).sound(SoundType.LANTERN)
                .lightLevel(s -> s.getValue(LedPilotLightBlock.LIGHT)))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<KnifeSwitchBlock> KNIFE_SWITCH =
        REGISTRATE.block("knife_switch", KnifeSwitchBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.noOcclusion().strength(1.0f).sound(SoundType.STONE))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<WireConnectorBlock> WIRE_CONNECTOR =
        REGISTRATE.block("wire_connector", WireConnectorBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.noOcclusion().strength(0.8f).sound(SoundType.DECORATED_POT))
            .transform(axeOrPickaxe())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    // ---- railway ----

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.railway.CatenaryBracketBlock> CATENARY_BRACKET =
        REGISTRATE.block("catenary_bracket", io.github.bernasdzn.voltaic.content.railway.CatenaryBracketBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(1.5f).sound(SoundType.LANTERN))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.railway.RailBondBlock> RAIL_BOND =
        REGISTRATE.block("rail_bond", io.github.bernasdzn.voltaic.content.railway.RailBondBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(1.5f).sound(SoundType.COPPER))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.railway.PantographBlock> PANTOGRAPH =
        REGISTRATE.block("pantograph", io.github.bernasdzn.voltaic.content.railway.PantographBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(2.0f).sound(SoundType.LANTERN))
            .transform(pickaxeOnly())
            .onRegister(b -> com.simibubi.create.api.behaviour.movement.MovementBehaviour.REGISTRY.register(b,
                new io.github.bernasdzn.voltaic.content.railway.PantographMovement()))
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.railway.TractionMotorBlock> TRACTION_MOTOR =
        REGISTRATE.block("traction_motor", io.github.bernasdzn.voltaic.content.railway.TractionMotorBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(3.0f).sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<com.simibubi.create.content.trains.track.TrackBlock> MAGLEV_TRACK =
        REGISTRATE.block("maglev_track", io.github.bernasdzn.voltaic.content.railway.MaglevTrackBlock.MATERIAL::createBlock)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.METAL).strength(0.8f).sound(SoundType.COPPER).noOcclusion().forceSolidOn())
            .transform(pickaxeOnly())
            .clientExtension(() -> () -> new com.simibubi.create.content.trains.track.TrackBlock.RenderProperties())
            .onRegister(CreateRegistrate.blockModel(() -> com.simibubi.create.content.trains.track.TrackModel::new))
            .blockstate((c, p) -> {})
            .item(com.simibubi.create.content.trains.track.TrackBlockItem::new).model((c, p) -> {}).build()
            .register();

    /** Made on the track, from train casing. */
    public static final BlockEntry<io.github.bernasdzn.voltaic.content.railway.MaglevBogeyBlock> MAGLEV_BOGEY =
        REGISTRATE.block("maglev_bogey", io.github.bernasdzn.voltaic.content.railway.MaglevBogeyBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.PODZOL).sound(SoundType.NETHERITE_BLOCK).noOcclusion())
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.railway.GuidewayStationBlock> MAGLEV_POWER_STATION =
        REGISTRATE.block("maglev_power_station", io.github.bernasdzn.voltaic.content.railway.GuidewayStationBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(3.0f).sound(SoundType.NETHERITE_BLOCK)
                .lightLevel(s -> s.getValue(io.github.bernasdzn.voltaic.content.railway.GuidewayStationBlock.LIT) ? 5 : 0))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.railway.GuidewayConnectorBlock> MAGLEV_TRACK_CONNECTOR =
        REGISTRATE.block("maglev_track_connector", io.github.bernasdzn.voltaic.content.railway.GuidewayConnectorBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(2.0f).sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    // ---- radio ----

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.radio.AerialMastBlock> AERIAL_MAST =
        REGISTRATE.block("aerial_mast", io.github.bernasdzn.voltaic.content.radio.AerialMastBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(1.5f).sound(SoundType.LANTERN))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.radio.RadioJunctionBlock> AERIAL_INSULATOR =
        REGISTRATE.block("aerial_insulator", io.github.bernasdzn.voltaic.content.radio.RadioJunctionBlock::insulator)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.noOcclusion().strength(0.8f).sound(SoundType.DECORATED_POT))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.radio.LoopAerialBlock> LOOP_AERIAL =
        REGISTRATE.block("loop_aerial", io.github.bernasdzn.voltaic.content.radio.LoopAerialBlock::new)
            .initialProperties(SharedProperties::wooden)
            .properties(p -> p.mapColor(MapColor.WOOD).noOcclusion().strength(1.5f).sound(SoundType.WOOD))
            .transform(axeOrPickaxe())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.telegraph.TapeTransmitterBlock> TAPE_TRANSMITTER =
        REGISTRATE.block("tape_transmitter", io.github.bernasdzn.voltaic.content.telegraph.TapeTransmitterBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.STONE).noOcclusion().strength(1.5f))
            .transform(axeOrPickaxe())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.recorder.TapeRecorderBlock> TAPE_RECORDER =
        REGISTRATE.block("tape_recorder", io.github.bernasdzn.voltaic.content.recorder.TapeRecorderBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.STONE).noOcclusion().strength(1.5f))
            .transform(axeOrPickaxe())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.telegraph.MorseRegisterBlock> MORSE_REGISTER =
        REGISTRATE.block("morse_register", io.github.bernasdzn.voltaic.content.telegraph.MorseRegisterBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.STONE).noOcclusion().strength(1.5f))
            .transform(axeOrPickaxe())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.radio.HornSpeakerBlock> HORN_SPEAKER =
        REGISTRATE.block("horn_speaker", io.github.bernasdzn.voltaic.content.radio.HornSpeakerBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_YELLOW).noOcclusion().strength(1.5f).sound(SoundType.COPPER))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.earthing.EarthLeakageBreakerBlock> EARTH_LEAKAGE_BREAKER =
        REGISTRATE.block("earth_leakage_breaker", io.github.bernasdzn.voltaic.content.earthing.EarthLeakageBreakerBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.COLOR_GRAY).noOcclusion().strength(2.0f).sound(SoundType.STONE))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.telephone.TelephoneBlock> TELEPHONE =
        REGISTRATE.block("telephone", io.github.bernasdzn.voltaic.content.telephone.TelephoneBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.COLOR_BLACK).noOcclusion().strength(1.5f).sound(SoundType.WOOD))
            .transform(axeOrPickaxe())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.telephone.LineSelectorBlock> LINE_SELECTOR =
        REGISTRATE.block("line_selector", io.github.bernasdzn.voltaic.content.telephone.LineSelectorBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.COLOR_YELLOW).noOcclusion().strength(1.5f).sound(SoundType.COPPER))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.television.CameraBlock> TELEVISION_CAMERA =
        REGISTRATE.block("television_camera", io.github.bernasdzn.voltaic.content.television.CameraBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.COLOR_GRAY).noOcclusion().strength(2.0f).sound(SoundType.COPPER))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.television.TransmitterBlock> TELEVISION_TRANSMITTER =
        REGISTRATE.block("television_transmitter", io.github.bernasdzn.voltaic.content.television.TransmitterBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.COLOR_YELLOW).noOcclusion().strength(2.5f).sound(SoundType.COPPER))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.television.AerialBlock> TELEVISION_AERIAL =
        REGISTRATE.block("television_aerial", io.github.bernasdzn.voltaic.content.television.AerialBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(1.5f).sound(SoundType.COPPER))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.television.SetBlock> TELEVISION_SET =
        REGISTRATE.block("television_set", io.github.bernasdzn.voltaic.content.television.SetBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.WOOD).noOcclusion().strength(2.0f).sound(SoundType.WOOD)
                .lightLevel(s -> s.getValue(io.github.bernasdzn.voltaic.content.television.SetBlock.LIT) ? 7 : 0))
            .transform(axeOrPickaxe())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.surge.SurgeArresterBlock> SURGE_ARRESTER =
        REGISTRATE.block("surge_arrester", io.github.bernasdzn.voltaic.content.surge.SurgeArresterBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.COLOR_GRAY).noOcclusion().strength(2.0f).sound(SoundType.STONE))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.radio.RadioJunctionBlock> EARTH_STAKE =
        REGISTRATE.block("earth_stake", io.github.bernasdzn.voltaic.content.radio.RadioJunctionBlock::earthStake)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_ORANGE).noOcclusion().strength(1.0f).sound(SoundType.COPPER))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<RelayBlock> RELAY =
        REGISTRATE.block("relay", RelayBlock::relay)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.COLOR_GRAY).noOcclusion().strength(1.0f).sound(SoundType.STONE))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<RelayBlock> CONTACTOR =
        REGISTRATE.block("contactor", RelayBlock::contactor)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.COLOR_GRAY).noOcclusion().strength(2.0f).sound(SoundType.STONE))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<SolenoidSwitchBlock> SOLENOID_SWITCH =
        REGISTRATE.block("solenoid_switch", SolenoidSwitchBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.COLOR_GRAY).noOcclusion().strength(1.0f).sound(SoundType.STONE))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    /** Retired: old frames turn into placed boards when they load (see CardFrameBlockEntity). */
    public static final BlockEntry<CardFrameBlock> CARD_FRAME =
        REGISTRATE.block("card_frame", CardFrameBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_BLACK).noOcclusion().strength(2.0f).sound(SoundType.METAL))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).removeTab(VoltaicCreativeTabs.MAIN.getKey()).build()
            .register();

    /** A finished circuit card laid in the world. It has no item of its own: the card is its item. */
    public static final BlockEntry<CircuitBoardBlock> CIRCUIT_BOARD =
        REGISTRATE.block("circuit_board", CircuitBoardBlock::new)
            .initialProperties(SharedProperties::wooden)
            .properties(p -> p.mapColor(MapColor.COLOR_GREEN).noOcclusion().strength(0.5f).sound(SoundType.WOOD)
                .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY))
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .register();

    // ---- computers ----

    public static final BlockEntry<BackplaneBlock> BACKPLANE =
        REGISTRATE.block("backplane", BackplaneBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.TERRACOTTA_BROWN).strength(1.5f))
            .transform(axeOrPickaxe())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<BusDuctBlock> BUS_DUCT =
        REGISTRATE.block("bus_duct", BusDuctBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.TERRACOTTA_BROWN).noOcclusion().strength(1.0f))
            .transform(axeOrPickaxe())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<LedScreenBlock> LED_SCREEN =
        REGISTRATE.block("led_screen", LedScreenBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_BLACK).strength(1.5f))
            .transform(axeOrPickaxe())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<KeyboardBlock> KEYBOARD =
        REGISTRATE.block("keyboard", KeyboardBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.TERRACOTTA_BROWN).noOcclusion().strength(1.0f))
            .transform(axeOrPickaxe())
            .blockstate((c, p) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<MeterPortBlock> METER_PORT = port("meter_port", MeterPortBlock::new, BlockItem::new);
    public static final BlockEntry<LinkPortBlock> LINK_PORT = port("link_port", LinkPortBlock::new, BlockItem::new);
    public static final BlockEntry<StockPortBlock> STOCK_PORT = port("stock_port", StockPortBlock::new, LogisticallyLinkedBlockItem::new);

    public static final BlockEntry<NetworkPortBlock> NETWORK_PORT = port("network_port", NetworkPortBlock::new, BlockItem::new);

    public static final BlockEntry<MagneticDrumBlock> MAGNETIC_DRUM =
        REGISTRATE.block("magnetic_drum", MagneticDrumBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.TERRACOTTA_BROWN).noOcclusion().strength(1.5f))
            .transform(axeOrPickaxe())
            .blockstate((c, p) -> {})
            .item(MagneticDrumItem::new).model((c, p) -> {}).build()
            .register();

    private static <B extends PortBlock<?>> BlockEntry<B> port(String name, NonNullFunction<BlockBehaviour.Properties, B> make,
        NonNullBiFunction<? super B, Item.Properties, ? extends BlockItem> item) {
        return REGISTRATE.block(name, make)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.TERRACOTTA_BROWN).strength(1.5f))
            .transform(axeOrPickaxe())
            .blockstate((c, p) -> {})
            .item(item).model((c, p) -> {}).build()
            .register();
    }

    public static final BlockEntry<DraftingTableBlock> DRAFTING_TABLE =
        REGISTRATE.block("drafting_table", DraftingTableBlock::new)
            .initialProperties(SharedProperties::wooden)
            .properties(p -> p.mapColor(MapColor.WOOD).noOcclusion().strength(2.0f).sound(SoundType.WOOD))
            .transform(axeOrPickaxe())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<CreativePcbTableBlock> CREATIVE_PCB_TABLE =
        REGISTRATE.block("creative_pcb_table", CreativePcbTableBlock::new)
            .initialProperties(SharedProperties::wooden)
            .properties(p -> p.mapColor(MapColor.COLOR_PURPLE).noOcclusion().strength(2.0f).sound(SoundType.WOOD))
            .transform(axeOrPickaxe())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<CncRouterBlock> CNC_ROUTER =
        REGISTRATE.block("cnc_router", CncRouterBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(3.0f).sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    /** Removed: Create does this job now. Kept so old worlds load; turns into its Create replacement. */
    public static final BlockEntry<LegacyMachineBlock> LAMINATOR =
        REGISTRATE.block("laminator", p -> new LegacyMachineBlock(p, LegacyMachineBlock.Kind.LAMINATOR))
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.noOcclusion().noLootTable().strength(1.0f))
            .blockstate((c, p) -> {})
            .register();

    public static final BlockEntry<UvExposureBlock> UV_EXPOSURE_UNIT =
        REGISTRATE.block("uv_exposure_unit", UvExposureBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_GRAY).noOcclusion().strength(2.0f).sound(SoundType.METAL)
                .lightLevel(s -> s.getValue(UvExposureBlock.LIT) ? 7 : 0))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    /** Removed: Create does this job now. Kept so old worlds load; turns into its Create replacement. */
    public static final BlockEntry<LegacyMachineBlock> PROCESS_TANK =
        REGISTRATE.block("process_tank", p -> new LegacyMachineBlock(p, LegacyMachineBlock.Kind.PROCESS_TANK))
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.noOcclusion().noLootTable().strength(1.0f))
            .blockstate((c, p) -> {})
            .register();

    /** Removed: Create does this job now. Kept so old worlds load; turns into its Create replacement. */
    public static final BlockEntry<LegacyMachineBlock> SCREEN_PRINTER =
        REGISTRATE.block("screen_printer", p -> new LegacyMachineBlock(p, LegacyMachineBlock.Kind.SCREEN_PRINTER))
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.noOcclusion().noLootTable().strength(1.0f))
            .blockstate((c, p) -> {})
            .register();

    public static final BlockEntry<AssemblyBenchBlock> ASSEMBLY_BENCH =
        REGISTRATE.block("assembly_bench", AssemblyBenchBlock::new)
            .initialProperties(SharedProperties::wooden)
            .properties(p -> p.mapColor(MapColor.WOOD).noOcclusion().strength(2.5f).sound(SoundType.WOOD))
            .transform(axeOrPickaxe())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<TestFixtureBlock> TEST_FIXTURE =
        REGISTRATE.block("test_fixture", TestFixtureBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_GREEN).noOcclusion().strength(2.5f).sound(SoundType.METAL)
                .lightLevel(s -> s.getValue(TestFixtureBlock.RESULT) == TestFixtureBlock.Result.NONE ? 0 : 4))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<CapacitorBankBlock> CAPACITOR_BANK =
        REGISTRATE.block("capacitor_bank", CapacitorBankBlock::new)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_GRAY).noOcclusion().strength(3.0f).sound(SoundType.METAL))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    // ---- creative test instruments (creative tab only, no recipes) ------------------------

    public static final BlockEntry<CreativeFunctionGeneratorBlock> CREATIVE_FUNCTION_GENERATOR =
        creative("creative_function_generator", CreativeFunctionGeneratorBlock::new);
    public static final BlockEntry<CreativeSourceBlock> CREATIVE_DC_SOURCE =
        creative(CreativeKind.DC_SOURCE);
    public static final BlockEntry<CreativeSourceBlock> CREATIVE_AC_SOURCE =
        creative(CreativeKind.AC_SOURCE);
    public static final BlockEntry<CreativeSourceBlock> CREATIVE_THREE_PHASE_SOURCE =
        creative(CreativeKind.THREE_PHASE_SOURCE);
    public static final BlockEntry<CreativeSourceBlock> CREATIVE_CURRENT_SOURCE =
        creative(CreativeKind.CURRENT_SOURCE);
    public static final BlockEntry<CreativeSourceBlock> CREATIVE_ELECTRONIC_LOAD =
        creative(CreativeKind.ELECTRONIC_LOAD);
    public static final BlockEntry<CreativeSourceBlock> CREATIVE_RF_GENERATOR =
        creative(CreativeKind.RF_GENERATOR);

    private static BlockEntry<CreativeSourceBlock> creative(CreativeKind kind) {
        return creative(kind.id(), p -> new CreativeSourceBlock(p, kind));
    }

    private static <B extends CreativeSourceBlock> BlockEntry<B> creative(String name,
                                                                         NonNullFunction<BlockBehaviour.Properties, B> factory) {
        return REGISTRATE.block(name, factory)
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.mapColor(MapColor.COLOR_MAGENTA).noOcclusion().strength(1.5f).sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().properties(p -> p.rarity(Rarity.EPIC)).model((c, p) -> {}).build()
            .register();
    }

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.nuclear.ReactorVesselBlock> REACTOR_VESSEL =
        REGISTRATE.block("reactor_vessel", io.github.bernasdzn.voltaic.content.nuclear.ReactorVesselBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(8.0f, 1200.0f).sound(SoundType.NETHERITE_BLOCK).requiresCorrectToolForDrops())
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item(RaisedMachineItem::new).model((c, p) -> {}).build()
            .register();

    /** The rest of a reactor vessel, round its middle. */
    public static final BlockEntry<io.github.bernasdzn.voltaic.content.nuclear.ReactorShellBlock> REACTOR_SHELL =
        REGISTRATE.block("reactor_shell", io.github.bernasdzn.voltaic.content.nuclear.ReactorShellBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(8.0f, 1200.0f).sound(SoundType.NETHERITE_BLOCK).requiresCorrectToolForDrops().noLootTable())
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.nuclear.RodDriveBlock> ROD_DRIVE =
        REGISTRATE.block("rod_drive", io.github.bernasdzn.voltaic.content.nuclear.RodDriveBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(3.0f, 12.0f).sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.nuclear.ReactorGaugeBlock> REACTOR_GAUGE =
        REGISTRATE.block("reactor_gauge", io.github.bernasdzn.voltaic.content.nuclear.ReactorGaugeBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(2.0f, 6.0f).sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.nuclear.HeatExchangerBlock> HEAT_EXCHANGER =
        REGISTRATE.block("heat_exchanger", io.github.bernasdzn.voltaic.content.nuclear.HeatExchangerBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.METAL).noOcclusion().strength(3.0f, 12.0f).sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<io.github.bernasdzn.voltaic.content.nuclear.CoriumBlock> CORIUM =
        REGISTRATE.block("corium", io.github.bernasdzn.voltaic.content.nuclear.CoriumBlock::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.COLOR_ORANGE).strength(50.0f, 1200.0f).requiresCorrectToolForDrops().noLootTable().sound(SoundType.BASALT).lightLevel(io.github.bernasdzn.voltaic.content.nuclear.CoriumBlock::light).isValidSpawn((s, l, q, e) -> false))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .register();

    public static final BlockEntry<net.minecraft.world.level.block.Block> URANIUM_ORE =
        REGISTRATE.block("uranium_ore", net.minecraft.world.level.block.Block::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(3.0f, 3.0f).sound(SoundType.STONE))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    public static final BlockEntry<net.minecraft.world.level.block.Block> DEEPSLATE_URANIUM_ORE =
        REGISTRATE.block("deepslate_uranium_ore", net.minecraft.world.level.block.Block::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.DEEPSLATE).requiresCorrectToolForDrops().strength(4.5f, 3.0f).sound(SoundType.DEEPSLATE))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    /** Heavier than lead, and in the way of all that comes out of a reactor. */
    public static final BlockEntry<net.minecraft.world.level.block.Block> DEPLETED_URANIUM_BLOCK =
        REGISTRATE.block("depleted_uranium_block", net.minecraft.world.level.block.Block::new)
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.COLOR_GRAY).requiresCorrectToolForDrops().strength(6.0f, 30.0f).sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .blockstate((c, p) -> {})
            .loot((lt, b) -> {})
            .item().model((c, p) -> {}).build()
            .register();

    private VoltaicBlocks() {}

    static void register() {
        // loads the class so the entries above are registered
    }
}
