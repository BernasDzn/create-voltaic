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
package io.github.bernasdzn.voltaic.content.control;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.telecontrol.OutstationDevice;
import io.github.bernasdzn.voltaic.solver.telecontrol.SenseDevice;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The control room's eye and hand at one machine: a small box with a drive in it, set against a breaker, a dynamo, a battery. It is
 * put on the machine itself, or on the same wall beside it with its arm across. One pair of light wires joins all of them to the
 * {@linkplain ControlCabinetBlock control cabinet} and feeds them too.
 */
public class OutstationBlock extends Block implements IBE<OutstationBlockEntity>, ElectricalBlock, PlacedBlock {
    /** Where its machine is, as one looks at its front. */
    public enum Arm implements StringRepresentable {
        BACK(new Vec3(0, 0, 1)), LEFT(new Vec3(1, 0, 0)), RIGHT(new Vec3(-1, 0, 0)), UP(new Vec3(0, 1, 0)), DOWN(new Vec3(0, -1, 0));

        /** In the model, whose front looks north. */
        final Vec3 way;

        Arm(Vec3 way) {
            this.way = way;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<AttachFace> FACE = Placement.FACE;
    public static final EnumProperty<Arm> ARM = EnumProperty.create("arm", Arm.class);
    /** Its lamp: a control room calls it. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.SURFACE, new double[] {3, 2, 9, 13, 13, 16});

    public OutstationBlock(Properties properties) {
        super(properties);
        registerDefaultState(Placement.SURFACE.defaults(defaultBlockState()).setValue(ARM, Arm.BACK).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE, ARM, LIT, Placement.TURN);
    }

    @Override
    public Placement placement() {
        return Placement.SURFACE;
    }

    // ---- what it stands at ---------------------------------------------------------------

    /** The way in the world that its arm goes. */
    static Direction way(BlockState state, Arm arm) {
        Vec3 o = Placement.SURFACE.toBlock(state, Vec3.ZERO), d = Placement.SURFACE.toBlock(state, arm.way).subtract(o);
        return Direction.getNearest(d.x, d.y, d.z);
    }

    /** The block it reads: of a machine of several, the one that is the machine. */
    static BlockPos target(BlockGetter level, BlockPos pos, BlockState state) {
        return MachineFrameBlock.resolve(level, pos.relative(way(state, state.getValue(ARM))));
    }

    private static BlockState armed(BlockState state, Direction to) {
        for (Arm arm : Arm.values()) {
            if (way(state, arm) == to) {
                return state.setValue(ARM, arm);
            }
        }
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction out = context.getClickedFace();
        BlockPos pos = context.getClickedPos(), against = pos.relative(out.getOpposite());
        BlockState there = context.getLevel().getBlockState(against);
        BlockState state = placement().place(defaultBlockState(), context);
        // beside something that hangs on a wall it hangs on that wall too
        if (there.getBlock() instanceof PlacedBlock placed && placed.placement().isSurface()) {
            BlockState beside = state.setValue(FACE, there.getValue(FACE)).setValue(FACING, there.getValue(FACING));
            BlockState armed = armed(beside, out.getOpposite());
            if (armed.getValue(ARM) != Arm.BACK && way(beside, Arm.BACK) != out) {
                return armed;
            }
        }
        // on a wall with nothing to read behind it: whatever stands next to it
        if (context.getLevel() instanceof ServerLevel level && !Instruments.reads(level, target(level, pos, state))) {
            for (Arm arm : Arm.values()) {
                if (Instruments.reads(level, target(level, pos, state.setValue(ARM, arm)))) {
                    return state.setValue(ARM, arm);
                }
            }
        }
        return state;
    }

    /** Turned in its place it keeps its arm where it was. */
    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction clicked) {
        BlockState turned = placement().wrench(state, clicked);
        return turned == state ? state : armed(turned, way(state, state.getValue(ARM)));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return placement().rotate(state, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState turned = placement().mirror(state, mirror);
        Arm arm = state.getValue(ARM);
        return mirror == Mirror.NONE || arm != Arm.LEFT && arm != Arm.RIGHT ? turned : turned.setValue(ARM, arm == Arm.LEFT ? Arm.RIGHT : Arm.LEFT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    // ---- the circuit -----------------------------------------------------------------------

    @Override
    public Device createDevice(long id, BlockState state) {
        throw new UnsupportedOperationException("an outstation has two devices");
    }

    @Override
    public int auxPortStart(BlockState state) {
        return 1;
    }

    @Override
    public Device[] createDevices(long id, long auxId, BlockState state) {
        return new Device[] {new OutstationDevice(id), new SenseDevice(auxId)};
    }

    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    /** The pair, and the lead for volts. */
    @Override
    public boolean hasTerminal(BlockState state, int terminal) {
        return terminal < 3;
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return switch (terminal) {
            case 0 -> "voltaic.terminal.control_a";
            case 1 -> "voltaic.terminal.control_b";
            case 2 -> "voltaic.terminal.volts_lead";
            default -> null;
        };
    }

    @Override
    public boolean inlineTerminal(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return true; // (no pole: the pair goes either way round, the lead to whichever wire is the other one)
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return terminalAnchor(state, 2 * port);
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return terminal < 2 ? placement().pixel(state, terminal == 0 ? 10.5 : 5.5, 15, 12.5) : placement().pixel(state, 8, 0, 12.5);
    }

    @Override
    public Class<OutstationBlockEntity> getBlockEntityClass() {
        return OutstationBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends OutstationBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.OUTSTATION.get();
    }
}
