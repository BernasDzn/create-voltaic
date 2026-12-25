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

import com.mojang.blaze3d.platform.Window;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.client.gui.Front;
import io.github.bernasdzn.voltaic.client.gui.Ink;
import io.github.bernasdzn.voltaic.client.gui.Key;
import io.github.bernasdzn.voltaic.client.gui.PanelScreen;
import io.github.bernasdzn.voltaic.content.telegraph.MorseTape;
import io.github.bernasdzn.voltaic.network.TapePunchPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * A length of Morse tape to read or to write: the hand perforator with the tape coming out of it, a
 * punched tape, or the paper a register inked. Nothing here reads the Morse for you: the holes and
 * the ink are all there is.
 */
public class TapeScreen extends PanelScreen {
    private static final int W = 440;
    /** Pixels of tape a punch takes. */
    private static final int STEP = 14;
    /** Pixels of tape a tick of the register's clockwork takes. */
    private static final int TICK = 3;
    /** How wide the paper is, as painted. */
    private static final int STRIP = 30;
    private static final int INK = 0xFF1D2A5A;

    private enum Mode { PUNCH, HOLES, INK }

    /** A bit of paper out of a hole, falling. */
    private static final class Chad {
        private double x;
        private double y;
        private double vx;
        private double vy;
    }

    private final Mode mode;
    @Nullable
    private final InteractionHand hand;
    private final String ink;
    private String holes;
    /** Where the tape lies: how many punches are through the head, or how far along it one looks. */
    private double at;
    private double to;
    /** When the pins last came down, and a length just torn off, sliding away. */
    private double punchedAt = -1;
    private String torn = "";
    private double tornAt;
    private final List<Chad> chads = new ArrayList<>();
    private final Random random = new Random();

