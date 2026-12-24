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

import com.simibubi.create.AllItems;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.network.TunePayload;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.Tunable;
import net.createmod.catnip.gui.UIRenderHelper;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Turns the dials of {@link Tunable} blocks: while the use key is held on one the view stands
 * still and the mouse moves the setting instead, shown on a slider in Create's style. Slow
 * movements turn a dial with many positions one at a time; the scroll wheel always does.
 * A press let go without dragging is passed on as an ordinary right-click.
 */
public final class TuningHandler {
    private TuningHandler() {}

    /** Mouse travel, in screen pixels, that makes a press a drag. */
    private static final double SLACK = 4;
    /** A press this short that changed nothing was a tap, however the hand shook, in milliseconds. */
    private static final long TAP_MS = 200;
    /** Dials with more positions than this turn finely when the mouse moves slowly. */
    private static final int COARSE = 150;
    /** The mouse speeds, in pixels a second, up to which it is slow and from which it is quick. */
    private static final double SLOW = 120, QUICK = 700;
    /** Positions a pixel when slow. */
    private static final double FINE = 0.2;
    /** How long the slider stays after the hand lets go, and how long a setting just made is trusted over the server's news. */
    private static final long LINGER_MS = 700, TRUST_MS = 1500;
    /** The sensitivity at which Minecraft's turn, (0.6 s + 0.2)^3, comes to nothing. */
    private static final double STILL = -1 / 3.0;

    private static final int PANEL = 0xB0101010, LABEL = 0xDDDDDD, INK = 0x442000;

    @Nullable
    private static Dial dial;
    private static BlockPos pos = BlockPos.ZERO;
    private static boolean held;
    private static boolean dragged;
    /** Which way the drag goes: 0 not known yet, 1 across, 2 up and down. */
    private static int axis;
    private static double mouseX, mouseY, travelX, travelY, speed;
    private static long lastFrame, pressedAt, letGoAt;
    /** Where the hand has it, between positions; and the position last sent. */
    private static double at;
    private static int sent;
    private static int lastTick;
    private static boolean ticked;
    /** Set for the ordinary click that follows a tap. */
    private static boolean tap;

    static void init() {
        NeoForge.EVENT_BUS.addListener(TuningHandler::onUse);
        NeoForge.EVENT_BUS.addListener(TuningHandler::onFrame);
        NeoForge.EVENT_BUS.addListener(TuningHandler::onTurn);
        NeoForge.EVENT_BUS.addListener(TuningHandler::onScroll);
        NeoForge.EVENT_BUS.addListener(TuningHandler::onTick);
    }

    private static int step() {
        int s = (int) Math.round(at);
        return dial.round() ? Math.floorMod(s, dial.last() + 1) : Mth.clamp(s, 0, dial.last());
    }

    // ---- the hand --------------------------------------------------------------------

