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
package io.github.bernasdzn.voltaic.content.board;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import java.util.List;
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
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A finished circuit board, laid in the world as a thin plate on a floor, wall or ceiling.
 * Use a circuit card on any face to lay it down; break it (or sneak-wrench it) to get the
 * card back, with whatever happened to it. The board runs exactly as it was made.
 *
 * <p>Wires go on the terminal strip along its near edge: VCC (red), GND (blue), then signal
 * pins 1 to 4 (brass), left to right as you face it. Pins are measured from the board's GND.
 * Toggle switches, push buttons and potentiometers on the board are worked by hand: use the
 * part itself (sneak to turn a potentiometer back). The comparator reads signal pin 1 as a
 * fraction of the supply.
 */
public class CircuitBoardBlock extends Block implements IBE<CircuitBoardBlockEntity>, ElectricalBlock, PlacedBlock {
    public static final DirectionProperty FACING = Placement.HORIZONTAL_FACING;
    public static final EnumProperty<AttachFace> FACE = Placement.FACE;

    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.SURFACE_FLAT,
        new double[] {0, 0, 0, 16, 1.5, 16},
        new double[] {0.5, 0, 0.5, 15.5, BoardLayout.POST_TOP, 3.5});

    public CircuitBoardBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.FLOOR));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE);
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
    public Placement placement() {
        return Placement.SURFACE_FLAT;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state);
    }

    // ---- hands ------------------------------------------------------------------------

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        return getBlockEntityOptional(level, pos)
            .map(be -> be.use(player, hit.getLocation()))
            .orElse(InteractionResult.PASS);
    }

    // ---- the card inside -----------------------------------------------------------------

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        BlockEntity be = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if (be instanceof CircuitBoardBlockEntity board && !board.card().isEmpty()) {
            return List.of(board.card().copy());
        }
        return List.of();
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(pos) instanceof CircuitBoardBlockEntity board ? board.card().copy() : ItemStack.EMPTY;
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
        return getBlockEntityOptional(level, pos).map(CircuitBoardBlockEntity::comparatorLevel).orElse(0);
    }

    // ---- grid ----------------------------------------------------------------------------

    @Override
    public Device createDevice(long id, BlockState state) {
        return new BoardDevice(id, new BoardDesign(), false); // until the card arrives: an open circuit
    }

    @Override
    public int portCount(BlockState state) {
        return BoardDevice.PORTS;
    }

    /** VCC and GND, then one terminal per signal pin: the returns are the board's ground. */
    @Override
    public boolean hasTerminal(BlockState state, int terminal) {
        return BoardLayout.postOf(terminal) >= 0;
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        int post = BoardLayout.postOf(terminal);
        if (post < 0) {
            post = 1; // an old card frame's return wire: it lands on GND, where it now belongs
        }
        return placement().pixel(state, BoardLayout.POST_X[post], BoardLayout.POST_TOP, BoardLayout.POST_Z);
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return switch (BoardLayout.postOf(terminal)) {
            case 0 -> "voltaic.board.terminal.vcc";
            case 1 -> "voltaic.board.terminal.gnd";
            case 2 -> "voltaic.board.terminal.pin1";
            case 3 -> "voltaic.board.terminal.pin2";
            case 4 -> "voltaic.board.terminal.pin3";
            case 5 -> "voltaic.board.terminal.pin4";
            default -> "voltaic.board.terminal.gnd";
        };
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return terminalAnchor(state, port * 2);
    }

    @Override
    public Class<CircuitBoardBlockEntity> getBlockEntityClass() {
        return CircuitBoardBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CircuitBoardBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.CIRCUIT_BOARD.get();
    }
}
