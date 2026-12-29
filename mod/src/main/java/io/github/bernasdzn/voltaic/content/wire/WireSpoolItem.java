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

import com.simibubi.create.AllSoundEvents;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.railway.CatenaryBracketBlock;
import io.github.bernasdzn.voltaic.content.railway.GuidewayConnectorBlock;
import io.github.bernasdzn.voltaic.content.railway.GuidewayStationBlock;
import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.TerminalTool;
import io.github.bernasdzn.voltaic.grid.WireGeometry;
import io.github.bernasdzn.voltaic.network.TerminalUsePayload;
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
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

/**
 * A spool of two-conductor copper cable. Use it on one electrical block, then
 * on another, to string a cable between them. Sneak-use on a block to cut the
 * cables attached to the clicked port; sneak-use in the air to cancel.
 */
public class WireSpoolItem extends Item implements TerminalTool {
    /** Metres of cable on one spool. */
    public static final double METRES_PER_SPOOL = 8;
    public static final double MAX_SPAN = 24;

    /** Extra length for the sag. */
    public static final double SLACK = 1.04;

    private final Wire.Gauge gauge;

    /** The longest span of a contact wire: the wire that carries it bears its weight. */
    public static final double MAX_CONTACT_SPAN = 32;

    /** The longest maglev cable. */
    public static final double MAX_GUIDEWAY_SPAN = 32;

    /** How far a wire of this kind reaches from one end to the other, blocks. */
    public static double maxSpan(Wire.Gauge gauge) {
        return switch (gauge) {
            case CONTACT -> MAX_CONTACT_SPAN;
            case GUIDEWAY -> MAX_GUIDEWAY_SPAN;
            default -> MAX_SPAN;
        };
    }

    /** Length of a wire of this kind between two anchors. */
    public static double cableLength(Vec3 a, Vec3 b, Wire.Gauge gauge) {
        return WireGeometry.taut(gauge) ? a.distanceTo(b) : cableLength(a, b);
    }

    /** Why a wire of this kind can't end on this terminal, or null: a contact wire hangs from brackets only, and only a maglev cable goes to a maglev track. */
    @Nullable
    public static Component refusal(Wire.Gauge gauge, BlockState state, int term) {
        boolean cores = state.getBlock() instanceof GuidewayConnectorBlock
            || state.getBlock() instanceof GuidewayStationBlock && term == GuidewayStationBlock.OUTPUT;
        if (gauge == Wire.Gauge.GUIDEWAY) {
            return cores ? null : Component.translatable("voltaic.wire.maglev_only");
        }
        if (cores) {
            return Component.translatable("voltaic.wire.maglev_cable_only");
        }
        return gauge != Wire.Gauge.CONTACT || state.getBlock() instanceof CatenaryBracketBlock ? null
            : Component.translatable("voltaic.wire.brackets_only");
    }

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

    /** Players point at a terminal ({@link TerminalUsePayload}); here is what a click beside them all does. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = MachineFrameBlock.resolve(level, context.getClickedPos());
        BlockState state = level.getBlockState(pos);
        Player player = context.getPlayer();
        if (!(state.getBlock() instanceof ElectricalBlock block) || player == null) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server && player instanceof FakePlayer) {
            // a machine's hand (a deployer) can't point finer than at a block
            useOnTerminal(server, player, context.getItemInHand(), pos, block.terminalAt(level, state, pos, context.getClickLocation()));
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void useOnTerminal(ServerLevel level, Player player, ItemStack stack, BlockPos pos, int term) {
        BlockState state = level.getBlockState(pos);
        LevelGrid grid = LevelGrid.get(level);
        if (player.isShiftKeyDown()) {
            cut(level, grid, pos, term, player);
            clearSelection(stack);
            return;
        }
        CompoundTag selection = selection(stack);
        Component refusal = refusal(gauge, state, term);
        if (refusal != null) {
            message(player, refusal, ChatFormatting.RED);
            AllSoundEvents.DENY.playOnServer(level, pos, 0.5f, 1);
            return;
        }
        if (selection == null || !selection.getString("Dim").equals(level.dimension().location().toString())) {
            select(stack, level, pos, term);
            grid.ensureDevice(pos, state);
            level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.6f, 1.4f);
            return;
        }
        BlockPos from = BlockPos.of(selection.getLong("Pos"));
        int fromTerm = selection.getInt("Term");
        if (from.equals(pos) && fromTerm == term) {
            clearSelection(stack);
            message(player, Component.translatable("voltaic.wire.cancelled"), ChatFormatting.GRAY);
            return;
        }
        BlockState fromState = level.getBlockState(from);
        if (!hasTerminal(level, from, fromState, fromTerm)) {
            clearSelection(stack);
            message(player, Component.translatable("voltaic.wire.first_end_gone"), ChatFormatting.RED);
            return;
        }
        double length = cableLength(WireGeometry.anchor(level, from, fromTerm), WireGeometry.anchor(level, pos, term), gauge);
        Component problem = problem(player, stack, length, grid.findCable(from, fromTerm, pos, term) != null);
        if (problem != null) {
            // the overlay says why; the first end stays on, as the next click may do
            AllSoundEvents.DENY.playOnServer(level, pos, 0.5f, 1);
            return;
        }
        clearSelection(stack);
        if (gauge == Wire.Gauge.CONTACT) {
            // on to the next bracket: a line has dozens
            select(stack, level, pos, term);
        }
        grid.ensureDevice(from, fromState);
        grid.ensureDevice(pos, state);
        grid.connect(from, fromTerm, pos, term, gauge, length);
        if (!player.getAbilities().instabuild) {
            stack.shrink(VoltaicItems.spoolsFor(length));
        }
        level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8f, 1.0f);
        message(player, Component.translatable("voltaic.wire.connected",
            String.format(Locale.ROOT, "%.1f", length)), ChatFormatting.GREEN);
    }

    /** Takes this terminal for the wire's first end. */
    private static void select(ItemStack stack, ServerLevel level, BlockPos pos, int term) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Pos", pos.asLong());
        tag.putInt("Term", term);
        tag.putString("Dim", level.dimension().location().toString());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    /** Whether the block at {@code pos} has a terminal {@code term} that takes wires. */
    public static boolean hasTerminal(BlockGetter level, BlockPos pos, BlockState state, int term) {
        return state.getBlock() instanceof ElectricalBlock eb && term >= 0 && term < eb.terminalCount(level, pos, state)
            && eb.hasTerminal(level, pos, state, term);
    }

    /** Why a wire of this length can't be strung, or null when it can. */
    @Nullable
    public static Component problem(Player player, ItemStack stack, double length, boolean joined) {
        double most = stack.getItem() instanceof WireSpoolItem s ? maxSpan(s.gauge) : MAX_SPAN;
        if (length > most) {
            return Component.translatable("voltaic.wire.too_long", (int) most);
        }
        if (joined) {
            return Component.translatable("voltaic.wire.already_connected");
        }
        int cost = VoltaicItems.spoolsFor(length);
        return player.getAbilities().instabuild || stack.getCount() >= cost ? null
            : Component.translatable("voltaic.wire.not_enough", cost);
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
