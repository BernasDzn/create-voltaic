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

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.content.board.BoardSounds;
import io.github.bernasdzn.voltaic.network.OverheardPayload;
import io.github.bernasdzn.voltaic.solver.element.CarbonMicrophone;
import io.github.bernasdzn.voltaic.sound.Recording;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * What the game sounds like at the microphones this player's game listens for (see
 * {@link io.github.bernasdzn.voltaic.sound.Ears}). It follows every sound that the game plays somewhere in the
 * world, whatever the volume sliders say, reads the sound's own file, and each tick mixes what is near enough to
 * a microphone as loud as it is there. What has no place in the world stays out: menus and background music.
 */
@EventBusSubscriber(modid = Voltaic.MOD_ID, value = Dist.CLIENT)
public final class WorldSounds {
    private static final int BLOCK = CarbonMicrophone.RATE / 20;
    /** Peak pressure at one metre of the loudest a sound file can hold, at volume 1, Pa: a raised voice. */
    private static final double FULL_SCALE_PA = 0.7;
    /** Highest sample of a long file that isn't read to its end yet; and the least that a file is taken to have. */
    private static final double LIKELY_PEAK = 0.4, FAINTEST_PEAK = 0.01;
    /** Nothing is heard from nearer than this, blocks. */
    private static final double NEAREST = 0.5;
    /** Ticks a sound waits for its file, so that its attack isn't lost. */
    private static final int WAIT = 10;
    /** Ticks after which a sound nobody has measured is over: one from memory, and one long enough to be read as it plays. */
    private static final int LONGEST = 20 * 60, LONGEST_STREAM = 20 * 60 * 15;
    /** Quiet ticks sent before a microphone is told that it is quiet. */
    private static final int HANG = 10;
    /** Samples kept of files that no sound is playing just now. */
    private static final int KEPT = 12_000_000;

    private static final List<Track> TRACKS = new ArrayList<>();
    private static final Map<BlockPos, Microphone> MICROPHONES = new HashMap<>();
    private static final Map<ResourceLocation, Recording> FILES = new LinkedHashMap<>(16, 0.75f, true);
    private static boolean onlyListening;
    /** A jukebox out of earshot started, and wrote its record's name across the screen. */
    private static boolean saysWhatItPlays;

    private WorldSounds() {}

    /** A microphone, and what of the world is worked out for it alone. */
    private static final class Microphone {
        final BlockPos at;
        final Vec3 centre;
        final float[] mix = new float[BLOCK];
        int quiet = HANG;
        int rainSoundTime;

        Microphone(BlockPos at) {
            this.at = at;
            this.centre = Vec3.atCenterOf(at);
        }
    }

    /** A sound under way. */
    private static final class Track {
        final SoundInstance sound;
        /** The only one that hears it, or null: all do. */
        @Nullable
        final Microphone only;
        /** The game's sound engine doesn't play it. */
        boolean silent;
        /** How loud it was at each microphone at the end of the last tick. */
        final Map<Microphone, Float> gains = new WeakHashMap<>();
        @Nullable
        Sound file;
        @Nullable
        Recording recording;
        float volume, pitch;
        double second;
        int age;

        Track(SoundInstance sound, @Nullable Microphone only, boolean silent) {
            this.sound = sound;
            this.only = only;
            this.silent = silent;
        }

        /** What is left at a microphone of the pressure at one metre. */
        double reaches(Microphone m) {
            // as in the game, more than volume 1 doesn't make it louder close by but carries further
            double far = Math.max(volume, 1);
            double nearest = volume > 1 ? 1 : NEAREST;
            double d = m.centre.distanceTo(new Vec3(sound.getX(), sound.getY(), sound.getZ())) / far;
            double edge = d / file.getAttenuationDistance();
            return edge >= 1 ? 0 : (1 - edge * edge) / Math.max(d, nearest);
        }

        /**
         * Pressure at one metre per unit of the file's samples. The game keeps what is faint, such as footsteps,
         * far further below a cow than it is in truth, to have it out of the way: a step on grass would drown in
         * the noise of any microphone. So a sound is here as strong as the cube root of what the game makes of it.
         */
        double strength() {
            double peak = recording.isWhole() ? recording.peak() : Math.max(recording.peak(), LIKELY_PEAK);
            peak = Math.max(peak, FAINTEST_PEAK);
            return FULL_SCALE_PA * Math.cbrt(Math.min(volume, 1) * peak) / peak;
        }
    }

