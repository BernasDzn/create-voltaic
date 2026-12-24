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

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.content.board.BoardSounds;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.element.CarbonMicrophone;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Carries what players say to the microphones on boards, sample by sample: whatever hears a player's voice
 * (Simple Voice Chat, see compat/voicechat) hands it over here as it comes in, and each tick every board in
 * earshot gets the next 50 ms of it as pressure on its microphone's diaphragm.
 */
@EventBusSubscriber(modid = Voltaic.MOD_ID)
public final class Voices {
    private Voices() {}

    /** Samples a second in what {@link #spoke} takes. */
    public static final int RATE = 48_000;
    /** Peak pressure one metre from the mouth of the loudest a player's own microphone can take, Pa: a shout. */
    private static final double FULL_SCALE_PA = 1;
    /** A whisper's share of that. */
    private static final double WHISPER = 0.2;
    private static final int BLOCK = CarbonMicrophone.RATE / 20;
    /** Samples in hand before a voice starts, so that a packet that comes late leaves no gap: 100 ms. */
    private static final int CUSHION = 2 * BLOCK;
    /** More than this many samples waiting and the server is too slow for the voice: what is oldest goes. */
    private static final int OVERDUE = 8 * BLOCK;
    /** Ticks without a word after which a voice that never ended is given up. */
    private static final int PATIENCE = 40;

    /** Where a voice comes from. */
    public record Mouth(ServerLevel level, Vec3 at) {}

    private static final Map<UUID, Voice> VOICES = new ConcurrentHashMap<>();

    /**
     * A bit more of what somebody says. From any thread.
     *
     * @param mouth   asked on the server's thread; gives null while the speaker isn't in the world
     * @param samples at {@link #RATE}, full scale 32767
     */
    public static void spoke(UUID who, Supplier<Mouth> mouth, short[] samples, boolean whispering) {
        VOICES.computeIfAbsent(who, id -> new Voice()).add(mouth, samples, whispering ? WHISPER : 1);
    }

    /** Somebody stopped talking: what they have said is still to be heard to the end. From any thread. */
    public static void fellSilent(UUID who) {
        Voice voice = VOICES.get(who);
        if (voice != null) {
            voice.end();
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Pre event) {
        if (VOICES.isEmpty()) {
            return;
        }
        Map<BoardDevice, float[]> heard = new HashMap<>();
        VOICES.values().removeIf(voice -> {
            float[] said = voice.next();
            Mouth mouth = said == null ? null : voice.mouth.get();
            if (mouth != null) {
                BoardSounds.heard(mouth.level(), mouth.at(), said, heard);
            }
            return voice.isOver();
        });
        heard.forEach(BoardDevice::hearSound);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        VOICES.clear();
    }

    /** One speaker's words on their way from one clock to the other. */
    private static final class Voice {
        private static final int RATIO = RATE / CarbonMicrophone.RATE;
        /** Passes speech up to 3.4 kHz and nothing from 4.6 kHz, that would fold back below 4. */
        private static final float[] FILTER = lowPass(144, 4000.0 / RATE);

        private volatile Supplier<Mouth> mouth;
        /** The last {@link #FILTER}.length samples that came in, written round and round. */
        private final float[] recent = new float[FILTER.length];
        private int at;
        private int phase;
        private float[] waiting = new float[OVERDUE + 2 * BLOCK];
        private int count;
        private boolean running;
        private boolean ended;
        private int idle;

        private static float[] lowPass(int taps, double cutoff) {
            float[] h = new float[taps];
            double sum = 0;
            for (int i = 0; i < taps; i++) {
                double x = i - (taps - 1) / 2.0, w = 2 * Math.PI * i / (taps - 1);
                double window = 0.42 - 0.5 * Math.cos(w) + 0.08 * Math.cos(2 * w);
                double s = Math.sin(2 * Math.PI * cutoff * x) / (Math.PI * x) * window;
                h[i] = (float) s;
                sum += s;
            }
            for (int i = 0; i < taps; i++) {
                h[i] /= (float) sum;
            }
            return h;
        }

        synchronized void add(Supplier<Mouth> mouth, short[] samples, double loudness) {
            this.mouth = mouth;
            ended = false;
            idle = 0;
            float scale = (float) (FULL_SCALE_PA * loudness / 32767);
            for (short s : samples) {
                recent[at] = s * scale;
                at = (at + 1) % recent.length;
                if (++phase < RATIO) {
                    continue;
                }
                phase = 0;
                float sum = 0;
                for (int i = 0, j = at; i < FILTER.length; i++) {
                    sum += FILTER[i] * recent[j];
                    j = j + 1 == recent.length ? 0 : j + 1;
                }
                if (count >= OVERDUE) {
                    drop(count - CUSHION);
                }
                waiting[count++] = sum;
            }
        }

        private void drop(int n) {
            System.arraycopy(waiting, n, waiting, 0, count - n);
            count -= n;
        }

        synchronized void end() {
            ended = true;
        }

        /** The next tick's worth, pascals at one metre, or null while there is nothing to hear. */
        @Nullable
        synchronized float[] next() {
            idle++;
            if (!running && count < CUSHION && !ended) {
                return null;
            }
            running = count >= BLOCK;
            if (count == 0) {
                return null;
            }
            float[] out = new float[BLOCK];
            int n = Math.min(count, BLOCK);
            System.arraycopy(waiting, 0, out, 0, n);
            drop(n);
            return out;
        }

        synchronized boolean isOver() {
            return ended && count == 0 || idle > PATIENCE;
        }
    }
}
