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
package io.github.bernasdzn.voltaic.content.recorder;

import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.recorder.TapeRecorderBlockEntity.Key;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.TapeHeadDevice;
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
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A tape recorder's deck: two reels, a head between them and five keys, on the front; the shaft that pulls
 * the tape comes in at the back. It has no electronics: its three posts are the head's own coil, and a board
 * has to give it its bias and make something of the millivolts it gives back.
 */
public class TapeRecorderBlock extends HorizontalKineticBlock implements PlacedBlock, IBE<TapeRecorderBlockEntity>,
    ElectricalBlock {
    private static final Placement.ShapeCache SHAPES =
        new Placement.ShapeCache(Placement.HORIZONTAL, new double[] {0, 0, 2, 16, 15, 16});
    /** The keys, from the left as one faces it, and where they are on the front (model pixels). */
    private static final Key[] KEYS = {Key.RECORD, Key.REWIND, Key.PLAY, Key.FORWARD, Key.STOP};
    private static final double KEYS_LEFT = 14, KEY_WIDTH = 2.4, KEYS_TOP = 3.75;

    public TapeRecorderBlock(Properties properties) {
        super(properties);
    }

    /** Whether {@code pressed} is the key at {@code index} from the left. */
    public static boolean isDown(int index, Key pressed) {
        return KEYS[index] == pressed && pressed != Key.STOP;
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return placement().place(defaultBlockState(), context);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(HORIZONTAL_FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face == state.getValue(HORIZONTAL_FACING).getOpposite();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state);
    }

    // ---- the head -------------------------------------------------------------------

    @Override
    public Device createDevice(long id, BlockState state) {
        return new TapeHeadDevice(id);
    }

    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    @Override
    public boolean hasTerminal(BlockState state, int terminal) {
        return terminal != TapeHeadDevice.PLAY_COMMON;
    }

    @Override
    public double terminalWidth(BlockState state, int terminal) {
        return 2;
    }

    /** The posts on top (art/tools/kit). */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return Placement.HORIZONTAL.pixel(state, terminal == TapeHeadDevice.RECORD ? 12 : terminal == TapeHeadDevice.PLAY ? 8 : 4, 17, 12);
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return "voltaic.terminal.head_" + switch (terminal) {
            case TapeHeadDevice.RECORD -> "record";
            case TapeHeadDevice.PLAY -> "play";
            default -> "common";
        };
    }

    @Override
    public int terminalTint(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return terminal == TapeHeadDevice.RECORD ? TINT_POSITIVE : terminal == TapeHeadDevice.PLAY ? TINT_INLINE : TINT_NEGATIVE;
    }

    /** The middle of a key, in the world. */
    public static Vec3 keyAt(BlockState state, BlockPos pos, Key key) {
        int i = java.util.List.of(KEYS).indexOf(key);
        return Vec3.atLowerCornerOf(pos).add(Placement.HORIZONTAL.pixel(state, KEYS_LEFT - (i + 0.5) * KEY_WIDTH, KEYS_TOP / 2, 1.5));
    }

    // ---- by hand --------------------------------------------------------------------

    /** The key at a point of the front, or null. */
    @Nullable
    private static Key keyAt(BlockState state, BlockPos pos, BlockHitResult hit) {
        if (hit.getDirection() != state.getValue(HORIZONTAL_FACING)) {
            return null;
        }
        Vec3 p = Placement.HORIZONTAL.toModel(state, hit.getLocation().subtract(Vec3.atLowerCornerOf(pos))).scale(16);
        int k = (int) Math.floor((KEYS_LEFT - p.x) / KEY_WIDTH);
        return p.y > KEYS_TOP || k < 0 || k >= KEYS.length ? null : KEYS[k];
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (!stack.is(VoltaicItems.MAGNETIC_TAPE.get()) || keyAt(state, pos, hit) != null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            withBlockEntityDo(level, pos, be -> be.load(player, hand));
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (hit.getDirection() != state.getValue(HORIZONTAL_FACING)) {
            return InteractionResult.PASS;
        }
        Key key = keyAt(state, pos, hit);
        if (key == null && !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            withBlockEntityDo(level, pos, be -> {
                if (key == null) {
                    be.unload(player);
                } else {
                    be.press(key, player);
                }
            });
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // ---- by redstone ----------------------------------------------------------------

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        super.neighborChanged(state, level, pos, block, from, moving);
        if (!level.isClientSide) {
            withBlockEntityDo(level, pos, be -> be.setPowered(level.hasNeighborSignal(pos)));
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(be -> be.key().signal).orElse(0);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            withBlockEntityDo(level, pos, TapeRecorderBlockEntity::dropReel);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public Class<TapeRecorderBlockEntity> getBlockEntityClass() {
        return TapeRecorderBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends TapeRecorderBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.TAPE_RECORDER.get();
    }
}
