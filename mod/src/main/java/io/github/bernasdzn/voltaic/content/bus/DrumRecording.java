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
package io.github.bernasdzn.voltaic.content.bus;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.solver.board.DrumPort;
import io.netty.buffer.ByteBuf;
import java.util.Arrays;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * What a magnetic drum carries that was picked up with something on it: where in the world's data that is kept, as every client that sees
 * an item gets all of its data, and how many files there are.
 */
public record DrumRecording(UUID id, int files) {
    public static final Codec<DrumRecording> CODEC = RecordCodecBuilder.create(i -> i.group(
        UUIDUtil.CODEC.fieldOf("id").forGetter(DrumRecording::id),
        Codec.INT.fieldOf("files").forGetter(DrumRecording::files)).apply(i, DrumRecording::new));
    public static final StreamCodec<ByteBuf, DrumRecording> STREAM_CODEC = StreamCodec.composite(
        UUIDUtil.STREAM_CODEC, DrumRecording::id, ByteBufCodecs.VAR_INT, DrumRecording::files, DrumRecording::new);
    private static final String BYTES = "Bytes";

    /** Puts {@code skin} away. */
    public static DrumRecording keep(MinecraftServer server, byte[] skin, int files) {
        DrumRecording r = new DrumRecording(UUID.randomUUID(), files);
        Kept kept = r.open(server);
        kept.skin = skin.clone();
        kept.setDirty();
        return r;
    }

    /** A copy of what was put away. */
    public byte[] skin(MinecraftServer server) {
        return Arrays.copyOf(open(server).skin, DrumPort.BYTES);
    }

    private Kept open(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Kept::new, Kept::load, null), Voltaic.MOD_ID + "_drum_" + id);
    }

    private static final class Kept extends SavedData {
        private byte[] skin = {};

        static Kept load(CompoundTag tag, HolderLookup.Provider registries) {
            Kept k = new Kept();
            k.skin = tag.getByteArray(BYTES);
            return k;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putByteArray(BYTES, skin);
            return tag;
        }
    }
}
