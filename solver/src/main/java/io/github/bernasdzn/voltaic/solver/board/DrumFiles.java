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
package io.github.bernasdzn.voltaic.solver.board;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Reads what a store (tools/computer/store.s) has on its drum, for whoever looks at the drum. */
public final class DrumFiles {
    private static final int FILES = 32, ENTRY = 16, FAT = 8 * 64, MARK = 10 * 64, FIRST = 3, BLOCKS = 104;
    private static final byte[] MAGIC = "V65D".getBytes(StandardCharsets.US_ASCII);

    /** One file: its name, its length and the station it is from. */
    public record Entry(String name, int bytes, int from) {}

    private DrumFiles() {}

    /** Whether a store has used it. */
    public static boolean isStore(byte[] skin) {
        for (int i = 0; i < MAGIC.length; i++) {
            if (skin[MARK + i] != MAGIC[i]) {
                return false;
            }
        }
        return true;
    }

    public static List<Entry> on(byte[] skin) {
        List<Entry> files = new ArrayList<>();
        for (int n = 0; n < FILES && isStore(skin); n++) {
            int at = n * ENTRY;
            if (skin[at] != 0) {
                files.add(new Entry(new String(skin, at, 8, StandardCharsets.US_ASCII).replaceAll("[^ -~]", "").strip(),
                    skin[at + 12] & 255 | (skin[at + 13] & 255) << 8, skin[at + 11] & 255));
            }
        }
        return files;
    }

    /** Blocks of 240 bytes that are free. */
    public static int freeBlocks(byte[] skin) {
        int free = 0;
        for (int b = FIRST; b < BLOCKS; b++) {
            free += skin[FAT + b] == 0 ? 1 : 0;
        }
        return free;
    }
}
