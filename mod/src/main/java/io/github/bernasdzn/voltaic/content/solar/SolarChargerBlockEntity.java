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
package io.github.bernasdzn.voltaic.content.solar;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.content.inverter.ConverterBlock;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarChargerLink;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarChargerLink.Status;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** The knob of a solar charger, and what its window shows. */
public class SolarChargerBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    private final ReadingNews news = new ReadingNews(this, 5);
    /** Volts at which it stops charging a 120 V battery. */
    private double charge = 132;
    private int comparator;
    // synced to the client
    private Status status = Status.DARK;
    private float panelVolts, panelAmps, volts, amps, watts, ceiling;
    private boolean floats;

    public SolarChargerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
        apply(); // a printed one's new device doesn't know its setting
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    double charge() {
        return charge;
    }

    void setCharge(double volts) {
        charge = volts;
        apply();
        setChanged();
        sendData();
    }

    int comparator() {
        return comparator;
    }

    private void apply() {
        if (GridBlockEntityHelper.device(this) instanceof SolarChargerLink.PanelSide side) {
            command(side.link(), charge, level.hasNeighborSignal(worldPosition));
        }
    }

    /** Tells the two devices what the knob and the redstone say. */
    public static void command(SolarChargerLink link, double charge, boolean off) {
        link.batterySide().setChargeVolts(charge / 120);
        link.batterySide().setOn(!off);
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide || !(GridBlockEntityHelper.device(this) instanceof SolarChargerLink.PanelSide side)) {
            return;
        }
        apply();
        CompoundTag t = new CompoundTag();
        readings(side.link(), t);
        readReadings(t);
        ConverterBlock.Lamp lamp = SolarChargerBlock.lamp(status), was = getBlockState().getValue(SolarChargerBlock.LAMP);
        if (lamp != was) {
            level.setBlock(worldPosition, getBlockState().setValue(SolarChargerBlock.LAMP, lamp), Block.UPDATE_ALL);
            if (lamp == ConverterBlock.Lamp.ON || was == ConverterBlock.Lamp.ON) {
                level.playSound(null, worldPosition, SoundEvents.COMPARATOR_CLICK, SoundSource.BLOCKS, 0.2f, lamp == ConverterBlock.Lamp.ON ? 1 : 0.8f);
            }
        }
        int says = (int) Math.min(15, Math.round(15 * side.link().batterySide().load()));
        if (says != comparator) {
            comparator = says;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        if (news.due()) {
            sendData();
        }
    }

    /** What a client is told. */
    public static void readings(SolarChargerLink link, CompoundTag tag) {
        tag.putInt("Status", link.status().ordinal());
        tag.putFloat("PanelV", (float) link.panelSide().volts());
        tag.putFloat("PanelI", (float) link.panelSide().amps());
        tag.putFloat("V", (float) link.batterySide().volts());
        tag.putFloat("I", (float) link.batterySide().amps());
        tag.putFloat("W", (float) link.batterySide().watts());
        tag.putFloat("Top", (float) link.batterySide().ceiling());
        tag.putBoolean("Floats", link.batterySide().floats());
    }

    private void readReadings(CompoundTag tag) {
        Status[] all = Status.values();
        status = all[Math.floorMod(tag.getInt("Status"), all.length)];
        panelVolts = tag.getFloat("PanelV");
        panelAmps = tag.getFloat("PanelI");
        volts = tag.getFloat("V");
        amps = tag.getFloat("I");
        watts = tag.getFloat("W");
        ceiling = tag.getFloat("Top");
        floats = tag.getBoolean("Floats");
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putDouble("Charge", charge);
        if (clientPacket) {
            tag.putInt("Status", status.ordinal());
            tag.putFloat("PanelV", panelVolts);
            tag.putFloat("PanelI", panelAmps);
            tag.putFloat("V", volts);
            tag.putFloat("I", amps);
            tag.putFloat("W", watts);
            tag.putFloat("Top", ceiling);
            tag.putBoolean("Floats", floats);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (tag.contains("Charge")) {
            charge = tag.getDouble("Charge");
        }
        if (clientPacket) {
            readReadings(tag);
        }
    }

    /** The figures in the window, four at most, or null for a dark one: watts, or why there are none. */
    public String figures() {
        return switch (status) {
            case DARK -> null;
            case OFF -> "OFF";
            case OVER_VOLTS -> "HI";
            case SEARCHING -> "----";
            case FULL -> "FULL";
            case CHARGING, LIMITING -> String.valueOf(Math.round(watts));
        };
    }

    public boolean atFault() {
        return status == Status.OVER_VOLTS;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        ChatFormatting colour = switch (status) {
            case DARK -> ChatFormatting.DARK_GRAY;
            case OFF, LIMITING -> ChatFormatting.GOLD;
            case SEARCHING, CHARGING, FULL -> ChatFormatting.GREEN;
            case OVER_VOLTS -> ChatFormatting.RED;
        };
        String key = status == Status.FULL && floats ? "floating" : status.name().toLowerCase(Locale.ROOT);
        line(tooltip, "voltaic.goggles.solar_charger." + key, colour, (int) SolarChargerLink.MOST_VOLTS);
        if (status != Status.DARK) {
            line(tooltip, "voltaic.goggles.solar_charger.panels", ChatFormatting.AQUA, Units.si(panelVolts, "V"), Units.si(Math.abs(panelAmps), "A"),
                Units.si(Math.abs(panelVolts * panelAmps), "W"));
        }
        if (volts > 1) {
            line(tooltip, "voltaic.goggles.solar_charger.battery", ChatFormatting.AQUA, Units.si(volts, "V"), Units.si(amps, "A"), Units.si(watts, "W"));
        }
        line(tooltip, "voltaic.goggles.solar_charger.up_to", ChatFormatting.GRAY, String.format(Locale.ROOT, "%.0f", ceiling));
        return true;
    }

    private static void line(List<Component> tooltip, String key, ChatFormatting colour, Object... args) {
        tooltip.add(Component.literal("     ").append(Component.translatable(key, args).withStyle(colour)));
    }

    @Override
    public float readoutVoltage() {
        return volts;
    }

    @Override
    public float readoutCurrent() {
        return amps;
    }

    @Override
    public float readoutPower() {
        return watts;
    }
}
