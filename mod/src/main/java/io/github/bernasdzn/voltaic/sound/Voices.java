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
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.element.CarbonMicrophone;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Carries sound to the microphones on boards, sample by sample. What players say (from Simple Voice Chat, see
 * compat/voicechat) and what loudspeakers play sounds at a place, and every board in earshot gets its share;
 * what the game itself sounds like comes ready mixed for one microphone (see {@link Ears}). Each tick a board
 * gets the next 50 ms of all of it as pressure on its microphone's diaphragm. While somebody speaks to a
 * microphone, everything but voices is turned down there, so that the words stand out.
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

    /** Where a voice comes from. */
    public record Mouth(ServerLevel level, Vec3 at) {}

    private static final Map<UUID, Voice> VOICES = new ConcurrentHashMap<>();
    /** What each loudspeaker plays, by its stream's key. Only on the server's thread, as the next. */
    private static final Map<Long, Loudspeaker> LOUDSPEAKERS = new HashMap<>();
    /** The game's own sounds, by the microphone they were mixed for. */
    private static final Map<CircuitBoardBlockEntity, Cushion> GAME = new WeakHashMap<>();

    /** What is left of everything else at a microphone while somebody speaks to it. */
    private static final double BEHIND_A_VOICE = 0.2;
    /** Somebody speaks to a microphone from this pressure on, Pa. */
    private static final double SPEAKS_PA = 0.02;
    /** Ticks that a pause between two words may last. */
    private static final int PAUSE = 12;
    /** Seconds, about, in which the rest gives way to a voice, and comes back after it. */
    private static final double GIVES_WAY = 0.03, COMES_BACK = 0.4;
    /** The microphones that somebody spoke to a moment ago. */
    private static final Map<BoardDevice, Speech> SPOKEN_TO = new HashMap<>();

    private static final class Speech {
        int quiet;
        double share = 1;
    }

    private record Loudspeaker(Cushion sound, Mouth mouth) {}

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
            voice.cushion.end();
        }
    }

    /** A loudspeaker plays a tick of sound, {@code pascals} at one metre. The microphone on its own board doesn't hear it. */
    static void played(long key, ServerLevel level, Vec3 at, float[] samples, double pascals) {
        if (!BoardSounds.anyMicrophones()) {
            return;
        }
        Loudspeaker from = LOUDSPEAKERS.computeIfAbsent(key, k -> new Loudspeaker(new Cushion(), new Mouth(level, at)));
        for (float s : samples) {
            from.sound.add((float) (s * pascals));
        }
    }

    /** The next bit of what the game sounds like at a microphone, in pascals; an empty one ends it. */
    static void overheard(CircuitBoardBlockEntity microphone, float[] pascals) {
        Cushion sound = GAME.computeIfAbsent(microphone, k -> new Cushion());
        for (float p : pascals) {
            sound.add(p);
        }
        if (pascals.length == 0) {
            sound.end();
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Pre event) {
        Map<BoardDevice, float[]> voices = new HashMap<>(), heard = new HashMap<>();
        VOICES.values().removeIf(voice -> {
            float[] said = voice.cushion.next();
            Mouth mouth = said == null ? null : voice.mouth.get();
            if (mouth != null) {
                BoardSounds.heard(mouth.level(), mouth.at(), said, null, voices);
            }
            return voice.cushion.isOver();
        });
        LOUDSPEAKERS.values().removeIf(from -> {
            float[] played = from.sound.next();
            if (played != null) {
                BoardSounds.heard(from.mouth.level(), from.mouth.at(), played, BlockPos.containing(from.mouth.at()), heard);
            }
            return from.sound.isOver();
        });
        GAME.entrySet().removeIf(e -> {
            float[] sounds = e.getValue().next();
            if (sounds != null && !e.getKey().isRemoved()) {
                BoardSounds.heard(e.getKey(), sounds, 1, heard);
            }
            return e.getValue().isOver();
        });
        makeWay(voices, heard);
        voices.forEach((board, said) -> {
            float[] rest = heard.putIfAbsent(board, said);
            for (int i = 0; rest != null && i < rest.length; i++) {
                rest[i] += said[i];
            }
        });
        heard.forEach(BoardDevice::hearSound);
    }

    /** Turns down what else is heard where somebody speaks. */
    private static void makeWay(Map<BoardDevice, float[]> voices, Map<BoardDevice, float[]> rest) {
        voices.forEach((board, said) -> {
            for (float p : said) {
                if (Math.abs(p) >= SPEAKS_PA) {
                    SPOKEN_TO.computeIfAbsent(board, b -> new Speech()).quiet = 0;
                    break;
                }
            }
        });
        SPOKEN_TO.entrySet().removeIf(e -> {
            Speech speech = e.getValue();
            boolean speaks = speech.quiet++ < PAUSE;
            double to = speaks ? BEHIND_A_VOICE : 1;
            double step = 1 / ((speaks ? GIVES_WAY : COMES_BACK) * CarbonMicrophone.RATE);
            float[] sounds = rest.get(e.getKey());
            for (int i = 0; i < Cushion.BLOCK; i++) {
                speech.share += (to - speech.share) * step;
                if (sounds != null) {
                    sounds[i] *= (float) speech.share;
                }
            }
            return !speaks && speech.share > 0.99;
        });
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        VOICES.clear();
        LOUDSPEAKERS.clear();
        GAME.clear();
        SPOKEN_TO.clear();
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
        final Cushion cushion = new Cushion();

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
                cushion.add(sum);
            }
        }
    }
}
