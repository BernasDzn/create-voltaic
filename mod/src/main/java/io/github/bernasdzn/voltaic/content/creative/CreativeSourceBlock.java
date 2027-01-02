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
package io.github.bernasdzn.voltaic.content.creative;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import net.minecraft.core.BlockPos;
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
import net.neoforged.fml.loading.FMLEnvironment;
import org.jetbrains.annotations.Nullable;

/**
 * A creative test instrument (see {@link CreativeKind}): a creative-casing case that hangs on a
 * wall, stands on a floor or hangs from a ceiling, with binding posts on its front panel. Use it
 * to open its panel; a wire spool on it strings wires as on any electrical block.
 *
 * <p>Model (art/tools/kit): wall-authored, case x 1-15, y 1-15,
 * z 6-16, posts standing out of the front to z 3.75.
 */
public class CreativeSourceBlock extends Block implements IBE<CreativeSourceBlockEntity>, ElectricalBlock,
    PlacedBlock {
    public static final double POST_TIP_Z = 3;
    public static final double POST_Y = 4;
    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.SURFACE,
        new double[] {1, 1, 6, 15, 15, 16}, new double[] {1, 2, POST_TIP_Z, 15, 6, 6}, new double[] {2, 7, 4, 14, 14, 6});

    private final CreativeKind kind;

    public CreativeSourceBlock(Properties properties, CreativeKind kind) {
        super(properties);
        this.kind = kind;
        registerDefaultState(Placement.SURFACE.defaults(defaultBlockState()));
    }

    public CreativeKind kind() {
        return kind;
    }

    @Override
    public Placement placement() {
        return Placement.SURFACE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(Placement.FACE, Placement.HORIZONTAL_FACING, Placement.TURN);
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
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    /** A wire spool or multimeter does its own thing; anything else opens the panel. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        return stack.getItem() instanceof ElectricalTool
            ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION
            : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (level.isClientSide && FMLEnvironment.dist.isClient()) {
            io.github.bernasdzn.voltaic.client.creative.CreativeSourceScreen.open(pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // ---- electrical ---------------------------------------------------------------------

    @Override
    public Device createDevice(long id, BlockState state) {
        return kind.createDevice(id, kind.defaults());
    }

    @Override
    public int portCount(BlockState state) {
        return kind.portCount();
    }

    /** X of terminal {@code t}'s post on the front panel, model pixels. */
    public double postX(int terminal) {
        if (kind == CreativeKind.THREE_PHASE_SOURCE) {
            // L1, L2, L3, N (terminals 0, 2, 3, 1) left to right seen from the front, where
            // model x runs right to left
            return switch (terminal) {
                case 0 -> 14;
                case 2 -> 10;
                case 3 -> 6;
                default -> 2;
            };
        }
        return terminal == 0 ? 4 : 12;
    }

    @Override
    public double terminalWidth(BlockState state, int terminal) {
        return kind == CreativeKind.THREE_PHASE_SOURCE ? 2 : 3;
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return placement().pixel(state, postX(terminal), POST_Y, POST_TIP_Z);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return terminalAnchor(state, port * 2).add(terminalAnchor(state, port * 2 + 1)).scale(0.5);
    }

    /** Three-phase: L1 red, L2 yellow, L3 white, N blue, as their caps are painted. */
    public static final int TINT_L2 = 0xF2D226, TINT_L3 = 0xE8E8E8;

    @Override
    public int terminalTint(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        if (kind == CreativeKind.THREE_PHASE_SOURCE) {
            return switch (terminal) {
                case 0 -> TINT_POSITIVE;
                case 2 -> TINT_L2;
                case 3 -> TINT_L3;
                default -> TINT_NEGATIVE;
            };
        }
        return ElectricalBlock.super.terminalTint(level, pos, state, terminal);
    }

    @Override
    @Nullable
    public String terminalLabel(BlockState state, int terminal) {
        if (kind == CreativeKind.THREE_PHASE_SOURCE) {
            return switch (terminal) {
                case 0 -> "voltaic.creative.terminal.l1";
                case 2 -> "voltaic.creative.terminal.l2";
                case 3 -> "voltaic.creative.terminal.l3";
                default -> "voltaic.creative.terminal.n";
            };
        }
        return null;
    }

    @Override
    public Class<CreativeSourceBlockEntity> getBlockEntityClass() {
        return CreativeSourceBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CreativeSourceBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.CREATIVE_SOURCE.get();
    }
}
