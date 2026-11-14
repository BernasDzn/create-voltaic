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
package io.github.bernasdzn.voltaic.content.board.fab;

import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.util.Facing;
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
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A bench with a parts tray, a board jig and an electric solder pot. Load components
 * into the tray (by hand or funnel) and a board into the jig; once the pot is up to
 * heat it solders in every part the design calls for.
 */
public class AssemblyBenchBlock extends Block implements IBE<AssemblyBenchBlockEntity>, ElectricalBlock, PlacedBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public AssemblyBenchBlock(Properties properties) {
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
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof ElectricalTool) && level.getBlockEntity(pos) instanceof AssemblyBenchBlockEntity b
            && AssemblyBenchBlockEntity.isComponent(stack)) {
            if (!level.isClientSide) {
                player.setItemInHand(hand, b.addParts(stack));
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return FabMachine.use(level, pos, player, hand, stack);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        ItemInteractionResult r = FabMachine.use(level, pos, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        if (r == ItemInteractionResult.SUCCESS) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        // nothing in the jig: an empty hand takes parts back out of the tray
        if (level.getBlockEntity(pos) instanceof AssemblyBenchBlockEntity b) {
            if (!level.isClientSide) {
                ItemStack out = b.takeParts();
                if (out.isEmpty()) {
                    return InteractionResult.PASS;
                }
                player.setItemInHand(InteractionHand.MAIN_HAND, out);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        FabMachine.dropContents(level, pos, state, newState);
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return AssemblyBenchBlockEntity.newHeater().createDevice(id);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return Facing.pixel(12, 3, 16, state.getValue(FACING));
    }

    @Override
    public Class<AssemblyBenchBlockEntity> getBlockEntityClass() {
        return AssemblyBenchBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends AssemblyBenchBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.ASSEMBLY_BENCH.get();
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return placement().rotate(state, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return placement().mirror(state, mirror);
    }
}
