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
package io.github.bernasdzn.voltaic.content.board.fab;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * How well a board's fabrication went, step by step, each from 0 (done right) to 1
 * (done as badly as it can be). The test fixture and the card frame turn these into
 * real faults in the circuit: traces gone open, neighbouring nets bridged, leads not
 * soldered.
 *
 * @param filmLift   the photoresist didn't stick: traces under it etch away (no step sets it since lamination became heated compacting)
 * @param residue    copper left between traces (spent or cold etchant): bridges between nets
 * @param coldJoints the solder never properly melted (solder pot too cold): leads left open
 */
public record BoardQuality(float filmLift, float residue, float coldJoints) {
    public static final BoardQuality PERFECT = new BoardQuality(0, 0, 0);

    public static final Codec<BoardQuality> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.FLOAT.optionalFieldOf("film_lift", 0f).forGetter(BoardQuality::filmLift),
        Codec.FLOAT.optionalFieldOf("residue", 0f).forGetter(BoardQuality::residue),
        Codec.FLOAT.optionalFieldOf("cold_joints", 0f).forGetter(BoardQuality::coldJoints)
    ).apply(i, BoardQuality::new));

    public static final StreamCodec<ByteBuf, BoardQuality> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.FLOAT, BoardQuality::filmLift,
        ByteBufCodecs.FLOAT, BoardQuality::residue,
        ByteBufCodecs.FLOAT, BoardQuality::coldJoints,
        BoardQuality::new);

    public BoardQuality withFilmLift(float v) {
        return new BoardQuality(Math.max(filmLift, clamp(v)), residue, coldJoints);
    }

    public BoardQuality withResidue(float v) {
        return new BoardQuality(filmLift, Math.max(residue, clamp(v)), coldJoints);
    }

    public BoardQuality withColdJoints(float v) {
        return new BoardQuality(filmLift, residue, clamp(v));
    }

    public boolean perfect() {
        return filmLift == 0 && residue == 0 && coldJoints == 0;
    }

    private static float clamp(float v) {
        return Math.max(0, Math.min(1, v));
    }
}
