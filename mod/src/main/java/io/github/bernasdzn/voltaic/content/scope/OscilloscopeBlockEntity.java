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
package io.github.bernasdzn.voltaic.content.scope;

import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.network.ScopeDataPayload;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.Tap;
import io.github.bernasdzn.voltaic.solver.grid.Terminal;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * The oscilloscope: samples its four probes from the grid every tick into five minutes
 * of history, finds the trigger, streams samples to players who have the screen open,
 * and keeps a coarse copy of the traces for the small screen on the block's face.
 *
 * <p>The probes are ideal (no load on the circuit), so clipping a scope on never
 * changes what it measures.
 */
public class OscilloscopeBlockEntity extends SmartBlockEntity implements TransformableBlockEntity {
    /** Probes must stay within this many blocks of the scope. */
    public static final int PROBE_RANGE = 48;
    /** Columns of the trace drawn on the block's face. */
    public static final int FACE_COLUMNS = 48;
    private static final int FACE_INTERVAL = 2;
    private static final int CHUNK = 1000;
    private static final int RAW_CHUNK = 2048;

    private final ScopeProbe[] probes = new ScopeProbe[ScopeHistory.CHANNELS];
    private final ScopeSettings settings = new ScopeSettings();
    private final ScopeHistory history = new ScopeHistory();
    /** Right edge of the screen, in seconds of history time. */
    private double viewEnd;
    /** When SINGLE was armed: only a trigger after this counts. */
    private double armedAt = Double.NaN;
    private long tickIndex;
    /** Solver taps feeding each channel (server only; made lazily, dropped with the probe). */
    private final Tap[] taps = new Tap[ScopeHistory.CHANNELS];
    /** Raw samples sent to viewers so far, per channel. */
    private final long[] sentRaw = new long[ScopeHistory.CHANNELS];
    private final Map<UUID, ServerPlayer> viewers = new HashMap<>();
    /** Face traces (min, max per column in quarter divisions; Byte.MIN_VALUE = blank), client and server. */
    private final byte[][] face = new byte[ScopeMath.MATH + 1][];

    public OscilloscopeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    public ScopeSettings settings() {
        return settings;
    }

    @Nullable
    public ScopeProbe probe(int channel) {
        return probes[channel];
    }

    public boolean[] hasProbes() {
        boolean[] has = new boolean[ScopeHistory.CHANNELS];
        for (int c = 0; c < has.length; c++) {
            has[c] = probes[c] != null;
        }
        return has;
    }

    @Nullable
    public byte[] face(int src) {
        return face[src];
    }

    // ---- changes from players --------------------------------------------------------

    /** Clips a probe onto the first free channel (or {@code preferred} if free); returns the channel or -1. */
    public int attach(ScopeProbe probe, int preferred) {
        int channel = -1;
        if (preferred >= 0 && preferred < probes.length && probes[preferred] == null) {
            channel = preferred;
        } else {
            for (int c = 0; c < probes.length; c++) {
                if (probes[c] == null) {
                    channel = c;
                    break;
                }
            }
        }
        if (channel < 0) {
            return -1;
        }
        probes[channel] = probe;
        settings.on[channel] = true;
        dropTap(channel);
        changed();
        return channel;
    }

    public void detach(int channel) {
        if (channel >= 0 && channel < probes.length && probes[channel] != null) {
            probes[channel] = null;
            dropTap(channel);
            changed();
        }
    }

    public void applySettings(CompoundTag tag) {
        boolean wasRunning = settings.running;
        settings.load(tag);
        if (!wasRunning && settings.running) {
            arm();
        }
        changed();
    }

    public void runStop() {
        settings.running = !settings.running;
        if (settings.running) {
            arm();
        }
        changed();
    }

    /** Arms a single capture: runs until the next trigger, then stops. */
    public void single() {
        settings.trigMode = ScopeSettings.TriggerMode.SINGLE;
        if (settings.trigSource < 0) {
            settings.trigSource = firstProbe();
        }
        settings.running = true;
        arm();
        changed();
    }

    private void arm() {
        armedAt = history.endTime() - settings.window() / 2;
    }

    private int firstProbe() {
        for (int c = 0; c < probes.length; c++) {
            if (probes[c] != null) {
                return c;
            }
        }
        return -1;
    }

