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
package io.github.bernasdzn.voltaic.content.tesla;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A glass tube of thin gas that wants no wires: near a running Tesla coil it glows by itself, in the hand too. A dye gives
 * its glass a coating that glows in that colour.
 */
public class DischargeTubeBlock extends Block implements IBE<DischargeTubeBlockEntity>, IWrenchable {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
    public static final EnumProperty<DyeColor> COLOUR = EnumProperty.create("colour", DyeColor.class);
    /** How bright it is: twice this is its light level. */
    public static final IntegerProperty GLOW = IntegerProperty.create("glow", 0, 7);
    private static final VoxelShape X = box(0, 5, 5, 16, 11, 11), Y = box(5, 0, 5, 11, 16, 11), Z = box(5, 5, 0, 11, 11, 16);

    public DischargeTubeBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(AXIS, Direction.Axis.Y).setValue(COLOUR, DyeColor.WHITE).setValue(GLOW, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, COLOUR, GLOW);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(AXIS, context.getClickedFace().getAxis());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return RotatedPillarBlock.rotatePillar(state, rotation);
    }

    /** The wrench turns it about the clicked side; clicked on an end it tips over. */
    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction clicked) {
        Direction.Axis axis = state.getValue(AXIS);
        for (Direction.Axis next : Direction.Axis.values()) {
            if (next != axis && next != clicked.getAxis()) {
                return state.setValue(AXIS, next);
            }
        }
        return state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(AXIS)) {
            case X -> X;
            case Y -> Y;
            case Z -> Z;
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                              BlockHitResult hit) {
        if (!(stack.getItem() instanceof DyeItem dye) || dye.getDyeColor() == state.getValue(COLOUR)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            level.setBlock(pos, state.setValue(COLOUR, dye.getDyeColor()), UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1, 1);
            stack.consume(1, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        IBE.onRemove(state, level, pos, newState);
    }

    /** What its glass shows, 0xRRGGBB: grey and faintly coloured while it is dark, the brighter the more it glows. */
    public static int tint(DyeColor colour, int glow) {
        int full = glowColour(colour);
        double share = glow == 0 ? 0.3 : 0.55 + 0.45 * glow / 7, grey = glow == 0 ? 0.45 : 0;
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            double c = (full >> shift & 255) * share * (1 - grey) + 165 * grey;
            out |= (int) Math.min(255, c) << shift;
        }
        return out;
    }

    /** The colour it glows in. Undyed it is argon, violet blue. */
    public static int glowColour(DyeColor colour) {
        return switch (colour) {
            case WHITE -> 0xB9B4FF;
            case ORANGE -> 0xFF8A3C;
            case MAGENTA -> 0xFF6BEA;
            case LIGHT_BLUE -> 0x7FD6FF;
            case YELLOW -> 0xFFE45C;
            case LIME -> 0xA6FF5E;
            case PINK -> 0xFF9CC4;
            case GRAY -> 0xA9B6C4;
            case LIGHT_GRAY -> 0xFFF6E0;
            case CYAN -> 0x4CF0E4;
            case PURPLE -> 0xB05CFF;
            case BLUE -> 0x5A74FF;
            case BROWN -> 0xE0A060;
            case GREEN -> 0x4CE070;
            case RED -> 0xFF4A34;
            case BLACK -> 0x7A48E8;
        };
    }

    @Override
    public Class<DischargeTubeBlockEntity> getBlockEntityClass() {
        return DischargeTubeBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends DischargeTubeBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.DISCHARGE_TUBE.get();
    }
}
