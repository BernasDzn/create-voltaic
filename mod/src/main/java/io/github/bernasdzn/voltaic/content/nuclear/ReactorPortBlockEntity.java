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

import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/** A nozzle of a reactor: pipes put water in at the low ones and draw it from the high ones. */
public class ReactorPortBlockEntity extends BlockEntity {
    private final IFluidHandler handler = new Nozzle();

    public ReactorPortBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Nullable
    public IFluidHandler handler(@Nullable Direction side) {
        return side == null || side == ReactorShellBlock.nozzle(getBlockState()) ? handler : null;
    }

    @Nullable
    private ReactorVesselBlockEntity vessel() {
        return level != null && level.getBlockEntity(MachineFrameBlock.controllerOf(worldPosition, getBlockState())) instanceof ReactorVesselBlockEntity be
            ? be : null;
    }

    private class Nozzle implements IFluidHandler {
        private int side() {
            Direction d = ReactorShellBlock.nozzle(getBlockState());
            return d == null ? 0 : d.get2DDataValue();
        }

        private boolean out() {
            return ReactorShellBlock.isOutlet(getBlockState());
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            ReactorVesselBlockEntity be = vessel();
            int kg = be == null ? 0 : out() ? be.offers() : (int) be.vessel().water();
            return kg <= 0 ? FluidStack.EMPTY : new FluidStack(Fluids.WATER, kg);
        }

        @Override
        public int getTankCapacity(int tank) {
            return 32_000;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return stack.is(FluidTags.WATER);
        }

        @Override
        public int fill(FluidStack stack, FluidAction action) {
            ReactorVesselBlockEntity be = vessel();
            return be == null || out() || !isFluidValid(0, stack) ? 0 : be.pour(side(), stack.getAmount(), action.execute());
        }

        @Override
        public FluidStack drain(FluidStack stack, FluidAction action) {
            return isFluidValid(0, stack) ? drain(stack.getAmount(), action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int most, FluidAction action) {
            ReactorVesselBlockEntity be = vessel();
            int kg = be == null || !out() ? 0 : be.draw(side(), most, action.execute());
            return kg <= 0 ? FluidStack.EMPTY : new FluidStack(Fluids.WATER, kg);
        }
    }
}
