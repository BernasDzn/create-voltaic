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
package io.github.bernasdzn.voltaic.content.board;

/**
 * A drafting table for creative mode: the same drawing board, but Print hands over a
 * finished, tested card at no cost, skipping the fabrication line. It has no recipe
 * and refuses to print for anyone not in creative mode.
 */
public class CreativePcbTableBlock extends DraftingTableBlock {
    public CreativePcbTableBlock(Properties properties) {
        super(properties);
    }

    @Override
    public boolean creative() {
        return true;
    }
}