    // ---- what plays ------------------------------------------------------------------------

    /** The microphones to listen for from now on. */
    public static void listenFor(Collection<BlockPos> places) {
        MICROPHONES.keySet().retainAll(places);
        for (BlockPos at : places) {
            MICROPHONES.computeIfAbsent(at.immutable(), Microphone::new);
        }
    }

    /** What the server sends until this is off again is too far away for the player to hear. */
    public static void onlyListen(boolean only) {
        onlyListening = only;
        if (!only && saysWhatItPlays) {
            saysWhatItPlays = false;
            Minecraft.getInstance().gui.setOverlayMessage(CommonComponents.EMPTY, false);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlay(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        if (sound == null) {
            return;
        }
        boolean somewhere = !sound.isRelative() && sound.getAttenuation() == SoundInstance.Attenuation.LINEAR
            && !(sound instanceof ClientSoundStreams.StreamSound); // (the server hands on what loudspeakers play)
        // rain falls round the player's head only: each microphone gets its own
        boolean rain = SoundEvents.WEATHER_RAIN.getLocation().equals(sound.getLocation())
            || SoundEvents.WEATHER_RAIN_ABOVE.getLocation().equals(sound.getLocation());
        if (somewhere && !rain) {
            TRACKS.add(new Track(sound, null, onlyListening));
        }
        if (onlyListening) {
            sound.resolve(Minecraft.getInstance().getSoundManager());
            event.setSound(null);
            saysWhatItPlays |= sound.getSource() == SoundSource.RECORDS;
        }
    }

    public static void stopped(SoundInstance sound) {
        TRACKS.removeIf(t -> t.sound == sound);
    }

    public static void allStopped() {
        TRACKS.clear();
    }

    // ---- what is heard ---------------------------------------------------------------------

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            TRACKS.clear();
            MICROPHONES.clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        for (Microphone m : MICROPHONES.values()) {
            Arrays.fill(m.mix, 0);
            rain(mc, m);
        }
        SoundManager sounds = mc.getSoundManager();
        float[] block = new float[BLOCK];
        for (Iterator<Track> it = TRACKS.iterator(); it.hasNext(); ) {
            if (!play(it.next(), sounds, block)) {
                it.remove();
            }
        }
        for (Microphone m : MICROPHONES.values()) {
            send(m);
        }
        trim();
    }

    /** Moves a sound on by a tick and mixes it in where it is heard. False when it is over. */
    private static boolean play(Track t, SoundManager sounds, float[] block) {
        t.age++;
        boolean moves = t.sound instanceof TickableSoundInstance;
        if (moves) {
            TickableSoundInstance ticking = (TickableSoundInstance) t.sound;
            if (t.age == 1 && !sounds.isActive(t.sound)) {
                t.silent = true; // turned down to nothing
            }
            if (t.silent) {
                ticking.tick();
            }
            if (ticking.isStopped() || !t.silent && !sounds.isActive(t.sound)) {
                return false;
            }
        }
        if (t.file == null) {
            t.file = t.sound.getSound();
            if (t.file == null || t.file == SoundManager.EMPTY_SOUND || t.file == SoundManager.INTENTIONALLY_EMPTY_SOUND) {
                return false;
            }
        }
        if (moves || t.age == 1) {
            t.volume = t.sound.getVolume();
            t.pitch = Mth.clamp(t.sound.getPitch(), 0.5f, 2);
        }
        boolean looping = t.sound.isLooping() && t.sound.getDelay() == 0;
        if (t.age > (t.file.shouldStream() ? LONGEST_STREAM : LONGEST) && !looping) {
            return false;
        }
        boolean played = false;
        for (Microphone m : MICROPHONES.values()) {
            double reaches = t.only != null && t.only != m ? 0 : t.reaches(m);
            Float before = t.gains.get(m);
            if (reaches == 0 && (before == null || before == 0)) {
                continue;
            }
            if (t.recording == null) {
                t.recording = read(t.file.getPath());
            }
            boolean ready = t.file.shouldStream() ? t.recording.ready(t.second) : t.recording.isWhole();
            if (!ready && t.second == 0 && t.age <= WAIT) {
                return true;
            }
            float gain = (float) (reaches * t.strength());
            float from = before == null ? gain : before;
            t.gains.put(m, gain);
            if (!played) {
                t.recording.play(t.second, t.pitch, looping, block);
                played = true;
            }
            for (int i = 0; i < BLOCK; i++) {
                m.mix[i] += block[i] * (from + (gain - from) * (i + 1) / BLOCK);
            }
        }
        t.second += t.pitch / 20;
        return looping || t.recording == null || t.second < t.recording.seconds();
    }

    private static void send(Microphone m) {
        float peak = 0;
        for (float p : m.mix) {
            peak = Math.max(peak, Math.abs(p));
        }
        m.quiet = peak >= BoardSounds.FAINTEST_PA ? 0 : m.quiet + 1;
        if (m.quiet < HANG) {
            PacketDistributor.sendToServer(OverheardPayload.of(m.at, m.mix));
        } else if (m.quiet == HANG) {
            PacketDistributor.sendToServer(OverheardPayload.of(m.at, new float[0]));
        }
    }

    /** Rain on what stands round a microphone, by the game's own rules for rain round the player. */
    private static void rain(Minecraft mc, Microphone m) {
        ClientLevel level = mc.level;
        float rain = level.getRainLevel(1);
        if (rain <= 0 || !level.isLoaded(m.at)) {
            return;
        }
        RandomSource random = level.random;
        BlockPos drop = null;
        for (int i = (int) (100 * rain * rain); i > 0; i--) {
            BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING,
                m.at.offset(random.nextInt(21) - 10, 0, random.nextInt(21) - 10));
            if (Math.abs(p.getY() - m.at.getY()) <= 10 && p.getY() > level.getMinBuildHeight()
                && level.getBiome(p).value().getPrecipitationAt(p) == Biome.Precipitation.RAIN) {
                drop = p.below();
                break; // (one place is as good as another)
            }
        }
        if (drop == null || random.nextInt(3) >= m.rainSoundTime++) {
            return;
        }
        m.rainSoundTime = 0;
        boolean above = drop.getY() > m.at.getY() + 1
            && level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, m.at).getY() > m.at.getY() + 1;
        SoundInstance sound = new SimpleSoundInstance(above ? SoundEvents.WEATHER_RAIN_ABOVE : SoundEvents.WEATHER_RAIN,
            SoundSource.WEATHER, above ? 0.1f : 0.2f, above ? 0.5f : 1, RandomSource.create(random.nextLong()), drop);
        sound.resolve(mc.getSoundManager());
        TRACKS.add(new Track(sound, m, true));
    }

    // ---- the files -------------------------------------------------------------------------

    private static Recording read(ResourceLocation path) {
        return FILES.computeIfAbsent(path, p -> {
            Recording r = new Recording();
            Util.nonCriticalIoPool().execute(() -> {
                try (var in = Minecraft.getInstance().getResourceManager().open(p); var ogg = new JOrbisAudioStream(in)) {
                    int channels = ogg.getFormat().getChannels();
                    r.setRate((int) ogg.getFormat().getSampleRate());
                    float[] sum = {0, 0};
                    while (ogg.readChunk(s -> {
                        sum[0] += s;
                        if (++sum[1] == channels) {
                            r.add(sum[0] / channels);
                            sum[0] = sum[1] = 0;
                        }
                    })) { }
                } catch (IOException e) {
                    Voltaic.LOGGER.warn("Can't read the sound {}", p, e);
                } finally {
                    r.finish();
                }
            });
            return r;
        });
    }

    /** Lets go of the files used longest ago. */
    private static void trim() {
        long kept = 0;
        for (Recording r : FILES.values()) {
            kept += r.length();
        }
        for (Iterator<Recording> it = FILES.values().iterator(); kept > KEPT && it.hasNext(); ) {
            kept -= it.next().length();
            it.remove();
        }
    }
}
