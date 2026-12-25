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
package io.github.bernasdzn.voltaic.client;

import com.simibubi.create.content.equipment.blueprint.BlueprintOverlayRenderer;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import io.github.bernasdzn.voltaic.content.wire.WireSpoolItem;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.TerminalAim;
import io.github.bernasdzn.voltaic.grid.TerminalTool;
import io.github.bernasdzn.voltaic.grid.WireGeometry;
import io.github.bernasdzn.voltaic.network.TerminalUsePayload;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * What a player sees while connecting things. With a wire spool or a scope probe in hand, the
 * terminal pointed at is outlined the way Create outlines things, in its own colour, and named
 * above the hotbar; the other terminals of the block are outlined thinly. With a wire's
 * first end on, a ghost of the wire reaches for the crosshair and lands on the terminal pointed
 * at, and the length, the spools it takes and what is in the way are shown. A click goes to
 * exactly the terminal that is lit. All of it eases in, out and from one state to the next.
 */
public final class ConnectingHandler {
    private ConnectingHandler() {}

    public enum Fit { LOOSE, FITS, NOT }

    /** The wire that would be strung, and its colour as 0xAARRGGBB. */
    public record Ghost(Vec3 from, Vec3 to, Wire.Gauge gauge, int colour) {}

    private static final int PANEL = 0xB0101010, LABEL = 0xDDDDDD, RED = 0xE8897B, AMBER = 0xF0C265, GREEN = 0x9FD694;
    /** How quickly the ghost's end closes in on where it is going, per second. */
    private static final float PULL = 22;
    /** Seconds the ghost takes to come and to go, and how quickly its colour changes, per second. */
    private static final float GHOST_COMES = 0.12f, GHOST_GOES = 0.22f, RECOLOUR = 14;
    /** How long after a click a wire that is gone from the hand counts as strung, in nanoseconds. */
    private static final long STRUNG_WITHIN = 1_000_000_000L;
    /** How far ahead the loose end is held when there is nothing in front, in blocks. */
    private static final double HELD_AT = 2.5;

    /** Height of the label's foot over the bottom of the screen: just above Create's row of needed items, clear of the crosshair. */
    private static final int LABEL_FOOT = 100;

    /** Seconds the label takes to come and to go, and how quickly it changes size, per second. */
    private static final float LABEL_COMES = 0.14f, LABEL_GOES = 0.18f, RESIZE = 18;

    /** A line of the label. {@code about} is what it tells of: the line fades in anew when that changes. */
    private record Line(Component text, int colour, Object about) {
        Line(Component text, int colour) {
            this(text, colour, text.getContents() instanceof TranslatableContents t ? t.getKey() : text);
        }
    }

    /** A line as it is drawn. */
    private static final class Row {
        Line line;
        final Ease.Colour colour = new Ease.Colour();
        float on;
    }

    @Nullable private static TerminalAim.Target aimed;
    private static List<Line> lines = List.of();
    private static Fit fit = Fit.LOOSE;
    /** The world all of this was seen in. */
    @Nullable private static ClientLevel seen;
    private static final TerminalOutlines OUTLINES = new TerminalOutlines();

    /** The ghost as last drawn, its loose end easing; null when there is none. */
    @Nullable private static Vec3 start, end;
    private static Wire.Gauge gauge = Wire.Gauge.LIGHT;
    private static final Ease.Colour GHOST = new Ease.Colour();
    private static final Ease.Clock GHOST_CLOCK = new Ease.Clock(), LABEL_CLOCK = new Ease.Clock();
    /** How far the ghost has come, from 0 to 1, and how solid it is. */
    private static float ghostOn, solid;
    /** When the last click that strings a wire was made, and where that wire ends. */
    private static long strungAt;
    @Nullable private static Vec3 strungTo;

    private static final List<Row> ROWS = new ArrayList<>();
    private static float labelOn, labelWidth, labelHeight;
    /** The use key is still down from a click that was dealt with. */
    private static boolean pressed;

