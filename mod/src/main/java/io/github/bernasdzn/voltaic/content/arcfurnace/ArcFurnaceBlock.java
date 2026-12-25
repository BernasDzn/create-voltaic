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
package io.github.bernasdzn.voltaic.content.arcfurnace;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.multiblock.MultiblockController;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.ArcFurnaceDevice;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Electric arc furnace: a 3 x 2 x 2 tilting shell with three graphite electrodes, fed
 * straight from the AC grid at 2400 V. It smelts anything a blast furnace can, about two
 * items a second with no fuel, and it recycles iron and gold gear back into most of the
 * metal it was made from. It is a hard load on the grid: 30 kW at a power factor of about
 * 0.75, and the arc flickers, so lamps on the same line dip and flutter with it.
 */
public class ArcFurnaceBlock extends Block implements IBE<ArcFurnaceBlockEntity>, ElectricalBlock, MultiblockController,
    com.simibubi.create.content.equipment.wrench.IWrenchable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public static final double RATED_VOLTAGE = 2400;
    public static final double RATED_VA = 40_000;
    public static final double RATED_HZ = 50;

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

    public ArcFurnaceBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(LIT, false));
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
        builder.add(FACING, LIT);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // the tapping spout faces the player; the shell and masts extend away and to both sides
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
            getBlockEntityOptional(level, pos).ifPresent(ArcFurnaceBlockEntity::dropContents);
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
        if (ArcFurnaceRecipes.find(level, stack) == null) {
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
        return new ArcFurnaceDevice(id, RATED_VOLTAGE, RATED_VA, RATED_HZ);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        // the terminal box at the foot of the masts, between its two posts
        return Facing.pixel(30, 11.25, 17, state.getValue(FACING));
    }

    /** The + and - posts at either end of the terminal box lid (art/tools/create_style/gen_iron.py). */
    @Override
    public net.minecraft.core.Direction terminalDirection(net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos, BlockState state, int terminal) {
        return !isFrameTerminal(state, terminal) ? net.minecraft.core.Direction.UP : ElectricalBlock.super.terminalDirection(level, pos, state, terminal);
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return Facing.pixel(30, 11.25, terminal % 2 == 0 ? 10.25 : 23.75, state.getValue(FACING));
    }

    /** A metal frame round its windings: its earth terminal is on the left side of the base, towards the front. */
    @Override
    public double frameRating(BlockState state) {
        return RATED_VOLTAGE;
    }

    @Override
    public Vec3 frameAnchor(BlockState state) {
        return Facing.pixel(-16, 0.75, 8, state.getValue(FACING));
    }

    @Override
    public Class<ArcFurnaceBlockEntity> getBlockEntityClass() {
        return ArcFurnaceBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ArcFurnaceBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.ARC_FURNACE.get();
    }

    /** The wrench turns the whole machine a quarter, if it has room; sneak-wrench picks it up. */
    @Override
    public net.minecraft.world.InteractionResult onWrenched(BlockState state,
                                                           net.minecraft.world.item.context.UseOnContext context) {
        return wrenchTurn(state, context);
    }
}
