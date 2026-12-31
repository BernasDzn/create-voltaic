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
import io.github.bernasdzn.voltaic.content.challenge.Challenges;
import io.github.bernasdzn.voltaic.content.railway.OverheadLine;
import io.github.bernasdzn.voltaic.content.railway.RailNet;
import io.github.bernasdzn.voltaic.content.railway.Railways;
import io.github.bernasdzn.voltaic.network.CableHeatPayload;
import io.github.bernasdzn.voltaic.network.CableNewsPayload;
import io.github.bernasdzn.voltaic.network.CableSyncPayload;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.board.BoardHost;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.lockstep.LockstepSimulator;
import io.github.bernasdzn.voltaic.solver.grid.Cable;
import io.github.bernasdzn.voltaic.solver.grid.Connection;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.grid.Terminal;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Frame;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.TractionDevice;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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

    // every core but one: the server thread mostly sleeps while they run, and a base with hundreds
    // of small circuits on alternating current needs them all (on half the cores of a four-core
    // machine 800 lamps, each on its own transformer, ran at 60 % speed, on three at 90 %)
    private static final ExecutorService SOLVER = Executors.newFixedThreadPool(
        Math.max(1, Math.min(8, Runtime.getRuntime().availableProcessors() - 1)), new SolverThreadFactory("Voltaic Solver "));

    /** Circuit boards run on their own threads, so a slow board never holds up a network. */
    // every core but one: a radio set or a logic board each takes a thread for its tick, and
    // the server thread mostly sleeps while they run. The networks, done in a few
    // milliseconds, share the cores with them; leaving a core free for those too cut a
    // four-core machine to two boards at a time, and a computer sending by radio lost bits
    private static final ExecutorService BOARDS = Executors.newFixedThreadPool(
        Math.max(1, Math.min(8, Runtime.getRuntime().availableProcessors() - 1)), new SolverThreadFactory("Voltaic Board "));

    private final ElectricalGrid grid = new ElectricalGrid();
    private final BoardHost boards = new BoardHost(grid);
    private final Buses buses = new Buses(grid);
    private final List<CableLink> cables = new ArrayList<>();
    /** The same by the blocks they end at: a big base has thousands of wires. */
    private final Map<Long, List<CableLink>> cablesByBlock = new HashMap<>();
    /** Those that pantographs run along. */
    private final OverheadLine<CableLink> overhead = new OverheadLine<>();
    private final Railways railways = new Railways(this);
    private final io.github.bernasdzn.voltaic.content.control.Telecontrol telecontrol = new io.github.bernasdzn.voltaic.content.control.Telecontrol();
    /** Auxiliary device ids of two-device blocks, by block position. */
    private final Map<Long, Long> auxIds = new HashMap<>();
    @Nullable
    private ServerLevel level;

    private LevelGrid() {
        grid.setFaultHandler(this::networkFailed);
    }

    public static LevelGrid get(ServerLevel level) {
        LevelGrid grid = level.getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(LevelGrid::new, LevelGrid::load, null), NAME);
        grid.level = level;
        return grid;
    }

    @Nullable
    ServerLevel level() {
        return level;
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
        if (d != null && d.frame() == null && state.getBlock() instanceof ElectricalBlock eb && eb.hasFrame(state)) {
            // a machine saved before it had an earth terminal
            grid.fitFrame(d, eb.frameRating(state));
            setDirty();
        }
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
                if (eb.hasFrame(state)) {
                    Frame.fit(d, eb.frameRating(state));
                }
                grid.addDevice(d);
                touchBus(d);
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

    /** An id for a device that no block has, near {@code pos}: see {@link #allocateAuxId}. */
    public long spareId(BlockPos pos) {
        for (int dx = 0; ; dx++) {
            try {
                return allocateAuxId(pos.offset(dx, 0, 0));
            } catch (IllegalStateException full) {
                if (dx > 64) {
                    throw full;
                }
            }
        }
    }

    /** The outstations of control rooms. */
    public io.github.bernasdzn.voltaic.content.control.Telecontrol telecontrol() {
        return telecontrol;
    }

    // ---- railways ----------------------------------------------------------------

    /** The contact wires over the tracks. */
    public OverheadLine<CableLink> overhead() {
        return overhead;
    }

    public io.github.bernasdzn.voltaic.content.railway.Guideways guideways() {
        return railways.guideways();
    }

    public RailNet rails() {
        return railways.rails();
    }

    /** Has a contact wire where its brackets hold it; without this it is still a wire, but one no pantograph finds. */
    private void hang(CableLink link, Vec3 a, Vec3 b) {
        if (link.gauge() == Wire.Gauge.CONTACT) {
            overhead.add(link, a, b);
        }
    }

    private void hang(CableLink link) {
        if (level != null && link.gauge() == Wire.Gauge.CONTACT) {
            hang(link, WireGeometry.anchor(level, link.posA(), link.termA()), WireGeometry.anchor(level, link.posB(), link.termB()));
        }
    }

    /** Grid terminal behind block terminal {@code term} (the + or - pole of port term / 2). */
    private Terminal deviceTerminal(BlockPos pos, int term) {
        BlockState frameState = level == null ? null : level.getBlockState(pos);
        if (frameState != null && frameState.getBlock() instanceof ElectricalBlock feb && feb.isFrameTerminal(frameState, term)) {
            Device d = grid.device(pos.asLong());
            if (d == null) {
                throw new IllegalArgumentException("no device at " + pos);
            }
            grid.fitFrame(d, feb.frameRating(frameState));
            return new Terminal(pos.asLong(), d.frameTerminal());
        }
        long[] dp = devicePort(pos, term / 2);
        Device d = grid.device(dp[0]);
        if (d == null) {
            throw new IllegalArgumentException("no device at " + pos);
        }
        int port = (int) dp[1];
        if (port >= d.portCount()) {
            throw new IllegalArgumentException("no terminal " + term + " at " + pos);
        }
        return new Terminal(dp[0], term % 2 == 0 ? d.positiveTerminal(port) : d.negativeTerminal(port));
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

    /**
     * Swaps the device at the same position for another, keeping its cables. Cables on
     * terminals the new device doesn't have come off; they are returned (for drops).
     */
    public List<CableLink> replaceDevice(Device device) {
        grid.beginTick();
        List<CableLink> dropped = new ArrayList<>();
        long id = device.id();
        Device old = grid.device(id);
        int n = old != null && old.frame() != null && device.frame() == null
            && device.terminalCount() == old.terminalCount() ? old.allTerminals() : device.allTerminals();
        for (CableLink c : cablesByBlock.getOrDefault(id, List.of())) {
            if ((c.a() == id && c.termA() >= n) || (c.b() == id && c.termB() >= n)) {
                dropped.add(c);
            }
        }
        dropped.forEach(this::takeOff);
        grid.replaceDevice(device); // drops the grid side of those wires
        touchBus(device);
        setDirty();
        return dropped;
    }

    // ---- buses -----------------------------------------------------------------

    /** Lightning close by: every radio set in the dimension crackles with it. */
    public void crackle(double amps, int strokes) {
        boards.radio().flash(amps, strokes);
    }

    /** The boards, screens and keyboards that are plugged together. */
    public Buses buses() {
        return buses;
    }

    private void touchBus(Device device) {
        if (device instanceof BoardDevice) {
            buses.touch(device.id());
        }
    }

    /** Plugs together what has come to a bus, and takes the wires off posts that are inside one now. */
    private void serviceBuses() {
        if (level == null) {
            return;
        }
        for (long id : buses.tick(level)) {
            BlockPos pos = BlockPos.of(id);
            Board board = grid.device(id) instanceof BoardDevice d ? d.board() : null;
            for (CableLink c : cablesAt(pos)) {
                if (board != null && (c.a() == id && board.pinPlugged(c.termA()) || c.b() == id && board.pinPlugged(c.termB()))) {
                    disconnect(c);
                    dropCable(c, pos);
                }
            }
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof CircuitBoardBlockEntity be) {
                be.deviceReplaced();
            }
            setDirty();
        }
    }

    /** Drops the wire of a cable that came off at {@code pos} (a busbar is part of the structure). */
    public void dropCable(CableLink cable, BlockPos pos) {
        if (level != null && !cable.busbar()) {
            Block.popResource(level, pos, new ItemStack(VoltaicItems.spool(cable.gauge()), VoltaicItems.spoolsFor(cable.length())));
        }
    }

    /** Removes the device at {@code pos}; returns the cables that were attached (for drops). */
    public List<CableLink> removeDevice(BlockPos pos) {
        long id = pos.asLong();
        Long aux = auxIds.remove(id);
        if (aux != null) {
            grid.removeDevice(aux);
        }
        Device gone = grid.removeDevice(id);
        if (gone == null) {
            return List.of();
        }
        touchBus(gone);
        Exchanges.left(this, gone);
        telecontrol.left(id);
        List<CableLink> removed = cablesAt(pos);
        removed.forEach(this::takeOff);
        setDirty();
        return removed;
    }

    // ---- cables ----------------------------------------------------------------

    public List<CableLink> cables() {
        return Collections.unmodifiableList(cables);
    }

    public List<CableLink> cablesAt(BlockPos pos) {
        return new ArrayList<>(cablesByBlock.getOrDefault(pos.asLong(), List.of()));
    }

    private void putUp(CableLink link) {
        cables.add(link);
        if (!link.busbar() && !cameDown.remove(entry(link))) {
            wentUp.add(entry(link));
        }
        cablesByBlock.computeIfAbsent(link.a(), k -> new ArrayList<>(2)).add(link);
        if (link.b() != link.a()) {
            cablesByBlock.computeIfAbsent(link.b(), k -> new ArrayList<>(2)).add(link);
        }
    }

    private boolean takeOff(CableLink link) {
        for (long end : new long[] {link.a(), link.b()}) {
            List<CableLink> there = cablesByBlock.get(end);
            if (there != null && there.remove(link) && there.isEmpty()) {
                cablesByBlock.remove(end);
            }
        }
        if (!cables.remove(link)) {
            return false;
        }
        overhead.remove(link);
        if (!link.busbar() && !wentUp.remove(entry(link))) {
            cameDown.add(entry(link));
        }
        return true;
    }

    @Nullable
    public CableLink findCable(BlockPos a, int termA, BlockPos b, int termB) {
        for (CableLink c : cablesByBlock.getOrDefault(a.asLong(), List.of())) {
            if (c.joins(a.asLong(), termA, b.asLong(), termB)) {
                return c;
            }
        }
        return null;
    }

    /**
     * Joins two block terminals with a single wire. Both blocks must already have devices. The
     * two ends may be on the same block: a wire from a source's + to its own - is a dead short.
     */
    public CableLink connect(BlockPos a, int termA, BlockPos b, int termB, Wire.Gauge gauge, double length) {
        if (a.equals(b) && termA == termB) {
            throw new IllegalArgumentException("a wire needs two different terminals");
        }
        Connection wire = grid.connect(deviceTerminal(a, termA), deviceTerminal(b, termB), gauge, length);
        CableLink link = new CableLink(a.asLong(), termA, b.asLong(), termB, gauge, length, wire, false);
        putUp(link);
        hang(link);
        setDirty();
        return link;
    }

    /**
     * Spoils a wire that looks sound from outside: corroded under its lug, or broken inside the insulation.
     * Only a meter tells, and only a new wire helps.
     */
    public void spoil(CableLink link, double ohms) {
        grid.beginTick();
        link.wire().setFlaw(ohms);
        setDirty();
    }

    /** Busbar resistance comes from a short length of heavy cable. */
    public static final double BUSBAR_LENGTH = 0.5;

    /**
     * Joins two blocks of a multiblock with internal busbars, + to + and - to - on port 0,
     * unless they're already joined. Both blocks must already have devices.
     */
    public void connectBusbar(BlockPos a, BlockPos b) {
        for (int t = 0; t < 2; t++) {
            if (findCable(a, t, b, t) != null) {
                continue;
            }
            Connection wire = grid.connect(deviceTerminal(a, t), deviceTerminal(b, t), Wire.Gauge.HEAVY,
                BUSBAR_LENGTH);
            putUp(new CableLink(a.asLong(), t, b.asLong(), t, Wire.Gauge.HEAVY, BUSBAR_LENGTH, wire, true));
        }
        setDirty();
    }

    /** Joins two terminals of blocks that stand side by side with an internal strap, unless there is one. */
    public void strap(BlockPos a, int termA, BlockPos b, int termB) {
        if (findCable(a, termA, b, termB) == null) {
            Connection wire = grid.connect(deviceTerminal(a, termA), deviceTerminal(b, termB), Wire.Gauge.HEAVY, BUSBAR_LENGTH);
            putUp(new CableLink(a.asLong(), termA, b.asLong(), termB, Wire.Gauge.HEAVY, BUSBAR_LENGTH, wire, true));
            setDirty();
        }
    }

    // ---- copied wires ------------------------------------------------------------------

    /** A wire copied with its blocks (see {@link WireMemory}), waiting for both ends. */
    private record PendingWire(BlockPos a, int termA, BlockPos b, int termB, Wire.Gauge gauge, double length,
                               boolean busbar, long since) {}

    /** Ticks a copied wire waits for its far block (and the blocks for their terminals). */
    private static final int PENDING_TICKS = 40;
    private final List<PendingWire> pending = new ArrayList<>();

    /**
     * Strings a wire that was copied with its blocks, once the blocks at both ends are
     * electrical blocks with those terminals; dropped if they aren't within a couple of
     * seconds (the far block wasn't copied, or isn't the same block).
     */
    public void restoreWire(BlockPos a, int termA, BlockPos b, int termB, Wire.Gauge gauge, double length,
                            boolean busbar) {
        if (level != null) {
            pending.add(new PendingWire(a.immutable(), termA, b.immutable(), termB, gauge, length, busbar,
                level.getGameTime()));
        }
    }

    /** Calls {@code to} with every wire that is still to come to the block at {@code pos}. */
    void pendingAt(BlockPos pos, Consumer<CableLink> to) {
        for (PendingWire w : pending) {
            if (w.a.equals(pos) || w.b.equals(pos)) {
                to.accept(new CableLink(w.a.asLong(), w.termA, w.b.asLong(), w.termB, w.gauge, w.length, null, w.busbar));
            }
        }
    }

    /** Each tick, after the blocks have ticked: strings the copied wires whose ends are both ready. */
    private void servicePending() {
        if (pending.isEmpty() || level == null) {
            return;
        }
        long now = level.getGameTime();
        List<PendingWire> work = new ArrayList<>(pending);
        pending.clear();
        for (PendingWire w : work) {
            if (findCable(w.a, w.termA, w.b, w.termB) != null) {
                continue; // the far end strung it already
            }
            if (!level.isLoaded(w.a) || !level.isLoaded(w.b)
                || !(level.getBlockState(w.a).getBlock() instanceof ElectricalBlock)
                || !(level.getBlockState(w.b).getBlock() instanceof ElectricalBlock)
                || !ready(w.a) || !ready(w.b) || !tryConnect(w)) {
                if (level.isLoaded(w.a) && level.isLoaded(w.b) && !(awake(w.a) && awake(w.b))) {
                    // a big thing placed beyond where the world goes on: its far blocks haven't woken up yet
                    pending.add(new PendingWire(w.a, w.termA, w.b, w.termB, w.gauge, w.length, w.busbar, now));
                } else if (now - w.since < PENDING_TICKS) {
                    pending.add(w);
                }
            }
        }
    }

    /** Whether block entities tick there: a chunk can be loaded and too far from everybody for that. */
    private boolean awake(BlockPos pos) {
        long chunk = ChunkPos.asLong(pos);
        return level.shouldTickBlocksAt(chunk) && level.areEntitiesLoaded(chunk) && level.getChunkAt(pos).getFullStatus().isOrAfter(FullChunkStatus.BLOCK_TICKING);
    }

    /** Whether the block has its device: its block entity sees to that, or a wire's coming if it has none (a lightning rod). */
    private boolean ready(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return (state.hasBlockEntity() ? device(pos) : ensureDevice(pos, state)) != null;
    }

    private boolean tryConnect(PendingWire w) {
        try {
            if (w.a.equals(w.b) && w.termA == w.termB) {
                return true; // nonsense: drop it
            }
            Connection wire = grid.connect(deviceTerminal(w.a, w.termA), deviceTerminal(w.b, w.termB), w.gauge, w.length);
            CableLink link = new CableLink(w.a.asLong(), w.termA, w.b.asLong(), w.termB, w.gauge, w.length, wire, w.busbar);
            putUp(link);
            hang(link);
            setDirty();
            return true;
        } catch (IllegalArgumentException e) {
            return false; // a terminal that isn't there yet (a board before its card is read)
        }
    }

    public void disconnect(CableLink link) {
        if (takeOff(link)) {
            grid.disconnect(link.wire());
            setDirty();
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
    private void serviceCables(long gameTime) {
        if (level == null || gameTime % HEAT_INTERVAL != 0 || cables.isEmpty()) {
            return;
        }
        grid.beginTick();
        boolean burnout = VoltaicConfig.CABLE_BURNOUT.get();
        double burnoutC = VoltaicConfig.BURNOUT_TEMPERATURE.get();
        List<CableLink> burnt = new ArrayList<>();
        Map<CableSyncPayload.Entry, Short> hot = new HashMap<>();
        for (CableLink c : cables) {
            if (c.busbar()) {
                continue;
            }
            double t = c.wire().temperatureC();
            if (t > c.gauge().maxTemperatureC) {
                hot.put(entry(c), (short) Math.round(Math.min(3000, t)));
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
        if (!hot.isEmpty() || sentHeat) {
            PacketDistributor.sendToPlayersInDimension(level, new CableHeatPayload(hot));
            sentHeat = !hot.isEmpty();
        }
        for (CableLink c : burnt) {
            burnThrough(c);
        }
    }

    private Vec3 midpoint(CableLink c) {
        return anchor(c.posA(), c.termA()).add(anchor(c.posB(), c.termB())).scale(0.5).subtract(0, 0.3, 0);
    }

    private Vec3 anchor(BlockPos pos, int term) {
        if (!level.isLoaded(pos)) {
            return Vec3.atCenterOf(pos); // close enough for smoke; don't load a chunk for it
        }
        BlockState state = level.getBlockState(pos);
        Vec3 local = state.getBlock() instanceof ElectricalBlock eb ? eb.terminalAnchor(level, pos, state, term)
            : new Vec3(.5, .5, .5);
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
            // a long line's middle may hang over unloaded land: then it drops at an end
            BlockPos drop = BlockPos.containing(mid);
            if (!level.isLoaded(drop)) {
                drop = level.isLoaded(c.posA()) ? c.posA() : c.posB();
            }
            Block.popResource(level, drop, new ItemStack(VoltaicItems.spool(c.gauge()), salvage));
        }
    }

    // ---- ticking ---------------------------------------------------------------

    /**
     * Waits for the solves, swaps values between networks and boards, and sends the boards off again:
     * the game only ever deals with a board through its {@link BoardDevice}, which keeps what it is told
     * until the next swap, so they can use the cores that stand idle while the game does its tick.
     * The networks wait for {@link #endTick}, as the game changes them. {@code spareNanos}: how long
     * from now the server will not wait for the boards (see {@link TickClock}).
     */
    void beginTick(long spareNanos) {
        long t0 = System.nanoTime();
        grid.beginTick();
        long waited = System.nanoTime() - t0;
        boards.beginTick();
        load = new Load(waited, boards.waitNanos(), boards.swapNanos(), 0, 0);
        io.github.bernasdzn.voltaic.content.surge.Lightning.service(level, this, SOLVER);
        io.github.bernasdzn.voltaic.content.television.Televisions.tick(level, this, SOLVER);
        io.github.bernasdzn.voltaic.content.solar.Daylight.service(level, grid);
        telecontrol.service(level, this);
        Runnable look = whenIdle;
        if (look != null) {
            look.run();
        }
        Challenges.look(level, this);
        if (!grid.devices().isEmpty()) {
            boards.endTick(TICK_SECONDS, BOARDS, spareNanos - (System.nanoTime() - t0));
        }
    }

    private Runnable whenIdle;

    /** Has {@code look} (or null for nobody) called in every tick when networks and boards both stand still, before the boards go on. */
    public void setWhenIdle(@Nullable Runnable look) {
        whenIdle = look;
    }

    /**
     * What the grid cost the server thread in the last tick, in nanoseconds: waiting for networks
     * and for boards that were still being solved, swapping values with the boards, looking after
     * wires and machine frames, and starting the networks (rebuilding changed ones first).
     */
    public record Load(long networksWait, long boardsWait, long swap, long service, long start) {
        public long total() {
            return networksWait + boardsWait + swap + service + start;
        }

        Load serviced(long nanos) {
            return new Load(networksWait, boardsWait, swap, nanos, start);
        }

        Load started(long nanos) {
            return new Load(networksWait, boardsWait, swap, service, nanos);
        }
    }

    private Load load = new Load(0, 0, 0, 0, 0);
    private Load lastLoad = load;

    /** The last whole tick's (see {@link Load}). */
    public Load lastLoad() {
        return lastLoad;
    }

    /** While the grid is idle, at the start of a tick: hot wires, and machine frames and who touches them. */
    void service(long gameTime) {
        long t0 = System.nanoTime();
        serviceCables(gameTime);
        io.github.bernasdzn.voltaic.content.earthing.FrameService.service(level, this);
        railways.service(level);
        load = load.serviced(System.nanoTime() - t0);
    }

    /** Starts the networks. {@code spareNanos}: how long from now the server will not wait for them (see {@link TickClock}). */
    void endTick(long spareNanos) {
        long t0 = System.nanoTime();
        serviceBuses();
        servicePending();
        sendCables();
        if (!grid.devices().isEmpty()) {
            pauseUnloaded();
            grid.endTick(TICK_SECONDS, SOLVER, spareNanos - (System.nanoTime() - t0));
            setDirty(); // charge, temperatures etc. change every tick
        }
        lastLoad = load.started(System.nanoTime() - t0);
    }

    /** How often running networks are looked over for having gone out of the loaded world, ticks. */
    private static final int PAUSE_INTERVAL = 20;
    private int pauseClock;

    /**
     * Networks with every block in chunks that don't tick stand still, as everything else in
     * such chunks does: the wheels that drive a base stop there, so its lamps mustn't go on
     * emptying its batteries. One ticking end keeps the whole network running.
     */
    private void pauseUnloaded() {
        boolean all = ++pauseClock % PAUSE_INTERVAL == 0;
        for (Network n : grid.networks()) {
            if (all || n.isPaused()) {
                n.setPaused(!anyTicking(n));
            }
        }
    }

    private boolean anyTicking(Network n) {
        for (Device d : n.devices()) {
            if (d instanceof TractionDevice) {
                continue; // its id says where the train was once, and a train runs where nothing else does
            }
            if (railways.guideways().wakes(d, level)) {
                return true;
            }
            // a two-device block's second device has the same column, so the same chunk
            if (level.shouldTickBlocksAt(ChunkPos.asLong(BlockPos.getX(d.id()) >> 4, BlockPos.getZ(d.id()) >> 4))) {
                return true;
            }
        }
        return false;
    }

    private static final int FAULT_LOG_TICKS = 1200;
    private long nextFaultLog;

    /** A network's solve threw: the grid restarts it by itself, and the log says so, now and then. */
    private void networkFailed(ElectricalGrid.Fault fault) {
        long now = level == null ? 0 : level.getGameTime();
        if (now >= nextFaultLog) {
            nextFaultLog = now + FAULT_LOG_TICKS;
            Voltaic.LOGGER.error("The electrical network at {} failed and was restarted",
                BlockPos.of(fault.network().devices().get(0).id()).toShortString(), fault.cause());
        }
    }

    // ---- circuit boards ----------------------------------------------------------

    /** How fast a card's board runs, 1 when it keeps up with the game or stands still. Doesn't wait for it. */
    public double boardSpeed(BoardDevice device) {
        LockstepSimulator.Board entry = boards.entry(device);
        return entry == null ? 1 : entry.realtimeFactor();
    }

    /**
     * How a card's board is keeping up, or null if it isn't running. Waits for the boards in flight,
     * which take most of a tick, so the board's circuit can be read too: for tests and commands only.
     */
    @Nullable
    public LockstepSimulator.Board boardEntry(BoardDevice device) {
        grid.beginTick();
        boards.simulator().beginTick();
        return boards.entry(device);
    }

    /**
     * The wall time each board and each network may spend on a tick however busy the server
     * is, in nanoseconds, as {board, network}. On a server with time left in its tick they
     * may use that too (see {@link TickClock}).
     */
    public long[] budgets() {
        return new long[] {boards.simulator().budgetNanos(), grid.budgetNanos()};
    }

    /**
     * Sets the wall-time limits (see {@link #budgets}). GameTests that check what circuits
     * do, rather than how fast, lift them so that a slow machine can't fail them.
     */
    public void setBudgets(long[] budgets) {
        grid.beginTick();
        boards.simulator().beginTick();
        boards.simulator().setBudgetNanos(budgets[0]);
        grid.setBudgetNanos(budgets[1]);
    }

    /** Direct access for debugging commands. */
    public ElectricalGrid grid() {
        grid.beginTick();
        return grid;
    }

    // ---- client sync -------------------------------------------------------------

    /** Shows all the wires to a player who has just come. */
    void sendCables(ServerPlayer player) {
        sendCables(); // so that the next news go on from this list
        PacketDistributor.sendToPlayer(player, syncPayload());
    }

    private CableSyncPayload syncPayload() {
        List<CableSyncPayload.Entry> entries = new ArrayList<>(cables.size());
        for (CableLink c : cables) {
            if (c.busbar()) {
                continue; // drawn by the multiblock's own renderer
            }
            entries.add(entry(c));
        }
        return new CableSyncPayload(entries);
    }

    private static CableSyncPayload.Entry entry(CableLink c) {
        return new CableSyncPayload.Entry(c.a(), c.termA(), c.b(), c.termB(), c.gauge().ordinal());
    }

    /** Wires that the players haven't heard of yet, and those they don't know are gone. */
    private final Set<CableSyncPayload.Entry> wentUp = new LinkedHashSet<>(), cameDown = new LinkedHashSet<>();

    /** Tells the players of the wires at the end of the tick, once however many changed: a schematic strings hundreds. */
    private void sendCables() {
        if (wentUp.isEmpty() && cameDown.isEmpty()) {
            return;
        }
        if (level != null) {
            PacketDistributor.sendToPlayersInDimension(level, new CableNewsPayload(List.copyOf(wentUp), List.copyOf(cameDown)));
        }
        wentUp.clear();
        cameDown.clear();
    }

    // ---- persistence ---------------------------------------------------------------

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        grid.beginTick(); // never read devices while a solver thread is writing them
        boards.simulator().beginTick();
        ListTag devices = new ListTag();
        for (Device d : grid.devices()) {
            CompoundTag dt = DeviceCodecs.save(d);
            if (dt != null) {
                devices.add(dt);
            }
        }
        tag.put("Devices", devices);
        tag.put("Buses", buses.save());
        ListTag cableTags = new ListTag();
        for (CableLink c : cables) {
            CompoundTag ct = new CompoundTag();
            ct.putLong("A", c.a());
            ct.putInt("TermA", c.termA());
            ct.putLong("B", c.b());
            ct.putInt("TermB", c.termB());
            ct.putString("Gauge", c.gauge().name());
            ct.putDouble("Length", c.length());
            ct.putBoolean("Busbar", c.busbar());
            ct.putDouble("Temp", c.wire().temperatureC());
            if (c.wire().flaw() > 0) {
                ct.putDouble("Flaw", c.wire().flaw());
            }
            // the grid ends, which differ from the block ends for two-device blocks
            ct.putLong("DevA", c.wire().a().device());
            ct.putInt("DevTermA", c.wire().a().index());
            ct.putLong("DevB", c.wire().b().device());
            ct.putInt("DevTermB", c.wire().b().index());
            OverheadLine.Span<CableLink> span = overhead.span(c);
            if (span != null) {
                // trains run under it when its brackets aren't loaded, too
                ct.putDouble("AX", span.a().x);
                ct.putDouble("AY", span.a().y);
                ct.putDouble("AZ", span.a().z);
                ct.putDouble("BX", span.b().x);
                ct.putDouble("BY", span.b().y);
                ct.putDouble("BZ", span.b().z);
            }
            cableTags.add(ct);
        }
        tag.put("Wires", cableTags);
        ListTag auxTags = new ListTag();
        for (Map.Entry<Long, Long> e : auxIds.entrySet()) {
            CompoundTag at = new CompoundTag();
            at.putLong("Pos", e.getKey());
            at.putLong("Aux", e.getValue());
            auxTags.add(at);
        }
        tag.put("AuxDevices", auxTags);
        tag.put("Outstations", telecontrol.save());
        return tag;
    }

    /** A grid read back from {@link #save}, as a world load would (for save/reload tests). */
    public static LevelGrid reloaded(LevelGrid saved, HolderLookup.Provider registries) {
        return load(saved.save(new CompoundTag(), registries), registries);
    }

    private static LevelGrid load(CompoundTag tag, HolderLookup.Provider registries) {
        LevelGrid lg = new LevelGrid();
        for (Tag t : tag.getList("AuxDevices", Tag.TAG_COMPOUND)) {
            lg.auxIds.put(((CompoundTag) t).getLong("Pos"), ((CompoundTag) t).getLong("Aux"));
        }
        // boards saved before they had a terminal per pin: their wires move to the new numbering
        Map<Long, BoardDevice> legacyBoards = new HashMap<>();
        for (Tag t : tag.getList("Devices", Tag.TAG_COMPOUND)) {
            Device d;
            try {
                d = DeviceCodecs.load((CompoundTag) t);
            } catch (RuntimeException e) {
                // one bad entry mustn't take the world's whole grid with it; its block makes a new one
                Voltaic.LOGGER.error("Dropping an electrical device that can't be read: {}", t, e);
                continue;
            }
            if (d != null) {
                lg.grid.addDevice(d);
                if (d instanceof BoardDevice b && !((CompoundTag) t).getBoolean("PinTerminals")) {
                    legacyBoards.put(d.id(), b);
                }
            }
        }
        DeviceCodecs.finishLoading();
        lg.telecontrol.load(tag.getList("Outstations", Tag.TAG_COMPOUND));
        lg.buses.load(tag.getCompound("Buses")); // (before the wires: they go on its boards' posts)
        for (Tag t : tag.getList("Wires", Tag.TAG_COMPOUND)) {
            CompoundTag ct = (CompoundTag) t;
            if (!legacyBoards.isEmpty() && !remapLegacyBoardWire(ct, legacyBoards)) {
                Voltaic.LOGGER.warn("Dropping a wire on a board terminal that no longer exists: {}", ct);
                continue;
            }
            try {
                Wire.Gauge gauge = Wire.Gauge.valueOf(ct.getString("Gauge"));
                double len = ct.getDouble("Length");
                Connection wire = lg.grid.connect(new Terminal(ct.getLong("DevA"), ct.getInt("DevTermA")),
                    new Terminal(ct.getLong("DevB"), ct.getInt("DevTermB")), gauge, len);
                restoreTemp(wire, ct.getDouble("Temp"));
                if (ct.getDouble("Flaw") > 0) {
                    wire.setFlaw(ct.getDouble("Flaw"));
                }
                CableLink link = new CableLink(ct.getLong("A"), ct.getInt("TermA"), ct.getLong("B"), ct.getInt("TermB"),
                    gauge, len, wire, ct.getBoolean("Busbar"));
                lg.putUp(link);
                if (ct.contains("AX")) {
                    lg.hang(link, new Vec3(ct.getDouble("AX"), ct.getDouble("AY"), ct.getDouble("AZ")),
                        new Vec3(ct.getDouble("BX"), ct.getDouble("BY"), ct.getDouble("BZ")));
                }
            } catch (IllegalArgumentException e) {
                Voltaic.LOGGER.warn("Dropping invalid wire {}: {}", ct, e.getMessage());
            }
        }
        // saves from before single wires: each twin cable becomes two wires, + to + and - to -
        for (Tag t : tag.getList("Cables", Tag.TAG_COMPOUND)) {
            CompoundTag ct = (CompoundTag) t;
            try {
                Wire.Gauge gauge = Wire.Gauge.valueOf(ct.getString("Gauge"));
                double len = ct.getDouble("Length");
                int portA = ct.getInt("PortA"), portB = ct.getInt("PortB");
                Cable cable;
                if (ct.contains("DevA")) {
                    long devA = ct.getLong("DevA"), devB = ct.getLong("DevB");
                    cable = new Cable(
                        lg.grid.connect(new Terminal(devA, ct.getInt("TermA")), new Terminal(devB, ct.getInt("TermB")),
                            gauge, len),
                        lg.grid.connect(new Terminal(devA, ct.getInt("TermNegA")),
                            new Terminal(devB, ct.getInt("TermNegB")), gauge, len));
                } else {
                    cable = lg.grid.connectPorts(ct.getLong("A"), portA, ct.getLong("B"), portB, gauge, len);
                }
                restoreTemp(cable.positive(), ct.getDouble("TempPos"));
                restoreTemp(cable.negative(), ct.getDouble("TempNeg"));
                boolean busbar = ct.getBoolean("Busbar");
                lg.putUp(new CableLink(ct.getLong("A"), portA * 2, ct.getLong("B"), portB * 2, gauge, len,
                    cable.positive(), busbar));
                lg.putUp(new CableLink(ct.getLong("A"), portA * 2 + 1, ct.getLong("B"), portB * 2 + 1, gauge, len,
                    cable.negative(), busbar));
            } catch (IllegalArgumentException e) {
                Voltaic.LOGGER.warn("Dropping invalid cable {}: {}", ct, e.getMessage());
            }
        }
        lg.wentUp.clear(); // whoever joins is shown them all
        return lg;
    }

    /**
     * Moves a saved wire's ends on legacy boards (VCC, GND, then a signal and return
     * terminal per pin 1..4) to the board's terminal for that pin. False if an end has
     * nowhere to go.
     */
    private static boolean remapLegacyBoardWire(CompoundTag ct, Map<Long, BoardDevice> legacy) {
        for (String end : new String[] {"A", "B"}) {
            BoardDevice board = legacy.get(ct.getLong("Dev" + end));
            if (board == null) {
                continue;
            }
            int now = BoardDevice.legacyTerminal(board.design(), ct.getInt("DevTerm" + end));
            if (now < 0) {
                return false;
            }
            ct.putInt("DevTerm" + end, now);
            if (ct.getLong(end) == ct.getLong("Dev" + end)) {
                ct.putInt("Term" + end, now); // a board's block terminals are its device's
            }
        }
        return true;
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
