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

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.util.Facing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A cast-iron frame that runs one circuit card. Power comes in at the back (port 0);
 * the card's four signal pins are the binding posts along the front (ports 1 to 4,
 * left to right as you face it). Use a card on an empty frame to slot it in; use the
 * frame with an empty hand to pull the card out.
 *
 * <p>The comparator reads signal pin 1 as a fraction of the supply, so a card can
 * talk to redstone.
 */
public class CardFrameBlock extends Block implements IBE<CardFrameBlockEntity>, ElectricalBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Card> CARD = EnumProperty.create("card", Card.class);
    private static final VoxelShape SHAPE = Block.box(0.5, 0, 0.5, 15.5, 12, 15.5);

    /** Signal binding posts along the front, in pixels from the left as you face the frame. */
    static final double[] POST_X = {3, 6, 10, 13};
    static final double POST_Y = 4;

    public enum Card implements StringRepresentable {
        NONE, OK, BURNT;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public CardFrameBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(CARD, Card.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CARD);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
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
            getBlockEntityOptional(level, pos).ifPresent(be -> {
                ItemStack card = be.dropCard();
                if (!card.isEmpty()) {
                    Block.popResource(level, pos, card);
                }
            });
        }
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (!stack.is(VoltaicItems.CIRCUIT_CARD.get())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (state.getValue(CARD) != Card.NONE || CircuitCardItem.design(stack) == null) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            getBlockEntityOptional(level, pos).ifPresent(be -> be.insertCard(stack.split(1)));
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (state.getValue(CARD) == Card.NONE) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            getBlockEntityOptional(level, pos).ifPresent(be -> {
                ItemStack card = be.takeCard();
                if (!card.isEmpty() && !player.getInventory().add(card)) {
                    player.drop(card, false);
                }
            });
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(CardFrameBlockEntity::comparatorLevel).orElse(0);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new BoardDevice(id, new BoardDesign(), false); // an empty frame is an open circuit
    }

    @Override
    public int portAt(BlockState state, BlockPos pos, Vec3 hit) {
        Vec3 local = Facing.unrotate(hit.subtract(Vec3.atLowerCornerOf(pos)), state.getValue(FACING));
        if (local.z > 0.5) {
            return 0; // the back: power
        }
        // the front of a north-facing model is z = 0, seen from the north, so the
        // viewer's left is +x
        double fromLeft = 16 - local.x * 16;
        int best = 0;
        for (int k = 1; k < POST_X.length; k++) {
            if (Math.abs(fromLeft - POST_X[k]) < Math.abs(fromLeft - POST_X[best])) {
                best = k;
            }
        }
        return best + 1;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        Direction facing = state.getValue(FACING);
        if (port == 0) {
            return Facing.pixel(8, POST_Y, 16, facing);
        }
        return Facing.pixel(16 - POST_X[port - 1], POST_Y, 0, facing);
    }

    @Override
    public Class<CardFrameBlockEntity> getBlockEntityClass() {
        return CardFrameBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CardFrameBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.CARD_FRAME.get();
    }
}
