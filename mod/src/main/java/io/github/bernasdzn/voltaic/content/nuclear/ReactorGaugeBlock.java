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

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.SlideWireDevice;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.Tunable;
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
 * A gauge on the wall of a reactor. Its needle moves the contact of a slide wire: with a voltage over the ends, the contact has as
 * much of it as the needle shows of the scale, for a meter in another room, a relay or a circuit board. A comparator reads it too.
 */
public class ReactorGaugeBlock extends Block implements PlacedBlock, IBE<ReactorGaugeBlockEntity>, ElectricalBlock, Tunable {
    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.SURFACE, new double[] {2, 1, 11, 14, 15, 16});

    public ReactorGaugeBlock(Properties properties) {
        super(properties);
        registerDefaultState(Placement.SURFACE.defaults(defaultBlockState()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(Placement.HORIZONTAL_FACING, Placement.FACE);
    }

    @Override
    public Placement placement() {
        return Placement.SURFACE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return Placement.SURFACE.place(defaultBlockState(), context);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return Placement.SURFACE.rotate(state, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(Placement.SURFACE.facing(state)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        IBE.onRemove(state, level, pos, next);
    }

    /** The side it hangs from. */
    static Direction behind(BlockState state) {
        return switch (Placement.SURFACE.face(state)) {
            case FLOOR -> Direction.DOWN;
            case CEILING -> Direction.UP;
            case WALL -> Placement.SURFACE.facing(state).getOpposite();
        };
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new SlideWireDevice(id);
    }

    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    @Override
    public boolean hasTerminal(BlockState state, int terminal) {
        return terminal != 3;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return terminalAnchor(state, 2 * port);
    }

    /** Under the dial: the low end at the reader's left, the contact in the middle (art/tools/kit/reactor.py). */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return Placement.SURFACE.pixel(state, 12 - 4 * Math.min(2, terminal), 2.5, 10.5);
    }

    @Override
    public double terminalWidth(BlockState state, int terminal) {
        return 2;
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return "voltaic.terminal.gauge." + new String[] {"low", "contact", "high"}[Math.min(2, terminal)];
    }

    @Override
    public int terminalTint(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return terminal == 0 ? TINT_NEGATIVE : terminal == 2 ? TINT_POSITIVE : ElectricalBlock.super.terminalTint(level, pos, state, 3);
    }

    /** What it shows. */
    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        Reading[] all = Reading.values();
        return getBlockEntityOptional(level, pos).map(be -> Dial.onRelease(Tunable.title("reactor_gauge"), all.length - 1, be.reading().ordinal(),
            i -> Component.translatable(all[i].key()))).orElse(null);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        withBlockEntityDo(level, pos, be -> be.setReading(Reading.values()[Math.floorMod(step, Reading.values().length)]));
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(ReactorGaugeBlockEntity::analog).orElse(0);
    }

    @Override
    public Class<ReactorGaugeBlockEntity> getBlockEntityClass() {
        return ReactorGaugeBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ReactorGaugeBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.REACTOR_GAUGE.get();
    }
}
