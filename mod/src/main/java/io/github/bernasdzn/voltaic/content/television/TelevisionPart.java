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

import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.television.SetSupplyDevice;
import io.github.bernasdzn.voltaic.solver.television.SignalDevice;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A block with a mains supply on its first pair of terminals and signal sockets on the others, which are a circuit of their own. */
interface TelevisionPart extends ElectricalBlock, PlacedBlock {
    /** What all of them are made for, direct or alternating. */
    double VOLTS = 120;
    int TINT_PICTURE = 0xE8E2D0, TINT_CARRIER = 0xB08CD8;

    double watts();

    SignalDevice.Port[] sockets();

    /** Where terminal {@code terminal} is on the model, pixels. */
    double[] post(int terminal);

    /** Which way it points, on the model. */
    default Direction postDirection(int terminal) {
        return Direction.SOUTH;
    }

    @Override
    default int portCount(BlockState state) {
        return 1 + sockets().length;
    }

    @Override
    default int auxPortStart(BlockState state) {
        return 1;
    }

    @Override
    default Device createDevice(long id, BlockState state) {
        throw new UnsupportedOperationException("it has two devices");
    }

    @Override
    default Device[] createDevices(long id, long auxId, BlockState state) {
        return new Device[] {new SetSupplyDevice(id, VOLTS, watts(), true), new SignalDevice(auxId, sockets())};
    }

    @Override
    default Vec3 terminalAnchor(BlockState state, int terminal) {
        double[] p = post(terminal);
        return placement().pixel(state, p[0], p[1], p[2]);
    }

    @Override
    default Direction terminalDirection(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        Direction d = postDirection(terminal);
        Vec3 v = placement().toBlock(state, new Vec3(d.getStepX(), d.getStepY(), d.getStepZ())).subtract(placement().toBlock(state, Vec3.ZERO));
        return Direction.getNearest(v.x, v.y, v.z);
    }

    @Override
    default double terminalWidth(BlockState state, int terminal) {
        return 2;
    }

    @Override
    default String terminalLabel(BlockState state, int terminal) {
        if (terminal < 2) {
            return terminal == 0 ? "voltaic.terminal.mains_a" : "voltaic.terminal.mains_b";
        }
        String what = switch (sockets()[terminal / 2 - 1]) {
            case PICTURE_OUT -> "picture_out";
            case PICTURE_IN -> "picture_in";
            default -> "aerial";
        };
        return "voltaic.terminal." + what + (terminal % 2 == 0 ? "_a" : "_b");
    }

    @Override
    default int terminalTint(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return terminal < 2 ? TINT_INLINE : tint(sockets()[terminal / 2 - 1], terminal);
    }

    /** The inner conductor's colour full, its screen's darker. */
    static int tint(SignalDevice.Port port, int terminal) {
        int full = port == SignalDevice.Port.PICTURE_IN || port == SignalDevice.Port.PICTURE_OUT ? TINT_PICTURE : TINT_CARRIER;
        return terminal % 2 == 0 ? full : (full >> 1 & 0x7F7F7F) + 0x202020;
    }
}
