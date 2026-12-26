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
package io.github.bernasdzn.voltaic.network;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.sound.Ears;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A tick of what the game sounds like at a microphone, worked out by the game of the player who listens for it:
 * samples at {@link io.github.bernasdzn.voltaic.solver.element.CarbonMicrophone#RATE}, the largest of which is
 * {@code peak} pascals. One without samples says that it is quiet from here on.
 */
public record OverheardPayload(BlockPos microphone, float peak, short[] samples) implements CustomPacketPayload {
    public static final Type<OverheardPayload> TYPE = new Type<>(Voltaic.asResource("overheard"));
    public static final StreamCodec<FriendlyByteBuf, OverheardPayload> CODEC =
        StreamCodec.ofMember(OverheardPayload::write, OverheardPayload::read);
    private static final int MAX_SAMPLES = 400;
    /** Nothing in the game is louder than this, Pa. */
    private static final float MAX_PEAK = 200;

    public static OverheardPayload of(BlockPos microphone, float[] pascals) {
        float peak = 0;
        for (float p : pascals) {
            peak = Math.max(peak, Math.abs(p));
        }
        short[] samples = new short[pascals.length];
        for (int i = 0; i < samples.length; i++) {
            samples[i] = (short) (peak == 0 ? 0 : Math.round(pascals[i] / peak * 32767));
        }
        return new OverheardPayload(microphone, peak, samples);
    }

    private static OverheardPayload read(FriendlyByteBuf buf) {
        BlockPos at = buf.readBlockPos();
        float peak = buf.readFloat();
        short[] s = new short[Math.max(0, Math.min(buf.readVarInt(), MAX_SAMPLES))];
        for (int i = 0; i < s.length; i++) {
            s[i] = buf.readShort();
        }
        return new OverheardPayload(at, peak, s);
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(microphone);
        buf.writeFloat(peak);
        buf.writeVarInt(samples.length);
        for (short s : samples) {
            buf.writeShort(s);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(OverheardPayload p, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !(p.peak() >= 0 && p.peak() <= MAX_PEAK)) {
            return;
        }
        float[] pascals = new float[p.samples().length];
        for (int i = 0; i < pascals.length; i++) {
            pascals[i] = p.samples()[i] * p.peak() / 32767;
        }
        Ears.overheard(player, p.microphone(), pascals);
    }
}
