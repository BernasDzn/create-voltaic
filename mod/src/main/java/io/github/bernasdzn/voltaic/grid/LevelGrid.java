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
package io.github.bernasdzn.voltaic.grid;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.network.CableSyncPayload;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Cable;
import io.github.bernasdzn.voltaic.solver.grid.Connection;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * The electrical grid of one dimension, saved with the world.
 *
 * <p>Every accessor first waits for the solve in flight (see
 * {@link ElectricalGrid#beginTick()}), so game code can read and change
 * devices at any time without racing the solver threads.
 */
public final class LevelGrid extends SavedData {
    private static final String NAME = Voltaic.MOD_ID + "_grid";
    /** Seconds per game tick. */
    public static final double TICK_SECONDS = 0.05;

    private static final ExecutorService SOLVER = Executors.newFixedThreadPool(
        Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() / 2)), new SolverThreadFactory());

    private final ElectricalGrid grid = new ElectricalGrid();
    private final List<CableLink> cables = new ArrayList<>();
    @Nullable
    private ServerLevel level;

    private LevelGrid() {}

    public static LevelGrid get(ServerLevel level) {
        LevelGrid grid = level.getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(LevelGrid::new, LevelGrid::load, null), NAME);
        grid.level = level;
        return grid;
    }

    // ---- devices ---------------------------------------------------------------

    /** The device at {@code pos}, or null. */
    @Nullable
    public Device device(BlockPos pos) {
        grid.beginTick();
        return grid.device(pos.asLong());
    }

    /** Makes sure the block at {@code pos} has a device, creating it from the block if needed. */
    @Nullable
    public Device ensureDevice(BlockPos pos, BlockState state) {
        Device d = device(pos);
        if (d == null && state.getBlock() instanceof ElectricalBlock eb) {
            d = eb.createDevice(pos.asLong(), state);
            grid.addDevice(d);
            setDirty();
        }
        return d;
    }

    /** Swaps the device at the same position for another with the same terminals, keeping its cables. */
    public void replaceDevice(Device device) {
        grid.beginTick();
        grid.replaceDevice(device);
        setDirty();
    }

    /** Removes the device at {@code pos}; returns the cables that were attached (for drops). */
    public List<CableLink> removeDevice(BlockPos pos) {
        long id = pos.asLong();
        if (grid.removeDevice(id) == null) {
            return List.of();
        }
        List<CableLink> removed = new ArrayList<>();
        cables.removeIf(c -> {
            if (c.touches(id)) {
                removed.add(c);
                return true;
            }
            return false;
        });
        setDirty();
        if (!removed.isEmpty()) {
            syncCables();
        }
        return removed;
    }

    // ---- cables ----------------------------------------------------------------

    public List<CableLink> cables() {
        return Collections.unmodifiableList(cables);
    }

    public List<CableLink> cablesAt(BlockPos pos) {
        long id = pos.asLong();
        List<CableLink> out = new ArrayList<>();
        for (CableLink c : cables) {
            if (c.touches(id)) {
                out.add(c);
            }
        }
        return out;
    }

    @Nullable
    public CableLink findCable(BlockPos a, int portA, BlockPos b, int portB) {
        for (CableLink c : cables) {
            if (c.joins(a.asLong(), portA, b.asLong(), portB)) {
                return c;
            }
        }
        return null;
    }

    /** Joins two ports with a cable. Both blocks must already have devices. */
    public CableLink connect(BlockPos a, int portA, BlockPos b, int portB, Wire.Gauge gauge, double length) {
        Cable cable = grid.connectPorts(a.asLong(), portA, b.asLong(), portB, gauge, length);
        CableLink link = new CableLink(a.asLong(), portA, b.asLong(), portB, gauge, length, cable, false);
        cables.add(link);
        setDirty();
        syncCables();
        return link;
    }

    /** Busbar resistance comes from a short length of heavy cable. */
    public static final double BUSBAR_LENGTH = 0.5;

    /**
     * Joins two blocks of a multiblock with an internal busbar on port 0, unless they're
     * already joined. Both blocks must already have devices.
     */
    public void connectBusbar(BlockPos a, BlockPos b) {
        if (findCable(a, 0, b, 0) != null) {
            return;
        }
        Cable cable = grid.connectPorts(a.asLong(), 0, b.asLong(), 0, Wire.Gauge.HEAVY, BUSBAR_LENGTH);
        cables.add(new CableLink(a.asLong(), 0, b.asLong(), 0, Wire.Gauge.HEAVY, BUSBAR_LENGTH, cable, true));
        setDirty();
    }

    public void disconnect(CableLink link) {
        if (cables.remove(link)) {
            grid.disconnect(link.cable());
            setDirty();
            syncCables();
        }
    }

    // ---- ticking ---------------------------------------------------------------

    void beginTick() {
        grid.beginTick();
    }

    void endTick() {
        if (grid.devices().isEmpty()) {
            return;
        }
        grid.endTick(TICK_SECONDS, SOLVER);
        setDirty(); // charge, temperatures etc. change every tick
    }

    /** Direct access for debugging commands. */
    public ElectricalGrid grid() {
        grid.beginTick();
        return grid;
    }

    // ---- client sync -------------------------------------------------------------

    public CableSyncPayload syncPayload() {
        List<CableSyncPayload.Entry> entries = new ArrayList<>(cables.size());
        for (CableLink c : cables) {
            if (c.busbar()) {
                continue; // drawn by the multiblock's own renderer
            }
            entries.add(new CableSyncPayload.Entry(c.a(), c.portA(), c.b(), c.portB(), c.gauge().ordinal()));
        }
        return new CableSyncPayload(entries);
    }

    private void syncCables() {
        if (level != null) {
            PacketDistributor.sendToPlayersInDimension(level, syncPayload());
        }
    }

    // ---- persistence ---------------------------------------------------------------

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        grid.beginTick(); // never read devices while a solver thread is writing them
        ListTag devices = new ListTag();
        for (Device d : grid.devices()) {
            CompoundTag dt = DeviceCodecs.save(d);
            if (dt != null) {
                devices.add(dt);
            }
        }
        tag.put("Devices", devices);
        ListTag cableTags = new ListTag();
        for (CableLink c : cables) {
            CompoundTag ct = new CompoundTag();
            ct.putLong("A", c.a());
            ct.putInt("PortA", c.portA());
            ct.putLong("B", c.b());
            ct.putInt("PortB", c.portB());
            ct.putString("Gauge", c.gauge().name());
            ct.putDouble("Length", c.length());
            ct.putBoolean("Busbar", c.busbar());
            ct.putDouble("TempPos", c.cable().positive().temperatureC());
            ct.putDouble("TempNeg", c.cable().negative().temperatureC());
            cableTags.add(ct);
        }
        tag.put("Cables", cableTags);
        return tag;
    }

    private static LevelGrid load(CompoundTag tag, HolderLookup.Provider registries) {
        LevelGrid lg = new LevelGrid();
        for (Tag t : tag.getList("Devices", Tag.TAG_COMPOUND)) {
            Device d = DeviceCodecs.load((CompoundTag) t);
            if (d != null) {
                lg.grid.addDevice(d);
            }
        }
        for (Tag t : tag.getList("Cables", Tag.TAG_COMPOUND)) {
            CompoundTag ct = (CompoundTag) t;
            try {
                Wire.Gauge gauge = Wire.Gauge.valueOf(ct.getString("Gauge"));
                Cable cable = lg.grid.connectPorts(ct.getLong("A"), ct.getInt("PortA"), ct.getLong("B"),
                    ct.getInt("PortB"), gauge, ct.getDouble("Length"));
                restoreTemp(cable.positive(), ct.getDouble("TempPos"));
                restoreTemp(cable.negative(), ct.getDouble("TempNeg"));
                lg.cables.add(new CableLink(ct.getLong("A"), ct.getInt("PortA"), ct.getLong("B"),
                    ct.getInt("PortB"), gauge, ct.getDouble("Length"), cable, ct.getBoolean("Busbar")));
            } catch (IllegalArgumentException e) {
                Voltaic.LOGGER.warn("Dropping invalid cable {}: {}", ct, e.getMessage());
            }
        }
        return lg;
    }

    private static void restoreTemp(Connection c, double temp) {
        if (temp != 0) {
            c.setTemperatureC(temp);
        }
    }

    private static final class SolverThreadFactory implements java.util.concurrent.ThreadFactory {
        private final AtomicInteger count = new AtomicInteger();

        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "Voltaic Solver " + count.incrementAndGet());
            t.setDaemon(true);
            return t;
        }
    }
}