    static void init() {
        NeoForge.EVENT_BUS.addListener(ConnectingHandler::onUse);
        // after Create's own tick, which clears its overlay
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ConnectingHandler::onTick);
    }

    /** The hand that holds a tool for terminals, or null. */
    @Nullable
    private static InteractionHand hand(LocalPlayer player) {
        for (InteractionHand h : InteractionHand.values()) {
            if (player.getItemInHand(h).getItem() instanceof TerminalTool) {
                return h;
            }
        }
        return null;
    }

    // ---- the click -------------------------------------------------------------------

    private static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.isUseItem() || mc.player == null || mc.level == null || mc.player.isSpectator()
            || hand(mc.player) != event.getHand()) {
            return;
        }
        if (pressed) {
            // holding the key would put the wire on and take it off again
            event.setSwingHand(false);
            event.setCanceled(true);
            return;
        }
        TerminalAim.Target at = TerminalAim.of(mc.level, mc.player, 1);
        if (at == null) {
            return;
        }
        pressed = true;
        event.setCanceled(true);
        if (fit == Fit.FITS) {
            strungAt = Util.getNanos();
            strungTo = WireGeometry.anchor(mc.level, at.pos(), at.term());
        }
        PacketDistributor.sendToServer(new TerminalUsePayload(at.pos(), at.term(), event.getHand() == InteractionHand.OFF_HAND));
    }

    // ---- what is shown ---------------------------------------------------------------

    private static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.keyUse.isDown()) {
            pressed = false;
        }
        aimed = null;
        lines = List.of();
        fit = Fit.LOOSE;
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (level != seen) {
            seen = level;
            OUTLINES.clear();
            ROWS.clear();
            start = end = null;
            ghostOn = labelOn = 0;
        }
        InteractionHand hand = player == null || level == null || player.isSpectator() ? null : hand(player);
        OUTLINES.begin();
        if (hand != null) {
            show(mc, level, player, hand);
        }
        OUTLINES.end();
    }

    private static void show(Minecraft mc, ClientLevel level, LocalPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        aimed = TerminalAim.of(level, player, 1);
        outline(mc, level);
        List<Line> say = new ArrayList<>();
        if (aimed != null) {
            say.add(new Line(name(level, aimed.pos(), aimed.term()), tint(level, aimed.pos(), aimed.term()), aimed));
        }
        if (stack.getItem() instanceof WireSpoolItem) {
            wire(level, player, stack, say);
        }
        lines = say;
    }

    /** Outlines the terminal pointed at, and thinly the others of its block. */
    private static void outline(Minecraft mc, ClientLevel level) {
        BlockPos pos = aimed != null ? aimed.pos() : mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
            ? MachineFrameBlock.resolve(level, hit.getBlockPos()) : null;
        if (pos == null) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ElectricalBlock block)) {
            return;
        }
        for (int t = 0; t < block.terminalCount(level, pos, state); t++) {
            if (!block.hasTerminal(level, pos, state, t)) {
                continue;
            }
            if (aimed != null && aimed.term() == t) {
                OUTLINES.aim(box(level, pos, t), block.terminalTint(level, pos, state, t), lineWidth(block, state, t, 1 / 48f));
            } else {
                OUTLINES.terminal(pos, t, box(level, pos, t), block.terminalTint(level, pos, state, t), lineWidth(block, state, t, 1 / 128f));
            }
        }
    }

    /** Thinner on a board's pins, which are a pixel wide. */
    private static float lineWidth(ElectricalBlock block, BlockState state, int term, float width) {
        return (float) (width * Math.min(1, block.terminalWidth(state, term) / 3 + 0.15));
    }

    private static AABB box(ClientLevel level, BlockPos pos, int term) {
        BlockState state = level.getBlockState(pos);
        ElectricalBlock block = (ElectricalBlock) state.getBlock();
        return block.terminalBox(level, pos, state, term).inflate(block.terminalWidth(state, term) * 0.004).move(pos);
    }

    /** The wire that is being strung, or could be begun. */
    private static void wire(ClientLevel level, LocalPlayer player, ItemStack stack, List<Line> say) {
        BlockPos from = first(level, stack);
        if (aimed != null && player.isShiftKeyDown()) {
            int on = wiresOn(aimed);
            say.add(on > 0 ? new Line(Component.translatable("voltaic.wire.hint.cut", Component.keybind("key.use"), on), AMBER)
                : new Line(Component.translatable("voltaic.wire.hint.none"), LABEL));
            return;
        }
        if (from == null) {
            if (aimed != null) {
                say.add(new Line(Component.translatable("voltaic.wire.hint.start", Component.keybind("key.use")), LABEL));
            }
            return;
        }
        int fromTerm = WireSpoolItem.selection(stack).getInt("Term");
        BlockState state = level.getBlockState(from);
        ElectricalBlock block = (ElectricalBlock) state.getBlock();
        OUTLINES.terminal(from, fromTerm, box(level, from, fromTerm), block.terminalTint(level, from, state, fromTerm),
            lineWidth(block, state, fromTerm, 1 / 64f));
        if (aimed != null && aimed.pos().equals(from) && aimed.term() == fromTerm) {
            say.add(new Line(Component.translatable("voltaic.wire.hint.cancel", Component.keybind("key.use")), LABEL));
            return;
        }
        Vec3 to = aimed != null ? WireGeometry.anchor(level, aimed.pos(), aimed.term()) : loose(player, 1);
        double length = WireSpoolItem.cableLength(WireGeometry.anchor(level, from, fromTerm), to);
        int cost = VoltaicItems.spoolsFor(length);
        Component problem = WireSpoolItem.problem(player, stack, length, aimed != null && joined(from, fromTerm, aimed));
        fit = problem != null ? Fit.NOT : aimed != null ? Fit.FITS : Fit.LOOSE;
        if (aimed == null) {
            say.add(new Line(Component.translatable("voltaic.wire.hint.from", name(level, from, fromTerm)), tint(level, from, fromTerm)));
        }
        say.add(new Line(Component.translatable("voltaic.wire.hint.length", String.format(Locale.ROOT, "%.1f", length),
            (int) WireSpoolItem.MAX_SPAN), problem != null ? RED : aimed != null ? GREEN : LABEL));
        if (problem != null) {
            say.add(new Line(problem, RED));
        } else if (aimed != null && aimed.pos().equals(from) && aimed.term() == (fromTerm ^ 1) && shorts(level, from, fromTerm)) {
            say.add(new Line(Component.translatable("voltaic.wire.hint.short"), AMBER));
        }
        if (!player.getAbilities().instabuild) {
            BlueprintOverlayRenderer.displayChainRequirements(stack.getItem(), cost, stack.getCount() >= cost);
        }
    }

    /** Whether a wire across this pair of terminals would join a part's own + and −. */
    private static boolean shorts(ClientLevel level, BlockPos pos, int term) {
        BlockState state = level.getBlockState(pos);
        ElectricalBlock block = (ElectricalBlock) state.getBlock();
        return block.terminalLabel(level, pos, state, term) == null && !block.inlineTerminal(level, pos, state, term);
    }

    /** The block the wire in hand starts on, or null when none is started or it is gone. */
    @Nullable
    private static BlockPos first(ClientLevel level, ItemStack stack) {
        CompoundTag tag = WireSpoolItem.selection(stack);
        if (tag == null || !tag.getString("Dim").equals(level.dimension().location().toString())) {
            return null;
        }
        BlockPos pos = BlockPos.of(tag.getLong("Pos"));
        return WireSpoolItem.hasTerminal(level, pos, level.getBlockState(pos), tag.getInt("Term")) ? pos : null;
    }

    private static boolean joined(BlockPos from, int fromTerm, TerminalAim.Target to) {
        long a = from.asLong(), b = to.pos().asLong();
        for (WireGeometry.Span s : ClientCables.spans()) {
            if (s.a() == a && s.termA() == fromTerm && s.b() == b && s.termB() == to.term()
                || s.a() == b && s.termA() == to.term() && s.b() == a && s.termB() == fromTerm) {
                return true;
            }
        }
        return false;
    }

    private static int wiresOn(TerminalAim.Target at) {
        long pos = at.pos().asLong();
        int n = 0;
        for (WireGeometry.Span s : ClientCables.spans()) {
            if (s.a() == pos && s.termA() == at.term() || s.b() == pos && s.termB() == at.term()) {
                n++;
            }
        }
        return n;
    }

    private static Component name(ClientLevel level, BlockPos pos, int term) {
        BlockState state = level.getBlockState(pos);
        Component terminal = WireSpoolItem.terminalName(level, pos, state, (ElectricalBlock) state.getBlock(), term);
        // "Lead-Acid Battery +", "Dynamo: armature +"
        return state.getBlock().getName().append(terminal.getString().length() > 1 ? ": " : " ").append(terminal);
    }

    private static int tint(ClientLevel level, BlockPos pos, int term) {
        BlockState state = level.getBlockState(pos);
        int c = ((ElectricalBlock) state.getBlock()).terminalTint(level, pos, state, term);
        // lighter, to be read on the dark panel
        return (c >> 16 & 255) * 3 / 4 + 63 << 16 | (c >> 8 & 255) * 3 / 4 + 63 << 8 | (c & 255) * 3 / 4 + 63;
    }

    // ---- the ghost -------------------------------------------------------------------

    /** Where the hand holds the loose end: on what is in front, or ahead. */
    private static Vec3 loose(LocalPlayer player, float partialTick) {
        HitResult hit = Minecraft.getInstance().hitResult;
        Vec3 eye = player.getEyePosition(partialTick);
        double ahead = hit != null && hit.getType() != HitResult.Type.MISS ? Math.min(HELD_AT, hit.getLocation().distanceTo(eye) - 0.1)
            : HELD_AT;
        return eye.add(player.getViewVector(partialTick).scale(ahead));
    }

    /** The wire in the hand as it is this frame; null when there is none. */
    @Nullable
    public static Ghost ghost(float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        InteractionHand hand = player == null || mc.level == null ? null : hand(player);
        ItemStack stack = hand == null ? ItemStack.EMPTY : player.getItemInHand(hand);
        BlockPos from = stack.getItem() instanceof WireSpoolItem ? first(mc.level, stack) : null;
        float dt = GHOST_CLOCK.step();
        if (from == null) {
            return goingGhost(dt);
        }
        Vec3 first = WireGeometry.anchor(mc.level, from, WireSpoolItem.selection(stack).getInt("Term"));
        int rgb = switch (fit) {
            case LOOSE -> 0xF4F1EA;
            case FITS -> 0x86D98C;
            case NOT -> 0xDE6F60;
        };
        float solidTo = fit == Fit.LOOSE ? 0.66f : 0.84f;
        if (!first.equals(start) || end == null) {
            // a new wire: it reaches out from its terminal
            start = end = first;
            strungTo = null;
            ghostOn = 0;
            solid = solidTo;
            GHOST.set(rgb);
        }
        gauge = ((WireSpoolItem) stack.getItem()).gauge();
        TerminalAim.Target at = aimed;
        boolean there = at != null && WireSpoolItem.hasTerminal(mc.level, at.pos(), mc.level.getBlockState(at.pos()), at.term());
        Vec3 to = there ? WireGeometry.anchor(mc.level, at.pos(), at.term()) : loose(player, partialTick);
        end = end.lerp(to, Ease.part(PULL, dt));
        GHOST.toward(rgb, Ease.part(RECOLOUR, dt));
        solid = Mth.lerp(Ease.part(RECOLOUR, dt), solid, solidTo);
        ghostOn = Ease.turn(ghostOn, true, GHOST_COMES, dt);
        return drawn();
    }

    /** What is left of the ghost: over a wire just strung it melts away, else it slips back to where it began. */
    @Nullable
    private static Ghost goingGhost(float dt) {
        if (end == null) {
            return null;
        }
        boolean strung = strungTo != null && Util.getNanos() - strungAt < STRUNG_WITHIN;
        end = end.lerp(strung ? strungTo : start, Ease.part(PULL, dt));
        ghostOn = Ease.turn(ghostOn, false, GHOST_GOES, dt);
        if (ghostOn == 0) {
            start = end = strungTo = null;
            return null;
        }
        return drawn();
    }

    @Nullable
    private static Ghost drawn() {
        return end.distanceToSqr(start) < 1e-4 ? null : new Ghost(start, end, gauge, GHOST.argb(solid * Ease.smooth(ghostOn)));
    }

    // ---- the label -------------------------------------------------------------------

    static void render(GuiGraphics g, DeltaTracker delta) {
        float dt = LABEL_CLOCK.step();
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.screen != null) {
            return;
        }
        List<Line> now = lines;
        labelOn = Ease.turn(labelOn, !now.isEmpty(), now.isEmpty() ? LABEL_GOES : LABEL_COMES, dt);
        if (labelOn == 0) {
            ROWS.clear();
            return;
        }
        Font font = mc.font;
        if (!now.isEmpty()) {
            boolean fresh = ROWS.isEmpty();
            rows(now, fresh, dt);
            int width = 0;
            for (Line l : now) {
                width = Math.max(width, font.width(l.text()));
            }
            float part = fresh ? 1 : Ease.part(RESIZE, dt);
            labelWidth = Mth.lerp(part, labelWidth, width + 10);
            labelHeight = Mth.lerp(part, labelHeight, now.size() * 11 + 4);
        }
        float on = Ease.smooth(labelOn);
        // an even width stays in the middle
        int width = Math.round(labelWidth / 2) * 2, height = Math.round(labelHeight);
        int left = g.guiWidth() / 2 - width / 2, top = g.guiHeight() - LABEL_FOOT - height;
        int panel = Math.round((PANEL >>> 24) * on) << 24 | PANEL & 0xFFFFFF;
        g.pose().pushPose();
        g.pose().translate(0, (1 - on) * 4, 0);
        g.fill(left, top, left + width, top + height, panel);
        g.fill(left + 1, top - 1, left + width - 1, top, panel);
        g.fill(left + 1, top + height, left + width - 1, top + height + 1, panel);
        // while the panel opens, no text hangs out of it
        g.enableScissor(left, top, left + width, top + height + 4);
        float y = g.guiHeight() - LABEL_FOOT - labelHeight + 3;
        for (Row row : ROWS) {
            int colour = row.colour.argb(on * Ease.smooth(row.on));
            // the font takes a colour with next to no alpha for a solid one
            if (colour >>> 24 >= 8) {
                g.drawString(font, row.line.text().getVisualOrderText(), (g.guiWidth() - font.width(row.line.text())) / 2f, y, colour, false);
            }
            y += 11;
        }
        g.disableScissor();
        g.pose().popPose();
    }

    /** Brings the rows in step with the lines there are now. */
    private static void rows(List<Line> now, boolean fresh, float dt) {
        for (int i = 0; i < now.size(); i++) {
            Line line = now.get(i);
            if (i == ROWS.size()) {
                ROWS.add(new Row());
            }
            Row row = ROWS.get(i);
            if (row.line == null || !row.line.about().equals(line.about())) {
                row.on = fresh ? 1 : 0; // the first ones come with the panel
                row.colour.set(line.colour());
            }
            row.line = line;
            row.colour.toward(line.colour(), Ease.part(RECOLOUR, dt));
            row.on = Ease.turn(row.on, true, LABEL_COMES, dt);
        }
        for (int i = ROWS.size() - 1; i >= now.size(); i--) {
            Row row = ROWS.get(i);
            row.on = Ease.turn(row.on, false, LABEL_COMES, dt);
            if (row.on == 0) {
                ROWS.remove(i);
            }
        }
    }
}
