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
package io.github.bernasdzn.voltaic.compat.create;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.boiler.BoilerHeater;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.behaviour.display.DisplayTarget;
import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.api.schematic.requirement.SchematicRequirementRegistries;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointType;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import io.github.bernasdzn.voltaic.content.nuclear.HeatExchangerBlockEntity;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.grid.Readout;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Hooks into Create's own systems: Display Link sources for every measuring block, and a
 * mechanical arm interaction point for every Voltaic block that takes or gives items.
 */
public final class CreateCompat {
    private CreateCompat() {}

    private static final DeferredRegister<DisplaySource> SOURCES =
        DeferredRegister.create(CreateRegistries.DISPLAY_SOURCE, Voltaic.MOD_ID);
    private static final DeferredRegister<DisplayTarget> TARGETS =
        DeferredRegister.create(CreateRegistries.DISPLAY_TARGET, Voltaic.MOD_ID);
    private static final DeferredRegister<ArmInteractionPointType> ARM_POINTS =
        DeferredRegister.create(CreateRegistries.ARM_INTERACTION_POINT_TYPE, Voltaic.MOD_ID);

    public static final DeferredHolder<DisplaySource, ElectricalDisplaySources.Reading> VOLTAGE =
        SOURCES.register("voltage", () -> new ElectricalDisplaySources.Reading(Readout::readoutVoltage, "V"));
    public static final DeferredHolder<DisplaySource, ElectricalDisplaySources.Reading> CURRENT =
        SOURCES.register("current", () -> new ElectricalDisplaySources.Reading(Readout::readoutCurrent, "A"));
    public static final DeferredHolder<DisplaySource, ElectricalDisplaySources.Reading> POWER =
        SOURCES.register("power", () -> new ElectricalDisplaySources.Reading(Readout::readoutPower, "W"));
    public static final DeferredHolder<DisplaySource, ElectricalDisplaySources.Reading> FREQUENCY =
        SOURCES.register("frequency", () -> new ElectricalDisplaySources.Reading(Readout::readoutFrequency, "Hz"));
    public static final DeferredHolder<DisplaySource, ElectricalDisplaySources.Energy> ENERGY =
        SOURCES.register("energy", ElectricalDisplaySources.Energy::new);
    public static final DeferredHolder<DisplaySource, ElectricalDisplaySources.Gauge> REACTOR_GAUGE =
        SOURCES.register("reactor_gauge", ElectricalDisplaySources.Gauge::new);
    public static final DeferredHolder<DisplaySource, ElectricalDisplaySources.BatteryCharge> BATTERY_CHARGE =
        SOURCES.register("battery_charge", ElectricalDisplaySources.BatteryCharge::new);

    public static final DeferredHolder<DisplayTarget, MeterPortTarget> METER_PORT = TARGETS.register("meter_port", MeterPortTarget::new);

    public static final DeferredHolder<ArmInteractionPointType, MachineArmPoint> MACHINE =
        ARM_POINTS.register("machine", MachineArmPoint::new);

    public static void register(IEventBus modBus) {
        SOURCES.register(modBus);
        TARGETS.register(modBus);
        ARM_POINTS.register(modBus);
        modBus.addListener(CreateCompat::setup);
    }

