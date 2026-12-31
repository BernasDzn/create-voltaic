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
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.NetworkLineDevice;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.Tunable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A computer's way to others, over a cable of two wires on the posts on top. Hold and drag on it to give its station a number. */
public class NetworkPortBlock extends PortBlock<NetworkPortBlockEntity> implements ElectricalBlock, Tunable {
    public NetworkPortBlock(Properties properties) {
        super(properties, new BusFitting.Net());
    }

    /** The cable has the top to itself. */
    @Override
    public boolean busAt(BlockState state, Direction side) {
        return side != Direction.UP && super.busAt(state, side);
    }

    // ---- its number -----------------------------------------------------------------

    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        return getBlockEntityOptional(level, pos).map(be -> Dial.onRelease(Tunable.title("network_port"), NetworkLineDevice.STATIONS - 1,
            be.station() - 1, i -> Component.literal(Integer.toString(i + 1)))).orElse(null);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        withBlockEntityDo(level, pos, be -> be.setStation(step + 1));
    }

    // ---- the cable ------------------------------------------------------------------

    @Override
    public Device createDevice(long id, BlockState state) {
        return new NetworkLineDevice(id);
    }

    @Override
    public double terminalWidth(BlockState state, int terminal) {
        return 2;
    }

    /** The posts on top (art/tools/kit). */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return Placement.HORIZONTAL.pixel(state, terminal == 0 ? 11 : 5, 17, 9);
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return terminal == 0 ? "voltaic.terminal.line_a" : "voltaic.terminal.line_b";
    }

    @Override
    public int terminalTint(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return TINT_INLINE;
    }

    @Override
    public Class<NetworkPortBlockEntity> getBlockEntityClass() {
        return NetworkPortBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends NetworkPortBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.NETWORK_PORT.get();
    }
}
