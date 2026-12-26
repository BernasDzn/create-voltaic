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
package io.github.bernasdzn.voltaic.content.board;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.element.CarbonMicrophone;
import io.github.bernasdzn.voltaic.sound.Ears;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Carries the sounds of the world to the microphones on boards. A board with a microphone
 * keeps itself in {@link #register}; a sound played within earshot is handed to its device.
 */
@EventBusSubscriber(modid = Voltaic.MOD_ID)
public final class BoardSounds {
    private BoardSounds() {}

    /** Metres at which a sound of volume 1 stops being heard by a microphone. */
    private static final double REACH = 16;
    /** Metres at which nothing of a voice is left. */
    private static final double VOICE_REACH = 24;
    /** What is quieter than this isn't worth hearing, Pa. */
    public static final double FAINTEST_PA = 1e-3;
    /** Peak pressure of a sound of volume 1 at one metre, pascals. */
    private static final double LOUDNESS_PA = 0.2;
    /** Pitch 1 sounds at this frequency. */
    private static final double PITCH_HZ = 400;

    private static final Map<CircuitBoardBlockEntity, Boolean> MICROPHONES =
        Collections.synchronizedMap(new WeakHashMap<>());

    /** Lists a board whose design has a microphone, or takes it off the list. */
    static void register(CircuitBoardBlockEntity board, boolean listening) {
        if (listening) {
            MICROPHONES.put(board, Boolean.TRUE);
        } else {
            MICROPHONES.remove(board);
        }
    }

    @SubscribeEvent
    public static void onSound(PlayLevelSoundEvent.AtPosition event) {
        if (event.getLevel() instanceof ServerLevel level && !event.isCanceled()) {
            heard(level, event.getPosition(), event.getNewVolume(), event.getNewPitch());
        }
    }

    @SubscribeEvent
    public static void onEntitySound(PlayLevelSoundEvent.AtEntity event) {
        if (event.getLevel() instanceof ServerLevel level && !event.isCanceled()) {
            Entity e = event.getEntity();
            heard(level, e.position(), event.getNewVolume(), event.getNewPitch());
        }
    }

    /** Whether there is anything to talk into. */
    public static boolean anyMicrophones() {
        return !MICROPHONES.isEmpty();
    }

    /**
     * Adds a tick of real sound (a voice, a loudspeaker) to what every microphone in earshot hears.
     *
     * @param pascals pressure at one metre from {@code at}, {@link CarbonMicrophone#RATE} samples a second
     * @param deaf    where a board stands that doesn't hear it, or null
     * @param heard   by board, what its microphone hears so far
     */
    public static void heard(Level level, Vec3 at, float[] pascals, @Nullable BlockPos deaf, Map<BoardDevice, float[]> heard) {
        for (CircuitBoardBlockEntity be : microphones()) {
            if (be.isRemoved() || be.getLevel() != level || be.getBlockPos().equals(deaf)) {
                continue;
            }
            double near = 1 / Math.max(Math.sqrt(at.distanceToSqr(Vec3.atCenterOf(be.getBlockPos()))), 0.5);
            if (near >= 1 / VOICE_REACH) {
                heard(be, pascals, (float) near, heard);
            }
        }
    }

    /** Adds {@code share} of a tick of real sound to what one microphone hears. */
    public static void heard(CircuitBoardBlockEntity microphone, float[] pascals, float share, Map<BoardDevice, float[]> heard) {
        float peak = 0;
        for (float p : pascals) {
            peak = Math.max(peak, Math.abs(p));
        }
        if (peak * share < FAINTEST_PA || !(microphone.device() instanceof BoardDevice device)) {
            return;
        }
        float[] sum = heard.computeIfAbsent(device, d -> new float[pascals.length]);
        for (int i = 0; i < pascals.length; i++) {
            sum[i] += share * pascals[i];
        }
    }

    /** Every loaded board with a microphone. */
    public static List<CircuitBoardBlockEntity> microphones() {
        synchronized (MICROPHONES) {
            return new ArrayList<>(MICROPHONES.keySet());
        }
    }

    /**
     * Tells every microphone that no player's game listens for (see {@link Ears}) of a sound of {@code volume}
     * and {@code pitch} at {@code at}. What it really sounds like only a player's game knows: these hear a
     * struck note of that loudness and pitch.
     */
    public static void heard(Level level, Vec3 at, float volume, float pitch) {
        if (MICROPHONES.isEmpty()) {
            return;
        }
        double reach = REACH * Math.max(volume, 1);
        for (CircuitBoardBlockEntity be : microphones()) {
            if (be.isRemoved() || be.getLevel() != level || Ears.listensFor(be)) {
                continue;
            }
            BlockPos bp = be.getBlockPos();
            double d = Math.sqrt(at.distanceToSqr(bp.getX() + 0.5, bp.getY() + 0.5, bp.getZ() + 0.5));
            if (d > reach) {
                continue;
            }
            double p = LOUDNESS_PA * volume / Math.max(d, 0.5);
            if (p < FAINTEST_PA) {
                continue;
            }
            if (be.device() instanceof BoardDevice device) {
                device.hearSound(p, PITCH_HZ * pitch);
            }
        }
    }
}
