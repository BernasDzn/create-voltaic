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
package io.github.bernasdzn.voltaic.content.television;

import io.github.bernasdzn.voltaic.solver.television.SetSupplyDevice;
import io.github.bernasdzn.voltaic.solver.television.Standard;
import io.github.bernasdzn.voltaic.solver.television.Transmitter;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** A transmitter's channel, and what it sends. */
public class TransmitterBlockEntity extends TelevisionBlockEntity {
    private int channel = 1;
    private Transmitter transmitter;
    private float[][] fields;
    private int at;
    private boolean made;
    private float[] given;
    private double vigour;
    // for the goggles
    private float radiated;
    private boolean card;

    public TransmitterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public int channel() {
        return channel;
    }

    public void setChannel(int channel) {
        this.channel = Mth.clamp(channel, 1, Standard.CHANNELS);
        transmitter = null; // another card, with the channel on it
        notifyUpdate();
    }

    @Override
    boolean gives(int port) {
        return port == 1 && given != null;
    }

    /** The carrier's amplitude over the last field, 1 at full power; null for none. */
    @Nullable
    float[] given() {
        return given;
    }

    /** What it puts into a matched aerial in the sync pulses, W. */
    double wattsOut() {
        return Transmitter.WATTS * vigour * vigour;
    }

    /** How far its crystal is off, Hz: no two are alike. */
    double offsetHz() {
        return Math.floorMod(worldPosition.asLong() * 0x9E3779B97F4A7C15L >>> 20, 3001) - 1500;
    }

    /** For the goggles: watts that leave aerials. */
    void radiates(double watts) {
        radiated = (float) watts;
    }

    @Override
    void publish(ServerLevel level) {
        given = made ? fields[at] : null;
        card = given != null && transmitter != null && transmitter.sendsCard();
    }

    @Nullable
    Runnable work(@Nullable float[] picture) {
        SetSupplyDevice s = supply();
        vigour = s == null ? 0 : s.vigour();
        if (vigour <= 0) {
            made = false;
            return null;
        }
        if (transmitter == null) {
            transmitter = new Transmitter("Channel " + channel);
        }
        if (fields == null) {
            fields = new float[3][Standard.FIELD];
        }
        Transmitter t = transmitter;
        int next = (at + 1) % fields.length;
        return () -> {
            t.send(picture, fields[next]);
            at = next;
            made = true;
        };
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Channel", channel);
        if (clientPacket) {
            tag.putFloat("Radiated", radiated);
            tag.putBoolean("Card", card);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        channel = tag.contains("Channel") ? Mth.clamp(tag.getInt("Channel"), 1, Standard.CHANNELS) : 1;
        if (clientPacket) {
            radiated = tag.getFloat("Radiated");
            card = tag.getBoolean("Card");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        supplyTooltip(tooltip);
        line(tooltip, TransmitterBlock.channelName(channel - 1).copy(), ChatFormatting.GOLD);
        boolean works = on && !blown && heat > 0.55;
        if (works) {
            line(tooltip, Component.translatable("voltaic.television." + (card ? "sends_card" : "sends_picture")), card ? ChatFormatting.GOLD : ChatFormatting.GREEN);
            line(tooltip, radiated > 0 ? Component.translatable("voltaic.television.radiates", Units.si(radiated, "W"))
                : Component.translatable("voltaic.television.no_aerial"), radiated > 0 ? ChatFormatting.GRAY : ChatFormatting.RED);
        }
        return true;
    }
}
