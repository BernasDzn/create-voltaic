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
package io.github.bernasdzn.voltaic.content.legacy;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.content.multiblock.MultiblockController;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/**
 * A machine Voltaic no longer has, because Create does its job. It stays registered only so
 * old worlds load: on its first tick it drops what it held and turns into its Create
 * replacement (see {@link LegacyMachineBlockEntity}). It has no item.
 */
public class LegacyMachineBlock extends Block implements IBE<LegacyMachineBlockEntity>, MultiblockController {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    /** What a legacy machine becomes. */
    public enum Kind {
        /** Develop, etch and strip: a basin with a mixer. */
        PROCESS_TANK,
        /** Photoresist lamination: heated compacting under a press. */
        LAMINATOR,
        /** Mask and legend inks: a spout. */
        SCREEN_PRINTER,
        /** Electrorefining: a basin with electrodes on it; its 3 x 2 x 2 frame goes. */
        ELECTROLYTIC_REFINERY
    }

    /** The old refinery's frame, so it can be cleared. */
    private static final List<int[]> REFINERY_FRAMES = new ArrayList<>();

    static {
        for (int x = -1; x <= 1; x++) {
            for (int y = 0; y <= 1; y++) {
                for (int z = 0; z <= 1; z++) {
                    if (x != 0 || y != 0 || z != 0) {
                        REFINERY_FRAMES.add(new int[] {x, y, z});
                    }
                }
            }
        }
    }

    private final Kind kind;

    public LegacyMachineBlock(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    public static Supplier<LegacyMachineBlock> factory(Properties p, Kind kind) {
        return () -> new LegacyMachineBlock(p, kind);
    }

    public Kind kind() {
        return kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public List<int[]> frameOffsets() {
        return kind == Kind.ELECTROLYTIC_REFINERY ? REFINERY_FRAMES : List.of();
    }

    @Override
    public Direction facing(BlockState state) {
        return state.getValue(FACING);
    }

    @Override
    public Class<LegacyMachineBlockEntity> getBlockEntityClass() {
        return LegacyMachineBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends LegacyMachineBlockEntity> getBlockEntityType() {
        return switch (kind) {
            case PROCESS_TANK -> VoltaicBlockEntityTypes.LEGACY_PROCESS_TANK.get();
            case LAMINATOR -> VoltaicBlockEntityTypes.LEGACY_LAMINATOR.get();
            case SCREEN_PRINTER -> VoltaicBlockEntityTypes.LEGACY_SCREEN_PRINTER.get();
            case ELECTROLYTIC_REFINERY -> VoltaicBlockEntityTypes.LEGACY_REFINERY.get();
        };
    }
}