    /**
     * Sets every channel's scale to fit its signal and the timebase to show a few cycles
     * of the first AC channel (or ten seconds of DC), and triggers on it at zero.
     */
    public void autoset() {
        double end = history.endTime();
        ScopeSettings probe = settings.copy();
        probe.timebase = 8; // look at the last five seconds
        int acChannel = -1;
        double acFreq = 0;
        boolean[] wasAc = new boolean[probes.length];
        double[] peak = new double[probes.length];
        for (int c = 0; c < probes.length; c++) {
            if (probes[c] == null) {
                continue;
            }
            ScopeMath.Measure m = ScopeMath.measure(history, probe, c, end);
            settings.on[c] = true;
            settings.offset[c] = 0;
            if (!m.valid()) {
                continue;
            }
            peak[c] = Math.max(Math.abs(m.min()), Math.abs(m.max()));
            wasAc[c] = m.ac();
            if (m.ac()) {
                settings.scale[c] = ScopeSettings.fitScale(m.max() - m.min());
                settings.offset[c] = (int) Math.round(-(m.max() + m.min()) / 2
                    / ScopeSettings.scaleValue(settings.scale[c]) * 4);
                if (acChannel < 0 && m.freq() > 0) {
                    acChannel = c;
                    acFreq = m.freq();
                }
            } else {
                // a DC level sits on one side of zero: put zero three divisions off centre
                settings.scale[c] = ScopeSettings.fitScale(Math.max(Math.abs(m.min()), Math.abs(m.max())));
                settings.offset[c] = m.mean() == 0 ? 0 : m.mean() > 0 ? -12 : 12;
            }
            settings.offset[c] = Math.max(-ScopeSettings.OFFSET_LIMIT, Math.min(ScopeSettings.OFFSET_LIMIT,
                settings.offset[c]));
        }
        if (settings.math != ScopeSettings.MathMode.OFF && probes[settings.math.a] != null
            && probes[settings.math.b] != null) {
            settings.mathScale = ScopeSettings.fitScale(2 * peak[settings.math.a] * peak[settings.math.b]);
        }
        if (acChannel >= 0) {
            double want = 2.5 / acFreq / ScopeSettings.DIVS_X;
            settings.timebase = 0;
            for (int i = 0; i < ScopeSettings.TIMEBASES.length; i++) {
                if (ScopeSettings.TIMEBASES[i] <= want) {
                    settings.timebase = i;
                }
            }
            settings.trigSource = acChannel;
            settings.trigLevel = -settings.offset[acChannel] / 4.0 * ScopeSettings.scaleValue(settings.scale[acChannel]);
            settings.trigFalling = false;
            settings.wave = true;
        } else {
            settings.timebase = 10; // 2 s/div: twenty seconds, enough to see a motor start
            settings.trigSource = -1;
        }
        settings.trigMode = ScopeSettings.TriggerMode.AUTO;
        settings.running = true;
        changed();
    }

    private void changed() {
        setChanged();
        sendData();
    }

    // ---- viewers -------------------------------------------------------------------

    /** A player opened the screen: send them the whole history, then keep them updated. */
    public void addViewer(ServerPlayer player) {
        viewers.put(player.getUUID(), player);
        boolean reset = true;
        for (long k = history.firstTick(); k < history.nextTick() || reset; k += CHUNK) {
            int count = (int) Math.max(0, Math.min(CHUNK, history.nextTick() - k));
            PacketDistributor.sendToPlayer(player, ScopeDataPayload.ticks(worldPosition, history, k, count, viewEnd, reset));
            reset = false;
        }
        for (int c = 0; c < probes.length; c++) {
            for (long i = history.rawFirst(c); i < history.rawNext(c); i += RAW_CHUNK) {
                int n = (int) Math.min(RAW_CHUNK, history.rawNext(c) - i);
                PacketDistributor.sendToPlayer(player, ScopeDataPayload.raw(worldPosition, history, c, i, n, viewEnd));
            }
        }
    }

    public void removeViewer(ServerPlayer player) {
        viewers.remove(player.getUUID());
    }

