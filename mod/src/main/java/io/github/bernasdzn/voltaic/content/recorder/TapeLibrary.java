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

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.solver.element.MagneticTape;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * One reel's sound, in a file of its own in the overworld's data folder. An item could not carry it: five
 * minutes are 2.4 MB, and every client that sees an item gets all of its data.
 */
public final class TapeLibrary extends SavedData {
    private static final String CELLS = "Cells";

    private final MagneticTape tape = new MagneticTape();

    private TapeLibrary() {}

    public static TapeLibrary open(MinecraftServer server, UUID id) {
        return server.overworld().getDataStorage().computeIfAbsent(
            new Factory<>(TapeLibrary::new, TapeLibrary::load, null), Voltaic.MOD_ID + "_tape_" + id);
    }

    public MagneticTape tape() {
        return tape;
    }

    private static TapeLibrary load(CompoundTag tag, HolderLookup.Provider registries) {
        TapeLibrary reel = new TapeLibrary();
        reel.tape.load(tag.getByteArray(CELLS));
        return reel;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putByteArray(CELLS, tape.save());
        return tag;
    }
}
