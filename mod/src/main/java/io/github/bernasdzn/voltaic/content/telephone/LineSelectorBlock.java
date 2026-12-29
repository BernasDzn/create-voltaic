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
package io.github.bernasdzn.voltaic.content.telephone;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.Exchanges;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.telephone.LineSelectorDevice;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.Tunable;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One telephone line's switch (see {@link LineSelectorDevice}). Those that stand side by side or one above the other and
 * face the same way are one exchange: their battery's bars and their banks of contacts run through all of them. Hold and
 * drag on one to give its line another number.
 */
public class LineSelectorBlock extends Block implements IBE<LineSelectorBlockEntity>, ElectricalBlock, PlacedBlock, Tunable {
    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.HORIZONTAL, new double[] {0, 0, 2, 16, 16, 14});

    public LineSelectorBlock(Properties properties) {
        super(properties);
        registerDefaultState(placement().defaults(defaultBlockState()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(Placement.HORIZONTAL_FACING);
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
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return placement().rotate(state, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return placement().mirror(state, mirror);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    // ---- its number -----------------------------------------------------------------

    /** A line's number as one dials it: always two figures. */
    public static String figures(int number) {
        return String.format(Locale.ROOT, "%02d", number);
    }

    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        return getBlockEntityOptional(level, pos).map(be -> Dial.onRelease(Tunable.title("line_selector"), 99, be.number(),
            i -> Component.literal(figures(i)))).orElse(null);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        Exchanges.setNumber(level, pos, step);
    }

    // ---- terminals: the line's two wires (0 and 1), and the battery's + and - (2 and 3) ---------

    @Override
    public Device createDevice(long id, BlockState state) {
        return new LineSelectorDevice(id, 11);
    }

    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return placement().pixel(state, terminal % 2 == 0 ? 11 : 5, terminal < 2 ? 11 : 5, 16);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return placement().pixel(state, 8, port == 0 ? 11 : 5, 16);
    }

    @Override
    public Direction terminalDirection(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return state.getValue(Placement.HORIZONTAL_FACING).getOpposite();
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return switch (terminal) {
            case 0 -> "voltaic.terminal.line_a";
            case 1 -> "voltaic.terminal.line_b";
            case 2 -> "voltaic.terminal.battery_plus";
            default -> "voltaic.terminal.battery_minus";
        };
    }

    @Override
    public int terminalTint(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return terminal < 2 ? TINT_INLINE : terminal == 2 ? TINT_POSITIVE : TINT_NEGATIVE;
    }

    @Override
    public Class<LineSelectorBlockEntity> getBlockEntityClass() {
        return LineSelectorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends LineSelectorBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.LINE_SELECTOR.get();
    }
}
