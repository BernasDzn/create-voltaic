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
import io.github.bernasdzn.voltaic.solver.board.MeterPort;
import java.util.Arrays;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Keeps the lines that Display Links write, and hands them to the port. */
public class MeterPortBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    /** A line nobody has written for so long falls empty: a link that is gone leaves no reading behind. Links write every five seconds. */
    private static final int STALE_TICKS = 300;
    private static final int MOST_SHOWN = 16;

    private final PortSocket<MeterPort> socket = new PortSocket<>(this, MeterPort.class);
    private final String[] lines = new String[MeterPort.LINES];
    private final long[] written = new long[MeterPort.LINES];
    private boolean news;

    public MeterPortBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        Arrays.fill(lines, "");
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    /** Has line {@code n} (from 0) say {@code text}. */
    public void show(int n, String text) {
        written[n] = level.getGameTime();
        if (!lines[n].equals(text)) {
            lines[n] = text;
            news = true;
        }
    }

    public String line(int n) {
        return lines[n];
    }

    @Override
    public void initialize() {
        super.initialize();
        Arrays.fill(written, level.getGameTime()); // (the links have yet to come)
        socket.initialize();
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide) {
            return;
        }
        MeterPort port = socket.port();
        for (int n = 0; n < lines.length; n++) {
            if (!lines[n].isEmpty() && level.getGameTime() - written[n] > STALE_TICKS) {
                lines[n] = "";
                news = true;
            }
            if (port != null) {
                port.show(n, lines[n]);
            }
        }
        socket.tick(news);
        if (level.getGameTime() % 10 == 0) {
            news = false;
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        ListTag list = new ListTag();
        for (String l : lines) {
            list.add(StringTag.valueOf(l));
        }
        tag.put("Lines", list);
        if (clientPacket) {
            socket.write(tag);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        ListTag list = tag.getList("Lines", Tag.TAG_STRING);
        for (int n = 0; n < lines.length; n++) {
            lines[n] = list.getString(n);
        }
        if (clientPacket) {
            socket.read(tag);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        socket.addToTooltip(tooltip);
        int shown = 0, more = 0;
        for (int n = 0; n < lines.length; n++) {
            if (lines[n].isEmpty()) {
                continue;
            }
            if (shown++ < MOST_SHOWN) {
                PortSocket.line(tooltip, Component.literal(n + 1 + ": ").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(lines[n]).withStyle(ChatFormatting.AQUA)));
            } else {
                more++;
            }
        }
        if (shown == 0) {
            PortSocket.line(tooltip, Component.translatable("voltaic.goggles.meter_port_empty").withStyle(ChatFormatting.GRAY));
        } else if (more > 0) {
            PortSocket.line(tooltip, Component.translatable("voltaic.goggles.more", more).withStyle(ChatFormatting.GRAY));
        }
        return true;
    }
}
