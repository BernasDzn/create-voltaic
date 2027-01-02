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

import com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.Tunable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.context.UseOnContext;
import org.jetbrains.annotations.Nullable;
import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.BusBlock;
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
 * <p>Every pin of the design is a terminal post standing where the pin was drawn, as many of
 * each kind as the design has: VCC (red cap), GND (black), IN (blue) and OUT (yellow). Wires go
 * on the posts. Pin voltages are measured from the board's first GND pin. Toggle switches,
 * push buttons and knobs on the board are worked by hand: use the part itself, and hold and drag
 * on a knob to turn it. The comparator reads the first OUT pin as a fraction of the
 * supply.
 *
 * <p>On a backplane, or anywhere with a bus at its back, the pins that have a name another board there uses too are
 * plugged into it instead (see {@link io.github.bernasdzn.voltaic.grid.Buses}).
 *
 * <p>A click with one of Create's casings covers the board (see {@link BoardCover}): only what
 * a hand or an eye needs still shows, and its wires leave through the back.
 */
public class CircuitBoardBlock extends Block implements IBE<CircuitBoardBlockEntity>, ElectricalBlock, PlacedBlock,
    SpecialBlockItemRequirement, Tunable, BusBlock {
    public static final DirectionProperty FACING = Placement.HORIZONTAL_FACING;
    public static final EnumProperty<AttachFace> FACE = Placement.FACE;
    public static final EnumProperty<BoardCover> COVER = EnumProperty.create("cover", BoardCover.class);

    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.SURFACE_FLAT,
        new double[] {0, 0, 0, 16, BoardLayout.PLATE_TOP, 16});
    private static final Placement.ShapeCache COVERED_SHAPES = new Placement.ShapeCache(Placement.SURFACE_FLAT,
        new double[] {0, 0, 0, 16, PanelLayout.FRAME, 16});

    public CircuitBoardBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.FLOOR)
            .setValue(COVER, BoardCover.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE, COVER, Placement.TURN);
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
        return (isCovered(state) ? COVERED_SHAPES : SHAPES).get(state);
    }

    public static boolean isCovered(BlockState state) {
        return state.hasProperty(COVER) && state.getValue(COVER) != BoardCover.NONE;
    }

    /** The wrench takes a cover off before it turns the board. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (!isCovered(state)) {
            return PlacedBlock.super.onWrenched(state, context);
        }
        cover(state, context.getLevel(), context.getClickedPos(), BoardCover.NONE);
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    private static void cover(BlockState state, Level level, BlockPos pos, BoardCover cover) {
        if (!level.isClientSide) {
            level.setBlock(pos, state.setValue(COVER, cover), Block.UPDATE_CLIENTS);
            level.playSound(null, pos, cover == BoardCover.NONE ? SoundEvents.WOOD_BREAK : SoundEvents.WOOD_PLACE,
                SoundSource.BLOCKS, 0.6f, 1.2f);
        }
    }

    // ---- hands ------------------------------------------------------------------------

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        BoardCover cover = BoardCover.of(stack);
        if (cover != BoardCover.NONE && cover != state.getValue(COVER)) {
            cover(state, level, pos, cover);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level.getBlockEntity(pos) instanceof CircuitBoardBlockEntity be && be.replacePart(player, stack, hit.getLocation())) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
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

    /** The knobs on the board, by part index. */
    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        return getBlockEntityOptional(level, pos).map(be -> be.dial(part)).orElse(null);
    }

    @Override
    public Dial dialAt(BlockState state, Level level, BlockPos pos, Vec3 hit) {
        return getBlockEntityOptional(level, pos).map(be -> be.dial(be.controlAt(hit))).orElse(null);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        getBlockEntityOptional(level, pos).ifPresent(be -> be.turn(part, step));
    }

    @Override
    public void preview(BlockState state, Level level, BlockPos pos, int part, int step) {
        getBlockEntityOptional(level, pos).ifPresent(be -> be.turn(part, step));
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

    /**
     * The board has no item of its own: a schematicannon prints it from a working card with the
     * same parts in the same places. A creative crate supplies any card.
     */
    @Override
    public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity be) {
        if (be instanceof CircuitBoardBlockEntity board && !board.card().isEmpty()) {
            return new ItemRequirement(new CardRequirement(board.card().copyWithCount(1)));
        }
        return ItemRequirement.INVALID;
    }

    /** A card made in the line carries its test report and how well it was made, so only the drawing counts. */
    private static final class CardRequirement extends ItemRequirement.StackRequirement {
        @Nullable
        private final BoardDesign design;

        CardRequirement(ItemStack card) {
            super(card, ItemRequirement.ItemUseType.CONSUME);
            design = CircuitCardItem.design(card);
        }

        @Override
        public boolean matches(ItemStack other) {
            if (!CircuitCardItem.isCard(other) || !CircuitCardItem.works(other)) {
                return false;
            }
            BoardDesign its = CircuitCardItem.design(other);
            return its == null || design == null ? its == design : its.sameLayout(design);
        }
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

    // ---- the bus at its back ----------------------------------------------------------------

    /** The side it lies on. */
    public static Direction back(BlockState state) {
        return switch (state.getValue(FACE)) {
            case FLOOR -> Direction.DOWN;
            case CEILING -> Direction.UP;
            case WALL -> state.getValue(FACING).getOpposite();
        };
    }

    @Override
    public boolean busAt(BlockState state, Direction side) {
        return side == back(state);
    }

    // ---- grid ----------------------------------------------------------------------------

    @Override
    public Device createDevice(long id, BlockState state) {
        return new BoardDevice(id, new BoardDesign(), false); // until the card arrives: an open circuit
    }

    /*
     * Terminals: one per pin of the board's design, in the design's pin order, on the pin's
     * post. Without a block entity to ask (or before its card arrives), none.
     */

    @org.jetbrains.annotations.Nullable
    private static BoardDesign designAt(BlockGetter level, BlockPos pos) {
        return level != null && level.getBlockEntity(pos) instanceof CircuitBoardBlockEntity be ? be.design() : null;
    }

    @org.jetbrains.annotations.Nullable
    private static BoardDesign.Pin pinAt(BlockGetter level, BlockPos pos, int terminal) {
        BoardDesign d = designAt(level, pos);
        return d == null || terminal < 0 || terminal >= d.pins().size() ? null : d.pins().get(terminal);
    }

    @Override
    public int portCount(BlockState state) {
        return 1;
    }

    @Override
    public boolean hasTerminal(BlockState state, int terminal) {
        return false;
    }

    @Override
    public int terminalCount(BlockGetter level, BlockPos pos, BlockState state) {
        BoardDesign d = designAt(level, pos);
        return d == null ? 0 : d.pins().size();
    }

    @Override
    public int portCount(BlockGetter level, BlockPos pos, BlockState state) {
        return (terminalCount(level, pos, state) + 1) / 2;
    }

    @Override
    public boolean hasTerminal(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return pinAt(level, pos, terminal) != null
            && !(level.getBlockEntity(pos) instanceof CircuitBoardBlockEntity be && be.pinPlugged(terminal));
    }

    @Override
    public boolean inlineTerminal(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return false;
    }

    /** Height the wires of a covered board meet it at: its back, so none crosses the front. */
    private static final double COVERED_PIN = 0.2;

    /** Pins may stand on neighbouring grid points, a pixel apart. */
    @Override
    public double terminalWidth(BlockState state, int terminal) {
        return 1;
    }

    @Override
    public double terminalHeight(BlockState state) {
        return isCovered(state) ? 1 : BoardLayout.PIN_TOP - BoardLayout.PLATE_TOP;
    }

    @Override
    public net.minecraft.core.Direction terminalDirection(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        Vec3 up = placement().pixel(state, 0, 16, 0).subtract(placement().pixel(state, 0, 0, 0));
        return net.minecraft.core.Direction.getNearest(up.x, up.y, up.z);
    }

    @Override
    public Vec3 terminalAnchor(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        BoardDesign.Pin pin = pinAt(level, pos, terminal);
        if (pin == null) {
            return placement().pixel(state, 8, BoardLayout.PLATE_TOP, 8);
        }
        return placement().pixel(state, BoardLayout.x(pin.x()), isCovered(state) ? COVERED_PIN : BoardLayout.PIN_TOP,
            BoardLayout.z(pin.y()));
    }

    @Override
    public String terminalLabel(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        BoardDesign.Pin pin = pinAt(level, pos, terminal);
        return pin == null ? "?" : pin.title();
    }

    @Override
    public int terminalTint(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        BoardDesign.Pin pin = pinAt(level, pos, terminal);
        if (pin == null) {
            return TINT_INLINE;
        }
        return switch (pin.kind()) {
            case VCC -> TINT_POSITIVE;
            case GND -> TINT_NEGATIVE;
            case IN -> 0x55DDDD;
            case OUT -> TINT_INLINE;
            case AERIAL -> 0xD9A441; // brass aerial post
            case EARTH -> 0x6E9E4A;  // green-yellow earth
        };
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
