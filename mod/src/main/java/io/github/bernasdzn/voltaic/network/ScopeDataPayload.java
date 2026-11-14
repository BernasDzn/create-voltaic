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
 * Oscilloscope samples for a player with the scope screen open: {@code count} ticks from
 * index {@code first}, four channels each, plus where the screen's right edge is.
 * {@code reset} starts a fresh history (the first packet after opening).
 */
public record ScopeDataPayload(BlockPos pos, long first, int count, float[] data, double viewEnd, boolean reset)
    implements CustomPacketPayload {
    public static final Type<ScopeDataPayload> TYPE = new Type<>(Voltaic.asResource("scope_data"));
    public static final StreamCodec<FriendlyByteBuf, ScopeDataPayload> CODEC =
        StreamCodec.ofMember(ScopeDataPayload::write, ScopeDataPayload::read);
    /** Floats per channel per sample: re, im, frequency, theta. */
    public static final int STRIDE = 4;

    public static ScopeDataPayload of(BlockPos pos, ScopeHistory h, long first, int count, double viewEnd,
                                      boolean reset) {
        int ch = ScopeHistory.CHANNELS;
        float[] data = new float[count * ch * STRIDE];
        int i = 0;
        for (long k = first; k < first + count; k++) {
            for (int c = 0; c < ch; c++) {
                float re = h.re(c, k);
                data[i++] = re;
                boolean ok = !Float.isNaN(re);
                data[i++] = ok ? h.im(c, k) : 0;
                data[i++] = ok ? h.freq(c, k) : 0;
                data[i++] = ok ? h.theta(c, k) : 0;
            }
        }
        return new ScopeDataPayload(pos, first, count, data, viewEnd, reset);
    }

    /** Writes the samples into a client-side history. */
    public void apply(ScopeHistory h) {
        if (reset) {
            h.clear(first);
        }
        int i = 0;
        for (long k = first; k < first + count; k++) {
            h.ensure(k);
            for (int c = 0; c < ScopeHistory.CHANNELS; c++) {
                float re = data[i], im = data[i + 1], f = data[i + 2], th = data[i + 3];
                i += STRIDE;
                if (!Float.isNaN(re)) {
                    h.put(k, c, re, im, f, th);
                }
            }
        }
    }

    private static ScopeDataPayload read(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        long first = buf.readVarLong();
        int count = buf.readVarInt();
        double viewEnd = buf.readDouble();
        boolean reset = buf.readBoolean();
        int n = count * ScopeHistory.CHANNELS * STRIDE;
        if (count < 0 || n > 4 * 1024 * 1024) {
            throw new IllegalArgumentException("scope packet too large");
        }
        float[] data = new float[n];
        for (int i = 0; i < n; i++) {
            data[i] = buf.readFloat();
        }
        return new ScopeDataPayload(pos, first, count, data, viewEnd, reset);
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeVarLong(first);
        buf.writeVarInt(count);
        buf.writeDouble(viewEnd);
        buf.writeBoolean(reset);
        for (float f : data) {
            buf.writeFloat(f);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(ScopeDataPayload payload, IPayloadContext context) {
        io.github.bernasdzn.voltaic.client.scope.OscilloscopeScreen.onData(payload);
    }
}
