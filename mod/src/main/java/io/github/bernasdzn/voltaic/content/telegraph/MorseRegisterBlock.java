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
package io.github.bernasdzn.voltaic.content.telegraph;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.RelayLink;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Morse register (an inker): an electromagnet pulls an armature that presses an inked
 * wheel onto a paper tape drawn past by clockwork, so each mark the line carries is inked
 * as a dot or a dash for the operator to read off afterwards. The clockwork starts with the
 * first mark and runs down a few seconds after the last.
 *
 * <p>The coil (12 V, 20 mA, 600 ohms) is on the two posts, for a telegraph line: a battery,
 * a key or a tape transmitter's contact, and the register. A redstone signal also works the
 * armature, through the local relay a station's receiver drives: a tone detector's OUT 1
 * read by a comparator. A comparator reads 15 while the armature is down.
 */
public class MorseRegisterBlock extends Block implements IBE<MorseRegisterBlockEntity>, ElectricalBlock, PlacedBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final double COIL_VOLTS = 12, COIL_WATTS = 0.24, COIL_TIME = 0.005;
    /** Terminal posts on the base's top, model pixels (art/tools/create_style/gen_telegraph.py). */
    private static final Vec3 POST_POS = new Vec3(3, 6.25, 13), POST_NEG = new Vec3(13, 6.25, 13);

    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.HORIZONTAL,
        new double[] {1, 0, 1, 15, 4, 15},
        new double[] {4, 4, 9, 12, 12, 15},
        new double[] {2, 4, 2, 14, 7, 7});

    public MorseRegisterBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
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
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (!stack.is(VoltaicItems.PAPER_TAPE.get())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            withBlockEntityDo(level, pos, be -> be.loadPaper(player, stack));
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide) {
            withBlockEntityDo(level, pos, be -> be.tearOff(player));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(be -> be.armatureDown() ? 15 : 0).orElse(0);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        // a coil and its armature; the register has no contact of its own
        return new RelayLink(id, -id - 1, COIL_VOLTS, COIL_WATTS, COIL_TIME, 1, false).coil();
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return Placement.HORIZONTAL.pixel(state, 8, 6.25, 13);
    }

    @Override
    public net.minecraft.core.Direction terminalDirection(net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos, BlockState state, int terminal) {
        return net.minecraft.core.Direction.UP;
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        Vec3 p = terminal % 2 == 0 ? POST_POS : POST_NEG;
        return Placement.HORIZONTAL.pixel(state, p.x, p.y, p.z);
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }

    @Override
    public Class<MorseRegisterBlockEntity> getBlockEntityClass() {
        return MorseRegisterBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends MorseRegisterBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.MORSE_REGISTER.get();
    }
}
