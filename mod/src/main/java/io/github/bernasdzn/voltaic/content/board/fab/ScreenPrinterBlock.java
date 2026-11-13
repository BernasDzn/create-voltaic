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
 * Prints through a stencil screen with a squeegee: green solder mask over a bare board,
 * or, on a second pass with legend ink, the white outlines and labels of every part.
 * The mask keeps solder where it belongs at the assembly bench; the legend shows the
 * assembler where each part goes, so the board goes together in half the time.
 */
public class ScreenPrinterBlock extends FabKineticBlock<ScreenPrinterBlockEntity> {
    public ScreenPrinterBlock(Properties properties) {
        super(properties);
    }

    @Override
    public Class<ScreenPrinterBlockEntity> getBlockEntityClass() {
        return ScreenPrinterBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ScreenPrinterBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.SCREEN_PRINTER.get();
    }
}
