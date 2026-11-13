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
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.util.Facing;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Presses a sheet of dry-film photoresist onto a drilled board between two heated
 * rollers. The rollers need the shaft turning and must be hot: below about 100 °C
 * the film doesn't bond everywhere, and where it lifts the etch will eat the traces.
 * The heater is a 120 V, 800 W element on the grid with a thermostat at 120 °C.
 */
public class LaminatorBlock extends FabKineticBlock<LaminatorBlockEntity> implements ElectricalBlock {
    public LaminatorBlock(Properties properties) {
        super(properties);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return LaminatorBlockEntity.newHeater().createDevice(id);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return Facing.pixel(12, 3, 16, state.getValue(HORIZONTAL_FACING));
    }

    @Override
    public Class<LaminatorBlockEntity> getBlockEntityClass() {
        return LaminatorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends LaminatorBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.LAMINATOR.get();
    }
}
