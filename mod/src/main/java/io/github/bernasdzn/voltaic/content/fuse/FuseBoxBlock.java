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
package io.github.bernasdzn.voltaic.content.fuse;

import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.FuseDevice;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * An inline cartridge fuse in a cast-iron box. The supply comes in at the top and the
 * load leaves at the bottom. Sneak-use with an empty hand to change the rating; use a
 * fuse on a blown box to replace the cartridge.
 */
public class FuseBoxBlock extends Block implements IBE<FuseBoxBlockEntity>, ElectricalBlock, PlacedBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Floor, wall or ceiling; old saves (which had no face) load as a wall. */
    public static final EnumProperty<AttachFace> FACE = Placement.FACE;
    public static final BooleanProperty BLOWN = BooleanProperty.create("blown");

    /** Cartridge ratings in amps, in the order sneak-use cycles them. */
    public static final double[] RATINGS = {2, 5, 10, 20, 40, 100};
    public static final double DEFAULT_RATING = 20;

    public FuseBoxBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.WALL).setValue(BLOWN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE, BLOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // the door faces the player
        return placement().place(defaultBlockState(), context);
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
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (!stack.is(VoltaicItems.FUSE.get())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!state.getValue(BLOWN)) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (level instanceof ServerLevel serverLevel
            && LevelGrid.get(serverLevel).device(pos) instanceof FuseDevice fuse) {
            fuse.replace();
            level.setBlock(pos, state.setValue(BLOWN, false), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8f, 1.4f);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel
            && LevelGrid.get(serverLevel).device(pos) instanceof FuseDevice old) {
            double rating = nextRating(old.rating());
            FuseDevice fresh = new FuseDevice(old.id(), rating, true);
            fresh.restore(0, old.isBlown()); // a new rating is a new cartridge, but a blown box stays open
            LevelGrid.get(serverLevel).replaceDevice(fresh);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.6f, 1.6f);
            player.displayClientMessage(Component.translatable("voltaic.fuse.rating",
                String.format(Locale.ROOT, "%.0f", rating)).withStyle(ChatFormatting.GOLD), true);
            getBlockEntityOptional(level, pos).ifPresent(FuseBoxBlockEntity::refresh);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static double nextRating(double current) {
        for (double r : RATINGS) {
            if (r > current + 1e-9) {
                return r;
            }
        }
        return RATINGS[0];
    }

    @Override
    public Placement placement() {
        return Placement.SURFACE;
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        FuseDevice fuse = new FuseDevice(id, DEFAULT_RATING, true);
        fuse.restore(0, state.getValue(BLOWN));
        return fuse;
    }


    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    /** An inline device: line and load terminals only. */
    @Override
    public boolean hasTerminal(BlockState state, int terminal) {
        return terminal % 2 == 0;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        // supply glands on the top and bottom of the box, behind the door
        return port == 0 ? placement().pixel(state, 8, 16, 9.5) : placement().pixel(state, 8, 0, 9.5);
    }

    @Override
    public Class<FuseBoxBlockEntity> getBlockEntityClass() {
        return FuseBoxBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends FuseBoxBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.FUSE_BOX.get();
    }
}
