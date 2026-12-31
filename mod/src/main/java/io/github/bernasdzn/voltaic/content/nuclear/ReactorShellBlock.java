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
package io.github.bernasdzn.voltaic.content.nuclear;

import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The steel of a reactor vessel round its middle. Eight of its blocks have a nozzle for a pipe: one in the middle of each side low
 * down, where the water comes in, and one high up, where it goes out. The one under the lid also draws the upper half of the vessel,
 * which is too tall for one model.
 */
public class ReactorShellBlock extends MachineFrameBlock implements EntityBlock {
    static final int IN = -1, OUT = 2;

    public ReactorShellBlock(Properties properties) {
        super(properties);
    }

    private static int x(BlockState s) {
        return s.getValue(OX) - 1;
    }

    private static int y(BlockState s) {
        return s.getValue(OY) - 1;
    }

    private static int z(BlockState s) {
        return s.getValue(OZ) == 2 ? -1 : s.getValue(OZ);
    }

    /** The side of the world a nozzle looks to, or null for plain steel. */
    @Nullable
    static Direction nozzle(BlockState s) {
        int x = x(s), y = y(s), z = z(s);
        if (y != IN && y != OUT || Math.abs(x) + Math.abs(z) != 1) {
            return null;
        }
        Direction f = s.getValue(FACING);
        return z == -1 ? f : z == 1 ? f.getOpposite() : x == 1 ? f.getClockWise() : f.getCounterClockWise();
    }

    static boolean isOutlet(BlockState s) {
        return y(s) == OUT;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return x(state) == 0 && z(state) == 0 && y(state) == OUT ? RenderShape.MODEL : RenderShape.INVISIBLE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return nozzle(state) == null ? null : new ReactorPortBlockEntity(VoltaicBlockEntityTypes.REACTOR_PORT.get(), pos, state);
    }
}
