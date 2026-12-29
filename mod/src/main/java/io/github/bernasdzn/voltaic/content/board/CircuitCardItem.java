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
package io.github.bernasdzn.voltaic.content.board;

import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.board.fab.BoardQuality;
import io.github.bernasdzn.voltaic.content.board.fab.TestReport;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardFaults;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.Nullable;

/**
 * A printed circuit card: a board design etched onto a blank card at the drafting
 * table, or made on the PCB line. Use it on a floor, wall or ceiling to lay it down as a
 * {@link CircuitBoardBlock}, where it runs.
 */
public class CircuitCardItem extends Item {
    public CircuitCardItem(Properties properties) {
        super(properties);
    }

    /** Lays the card down as a placed circuit board on the clicked face. */
    @Override
    public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        ItemStack stack = context.getItemInHand();
        if (!isCard(stack)) {
            return net.minecraft.world.InteractionResult.PASS;
        }
        var place = new net.minecraft.world.item.context.BlockPlaceContext(context);
        if (!place.canPlace()) {
            return net.minecraft.world.InteractionResult.FAIL;
        }
        var level = context.getLevel();
        var pos = place.getClickedPos();
        var block = io.github.bernasdzn.voltaic.VoltaicBlocks.CIRCUIT_BOARD.get();
        var state = block.getStateForPlacement(place);
        if (state == null || !level.isUnobstructed(state, pos, net.minecraft.world.phys.shapes.CollisionContext.empty())) {
            return net.minecraft.world.InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            level.setBlock(pos, state, net.minecraft.world.level.block.Block.UPDATE_ALL_IMMEDIATE);
            if (level.getBlockEntity(pos) instanceof CircuitBoardBlockEntity be) {
                be.setCard(stack.copyWithCount(1));
            }
            var sound = state.getSoundType(level, pos, context.getPlayer());
            level.playSound(null, pos, sound.getPlaceSound(), net.minecraft.sounds.SoundSource.BLOCKS,
                (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8f);
            level.gameEvent(net.minecraft.world.level.gameevent.GameEvent.BLOCK_PLACE, pos,
                net.minecraft.world.level.gameevent.GameEvent.Context.of(context.getPlayer(), state));
            stack.consume(1, context.getPlayer());
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** A finished, tested card carrying {@code design}. */
    public static ItemStack make(BoardDesign design) {
        return DesignItem.withDesign(new ItemStack(VoltaicItems.CIRCUIT_CARD.get()), design);
    }

    /** The design on a card, or null if it has none (or it's unreadable). */
    @Nullable
    public static BoardDesign design(ItemStack stack) {
        return DesignItem.design(stack);
    }

    /**
     * The circuit as this card was actually made: its design with whatever its
     * fabrication got wrong (open traces, bridges, unsoldered parts) edited in.
     */
    @Nullable
    public static BoardDesign asMade(ItemStack stack) {
        BoardDesign d = design(stack);
        BoardQuality q = stack.get(VoltaicDataComponents.QUALITY.get());
        if (d != null && q != null && !q.perfect()) {
            d = BoardFaults.apply(d, q.filmLift(), q.residue(), q.coldJoints());
        }
        java.util.List<String> melted = stack.get(VoltaicDataComponents.MELTED_COPPER.get());
        if (d != null && melted != null && !melted.isEmpty()) {
            d = d.copy();
            for (BoardDesign.Part p : new java.util.ArrayList<>(d.parts())) {
                if (melted.contains(copperKey(p))) {
                    d.removePart(p);
                }
            }
        }
        return d;
    }

    /** What names a piece of copper on a card (a trace, via, tie or jumper) across saves: its kind, place and layer. */
    public static String copperKey(BoardDesign.Part p) {
        return p.kind().code + "," + p.x() + "," + p.y() + "," + p.dir() + "," + p.layer();
    }

    /** The keys of the copper on a card that has melted open (see {@link #copperKey}). */
    public static java.util.List<String> meltedCopper(ItemStack stack) {
        java.util.List<String> m = stack.get(VoltaicDataComponents.MELTED_COPPER.get());
        return m == null ? java.util.List.of() : m;
    }

    /** Records copper on a card as melted open. */
    public static void meltCopper(ItemStack stack, BoardDesign.Part p) {
        java.util.List<String> m = new java.util.ArrayList<>(meltedCopper(stack));
        String key = copperKey(p);
        if (!m.contains(key)) {
            m.add(key);
            stack.set(VoltaicDataComponents.MELTED_COPPER.get(), java.util.List.copyOf(m));
        }
    }

    /** Whether a stack is a card that can be laid down as a board: assembled (tested or not). */
    public static boolean isCard(ItemStack stack) {
        return stack.getItem() instanceof CircuitCardItem && design(stack) != null;
    }

    public static boolean isBurnt(ItemStack stack) {
        return Boolean.TRUE.equals(stack.get(VoltaicDataComponents.BURNT.get()));
    }

    /** Whether a card is as good as its drawing: not burnt, no copper gone, nothing wrong from the line. */
    public static boolean works(ItemStack stack) {
        TestReport report = stack.get(VoltaicDataComponents.TEST_REPORT.get());
        BoardQuality q = stack.get(VoltaicDataComponents.QUALITY.get());
        return !isBurnt(stack) && meltedCopper(stack).isEmpty() && (report != null ? report.pass() : q == null || q.perfect());
    }

    @Override
    public Component getName(ItemStack stack) {
        BoardDesign d = design(stack);
        Component base = super.getName(stack);
        if (d != null && !d.name().isBlank()) {
            base = Component.translatable("item.voltaic.card.named", base, d.name());
        }
        return isBurnt(stack) ? Component.translatable("item.voltaic.card.burnt", base) : base;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        BoardDesign d = design(stack);
        if (d == null) {
            tooltip.add(Component.translatable("voltaic.card.tooltip.empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (isBurnt(stack)) {
            tooltip.add(Component.translatable("voltaic.card.tooltip.burnt").withStyle(ChatFormatting.RED));
        }
        tooltip.add(Component.translatable("voltaic.card.tooltip.supply",
            String.format(Locale.ROOT, "%s", BoardDesign.formatValue(d.supplyVoltage()))).withStyle(ChatFormatting.GOLD));
        int semis = 0;
        int passives = 0;
        for (BoardDesign.Part p : d.parts()) {
            if (p.kind().category.equals("semiconductor") || p.kind().category.equals("tubes") || p.kind().isIntegrated()) {
                semis++;
            } else if (VoltaicItems.component(p.kind()) != null) {
                passives++;
            }
        }
        tooltip.add(Component.translatable("voltaic.card.tooltip.parts", passives, semis).withStyle(ChatFormatting.GRAY));
        MutableComponent pins = Component.translatable("voltaic.card.tooltip.pins");
        boolean first = true;
        for (BoardDesign.PinKind kind : BoardDesign.PinKind.values()) {
            long n = d.pins().stream().filter((p) -> p.kind() == kind).count();
            if (n > 0) {
                pins.append((first ? " " : ", ") + n + " " + kind.name());
                first = false;
            }
        }
        tooltip.add(pins.withStyle(ChatFormatting.DARK_AQUA));
        TestReport r = stack.get(VoltaicDataComponents.TEST_REPORT.get());
        if (r != null) {
            tooltip.add(r.pass() ? Component.translatable("voltaic.card.tooltip.passed").withStyle(ChatFormatting.GREEN)
                : Component.translatable("voltaic.card.tooltip.failed", r.opens(), r.shorts(), r.badJoints())
                    .withStyle(ChatFormatting.RED));
        } else if (stack.is(VoltaicItems.ASSEMBLED_CARD.get())) {
            tooltip.add(Component.translatable("voltaic.card.tooltip.untested").withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("voltaic.card.tooltip.place").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** The parts a design needs, kind by kind (traces and vias are copper, not parts). */
    public static java.util.Map<BoardDesign.Kind, Integer> billOfMaterials(BoardDesign d) {
        java.util.Map<BoardDesign.Kind, Integer> bom = new java.util.EnumMap<>(BoardDesign.Kind.class);
        for (BoardDesign.Part p : d.parts()) {
            if (VoltaicItems.component(p.kind()) != null) {
                bom.merge(p.kind(), 1, Integer::sum);
            }
        }
        return bom;
    }
}
