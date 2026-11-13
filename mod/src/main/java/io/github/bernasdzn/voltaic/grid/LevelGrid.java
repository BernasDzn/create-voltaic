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
import io.github.bernasdzn.voltaic.VoltaicConfig;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.network.CableHeatPayload;
import io.github.bernasdzn.voltaic.network.CableSyncPayload;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.board.BoardHost;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.lockstep.LockstepSimulator;
import io.github.bernasdzn.voltaic.solver.grid.Cable;
import io.github.bernasdzn.voltaic.solver.grid.Connection;
import io.github.bernasdzn.voltaic.solver.grid.Terminal;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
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
        Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() / 2)), new SolverThreadFactory("Voltaic Solver "));

    /** Circuit boards run on their own threads, so a slow board never holds up a network. */
    private static final ExecutorService BOARDS = Executors.newFixedThreadPool(
        Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() / 2)), new SolverThreadFactory("Voltaic Board "));

    private final ElectricalGrid grid = new ElectricalGrid();
    private final BoardHost boards = new BoardHost(grid);
    private final List<CableLink> cables = new ArrayList<>();
    /** Auxiliary device ids of two-device blocks, by block position. */
    private final Map<Long, Long> auxIds = new HashMap<>();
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
            if (eb.auxPortStart(state) >= 0) {
                long aux = allocateAuxId(pos);
                Device[] both = eb.createDevices(pos.asLong(), aux, state);
                d = both[0];
                grid.addDevice(both[0]);
                grid.addDevice(both[1]);
                auxIds.put(pos.asLong(), aux);
            } else {
                d = eb.createDevice(pos.asLong(), state);
                grid.addDevice(d);
            }
            setDirty();
        }
        return d;
    }

    /** The auxiliary device of a two-device block (a rectifier's DC side), or null. */
    @Nullable
    public Device auxDevice(BlockPos pos) {
        grid.beginTick();
        Long aux = auxIds.get(pos.asLong());
        return aux == null ? null : grid.device(aux);
    }

    /**
     * Auxiliary devices need ids that no block can have. Valid block heights stop
     * at |y| = 2032, so ids at y = -2048..-2033 in the block's own column are free.
     */
    private long allocateAuxId(BlockPos pos) {
        for (int k = 0; k < 16; k++) {
            long id = BlockPos.asLong(pos.getX(), -2048 + k, pos.getZ());
            if (grid.device(id) == null && !auxIds.containsValue(id)) {
                return id;
            }
        }
        throw new IllegalStateException("too many two-device blocks in one column at " + pos);
    }

    /** Grid device and port behind a block's port: the auxiliary device for its upper ports. */
    private long[] devicePort(BlockPos pos, int port) {
        BlockState state = level == null ? null : level.getBlockState(pos);
        if (state != null && state.getBlock() instanceof ElectricalBlock eb) {
            int start = eb.auxPortStart(state);
            Long aux = auxIds.get(pos.asLong());
            if (start >= 0 && port >= start && aux != null) {
                return new long[] {aux, port - start};
            }
        }
        return new long[] {pos.asLong(), port};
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
        Long aux = auxIds.remove(id);
        if (aux != null) {
            grid.removeDevice(aux);
        }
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
        long[] da = devicePort(a, portA);
        long[] db = devicePort(b, portB);
        Cable cable = grid.connectPorts(da[0], (int) da[1], db[0], (int) db[1], gauge, length);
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

    // ---- cable heat ----------------------------------------------------------------

    /** Ticks between cable heat checks. */
    private static final int HEAT_INTERVAL = 10;
    /** Insulation starts to smoke above this conductor temperature. */
    public static final double SMOKE_C = 150;
    private boolean sentHeat;

    /**
     * Every few ticks: smokes overheated cables, burns through the ones past the burnout
     * temperature, and sends temperatures to clients so hot cables glow.
     */
    void serviceCables(long gameTime) {
        if (level == null || gameTime % HEAT_INTERVAL != 0 || cables.isEmpty()) {
            return;
        }
        grid.beginTick();
        boolean burnout = VoltaicConfig.CABLE_BURNOUT.get();
        double burnoutC = VoltaicConfig.BURNOUT_TEMPERATURE.get();
        List<CableLink> burnt = new ArrayList<>();
        List<Short> temps = new ArrayList<>();
        boolean anyHot = false;
        for (CableLink c : cables) {
            if (c.busbar()) {
                continue;
            }
            double t = c.cable().temperatureC();
            temps.add((short) Math.round(Math.max(-100, Math.min(3000, t))));
            if (t > c.gauge().maxTemperatureC) {
                anyHot = true;
            }
            if (t > SMOKE_C) {
                Vec3 mid = midpoint(c);
                level.sendParticles(t > burnoutC * 0.8 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE,
                    mid.x, mid.y, mid.z, 3, 0.3, 0.05, 0.3, 0.01);
            }
            if (burnout && t > burnoutC) {
                burnt.add(c);
            }
        }
        if (anyHot || sentHeat) {
            short[] arr = new short[temps.size()];
            for (int i = 0; i < arr.length; i++) {
                arr[i] = temps.get(i);
            }
            PacketDistributor.sendToPlayersInDimension(level, new CableHeatPayload(arr));
            sentHeat = anyHot;
        }
        for (CableLink c : burnt) {
            burnThrough(c);
        }
    }

    private Vec3 midpoint(CableLink c) {
        return anchor(c.posA(), c.portA()).add(anchor(c.posB(), c.portB())).scale(0.5).subtract(0, 0.3, 0);
    }

    private Vec3 anchor(BlockPos pos, int port) {
        BlockState state = level.getBlockState(pos);
        Vec3 local = state.getBlock() instanceof ElectricalBlock eb ? eb.portAnchor(state, port) : new Vec3(.5, .5, .5);
        return Vec3.atLowerCornerOf(pos).add(local);
    }

    /** The insulation burns and the conductor parts: the cable breaks and drops some of its copper. */
    private void burnThrough(CableLink c) {
        Vec3 mid = midpoint(c);
        disconnect(c);
        level.playSound(null, BlockPos.containing(mid), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.0f, 0.8f);
        level.sendParticles(ParticleTypes.FLAME, mid.x, mid.y, mid.z, 12, 0.3, 0.1, 0.3, 0.02);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, mid.x, mid.y, mid.z, 10, 0.3, 0.1, 0.3, 0.02);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, mid.x, mid.y, mid.z, 16, 0.2, 0.2, 0.2, 0.5);
        int salvage = VoltaicItems.spoolsFor(c.length()) / 2;
        if (salvage > 0) {
            Block.popResource(level, BlockPos.containing(mid), new ItemStack(VoltaicItems.spool(c.gauge()), salvage));
        }
    }

    // ---- ticking ---------------------------------------------------------------

    void beginTick() {
        grid.beginTick();
        boards.beginTick();
    }

    void endTick() {
        if (grid.devices().isEmpty()) {
            return;
        }
        grid.endTick(TICK_SECONDS, SOLVER);
        boards.endTick(TICK_SECONDS, BOARDS);
        setDirty(); // charge, temperatures etc. change every tick
    }

    // ---- circuit boards ----------------------------------------------------------

    /**
     * How a card's board is keeping up, or null if it isn't running. Waits for the
     * boards in flight, so the board's circuit can be read too.
     */
    @Nullable
    public LockstepSimulator.Board boardEntry(BoardDevice device) {
        grid.beginTick();
        boards.simulator().beginTick();
        return boards.entry(device);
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
            // the grid ends, which differ from the block ends for two-device blocks
            ct.putLong("DevA", c.cable().positive().a().device());
            ct.putInt("TermA", c.cable().positive().a().index());
            ct.putInt("TermNegA", c.cable().negative().a().index());
            ct.putLong("DevB", c.cable().positive().b().device());
            ct.putInt("TermB", c.cable().positive().b().index());
            ct.putInt("TermNegB", c.cable().negative().b().index());
            cableTags.add(ct);
        }
        tag.put("Cables", cableTags);
        ListTag auxTags = new ListTag();
        for (Map.Entry<Long, Long> e : auxIds.entrySet()) {
            CompoundTag at = new CompoundTag();
            at.putLong("Pos", e.getKey());
            at.putLong("Aux", e.getValue());
            auxTags.add(at);
        }
        tag.put("AuxDevices", auxTags);
        return tag;
    }

    private static LevelGrid load(CompoundTag tag, HolderLookup.Provider registries) {
        LevelGrid lg = new LevelGrid();
        for (Tag t : tag.getList("AuxDevices", Tag.TAG_COMPOUND)) {
            lg.auxIds.put(((CompoundTag) t).getLong("Pos"), ((CompoundTag) t).getLong("Aux"));
        }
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
                Cable cable;
                if (ct.contains("DevA")) {
                    double len = ct.getDouble("Length");
                    long devA = ct.getLong("DevA"), devB = ct.getLong("DevB");
                    cable = new Cable(
                        lg.grid.connect(new Terminal(devA, ct.getInt("TermA")), new Terminal(devB, ct.getInt("TermB")),
                            gauge, len),
                        lg.grid.connect(new Terminal(devA, ct.getInt("TermNegA")),
                            new Terminal(devB, ct.getInt("TermNegB")), gauge, len));
                } else {
                    cable = lg.grid.connectPorts(ct.getLong("A"), ct.getInt("PortA"), ct.getLong("B"),
                        ct.getInt("PortB"), gauge, ct.getDouble("Length"));
                }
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
        private final String prefix;

        SolverThreadFactory(String prefix) {
            this.prefix = prefix;
        }

        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, prefix + count.incrementAndGet());
            t.setDaemon(true);
            return t;
        }
    }
}
