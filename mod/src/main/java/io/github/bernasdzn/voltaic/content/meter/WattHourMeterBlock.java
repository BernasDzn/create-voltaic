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

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.WattHourMeterDevice;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A watt-hour meter: wire it between a supply and whatever it feeds, and it counts the energy
 * that goes through, in kilowatt-hours, on five pointer dials. Inside is a Thomson recording
 * wattmeter (see {@link WattHourMeterDevice}): a disc you can watch turn faster the more power is
 * drawn, on AC or DC. It runs backwards when power flows back from the load side.
 *
 * <p>Four posts on the terminal cover: line + and − (the supply) on the left as you face it, load +
 * and − on the right. A comparator next to it gives a short pulse each time a whole kilowatt-hour
 * goes past, for counting with redstone or circuit boards. Using it with an empty hand reads it.
 *
 * <p>A disc meter must hang plumb, so it stays upright: it stands on a floor on two feet, hangs
 * on a wall from its lugs, or from a ceiling on a rod ({@link Placement#UPRIGHT}).
 */
public class WattHourMeterBlock extends Block implements IBE<WattHourMeterBlockEntity>, ElectricalBlock, PlacedBlock {
    public static final DirectionProperty FACING = Placement.HORIZONTAL_FACING;
    public static final EnumProperty<AttachFace> FACE = Placement.FACE;

    /**
     * Terminal posts in model pixels (art/tools/kit): line +, line −,
     * load +, load −. Within each pair + sits at the lower model x, as on every block.
     */
    private static final Vec3[] POSTS = {
        new Vec3(10, 3.5, 5), new Vec3(14, 3.5, 5), new Vec3(2, 3.5, 5), new Vec3(6, 3.5, 5)};

    private static final double[][] CASE = {{1, 2, 8, 15, 15, 16}, {1, 2, 5, 15, 5, 8}};
    private static final Placement.ShapeCache FLOOR_SHAPES = shapes(new double[] {2, 0, 8, 14, 2, 15});
    private static final Placement.ShapeCache WALL_SHAPES = shapes(new double[] {6, 15, 14, 10, 16, 16});
    private static final Placement.ShapeCache CEILING_SHAPES = shapes(new double[] {6, 15, 10, 10, 16, 14});

    private static Placement.ShapeCache shapes(double[] mount) {
        return new Placement.ShapeCache(Placement.UPRIGHT, CASE[0], CASE[1], mount);
    }

    public WattHourMeterBlock(Properties properties) {
        super(properties);
        registerDefaultState(Placement.UPRIGHT.defaults(defaultBlockState()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return Placement.UPRIGHT.place(defaultBlockState(), context);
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
        return switch (state.getValue(FACE)) {
            case FLOOR -> FLOOR_SHAPES.get(state);
            case WALL -> WALL_SHAPES.get(state);
            case CEILING -> CEILING_SHAPES.get(state);
        };
    }

    /** Reading the meter: the register to a tenth of a kilowatt-hour, as off the dials. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide) {
            getBlockEntityOptional(level, pos).ifPresent(be -> player.displayClientMessage(
                Component.translatable("voltaic.watt_hour_meter.reading", WattHourMeterBlockEntity.formatRegister(
                    be.registerKwh())).withStyle(ChatFormatting.GOLD), true));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** The pulse contact: 15 for a moment each time a whole kilowatt-hour goes past. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(WattHourMeterBlockEntity::comparatorLevel).orElse(0);
    }

    @Override
    public Placement placement() {
        return Placement.UPRIGHT;
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new WattHourMeterDevice(id);
    }

    /** Port 0 is the line (supply) side, port 1 the load side. */
    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    @Override
    public double terminalWidth(BlockState state, int terminal) {
        return 2;
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        Vec3 p = POSTS[Math.floorMod(terminal, POSTS.length)];
        return Placement.UPRIGHT.pixel(state, p.x, p.y, p.z);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return Placement.UPRIGHT.pixel(state, port == 0 ? 12 : 4, 3.5, 5);
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return "voltaic.watt_hour_meter.terminal." + switch (terminal) {
            case 0 -> "line_positive";
            case 1 -> "line_negative";
            case 2 -> "load_positive";
            default -> "load_negative";
        };
    }

    @Override
    public Class<WattHourMeterBlockEntity> getBlockEntityClass() {
        return WattHourMeterBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends WattHourMeterBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.WATT_HOUR_METER.get();
    }
}
