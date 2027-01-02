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
package io.github.bernasdzn.voltaic.content.meter;

import io.github.bernasdzn.voltaic.guide.Numbers;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.MeterDevice;
import io.github.bernasdzn.voltaic.util.Tunable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A moving-coil panel meter on a wall, a floor or a ceiling. The ammeter goes in series with the positive line
 * (its two studs are line and load); the voltmeter reads across one cable. Both give a
 * comparator signal proportional to the needle's deflection.
 */
public class MeterBlock extends Block implements IBE<MeterBlockEntity>, ElectricalBlock, PlacedBlock,
    Tunable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Wall (the default, so older saves keep their meters), floor or ceiling. */
    public static final EnumProperty<AttachFace> FACE = BlockStateProperties.ATTACH_FACE;

    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.SURFACE, new double[] {0.5, 0.5, 11.5, 15.5, 14, 16});

    private final MeterDevice.Kind kind;

    public MeterBlock(Properties properties, MeterDevice.Kind kind) {
        super(properties);
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.WALL));
    }

    public MeterDevice.Kind kind() {
        return kind;
    }

    /** Reading at the left stop: 0, except the frequency meter's 45 Hz. */
    public double scaleMin() {
        return kind == MeterDevice.Kind.FREQUENCY ? 45 : 0;
    }

    /**
     * Full-scale readings the range switch steps through: 150 V for DC machines, 300 V
     * for the 240 V AC grid and 3000 V for the 2400 V lines; 30, 150 or 300 A.
     */
    private double[] ranges() {
        return switch (kind) {
            case AMMETER -> new double[] {30, 150, 300};
            case VOLTMETER -> new double[] {150, 300, 3000};
            case FREQUENCY -> new double[] {55};
        };
    }

    public int rangeCount() {
        return ranges().length;
    }

    /** Reading at full-scale deflection on range {@code range}. */
    public double scaleMax(int range) {
        double[] r = ranges();
        return r[Math.floorMod(range, r.length)];
    }

    /** The range switch. */
    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        return rangeCount() < 2 ? null : getBlockEntityOptional(level, pos).map(be -> Dial.onRelease(
            Tunable.title("meter"), rangeCount() - 1, Math.floorMod(be.range(), rangeCount()),
            i -> Component.literal(Numbers.of(scaleMax(i), unit())))).orElse(null);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        getBlockEntityOptional(level, pos).ifPresent(be -> be.setRange(step));
    }

    public String unit() {
        return switch (kind) {
            case AMMETER -> "A";
            case VOLTMETER -> "V";
            case FREQUENCY -> "Hz";
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE, Placement.TURN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // hang on the clicked wall, dial facing out; on a floor or a ceiling the scale reads the right way for the player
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

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(MeterBlockEntity::comparatorLevel).orElse(0);
    }

    @Override
    public Placement placement() {
        return Placement.SURFACE;
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new MeterDevice(id, kind, kind == MeterDevice.Kind.AMMETER);
    }


    @Override
    public int portCount(BlockState state) {
        return kind == MeterDevice.Kind.AMMETER ? 2 : 1;
    }

    /** The ammeter sits in one conductor: line and load terminals only. */
    @Override
    public boolean hasTerminal(BlockState state, int terminal) {
        return kind != MeterDevice.Kind.AMMETER || terminal % 2 == 0;
    }

    /** Voltmeter and frequency meter: + and - on the two binding posts either side of the case. */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        if (kind == MeterDevice.Kind.AMMETER) {
            return portAnchor(state, terminal / 2);
        }
        return placement().pixel(state, postX(terminal == 0), 8, 14.5);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        // binding posts leave the case sideways (art/tools/kit)
        if (kind != MeterDevice.Kind.AMMETER) {
            return placement().pixel(state, 8, 8, 14.5);
        }
        return placement().pixel(state, postX(port == 0), 8, 14.5);
    }

    private double postX(boolean plus) {
        return plus ? 0 : 16;
    }

    @Override
    public Class<MeterBlockEntity> getBlockEntityClass() {
        return MeterBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends MeterBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.METER.get();
    }
}
