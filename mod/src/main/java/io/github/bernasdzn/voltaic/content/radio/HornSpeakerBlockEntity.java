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

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import io.github.bernasdzn.voltaic.solver.grid.device.LoudspeakerDevice;
import io.github.bernasdzn.voltaic.sound.SoundStreams;
import io.github.bernasdzn.voltaic.util.Placement;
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
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Sends what the horn's coil played each tick to the players in earshot, and keeps a burnt coil burnt. */
public class HornSpeakerBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    private final ReadingNews news = new ReadingNews(this, 10);
    private boolean burnt;
    private float voltage;
    private float current;
    private float loudness;

    public HornSpeakerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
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
        if (!(level instanceof ServerLevel server)
            || !(GridBlockEntityHelper.device(this) instanceof LoudspeakerDevice horn)) {
            return;
        }
        if (burnt && !horn.burnt()) {
            horn.burn();
        }
        if (horn.burnt() && !burnt) {
            burnt = true;
            Vec3 c = Placement.UPRIGHT.pixel(getBlockState(), 8, 10, 13).add(Vec3.atLowerCornerOf(worldPosition));
            server.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 10, 0.15, 0.1, 0.15, 0.02);
            level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7f, 1.4f);
            setChanged();
            sendData();
        }
        float[] samples = horn.takeAudio();
        played = burnt ? 0 : SoundStreams.rms(samples);
        if (!burnt) {
            Vec3 m = HornSpeakerBlock.MOUTH;
            Vec3 at = Placement.UPRIGHT.pixel(getBlockState(), m.x, m.y, m.z).add(Vec3.atLowerCornerOf(worldPosition));
            SoundStreams.send(server, SoundStreams.key(worldPosition, 0), SoundStreams.Kind.HORN, at, samples);
        }
        voltage = (float) horn.voltage();
        current = (float) horn.current();
        loudness = (float) horn.loudness();
        if (news.due()) {
            sendData();
        }
    }

    private float played;

    /** How loud it was in the last tick, RMS of its full volume. On the server. */
    public float played() {
        return played;
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putBoolean("Burnt", burnt);
        if (clientPacket) {
            tag.putFloat("Voltage", voltage);
            tag.putFloat("Current", current);
            tag.putFloat("Loudness", loudness);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        burnt = tag.getBoolean("Burnt");
        if (clientPacket) {
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
            loudness = tag.getFloat("Loudness");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.horn_speaker")));
        Units.addElectricalLines(tooltip, voltage, current);
        if (burnt) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.coil_burnt")
                .withStyle(ChatFormatting.RED)));
        } else {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.horn_power",
                String.format(Locale.ROOT, "%.0f", 100 * loudness * loudness)).withStyle(ChatFormatting.GOLD)));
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
