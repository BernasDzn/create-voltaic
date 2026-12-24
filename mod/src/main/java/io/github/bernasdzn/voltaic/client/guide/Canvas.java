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
package io.github.bernasdzn.voltaic.client.guide;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.bernasdzn.voltaic.Voltaic;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * What the guide draws on for one frame: a {@link GuiGraphics} in the guide's own pixels, which
 * are {@link #scale} of the window's (a whole number, whatever the player's GUI scale, so text
 * stays sharp and a page holds the same amount). It knows the mouse, clips to nested boxes, and
 * keeps the tooltip to show once everything else is drawn.
 */
final class Canvas {
    final GuiGraphics g;
    final Font font;
    /** Window pixels to a guide pixel. */
    final int scale;
    final int width;
    final int height;
    final double mx;
    final double my;
    final float partialTick;
    /** Seconds, for things that move. */
    final double time;

    private final Deque<int[]> clips = new ArrayDeque<>();
    private boolean covered;
    @Nullable
    private List<Component> tip;
    private ItemStack tipItem = ItemStack.EMPTY;

    Canvas(GuiGraphics g, int scale, int width, int height, double mx, double my, float partialTick, double time) {
        this.g = g;
        this.font = Minecraft.getInstance().font;
        this.scale = scale;
        this.width = width;
        this.height = height;
        this.mx = mx;
        this.my = my;
        this.partialTick = partialTick;
        this.time = time;
    }

    // ---- the mouse ------------------------------------------------------------------------

    /** Whether the mouse is in this box, and nothing drawn later or clipped away is in between. */
    boolean over(double x, double y, double w, double h) {
        if (covered || mx < x || my < y || mx >= x + w || my >= y + h) {
            return false;
        }
        int[] c = clips.peek();
        return c == null || mx >= c[0] && my >= c[1] && mx < c[0] + c[2] && my < c[1] + c[3];
    }

    /** While something lies over the rest, nothing below it feels the mouse. */
    void cover(boolean covered) {
        this.covered = covered;
    }

    void tip(List<Component> lines) {
        tip = lines;
        tipItem = ItemStack.EMPTY;
    }

    void tip(Component line) {
        tip(List.of(line));
    }

    void tip(ItemStack item) {
        tip(item, List.of());
    }

    /** An item's own tooltip, with {@code notes} under it. */
    void tip(ItemStack item, List<Component> notes) {
        tipItem = item;
        tip = notes;
    }

    static int fontWidth(Component s) {
        return Minecraft.getInstance().font.width(s);
    }

    @Nullable
    List<Component> tipLines() {
        return tip;
    }

    ItemStack tipItem() {
        return tipItem;
    }

    // ---- clipping -------------------------------------------------------------------------

    void clip(int x, int y, int w, int h) {
        int[] c = clips.peek();
        int x1 = x + w, y1 = y + h;
        if (c != null) {
            x = Math.max(x, c[0]);
            y = Math.max(y, c[1]);
            x1 = Math.min(x1, c[0] + c[2]);
            y1 = Math.min(y1, c[1] + c[3]);
        }
        clips.push(new int[] {x, y, Math.max(0, x1 - x), Math.max(0, y1 - y)});
        scissor();
    }

    void unclip() {
        clips.pop();
        scissor();
    }

    /** Whether any of this box is inside the current clip. */
    boolean visible(int y, int h) {
        int[] c = clips.peek();
        return c == null || y < c[1] + c[3] && y + h > c[1];
    }

    /** Puts the clip back after something else has used the scissor. */
    void scissor() {
        g.flush();
        int[] c = clips.peek();
        if (c == null) {
            RenderSystem.disableScissor();
        } else {
            Window w = Minecraft.getInstance().getWindow();
            RenderSystem.enableScissor(c[0] * scale, w.getHeight() - (c[1] + c[3]) * scale, c[2] * scale, c[3] * scale);
        }
    }

    // ---- drawing --------------------------------------------------------------------------

    void fill(int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + h, color);
    }

    void outline(int x, int y, int w, int h, int color) {
        g.renderOutline(x, y, w, h, color);
    }

    void sprite(String name, int x, int y, int w, int h) {
        RenderSystem.enableBlend();
        g.blitSprite(Voltaic.asResource("guide/" + name), x, y, w, h);
    }

    /** One of the 12-pixel icons, tinted. */
    void icon(String name, int x, int y, int color) {
        g.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f);
        sprite("icon_" + name, x, y, 13, 13);
        g.setColor(1, 1, 1, 1);
    }

    void item(ItemStack stack, int x, int y) {
        g.renderItem(stack, x, y);
    }

    /** An item {@code size} pixels across instead of 16. */
    void item(ItemStack stack, int x, int y, float size) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size / 16, size / 16, 1);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }

    int text(String s, int x, int y, int color) {
        return g.drawString(font, s, x, y, color, false);
    }

    int text(Component s, int x, int y, int color) {
        return g.drawString(font, s, x, y, color, false);
    }

    int text(FormattedCharSequence s, int x, int y, int color) {
        return g.drawString(font, s, x, y, color, false);
    }

    void centred(Component s, int x, int y, int color) {
        text(s, x - font.width(s) / 2, y, color);
    }

    /** Text {@code k} times its size. */
    void big(FormattedCharSequence s, int x, int y, float k, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(k, k, 1);
        g.drawString(font, s, 0, 0, color, false);
        g.pose().popPose();
    }

    /** One line of text, cut short with an ellipsis to fit {@code w} pixels. */
    FormattedCharSequence fit(Component s, int w) {
        if (font.width(s) <= w) {
            return s.getVisualOrderText();
        }
        return net.minecraft.locale.Language.getInstance().getVisualOrder(net.minecraft.network.chat.FormattedText
            .composite(font.substrByWidth(s, w - font.width("…")), net.minecraft.network.chat.FormattedText.of("…")));
    }

    /** A straight line of any slope, {@code w} pixels thick. */
    void line(double x0, double y0, double x1, double y1, double w, int color) {
        double dx = x1 - x0, dy = y1 - y0;
        double len = Math.hypot(dx, dy);
        if (!(len > 1e-6)) {
            return;
        }
        double nx = -dy / len * w / 2, ny = dx / len * w / 2;
        Matrix4f m = g.pose().last().pose();
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
        vc.addVertex(m, (float) (x0 + nx), (float) (y0 + ny), 0).setColor(color);
        vc.addVertex(m, (float) (x1 + nx), (float) (y1 + ny), 0).setColor(color);
        vc.addVertex(m, (float) (x1 - nx), (float) (y1 - ny), 0).setColor(color);
        vc.addVertex(m, (float) (x0 - nx), (float) (y0 - ny), 0).setColor(color);
    }

    /** Joined lines through the points; a NaN breaks them. Flushes what it drew. */
    void path(List<double[]> points, double w, int color) {
        double[] last = null;
        for (double[] p : points) {
            if (Double.isNaN(p[1]) || Double.isNaN(p[0])) {
                last = null;
                continue;
            }
            if (last != null) {
                line(last[0], last[1], p[0], p[1], w, color);
            }
            last = p;
        }
        g.flush();
    }

    /** Wraps to {@code w} pixels. */
    List<FormattedCharSequence> wrap(Component s, int w) {
        return new ArrayList<>(font.split(s, w));
    }
}
