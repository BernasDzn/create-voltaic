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

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import io.github.bernasdzn.voltaic.solver.board.DrumFiles;
import io.github.bernasdzn.voltaic.solver.board.DrumPort;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** The drum: what is on its skin, and how fast it turns. */
public class MagneticDrumBlockEntity extends KineticBlockEntity {
    public static final float STRESS = 2;
    private static final int LOOK_TICKS = 10, MOST_SHOWN = 10;

    private final PortSocket<DrumPort> socket = new PortSocket<>(this, DrumPort.class);
    private byte[] skin = new byte[DrumPort.BYTES];
    private int changes;
    /** What {@link #files} was read from. */
    private boolean read;
    // synced: the files a store has on it, the blocks that are free, whether it reads (1) or writes (2)
    private List<DrumFiles.Entry> files = List.of();
    private int free, busy;
    private DrumPort loaded;

    public MagneticDrumBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public float calculateStressApplied() {
        lastStressApplied = STRESS;
        return STRESS;
    }

    /** What is on it, not a copy. */
    public byte[] skin() {
        return skin;
    }

    /** Puts another skin on it. */
    public void load(byte[] skin) {
        this.skin = skin;
        read = false;
        put(null);
        notifyUpdate();
    }

    public boolean isBlank() {
        for (byte b : skin) {
            if (b != 0) {
                return false;
            }
        }
        return true;
    }

    public List<DrumFiles.Entry> files() {
        return level != null && level.isClientSide ? files : DrumFiles.on(skin);
    }

    /** 1 while it reads, 2 while it writes, else 0. */
    public int busy() {
        return busy;
    }

    /** Has the computer's port work on this skin; null for no computer. */
    private void put(DrumPort port) {
        if (loaded != port) {
            if (loaded != null) {
                loaded.load(null);
            }
            loaded = port;
            if (port != null) {
                port.load(skin);
                changes = port.changes();
            }
        }
    }

    @Override
    public void initialize() {
        super.initialize();
        socket.initialize();
    }

    /** Without the drum the computer waits for it. */
    @Override
    public void invalidate() {
        super.invalidate();
        put(null);
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide) {
            return;
        }
        DrumPort port = socket.port();
        put(port);
        if (port != null) {
            port.turn(getSpeed());
            if (changes != port.changes()) {
                changes = port.changes();
                read = false;
                setChanged();
            }
        }
        int now = port == null ? 0 : port.busy();
        if (now != busy) {
            busy = now;
            sendData();
        }
        boolean news = false;
        if (!read && level.getGameTime() % LOOK_TICKS == 0) {
            read = true;
            List<DrumFiles.Entry> there = DrumFiles.on(skin);
            int left = DrumFiles.freeBlocks(skin);
            news = !there.equals(files) || left != free;
            files = there;
            free = left;
        }
        socket.tick(news);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (!clientPacket) {
            tag.putByteArray("Skin", skin.clone());
            return;
        }
        ListTag list = new ListTag();
        for (DrumFiles.Entry f : files) {
            CompoundTag t = new CompoundTag();
            t.putString("Name", f.name());
            t.putInt("Bytes", f.bytes());
            t.putInt("From", f.from());
            list.add(t);
        }
        tag.put("Files", list);
        tag.putInt("Free", free);
        tag.putInt("Busy", busy);
        socket.write(tag);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (!clientPacket) {
            skin = Arrays.copyOf(tag.getByteArray("Skin"), DrumPort.BYTES);
            read = false;
            put(null);
            return;
        }
        List<DrumFiles.Entry> there = new ArrayList<>();
        for (Tag each : tag.getList("Files", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) each;
            there.add(new DrumFiles.Entry(t.getString("Name"), t.getInt("Bytes"), t.getInt("From")));
        }
        files = there;
        free = tag.getInt("Free");
        busy = tag.getInt("Busy");
        socket.read(tag);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        socket.addToTooltip(tooltip);
        if (Math.abs(getSpeed()) < DrumPort.LEAST_RPM) {
            PortSocket.line(tooltip, Component.translatable("voltaic.goggles.drum.slow", (int) DrumPort.LEAST_RPM).withStyle(ChatFormatting.GOLD));
        }
        MutableComponent free = Component.translatable("voltaic.goggles.drum.free", files.size(), this.free);
        PortSocket.line(tooltip, (files.isEmpty() && this.free == 0 ? Component.translatable("voltaic.goggles.drum.blank") : free).withStyle(ChatFormatting.AQUA));
        for (DrumFiles.Entry f : files.subList(0, Math.min(MOST_SHOWN, files.size()))) {
            PortSocket.line(tooltip, Component.translatable("voltaic.goggles.drum.file", f.name(), f.bytes(), f.from()).withStyle(ChatFormatting.GRAY));
        }
        if (files.size() > MOST_SHOWN) {
            PortSocket.line(tooltip, Component.translatable("voltaic.goggles.more", files.size() - MOST_SHOWN).withStyle(ChatFormatting.GRAY));
        }
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        return true;
    }
}
