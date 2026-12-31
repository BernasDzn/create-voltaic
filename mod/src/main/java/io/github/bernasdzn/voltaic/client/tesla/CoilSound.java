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
package io.github.bernasdzn.voltaic.client.tesla;

import io.github.bernasdzn.voltaic.VoltaicSounds;
import io.github.bernasdzn.voltaic.content.tesla.TeslaCoilBlockEntity;
import io.github.bernasdzn.voltaic.sound.SparkSound;
import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.BufferUtils;

/** A running coil's noise, made as it is played. */
final class CoilSound extends AbstractTickableSoundInstance {
    private static final int RATE = 24000;
    /** Samples made at a time: with the four buffers of the sound engine it is a fifth of a second behind. */
    private static final int CHUNK = RATE / 18;

    private final TeslaCoilBlockEntity coil;
    private volatile double bangs, loud;

    CoilSound(TeslaCoilBlockEntity coil) {
        super(VoltaicSounds.COIL_STREAM.get(), SoundSource.BLOCKS, RandomSource.create());
        this.coil = coil;
        Vec3 at = coil.tower().top(coil.getBlockPos());
        x = at.x;
        y = at.y;
        z = at.z;
        looping = false;
        delay = 0;
        tick();
    }

    @Override
    public void tick() {
        bangs = coil.bangs();
        loud = SparkSound.loudness(coil.readoutPower(), bangs, coil.sparkLength());
        if (coil.isRemoved() || bangs <= 0) {
            stop();
        }
    }

    @Override
    public CompletableFuture<AudioStream> getStream(SoundBufferLibrary library, Sound sound, boolean looping) {
        return CompletableFuture.completedFuture(new Stream());
    }

    private final class Stream implements AudioStream {
        private final SparkSound sparks = new SparkSound(RATE);

        @Override
        public AudioFormat getFormat() {
            return new AudioFormat(RATE, 16, 1, true, false);
        }

        @Override
        public ByteBuffer read(int size) {
            ByteBuffer out = BufferUtils.createByteBuffer(CHUNK * 2);
            for (float s : sparks.next(CHUNK, bangs, loud)) {
                out.putShort((short) (s * 32767));
            }
            out.flip();
            return out;
        }

        @Override
        public void close() {}
    }
}
