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
package io.github.bernasdzn.voltaic.content.magnet;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import io.github.bernasdzn.voltaic.grid.Readout;
import io.github.bernasdzn.voltaic.solver.grid.device.ElectromagnetDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What an {@link ElectromagnetBlock} does in the world: everything a magnet does from the field
 * its device reports is in {@link AbstractMagnetBlockEntity}; this adds the coil's voltage and
 * current, the burnt-out state and the goggles. It is energised from the grid and holds only
 * while it is, so (unlike the {@link LiftingMagnetBlockEntity}) a contraption cannot carry what it
 * holds.
 */
public class ElectromagnetBlockEntity extends AbstractMagnetBlockEntity<ElectromagnetDevice>
    implements IHaveGoggleInformation, Readout {
    // what the goggles show (server figures, sent to the client)
    private float voltage;
    private float current;

    public ElectromagnetBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, ElectromagnetDevice.class);
    }

    @Override
    protected void readDevice(ElectromagnetDevice magnet) {
        voltage = (float) magnet.voltage();
        current = (float) magnet.current();
        BlockState state = getBlockState();
        if (state.getValue(ElectromagnetBlock.BURNT) != burnt) {
            level.setBlock(worldPosition, state.setValue(ElectromagnetBlock.BURNT, burnt), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putFloat("Voltage", voltage);
            tag.putFloat("Current", current);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
        }
    }

    // ---- goggles ------------------------------------------------------------------------

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.electromagnet")));
        Units.addElectricalLines(tooltip, voltage, current);
        if (burnt) {
            tooltip.add(line(Component.translatable("voltaic.goggles.magnet_burnt"), ChatFormatting.RED));
            return true;
        }
        tooltip.add(line(Component.translatable("voltaic.goggles.magnet_temperature",
            String.format(Locale.ROOT, "%.0f", temperature)),
            temperature > 150 ? ChatFormatting.RED : ChatFormatting.GRAY));
        tooltip.add(line(Component.translatable("voltaic.goggles.magnet_field",
            String.format(Locale.ROOT, "%.0f", faceField * 1000)), ChatFormatting.AQUA));
        if (hasLoad) {
            tooltip.add(line(Component.translatable(holds ? "voltaic.goggles.magnet_holds" : "voltaic.goggles.magnet_pulls",
                String.format(Locale.ROOT, "%.1f", pull / 1000)), holds ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        }
        int count = heldCount();
        if (count > 0) {
            tooltip.add(line(Component.translatable("voltaic.goggles.magnet_items", count), ChatFormatting.GRAY));
        }
        return true;
    }

    private static Component line(Component text, ChatFormatting colour) {
        return Component.literal("     ").append(text.copy().withStyle(colour));
    }

    @Override
    public float readoutVoltage() {
        return voltage;
    }

    @Override
    public float readoutCurrent() {
        return current;
    }
}
