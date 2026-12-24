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
package io.github.bernasdzn.voltaic.content.fuse;

import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.util.Placement;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.solver.grid.device.FuseDevice;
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

public class FuseBoxBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private final ReadingNews news = new ReadingNews(this, 10);
    // readouts synced to the client
    private float rating = (float) FuseBoxBlock.DEFAULT_RATING;
    private float current;
    private float heat;

    public FuseBoxBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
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
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!(GridBlockEntityHelper.device(this) instanceof FuseDevice fuse)) {
            return;
        }
        rating = (float) fuse.rating();
        current = (float) Math.abs(fuse.current());
        heat = (float) fuse.heatFraction();
        BlockState state = getBlockState();
        if (fuse.isBlown() != state.getValue(FuseBoxBlock.BLOWN)) {
            level.setBlock(worldPosition, state.setValue(FuseBoxBlock.BLOWN, fuse.isBlown()), Block.UPDATE_ALL);
            if (fuse.isBlown()) {
                blowEffects(serverLevel, state);
            }
        }
        if (news.due()) {
            sendData();
        }
    }

    private void blowEffects(ServerLevel serverLevel, BlockState state) {
        Vec3 door = Vec3.atLowerCornerOf(worldPosition)
            .add(Placement.SURFACE.pixel(state, 8, 8.5, 0));
        serverLevel.playSound(null, worldPosition, SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.BLOCKS, 0.7f,
            1.6f);
        serverLevel.playSound(null, worldPosition, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 0.4f,
            1.8f);
        serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, door.x, door.y, door.z, 12, 0.15, 0.1, 0.15, 0.4);
        serverLevel.sendParticles(ParticleTypes.SMOKE, door.x, door.y, door.z, 8, 0.1, 0.1, 0.1, 0.02);
    }

    float rating() {
        return rating;
    }

    /** Re-reads the device right away, e.g. after its rating changed. */
    void refresh() {
        if (GridBlockEntityHelper.device(this) instanceof FuseDevice fuse) {
            rating = (float) fuse.rating();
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
            tag.putFloat("Rating", rating);
            tag.putFloat("Current", current);
            tag.putFloat("Heat", heat);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            rating = tag.getFloat("Rating");
            current = tag.getFloat("Current");
            heat = tag.getFloat("Heat");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.fuse_box")));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.fuse.rating",
            String.format(Locale.ROOT, "%.0f", rating)).withStyle(ChatFormatting.GOLD)));
        if (getBlockState().getValue(FuseBoxBlock.BLOWN)) {
            tooltip.add(Component.literal("     ").append(
                Component.translatable("voltaic.fuse.blown").withStyle(ChatFormatting.RED)));
            return true;
        }
        tooltip.add(Component.literal("     ").append(
            Component.literal(Units.si(current, "A")).withStyle(ChatFormatting.AQUA)));
        if (heat > 0.05f) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.fuse.heating",
                String.format(Locale.ROOT, "%.0f", heat * 100)).withStyle(ChatFormatting.RED)));
        }
        return true;
    }
}
