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
package io.github.bernasdzn.voltaic.client.telegraph;

import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.telegraph.MorseTape;
import io.github.bernasdzn.voltaic.network.TapePunchPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * A length of Morse tape held up to read: the hand perforator's keys and the tape coming
 * out of it, a punched tape, or the paper a register inked. Nothing here reads the Morse
 * for you: the holes and the ink are all there is.
 */
public class TapeScreen extends Screen {
    private static final int PAPER = 0xFFEFE6CC, PAPER_EDGE = 0xFFC9BC98, HOLE = 0xFF2A2420, FEED = 0xFF6E6250,
        INK = 0xFF1D2A4A, HEAD = 0xFFB83A33, BACK = 0xC0101010;
    /** Pixels of tape a punch takes. */
    private static final int STEP = 8;
    /** Pixels of tape a tick of the register's clockwork takes. */
    private static final int TICK = 2;
    private static final int STRIP = 30;

    private enum Mode { PUNCH, HOLES, INK }

    private final Mode mode;
    private final InteractionHand hand;
    private final String ink;
    private String holes;
    /** Pixels scrolled from the start (view modes). */
    private double scroll;

    private TapeScreen(Component title, Mode mode, InteractionHand hand, String tape) {
        super(title);
        this.mode = mode;
        this.hand = hand;
        this.holes = mode == Mode.INK ? "" : tape;
        this.ink = mode == Mode.INK ? tape : "";
    }

