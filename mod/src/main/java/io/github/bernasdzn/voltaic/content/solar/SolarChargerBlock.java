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
package io.github.bernasdzn.voltaic.content.solar;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.content.inverter.ConverterBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarChargerLink;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Takes from solar panels the most they can give and charges a battery with it, see {@link SolarChargerLink}: the panels on the
 * reader's left (terminals 0 and 1), the battery on the right. Its knob is the voltage it stops at. A redstone signal
 * switches it off.
 */
public class SolarChargerBlock extends Block implements IBE<SolarChargerBlockEntity>, ElectricalBlock, PlacedBlock, Tunable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<ConverterBlock.Lamp> LAMP = ConverterBlock.LAMP;
    /** Volts for a battery that is called 120 V, which it stops charging at. */
    private static final int LEAST_CHARGE = 126, CHARGE_STEP = 2, CHARGE_LAST = 12;

    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.HORIZONTAL, new double[] {0, 0, 4, 16, 13, 16});

    public SolarChargerBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(LAMP, ConverterBlock.Lamp.OFF));
    }

    public static ConverterBlock.Lamp lamp(SolarChargerLink.Status status) {
        return switch (status) {
            case DARK -> ConverterBlock.Lamp.OFF;
            case OFF, FULL -> ConverterBlock.Lamp.READY;
            case SEARCHING, CHARGING, LIMITING -> ConverterBlock.Lamp.ON;
            case OVER_VOLTS -> ConverterBlock.Lamp.FAULT;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LAMP);
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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

    /** What the battery gets: 15 is the most amps it can give. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(SolarChargerBlockEntity::comparator).orElse(0);
    }

    // ---- the circuit ----------------------------------------------------------------

    @Override
    public Device createDevice(long id, BlockState state) {
        throw new UnsupportedOperationException("a solar charger has two devices");
    }

    @Override
    public int auxPortStart(BlockState state) {
        return 1;
    }

    @Override
    public Device[] createDevices(long id, long auxId, BlockState state) {
        SolarChargerLink link = new SolarChargerLink(id, auxId);
        return new Device[] {link.panelSide(), link.batterySide()};
    }

    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return switch (terminal) {
            case 0 -> "voltaic.terminal.in.panel_pos";
            case 1 -> "voltaic.terminal.in.panel_neg";
            case 2 -> "voltaic.terminal.out.battery_pos";
            case 3 -> "voltaic.terminal.out.battery_neg";
            default -> null;
        };
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return terminalAnchor(state, 2 * port).add(terminalAnchor(state, 2 * port + 1)).scale(0.5);
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return placement().pixel(state, terminal < 2 ? 13 : 3, 16, terminal % 2 == 0 ? 7 : 12);
    }

    @Override
    public double frameRating(BlockState state) {
        return SolarChargerLink.MOST_VOLTS;
    }

    @Override
    public Vec3 frameAnchor(BlockState state) {
        return placement().pixel(state, 0, 4, 13);
    }

    // ---- by hand --------------------------------------------------------------------

    @Override
    @Nullable
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        SolarChargerBlockEntity be = getBlockEntity(level, pos);
        return be == null ? null : Dial.live(Tunable.title("solar_charger"), CHARGE_LAST,
            (int) Math.round((be.charge() - LEAST_CHARGE) / CHARGE_STEP), i -> Component.literal(LEAST_CHARGE + i * CHARGE_STEP + " V"));
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        withBlockEntityDo(level, pos, be -> be.setCharge(LEAST_CHARGE + step * CHARGE_STEP));
    }

    @Override
    public Class<SolarChargerBlockEntity> getBlockEntityClass() {
        return SolarChargerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends SolarChargerBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.SOLAR_CHARGER.get();
    }
}
