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

import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.MeterDevice;
import io.github.bernasdzn.voltaic.util.Mount;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import io.github.bernasdzn.voltaic.util.Units;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import java.util.EnumMap;
import java.util.Map;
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
public class MeterBlock extends Block implements IBE<MeterBlockEntity>, ElectricalBlock, PlacedBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Wall (the default, so older saves keep their meters), floor or ceiling. */
    public static final EnumProperty<AttachFace> FACE = BlockStateProperties.ATTACH_FACE;

    private static final Map<AttachFace, Map<Direction, VoxelShape>> SHAPES = new EnumMap<>(AttachFace.class);

    static {
        for (AttachFace f : AttachFace.values()) {
            Map<Direction, VoxelShape> m = new EnumMap<>(Direction.class);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                m.put(d, Mount.box(0.5, 0.5, 11.5, 15.5, 14, 16, f, d));
            }
            SHAPES.put(f, m);
        }
    }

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

    /** Using the meter with an empty hand turns its range switch (a wire spool strings a cable instead). */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (rangeCount() < 2) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            getBlockEntityOptional(level, pos).ifPresent(be -> {
                int range = be.cycleRange();
                level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4f, 1.4f);
                player.displayClientMessage(Component.translatable("voltaic.meter.range",
                    Units.si(scaleMax(range), unit())).withStyle(ChatFormatting.GOLD), true);
            });
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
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
        builder.add(FACING, FACE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // hang on the clicked wall, dial facing out; on a floor, dial up and the scale reading
        // the right way for the player; on a ceiling, dial down, likewise
        Direction face = context.getClickedFace();
        Direction look = context.getHorizontalDirection();
        return switch (face) {
            case UP -> defaultBlockState().setValue(FACE, AttachFace.FLOOR).setValue(FACING, look.getOpposite());
            case DOWN -> defaultBlockState().setValue(FACE, AttachFace.CEILING).setValue(FACING, look);
            default -> defaultBlockState().setValue(FACE, AttachFace.WALL).setValue(FACING, face);
        };
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACE)).get(state.getValue(FACING));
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
        if (kind == MeterDevice.Kind.VOLTMETER) {
            return Mount.pixel(postX(terminal == 0), 8, 15, state.getValue(FACE), state.getValue(FACING));
        }
        return Mount.pixel(terminal == 0 ? 5.25 : 10.75, 1, 14.5, state.getValue(FACE), state.getValue(FACING));
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        // binding posts leave the case sideways (art/tools/create_style); the frequency meter
        // keeps its older case with the posts underneath
        Direction facing = state.getValue(FACING);
        AttachFace face = state.getValue(FACE);
        if (kind != MeterDevice.Kind.AMMETER) {
            return kind == MeterDevice.Kind.VOLTMETER ? Mount.pixel(8, 8, 15, face, facing) : Mount.pixel(8, 1, 14.5, face, facing);
        }
        return Mount.pixel(postX(port == 0), 8, 15, face, facing);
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
