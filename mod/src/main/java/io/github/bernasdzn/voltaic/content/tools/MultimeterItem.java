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
package io.github.bernasdzn.voltaic.content.tools;

import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import io.github.bernasdzn.voltaic.content.scope.ProbeTargets;
import io.github.bernasdzn.voltaic.content.wire.WireSpoolItem;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.TerminalTool;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import org.jetbrains.annotations.Nullable;

/**
 * A handheld test meter. While it is held it reads the block looked at, on its own face at the edge
 * of the screen. Its two leads can be clipped onto terminals, the black one first; from then on it
 * reads the voltage between them, wherever the player looks.
 */
public class MultimeterItem extends Item implements TerminalTool {
    private static final String KEY = "MeterLeads";
    /** How far the leads reach, in blocks. */
    public static final double REACH = 24;

    /** A lead on a terminal, with the {@link ProbeTargets#label} of what it is on. */
    public record Lead(BlockPos pos, int term, String label) {
        private boolean on(BlockPos p, int t) {
            return pos.equals(p) && term == t;
        }
    }

    public record Leads(@Nullable Lead black, @Nullable Lead red) {
        public static final Leads OFF = new Leads(null, null);

        public boolean any() {
            return black != null || red != null;
        }
    }

    public MultimeterItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    // ---- the leads -------------------------------------------------------------------------

    /** Where the leads of this meter are, as far as they are in {@code level}. */
    public static Leads leads(Level level, ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = data == null ? null : data.copyTag().getCompound(KEY);
        return tag == null || !tag.getString("Dim").equals(level.dimension().location().toString()) ? Leads.OFF
            : new Leads(load(tag, "Black"), load(tag, "Red"));
    }

    @Nullable
    private static Lead load(CompoundTag tag, String name) {
        CompoundTag t = tag.getCompound(name);
        return t.isEmpty() ? null : new Lead(BlockPos.of(t.getLong("Pos")), t.getInt("Term"), t.getString("Label"));
    }

    private static void store(Level level, ItemStack stack, Leads leads) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> {
            data.remove(KEY);
            if (leads.any()) {
                CompoundTag tag = new CompoundTag();
                tag.putString("Dim", level.dimension().location().toString());
                save(tag, "Black", leads.black());
                save(tag, "Red", leads.red());
                data.put(KEY, tag);
            }
        });
    }

    private static void save(CompoundTag tag, String name, @Nullable Lead lead) {
        if (lead != null) {
            CompoundTag t = new CompoundTag();
            t.putLong("Pos", lead.pos().asLong());
            t.putInt("Term", lead.term());
            t.putString("Label", lead.label());
            tag.put(name, t);
        }
    }

    /** The leads that are still on: one comes off when its terminal is gone or the player walks out of its reach. */
    static Leads check(Player player, ItemStack stack) {
        Leads leads = leads(player.level(), stack);
        Leads left = new Leads(holds(player, leads.black()), holds(player, leads.red()));
        if (!left.equals(leads)) {
            store(player.level(), stack, left);
            player.level().playSound(null, player.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.5f, 1.6f);
        }
        return left;
    }

    @Nullable
    private static Lead holds(Player player, @Nullable Lead lead) {
        return lead != null && player.position().closerThan(lead.pos().getCenter(), REACH) && player.level().isLoaded(lead.pos())
            && WireSpoolItem.hasTerminal(player.level(), lead.pos(), player.level().getBlockState(lead.pos()), lead.term()) ? lead : null;
    }

    @Override
    public void useOnTerminal(ServerLevel level, Player player, ItemStack stack, BlockPos pos, int term) {
        if (player.isShiftKeyDown()) {
            takeOff(level, player, stack);
            return;
        }
        Leads leads = leads(level, stack);
        Lead lead = new Lead(pos, term, ProbeTargets.label(level, pos, term));
        boolean off = true;
        if (leads.black() != null && leads.black().on(pos, term)) {
            leads = new Leads(null, leads.red());
        } else if (leads.red() != null && leads.red().on(pos, term)) {
            leads = new Leads(leads.black(), null);
        } else {
            off = false;
            leads = leads.black() == null ? new Leads(lead, leads.red()) : new Leads(leads.black(), lead);
        }
        store(level, stack, leads);
        level.playSound(null, pos, off ? SoundEvents.CHAIN_BREAK : SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.5f, 1.8f);
    }

    private static boolean takeOff(Level level, Player player, ItemStack stack) {
        if (!leads(level, stack).any()) {
            return false;
        }
        store(level, stack, Leads.OFF);
        level.playSound(null, player.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.5f, 1.6f);
        return true;
    }

    // ---- use -----------------------------------------------------------------------------------

    @Override
    public InteractionResult useOn(UseOnContext context) {
        // terminals are pointed at one by one, see useOnTerminal
        return context.getPlayer() != null && !context.getPlayer().isShiftKeyDown() && context.getLevel()
            .getBlockState(MachineFrameBlock.resolve(context.getLevel(), context.getClickedPos())).getBlock() instanceof ElectricalBlock
            ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean any = player.isShiftKeyDown() && leads(level, stack).any();
        if (any && !level.isClientSide) {
            takeOff(level, player, stack);
        }
        return any ? InteractionResultHolder.sidedSuccess(stack, level.isClientSide) : InteractionResultHolder.pass(stack);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack before, ItemStack after, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(before, after);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("voltaic.multimeter.tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("voltaic.multimeter.tooltip.leads").withStyle(ChatFormatting.GRAY));
    }
}
