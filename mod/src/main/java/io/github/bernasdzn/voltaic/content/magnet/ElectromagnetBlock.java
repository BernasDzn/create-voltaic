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
package io.github.bernasdzn.voltaic.content.magnet;

import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.ElectromagnetDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.InteractionHand;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A lifting electromagnet: a one-tonne coil in an iron yoke, a 120 V DC load of about 2.4 kW. It
 * pulls iron towards its pole face and holds it there while it is energised (see
 * {@link ElectromagnetBlockEntity}). {@link #FACING} is the way the pole face points: placed
 * against a ceiling it hangs with its face down, and sneaking turns it the other way.
 *
 * <p>A coil that burns out ({@link #BURNT}) is rewound by sneaking with copper wire.
 */
public class ElectromagnetBlock extends Block implements IBE<ElectromagnetBlockEntity>, ElectricalBlock, PlacedBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty BURNT = BooleanProperty.create("burnt");

    /** Spools of light copper wire a rewind takes. */
    public static final int REWIND_SPOOLS = 4;

    /** Terminal posts in the hanging (FACING = DOWN) model's pixels. */
    private static final Vec3 POST_POS = new Vec3(5.5, 14, 12);
    private static final Vec3 POST_NEG = new Vec3(10.5, 14, 12);
    private static final Vec3 PORT_MID = new Vec3(8, 14, 12);

    /** Terminal posts of the standing (FACING = UP) model, unrotated, in pixels. */
    private static final Vec3 FLOOR_POST_POS = new Vec3(5.5, 4, 16);
    private static final Vec3 FLOOR_POST_NEG = new Vec3(10.5, 4, 16);
    private static final Vec3 FLOOR_PORT_MID = new Vec3(8, 4, 16);

    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.MAGNET, new double[] {1, 0, 1, 15, 16, 15});
    private static final Placement.ShapeCache FLOOR_SHAPES = new Placement.ShapeCache(Placement.MAGNET, new double[] {1, 0, 1, 15, 2, 15}, new double[] {4, 2, 3, 12, 8, 10},
        new double[] {1, 8, 1, 15, 16, 15}, new double[] {3, 2, 10, 13, 6, 14});

    public ElectromagnetBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.DOWN).setValue(BURNT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, Placement.TURN, BURNT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return placement().place(defaultBlockState(), context);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(BURNT) && player.isShiftKeyDown() && stack.is(VoltaicItems.COPPER_WIRE_LIGHT.get())
            && (player.getAbilities().instabuild || stack.getCount() >= REWIND_SPOOLS)) {
            if (!level.isClientSide) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(REWIND_SPOOLS);
                }
                ElectromagnetBlockEntity be = getBlockEntity(level, pos);
                if (be != null && GridBlockEntityHelper.device(be) instanceof ElectromagnetDevice magnet) {
                    magnet.repair();
                }
                level.setBlock(pos, state.setValue(BURNT, false), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8f, 0.8f);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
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
        return (state.getValue(FACING) == Direction.UP ? FLOOR_SHAPES : SHAPES).get(state);
    }

    /**
     * Moved by a Create contraption, the magnet keeps its wires (they follow it, see
     * {@code WireMemory}) and its load; broken, it drops what it holds.
     */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        ElectromagnetBlockEntity magnet = getBlockEntity(level, pos);
        if (!state.is(newState.getBlock()) && magnet != null) {
            if (movedByPiston) {
                magnet.keepWiresOnRemoval();
            } else {
                magnet.dropHeld();
            }
        }
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new ElectromagnetDevice(id);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return at(state, state.getValue(FACING) == Direction.UP ? FLOOR_PORT_MID : PORT_MID);
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        boolean minus = terminal % 2 == 1;
        return at(state, state.getValue(FACING) == Direction.UP ? minus ? FLOOR_POST_NEG : FLOOR_POST_POS : minus ? POST_NEG : POST_POS);
    }

    private static Vec3 at(BlockState state, Vec3 pixel) {
        return Placement.MAGNET.pixel(state, pixel.x, pixel.y, pixel.z);
    }

    @Override
    public Placement placement() {
        return Placement.MAGNET;
    }

    @Override
    public Class<ElectromagnetBlockEntity> getBlockEntityClass() {
        return ElectromagnetBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ElectromagnetBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.ELECTROMAGNET.get();
    }
}
