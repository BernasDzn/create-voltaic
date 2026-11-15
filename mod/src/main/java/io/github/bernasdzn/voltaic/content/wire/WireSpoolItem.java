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
package io.github.bernasdzn.voltaic.content.wire;

import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A spool of two-conductor copper cable. Use it on one electrical block, then
 * on another, to string a cable between them. Sneak-use on a block to cut the
 * cables attached to the clicked port; sneak-use in the air to cancel.
 */
public class WireSpoolItem extends Item implements ElectricalTool {
    /** Metres of cable on one spool. */
    public static final double METRES_PER_SPOOL = 8;
    public static final double MAX_SPAN = 24;

    /** Extra length for the sag. */
    public static final double SLACK = 1.04;

    private final Wire.Gauge gauge;

    /** Length of cable needed between two anchors. */
    public static double cableLength(Vec3 a, Vec3 b) {
        return a.distanceTo(b) * SLACK;
    }

    public WireSpoolItem(Properties properties, Wire.Gauge gauge) {
        super(properties);
        this.gauge = gauge;
    }

    public Wire.Gauge gauge() {
        return gauge;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        // clicking any part of a multiblock machine wires its controller
        BlockPos pos = MachineFrameBlock.resolve(level, context.getClickedPos());
        BlockState state = level.getBlockState(pos);
        Player player = context.getPlayer();
        if (!(state.getBlock() instanceof ElectricalBlock block) || player == null) {
            return InteractionResult.PASS;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = context.getItemInHand();
        LevelGrid grid = LevelGrid.get(serverLevel);
        int term = block.terminalAt(level, state, pos, context.getClickLocation());

        if (player.isShiftKeyDown()) {
            cut(serverLevel, grid, pos, term, player);
            clearSelection(stack);
            return InteractionResult.SUCCESS;
        }

        CompoundTag selection = selection(stack);
        if (selection == null || !selection.getString("Dim").equals(level.dimension().location().toString())) {
            CompoundTag tag = new CompoundTag();
            tag.putLong("Pos", pos.asLong());
            tag.putInt("Term", term);
            tag.putString("Dim", level.dimension().location().toString());
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            grid.ensureDevice(pos, state);
            message(player, Component.translatable("voltaic.wire.first_end", terminalName(level, pos, state, block, term)),
                ChatFormatting.GRAY);
            level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.6f, 1.4f);
            return InteractionResult.SUCCESS;
        }

        BlockPos from = BlockPos.of(selection.getLong("Pos"));
        int fromTerm = selection.getInt("Term");
        BlockState fromState = level.getBlockState(from);
        clearSelection(stack);
        if (from.equals(pos) && fromTerm == term) {
            message(player, Component.translatable("voltaic.wire.cancelled"), ChatFormatting.GRAY);
            return InteractionResult.SUCCESS;
        }
        if (!(fromState.getBlock() instanceof ElectricalBlock fromBlock)) {
            message(player, Component.translatable("voltaic.wire.first_end_gone"), ChatFormatting.RED);
            return InteractionResult.FAIL;
        }
        Vec3 a = Vec3.atLowerCornerOf(from).add(fromBlock.terminalAnchor(level, from, fromState, fromTerm));
        Vec3 b = Vec3.atLowerCornerOf(pos).add(block.terminalAnchor(level, pos, state, term));
        double length = cableLength(a, b);
        if (length > MAX_SPAN) {
            message(player, Component.translatable("voltaic.wire.too_long", (int) MAX_SPAN), ChatFormatting.RED);
            return InteractionResult.FAIL;
        }
        if (grid.findCable(from, fromTerm, pos, term) != null) {
            message(player, Component.translatable("voltaic.wire.already_connected"), ChatFormatting.RED);
            return InteractionResult.FAIL;
        }
        int cost = VoltaicItems.spoolsFor(length);
        if (!player.getAbilities().instabuild && stack.getCount() < cost) {
            message(player, Component.translatable("voltaic.wire.not_enough", cost), ChatFormatting.RED);
            return InteractionResult.FAIL;
        }
        grid.ensureDevice(from, fromState);
        grid.ensureDevice(pos, state);
        grid.connect(from, fromTerm, pos, term, gauge, length);
        if (!player.getAbilities().instabuild) {
            stack.shrink(cost);
        }
        level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8f, 1.0f);
        message(player, Component.translatable("voltaic.wire.connected",
            String.format(Locale.ROOT, "%.1f", length)), ChatFormatting.GREEN);
        return InteractionResult.SUCCESS;
    }

    private static void cut(ServerLevel level, LevelGrid grid, BlockPos pos, int term, Player player) {
        int cut = 0;
        for (CableLink c : grid.cablesAt(pos)) {
            if (!c.endsAt(pos.asLong(), term) || c.busbar()) {
                continue;
            }
            grid.disconnect(c);
            if (!player.getAbilities().instabuild) {
                Block.popResource(level, pos, new ItemStack(VoltaicItems.spool(c.gauge()),
                    VoltaicItems.spoolsFor(c.length())));
            }
            cut++;
        }
        if (cut > 0) {
            level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.8f, 1.2f);
            message(player, Component.translatable("voltaic.wire.cut", cut), ChatFormatting.GRAY);
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && selection(stack) != null) {
            clearSelection(stack);
            if (!level.isClientSide) {
                message(player, Component.translatable("voltaic.wire.cancelled"), ChatFormatting.GRAY);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return super.use(level, player, hand);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return selection(stack) != null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("voltaic.wire.tooltip.gauge",
            String.format(Locale.ROOT, "%.1f", gauge.crossSectionMm2), (int) gauge.ampacity)
            .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("voltaic.wire.tooltip.length", (int) METRES_PER_SPOOL)
            .withStyle(ChatFormatting.DARK_GRAY));
    }

    /** How a terminal is shown to the player: "+" or "-", with the port number on multi-port blocks. */
    public static Component terminalName(BlockGetter level, BlockPos pos, BlockState state, ElectricalBlock block,
                                         int term) {
        String pole = term % 2 == 0 ? "+" : "\u2212";
        String label = block.terminalLabel(level, pos, state, term);
        if (label != null) {
            return label.startsWith("voltaic.") ? Component.translatable(label) : Component.literal(label);
        }
        if (block.inlineTerminal(level, pos, state, term)) {
            // an inline device: its terminals are line and load
            return Component.translatable(term / 2 == 0 ? "voltaic.wire.terminal.line" : "voltaic.wire.terminal.load");
        }
        if (block.portCount(level, pos, state) > 1) {
            return Component.translatable("voltaic.wire.terminal.port", pole, term / 2 + 1);
        }
        return Component.literal(pole);
    }

    /** The first end stored on a spool (keys Pos, Term, Dim), or null. */
    @Nullable
    public static CompoundTag selection(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return null;
        }
        CompoundTag tag = data.copyTag();
        return tag.contains("Pos") && tag.contains("Term") ? tag : null;
    }

    private static void clearSelection(ItemStack stack) {
        stack.remove(DataComponents.CUSTOM_DATA);
    }

    private static void message(Player player, Component text, ChatFormatting color) {
        player.displayClientMessage(text.copy().withStyle(color), true);
    }
}
