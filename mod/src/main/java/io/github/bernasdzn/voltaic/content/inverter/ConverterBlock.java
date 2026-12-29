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
package io.github.bernasdzn.voltaic.content.inverter;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.InverterLink;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Tunable;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A cabinet of transistors between a DC line and an AC one, see {@link InverterLink}: DC on the reader's left (terminals 0
 * and 1), AC on the right. The {@link InverterBlock} makes mains, the {@link MotorDriveBlock} runs motors.
 */
public abstract class ConverterBlock extends Block implements IBE<ConverterBlockEntity>, ElectricalBlock, PlacedBlock, Tunable {
    /** The side with the door. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Lamp> LAMP = EnumProperty.create("lamp", Lamp.class);

    /** The lamp beside the window. */
    public enum Lamp implements StringRepresentable {
        /** No supply. */
        OFF,
        /** Amber: it could, but gives nothing. */
        READY,
        /** Green. */
        ON,
        /** Red: it switched itself off. */
        FAULT;

        public static Lamp of(InverterLink.Status status) {
            return switch (status) {
                case NO_SUPPLY -> OFF;
                case FILLING, AT_REST, MATCHING -> READY;
                case RUNNING, FEEDING_BACK, LIMITING -> ON;
                case OVER_VOLTS, OVERLOADED, HOT, STARVED -> FAULT;
            };
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    protected ConverterBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(LAMP, Lamp.OFF));
    }

    public abstract InverterLink.Duty duty();

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LAMP);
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
        return placement().box(state, 0, 0, 0, 16, 16, 16);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** How much it is loaded: 15 at its rating. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(ConverterBlockEntity::comparator).orElse(0);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        throw new UnsupportedOperationException("an inverter has two devices");
    }

    @Override
    public int auxPortStart(BlockState state) {
        return 1;
    }

    @Override
    public Device[] createDevices(long id, long auxId, BlockState state) {
        InverterLink link = new InverterLink(id, auxId, duty());
        return new Device[] {link.dcSide(), link.acSide()};
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return terminalAnchor(state, 2 * port).add(terminalAnchor(state, 2 * port + (hasTerminal(state, 2 * port + 1) ? 1 : 0))).scale(0.5);
    }

    /** A steel cabinet: its earth terminal is on the side, low down at the back. */
    @Override
    public double frameRating(BlockState state) {
        return InverterLink.MOST_VOLTS;
    }

    @Override
    public Vec3 frameAnchor(BlockState state) {
        return placement().pixel(state, 0, 4, 13);
    }

    @Override
    public Class<ConverterBlockEntity> getBlockEntityClass() {
        return ConverterBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ConverterBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.CONVERTER.get();
    }
}
