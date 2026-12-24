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
import io.github.bernasdzn.voltaic.guide.Numbers;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.VoltageRegulatorDevice;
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
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A carbon-pile voltage regulator: an automatic voltage regulator for a dynamo or an
 * alternator. Its sense terminals (+ and - at the bottom) go across the machine's output;
 * its pile terminals (at the top) go in series with the machine's field. The sense coil
 * pulls an armature against a spring: when the voltage rises the armature eases the
 * pressure on a stack of carbon discs, their resistance rises, the field weakens and the
 * voltage comes back down. Hold and drag on it to set the voltage it holds.
 * It reads AC (as RMS) and DC alike.
 */
public class VoltageRegulatorBlock extends Block implements IBE<VoltageRegulatorBlockEntity>, ElectricalBlock,
    PlacedBlock, Tunable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<AttachFace> FACE = Placement.FACE;
    /** The voltages it can be set to hold, lowest first. */
    public static final double[] SETPOINTS = {24, 48, 60, 100, 110, 115, 120, 125, 200, 220, 230, 240, 250, 400, 480,
        600, 1000, 2200, 2300, 2400, 2500, 3000};
    public static final double DEFAULT_SETPOINT = 120;
    private static final Placement.ShapeCache SHAPES =
        new Placement.ShapeCache(Placement.SURFACE, new double[] {1, 1, 7.5, 15, 15, 16});

    public VoltageRegulatorBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.WALL));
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
        return getBlockEntityOptional(level, pos).map(be -> Dial.live(Tunable.title("voltage_regulator"),
            SETPOINTS.length - 1, Dial.nearest(SETPOINTS, be.setpoint()),
            i -> Component.literal(Numbers.of(SETPOINTS[i], "V")))).orElse(null);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        getBlockEntityOptional(level, pos).ifPresent(be -> be.setSetpoint(SETPOINTS[step]));
    }

    public static double nextSetpoint(double current, boolean up) {
        if (up) {
            for (double v : SETPOINTS) {
                if (v > current + 1e-6) {
                    return v;
                }
            }
            return SETPOINTS[SETPOINTS.length - 1];
        }
        for (int i = SETPOINTS.length - 1; i >= 0; i--) {
            if (SETPOINTS[i] < current - 1e-6) {
                return SETPOINTS[i];
            }
        }
        return SETPOINTS[0];
    }

    @Override
    public Placement placement() {
        return Placement.SURFACE;
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new VoltageRegulatorDevice(id, DEFAULT_SETPOINT);
    }

    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return placement().pixel(state, 8, port == 0 ? 3.5 : 12.5, 15);
    }

    /** Sense posts low on the backplate, pile posts high (art/tools/create_style/gen_field_control.py). */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return placement().pixel(state, terminal % 2 == 0 ? 1 : 15, terminal < 2 ? 3.5 : 12.5, 15);
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return switch (terminal) {
            case 0 -> "voltaic.terminal.sense_pos";
            case 1 -> "voltaic.terminal.sense_neg";
            case 2 -> "voltaic.terminal.pile_a";
            default -> "voltaic.terminal.pile_b";
        };
    }

    /** The pile is a resistor: either way round. */
    @Override
    public int terminalTint(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return terminal >= 2 ? TINT_INLINE : ElectricalBlock.super.terminalTint(level, pos, state, terminal);
    }

    @Override
    public Class<VoltageRegulatorBlockEntity> getBlockEntityClass() {
        return VoltageRegulatorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends VoltageRegulatorBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.VOLTAGE_REGULATOR.get();
    }
}
