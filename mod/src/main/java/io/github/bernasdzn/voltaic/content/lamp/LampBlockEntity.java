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

import io.github.bernasdzn.voltaic.grid.ReadingNews;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Mirrors the bulb's filament onto the block every tick: the light level is how far the light the
 * bulb actually gives reaches ({@link LampBulb#lightLevel}), the model shows a cold, glowing, lit
 * or burnt filament, and a bulb that fails goes out with a tink.
 */
public class LampBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    private final ReadingNews news = new ReadingNews(this, 10);
    private float voltage;
    private float current;
    private float filamentK;
    private float lumens;
    private float wear;
    private boolean alternating;
    /** Ticks a one-step change of the light has lasted: AC ripple on the edge of a step doesn't flicker. */
    private int settling;
    static final int SETTLED = 4;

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
        BlockState state = getBlockState();
        LampBulb bulb = state.getValue(LampBlock.BULB);
        voltage = (float) lamp.voltage();
        current = (float) lamp.current();
        alternating = lamp.isAlternating();
        filamentK = (float) lamp.temperature();
        wear = Math.round(lamp.wear() * 10000) / 10000f; // (as goggles say it: it creeps up all the time)
        lumens = (float) (bulb.lumens() * lamp.brightness());
        Filament filament = bulb == LampBulb.NONE ? Filament.COLD
            : lamp.isBurnt() ? Filament.BURNT : Filament.of(lamp.brightness());
        // a filament that parted goes dark at once: what is left is a fading dull red
        int light = filament == Filament.BURNT || bulb == LampBulb.NONE ? 0 : LampBulb.lightLevel(lumens);
        Filament was = state.getValue(LampBlock.FILAMENT);
        boolean changed = state.getValue(LampBlock.LIGHT) != light || was != filament;
        boolean slight = Math.abs(state.getValue(LampBlock.LIGHT) - light) <= 1 && filament != Filament.BURNT
            && was != Filament.BURNT;
        settling = changed && slight ? settling + 1 : 0;
        if (changed && (!slight || settling >= SETTLED)) {
            settling = 0;
            level.setBlock(worldPosition, state.setValue(LampBlock.LIGHT, light).setValue(LampBlock.FILAMENT, filament),
                Block.UPDATE_ALL);
            if (filament == Filament.BURNT && was != Filament.BURNT) {
                // the filament parts with a faint tink against the glass
                level.playSound(null, worldPosition, SoundEvents.GLASS_HIT, SoundSource.BLOCKS, 0.6f, 1.9f);
            }
        }
        if (news.due()) {
            sendData();
        }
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
            tag.putFloat("Lumens", lumens);
            tag.putFloat("Wear", wear);
            tag.putBoolean("Alternating", alternating);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
            filamentK = tag.getFloat("Filament");
            lumens = tag.getFloat("Lumens");
            wear = tag.getFloat("Wear");
            alternating = tag.getBoolean("Alternating");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        BlockState state = getBlockState();
        LampBulb bulb = state.getValue(LampBlock.BULB);
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.incandescent_lamp")));
        if (bulb == LampBulb.NONE) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.no_bulb")
                .withStyle(ChatFormatting.GRAY)));
            return true;
        }
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.bulb",
            bulb.label()).withStyle(ChatFormatting.GRAY)));
        Units.addElectricalLines(tooltip, voltage, current, alternating);
        if (state.getValue(LampBlock.FILAMENT) == Filament.BURNT) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.bulb_burnt")
                .withStyle(ChatFormatting.RED)));
            return true;
        }
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.filament",
            String.format(Locale.ROOT, "%.0f", filamentK)).withStyle(ChatFormatting.RED)));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.bulb_light",
            String.format(Locale.ROOT, "%.0f", lumens), state.getValue(LampBlock.LIGHT)).withStyle(ChatFormatting.GOLD)));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.bulb_life",
            String.format(Locale.ROOT, "%.1f", 100 * wear)).withStyle(ChatFormatting.GRAY)));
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
