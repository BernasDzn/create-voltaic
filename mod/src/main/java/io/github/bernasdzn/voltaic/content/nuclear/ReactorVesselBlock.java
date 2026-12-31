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

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.multiblock.MultiblockController;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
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
import org.jetbrains.annotations.Nullable;

/**
 * A pressure vessel, three blocks across and five high, with room for 45 fuel assemblies. Water goes in at the nozzles low on its sides
 * and out of the ones high up; on its lid stand up to five rod drives. The controller is in the middle of the second layer.
 */
public class ReactorVesselBlock extends Block implements IBE<ReactorVesselBlockEntity>, MultiblockController, IWrenchable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** The layer of the lid, over the controller. */
    static final int LID = 3;
    private static final List<int[]> FRAMES = new ArrayList<>();

    static {
        for (int y = -1; y <= LID; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (x != 0 || y != 0 || z != 0) {
                        FRAMES.add(new int[] {x, y, z});
                    }
                }
            }
        }
    }

    public ReactorVesselBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** Where the nozzle on a side is; {@code side} as {@link Direction#get2DDataValue}. */
    static BlockPos port(BlockPos vessel, boolean outlet, int side) {
        return vessel.relative(Direction.from2DDataValue(side)).above(outlet ? ReactorShellBlock.OUT : ReactorShellBlock.IN);
    }

    /** Where the drive of a bank of rods stands: 0 in the middle, then east, south, west and north. */
    public static BlockPos drive(BlockPos vessel, int bank) {
        BlockPos up = vessel.above(LID + 1);
        return switch (bank) {
            case 1 -> up.east();
            case 2 -> up.south();
            case 3 -> up.west();
            case 4 -> up.north();
            default -> up;
        };
    }

    @Override
    public List<int[]> frameOffsets() {
        return FRAMES;
    }

    @Override
    public BlockState frame(Direction facing, int[] o) {
        return VoltaicBlocks.REACTOR_SHELL.get().stateFor(facing, o[0], o[1], o[2]);
    }

    @Override
    public Direction facing(BlockState state) {
        return state.getValue(FACING);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        return hasRoom(context.getLevel(), context.getClickedPos(), facing) ? defaultBlockState().setValue(FACING, facing) : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            placeFrames(level, pos, state.getValue(FACING), VoltaicBlocks.MACHINE_FRAME.get());
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide) {
            removeFrames(level, pos, state.getValue(FACING));
        }
        IBE.onRemove(state, level, pos, next);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /** A fuel assembly goes into the best free place; the core's window does it place by place. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                              BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (stack.getItem() instanceof FuelAssemblyItem) {
            if (level.getBlockEntity(pos) instanceof ReactorVesselBlockEntity be && !level.isClientSide) {
                Component why = be.why();
                if (why != null) {
                    player.displayClientMessage(why.copy().withStyle(ChatFormatting.RED), true);
                } else if (be.insert(stack, false)) {
                    stack.shrink(player.isCreative() ? 0 : 1);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide && net.neoforged.fml.loading.FMLEnvironment.dist.isClient() && level.getBlockEntity(pos) instanceof ReactorVesselBlockEntity be) {
            io.github.bernasdzn.voltaic.client.nuclear.ReactorScreen.open(be);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return wrenchTurn(state, context);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        if (context.getLevel().getBlockEntity(context.getClickedPos()) instanceof ReactorVesselBlockEntity be && be.why() != null) {
            if (context.getPlayer() != null && !context.getLevel().isClientSide) {
                context.getPlayer().displayClientMessage(be.why().copy().withStyle(ChatFormatting.RED), true);
            }
            return InteractionResult.FAIL;
        }
        return IWrenchable.super.onSneakWrenched(state, context);
    }

    @Override
    public Class<ReactorVesselBlockEntity> getBlockEntityClass() {
        return ReactorVesselBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ReactorVesselBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.REACTOR_VESSEL.get();
    }
}
