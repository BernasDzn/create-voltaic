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

import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.grid.BusBlock;
import io.github.bernasdzn.voltaic.grid.BusFitting;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.jetbrains.annotations.Nullable;

/** A computer's store: a drum with a magnetic skin, which a shaft through its sides turns under its heads. The bus comes to its back, top and bottom. */
public class MagneticDrumBlock extends HorizontalKineticBlock implements PlacedBlock, IBE<MagneticDrumBlockEntity>, BusBlock {
    private static final BusFitting KIND = new BusFitting.Drum();

    public MagneticDrumBlock(Properties properties) {
        super(properties);
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return placement().place(defaultBlockState(), context);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(HORIZONTAL_FACING).getClockWise().getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == getRotationAxis(state);
    }

    // ---- on the bus -----------------------------------------------------------------

    @Override
    public boolean busAt(BlockState state, Direction side) {
        return side.getAxis().isVertical() || side == state.getValue(HORIZONTAL_FACING).getOpposite();
    }

    @Override
    public Fitted fitted(Level level, BlockPos pos, BlockState state) {
        return new Fitted(pos.immutable(), KIND);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        super.onPlace(state, level, pos, before, moved);
        BusBlock.changed(level, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        super.onRemove(state, level, pos, now, moved);
        BusBlock.changed(level, pos);
    }

    // ---- what is on it stays on it --------------------------------------------------

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof MagneticDrumBlockEntity drum && !drum.isBlank()) {
            drops.stream().filter(s -> s.is(asItem())).findFirst().ifPresent(s ->
                s.set(VoltaicDataComponents.DRUM_RECORDING.get(), DrumRecording.keep(params.getLevel().getServer(), drum.skin(), drum.files().size())));
        }
        return drops;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        DrumRecording recording = stack.get(VoltaicDataComponents.DRUM_RECORDING.get());
        if (recording != null && level.getServer() != null) {
            withBlockEntityDo(level, pos, be -> be.load(recording.skin(level.getServer())));
        }
    }

    @Override
    public Class<MagneticDrumBlockEntity> getBlockEntityClass() {
        return MagneticDrumBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends MagneticDrumBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.MAGNETIC_DRUM.get();
    }
}
