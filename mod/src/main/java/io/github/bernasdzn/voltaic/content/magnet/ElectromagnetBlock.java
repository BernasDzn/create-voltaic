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

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.lamp.LampBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.ElectromagnetDevice;
import java.util.EnumMap;
import java.util.Map;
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
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A lifting electromagnet: a one-tonne coil in an iron yoke, a 120 V DC load of about 2.4 kW. It
 * pulls iron towards its pole face and holds it there while it is energised (see
 * {@link ElectromagnetBlockEntity}). {@link #FACING} is the way the pole face points: placed
 * against a ceiling it hangs with its face down, and sneaking turns it the other way.
 *
 * <p>A coil that burns out ({@link #BURNT}) is rewound by sneaking with copper wire.
 */
public class ElectromagnetBlock extends Block implements IBE<ElectromagnetBlockEntity>, ElectricalBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty BURNT = BooleanProperty.create("burnt");

    /** Spools of light copper wire a rewind takes. */
    public static final int REWIND_SPOOLS = 4;

    /** Terminal posts in the hanging (FACING = DOWN) model's pixels. */
    private static final Vec3 POST_POS = new Vec3(5.5, 14.25, 12.5);
    private static final Vec3 POST_NEG = new Vec3(10.5, 14.25, 12.5);
    private static final Vec3 PORT_MID = new Vec3(8, 14.25, 12.5);

    /** Terminal posts of the standing (FACING = UP) model, unrotated, in pixels. */
    private static final Vec3 FLOOR_POST_POS = new Vec3(5.5, 6.5, 13);
    private static final Vec3 FLOOR_POST_NEG = new Vec3(10.5, 6.5, 13);
    private static final Vec3 FLOOR_PORT_MID = new Vec3(8, 6.5, 13);

    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction d : Direction.values()) {
            if (d == Direction.UP) {
                SHAPES.put(d, Shapes.or(
                    Block.box(1, 0, 1, 15, 2, 15), Block.box(4, 2, 3, 12, 8, 10),
                    Block.box(1, 8, 1, 15, 16, 15), Block.box(3.5, 2, 11, 12.5, 7, 14.5)));
                continue;
            }
            Vec3 a = LampBlock.orient(new Vec3(1, 0, 1), d);
            Vec3 b = LampBlock.orient(new Vec3(15, 15, 15), d);
            SHAPES.put(d, Shapes.box(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z),
                Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z)));
        }
    }

    public ElectromagnetBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.DOWN).setValue(BURNT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, BURNT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return defaultBlockState().setValue(FACING, context.getPlayer() != null && context.getPlayer().isShiftKeyDown()
            ? face.getOpposite() : face);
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
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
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
        if (state.getValue(FACING) == Direction.UP) {
            return FLOOR_PORT_MID.scale(1 / 16.0);
        }
        return LampBlock.orient(PORT_MID, state.getValue(FACING));
    }

    @Override
    public net.minecraft.core.Direction terminalDirection(net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos, BlockState state, int terminal) {
        return state.getValue(FACING) == Direction.UP ? net.minecraft.core.Direction.UP : ElectricalBlock.super.terminalDirection(level, pos, state, terminal);
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        if (state.getValue(FACING) == Direction.UP) {
            return (terminal % 2 == 1 ? FLOOR_POST_NEG : FLOOR_POST_POS).scale(1 / 16.0);
        }
        return LampBlock.orient(terminal % 2 == 1 ? POST_NEG : POST_POS, state.getValue(FACING));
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