    private static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            DisplayTarget.BY_BLOCK_ENTITY.register(VoltaicBlockEntityTypes.METER_PORT.get(), METER_PORT.get());
            // the shaft a steam engine turns has no item of its own, so schematicannons left it out, and the engine stood still
            Block driven = AllBlocks.POWERED_SHAFT.get();
            if (SchematicRequirementRegistries.BLOCKS.get(driven) == null) {
                SchematicRequirementRegistries.BLOCKS.register(driven,
                    (state, be) -> new ItemRequirement(ItemRequirement.ItemUseType.CONSUME, AllBlocks.SHAFT.asStack()));
            }
            BoilerHeater.REGISTRY.register(VoltaicBlocks.HEAT_EXCHANGER.get(), HeatExchangerBlockEntity::heat);
            // volts, amps and watts for everything that carries current
            for (Supplier<? extends BlockEntityType<?>> type : List.<Supplier<? extends BlockEntityType<?>>>of(
                VoltaicBlockEntityTypes.DYNAMO, VoltaicBlockEntityTypes.STATION_DYNAMO, VoltaicBlockEntityTypes.DC_MOTOR,
                VoltaicBlockEntityTypes.THERMOPILE, VoltaicBlockEntityTypes.SOLAR_PANEL, VoltaicBlockEntityTypes.SOLAR_CHARGER,
                VoltaicBlockEntityTypes.BATTERY, VoltaicBlockEntityTypes.RESISTOR_BANK,
                VoltaicBlockEntityTypes.ELECTRIC_HEATER, VoltaicBlockEntityTypes.ELECTRODES, VoltaicBlockEntityTypes.LAMP,
                VoltaicBlockEntityTypes.KNIFE_SWITCH, VoltaicBlockEntityTypes.CIRCUIT_BREAKER,
                VoltaicBlockEntityTypes.SOLENOID_SWITCH, VoltaicBlockEntityTypes.ARC_FURNACE,
                VoltaicBlockEntityTypes.INDUCTION_MOTOR, VoltaicBlockEntityTypes.THREE_PHASE_MOTOR,
                VoltaicBlockEntityTypes.CONVERTER, VoltaicBlockEntityTypes.ALTERNATOR,
                VoltaicBlockEntityTypes.ELECTROMAGNET, VoltaicBlockEntityTypes.LIFTING_MAGNET, VoltaicBlockEntityTypes.ROD_DRIVE,
                VoltaicBlockEntityTypes.LED_PILOT_LIGHT, VoltaicBlockEntityTypes.HORN_SPEAKER,
                VoltaicBlockEntityTypes.CREATIVE_SOURCE)) {
                DisplaySource.BY_BLOCK_ENTITY.add(type.get(), VOLTAGE.get());
                DisplaySource.BY_BLOCK_ENTITY.add(type.get(), CURRENT.get());
                DisplaySource.BY_BLOCK_ENTITY.add(type.get(), POWER.get());
            }
            DisplaySource.BY_BLOCK_ENTITY.add(VoltaicBlockEntityTypes.ALTERNATOR.get(), FREQUENCY.get());
            DisplaySource.BY_BLOCK_ENTITY.add(VoltaicBlockEntityTypes.CREATIVE_SOURCE.get(), FREQUENCY.get());
            DisplaySource.BY_BLOCK_ENTITY.add(VoltaicBlockEntityTypes.CONVERTER.get(), FREQUENCY.get());
            DisplaySource.BY_BLOCK_ENTITY.add(VoltaicBlockEntityTypes.THREE_PHASE_MOTOR.get(), FREQUENCY.get());
            // what leaks past it, the current it trips on
            DisplaySource.BY_BLOCK_ENTITY.add(VoltaicBlockEntityTypes.EARTH_LEAKAGE_BREAKER.get(), CURRENT.get());
            DisplaySource.BY_BLOCK_ENTITY.add(VoltaicBlockEntityTypes.REACTOR_GAUGE.get(), REACTOR_GAUGE.get());
            DisplaySource.BY_BLOCK_ENTITY.add(VoltaicBlockEntityTypes.BATTERY.get(), BATTERY_CHARGE.get());
            DisplaySource.BY_BLOCK_ENTITY.add(VoltaicBlockEntityTypes.CAPACITOR_BANK.get(), VOLTAGE.get());
            DisplaySource.BY_BLOCK_ENTITY.add(VoltaicBlockEntityTypes.TEST_FIXTURE.get(), VOLTAGE.get());
            DisplaySource.BY_BLOCK_ENTITY.add(VoltaicBlockEntityTypes.UV_EXPOSURE_UNIT.get(), VOLTAGE.get());
            DisplaySource.BY_BLOCK_ENTITY.add(VoltaicBlockEntityTypes.UV_EXPOSURE_UNIT.get(), POWER.get());
            // each meter shows what it measures
            DisplaySource.BY_BLOCK.add(VoltaicBlocks.VOLTMETER.get(), VOLTAGE.get());
            DisplaySource.BY_BLOCK.add(VoltaicBlocks.AMMETER.get(), CURRENT.get());
            DisplaySource.BY_BLOCK.add(VoltaicBlocks.FREQUENCY_METER.get(), FREQUENCY.get());
            // the watt-hour meter: its register first, then what flows through it now
            DisplaySource.BY_BLOCK.add(VoltaicBlocks.WATT_HOUR_METER.get(), ENERGY.get());
            DisplaySource.BY_BLOCK.add(VoltaicBlocks.WATT_HOUR_METER.get(), POWER.get());
            DisplaySource.BY_BLOCK.add(VoltaicBlocks.WATT_HOUR_METER.get(), VOLTAGE.get());
            DisplaySource.BY_BLOCK.add(VoltaicBlocks.WATT_HOUR_METER.get(), CURRENT.get());
        });
    }

    /**
     * Any Voltaic block with an item handler: the fabrication machines, the refinery and arc
     * furnace (and every part of their frames), the fuse box and the card frame. The arm
     * uses the same handler funnels do, so it puts in only what the block accepts and takes
     * out only what is finished.
     */
    public static class MachineArmPoint extends ArmInteractionPointType {
        @Override
        public boolean canCreatePoint(Level level, BlockPos pos, BlockState state) {
            return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(Voltaic.MOD_ID)
                && level.getCapability(Capabilities.ItemHandler.BLOCK, pos, state, null, null) != null;
        }

        @Override
        public ArmInteractionPoint createPoint(Level level, BlockPos pos, BlockState state) {
            return new ArmInteractionPoint(this, level, pos, state);
        }
    }
}
