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

import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.BusFitting;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** A computer's place in a network of Stock Links: it counts what is there and has it sent. */
public class StockPortBlock extends PortBlock<StockPortBlockEntity> {
    public StockPortBlock(Properties properties) {
        super(properties, new BusFitting.Counter());
    }

    @Override
    public Class<StockPortBlockEntity> getBlockEntityClass() {
        return StockPortBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends StockPortBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.STOCK_PORT.get();
    }
}
