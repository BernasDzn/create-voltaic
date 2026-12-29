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
package io.github.bernasdzn.voltaic.content.television;

import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.television.SignalDevice;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The H on the roof: a dipole and a reflector behind it. It gives and takes best where its front points, twice as well as
 * backwards, and the better the higher it stands.
 */
public class AerialBlock extends TelevisionBlock<AerialBlockEntity> implements ElectricalBlock, PlacedBlock {
    public AerialBlock(Properties properties) {
        super(properties, new double[] {6, 0, 6, 10, 16, 10}, new double[] {7, 14, 0, 9, 16, 16});
    }

    @Override
    protected void clicked(AerialBlockEntity be, Player player) {}

    @Override
    public Device createDevice(long id, BlockState state) {
        return new SignalDevice(id, SignalDevice.Port.AERIAL);
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return placement().pixel(state, terminal == 0 ? 12 : 4, 4, 8);
    }

    @Override
    public double terminalWidth(BlockState state, int terminal) {
        return 2;
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return terminal == 0 ? "voltaic.terminal.aerial_a" : "voltaic.terminal.aerial_b";
    }

    @Override
    public int terminalTint(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return TelevisionPart.tint(SignalDevice.Port.AERIAL, terminal);
    }

    @Override
    public Class<AerialBlockEntity> getBlockEntityClass() {
        return AerialBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends AerialBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.TELEVISION_AERIAL.get();
    }
}
