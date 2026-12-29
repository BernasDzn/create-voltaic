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
package io.github.bernasdzn.voltaic.sound;

import io.github.bernasdzn.voltaic.network.SoundStreamPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Sends what headphones and loudspeakers play to the players near enough to hear it. Each
 * player's client plays it as a sound in the world (see
 * {@link io.github.bernasdzn.voltaic.client.sound.ClientSoundStreams}).
 */
public final class SoundStreams {
    /** What plays, and how far it carries. */
    public enum Kind {
        /** Telephone receivers lying on a board: heard only right beside them. */
        HEADPHONES(5, 0.02),
        /** A small paper-cone speaker on a board. */
        BOARD_SPEAKER(28, 0.35),
        /** A horn loudspeaker: carries across a town square. */
        HORN(56, 3),
        /** A telephone's receiver, held to an ear or lying on its side: too faint for any microphone but its own. */
        HANDSET(5, 0),
        /** A telephone's two gongs. */
        BELL(40, 0.5),
        /** The loudspeaker of a television set. */
        TELEVISION(32, 0.4);

        /** Players further than this, in blocks, aren't sent it. */
        public final double reach;
        /** Pressure at one metre when it plays as loud as it can, Pa. */
        final double pascals;

        Kind(double reach, double pascals) {
            this.reach = reach;
            this.pascals = pascals;
        }
    }

    /** Below this (of full volume) a whole tick is silence and isn't sent. */
    static final float SILENCE = 2e-4f;

    private SoundStreams() {}

    /** Sees every stream's samples before they're sent: for the game tests. */
    public static volatile java.util.function.BiConsumer<Long, float[]> tap;

    /** A key for sound {@code channel} of the block at {@code pos}. */
    public static long key(BlockPos pos, int channel) {
        return pos.asLong() * 4099 + channel;
    }

    /** How loud a tick of sound is, 0 for none. */
    public static float rms(float[] samples) {
        double sum = 0;
        for (float s : samples) {
            sum += s * s;
        }
        return samples.length == 0 ? 0 : (float) Math.sqrt(sum / samples.length);
    }

    /**
     * Sends {@code samples} (-1..1 of the source's full volume, at Audio.RATE) played at
     * {@code at} to the players within the kind's reach. Silent ticks aren't sent: a
     * client's stream ends by itself once its samples stop coming.
     */
    public static void send(ServerLevel level, long key, Kind kind, Vec3 at, float[] samples) {
        if (samples == null || samples.length == 0) {
            return;
        }
        java.util.function.BiConsumer<Long, float[]> t = tap;
        if (t != null) {
            t.accept(key, samples);
        }
        float peak = 0;
        for (float s : samples) {
            peak = Math.max(peak, Math.abs(s));
        }
        if (peak < SILENCE) {
            return;
        }
        if (kind.pascals > 0) {
            Voices.played(key, level, at, samples, kind.pascals);
        }
        int n = Math.min(samples.length, SoundStreamPayload.MAX_SAMPLES);
        short[] pcm = new short[n];
        int skip = samples.length - n; // keep the newest if a backlog piled up
        for (int i = 0; i < n; i++) {
            pcm[i] = (short) Math.round(Math.max(-1, Math.min(1, samples[skip + i])) * 32767);
        }
        PacketDistributor.sendToPlayersNear(level, null, at.x, at.y, at.z, kind.reach,
            new SoundStreamPayload(key, (byte) kind.ordinal(), at.x, at.y, at.z, pcm));
    }
}
