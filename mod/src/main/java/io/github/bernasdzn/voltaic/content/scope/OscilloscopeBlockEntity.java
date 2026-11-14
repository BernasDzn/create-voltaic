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

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.network.ScopeDataPayload;
import io.github.bernasdzn.voltaic.solver.ac.Complex;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
public class OscilloscopeBlockEntity extends SmartBlockEntity {
    /** Probes must stay within this many blocks of the scope. */
    public static final int PROBE_RANGE = 48;
    /** Columns of the trace drawn on the block's face. */
    public static final int FACE_COLUMNS = 48;
    private static final int FACE_INTERVAL = 2;
    private static final int CHUNK = 400;

    private final ScopeProbe[] probes = new ScopeProbe[ScopeHistory.CHANNELS];
    private final ScopeSettings settings = new ScopeSettings();
    private final ScopeHistory history = new ScopeHistory();
    /** Right edge of the screen, in seconds of history time. */
    private double viewEnd;
    /** When SINGLE was armed: only a trigger after this counts. */
    private double armedAt = Double.NaN;
    private long sampleIndex;
    /** Reference phase and frequency of each AC network at the start of the current tick. */
    private Map<Network, double[]> phase = new IdentityHashMap<>();
    private final Network[] lastNetwork = new Network[ScopeHistory.CHANNELS];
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
        lastNetwork[channel] = null;
        changed();
        return channel;
    }

    public void detach(int channel) {
        if (channel >= 0 && channel < probes.length && probes[channel] != null) {
            probes[channel] = null;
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
        long k = history.next() - 1;
        int acChannel = -1;
        boolean anyAc = false;
        for (int c = 0; c < probes.length; c++) {
            if (probes[c] == null) {
                continue;
            }
            settings.on[c] = true;
            settings.offset[c] = 0;
            double maxAbs = 0;
            for (long i = Math.max(history.first(), k - 200); i <= k; i++) {
                double p = history.peak(c, i);
                if (!Double.isNaN(p)) {
                    maxAbs = Math.max(maxAbs, p);
                }
            }
            boolean ac = history.isAc(c, k) && history.freq(c, k) > 0;
            anyAc |= ac;
            if (ac && acChannel < 0) {
                acChannel = c;
            }
            if (ac) {
                settings.scale[c] = ScopeSettings.fitScale(2 * maxAbs);
            } else {
                // a DC level sits on one side of zero: put zero three divisions off centre
                settings.scale[c] = ScopeSettings.fitScale(maxAbs);
                double level = history.re(c, history.lastValid(c, k));
                settings.offset[c] = Double.isNaN(level) || level == 0 ? 0 : level > 0 ? -12 : 12;
            }
        }
        if (settings.math != ScopeSettings.MathMode.OFF && probes[settings.math.a] != null
            && probes[settings.math.b] != null) {
            double peak = 0;
            for (long i = Math.max(history.first(), k - 200); i <= k; i++) {
                double pa = history.peak(settings.math.a, i), pb = history.peak(settings.math.b, i);
                if (!Double.isNaN(pa) && !Double.isNaN(pb)) {
                    peak = Math.max(peak, pa * pb);
                }
            }
            settings.mathScale = ScopeSettings.fitScale(2 * peak);
        }
        if (anyAc) {
            double f = history.freq(acChannel, k);
            double want = 2.5 / f / ScopeSettings.DIVS_X;
            settings.timebase = 0;
            for (int i = 0; i < ScopeSettings.TIMEBASES.length; i++) {
                if (ScopeSettings.TIMEBASES[i] <= want) {
                    settings.timebase = i;
                }
            }
            settings.trigSource = acChannel;
            settings.trigLevel = 0;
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
        long from = history.first();
        boolean reset = true;
        for (long k = from; k < history.next() || reset; k += CHUNK) {
            int count = (int) Math.max(0, Math.min(CHUNK, history.next() - k));
            PacketDistributor.sendToPlayer(player, ScopeDataPayload.of(worldPosition, history, k, count, viewEnd, reset));
            reset = false;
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
        if (!viewers.isEmpty()) {
            viewers.values().removeIf(p -> p.isRemoved() || p.level() != level
                || p.distanceToSqr(Vec3.atCenterOf(worldPosition)) > 24 * 24);
            ScopeDataPayload data = ScopeDataPayload.of(worldPosition, history, sampleIndex - 1, 1, viewEnd, false);
            for (ServerPlayer p : viewers.values()) {
                PacketDistributor.sendToPlayer(p, data);
            }
        }
        if (server.getGameTime() % FACE_INTERVAL == 0) {
            updateFace();
            sendData();
        }
    }

    private void sample(ServerLevel server) {
        LevelGrid grid = LevelGrid.get(server);
        long k = sampleIndex++;
        history.ensure(k);
        Map<Network, double[]> nextPhase = new IdentityHashMap<>();
        for (int c = 0; c < probes.length; c++) {
            ScopeProbe probe = probes[c];
            if (probe == null) {
                lastNetwork[c] = null;
                continue;
            }
            ScopeProbe.Reading r = probe.read(server, grid);
            if (r == null) {
                lastNetwork[c] = null;
                continue;
            }
            Complex v = r.value();
            Network net = r.network();
            if (!net.isAc()) {
                history.put(k, c, (float) v.re(), 0, -1, 0);
                lastNetwork[c] = net;
                continue;
            }
            double f = net.frequency();
            double[] ph = nextPhase.get(net);
            if (ph == null) {
                // carry the reference phase on from last tick, also across a network rebuild
                double[] old = phase.get(net);
                if (old == null && lastNetwork[c] != null) {
                    old = phase.get(lastNetwork[c]);
                }
                double theta = old == null ? 0 : Math.IEEEremainder(old[0] + 2 * Math.PI * old[1] * ScopeHistory.DT,
                    2 * Math.PI);
                ph = new double[] {theta, f};
                nextPhase.put(net, ph);
            }
            history.put(k, c, (float) v.re(), (float) v.im(), (float) f, (float) ph[0]);
            lastNetwork[c] = net;
        }
        phase = nextPhase;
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

    private void updateFace() {
        boolean[] has = hasProbes();
        for (int src = 0; src <= ScopeMath.MATH; src++) {
            if (!ScopeMath.enabled(settings, src, has)) {
                face[src] = null;
                continue;
            }
            float[] tr = ScopeMath.trace(history, settings, src, viewEnd, FACE_COLUMNS);
            byte[] b = new byte[tr.length];
            for (int i = 0; i < tr.length; i++) {
                b[i] = Float.isNaN(tr[i]) ? Byte.MIN_VALUE : (byte) Math.max(-127, Math.min(127, Math.round(tr[i] * 4)));
            }
            face[src] = b;
        }
    }

    @Override
    public void remove() {
        super.remove();
        viewers.clear();
    }

    // ---- saving and syncing -------------------------------------------------------------

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("Settings", settings.save());
        for (int c = 0; c < probes.length; c++) {
            if (probes[c] != null) {
                tag.put("Probe" + c, probes[c].save());
            }
        }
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
        }
        if (clientPacket) {
            for (int src = 0; src < face.length; src++) {
                face[src] = tag.contains("Face" + src) ? tag.getByteArray("Face" + src) : null;
            }
        }
    }
}
