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
package io.github.bernasdzn.voltaic.client.sound;

import io.github.bernasdzn.voltaic.VoltaicSounds;
import io.github.bernasdzn.voltaic.sound.SoundStreams;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/**
 * Plays the waveforms that headphones and loudspeakers in the world play: one streaming
 * sound per source, fed by {@link io.github.bernasdzn.voltaic.network.SoundStreamPayload}s,
 * positioned where the source is, fading with distance like any block's sound.
 */
public final class ClientSoundStreams {
    private static final Map<Long, StreamSound> PLAYING = new HashMap<>();

    private ClientSoundStreams() {}

    public static void receive(long key, byte kind, double x, double y, double z, short[] samples) {
        var sounds = Minecraft.getInstance().getSoundManager();
        StreamSound s = PLAYING.get(key);
        if (s != null && (s.stream.ended() || s.isStopped() || s.refused(sounds.isActive(s)))) {
            PLAYING.remove(key);
            s = null;
        }
        if (s == null) {
            SoundStreams.Kind k = SoundStreams.Kind.values()[Math.floorMod(kind, SoundStreams.Kind.values().length)];
            s = new StreamSound(k, x, y, z);
            PLAYING.put(key, s);
            s.stream.push(samples);
            sounds.play(s);
        } else {
            s.stream.push(samples);
            s.moveTo(x, y, z);
        }
        PLAYING.values().removeIf(p -> p.isStopped() || p.stream.ended());
    }

    private static SoundEvent event(SoundStreams.Kind kind) {
        return switch (kind) {
            case HEADPHONES -> VoltaicSounds.PHONES_STREAM.get();
            case BOARD_SPEAKER -> VoltaicSounds.SPEAKER_STREAM.get();
            case HORN -> VoltaicSounds.HORN_STREAM.get();
            case HANDSET -> VoltaicSounds.HANDSET_STREAM.get();
            case BELL -> VoltaicSounds.BELL_STREAM.get();
            case TELEVISION -> VoltaicSounds.TELEVISION_STREAM.get();
        };
    }

    /** A sound whose samples come from a {@link PcmStream} rather than a file. */
    static final class StreamSound extends AbstractTickableSoundInstance {
        final PcmStream stream = new PcmStream();
        private int idle;

        StreamSound(SoundStreams.Kind kind, double x, double y, double z) {
            super(event(kind), SoundSource.RECORDS, RandomSource.create());
            this.x = x;
            this.y = y;
            this.z = z;
            this.volume = 1;
            this.pitch = 1;
            this.looping = false;
            this.delay = 0;
        }

        /**
         * Whether the sound engine isn't playing this, as when its volume slider stood at zero:
         * it is tried afresh every second, so that it comes back when the slider goes up.
         */
        boolean refused(boolean active) {
            idle = active ? 0 : idle + 1;
            return idle > 20;
        }

        void moveTo(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        @Override
        public void tick() {
            if (stream.ended()) {
                stop();
            }
        }

        @Override
        public CompletableFuture<AudioStream> getStream(SoundBufferLibrary library, Sound sound, boolean looping) {
            return CompletableFuture.completedFuture(stream);
        }
    }
}
