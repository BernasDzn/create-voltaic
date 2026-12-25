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
package io.github.bernasdzn.voltaic.content.dynamo;

import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.multiblock.MultiblockController;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.Tunable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import io.github.bernasdzn.voltaic.util.Facing;
import java.util.ArrayList;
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
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A 1910s power-station dynamo: 3 wide, 3 tall and 2 deep, driven through a shaft into
 * the middle of its front face. It makes 30 kW at 240 V, enough for a factory, from one
 * steam engine or large windmill.
 */
public class StationDynamoBlock extends HorizontalKineticBlock
    implements IBE<DynamoBlockEntity>, ElectricalBlock, MultiblockController, Tunable {
    public static final double RATED_VOLTAGE = 240;
    public static final double RATED_RPM = 128;
    public static final double RATED_CURRENT = 125;
    /** Big machines are efficient: 3% armature loss at full load. */
    public static final double COPPER_LOSS = 0.03;
    /** Shunt field: 2% of the output, with a slow 1.5 s winding. */
    public static final WoundDcMachineDevice.Rating RATING = new WoundDcMachineDevice.Rating(
        RATED_VOLTAGE, RATED_RPM, RATED_CURRENT, COPPER_LOSS, 0.02, 1.5, true);

    private static final List<int[]> FRAMES = new ArrayList<>();

    static {
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = 0; z <= 1; z++) {
                    if (x != 0 || y != 0 || z != 0) {
                        FRAMES.add(new int[] {x, y, z});
                    }
                }
            }
        }
    }

    public StationDynamoBlock(Properties properties) {
        super(properties);
    }

    @Override
    public List<int[]> frameOffsets() {
        return FRAMES;
    }

    @Override
    public Direction facing(BlockState state) {
        return state.getValue(HORIZONTAL_FACING);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // the shaft side faces the player; the machine fills the 3 x 3 x 2 space around and behind
        Direction facing = context.getHorizontalDirection().getOpposite();
        if (!hasRoom(context.getLevel(), context.getClickedPos(), facing)) {
            return null;
        }
        return defaultBlockState().setValue(HORIZONTAL_FACING, facing);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
                            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            placeFrames(level, pos, state.getValue(HORIZONTAL_FACING), VoltaicBlocks.MACHINE_FRAME.get());
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            removeFrames(level, pos, state.getValue(HORIZONTAL_FACING));
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(HORIZONTAL_FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face == state.getValue(HORIZONTAL_FACING);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new WoundDcMachineDevice(id, RATING);
    }

    @Override
    public double terminalWidth(BlockState state, int terminal) {
        return terminal < 2 ? 3 : 2;
    }

    /** The + and - bushings on the terminal board, and the field posts F+ and F- behind them. */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        Direction facing = state.getValue(HORIZONTAL_FACING);
        if (terminal >= 2) {
            return Facing.pixel(terminal == 2 ? 5 : 11, 31, 19, facing);
        }
        return terminal == 0 ? Facing.pixel(4.5, 32, 14.5, facing) : Facing.pixel(11.5, 32, 14.5, facing);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        // the terminal board on top of the yoke
        return port == 1 ? Facing.pixel(8, 31, 19, state.getValue(HORIZONTAL_FACING))
            : Facing.pixel(8, 32, 14.5, state.getValue(HORIZONTAL_FACING));
    }

    /** The shunt field rheostat, while the field terminals are free. */
    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        return getBlockEntityOptional(level, pos).filter(DynamoBlockEntity::shuntLinked)
            .map(be -> FieldTerminals.dial(true, RATED_VOLTAGE, be.rheostat())).orElse(null);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        FieldTerminals.setRheostat(level, pos, step);
    }

    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return FieldTerminals.label(terminal);
    }

    /** A metal frame round its windings: its earth terminal is on the left side of the bedplate, towards the back. */
    @Override
    public double frameRating(BlockState state) {
        return RATED_VOLTAGE;
    }

    @Override
    public Vec3 frameAnchor(BlockState state) {
        return Facing.pixel(-15.5, -15, 24, state.getValue(HORIZONTAL_FACING));
    }

    @Override
    public Class<DynamoBlockEntity> getBlockEntityClass() {
        return DynamoBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends DynamoBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.STATION_DYNAMO.get();
    }

    /** The wrench turns the whole machine a quarter, if it has room; sneak-wrench picks it up. */
    @Override
    public net.minecraft.world.InteractionResult onWrenched(BlockState state,
                                                           net.minecraft.world.item.context.UseOnContext context) {
        return wrenchTurn(state, context);
    }
}
