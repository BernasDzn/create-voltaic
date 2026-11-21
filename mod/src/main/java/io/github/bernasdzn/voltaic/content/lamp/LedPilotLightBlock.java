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
package io.github.bernasdzn.voltaic.content.lamp;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.LedDevice;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import java.util.Locale;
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
import net.minecraft.world.item.DyeItem;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An LED pilot light: a panel indicator that lights the moment current flows and goes dark the
 * moment it stops, with no filament to warm or cool. Inside are a dropping resistor, a small
 * bridge rectifier and the LED (see {@link LedDevice}), so it works either way round and on AC.
 *
 * <p>Mounts on walls, floors and ceilings ({@link Placement#SURFACE}). Using it with an empty hand
 * steps its rated voltage (the dropping resistor) through {@link #RATINGS}; a dye changes the lens;
 * a fresh pilot light on a burnt one swaps the insert and keeps the wires.
 */
public class LedPilotLightBlock extends Block implements IBE<LedPilotLightBlockEntity>, ElectricalBlock, PlacedBlock {
    /** Supplies the dropping resistor can be picked for, volts. */
    public static final double[] RATINGS = {6, 12, 24, 48, 120, 240};
    /** 120 V: the grid's lamp and relay voltage. */
    public static final int DEFAULT_RATING = 4;

    public static final DirectionProperty FACING = Placement.HORIZONTAL_FACING;
    public static final EnumProperty<AttachFace> FACE = Placement.FACE;
    public static final EnumProperty<LedColour> COLOR = EnumProperty.create("color", LedColour.class);
    public static final IntegerProperty RATING = IntegerProperty.create("rating", 0, RATINGS.length - 1);
    public static final BooleanProperty LIT = BooleanProperty.create("lit");
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 15);
    public static final BooleanProperty BURNT = BooleanProperty.create("burnt");

    private static final Placement.ShapeCache SHAPES =
        new Placement.ShapeCache(Placement.SURFACE, new double[] {2, 3, 10, 14, 13, 16});

    public LedPilotLightBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.WALL)
            .setValue(COLOR, LedColour.RED).setValue(RATING, DEFAULT_RATING).setValue(LIT, false)
            .setValue(LIGHT, 0).setValue(BURNT, false));
    }

    public static double ratedVoltage(BlockState state) {
        return RATINGS[state.getValue(RATING)];
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE, COLOR, RATING, LIT, LIGHT, BURNT);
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
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (stack.getItem() instanceof DyeItem dye) {
            LedColour colour = LedColour.fromDye(dye.getDyeColor());
            if (colour == null || colour == state.getValue(COLOR)) {
                return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
            }
            // a new lens means a new LED of that colour: a fresh insert, with its own forward drop
            swapInsert(level, pos, state.setValue(COLOR, colour).setValue(BURNT, false), player, stack);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.is(asItem()) && state.getValue(BURNT)) {
            swapInsert(level, pos, state.setValue(BURNT, false), player, stack);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    private void swapInsert(Level level, BlockPos pos, BlockState fresh, Player player, ItemStack used) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        fresh = fresh.setValue(LIT, false).setValue(LIGHT, 0);
        level.setBlock(pos, fresh, Block.UPDATE_ALL);
        LevelGrid.get(serverLevel).replaceDevice(createDevice(pos.asLong(), fresh));
        level.playSound(null, pos, SoundEvents.LANTERN_PLACE, SoundSource.BLOCKS, 0.6f, 1.6f);
        if (!player.getAbilities().instabuild) {
            used.shrink(1);
        }
    }

    /** An empty hand steps the rated voltage, i.e. fits the dropping resistor for another supply. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel) {
            int step = player.isShiftKeyDown() ? RATINGS.length - 1 : 1;
            BlockState next = state.setValue(RATING, (state.getValue(RATING) + step) % RATINGS.length);
            level.setBlock(pos, next, Block.UPDATE_ALL);
            if (LevelGrid.get(serverLevel).device(pos) instanceof LedDevice led) {
                led.setRatedVoltage(ratedVoltage(next));
            }
            level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.3f, 1.8f);
            player.displayClientMessage(Component.translatable("voltaic.led.rating",
                String.format(Locale.ROOT, "%.0f", ratedVoltage(next))).withStyle(ChatFormatting.GOLD), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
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
        return new LedDevice(id, ratedVoltage(state), state.getValue(COLOR).device(), state.getValue(BURNT));
    }

    /** + on the post leaving the plate's low-x side, - on the other (art/tools/create_style/gen_led.py). */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return terminal % 2 == 0 ? placement().pixel(state, 2, 8, 15) : placement().pixel(state, 14, 8, 15);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return placement().pixel(state, 8, 8, 15);
    }

    @Override
    public Class<LedPilotLightBlockEntity> getBlockEntityClass() {
        return LedPilotLightBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends LedPilotLightBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.LED_PILOT_LIGHT.get();
    }
}
