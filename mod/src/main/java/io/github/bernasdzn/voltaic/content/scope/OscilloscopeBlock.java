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
package io.github.bernasdzn.voltaic.content.scope;

import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * A bench oscilloscope. Clip probes on with the scope probe (tip, then ground clip; or
 * sneak for a current clamp), use the probe on the scope to plug it into a channel, then
 * use the scope to open its screen. It loads nothing: probes are ideal. It stands on a bench, hangs
 * on a wall from a hook by its handle (screen facing out), or from a ceiling on a hanger.
 */
public class OscilloscopeBlock extends Block implements IBE<OscilloscopeBlockEntity>, PlacedBlock {
    public static final DirectionProperty FACING = Placement.HORIZONTAL_FACING;
    public static final EnumProperty<AttachFace> FACE = Placement.FACE;
    /** The case and handle; on a wall it hangs from a hook by its handle, from a ceiling on a hanger. */
    private static final double[] CASE = {1, 0, 2, 15, 13, 16};
    private static final double[] HANDLE = {3, 13, 8.5, 13, 15, 9.5};
    private static final Placement.ShapeCache FLOOR_SHAPES = new Placement.ShapeCache(Placement.UPRIGHT, CASE, HANDLE);
    private static final Placement.ShapeCache WALL_SHAPES = new Placement.ShapeCache(Placement.UPRIGHT, CASE, HANDLE,
        new double[] {7.5, 14, 7.5, 8.5, 16, 16}, new double[] {6.5, 12.5, 15.5, 9.5, 16, 16});
    private static final Placement.ShapeCache CEILING_SHAPES = new Placement.ShapeCache(Placement.UPRIGHT, CASE,
        HANDLE, new double[] {7.5, 13.5, 7.75, 8.5, 16, 10.25}, new double[] {6.5, 15.5, 7.5, 9.5, 16, 10.5});

    public OscilloscopeBlock(Properties properties) {
        super(properties);
        // on the floor by default: scopes from older saves stood on a bench
        registerDefaultState(Placement.UPRIGHT.defaults(defaultBlockState()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return Placement.UPRIGHT.place(defaultBlockState(), context);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACE)) {
            case FLOOR -> FLOOR_SHAPES.get(state);
            case WALL -> WALL_SHAPES.get(state);
            case CEILING -> CEILING_SHAPES.get(state);
        };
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
        IBE.onRemove(state, level, pos, newState);
    }

    /** A clipped probe plugs in (the probe item does it); anything else opens the screen. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        return stack.getItem() instanceof ScopeProbeItem
            ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION
            : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (level.isClientSide && FMLEnvironment.dist.isClient()) {
            io.github.bernasdzn.voltaic.client.scope.OscilloscopeScreen.open(pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public Class<OscilloscopeBlockEntity> getBlockEntityClass() {
        return OscilloscopeBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends OscilloscopeBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.OSCILLOSCOPE.get();
    }

    @Override
    public Placement placement() {
        return Placement.UPRIGHT;
    }
}
