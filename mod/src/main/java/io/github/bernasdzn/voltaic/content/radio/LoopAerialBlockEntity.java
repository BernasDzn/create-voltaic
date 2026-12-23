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
package io.github.bernasdzn.voltaic.content.radio;

import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Keeps the loop frame's bearing: the compass bearing of its null, in degrees clockwise from north. */
public class LoopAerialBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation,
    TransformableBlockEntity {
    private int bearing;
    /** Client side: where the frame was drawn last, so it swings round rather than jumping. */
    private float shown = Float.NaN;
    private float shownBefore = Float.NaN;

    public LoopAerialBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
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
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    /** Degrees clockwise from north that the loop's face (its null) points, 0..359. */
    public int bearing() {
        return bearing;
    }

    /** Turns the frame by {@code degrees} (clockwise seen from above). */
    public void turn(int degrees) {
        bearing = Math.floorMod(bearing + degrees, 360);
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.3f, 1.6f);
        }
        setChanged();
        sendData();
    }

    @Override
    public void tick() {
        super.tick();
        if (level != null && level.isClientSide) {
            shownBefore = Float.isNaN(shown) ? bearing : shown;
            float target = bearing;
            float now = Float.isNaN(shown) ? target : shown;
            shown = now + 0.5f * Mth.wrapDegrees(target - now);
        }
    }

    /** The frame's bearing to draw, degrees, eased between ticks. */
    public float shownBearing(float partialTicks) {
        if (Float.isNaN(shown)) {
            return bearing;
        }
        return shownBefore + partialTicks * Mth.wrapDegrees(shown - shownBefore);
    }

    /** The frame turns with a schematic placed rotated or mirrored. */
    @Override
    public void transform(BlockEntity be, StructureTransform t) {
        if (t.rotationAxis != null && t.rotationAxis != Direction.Axis.Y) {
            return;
        }
        if (t.mirror == Mirror.LEFT_RIGHT) {
            bearing = Math.floorMod(180 - bearing, 360);
        } else if (t.mirror == Mirror.FRONT_BACK) {
            bearing = Math.floorMod(-bearing, 360);
        }
        if (t.rotation != null) {
            bearing = Math.floorMod(bearing + 90 * t.rotation.ordinal(), 360);
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Bearing", bearing);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        bearing = Math.floorMod(tag.getInt("Bearing"), 360);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.loop_aerial")));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.loop_null",
            bearing, (bearing + 180) % 360).withStyle(ChatFormatting.GOLD)));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.loop_hint")
            .withStyle(ChatFormatting.GRAY)));
        return true;
    }
}
