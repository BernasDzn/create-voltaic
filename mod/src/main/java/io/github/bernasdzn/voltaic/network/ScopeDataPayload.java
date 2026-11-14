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
package io.github.bernasdzn.voltaic.network;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.content.scope.ScopeHistory;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Oscilloscope data for a player with the scope screen open: tick summaries
 * ({@code tickCount} ticks from {@code firstTick}, end time and min/max/mean/RMS per
 * channel) and raw sub-step samples (per channel: times as offsets from {@code base},
 * values). {@code reset} starts a fresh history (the first packet after opening).
 */
public record ScopeDataPayload(BlockPos pos, long firstTick, double[] tickEnds, float[] stats, double base,
                               float[][] rawTimes, float[][] rawValues, double viewEnd, boolean reset)
    implements CustomPacketPayload {
    public static final Type<ScopeDataPayload> TYPE = new Type<>(Voltaic.asResource("scope_data"));
    public static final StreamCodec<FriendlyByteBuf, ScopeDataPayload> CODEC =
        StreamCodec.ofMember(ScopeDataPayload::write, ScopeDataPayload::read);
    private static final int CH = ScopeHistory.CHANNELS;
    /** Raw samples per channel sent live in one tick at most; a busier channel sends its newest. */
    public static final int MAX_LIVE_RAW = 2048;
    private static final float[] NONE = new float[0];

    /** Tick summaries only (history on open). */
    public static ScopeDataPayload ticks(BlockPos pos, ScopeHistory h, long first, int count, double viewEnd,
                                         boolean reset) {
        return new ScopeDataPayload(pos, first, tickEnds(h, first, count), stats(h, first, count), 0, empty(),
            empty(), viewEnd, reset);
    }

    /** Raw samples of one channel (history on open). */
    public static ScopeDataPayload raw(BlockPos pos, ScopeHistory h, int c, long from, int n, double viewEnd) {
        float[][] times = empty(), values = empty();
        double base = n > 0 ? h.rawTime(c, from) : 0;
        times[c] = new float[n];
        values[c] = new float[n];
        for (int i = 0; i < n; i++) {
            times[c][i] = (float) (h.rawTime(c, from + i) - base);
            values[c][i] = h.rawValue(c, from + i);
        }
        return new ScopeDataPayload(pos, 0, new double[0], NONE, base, times, values, viewEnd, false);
    }

    /** The newest tick and every raw sample since {@code sent} (which is advanced). */
    public static ScopeDataPayload latest(BlockPos pos, ScopeHistory h, long[] sent, double viewEnd) {
        long k = h.nextTick() - 1;
        float[][] times = empty(), values = empty();
        double base = h.tickStart(k);
        for (int c = 0; c < CH; c++) {
            long from = Math.max(Math.max(sent[c], h.rawFirst(c)), h.rawNext(c) - MAX_LIVE_RAW);
            int n = (int) Math.max(0, h.rawNext(c) - from);
            times[c] = new float[n];
            values[c] = new float[n];
            for (int i = 0; i < n; i++) {
                times[c][i] = (float) (h.rawTime(c, from + i) - base);
                values[c][i] = h.rawValue(c, from + i);
            }
            sent[c] = h.rawNext(c);
        }
        return new ScopeDataPayload(pos, k, tickEnds(h, k, 1), stats(h, k, 1), base, times, values, viewEnd, false);
    }

    private static float[][] empty() {
        float[][] a = new float[CH][];
        for (int c = 0; c < CH; c++) {
            a[c] = NONE;
        }
        return a;
    }

    private static double[] tickEnds(ScopeHistory h, long first, int count) {
        double[] e = new double[count];
        for (int i = 0; i < count; i++) {
            e[i] = h.tickEnd(first + i);
        }
        return e;
    }

    private static float[] stats(ScopeHistory h, long first, int count) {
        float[] s = new float[count * CH * 4];
        int j = 0;
        for (int i = 0; i < count; i++) {
            long k = first + i;
            for (int c = 0; c < CH; c++) {
                s[j++] = h.tickMean(c, k);
                s[j++] = h.tickMin(c, k);
                s[j++] = h.tickMax(c, k);
                s[j++] = h.tickRms(c, k);
            }
        }
        return s;
    }

    /** Writes the data into a client-side history. */
    public void apply(ScopeHistory h) {
        if (reset) {
            h.clear(firstTick);
        }
        for (int c = 0; c < CH; c++) {
            for (int i = 0; i < rawTimes[c].length; i++) {
                h.addRaw(c, base + rawTimes[c][i], rawValues[c][i]);
            }
        }
        int j = 0;
        for (int i = 0; i < tickEnds.length; i++) {
            long k = firstTick + i;
            h.putTick(k, tickEnds[i]);
            for (int c = 0; c < CH; c++) {
                float mean = stats[j], min = stats[j + 1], max = stats[j + 2], rms = stats[j + 3];
                j += 4;
                if (!Float.isNaN(mean)) {
                    h.putStats(k, c, min, max, mean, rms);
                }
            }
        }
    }

    private static ScopeDataPayload read(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        long firstTick = buf.readVarLong();
        int ticks = buf.readVarInt();
        if (ticks < 0 || ticks > 20000) {
            throw new IllegalArgumentException("scope packet too large");
        }
        double[] ends = new double[ticks];
        for (int i = 0; i < ticks; i++) {
            ends[i] = buf.readDouble();
        }
        float[] stats = new float[ticks * CH * 4];
        for (int i = 0; i < stats.length; i++) {
            stats[i] = buf.readFloat();
        }
        double base = buf.readDouble();
        float[][] times = new float[CH][], values = new float[CH][];
        for (int c = 0; c < CH; c++) {
            int n = buf.readVarInt();
            if (n < 0 || n > ScopeHistory.RAW) {
                throw new IllegalArgumentException("scope packet too large");
            }
            times[c] = new float[n];
            values[c] = new float[n];
            for (int i = 0; i < n; i++) {
                times[c][i] = buf.readFloat();
                values[c][i] = buf.readFloat();
            }
        }
        return new ScopeDataPayload(pos, firstTick, ends, stats, base, times, values, buf.readDouble(),
            buf.readBoolean());
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeVarLong(firstTick);
        buf.writeVarInt(tickEnds.length);
        for (double e : tickEnds) {
            buf.writeDouble(e);
        }
        for (float f : stats) {
            buf.writeFloat(f);
        }
        buf.writeDouble(base);
        for (int c = 0; c < CH; c++) {
            buf.writeVarInt(rawTimes[c].length);
            for (int i = 0; i < rawTimes[c].length; i++) {
                buf.writeFloat(rawTimes[c][i]);
                buf.writeFloat(rawValues[c][i]);
            }
        }
        buf.writeDouble(viewEnd);
        buf.writeBoolean(reset);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(ScopeDataPayload payload, IPayloadContext context) {
        io.github.bernasdzn.voltaic.client.scope.OscilloscopeScreen.onData(payload);
    }
}
