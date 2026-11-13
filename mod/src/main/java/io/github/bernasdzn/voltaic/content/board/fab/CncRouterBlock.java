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

import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Cuts the copper-clad laminate to size and drills a hole for every lead and pin, to
 * the program on the photomask in its slot. The design rides on the board from here on.
 * Drilling time is per hole and falls with shaft speed.
 */
public class CncRouterBlock extends FabKineticBlock<CncRouterBlockEntity> {
    public CncRouterBlock(Properties properties) {
        super(properties);
    }

    @Override
    public Class<CncRouterBlockEntity> getBlockEntityClass() {
        return CncRouterBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CncRouterBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.CNC_ROUTER.get();
    }
}
