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
package io.github.bernasdzn.voltaic.content.lamp;

import io.github.bernasdzn.voltaic.grid.Readout;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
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

public class LampBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    private float voltage;
    private float current;
    private float filamentK;

    public LampBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) {
            return;
        }
        if (!(GridBlockEntityHelper.device(this) instanceof LampDevice lamp)) {
            return;
        }
        voltage = (float) lamp.voltage();
        current = (float) lamp.current();
        filamentK = (float) lamp.temperature();
        int light = lightLevel(lamp.brightness());
        BlockState state = getBlockState();
        if (state.getValue(LampBlock.LIGHT) != light) {
            level.setBlock(worldPosition, state.setValue(LampBlock.LIGHT, light).setValue(LampBlock.LIT, light > 0),
                Block.UPDATE_ALL);
        }
        if (level.getGameTime() % 10 == 0) {
            sendData();
        }
    }

    /** Light level from relative brightness; perceived brightness is roughly logarithmic. */
    static int lightLevel(double brightness) {
        if (brightness < 0.002) {
            return 0;
        }
        double level = 15 + 4 * Math.log(Math.min(brightness, 1.0)) / Math.log(2);
        return (int) Math.max(1, Math.min(15, Math.round(level)));
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putFloat("Voltage", voltage);
            tag.putFloat("Current", current);
            tag.putFloat("Filament", filamentK);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
            filamentK = tag.getFloat("Filament");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.incandescent_lamp")));
        Units.addElectricalLines(tooltip, voltage, current);
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.filament",
            String.format(Locale.ROOT, "%.0f", filamentK)).withStyle(ChatFormatting.RED)));
        return true;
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
