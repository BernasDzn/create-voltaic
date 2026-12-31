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
package io.github.bernasdzn.voltaic.content.board;

import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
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
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * Where circuit cards are designed. Use it to open the drawing: lay parts and traces on
 * the grid, try the circuit live, then plot its photomask, the negative the rest of the
 * fabrication line works from. Use it while holding a card, a board or a mask to copy
 * that design onto the table.
 */
public class DraftingTableBlock extends Block implements IBE<DraftingTableBlockEntity>, PlacedBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public DraftingTableBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        // anything carrying a design (a card, a board, a photomask) copies it onto the table
        if (DesignItem.design(stack) == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        String design = DesignItem.design(stack).encode();
        if (level.isClientSide) {
            getBlockEntityOptional(level, pos).ifPresent(be ->
                openScreen(pos, design, BoardDesign.isDie(design) == BoardDesign.isDie(be.design()) ? be.other() : be.design(), creative()));
        } else {
            getBlockEntityOptional(level, pos).ifPresent(be -> be.setDesign(design));
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (level.isClientSide) {
            getBlockEntityOptional(level, pos).ifPresent(be -> openScreen(pos, be.design(), be.other(), creative()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Whether this table prints finished cards for free (the creative PCB table). */
    public boolean creative() {
        return false;
    }

    private static void openScreen(BlockPos pos, String design, String other, boolean creative) {
        if (FMLEnvironment.dist.isClient()) {
            io.github.bernasdzn.voltaic.client.board.DraftingTableScreen.open(pos, design, other, creative);
        }
    }

    @Override
    public Class<DraftingTableBlockEntity> getBlockEntityClass() {
        return DraftingTableBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends DraftingTableBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.DRAFTING_TABLE.get();
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }
}
