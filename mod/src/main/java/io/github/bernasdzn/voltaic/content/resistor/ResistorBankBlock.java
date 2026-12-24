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
package io.github.bernasdzn.voltaic.content.resistor;

import io.github.bernasdzn.voltaic.guide.Numbers;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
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

/**
 * A cast-iron grid resistor wired in series: a load bank, a current limiter, or a
 * rheostat for a motor's speed. Hold and drag on it to pick the resistance;
 * a redstone signal shorts out sections of the grid, down to almost nothing at 15.
 */
public class ResistorBankBlock extends Block implements IBE<ResistorBankBlockEntity>, ElectricalBlock, PlacedBlock,
    Tunable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty HOT = BooleanProperty.create("hot");

    /** Settings in ohms, lowest first. */
    public static final double[] SETTINGS = {0.5, 1, 2, 5, 10, 20, 50, 100};
    public static final double DEFAULT_RESISTANCE = 5;
    /** What's left at full redstone signal: the grid's leads and contacts. */
    public static final double MIN_RESISTANCE = 0.01;

    public ResistorBankBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(HOT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HOT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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
        return getBlockEntityOptional(level, pos).map(be -> Dial.onRelease(Tunable.title("resistor_bank"),
            SETTINGS.length - 1, Dial.nearest(SETTINGS, be.setting()),
            i -> Component.literal(Numbers.of(SETTINGS[i], "\u03a9")))).orElse(null);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        getBlockEntityOptional(level, pos).ifPresent(be -> be.setSetting(SETTINGS[step]));
    }

    public static double nextSetting(double current) {
        for (double r : SETTINGS) {
            if (r > current + 1e-9) {
                return r;
            }
        }
        return SETTINGS[0];
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new ResistorDevice(id, DEFAULT_RESISTANCE, true);
    }


    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    /** An inline device: line and load terminals only. */
    @Override
    public boolean hasTerminal(BlockState state, int terminal) {
        return terminal % 2 == 0;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        // the two brass posts on the bakelite strip on the lid (art/tools/create_style/gen_andesite.py)
        return Placement.HORIZONTAL.pixel(state, port == 0 ? 5 : 11, 18.75, 8);
    }

    /** A metal frame round its windings: its earth terminal is on the side of the base, at the back. */
    @Override
    public double frameRating(BlockState state) {
        return 240;
    }

    @Override
    public Vec3 frameAnchor(BlockState state) {
        return Placement.HORIZONTAL.pixel(state, 0, 1, 13);
    }

    @Override
    public Class<ResistorBankBlockEntity> getBlockEntityClass() {
        return ResistorBankBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ResistorBankBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.RESISTOR_BANK.get();
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }
}