    private TapeScreen(Component title, Mode mode, @Nullable InteractionHand hand, String tape) {
        super(title, mode == Mode.PUNCH ? Front.BRASS : Front.WOOD);
        this.mode = mode;
        this.hand = hand;
        holes = mode == Mode.INK ? "" : tape;
        ink = mode == Mode.INK ? tape : "";
        at = to = mode == Mode.PUNCH ? tape.length() : 0;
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
    public String guidePage() {
        return "radio/tape";
    }

    private int panelHeight() {
        return mode == Mode.PUNCH ? 150 : 116;
    }

    @Override
    protected boolean lowScrews() {
        return false;
    }

    @Override
    protected int scaleFor(Window w) {
        return whole(w, W + 6, panelHeight() + 6);
    }

    // ---- punching ----------------------------------------------------------------------------

    private boolean stillHeld() {
        return minecraft.player != null && hand != null && minecraft.player.getItemInHand(hand).is(VoltaicItems.TAPE_PUNCH.get());
    }

    /** Whether there is a roll of paper tape to tear the punched length off onto. */
    private boolean paper() {
        return minecraft.player != null && (minecraft.player.getAbilities().instabuild
            || minecraft.player.getInventory().countItem(VoltaicItems.PAPER_TAPE.get()) > 0);
    }

    private void punch(char ch) {
        if (!stillHeld() || holes.length() >= MorseTape.MAX_HOLES) {
            return;
        }
        holes += ch;
        to = holes.length();
        if (ch != ' ') {
            punchedAt = c.time;
            for (int i = 0; i < 2; i++) {
                Chad chad = new Chad();
                chad.vx = random.nextDouble(-26, 26);
                chad.vy = random.nextDouble(-40, 0);
                chad.y = i * 17;
                chads.add(chad);
            }
        }
        click(ch == ' ' ? 1.2f : 1.8f, 0.4f);
        send(false);
    }

    private void back() {
        if (stillHeld() && !holes.isEmpty()) {
            holes = holes.substring(0, holes.length() - 1);
            to = holes.length();
            click(1.0f, 0.4f);
            send(false);
        }
    }

    private void tear() {
        if (stillHeld() && !holes.isBlank() && paper()) {
            send(true);
            torn = holes;
            tornAt = c.time;
            holes = "";
            at = to = 0;
        }
    }

    private void send(boolean tear) {
        PacketDistributor.sendToServer(new TapePunchPayload(hand == InteractionHand.OFF_HAND, holes, tear));
    }

    @Override
    protected boolean key(int key, int scan) {
        if (mode == Mode.PUNCH) {
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                back();
                return true;
            }
            if (key == GLFW.GLFW_KEY_SPACE) {
                punch(' ');
                return true;
            }
            return false;
        }
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) {
            look(key == GLFW.GLFW_KEY_LEFT ? -80 : 80);
            return true;
        }
        if (key == GLFW.GLFW_KEY_HOME || key == GLFW.GLFW_KEY_END) {
            look(key == GLFW.GLFW_KEY_HOME ? -1e9 : 1e9);
            return true;
        }
        return false;
    }

    @Override
    public boolean charTyped(char ch, int modifiers) {
        if (mode == Mode.PUNCH && (ch == '.' || ch == '-')) {
            punch(ch);
            return true;
        }
        return super.charTyped(ch, modifiers);
    }

    // ---- looking along it ------------------------------------------------------------------

    private int length() {
        return (mode == Mode.INK ? ink.length() * TICK : holes.length() * STEP) + 24;
    }

    private void look(double pixels) {
        to = Mth.clamp(to + pixels, 0, Math.max(0, length() - window()));
    }

    private static int window() {
        return W - 2 * RAIL - 14;
    }

    // ---- drawing -----------------------------------------------------------------------------

    @Override
    protected void draw() {
        int h = panelHeight(), x = (wide - W) / 2, y = (high - h) / 2, in = x + RAIL + 7, w = window();
        front(x, y, W, h, title);
        at += (to - at) * (1 - Math.exp(-24 * dt));
        if (Math.abs(to - at) < 0.01) {
            at = to;
        }
        int ty = y + RAIL + HEAD;
        well(in, ty, w, 48);
        int sy = ty + 9;
        c.clip(in + 1, ty + 1, w - 2, 46);
        int head = in + w * 2 / 3;
        if (mode == Mode.PUNCH) {
            if (!torn.isEmpty()) {
                double gone = (c.time - tornAt) / 0.45;
                if (gone >= 1) {
                    torn = "";
                } else {
                    int end = (int) (head - gone * gone * (w * 2 / 3 + 40));
                    strip(in, end - in, sy, end - in);
                    holes(torn, end - torn.length() * (double) STEP, in, end, sy);
                }
            }
            int start = torn.isEmpty() ? in : head;
            strip(start, in + w - start, sy, (int) Math.round(head - at * STEP));
            holes(holes, head - at * STEP, start, in + w, sy);
        } else {
            strip(in, w, sy, (int) Math.round(in - at));
            if (mode == Mode.INK) {
                line(in + 12 - at, in, in + w, sy);
            } else {
                holes(holes, in + 12 - at, in, in + w, sy);
            }
            spot("tape", in, ty, w, 48).quiet().wheel(n -> look(-n * 60)).drag((dx, dy, mx, my) -> {
                look(-dx);
                at = to;
            });
        }
        // the paper goes in and out under the lips of the case
        for (int i = 0; i < 7; i++) {
            int shade = (int) (150 * (1 - i / 7.0)) << 24;
            c.fill(in + 1 + i, ty + 1, 1, 46, shade);
            c.fill(in + w - 2 - i, ty + 1, 1, 46, shade);
        }
        c.unclip();
        if (mode == Mode.PUNCH) {
            punching(in, ty, w, head);
        } else {
            reading(in, ty + 54, w);
        }
    }

    /** Paper from {@code x}, its grain moving with the tape. */
    private void strip(int x, int w, int y, int grain) {
        if (w <= 0) {
            return;
        }
        c.clip(x, y, w, STRIP + 2);
        int off = Math.floorMod(grain - x, 48);
        c.fill(x, y + STRIP, w, 2, 0x60000000);
        c.sprite("tape", x + off - 48, y, w + 96, STRIP);
        c.unclip();
    }

    /**
     * The feed holes all along, a punch apart, and the code holes above and below them: a dot has
     * its two in line, a dash has them staggered.
     */
    private void holes(String code, double origin, int left, int right, int y) {
        int from = (int) Math.floor((left - origin) / STEP) - 1, end = (int) Math.ceil((right - origin) / STEP) + 1;
        for (int i = from; i < end; i++) {
            int x = (int) Math.round(origin + i * STEP);
            c.sprite("tape_feed", x + 5, y + 13, 4, 4);
            char ch = i < 0 || i >= code.length() ? ' ' : code.charAt(i);
            if (ch != ' ') {
                c.sprite("tape_hole", ch == '.' ? x + 4 : x, y + 3, 7, 7);
                c.sprite("tape_hole", ch == '.' ? x + 4 : x + 7, y + 20, 7, 7);
            }
        }
    }

    /** The register's pen line: along the middle while idle, above it while the magnet holds the pen. */
    private void line(double origin, int left, int right, int y) {
        int from = Math.max(0, (int) Math.floor((left - origin) / TICK) - 1);
        int end = Math.min(ink.length(), (int) Math.ceil((right - origin) / TICK) + 1);
        for (int i = from; i < end; i++) {
            int x = (int) Math.round(origin + i * TICK);
            boolean mark = ink.charAt(i) == '1', was = i > 0 && ink.charAt(i - 1) == '1';
            c.fill(x, y + (mark ? 9 : 18), TICK, mark ? 3 : 2, mark ? INK : Ink.alpha(INK, 0.6));
            if (mark != was) {
                c.fill(x, y + 10, 1, 9, Ink.alpha(INK, 0.6));
            }
        }
    }

    private void punching(int x, int y, int w, int head) {
        boolean down = c.time - punchedAt < 0.09;
        c.sprite("shadow", head - 27, y - 1, 32, 54);
        c.sprite(down ? "punch_down" : "punch", head - 24, y + 1 + (down ? 1 : 0), 24, 46);
        for (int i = chads.size() - 1; i >= 0; i--) {
            Chad chad = chads.get(i);
            chad.vy += 420 * dt;
            chad.x += chad.vx * dt;
            chad.y += chad.vy * dt;
            if (chad.y > 60) {
                chads.remove(i);
            } else {
                c.fill((int) Math.round(head - 13 + chad.x), (int) Math.round(y + 14 + chad.y), 2, 2, 0xFFF3EEDB);
            }
        }
        int ky = y + 55, kw = (w - 10 - 44 - 80) / 3;
        boolean room = holes.length() < MorseTape.MAX_HOLES;
        morse("dot", '.', x, ky, kw, room);
        morse("dash", '-', x + kw + 3, ky, kw, room);
        morse("space", ' ', x + 2 * (kw + 3), ky, kw, room);
        int sx = x + 3 * (kw + 3) + 3;
        new Key(this, "back", sx, ky, 40, 32).icon("back").works(!holes.isEmpty())
            .tip(Component.translatable("voltaic.tape.key_back"), Component.translatable("voltaic.tape.key_back.tip")).press(this::back);
        boolean paper = paper();
        new Key(this, "tear", sx + 43, ky, 80, 32).icon("tear").label(Component.translatable("voltaic.tape.tear")).works(!holes.isBlank() && paper)
            .tip(Component.translatable("voltaic.tape.tear"), Component.translatable(paper ? "voltaic.tape.tear.tip" : "voltaic.tape.no_paper"))
            .press(this::tear);
        Component hint = Component.translatable(!paper ? "voltaic.tape.no_paper" : "voltaic.tape.punch_hint");
        write(hint, x + 1, ky + 40);
        String count = holes.length() + " / " + MorseTape.MAX_HOLES;
        write(Component.literal(count), x + w - 1 - c.font.width(count), ky + 40);
    }

    /** One of the big keys, with its sign on it. */
    private void morse(String name, char punched, int x, int y, int w, boolean room) {
        Component label = Component.translatable("voltaic.tape.key_" + name);
        new Key(this, name, x, y, w, 32).cream().icon(name).label(label).works(room)
            .tip(label, Component.translatable("voltaic.tape.key_" + name + ".tip")).press(() -> punch(punched));
    }

    private void reading(int x, int y, int w) {
        double most = Math.max(0, length() - w);
        if (most > 0) {
            // where along the tape one looks, as a slider to drag
            int size = Math.max(24, (int) ((double) w * w / length()));
            int left = x + (int) Math.round((w - size) * Mth.clamp(at / most, 0, 1));
            c.sprite("track", x, y + 1, w, 6);
            boolean hot = spot("bar", x, y, w, 8).quiet().drag((dx, dy, mx, my) -> {
                look(dx * most / Math.max(1, w - size));
                at = to;
            }).hot;
            c.sprite(hot || held("bar") ? "thumb_hot" : "thumb", left, y + 1, size, 6);
        }
        write(Component.translatable(mode == Mode.INK ? "voltaic.tape.read_ink" : "voltaic.tape.read_holes"), x + 1, y + 13);
        String count = String.valueOf(holes.length());
        if (mode == Mode.HOLES) {
            Component punches = Component.translatable("voltaic.tape.punches", count);
            write(punches, x + w - 1 - c.font.width(punches), y + 13);
        }
    }
}
