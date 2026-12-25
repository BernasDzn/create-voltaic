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
package io.github.bernasdzn.voltaic.content.scope;

import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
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
 * A pair of scope leads. On a terminal: the first use clips the probe tip, the second the
 * ground clip, giving a voltage probe. Sneak-use on a terminal clamps the leads around its
 * wires instead, for current. Then use the leads on an oscilloscope to plug them into the
 * first free channel. Sneak-use in the air to unclip.
 */
public class ScopeProbeItem extends Item implements TerminalTool {
    private static final String KEY = "ScopeProbe";

    public ScopeProbeItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        if (player == null) {
            return InteractionResult.PASS;
        }
        ItemStack stack = context.getItemInHand();
        BlockPos clicked = context.getClickedPos();
        if (level.getBlockEntity(clicked) instanceof OscilloscopeBlockEntity scope) {
            if (!level.isClientSide) {
                plugIn(stack, scope, player);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        // terminals are pointed at one by one, see useOnTerminal
        return level.getBlockState(MachineFrameBlock.resolve(level, clicked)).getBlock() instanceof ElectricalBlock
            ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    @Override
    public void useOnTerminal(ServerLevel level, Player player, ItemStack stack, BlockPos pos, int term) {
        CompoundTag tag = pending(stack);
        String label = ProbeTargets.label(level, pos, term);
        CompoundTag next = new CompoundTag();
        if (player.isShiftKeyDown()) {
            next.put("Done", new ScopeProbe(ScopeProbe.Kind.CURRENT, pos, term, pos,
                term, label, label).save());
            say(player, Component.translatable("voltaic.scope.probe.clamped", ProbeTargets.text(label)));
        } else if (tag != null && tag.contains("TipPos") && !tag.contains("Done")) {
            BlockPos tip = BlockPos.of(tag.getLong("TipPos"));
            int tipTerm = tag.getInt("TipTerm");
            if (tip.equals(pos) && tipTerm == term) {
                say(player, Component.translatable("voltaic.scope.probe.same").withStyle(ChatFormatting.RED));
                return;
            }
            ScopeProbe probe = new ScopeProbe(ScopeProbe.Kind.VOLTAGE, tip, tipTerm, pos, term,
                tag.getString("TipLabel"), label);
            next.put("Done", probe.save());
            say(player, Component.translatable("voltaic.scope.probe.ready", probe.text()));
        } else {
            next.putLong("TipPos", pos.asLong());
            next.putInt("TipTerm", term);
            next.putString("TipLabel", label);
            say(player, Component.translatable("voltaic.scope.probe.tip", ProbeTargets.text(label)));
        }
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(wrap(next)));
        level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.5f, 1.8f);
    }

    private void plugIn(ItemStack stack, OscilloscopeBlockEntity scope, Player player) {
        CompoundTag tag = pending(stack);
        ScopeProbe probe = tag == null ? null : ScopeProbe.load(tag.getCompound("Done"));
        if (probe == null) {
            say(player, Component.translatable(tag != null && tag.contains("TipPos")
                ? "voltaic.scope.probe.need_ground" : "voltaic.scope.probe.empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        BlockPos at = scope.getBlockPos();
        int range = OscilloscopeBlockEntity.PROBE_RANGE;
        if (!probe.posA().closerThan(at, range) || !probe.posB().closerThan(at, range)) {
            say(player, Component.translatable("voltaic.scope.probe.too_far", range).withStyle(ChatFormatting.RED));
            return;
        }
        int channel = scope.attach(probe, -1);
        if (channel < 0) {
            say(player, Component.translatable("voltaic.scope.probe.full").withStyle(ChatFormatting.RED));
            return;
        }
        stack.remove(DataComponents.CUSTOM_DATA);
        say(player, Component.translatable("voltaic.scope.probe.plugged", channel + 1, probe.text()));
        player.level().playSound(null, at, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4f, 1.6f);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && pending(stack) != null) {
            if (!level.isClientSide) {
                stack.remove(DataComponents.CUSTOM_DATA);
                say(player, Component.translatable("voltaic.scope.probe.cleared").withStyle(ChatFormatting.GRAY));
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Nullable
    private static CompoundTag pending(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return null;
        }
        CompoundTag tag = data.copyTag();
        return tag.contains(KEY) ? tag.getCompound(KEY) : null;
    }

    private static CompoundTag wrap(CompoundTag inner) {
        CompoundTag t = new CompoundTag();
        t.put(KEY, inner);
        return t;
    }

    private static void say(Player player, Component text) {
        player.displayClientMessage(text, true);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return pending(stack) != null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag tag = pending(stack);
        ScopeProbe probe = tag == null ? null : ScopeProbe.load(tag.getCompound("Done"));
        if (probe != null) {
            tooltip.add(probe.text().withStyle(ChatFormatting.AQUA));
        } else if (tag != null && tag.contains("TipPos")) {
            tooltip.add(Component.translatable("voltaic.scope.probe.tip", ProbeTargets.text(tag.getString("TipLabel")))
                .withStyle(ChatFormatting.AQUA));
        }
        tooltip.add(Component.translatable("voltaic.scope.probe.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
