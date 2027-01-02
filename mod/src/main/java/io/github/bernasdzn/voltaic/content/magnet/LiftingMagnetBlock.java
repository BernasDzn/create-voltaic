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
import io.github.bernasdzn.voltaic.solver.grid.device.LiftingMagnetDevice;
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
 * An electro-permanent lifting magnet, as cranes use (see {@link LiftingMagnetDevice}): a pulse on
 * the grab winding magnetises it and it then holds iron at its face with no power at all, until a
 * pulse on the release winding lets go. Because it needs no supply while it holds, a Create
 * contraption (gantry, rope pulley, piston) can carry what it holds, which it cannot do with the
 * plain {@link ElectromagnetBlock} (see {@link LiftingMagnetAttachment}). {@link #FACING} is the way
 * the pole face points: placed against a ceiling it hangs with its face down, and sneaking turns
 * it the other way. {@link #MAGNETIZED} shows the flag window red while the AlNiCo is turned.
 *
 * <p>Windings that burn out ({@link #BURNT}) are rewound by sneaking with copper wire.
 */
public class LiftingMagnetBlock extends Block implements IBE<LiftingMagnetBlockEntity>, ElectricalBlock, PlacedBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty BURNT = BooleanProperty.create("burnt");
    public static final BooleanProperty MAGNETIZED = BooleanProperty.create("magnetized");

    /** Spools of light copper wire a rewind takes (two windings). */
    public static final int REWIND_SPOOLS = 8;

    /** Terminal posts in the hanging (FACING = DOWN) model's pixels: grab +, grab -, release +, release -. */
    private static final Vec3[] POSTS = {
        new Vec3(2, 13, 12), new Vec3(6, 13, 12), new Vec3(10, 13, 12), new Vec3(14, 13, 12)};
    private static final Vec3[] PORT_MID = {new Vec3(4, 13, 12), new Vec3(12, 13, 12)};

    /** The same posts and ports in the standing (FACING = UP) model, unrotated, in pixels. */
    private static final Vec3[] FLOOR_POSTS = {
        new Vec3(2, 4, 16), new Vec3(6, 4, 16), new Vec3(10, 4, 16), new Vec3(14, 4, 16)};
    private static final Vec3[] FLOOR_PORT_MID = {new Vec3(4, 4, 16), new Vec3(12, 4, 16)};

    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.MAGNET, new double[] {1, 0, 1, 15, 16, 15});
    private static final Placement.ShapeCache FLOOR_SHAPES = new Placement.ShapeCache(Placement.MAGNET, new double[] {1, 0, 1, 15, 2, 15}, new double[] {1, 7, 1, 15, 16, 15},
        new double[] {3, 2, 3, 13, 8, 10}, new double[] {1, 2, 10, 15, 6, 14});

    public LiftingMagnetBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.DOWN).setValue(BURNT, false)
            .setValue(MAGNETIZED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, Placement.TURN, BURNT, MAGNETIZED);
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
                LiftingMagnetBlockEntity be = getBlockEntity(level, pos);
                if (be != null && GridBlockEntityHelper.device(be) instanceof LiftingMagnetDevice magnet) {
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
     * {@code WireMemory}) and its magnetisation (in its data); broken, it drops what it holds on its
     * face, and a new one placed from the item is released.
     */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        LiftingMagnetBlockEntity magnet = getBlockEntity(level, pos);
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
        return new LiftingMagnetDevice(id);
    }

    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return switch (terminal) {
            case 0 -> "voltaic.terminal.grab_pos";
            case 1 -> "voltaic.terminal.grab_neg";
            case 2 -> "voltaic.terminal.release_pos";
            default -> "voltaic.terminal.release_neg";
        };
    }

    @Override
    public Direction terminalDirection(net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos, BlockState state, int terminal) {
        // away from the pole face; on the floor, out of the plinth's back
        if (state.getValue(FACING) != Direction.UP) {
            return state.getValue(FACING).getOpposite();
        }
        Vec3 back = at(state, new Vec3(8, 8, 16)).subtract(at(state, new Vec3(8, 8, 8)));
        return Direction.getNearest(back.x, back.y, back.z);
    }

    @Override
    public double terminalWidth(BlockState state, int terminal) {
        return 2;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return at(state, (state.getValue(FACING) == Direction.UP ? FLOOR_PORT_MID : PORT_MID)[port & 1]);
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return at(state, (state.getValue(FACING) == Direction.UP ? FLOOR_POSTS : POSTS)[terminal & 3]);
    }

    private static Vec3 at(BlockState state, Vec3 pixel) {
        return Placement.MAGNET.pixel(state, pixel.x, pixel.y, pixel.z);
    }

    @Override
    public Placement placement() {
        return Placement.MAGNET;
    }

    @Override
    public Class<LiftingMagnetBlockEntity> getBlockEntityClass() {
        return LiftingMagnetBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends LiftingMagnetBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.LIFTING_MAGNET.get();
    }
}
