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

import io.github.bernasdzn.voltaic.client.gui.Canvas;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * An instrument as its holder sees it: held up beside the hotbar, on the side of the hand it is in, with
 * a needle over a paper scale. How it comes and goes, where it stands, and how its needle moves.
 */
final class HeldMeter {
    static final int W = 126, DIAL = 48;
    /** Seconds it takes to come up and to go down. */
    private static final float COMES = 0.22f, GOES = 0.16f;
    /** How quickly the needle swings, in radians a second, and how little it overshoots. */
    private static final double SWING = 13, DAMPED = 0.62;
    /** Half the angle the scale goes round, how long the needle is, and how far its pivot lies under the scale's top edge. */
    private static final double WIDE = 0.72, RADIUS = 68;
    private static final int PIVOT = 78;
    static final int PRINT = 0xFF33241C;

    private final Class<? extends Item> kind;
    private final Ease.Clock clock = new Ease.Clock();
    private float shown, tall, dt;
    /** Where the needle is, from 0 to 1, and how fast it goes. */
    double needle, speed;

    HeldMeter(Class<? extends Item> kind) {
        this.kind = kind;
    }

    void init() {
        NeoForge.EVENT_BUS.addListener(this::onHand);
    }

    /** The one at the edge of the screen is the one in the hand: it isn't seen twice. */
    private void onHand(RenderHandEvent event) {
        if (shown > 0.5f && kind.isInstance(event.getItemStack().getItem())) {
            event.setCanceled(true);
        }
    }

    @Nullable
    InteractionHand hand(@Nullable LocalPlayer player) {
        if (player != null && !player.isSpectator()) {
            for (InteractionHand h : InteractionHand.values()) {
                if (kind.isInstance(player.getItemInHand(h).getItem())) {
                    return h;
                }
            }
        }
        return null;
    }

    /** Once a frame, before anything is drawn. False when it is away. */
    boolean step(@Nullable InteractionHand hand) {
        dt = clock.step();
        shown = Ease.turn(shown, hand != null, hand != null ? COMES : GOES, dt);
        if (shown == 0) {
            needle = speed = 0;
            tall = 0;
        }
        return shown > 0;
    }

    /** The needle follows what is read like one on a spring in oil. */
    void swing(double to) {
        for (int i = 0; i < 4; i++) {
            speed += (SWING * SWING * (Mth.clamp(to, 0, 1) - needle) - 2 * DAMPED * SWING * speed) * dt / 4;
            needle = Mth.clamp(needle + speed * dt / 4, -0.04, 1.06);
        }
    }

    /** What to draw on, in whole window pixels. */
    Canvas canvas(GuiGraphics g, DeltaTracker delta) {
        var window = Minecraft.getInstance().getWindow();
        double gui = window.getGuiScale();
        int wide = window.getWidth(), high = window.getHeight();
        int scale = Math.max(1, (int) Math.min(gui, Math.min(((wide - 182 * gui) / 2 - 8) / W, high * 0.38 / 116)));
        return new Canvas("panel/", g, scale, wide / scale, high / scale, -1, -1, delta.getGameTimeDeltaPartialTick(false), 0);
    }

    /** Draws the empty case, {@code all} pixels tall or on the way there, and says where it is; {@link #close} when its face is done. */
    Place open(Canvas c, @Nullable InteractionHand hand, String sprite, int all) {
        tall = tall == 0 ? all : Mth.lerp(Ease.part(18, dt), tall, all);
        int h = Math.round(tall);
        LocalPlayer player = Minecraft.getInstance().player;
        boolean left = player != null && hand != null && (hand == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.LEFT);
        int x = left ? 6 : c.width - W - 6, y = c.height - 5 - h + Math.round((1 - Ease.smooth(shown)) * (h + 12));
        float k = (float) (c.scale / Minecraft.getInstance().getWindow().getGuiScale());
        c.g.pose().pushPose();
        c.g.pose().scale(k, k, 1);
        c.sprite("shadow", x - 4, y - 3, W + 8, h + 9);
        c.sprite(sprite, x, y, W, h);
        return new Place(x, y, h);
    }

    void close(Canvas c) {
        c.g.flush();
        c.g.pose().popPose();
    }

    record Place(int x, int y, int h) {}

    // ---- the dial --------------------------------------------------------------------------------

    /** A point of the scale: {@code at} from 0 to 1 along it, {@code r} from the pivot. */
    private static int px(int x, int w, double at, double r) {
        return (int) Math.round(x + w / 2 + Math.sin((at * 2 - 1) * WIDE) * r);
    }

    private static int py(int y, double at, double r) {
        return (int) Math.round(y + PIVOT - Math.cos((at * 2 - 1) * WIDE) * r);
    }

    /** Where a mark goes, {@code in} pixels inside the scale. */
    static int[] point(int x, int y, int w, double at, double in) {
        return new int[] {px(x, w, at, RADIUS - in), py(y, at, RADIUS - in)};
    }

    /** The line of the scale. */
    static void arc(Canvas c, int x, int y, int w) {
        int last = Integer.MIN_VALUE;
        for (double at = 0; at <= 1; at += 0.004) {
            int ax = px(x, w, at, RADIUS);
            if (ax != last) {
                c.fill(ax, py(y, at, RADIUS), 1, 1, PRINT);
                last = ax;
            }
        }
    }

    /** A band of colour under the line, between two places along it. */
    static void band(Canvas c, int x, int y, int w, double from, double to, int wide, int colour) {
        int end = px(x, w, to, RADIUS);
        for (int ax = px(x, w, from, RADIUS); ax < end; ax++) {
            double off = ax - x - w / 2;
            int top = (int) Math.round(y + PIVOT - Math.sqrt(RADIUS * RADIUS - off * off));
            c.fill(ax, top, 1, wide + 1, colour);
        }
    }

    static void tick(Canvas c, int x, int y, int w, double at, int length) {
        for (double d = RADIUS - length; d < RADIUS; d++) {
            c.fill(px(x, w, at, d), py(y, at, d), 1, 1, PRINT);
        }
    }

    /** The needle over whatever is printed, and the brow over both. */
    void needle(Canvas c, int x, int y, int w, String brow) {
        double a = (Mth.clamp(needle, -0.04, 1.06) * 2 - 1) * WIDE;
        double sx = Math.sin(a), sy = -Math.cos(a);
        int px = x + w / 2, py = y + PIVOT;
        c.clip(x + 2, y + 2, w - 4, DIAL - 6);
        c.line(px + sx * 30 + 1, py + sy * 30 + 1, px + sx * (RADIUS - 1) + 1, py + sy * (RADIUS - 1) + 1, 1, 0x50000000);
        c.line(px + sx * 30, py + sy * 30, px + sx * (RADIUS - 1), py + sy * (RADIUS - 1), 1, 0xFFB5281F);
        c.unclip();
        c.sprite(brow, x, y, w, DIAL);
    }
}