    public static void punch(InteractionHand hand) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        ItemStack stack = mc.player.getItemInHand(hand);
        mc.setScreen(new TapeScreen(stack.getHoverName(), Mode.PUNCH, hand, MorseTape.holes(stack)));
    }

    public static void view(Component title, String tape, boolean inked) {
        Minecraft.getInstance().setScreen(new TapeScreen(title, inked ? Mode.INK : Mode.HOLES, null, tape));
    }

    @Override
    protected void init() {
        if (mode != Mode.PUNCH) {
            return;
        }
        int y = height / 2 + 34, w = 52, gap = 6, x = width / 2 - (5 * w + 4 * gap) / 2;
        addRenderableWidget(Button.builder(Component.translatable("voltaic.tape.key_dot"), b -> type('.'))
            .bounds(x, y, w, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("voltaic.tape.key_dash"), b -> type('-'))
            .bounds(x + (w + gap), y, w, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("voltaic.tape.key_space"), b -> type(' '))
            .bounds(x + 2 * (w + gap), y, w, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("voltaic.tape.key_back"), b -> backspace())
            .bounds(x + 3 * (w + gap), y, w, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("voltaic.tape.tear"), b -> tear())
            .bounds(x + 4 * (w + gap), y, w, 20).build());
    }

    private boolean stillHeld() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && hand != null && mc.player.getItemInHand(hand).is(VoltaicItems.TAPE_PUNCH.get());
    }

    private void type(char c) {
        if (!stillHeld() || holes.length() >= MorseTape.MAX_HOLES) {
            return;
        }
        holes += c;
        click(c == ' ' ? 1.2f : 1.8f);
        send(false);
    }

    private void backspace() {
        if (!stillHeld() || holes.isEmpty()) {
            return;
        }
        holes = holes.substring(0, holes.length() - 1);
        click(1.0f);
        send(false);
    }

    private void tear() {
        if (!stillHeld() || holes.isBlank()) {
            return;
        }
        send(true);
        holes = "";
    }

    private void send(boolean tear) {
        PacketDistributor.sendToServer(new TapePunchPayload(hand == InteractionHand.OFF_HAND, holes, tear));
    }

    private static void click(float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), pitch, 0.4f));
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (mode == Mode.PUNCH) {
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                backspace();
                return true;
            }
            if (key == GLFW.GLFW_KEY_SPACE) {
                type(' ');
                return true;
            }
        } else if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) {
            scrollBy(key == GLFW.GLFW_KEY_LEFT ? -40 : 40);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (mode == Mode.PUNCH && (c == '.' || c == '-')) {
            type(c);
            return true;
        }
        return super.charTyped(c, modifiers);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (mode != Mode.PUNCH) {
            scrollBy(-(dy != 0 ? dy : dx) * 24);
            return true;
        }
        return super.mouseScrolled(x, y, dx, dy);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (mode != Mode.PUNCH) {
            scrollBy(-dx);
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    private int tapeLength() {
        return mode == Mode.INK ? ink.length() * TICK : holes.length() * STEP;
    }

    private void scrollBy(double px) {
        int window = width - 40;
        scroll = Mth.clamp(scroll + px, 0, Math.max(0, tapeLength() + 16 - window));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int left = 20, right = width - 20, cy = height / 2;
        int top = cy - STRIP / 2, bottom = cy + STRIP / 2;
        g.drawCenteredString(font, title, width / 2, top - 34, 0xFFFFFF);
        g.fill(left, top - 1, right, bottom + 1, PAPER_EDGE);
        g.fill(left, top, right, bottom, PAPER);
        g.enableScissor(left, top, right, bottom);
        // where the tape starts on screen: punching, its end sits under the punch head
        // two-thirds of the way across; reading, it starts at the left and scrolls
        double origin = mode == Mode.PUNCH ? left + (right - left) * 2 / 3.0 - holes.length() * STEP
            : left + 8 - scroll;
        if (mode == Mode.INK) {
            drawInk(g, origin, left, right, cy);
        } else {
            drawHoles(g, origin, left, right, top, bottom, cy);
        }
        g.disableScissor();
        if (mode == Mode.PUNCH) {
            int hx = (int) Math.round(left + (right - left) * 2 / 3.0);
            g.fill(hx, top - 6, hx + 1, bottom + 6, HEAD);
            g.drawCenteredString(font, Component.translatable("voltaic.tape.punch_hint"), width / 2, bottom + 12, 0xA0A0A0);
            g.drawCenteredString(font, Component.translatable("voltaic.tape.punched", holes.length(), MorseTape.MAX_HOLES),
                width / 2, top - 20, 0xC0C0C0);
        } else {
            g.drawCenteredString(font, Component.translatable(mode == Mode.INK ? "voltaic.tape.read_ink" : "voltaic.tape.read_holes"),
                width / 2, bottom + 12, 0xA0A0A0);
        }
    }

    private void drawHoles(GuiGraphics g, double origin, int left, int right, int top, int bottom, int cy) {
        // feed holes all along, a punch apart, and the code holes above and below them: a dot
        // punches both in line, a dash punches them staggered
        int from = Math.max(0, (int) Math.floor((left - origin) / STEP) - 1);
        int to = (int) Math.ceil((right - origin) / STEP) + 1;
        for (int i = from; i < to; i++) {
            int x = (int) Math.round(origin + i * STEP);
            g.fill(x + 3, cy - 1, x + 5, cy + 1, FEED);
            if (i >= holes.length()) {
                continue;
            }
            char c = holes.charAt(i);
            if (c == '.') {
                g.fill(x + 2, top + 4, x + 6, top + 8, HOLE);
                g.fill(x + 2, bottom - 8, x + 6, bottom - 4, HOLE);
            } else if (c == '-') {
                g.fill(x, top + 4, x + 4, top + 8, HOLE);
                g.fill(x + 5, bottom - 8, x + 9, bottom - 4, HOLE);
            }
        }
    }

    private void drawInk(GuiGraphics g, double origin, int left, int right, int cy) {
        int from = Math.max(0, (int) Math.floor((left - origin) / TICK) - 1);
        int to = Math.min(ink.length(), (int) Math.ceil((right - origin) / TICK) + 1);
        for (int i = from; i < to; i++) {
            int x = (int) Math.round(origin + i * TICK);
            boolean mark = ink.charAt(i) == '1';
            // the pen rides on the paper's centre line when idle and lifts onto the mark line when pulled
            int y = mark ? cy - 4 : cy + 3;
            g.fill(x, y, x + TICK, y + 2, mark ? INK : 0x401D2A4A);
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, BACK);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