    // ---- ticking ---------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        sample(server);
        if (settings.running) {
            updateView();
        }
        for (int c = 0; c < sentRaw.length; c++) {
            sentRaw[c] = Math.max(sentRaw[c], history.rawNext(c) - ScopeDataPayload.MAX_LIVE_RAW);
        }
        if (!viewers.isEmpty()) {
            viewers.values().removeIf(p -> p.isRemoved() || p.level() != level
                || p.distanceToSqr(Vec3.atCenterOf(worldPosition)) > 24 * 24);
            ScopeDataPayload data = ScopeDataPayload.latest(worldPosition, history, sentRaw, viewEnd);
            for (ServerPlayer p : viewers.values()) {
                PacketDistributor.sendToPlayer(p, data);
            }
        }
        if (server.getGameTime() % FACE_INTERVAL == 0) {
            if (updateFace()) {
                sendData();
            }
        }
    }

    private void sample(ServerLevel server) {
        ElectricalGrid grid = LevelGrid.get(server).grid();
        double start = history.endTime();
        double end = grid.time();
        if (end <= start && tickIndex > 0) {
            end = start + 1e-6; // the grid did not advance (paused or running slow)
        }
        for (int c = 0; c < probes.length; c++) {
            Tap tap = tap(server, c);
            if (tap != null) {
                final int ch = c;
                // a network that fell behind (it ran slow a while) stamps its samples with its own,
                // earlier clock: shift them onto the game's so they land in this tick, not before it
                double lag = tap.network() == null ? 0 : Math.max(0, end - tap.network().time());
                tap.drain((t, v) -> history.addRaw(ch, t + lag, (float) v));
            }
        }
        long k = tickIndex++;
        history.putTick(k, end);
        for (int c = 0; c < probes.length; c++) {
            if (probes[c] != null && taps[c] != null && taps[c].isLive()) {
                history.summarise(k, c, start, end);
            }
        }
    }

    /** The channel's tap, made on first use once its terminals exist. */
    @Nullable
    private Tap tap(ServerLevel server, int c) {
        ScopeProbe p = probes[c];
        if (p == null) {
            dropTap(c);
            return null;
        }
        if (taps[c] == null && server.getGameTime() % 10 == Math.floorMod(c, 10)) {
            LevelGrid lg = LevelGrid.get(server);
            if (!server.isLoaded(p.posA()) || !server.isLoaded(p.posB())) {
                return null;
            }
            Terminal a = ProbeTargets.solverTerminal(server, lg, p.posA(), p.termA());
            Terminal b = p.kind() == ScopeProbe.Kind.VOLTAGE
                ? ProbeTargets.solverTerminal(server, lg, p.posB(), p.termB()) : null;
            if (a == null || (p.kind() == ScopeProbe.Kind.VOLTAGE && b == null)) {
                return null;
            }
            taps[c] = p.kind() == ScopeProbe.Kind.VOLTAGE ? lg.grid().tapVoltage(a, b) : lg.grid().tapCurrent(a);
        }
        return taps[c];
    }

    private void dropTap(int c) {
        if (taps[c] != null) {
            if (level instanceof ServerLevel server) {
                LevelGrid.get(server).grid().removeTap(taps[c]);
            }
            taps[c] = null;
        }
    }

    private void updateView() {
        double end = history.endTime();
        if (settings.trigSource < 0 || probes[settings.trigSource] == null) {
            viewEnd = end;
            return;
        }
        double t = ScopeMath.findTrigger(history, settings, end);
        double half = settings.window() / 2;
        switch (settings.trigMode) {
            case AUTO -> viewEnd = Double.isNaN(t) ? end : t + half;
            case NORMAL -> {
                if (!Double.isNaN(t)) {
                    viewEnd = t + half;
                }
            }
            case SINGLE -> {
                if (!Double.isNaN(t) && (Double.isNaN(armedAt) || t > armedAt)) {
                    viewEnd = t + half;
                    settings.running = false;
                    changed();
                }
            }
        }
    }

    /** Works out the picture on the block's own screen; whether it changed. */
    private boolean updateFace() {
        boolean[] has = hasProbes();
        boolean changed = false;
        for (int src = 0; src <= ScopeMath.MATH; src++) {
            byte[] b = null;
            if (ScopeMath.enabled(settings, src, has)) {
                float[] tr = ScopeMath.trace(history, settings, src, viewEnd, FACE_COLUMNS);
                b = new byte[tr.length];
                for (int i = 0; i < tr.length; i++) {
                    b[i] = Float.isNaN(tr[i]) ? Byte.MIN_VALUE
                        : (byte) Math.max(-127, Math.min(127, Math.round(tr[i] * 4)));
                }
            }
            changed |= !Arrays.equals(face[src], b);
            face[src] = b;
        }
        return changed;
    }

    @Override
    public void invalidate() {
        super.invalidate();
        for (int c = 0; c < taps.length; c++) {
            dropTap(c);
        }
    }

    @Override
    public void remove() {
        super.remove();
        viewers.clear();
        for (int c = 0; c < taps.length; c++) {
            dropTap(c);
        }
    }

    // ---- saving and syncing -------------------------------------------------------------

    private void writeSetup(CompoundTag tag) {
        tag.put("Settings", settings.save());
        tag.putLong("At", worldPosition.asLong());
        for (int c = 0; c < probes.length; c++) {
            if (probes[c] != null) {
                tag.put("Probe" + c, probes[c].save());
            }
        }
    }

    /** The leads turn with a schematic placed rotated or mirrored. */
    @Override
    public void transform(BlockEntity be, StructureTransform t) {
        if (t.rotationAxis != null && t.rotationAxis != Direction.Axis.Y) {
            return;
        }
        Mirror mirror = t.mirror == null ? Mirror.NONE : t.mirror;
        Rotation rotation = t.rotation == null ? Rotation.NONE : t.rotation;
        for (int c = 0; c < probes.length; c++) {
            if (probes[c] != null) {
                probes[c] = probes[c].moved(p -> StructureTemplate.transform(p.subtract(worldPosition), mirror,
                    rotation, BlockPos.ZERO).offset(worldPosition));
            }
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        writeSetup(tag);
        if (clientPacket) {
            for (int src = 0; src < face.length; src++) {
                if (face[src] != null) {
                    tag.putByteArray("Face" + src, face[src]);
                }
            }
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        settings.load(tag.getCompound("Settings"));
        for (int c = 0; c < probes.length; c++) {
            probes[c] = tag.contains("Probe" + c) ? ScopeProbe.load(tag.getCompound("Probe" + c)) : null;
            if (probes[c] != null && tag.contains("At")) {
                // saved somewhere else (a schematic, /clone): the leads go along
                probes[c] = probes[c].moved(p -> p.subtract(BlockPos.of(tag.getLong("At"))).offset(worldPosition));
            }
        }
        if (clientPacket) {
            for (int src = 0; src < face.length; src++) {
                face[src] = tag.contains("Face" + src) ? tag.getByteArray("Face" + src) : null;
            }
        }
    }
}
