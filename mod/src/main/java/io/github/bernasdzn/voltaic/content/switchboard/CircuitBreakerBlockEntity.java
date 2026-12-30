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
package io.github.bernasdzn.voltaic.content.switchboard;

import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.solver.grid.device.BreakerDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class CircuitBreakerBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    private final ReadingNews news = new ReadingNews(this, 10);
    /** Lever angle when open or tripped, degrees about +X (see art/renders/switchboard-NOTES.md). */
    public static final float OPEN_ANGLE = -60;

    float leverAngle = Float.NaN;
    float prevLeverAngle;

    private float voltage;
    private float current;
    private float rating = (float) CircuitBreakerBlock.DEFAULT_RATING;
    private float heat;
    private int comparator;

    public CircuitBreakerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        // it may have tripped, or been worked from a control room, while nobody was near: the contacts are what counts
        if (GridBlockEntityHelper.ensureDevice(this) instanceof BreakerDevice breaker && !level.isClientSide) {
            BlockState state = getBlockState();
            BlockState so = state.setValue(CircuitBreakerBlock.OPEN, !breaker.isClosed()).setValue(CircuitBreakerBlock.TRIPPED, breaker.isTripped());
            if (so != state) {
                level.setBlock(worldPosition, so, Block.UPDATE_ALL);
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            float target = getBlockState().getValue(CircuitBreakerBlock.OPEN) ? OPEN_ANGLE : 0;
            if (Float.isNaN(leverAngle)) {
                leverAngle = target;
            }
            prevLeverAngle = leverAngle;
            // the trip spring throws the lever open at once; closing is a firm push
            float step = target < leverAngle ? 40 : 20;
            leverAngle += Math.max(-step, Math.min(step, target - leverAngle));
            return;
        }
        if (!(GridBlockEntityHelper.device(this) instanceof BreakerDevice breaker)) {
            return;
        }
        BlockState state = getBlockState();
        if (breaker.isTripped() && !state.getValue(CircuitBreakerBlock.TRIPPED)) {
            level.setBlock(worldPosition, state.setValue(CircuitBreakerBlock.OPEN, true)
                .setValue(CircuitBreakerBlock.TRIPPED, true), Block.UPDATE_ALL);
            arcFlash((ServerLevel) level);
        }
        voltage = (float) breaker.voltage();
        current = (float) breaker.current();
        rating = (float) breaker.rating();
        heat = (float) breaker.heatFraction();
        int newComparator = breaker.isClosed() ? (int) Math.round(Math.min(1, Math.abs(current) / rating) * 15) : 0;
        if (newComparator != comparator) {
            comparator = newComparator;
            level.updateNeighbourForOutputSignal(worldPosition, state.getBlock());
        }
        if (news.due()) {
            sendData();
        }
    }

    private void arcFlash(ServerLevel level) {
        Vec3 c = Vec3.atCenterOf(worldPosition).add(0, 0.4, 0);
        level.playSound(null, worldPosition, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.5f, 1.8f);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 20, 0.15, 0.1, 0.15, 0.6);
        level.sendParticles(ParticleTypes.SMOKE, c.x, c.y + 0.2, c.z, 6, 0.1, 0.05, 0.1, 0.02);
    }

    public float leverAngle(float partialTicks) {
        if (Float.isNaN(leverAngle)) {
            return getBlockState().getValue(CircuitBreakerBlock.OPEN) ? OPEN_ANGLE : 0;
        }
        return prevLeverAngle + (leverAngle - prevLeverAngle) * partialTicks;
    }

    float rating() {
        return rating;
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
        if (clientPacket) {
            tag.putFloat("Voltage", voltage);
            tag.putFloat("Current", current);
            tag.putFloat("Rating", rating);
            tag.putFloat("Heat", heat);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
            rating = tag.getFloat("Rating");
            heat = tag.getFloat("Heat");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        BlockState state = getBlockState();
        boolean tripped = state.getValue(CircuitBreakerBlock.TRIPPED);
        boolean open = state.getValue(CircuitBreakerBlock.OPEN);
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.circuit_breaker")));
        tooltip.add(Component.literal("     ").append(Component.translatable(tripped ? "voltaic.goggles.breaker_tripped"
            : open ? "voltaic.goggles.switch_open" : "voltaic.goggles.switch_closed")
            .withStyle(tripped || open ? ChatFormatting.RED : ChatFormatting.GREEN)));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.breaker_setting",
            Units.si(rating, "A"), String.format(Locale.ROOT, "%.0f", heat * 100)).withStyle(ChatFormatting.GRAY)));
        Units.addElectricalLines(tooltip, voltage, current);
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
