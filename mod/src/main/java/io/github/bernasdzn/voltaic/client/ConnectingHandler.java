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

import com.simibubi.create.AllSpecialTextures;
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
import net.createmod.catnip.outliner.Outliner;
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
 * exactly the terminal that is lit.
 */
public final class ConnectingHandler {
    private ConnectingHandler() {}

    public enum Fit { LOOSE, FITS, NOT }

    /** The wire that would be strung. */
    public record Ghost(Vec3 from, Vec3 to, Wire.Gauge gauge, Fit fit) {}

    private static final Object AIMED = new Object(), FIRST = new Object();
    /** One of the outlines of the terminals beside the one pointed at. */
    private record Other(BlockPos pos, int term) {}

    private static final int PANEL = 0xB0101010, LABEL = 0xDDDDDD, RED = 0xFF6A5E, AMBER = 0xFFC24A, GREEN = 0x9BE08A;
    /** How quickly the ghost's end closes in on where it is going, per second. */
    private static final double PULL = 22;
    /** How far ahead the loose end is held when there is nothing in front, in blocks. */
    private static final double HELD_AT = 2.5;

    /** Height of the label's foot over the bottom of the screen: just above Create's row of needed items, clear of the crosshair. */
    private static final int LABEL_FOOT = 100;

    private record Line(Component text, int colour) {}

    @Nullable private static TerminalAim.Target aimed;
    private static List<Line> lines = List.of();
    private static Fit fit = Fit.LOOSE;
    /** The ghost's loose end as last drawn, or null when there was none. */
    @Nullable private static Vec3 end;
    private static long endAt;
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
        InteractionHand hand = player == null || level == null || player.isSpectator() ? null : hand(player);
        if (hand == null) {
            return;
        }
        ItemStack stack = player.getItemInHand(hand);
        aimed = TerminalAim.of(level, player, 1);
        outline(mc, level);
        List<Line> say = new ArrayList<>();
        if (aimed != null) {
            say.add(new Line(name(level, aimed.pos(), aimed.term()), tint(level, aimed.pos(), aimed.term())));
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
                Outliner.getInstance().chaseAABB(AIMED, box(level, pos, t))
                    .colored(block.terminalTint(level, pos, state, t))
                    .withFaceTexture(AllSpecialTextures.CUTOUT_CHECKERED)
                    .disableLineNormals()
                    .lineWidth(lineWidth(block, state, t, 1 / 48f));
            } else {
                Outliner.getInstance().showAABB(new Other(pos, t), box(level, pos, t))
                    .colored(block.terminalTint(level, pos, state, t))
                    .disableLineNormals()
                    .lineWidth(lineWidth(block, state, t, 1 / 128f));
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
        Outliner.getInstance().showAABB(FIRST, box(level, from, fromTerm)).colored(tint(level, from, fromTerm))
            .disableLineNormals().lineWidth(1 / 64f);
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
        if (from == null) {
            end = null;
            return null;
        }
        int fromTerm = WireSpoolItem.selection(stack).getInt("Term");
        Vec3 start = WireGeometry.anchor(mc.level, from, fromTerm);
        TerminalAim.Target at = aimed;
        boolean there = at != null && WireSpoolItem.hasTerminal(mc.level, at.pos(), mc.level.getBlockState(at.pos()), at.term());
        Vec3 to = there ? WireGeometry.anchor(mc.level, at.pos(), at.term()) : loose(player, partialTick);
        long now = Util.getNanos();
        double dt = Math.min(0.1, (now - endAt) / 1e9);
        endAt = now;
        end = end == null ? start : end.lerp(to, 1 - Math.exp(-PULL * dt));
        if (end.distanceToSqr(start) < 1e-4) {
            return null;
        }
        return new Ghost(start, end, ((WireSpoolItem) stack.getItem()).gauge(), fit);
    }

    // ---- the label -------------------------------------------------------------------

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (lines.isEmpty() || mc.options.hideGui || mc.screen != null) {
            return;
        }
        Font font = mc.font;
        int width = 0;
        for (Line l : lines) {
            width = Math.max(width, font.width(l.text()));
        }
        width += 10;
        int height = lines.size() * 11 + 4, left = (g.guiWidth() - width) / 2, top = g.guiHeight() - LABEL_FOOT - height;
        g.fill(left, top, left + width, top + height, PANEL);
        g.fill(left + 1, top - 1, left + width - 1, top, PANEL);
        g.fill(left + 1, top + height, left + width - 1, top + height + 1, PANEL);
        int y = top + 3;
        for (Line l : lines) {
            g.drawString(font, l.text(), (g.guiWidth() - font.width(l.text())) / 2, y, l.colour(), false);
            y += 11;
        }
    }
}
