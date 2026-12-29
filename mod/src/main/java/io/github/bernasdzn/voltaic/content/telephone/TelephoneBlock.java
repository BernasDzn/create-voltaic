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
package io.github.bernasdzn.voltaic.content.telephone;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.telephone.TelephoneDevice;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A dial telephone. A click lifts the handset, which stays at the player's ear until they click the telephone again or
 * walk away; with it lifted a click on a hole of the dial dials that digit. A sneaking player lays it down beside the
 * telephone instead, where it goes on hearing and speaking. A comparator reads 15 while it rings, 7 while it is off its hook.
 */
public class TelephoneBlock extends Block implements IBE<TelephoneBlockEntity>, ElectricalBlock, PlacedBlock {
    /** The dial's middle on the front, and the ring its holes are in, in pixels (art/tools/kit/telephone.py). */
    public static final double DIAL_X = 8, DIAL_Y = 7, DIAL_Z = 3.5;
    private static final double RING_IN = 1.8, RING_OUT = 5.2, HOLES = 3.05;
    /** What {@link #digitAt} says of the dial between its holes, and of anywhere else. */
    public static final int NO_HOLE = -1, NO_DIAL = -2;

    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.UPRIGHT,
        new double[] {1, 0, 4, 15, 12, 15}, new double[] {4, 2, 3.5, 12, 12, 4}, new double[] {0.5, 12, 7.5, 15.5, 16, 11.5});

    public TelephoneBlock(Properties properties) {
        super(properties);
        registerDefaultState(placement().defaults(defaultBlockState()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(Placement.HORIZONTAL_FACING, Placement.FACE);
    }

    @Override
    public Placement placement() {
        return Placement.UPRIGHT;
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

    // ---- by hand --------------------------------------------------------------------

    /** Where hole {@code digit} of the dial is, in the world. */
    public static Vec3 holeAt(BlockState state, BlockPos pos, int digit) {
        double a = Math.toRadians(30 * (digit == 0 ? 10 : digit));
        return Vec3.atLowerCornerOf(pos).add(Placement.UPRIGHT.pixel(state, DIAL_X - HOLES * Math.cos(a), DIAL_Y + HOLES * Math.sin(a), DIAL_Z));
    }

    /** The digit whose hole is at {@code hit} (world coordinates), or {@link #NO_HOLE} or {@link #NO_DIAL}. */
    public static int digitAt(BlockState state, BlockPos pos, Vec3 hit) {
        Vec3 p = Placement.UPRIGHT.toModel(state, hit.subtract(Vec3.atLowerCornerOf(pos))).scale(16);
        double right = DIAL_X - p.x, up = p.y - DIAL_Y, r = Math.hypot(right, up);
        if (p.z > 4.1 || r > RING_OUT) {
            return NO_DIAL;
        }
        int hole = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(up, right)) / 30), 12);
        return r < RING_IN || hole < 1 || hole > 10 ? NO_HOLE : hole % 10;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        return stack.getItem() instanceof ElectricalTool ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION
            : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            withBlockEntityDo(level, pos, be -> be.use(player, digitAt(state, pos, hit.getLocation())));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(TelephoneBlockEntity::signal).orElse(0);
    }

    // ---- its two wires, which one is which doesn't matter ------------------------------

    @Override
    public Device createDevice(long id, BlockState state) {
        return new TelephoneDevice(id);
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return placement().pixel(state, terminal == 0 ? 3 : 13, 14, 13);
    }

    @Override
    public Direction terminalDirection(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return Direction.UP;
    }

    @Override
    public double terminalWidth(BlockState state, int terminal) {
        return 2;
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return terminal == 0 ? "voltaic.terminal.line_a" : "voltaic.terminal.line_b";
    }

    @Override
    public int terminalTint(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return TINT_INLINE;
    }

    @Override
    public Class<TelephoneBlockEntity> getBlockEntityClass() {
        return TelephoneBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends TelephoneBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.TELEPHONE.get();
    }
}
