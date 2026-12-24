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
package io.github.bernasdzn.voltaic.content.fieldcontrol;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.FieldControllerDevice;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.Tunable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A reversing field controller, the master controller of a Ward Leonard drive. Its supply
 * terminals take a steady exciter voltage (a battery, a small dynamo); its output goes to
 * a generator's field. The handle sweeps from full reverse through off to full forward:
 * the output voltage, and with it the generator's voltage and the motor's speed, follows
 * smoothly, and reverses through zero. Hold and drag on it to move the handle. A redstone signal winds the output back towards off: at 15 the drive stops,
 * whichever way it was going.
 */
public class FieldControllerBlock extends Block implements IBE<FieldControllerBlockEntity>, ElectricalBlock,
    PlacedBlock, Tunable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** The handle as the model shows it: 0 full reverse, 2 off, 4 full forward. */
    public static final IntegerProperty HANDLE = IntegerProperty.create("handle", 0, 4);
    /** Notches either side of off. */
    public static final int NOTCHES = 10;
    private static final Placement.ShapeCache SHAPES =
        new Placement.ShapeCache(Placement.HORIZONTAL, new double[] {2.5, 0, 3, 13.5, 16, 13});

    public FieldControllerBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(HANDLE, 2));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HANDLE);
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

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        return getBlockEntityOptional(level, pos).map(be -> Dial.live(Tunable.title("field_controller"), 2 * NOTCHES,
            be.notch() + NOTCHES, i -> notchText(i - NOTCHES))).orElse(null);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        getBlockEntityOptional(level, pos).ifPresent(be -> be.setNotch(step - NOTCHES));
    }

    private static Component notchText(int notch) {
        String key = notch == 0 ? "voltaic.field_controller.off"
            : notch > 0 ? "voltaic.field_controller.forward" : "voltaic.field_controller.reverse";
        return Component.translatable(key, Math.abs(notch * 100 / NOTCHES));
    }

    /** The model step for a handle notch. */
    public static int handleState(int notch) {
        return Math.round((notch + NOTCHES) * 4f / (2 * NOTCHES));
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new FieldControllerDevice(id, 0);
    }

    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return placement().pixel(state, 8, port == 0 ? 8.5 : 5, 13);
    }

    /** Posts on the back of the pillar: supply above, field output below (gen_field_control.py). */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return placement().pixel(state, terminal % 2 == 0 ? 6 : 10, terminal < 2 ? 8.5 : 5, 13);
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return switch (terminal) {
            case 0 -> "voltaic.terminal.supply_pos";
            case 1 -> "voltaic.terminal.supply_neg";
            case 2 -> "voltaic.terminal.field_out_pos";
            default -> "voltaic.terminal.field_out_neg";
        };
    }

    @Override
    public Class<FieldControllerBlockEntity> getBlockEntityClass() {
        return FieldControllerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends FieldControllerBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.FIELD_CONTROLLER.get();
    }
}
