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
package io.github.bernasdzn.voltaic.content.refinery;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.multiblock.MultiblockController;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.util.Facing;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Electrolytic refinery: a 3 x 2 x 2 lead-lined tank of electrolyte. Crushed ore goes in
 * (by hand, funnel or chute) and is refined onto the cathodes into ingots and nuggets,
 * one ore per {@link RefineryBlockEntity#JOULES_PER_ORE} of electricity.
 */
public class RefineryBlock extends Block implements IBE<RefineryBlockEntity>, ElectricalBlock, MultiblockController {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    /** Drawn while refining, at the rated 120 V. */
    public static final double RATED_WATTS = 5000;
    public static final double RATED_VOLTAGE = 120;
    /** Leakage through the electrolyte while idle. */
    public static final double IDLE_RESISTANCE = 1e4;

    private static final List<int[]> FRAMES = new ArrayList<>();

    static {
        for (int x = -1; x <= 1; x++) {
            for (int y = 0; y <= 1; y++) {
                for (int z = 0; z <= 1; z++) {
                    if (x != 0 || y != 0 || z != 0) {
                        FRAMES.add(new int[] {x, y, z});
                    }
                }
            }
        }
    }

    public RefineryBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    public static double workingResistance() {
        return RATED_VOLTAGE * RATED_VOLTAGE / RATED_WATTS;
    }

    @Override
    public List<int[]> frameOffsets() {
        return FRAMES;
    }

    @Override
    public Direction facing(BlockState state) {
        return state.getValue(FACING);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // the front (terminal post) faces the player; the tank extends away and to both sides
        Direction facing = context.getHorizontalDirection().getOpposite();
        if (!hasRoom(context.getLevel(), context.getClickedPos(), facing)) {
            return null;
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
                            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            placeFrames(level, pos, state.getValue(FACING), VoltaicBlocks.MACHINE_FRAME.get());
        }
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
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            getBlockEntityOptional(level, pos).ifPresent(RefineryBlockEntity::dropContents);
            removeFrames(level, pos, state.getValue(FACING));
        }
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (RefineryRecipes.find(stack) == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            getBlockEntityOptional(level, pos).ifPresent(be -> be.insertFromPlayer(player, hand));
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide) {
            getBlockEntityOptional(level, pos).ifPresent(be -> be.giveOutputs(player));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new ResistorDevice(id, IDLE_RESISTANCE, false, Device.Domain.DC);
    }

    /** The + and - porcelain terminal posts on the front of the tank. */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        Direction facing = state.getValue(FACING);
        return terminal == 0 ? Facing.pixel(5, 27.25, 1.5, facing) : Facing.pixel(11, 27.25, 1.5, facing);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        // between the porcelain terminal posts on the front of the tank
        return Facing.pixel(8, 26.75, 1.5, state.getValue(FACING)); // between the brass terminal posts
    }

    @Override
    public Class<RefineryBlockEntity> getBlockEntityClass() {
        return RefineryBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends RefineryBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.REFINERY.get();
    }
}
