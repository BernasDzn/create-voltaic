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
package io.github.bernasdzn.voltaic.content.transformer;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.multiblock.MultiblockController;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.TransformerDevice;
import io.github.bernasdzn.voltaic.util.Facing;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * An oil-filled power transformer, 2 x 2 x 2: 2400 V on the tall bushings
 * (port 0), 240 V on the short ones at the front (port 1), 25 kVA. It works
 * either way round, so the same machine steps an alternator's 2.4 kV down for a
 * factory or steps 240 V up for a long line. Twenty times the voltage is a
 * twentieth of the current and a four-hundredth of the cable loss. Use the tap
 * changer on the front to trim the low-voltage side by 5% a step. It only works
 * on AC.
 */
public class PowerTransformerBlock extends Block
    implements IBE<PowerTransformerBlockEntity>, ElectricalBlock, MultiblockController,
    com.simibubi.create.content.equipment.wrench.IWrenchable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Tap changer position 0..4; 2 is the nominal ratio. */
    public static final IntegerProperty TAP = IntegerProperty.create("tap", 0, 4);
    public static final BooleanProperty HOT = BooleanProperty.create("hot");
    public static final double HIGH_VOLTAGE = 2400;
    public static final double LOW_VOLTAGE = 240;
    public static final double RATED_VA = 25_000;
    public static final double RATED_HZ = 50;

    private static final List<int[]> FRAMES = new ArrayList<>();

    static {
        for (int x = 0; x <= 1; x++) {
            for (int y = 0; y <= 1; y++) {
                for (int z = 0; z <= 1; z++) {
                    if (x != 0 || y != 0 || z != 0) {
                        FRAMES.add(new int[] {x, y, z});
                    }
                }
            }
        }
    }

    public PowerTransformerBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(TAP, 2)
            .setValue(HOT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TAP, HOT);
    }

    @Override
    public List<int[]> frameOffsets() {
        return FRAMES;
    }

    @Override
    public Direction facing(BlockState state) {
        return state.getValue(FACING);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        if (!hasRoom(context.getLevel(), context.getClickedPos(), facing)) {
            return null;
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
                            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            placeFrames(level, pos, state.getValue(FACING), VoltaicBlocks.MACHINE_FRAME.get());
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            removeFrames(level, pos, state.getValue(FACING));
        }
        IBE.onRemove(state, level, pos, newState);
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
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** Turns the tap changer one step: up, or down when sneaking. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        int tap = state.getValue(TAP) + (player.isShiftKeyDown() ? -1 : 1);
        if (tap < 0 || tap > 4) {
            return InteractionResult.FAIL;
        }
        if (level instanceof ServerLevel serverLevel) {
            level.setBlock(pos, state.setValue(TAP, tap), Block.UPDATE_ALL);
            if (LevelGrid.get(serverLevel).device(pos) instanceof TransformerDevice t) {
                t.setTap(tap - 2);
            }
            level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8f, 0.8f + 0.1f * tap);
            player.displayClientMessage(Component.translatable("voltaic.transformer.tap",
                String.format("%+d%%", (tap - 2) * 5)).withStyle(ChatFormatting.GOLD), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        TransformerDevice t = new TransformerDevice(id, HIGH_VOLTAGE, LOW_VOLTAGE, RATED_VA, RATED_HZ);
        t.setTap(state.getValue(TAP) - 2);
        return t;
    }

    /** The tall HV bushings stand mid-lid (model z 14), the short LV ones near the front (z 6.75). */
    private static final double HV_TOP = 32, LV_TOP = 28, HV_Z = 14, LV_Z = 6.75;

    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    /** The two windings by their voltage. */
    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return switch (terminal) {
            case 0 -> "voltaic.terminal.high_pos";
            case 1 -> "voltaic.terminal.high_neg";
            case 2 -> "voltaic.terminal.low_pos";
            default -> "voltaic.terminal.low_neg";
        };
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        Direction facing = state.getValue(FACING);
        return port == 0 ? Facing.pixel(16, HV_TOP, HV_Z, facing) : Facing.pixel(16, LV_TOP, LV_Z, facing);
    }

    /** Each winding has a + bushing at model x 12.5 and a - bushing at x 19.5 (art/tools/create_style/gen_iron.py). */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        Direction facing = state.getValue(FACING);
        double x = terminal % 2 == 0 ? 12.5 : 19.5;
        return terminal / 2 == 0 ? Facing.pixel(x, HV_TOP, HV_Z, facing) : Facing.pixel(x, LV_TOP, LV_Z, facing);
    }

    /** A metal frame round its windings: its earth terminal is on the end of the front skid. */
    @Override
    public double frameRating(BlockState state) {
        return HIGH_VOLTAGE;
    }

    @Override
    public Vec3 frameAnchor(BlockState state) {
        return Facing.pixel(0.5, 1, 6.5, state.getValue(FACING));
    }

    @Override
    public Class<PowerTransformerBlockEntity> getBlockEntityClass() {
        return PowerTransformerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends PowerTransformerBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.POWER_TRANSFORMER.get();
    }

    /** The wrench turns the whole machine a quarter, if it has room; sneak-wrench picks it up. */
    @Override
    public net.minecraft.world.InteractionResult onWrenched(BlockState state,
                                                           net.minecraft.world.item.context.UseOnContext context) {
        return wrenchTurn(state, context);
    }
}
