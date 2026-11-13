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
import io.github.bernasdzn.voltaic.solver.board.BoardFaults;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** What the test fixture found on a card: nets split, nets joined, parts not soldered. */
public record TestReport(int opens, int shorts, int badJoints) {
    public static final Codec<TestReport> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.INT.optionalFieldOf("opens", 0).forGetter(TestReport::opens),
        Codec.INT.optionalFieldOf("shorts", 0).forGetter(TestReport::shorts),
        Codec.INT.optionalFieldOf("bad_joints", 0).forGetter(TestReport::badJoints)
    ).apply(i, TestReport::new));

    public static final StreamCodec<ByteBuf, TestReport> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, TestReport::opens,
        ByteBufCodecs.VAR_INT, TestReport::shorts,
        ByteBufCodecs.VAR_INT, TestReport::badJoints,
        TestReport::new);

    public static TestReport of(BoardFaults.Report r) {
        return new TestReport(r.opens(), r.shorts(), r.badJoints());
    }

    public boolean pass() {
        return opens == 0 && shorts == 0 && badJoints == 0;
    }
}
