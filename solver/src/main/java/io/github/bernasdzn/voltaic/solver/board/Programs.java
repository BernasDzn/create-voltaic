/*
 * Create: Voltaic - realistic electricity for Create
 * Copyright (C) 2026 BernasDzn and contributors
 *
 * Portions derived from CircuitJS1, Copyright (C) Paul Falstad and Iain Sharp,
 * https://github.com/sharpie7/circuitjs1, licensed GPL-2.0-or-later.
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

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** What can be burnt into a program memory, by name: images made from tools/computer. */
public final class Programs {
    /** Bytes of an image. */
    public static final int SIZE = 1 << 15;
    private static final Map<String, byte[]> IMAGES = new ConcurrentHashMap<>();

    private Programs() {
    }

    /** The image called {@code name}, or an erased memory's: all ones. Not to be changed. */
    public static byte[] of(String name) {
        return IMAGES.computeIfAbsent(name.strip().toLowerCase(Locale.ROOT), (n) -> {
            byte[] image = new byte[SIZE];
            Arrays.fill(image, (byte) 0xff);
            if (!n.matches("[a-z0-9_]+")) {
                return image;
            }
            try (InputStream in = Programs.class.getResourceAsStream(n + ".rom")) {
                if (in != null) {
                    in.readNBytes(image, 0, SIZE);
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            return image;
        });
    }

    /** Puts an image under a name (for tests). */
    static void put(String name, byte[] image) {
        IMAGES.put(name.toLowerCase(Locale.ROOT), image);
    }

    /** The font of the screens: eight bytes a character. */
    public static byte[] font() {
        byte[] f = new byte[2048];
        try (InputStream in = Programs.class.getResourceAsStream("screen.font")) {
            in.readNBytes(f, 0, f.length);
            return f;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
