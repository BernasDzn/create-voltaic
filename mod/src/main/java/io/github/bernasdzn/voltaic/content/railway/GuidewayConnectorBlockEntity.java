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
package io.github.bernasdzn.voltaic.content.railway;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import io.github.bernasdzn.voltaic.content.wire.WireConnectorBlockEntity;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.GuidewayStationDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Says whether it has a track and a power station, and what goes through it into the windings. */
public class GuidewayConnectorBlockEntity extends WireConnectorBlockEntity implements IHaveGoggleInformation {
    private static final int LOOK = 10;
    private boolean track, station;
    /** Of each core: volts to the middle and amps, both RMS, and hertz. */
    private float volts, amps, hertz;

    public GuidewayConnectorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void initialize() {
        super.initialize();
        look();
    }

    @Override
    public void remove() {
        super.remove();
        look();
    }

    private void look() {
        if (level instanceof ServerLevel server) {
            LevelGrid.get(server).guideways().look();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server) || (server.getGameTime() + worldPosition.hashCode()) % LOOK != 0) {
            return;
        }
        Guideways guideways = LevelGrid.get(server).guideways();
        boolean onTrack = guideways.isOnTrack(worldPosition);
        GuidewayStationDevice d = guideways.stationOf(worldPosition);
        float v = d == null ? 0 : (float) (d.phaseVolts() * Math.sqrt(0.5)), i = d == null ? 0 : (float) (Math.abs(d.phaseAmps()) * Math.sqrt(0.5));
        float hz = d == null ? 0 : (float) d.hertz();
        if (onTrack != track || (d != null) != station || changed(v, volts) || changed(i, amps) || changed(hz, hertz)) {
            track = onTrack;
            station = d != null;
            volts = v;
            amps = i;
            hertz = hz;
            sendData();
        }
    }

    private static boolean changed(float now, float then) {
        return Math.abs(now - then) > 0.03f * Math.abs(then) || now == 0 && then != 0;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putBoolean("Track", track);
            tag.putBoolean("Station", station);
            tag.putFloat("V", volts);
            tag.putFloat("I", amps);
            tag.putFloat("Hz", hertz);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            track = tag.getBoolean("Track");
            station = tag.getBoolean("Station");
            volts = tag.getFloat("V");
            amps = tag.getFloat("I");
            hertz = tag.getFloat("Hz");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.maglev_track_connector")));
        line(tooltip, track ? "voltaic.goggles.connector_on" : "voltaic.goggles.connector_off", track ? ChatFormatting.GRAY : ChatFormatting.GOLD);
        if (!station) {
            line(tooltip, "voltaic.goggles.connector_alone", ChatFormatting.GOLD);
        } else if (amps == 0) {
            line(tooltip, "voltaic.goggles.connector_idle", ChatFormatting.GRAY);
        } else {
            line(tooltip, "voltaic.goggles.connector_feeds", ChatFormatting.AQUA, Units.si(volts, "V"), Units.si(amps, "A"), Units.si(hertz, "Hz"));
        }
        return true;
    }

    private static void line(List<Component> tooltip, String key, ChatFormatting colour, Object... args) {
        tooltip.add(Component.literal("     ").append(Component.translatable(key, args).withStyle(colour)));
    }
}