    private static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem()) {
            if (held && event.isAttack()) {
                event.setSwingHand(false);
                event.setCanceled(true);
            }
            return;
        }
        if (held) {
            event.setSwingHand(false);
            event.setCanceled(true);
            return;
        }
        if (tap) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (event.getHand() != InteractionHand.MAIN_HAND || mc.level == null || mc.player == null
            || mc.player.isSpectator() || !(mc.hitResult instanceof BlockHitResult hit)
            || hit.getType() != HitResult.Type.BLOCK || hasOtherUse(mc.player.getMainHandItem())) {
            return;
        }
        BlockPos p = MachineFrameBlock.resolve(mc.level, hit.getBlockPos());
        BlockState state = mc.level.getBlockState(p);
        Dial found = state.getBlock() instanceof Tunable t ? t.dialAt(state, mc.level, p, hit.getLocation()) : null;
        if (found == null) {
            return;
        }
        press(mc, p, found);
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    /** Things that do something of their own to the blocks they are used on. */
    private static boolean hasOtherUse(ItemStack stack) {
        return stack.getItem() instanceof BlockItem || stack.getItem() instanceof ElectricalTool
            || AllItems.WRENCH.isIn(stack);
    }

    private static void press(Minecraft mc, BlockPos p, Dial found) {
        long now = Util.getMillis();
        // the server's news of a setting made a moment ago may still be on its way
        boolean again = dial != null && pos.equals(p) && dial.part() == found.part() && dial.last() == found.last()
            && dragged && now - letGoAt < TRUST_MS;
        int from = again ? sent : found.step();
        dial = found;
        pos = p;
        held = true;
        dragged = false;
        axis = 0;
        travelX = travelY = speed = 0;
        mouseX = mc.mouseHandler.xpos();
        mouseY = mc.mouseHandler.ypos();
        lastFrame = Util.getNanos();
        pressedAt = now;
        at = sent = lastTick = from;
    }

    private static void onFrame(RenderFrameEvent.Pre event) {
        if (!held) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.screen != null || !there(mc)) {
            letGo(mc, false);
            return;
        }
        long now = Util.getNanos();
        double dt = Math.max(1e-3, (now - lastFrame) / 1e9);
        lastFrame = now;
        double dx = mc.mouseHandler.xpos() - mouseX, dy = mouseY - mc.mouseHandler.ypos();
        mouseX += dx;
        mouseY -= dy;
        travelX += dx;
        travelY += dy;
        double d;
        if (axis == 0) {
            if (Math.max(Math.abs(travelX), Math.abs(travelY)) < SLACK) {
                d = 0;
            } else {
                axis = Math.abs(travelX) >= Math.abs(travelY) ? 1 : 2;
                dragged = true;
                d = 0;
            }
        } else {
            d = axis == 1 ? dx : dy;
        }
        speed += (Math.abs(d) / dt - speed) * Math.min(1, dt / 0.06);
        move(d * gain(mc));
        if (!mc.options.keyUse.isDown()) {
            letGo(mc, true);
        }
    }

    /** Positions the dial turns for a pixel of mouse travel: the slider's own scale, or less. */
    private static double gain(Minecraft mc) {
        double whole = dial.last() / (barWidth() * mc.getWindow().getGuiScale());
        if (dial.last() <= COARSE || whole <= FINE) {
            return whole;
        }
        double quick = Mth.clamp((speed - SLOW) / (QUICK - SLOW), 0, 1);
        return FINE + (whole - FINE) * quick;
    }

    private static void move(double by) {
        at += by;
        if (dial.round()) {
            at = Mth.positiveModulo(at, dial.last() + 1);
        } else {
            at = Mth.clamp(at, 0, dial.last());
        }
        int s = step();
        if (s != lastTick) {
            lastTick = s;
            if (!ticked) {
                ticked = true; // one sound a tick is enough
                float pitch = Mth.lerp((float) s / dial.last(), 1.15f, 1.5f);
                Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(AllSoundEvents.SCROLL_VALUE.getMainEvent(), pitch, 0.25f));
            }
        }
    }

    /** Whether the block is still there to turn, and in reach. */
    private static boolean there(Minecraft mc) {
        return mc.level.getBlockState(pos).getBlock() instanceof Tunable && mc.player.isAlive()
            && mc.player.canInteractWithBlock(pos, 4);
    }

    private static void letGo(Minecraft mc, boolean byHand) {
        held = false;
        letGoAt = Util.getMillis();
        boolean same = step() == sent && sent == dial.step();
        if (byHand && (!dragged || same && letGoAt - pressedAt < TAP_MS)) {
            // an ordinary click after all: have the game take it next tick
            tap = true;
            KeyMapping.click(mc.options.keyUse.getKey());
            return;
        }
        if (mc.getConnection() != null && byHand) {
            send(mc);
        }
    }

    private static void send(Minecraft mc) {
        if (step() != sent) {
            sent = step();
            PacketDistributor.sendToServer(new TunePayload(pos, dial.part(), sent));
        }
    }

    private static void onTick(ClientTickEvent.Post event) {
        ticked = false;
        tap = false; // the click passed on for a tap has been taken
        Minecraft mc = Minecraft.getInstance();
        if (!held || mc.level == null || !dial.live()) {
            return;
        }
        send(mc);
        BlockState state = mc.level.getBlockState(pos);
        if (dragged && state.getBlock() instanceof Tunable t) {
            t.preview(state, mc.level, pos, dial.part(), sent);
        }
    }

    /** The view stands still while the mouse turns a dial. */
    private static void onTurn(CalculatePlayerTurnEvent event) {
        if (held) {
            event.setMouseSensitivity(STILL);
            event.setCinematicCameraEnabled(false);
        }
    }

    private static void onScroll(InputEvent.MouseScrollingEvent event) {
        if (held) {
            dragged = true;
            at = Math.round(at);
            move(Math.signum(event.getScrollDeltaY()));
            event.setCanceled(true);
        }
    }

    // ---- the slider ------------------------------------------------------------------

    /** Width between the first position and the last, in GUI pixels. */
    private static int barWidth() {
        return Mth.clamp(dial.last() * 24, 60, 200);
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (dial == null || mc.options.hideGui || mc.screen != null || !held && (Util.getMillis() - letGoAt > LINGER_MS)) {
            return;
        }
        Font font = mc.font;
        Component hint = Component.translatable(held && dragged ? "voltaic.tuning.release" : "voltaic.tuning.drag",
            Component.keybind("key.use"));
        int bar = barWidth();
        int width = Math.max(bar + 24, Math.max(font.width(dial.title()), font.width(hint)) + 10);
        int left = (g.guiWidth() - width) / 2;
        int top = Math.min(g.guiHeight() / 2 + 24, g.guiHeight() - 100);
        g.fill(left, top, left + width, top + 46, PANEL);
        g.fill(left + 1, top - 1, left + width - 1, top, PANEL);
        g.fill(left + 1, top + 46, left + width - 1, top + 47, PANEL);
        int middle = g.guiWidth() / 2;
        g.drawString(font, dial.title(), middle - font.width(dial.title()) / 2, top + 3, LABEL, false);
        g.drawString(font, hint, middle - font.width(hint) / 2, top + 35, LABEL, false);

        int x = middle - bar / 2, y = top + 18;
        frame(g, x - 9, y - 3, bar + 18, 16);
        UIRenderHelper.drawStretched(g, x - 6, y, bar + 12, 10, 0, AllGuiTextures.VALUE_SETTINGS_BAR_BG);
        int piece = AllGuiTextures.VALUE_SETTINGS_BAR.getWidth() - 1;
        for (int w = 0; w < bar + 10; w += piece) {
            UIRenderHelper.drawCropped(g, x - 5 + w, y + 1, Math.min(piece, bar + 10 - w), 8, 0,
                AllGuiTextures.VALUE_SETTINGS_BAR);
        }
        // a mark at every position if there is room, else at every tenth of the way
        int marks = dial.last() <= bar / 8 ? dial.last() : dial.round() ? 8 : 10;
        for (int i = 0; i <= marks; i++) {
            AllGuiTextures.VALUE_SETTINGS_MILESTONE.render(g, x + Math.round((float) bar * i / marks) - 3, y + 1);
        }

        Component text = dial.text().apply(step());
        int cursor = font.width(text) / 2 * 2 + 3;
        // the cursor points at the setting and stays on the panel
        int cx = x + (int) Math.round(bar * (double) step() / dial.last()) - cursor / 2;
        cx = Mth.clamp(cx, middle - Math.max(width, cursor + 6) / 2 + 3, middle + Math.max(width, cursor + 6) / 2 - cursor - 3);
        g.pose().pushPose();
        g.pose().translate(0, 0, 10);
        AllGuiTextures.VALUE_SETTINGS_CURSOR_LEFT.render(g, cx - 3, y - 2);
        int side = AllGuiTextures.VALUE_SETTINGS_CURSOR.getWidth();
        for (int w = 0; w < cursor; w += side) {
            UIRenderHelper.drawCropped(g, cx + w, y - 2, Math.min(side, cursor - w), 14, 0, AllGuiTextures.VALUE_SETTINGS_CURSOR);
        }
        AllGuiTextures.VALUE_SETTINGS_CURSOR_RIGHT.render(g, cx + cursor, y - 2);
        g.drawString(font, text, cx + 2, y + 1, INK, false);
        g.pose().popPose();
    }

    /** Create's brass frame. */
    private static void frame(GuiGraphics g, int x, int y, int w, int h) {
        AllGuiTextures.BRASS_FRAME_TL.render(g, x, y);
        AllGuiTextures.BRASS_FRAME_TR.render(g, x + w - 4, y);
        AllGuiTextures.BRASS_FRAME_BL.render(g, x, y + h - 4);
        AllGuiTextures.BRASS_FRAME_BR.render(g, x + w - 4, y + h - 4);
        UIRenderHelper.drawStretched(g, x, y + 4, 3, h - 8, 0, AllGuiTextures.BRASS_FRAME_LEFT);
        UIRenderHelper.drawStretched(g, x + w - 3, y + 4, 3, h - 8, 0, AllGuiTextures.BRASS_FRAME_RIGHT);
        UIRenderHelper.drawCropped(g, x + 4, y, w - 8, 3, 0, AllGuiTextures.BRASS_FRAME_TOP);
        UIRenderHelper.drawCropped(g, x + 4, y + h - 3, w - 8, 3, 0, AllGuiTextures.BRASS_FRAME_BOTTOM);
    }
}
