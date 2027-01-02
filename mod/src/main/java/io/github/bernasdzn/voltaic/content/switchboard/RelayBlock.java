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
package io.github.bernasdzn.voltaic.content.switchboard;

import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.Tunable;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.RelayLink;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A relay or contactor on a slate panel: a coil (port 0, the studs at the bottom) that
 * pulls in an armature, and a contact (port 1 line, port 2 load, the studs at the top)
 * that the armature opens or closes. The coil and the contact can be in different
 * circuits, so a small 120 V push-button circuit can switch a 2400 V line, over any length of
 * cable and through unloaded chunks.
 * <p>
 * Hold and drag on it to set the contact: normally open, normally closed, or a cut-out that
 * lets no current back. Sneak-use dresses a contact that overcurrent has welded shut. While the armature is
 * pulled in the relay gives a redstone signal, and a comparator reads the coil current.
 */
public class RelayBlock extends Block implements IBE<RelayBlockEntity>, ElectricalBlock, PlacedBlock,
    Tunable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Floor, wall or ceiling; old saves (which had no face) load as a wall. */
    public static final EnumProperty<AttachFace> FACE = Placement.FACE;
    /** The armature is pulled in. */
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final BooleanProperty NORMALLY_CLOSED = BooleanProperty.create("normally_closed");
    /** The contact opens when current flows back through it, for a dynamo that charges a battery. */
    public static final BooleanProperty CUT_OUT = BooleanProperty.create("cut_out");

    /**
     * @param coilVoltage rated coil voltage, DC
     * @param coilWatts coil power at that voltage
     * @param timeConstant coil L/R, seconds: how long it takes to pull in
     * @param contactRating continuous contact current, amps
     */
    public record Kind(String id, double coilVoltage, double coilWatts, double timeConstant, double contactRating,
                       boolean heavy) {}

    /**
     * A control relay with 10 A contacts, for logic and pilot circuits. Its coil takes the
     * same 120 V DC as the batteries and dynamos, as station control circuits did.
     */
    public static final Kind RELAY = new Kind("relay", 120, 3, 0.02, 10, false);
    /** A 120 V contactor with 100 A contacts, for switching machines. */
    public static final Kind CONTACTOR = new Kind("contactor", 120, 30, 0.05, 100, true);

    private final Kind kind;
    private final Placement.ShapeCache shapes;

    public RelayBlock(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
        this.shapes = kind.heavy() ? new Placement.ShapeCache(Placement.SURFACE, new double[] {1, 0, 6, 15, 16, 16})
            : new Placement.ShapeCache(Placement.SURFACE, new double[] {2, 1, 8, 14, 15, 16});
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.WALL).setValue(POWERED, false)
            .setValue(NORMALLY_CLOSED, false).setValue(CUT_OUT, false));
    }

    public static RelayBlock relay(Properties properties) {
        return new RelayBlock(properties, RELAY);
    }

    public static RelayBlock contactor(Properties properties) {
        return new RelayBlock(properties, CONTACTOR);
    }

    public Kind kind() {
        return kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE, POWERED, NORMALLY_CLOSED, CUT_OUT, Placement.TURN);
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
        return shapes.get(state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        if (!(LevelGrid.get(serverLevel).device(pos) instanceof RelayLink.Coil coil)) {
            return InteractionResult.SUCCESS;
        }
        RelayLink.Contact contact = coil.link().contact();
        if (contact.isWelded()) {
            contact.dress();
            level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.6f, 1.4f);
            player.displayClientMessage(Component.translatable("voltaic.relay.dressed")
                .withStyle(ChatFormatting.GOLD), true);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.SUCCESS;
    }

    /** The contact: open or closed while the coil is dead. A welded one has to be filed apart first. */
    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        return getBlockEntityOptional(level, pos).filter(be -> !be.welded()).map(be -> Dial.onRelease(
            Tunable.title("relay"), 2, state.getValue(CUT_OUT) ? 2 : state.getValue(NORMALLY_CLOSED) ? 1 : 0,
            i -> Component.translatable("voltaic.tuning.relay." + (i == 2 ? "cut_out" : i == 1 ? "nc" : "no")))).orElse(null);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        if (LevelGrid.get(level).device(pos) instanceof RelayLink.Coil coil && !coil.link().contact().isWelded()) {
            coil.link().contact().setNormallyClosed(step == 1);
            coil.link().contact().setCutOut(step == 2);
            level.setBlock(pos, state.setValue(NORMALLY_CLOSED, step == 1).setValue(CUT_OUT, step == 2), Block.UPDATE_ALL);
        }
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(POWERED) ? 15 : 0;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(RelayBlockEntity::comparatorLevel).orElse(0);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Placement placement() {
        return Placement.SURFACE;
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        throw new UnsupportedOperationException("a relay has two devices");
    }

    @Override
    public int auxPortStart(BlockState state) {
        return 1;
    }

    @Override
    public Device[] createDevices(long id, long auxId, BlockState state) {
        RelayLink link = new RelayLink(id, auxId, kind.coilVoltage(), kind.coilWatts(), kind.timeConstant(),
            kind.contactRating(), state.getValue(NORMALLY_CLOSED));
        link.contact().setCutOut(state.getValue(CUT_OUT));
        return new Device[] {link.coil(), link.contact()};
    }

    /** Port 0: the coil posts at the bottom. Ports 1 and 2: the contact's line and load posts at the top. */

    @Override
    public int portCount(BlockState state) {
        return 3;
    }

    /** The coil has its poles; the contact sits in a wire, so it has a line and a load side. */
    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return switch (terminal) {
            case 0 -> "voltaic.terminal.coil_pos";
            case 1 -> "voltaic.terminal.coil_neg";
            case 2 -> "voltaic.wire.terminal.line";
            default -> "voltaic.wire.terminal.load";
        };
    }

    /** The coil has + and -; the contact (ports 1 and 2) is inline: line and load only. */
    @Override
    public boolean hasTerminal(BlockState state, int terminal) {
        return terminal < 2 || terminal % 2 == 0;
    }

    // Terminal posts (art/tools/kit) leave the brass back plate
    // sideways: coil + / - at the bottom, line (left) and load (right) at the top.
    private double postX(boolean left) {
        return kind.heavy() ? (left ? 0 : 16) : (left ? 1 : 15);
    }

    private double coilY() {
        return kind.heavy() ? 2.5 : 3.5;
    }

    private double contactY() {
        return kind.heavy() ? 13.5 : 12.5;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return switch (port) {
            case 0 -> placement().pixel(state, 8, coilY(), 14.5);
            case 1 -> placement().pixel(state, postX(true), contactY(), 14.5);
            default -> placement().pixel(state, postX(false), contactY(), 14.5);
        };
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        if (terminal < 2) {
            return placement().pixel(state, postX(terminal == 0), coilY(), 14.5);
        }
        return portAnchor(state, terminal / 2);
    }

    @Override
    public Class<RelayBlockEntity> getBlockEntityClass() {
        return RelayBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends RelayBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.RELAY.get();
    }
}
