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
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.grid.Readout;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.LiftingMagnetDevice;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a {@link LiftingMagnetBlock} does in the world: everything a magnet does at its face is in
 * {@link AbstractMagnetBlockEntity}. This adds what makes it a magnet that can be carried: its
 * state (magnetisation, winding temperature, burnt-out flag) is copied from the device each tick
 * into the block entity's saved data, and written back into a new device when the block is put
 * down where no device exists (a Create contraption setting it down, or a block placed from an
 * item, whose data is the released default). On a normal chunk reload the grid's own saved
 * device is already there and wins.
 */
public class LiftingMagnetBlockEntity extends AbstractMagnetBlockEntity<LiftingMagnetDevice>
    implements IHaveGoggleInformation, Readout {
    // the saved state (server): what a new device starts from
    private double magnetisation = -1;
    private double windingTemperature = LiftingMagnetDevice.AMBIENT;
    private boolean windingsBurnt;

    // what the goggles show (server figures, sent to the client)
    private float voltage;
    private float grabCurrent;
    private float releaseCurrent;

    public LiftingMagnetBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, LiftingMagnetDevice.class);
    }

    /** Whether the AlNiCo is turned to grab: the flag window shows red. */
    public boolean isMagnetised() {
        return magnetisation > 0.5;
    }

    /** Magnetisation of the AlNiCo, -1 (released) to +1 (grabbing), as last read from the device. */
    public double magnetisation() {
        return magnetisation;
    }

    /** Holds the block in front only while it is magnetised and the solved pull beats its weight. */
    @Override
    public boolean holdsBlockInFront() {
        return isMagnetised() && super.holdsBlockInFront();
    }

    @Override
    protected void ensureDevice() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        boolean fresh = LevelGrid.get(server).device(worldPosition) == null;
        Device device = GridBlockEntityHelper.ensureDevice(this);
        if (fresh && device instanceof LiftingMagnetDevice magnet) {
            magnet.restore(magnetisation, windingTemperature, windingsBurnt);
        }
    }

    @Override
    protected void readDevice(LiftingMagnetDevice magnet) {
        magnetisation = magnet.magnetisation();
        windingTemperature = magnet.temperature();
        windingsBurnt = magnet.isBurnt();
        voltage = (float) magnet.peakVoltage();
        grabCurrent = (float) magnet.grabCurrent();
        releaseCurrent = (float) magnet.releaseCurrent();
        BlockState state = getBlockState();
        boolean on = isMagnetised();
        if (state.getValue(LiftingMagnetBlock.BURNT) != burnt || state.getValue(LiftingMagnetBlock.MAGNETIZED) != on) {
            level.setBlock(worldPosition, state.setValue(LiftingMagnetBlock.BURNT, burnt)
                .setValue(LiftingMagnetBlock.MAGNETIZED, on), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putFloat("Voltage", voltage);
            tag.putFloat("GrabCurrent", grabCurrent);
            tag.putFloat("ReleaseCurrent", releaseCurrent);
            tag.putDouble("Magnetisation", magnetisation);
        } else {
            // the device is the truth while it exists (a contraption saves the block just before taking it away)
            if (GridBlockEntityHelper.device(this) instanceof LiftingMagnetDevice magnet) {
                magnetisation = magnet.magnetisation();
                windingTemperature = magnet.temperature();
                windingsBurnt = magnet.isBurnt();
            }
            tag.putDouble("Magnetization", magnetisation);
            tag.putDouble("Temperature", windingTemperature);
            tag.putBoolean("Burnt", windingsBurnt);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            voltage = tag.getFloat("Voltage");
            grabCurrent = tag.getFloat("GrabCurrent");
            releaseCurrent = tag.getFloat("ReleaseCurrent");
            magnetisation = tag.getDouble("Magnetisation");
        } else if (tag.contains("Magnetization")) {
            magnetisation = tag.getDouble("Magnetization");
            windingTemperature = tag.getDouble("Temperature");
            windingsBurnt = tag.getBoolean("Burnt");
        }
    }

    // ---- goggles ------------------------------------------------------------------------

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.lifting_magnet")));
        tooltip.add(line(Component.translatable("voltaic.goggles.lifting_grab",
            String.format(Locale.ROOT, "%.1f", grabCurrent)), ChatFormatting.GRAY));
        tooltip.add(line(Component.translatable("voltaic.goggles.lifting_release",
            String.format(Locale.ROOT, "%.1f", releaseCurrent)), ChatFormatting.GRAY));
        if (isMagnetised()) {
            tooltip.add(line(Component.translatable("voltaic.goggles.lifting_magnetised",
                String.format(Locale.ROOT, "%.0f", magnetisation * 100)), ChatFormatting.RED));
        } else if (magnetisation < -0.5) {
            tooltip.add(line(Component.translatable("voltaic.goggles.lifting_released"), ChatFormatting.GREEN));
        } else {
            tooltip.add(line(Component.translatable("voltaic.goggles.lifting_switching",
                String.format(Locale.ROOT, "%.0f", magnetisation * 100)), ChatFormatting.GOLD));
        }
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
            tooltip.add(line(Component.translatable(holds && isMagnetised() ? "voltaic.goggles.lifting_holds"
                    : "voltaic.goggles.lifting_pulls",
                String.format(Locale.ROOT, "%.1f", pull / (1000 * LiftingMagnetDevice.G))),
                holds && isMagnetised() ? ChatFormatting.GREEN : ChatFormatting.GOLD));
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
        return Math.max(Math.abs(grabCurrent), Math.abs(releaseCurrent));
    }
}
