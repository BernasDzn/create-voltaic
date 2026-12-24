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
package io.github.bernasdzn.voltaic.content.recorder;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.bernasdzn.voltaic.solver.element.MagneticTape;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a reel that has been recorded on carries: which recording it is (the sound itself is in the world's
 * {@link TapeLibrary}, as a map's picture is with the maps) and how much of the reel it takes up.
 */
public record TapeRecording(UUID id, int used) {
    public static final Codec<TapeRecording> CODEC = RecordCodecBuilder.create(i -> i.group(
        UUIDUtil.CODEC.fieldOf("id").forGetter(TapeRecording::id),
        Codec.INT.fieldOf("used").forGetter(TapeRecording::used)).apply(i, TapeRecording::new));
    public static final StreamCodec<ByteBuf, TapeRecording> STREAM_CODEC = StreamCodec.composite(
        UUIDUtil.STREAM_CODEC, TapeRecording::id, ByteBufCodecs.VAR_INT, TapeRecording::used, TapeRecording::new);

    /** Minutes and seconds that pass until {@code place} is at the head, at the standard speed. */
    public static String clock(double place) {
        int s = (int) Math.ceil(place / MagneticTape.CELLS_PER_SECOND);
        return "%d:%02d".formatted(s / 60, s % 60);
    }
}
