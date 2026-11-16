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
import io.github.bernasdzn.voltaic.client.sound.ClientSoundStreams;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A tick of sound from something that plays a waveform (headphones or a speaker on a board,
 * a horn loudspeaker): 16-bit samples at {@link io.github.bernasdzn.voltaic.solver.board.Audio#RATE},
 * played at (x, y, z). {@code key} tells one source from another; {@code kind} is a
 * {@link io.github.bernasdzn.voltaic.sound.SoundStreams.Kind} ordinal.
 */
public record SoundStreamPayload(long key, byte kind, double x, double y, double z, short[] samples)
    implements CustomPacketPayload {
    public static final Type<SoundStreamPayload> TYPE = new Type<>(Voltaic.asResource("sound_stream"));
    public static final StreamCodec<FriendlyByteBuf, SoundStreamPayload> CODEC =
        StreamCodec.ofMember(SoundStreamPayload::write, SoundStreamPayload::read);
    /** At most this many samples in one payload (a second). */
    public static final int MAX_SAMPLES = 8000;

    private static SoundStreamPayload read(FriendlyByteBuf buf) {
        long key = buf.readLong();
        byte kind = buf.readByte();
        double x = buf.readDouble(), y = buf.readDouble(), z = buf.readDouble();
        int n = Math.min(buf.readVarInt(), MAX_SAMPLES);
        short[] s = new short[n];
        for (int i = 0; i < n; i++) {
            s[i] = buf.readShort();
        }
        return new SoundStreamPayload(key, kind, x, y, z, s);
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeLong(key);
        buf.writeByte(kind);
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        int n = Math.min(samples.length, MAX_SAMPLES);
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            buf.writeShort(samples[i]);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(SoundStreamPayload p, IPayloadContext context) {
        ClientSoundStreams.receive(p.key(), p.kind(), p.x(), p.y(), p.z(), p.samples());
    }
}
