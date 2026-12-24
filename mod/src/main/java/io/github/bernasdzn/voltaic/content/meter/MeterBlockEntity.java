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
package io.github.bernasdzn.voltaic.content.meter;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.solver.grid.device.MeterDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class MeterBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, io.github.bernasdzn.voltaic.grid.Readout {
    private final ReadingNews news = new ReadingNews(this, 4);
    /** Spring stiffness and damping of the needle, per tick: slightly underdamped, so it overshoots a little. */
    private static final float STIFFNESS = 0.18f;
    private static final float DAMPING = 0.55f;

    private float reading;
    private int comparator;
    /** Range switch position, an index into the meter's full-scale settings. */
    private int range;
    // client-side needle state, as a fraction of full scale
    private float needle;
    private float prevNeedle;
    private float velocity;

    public MeterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
    }

    /** Deflection as a fraction of full scale. */
    private double fraction(double value) {
        if (!(getBlockState().getBlock() instanceof MeterBlock meter)) {
            return 0;
        }
        return (value - meter.scaleMin()) / (meter.scaleMax(range) - meter.scaleMin());
    }

    /** Steps the range switch to the next full-scale setting; returns the new position. */
    int cycleRange() {
        int count = getBlockState().getBlock() instanceof MeterBlock meter ? meter.rangeCount() : 1;
        range = (range + 1) % count;
        setChanged();
        sendData();
        return range;
    }

    /** Deflection as a fraction of full scale; the needle pegs at the stops. */
    float target() {
        return (float) Math.max(-0.02, Math.min(1.04, fraction(reading)));
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            prevNeedle = needle;
            velocity += (target() - needle) * STIFFNESS;
            velocity *= DAMPING;
            needle += velocity;
            return;
        }
        if (!(GridBlockEntityHelper.device(this) instanceof MeterDevice meter)) {
            return;
        }
        reading = (float) meter.reading();
        int newComparator = (int) Math.round(Math.max(0, Math.min(1, fraction(reading))) * 15);
        if (newComparator != comparator) {
            comparator = newComparator;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        if (news.due()) {
            sendData();
        }
    }

    /** Needle deflection for rendering, as a fraction of full scale. */
    public float needle(float partialTicks) {
        return prevNeedle + (needle - prevNeedle) * partialTicks;
    }

    int comparatorLevel() {
        return comparator;
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Range", range);
        if (clientPacket) {
            tag.putFloat("Reading", reading);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        range = tag.getInt("Range");
        if (clientPacket) {
            reading = tag.getFloat("Reading");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        String unit = getBlockState().getBlock() instanceof MeterBlock m ? m.unit() : "";
        tooltip.add(Component.literal("    ").append(Component.translatable(getBlockState().getBlock().getDescriptionId())));
        String text = unit.equals("Hz") ? String.format(java.util.Locale.ROOT, "%.2f Hz", reading) : Units.si(reading, unit);
        tooltip.add(Component.literal("     ").append(Component.literal(text).withStyle(ChatFormatting.AQUA)));
        if (getBlockState().getBlock() instanceof MeterBlock m && m.rangeCount() > 1) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.meter.range",
                Units.si(m.scaleMax(range), unit)).withStyle(ChatFormatting.GRAY)));
        }
        if (fraction(reading) > 1 || (unit.equals("Hz") && reading > 0 && fraction(reading) < 0)) {
            tooltip.add(Component.literal("     ").append(
                Component.translatable("voltaic.meter.off_scale").withStyle(ChatFormatting.RED)));
        }
        return true;
    }

    private float readingIf(String wanted) {
        return getBlockState().getBlock() instanceof MeterBlock m && m.unit().equals(wanted) ? reading : Float.NaN;
    }

    @Override
    public float readoutVoltage() {
        return readingIf("V");
    }

    @Override
    public float readoutCurrent() {
        return readingIf("A");
    }

    @Override
    public float readoutPower() {
        return Float.NaN;
    }

    @Override
    public float readoutFrequency() {
        return readingIf("Hz");
    }
}
