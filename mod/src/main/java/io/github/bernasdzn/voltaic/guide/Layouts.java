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
package io.github.bernasdzn.voltaic.guide;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import java.util.Map;
import java.util.TreeMap;
import org.jetbrains.annotations.Nullable;

/** The mod's ready-made board layouts by {@code group/name}, for pages that show one. */
public record Layouts(Map<String, BoardDesign> designs) {
    public static final Layouts NONE = new Layouts(Map.of());

    /** From the text of each {@code group/name.pcb} file; one that can't be read is left out. */
    public static Layouts of(Map<String, String> files) {
        Map<String, BoardDesign> out = new TreeMap<>();
        files.forEach((path, text) -> {
            try {
                out.put(path.replaceAll("\\.pcb$", ""), BoardDesign.decode(text.strip()));
            } catch (RuntimeException e) {
                // the drafting table reports it where the player can act on it
            }
        });
        return new Layouts(out);
    }

    @Nullable
    public BoardDesign get(String id) {
        return designs.get(id);
    }
}
