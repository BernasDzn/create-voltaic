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
package io.github.bernasdzn.voltaic.mixin;

import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.JunctionDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.RodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The game's own lightning rod takes a wire at its foot, to an earth stake: one terminal, a plain
 * junction to the grid. It has no block entity, so its device comes with its first wire and goes
 * with the block.
 */
@Mixin(LightningRodBlock.class)
public abstract class LightningRodMixin implements ElectricalBlock {
    @Override
    public Device createDevice(long id, BlockState state) {
        return new JunctionDevice(id);
    }

    @Override
    public boolean hasTerminal(BlockState state, int terminal) {
        return terminal == 0;
    }

    @Override
    public boolean inlineTerminal(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return false;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        Direction up = state.getValue(RodBlock.FACING);
        double out = -5.0 / 16;
        return new Vec3(0.5 + up.getStepX() * out, 0.5 + up.getStepY() * out, 0.5 + up.getStepZ() * out);
    }

    @Override
    public Direction terminalDirection(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return null;
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return "voltaic.terminal.rod";
    }

    @Override
    public int terminalTint(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return TINT_EARTH;
    }

    @Inject(method = "onRemove", at = @At("HEAD"))
    private void voltaic$takeWiresOff(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston,
                                      CallbackInfo ci) {
        if (level instanceof ServerLevel server && !state.is(newState.getBlock())) {
            LevelGrid grid = LevelGrid.get(server);
            if (grid.device(pos) != null) {
                for (CableLink c : grid.removeDevice(pos)) {
                    grid.dropCable(c, pos);
                }
            }
        }
    }
}
