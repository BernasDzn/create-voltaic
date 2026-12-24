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

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import io.github.bernasdzn.voltaic.solver.grid.device.LedDevice;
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
 * Mirrors the LED onto the block every tick: lit and light level follow the junction current of
 * the tick just solved, with no smoothing, so the light switches as sharply as the circuit does.
 */
public class LedPilotLightBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    private final ReadingNews news = new ReadingNews(this, 10);
    /** Junction current (of rated) above which the lens visibly glows. */
    public static final double GLOW = 0.03;
    /** Light level at the rated current: a panel indicator, not a room light. */
    static final int FULL_LIGHT = 9;

    private float voltage;
    private float current;
    private float brightness;
    private boolean alternating;
    private int settling;

    public LedPilotLightBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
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
        if (!(GridBlockEntityHelper.device(this) instanceof LedDevice led)) {
            return;
        }
        voltage = (float) led.voltage();
        current = (float) led.current();
        alternating = led.isAlternating();
        brightness = (float) led.brightness();
        BlockState state = getBlockState();
        boolean lit = brightness >= GLOW;
        int light = lightLevel(brightness);
        boolean burnt = led.isBurnt();
        boolean switched = state.getValue(LedPilotLightBlock.LIT) != lit
            || state.getValue(LedPilotLightBlock.BURNT) != burnt;
        int step = Math.abs(state.getValue(LedPilotLightBlock.LIGHT) - light);
        // a step up or down has to last a little: ripple on the edge of one doesn't flicker
        settling = !switched && step == 1 ? settling + 1 : 0;
        if (switched || step > 1 || settling >= LampBlockEntity.SETTLED) {
            settling = 0;
            level.setBlock(worldPosition, state.setValue(LedPilotLightBlock.LIT, lit)
                .setValue(LedPilotLightBlock.LIGHT, light).setValue(LedPilotLightBlock.BURNT, burnt), Block.UPDATE_ALL);
        }
        if (news.due()) {
            sendData();
        }
    }

    /** Light level from relative output; the eye reads brightness roughly logarithmically. */
    public static int lightLevel(double brightness) {
        if (brightness < GLOW) {
            return 0;
        }
        double level = FULL_LIGHT + 1.5 * Math.log(Math.min(brightness, 1.5)) / Math.log(2);
        return (int) Math.max(1, Math.min(FULL_LIGHT + 1, Math.round(level)));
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
            tag.putFloat("Brightness", brightness);
            tag.putBoolean("Alternating", alternating);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
            brightness = tag.getFloat("Brightness");
            alternating = tag.getBoolean("Alternating");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        BlockState state = getBlockState();
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.led_pilot_light")));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.led_rating",
            Component.translatable("voltaic.led.colour." + state.getValue(LedPilotLightBlock.COLOR).getSerializedName()),
            String.format(Locale.ROOT, "%.0f", LedPilotLightBlock.ratedVoltage(state)))).withStyle(ChatFormatting.GRAY));
        Units.addElectricalLines(tooltip, voltage, current, alternating);
        if (state.getValue(LedPilotLightBlock.BURNT)) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.led_burnt")
                .withStyle(ChatFormatting.RED)));
        } else {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.led_output",
                String.format(Locale.ROOT, "%.0f", 100 * brightness)).withStyle(ChatFormatting.GOLD)));
        }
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
