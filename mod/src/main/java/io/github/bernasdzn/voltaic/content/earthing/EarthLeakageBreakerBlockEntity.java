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
package io.github.bernasdzn.voltaic.content.earthing;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthLeakageBreakerDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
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

/** Mirrors the breaker's contacts onto the block (a trip throws the toggle) and shows its readings. */
public class EarthLeakageBreakerBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    private final ReadingNews news = new ReadingNews(this, 10);
    private float residual;
    private float load;
    private float sensitivity = (float) EarthLeakageBreakerDevice.SENSITIVITIES[0];
    private int comparator;
    private int releaseTest = -1;

    public EarthLeakageBreakerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        // it may have tripped, or been worked from a control room, while nobody was near: the contacts are what counts
        if (GridBlockEntityHelper.ensureDevice(this) instanceof EarthLeakageBreakerDevice rcd && !level.isClientSide) {
            BlockState state = getBlockState();
            BlockState so = state.setValue(EarthLeakageBreakerBlock.OPEN, !rcd.isClosed()).setValue(EarthLeakageBreakerBlock.TRIPPED, rcd.isTripped());
            if (so != state) {
                level.setBlock(worldPosition, so, Block.UPDATE_ALL);
            }
        }
    }

    /** Lets the test button go after {@code ticks}. */
    void releaseTestIn(int ticks) {
        releaseTest = ticks;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) {
            return;
        }
        if (!(GridBlockEntityHelper.device(this) instanceof EarthLeakageBreakerDevice rcd)) {
            return;
        }
        if (releaseTest >= 0 && releaseTest-- == 0) {
            rcd.setTest(false);
        }
        BlockState state = getBlockState();
        if (rcd.isTripped() && !state.getValue(EarthLeakageBreakerBlock.TRIPPED)) {
            level.setBlock(worldPosition, state.setValue(EarthLeakageBreakerBlock.OPEN, true)
                .setValue(EarthLeakageBreakerBlock.TRIPPED, true), Block.UPDATE_ALL);
            Vec3 c = Vec3.atCenterOf(worldPosition);
            level.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1.0f, 1.5f);
            ((ServerLevel) level).sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 6, 0.1, 0.1, 0.1, 0.3);
        }
        residual = (float) rcd.residualCurrent();
        load = (float) rcd.loadCurrent();
        sensitivity = (float) rcd.sensitivity();
        int newComparator = rcd.isClosed() ? (int) Math.round(Math.min(1, residual / sensitivity) * 15) : 0;
        if (newComparator != comparator) {
            comparator = newComparator;
            level.updateNeighbourForOutputSignal(worldPosition, state.getBlock());
        }
        if (news.due()) {
            sendData();
        }
    }

    float sensitivity() {
        return sensitivity;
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
            tag.putFloat("Residual", residual);
            tag.putFloat("Load", load);
            tag.putFloat("Sensitivity", sensitivity);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            residual = tag.getFloat("Residual");
            load = tag.getFloat("Load");
            sensitivity = tag.getFloat("Sensitivity");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        BlockState state = getBlockState();
        boolean tripped = state.getValue(EarthLeakageBreakerBlock.TRIPPED);
        boolean open = state.getValue(EarthLeakageBreakerBlock.OPEN);
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.earth_leakage_breaker")));
        tooltip.add(Component.literal("     ").append(Component.translatable(tripped ? "voltaic.goggles.earth_leakage_tripped"
            : open ? "voltaic.goggles.switch_open" : "voltaic.goggles.switch_closed")
            .withStyle(tripped || open ? ChatFormatting.RED : ChatFormatting.GREEN)));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.earth_leakage_setting",
            Units.si(sensitivity, "A")).withStyle(ChatFormatting.GRAY)));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.earth_leakage_residual",
            Units.si(residual, "A")).withStyle(residual > 0.5 * sensitivity ? ChatFormatting.RED : ChatFormatting.AQUA)));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.earth_leakage_load",
            Units.si(load, "A")).withStyle(ChatFormatting.GOLD)));
        return true;
    }

    @Override
    public float readoutVoltage() {
        return Float.NaN;
    }

    @Override
    public float readoutCurrent() {
        return residual;
    }
}
