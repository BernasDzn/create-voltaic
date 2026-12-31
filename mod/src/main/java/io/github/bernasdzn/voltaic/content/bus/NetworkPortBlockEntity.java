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
package io.github.bernasdzn.voltaic.content.bus;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.BusBlock;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.solver.board.NetworkPort;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.NetworkLineDevice;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Keeps the station's number, and tells who else is on the cable. */
public class NetworkPortBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private static final int LOOK_TICKS = 10;

    private final PortSocket<NetworkPort> socket = new PortSocket<>(this, NetworkPort.class);
    private int station = 1;
    // synced: the other stations on the cable, whether one of them has this number, whether something else is on it, what the lamps show
    private int[] others = {};
    private boolean twice, foreign, says, hears;

    public NetworkPortBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    public int station() {
        return station;
    }

    public void setStation(int number) {
        station = Math.max(1, Math.min(NetworkLineDevice.STATIONS, number));
        if (GridBlockEntityHelper.device(this) instanceof NetworkLineDevice line) {
            line.setStation(station);
        }
        notifyUpdate();
    }

    /** Whether it puts something on the cable, and whether anything is on it. */
    public boolean says() {
        return says;
    }

    public boolean hears() {
        return hears;
    }

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this, NetworkLineDevice.class);
        socket.initialize();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server) || !(GridBlockEntityHelper.device(this) instanceof NetworkLineDevice line)) {
            return;
        }
        if (line.station() != station) {
            line.setStation(station);
        }
        NetworkPort port = socket.port();
        if (port != null && port.line() != line) {
            BusBlock.changed(server, worldPosition); // (its bus was there before its screws)
        }
        boolean nowSays = port != null && port.says(), nowHears = port != null && port.hears(), news = nowSays != says || nowHears != hears;
        says = nowSays;
        hears = nowHears;
        if (news) {
            sendData();
        }
        if (server.getGameTime() % LOOK_TICKS == 0) {
            int[] there = line.network() == null ? new int[0] : line.network().devices().stream()
                .filter(d -> d != line && d instanceof NetworkLineDevice).mapToInt((Device d) -> ((NetworkLineDevice) d).station()).sorted().toArray();
            boolean same = java.util.Arrays.stream(there).anyMatch(n -> n == station);
            news = same != twice || line.isForeign() != foreign || !java.util.Arrays.equals(there, others);
            others = there;
            twice = same;
            foreign = line.isForeign();
        }
        socket.tick(news);
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Station", station);
        if (clientPacket) {
            tag.putIntArray("Others", others);
            tag.putBoolean("Twice", twice);
            tag.putBoolean("Foreign", foreign);
            tag.putBoolean("Says", says);
            tag.putBoolean("Hears", hears);
            socket.write(tag);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        station = Math.max(1, tag.getInt("Station"));
        if (clientPacket) {
            others = tag.getIntArray("Others");
            twice = tag.getBoolean("Twice");
            foreign = tag.getBoolean("Foreign");
            says = tag.getBoolean("Says");
            hears = tag.getBoolean("Hears");
            socket.read(tag);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        socket.addToTooltip(tooltip);
        PortSocket.line(tooltip, Component.translatable("voltaic.goggles.network_port.station", station).withStyle(ChatFormatting.AQUA));
        if (foreign) {
            PortSocket.line(tooltip, Component.translatable("voltaic.goggles.network_port.foreign").withStyle(ChatFormatting.RED));
        }
        if (twice) {
            PortSocket.line(tooltip, Component.translatable("voltaic.goggles.network_port.twice", station).withStyle(ChatFormatting.RED));
        }
        if (others.length == 0) {
            PortSocket.line(tooltip, Component.translatable("voltaic.goggles.network_port.alone").withStyle(ChatFormatting.GRAY));
        } else {
            String list = java.util.Arrays.stream(others).mapToObj(Integer::toString).collect(java.util.stream.Collectors.joining(", "));
            PortSocket.line(tooltip, Component.translatable("voltaic.goggles.network_port.others", list).withStyle(ChatFormatting.GRAY));
        }
        return true;
    }
}
