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
package io.github.bernasdzn.voltaic.content.alternator;

import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.multiblock.MultiblockController;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.AlternatorDevice;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import io.github.bernasdzn.voltaic.util.Facing;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A three-phase alternator, 3 wide, 3 tall and 2 deep, driven through a shaft into
 * the middle of its front face like the station dynamo. It generates 2400 V AC
 * at 50 Hz when turned at 128 RPM, up to 40 kVA: high enough to send power
 * across the map on a medium cable, with a transformer at the far end to bring
 * it down to 240 V. Its frequency follows the shaft, so alternators feeding one
 * grid must turn at the same speed; parallel them through a circuit breaker
 * when the synchroscope reads in step. Use the controller with an empty hand
 * (sneaking) to set the field excitation, which trims the voltage and the
 * reactive power it supplies.
 */
public class AlternatorBlock extends HorizontalKineticBlock
    implements IBE<AlternatorBlockEntity>, ElectricalBlock, MultiblockController {
    public static final double RATED_VOLTAGE = 2400;
    public static final double RATED_VA = 40_000;
    public static final double RATED_RPM = 128;
    public static final double RATED_HZ = 50;
    /** Field excitation settings, as a fraction of rated. */
    public static final double[] EXCITATIONS = {0.8, 0.9, 1.0, 1.1, 1.2};

    private static final List<int[]> FRAMES = new ArrayList<>();

    static {
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = 0; z <= 1; z++) {
                    if (x != 0 || y != 0 || z != 0) {
                        FRAMES.add(new int[] {x, y, z});
                    }
                }
            }
        }
    }

    public AlternatorBlock(Properties properties) {
        super(properties);
    }

    @Override
    public List<int[]> frameOffsets() {
        return FRAMES;
    }

    @Override
    public Direction facing(BlockState state) {
        return state.getValue(HORIZONTAL_FACING);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // the shaft side faces the player; the machine fills the 3 x 3 x 2 space around and behind
        Direction facing = context.getHorizontalDirection().getOpposite();
        if (!hasRoom(context.getLevel(), context.getClickedPos(), facing)) {
            return null;
        }
        return defaultBlockState().setValue(HORIZONTAL_FACING, facing);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
                            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            placeFrames(level, pos, state.getValue(HORIZONTAL_FACING), VoltaicBlocks.MACHINE_FRAME.get());
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            removeFrames(level, pos, state.getValue(HORIZONTAL_FACING));
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(HORIZONTAL_FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face == state.getValue(HORIZONTAL_FACING);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new AlternatorDevice(id, RATED_VOLTAGE, RATED_VA, RATED_RPM, RATED_HZ);
    }

    /** Port 0 is the line; port 1 the rotor field, F+ and F-, on the slip-ring box behind. */
    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        // between the two line terminals on the terminal box lid, or the two field posts
        return port == 1 ? Facing.pixel(8, 30.5, 25.75, state.getValue(HORIZONTAL_FACING))
            : Facing.pixel(8, 31.25, 22, state.getValue(HORIZONTAL_FACING));
    }

    /** The brass terminal posts on porcelain bushings on the terminal box lid; + at the lower model X. */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        Direction facing = state.getValue(HORIZONTAL_FACING);
        if (terminal >= 2) {
            return Facing.pixel(terminal == 2 ? 5.5 : 10.5, 30.5, 25.75, facing);
        }
        return Facing.pixel(terminal == 0 ? 5.5 : 10.5, 31.75, 22, facing);
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return switch (terminal) {
            case 0 -> "voltaic.terminal.line_a";
            case 1 -> "voltaic.terminal.line_b";
            case 2 -> "voltaic.terminal.field_pos";
            default -> "voltaic.terminal.field_neg";
        };
    }

    /** A metal frame round its windings: its earth terminal is on the left side of the bedplate, towards the back. */
    @Override
    public double frameRating(BlockState state) {
        return RATED_VOLTAGE;
    }

    @Override
    public Vec3 frameAnchor(BlockState state) {
        return Facing.pixel(-15.5, -15, 24, state.getValue(HORIZONTAL_FACING));
    }

    @Override
    public Class<AlternatorBlockEntity> getBlockEntityClass() {
        return AlternatorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends AlternatorBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.ALTERNATOR.get();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /**
     * Sneak-use steps the field rheostat between the shaft exciter and the rotor. With the
     * field terminals wired out (to a voltage regulator, say) the exciter is off the rotor.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel
            && LevelGrid.get(serverLevel).device(pos) instanceof AlternatorDevice alt) {
            if (!alt.isSelfExcited()) {
                player.displayClientMessage(Component.translatable("voltaic.dc_machine.field_wired_out")
                    .withStyle(ChatFormatting.GRAY), true);
                return InteractionResult.SUCCESS;
            }
            double next = EXCITATIONS[0];
            for (int i = 0; i < EXCITATIONS.length; i++) {
                if (Math.abs(EXCITATIONS[i] - alt.excitation()) < 1e-6) {
                    next = EXCITATIONS[(i + 1) % EXCITATIONS.length];
                }
            }
            alt.setExcitation(next);
            level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4f, 1.2f);
            player.displayClientMessage(Component.translatable("voltaic.alternator.excitation",
                Math.round(next * 100)).withStyle(ChatFormatting.GOLD), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** The wrench turns the whole machine a quarter, if it has room; sneak-wrench picks it up. */
    @Override
    public net.minecraft.world.InteractionResult onWrenched(BlockState state,
                                                           net.minecraft.world.item.context.UseOnContext context) {
        return wrenchTurn(state, context);
    }
}
