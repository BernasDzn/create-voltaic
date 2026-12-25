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
package io.github.bernasdzn.voltaic.client.gui;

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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * What the mod's menus and the guide draw on for one frame: a {@link GuiGraphics} in their own
 * pixels, which are {@link #scale} of the window's (a whole number, whatever the player's GUI
 * scale, so text stays sharp and a page holds the same amount). It knows the mouse, clips to
 * nested boxes, and keeps the tooltip to show once everything else is drawn.
 */
public final class Canvas {
    public final GuiGraphics g;
    public final Font font;
    /** Where its sprites are, "guide/" or "panel/". */
    private final String folder;
    /** Window pixels to one of these. */
    public final int scale;
    public final int width;
    public final int height;
    public final double mx;
    public final double my;
    public final float partialTick;
    /** Seconds, for things that move. */
    public final double time;

    private final Deque<int[]> clips = new ArrayDeque<>();
    private boolean covered;
    @Nullable
    private List<Component> tip;
    private ItemStack tipItem = ItemStack.EMPTY;

    public Canvas(String folder, GuiGraphics g, int scale, int width, int height, double mx, double my, float partialTick,
                  double time) {
        this.folder = folder;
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
    public boolean over(double x, double y, double w, double h) {
        if (covered || mx < x || my < y || mx >= x + w || my >= y + h) {
            return false;
        }
        int[] c = clips.peek();
        return c == null || mx >= c[0] && my >= c[1] && mx < c[0] + c[2] && my < c[1] + c[3];
    }

    /** While something lies over the rest, nothing below it feels the mouse. */
    public void cover(boolean covered) {
        this.covered = covered;
    }

    public void tip(List<Component> lines) {
        tip = lines;
        tipItem = ItemStack.EMPTY;
    }

    public void tip(Component line) {
        tip(List.of(line));
    }

    public void tip(ItemStack item) {
        tip(item, List.of());
    }

    /** An item's own tooltip, with {@code notes} under it. */
    public void tip(ItemStack item, List<Component> notes) {
        tipItem = item;
        tip = notes;
    }

    public static int fontWidth(Component s) {
        return Minecraft.getInstance().font.width(s);
    }

    @Nullable
    public List<Component> tipLines() {
        return tip;
    }

    public ItemStack tipItem() {
        return tipItem;
    }

    // ---- clipping -------------------------------------------------------------------------

    /** The part of a box that shows through the clip, as x, y, w, h; null when nothing does or something covers it. */
    @Nullable
    int[] shown(int x, int y, int w, int h) {
        int[] c = clips.peek();
        int x1 = x + w, y1 = y + h;
        if (c != null) {
            x = Math.max(x, c[0]);
            y = Math.max(y, c[1]);
            x1 = Math.min(x1, c[0] + c[2]);
            y1 = Math.min(y1, c[1] + c[3]);
        }
        return covered || x1 <= x || y1 <= y ? null : new int[] {x, y, x1 - x, y1 - y};
    }

    public void clip(int x, int y, int w, int h) {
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

    public void unclip() {
        clips.pop();
        scissor();
    }

    /** Whether any of this box is inside the current clip. */
    public boolean visible(int y, int h) {
        int[] c = clips.peek();
        return c == null || y < c[1] + c[3] && y + h > c[1];
    }

    /** Puts the clip back after something else has used the scissor. */
    public void scissor() {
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

    public void fill(int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + h, color);
    }

    public void outline(int x, int y, int w, int h, int color) {
        g.renderOutline(x, y, w, h, color);
    }

    public void sprite(String name, int x, int y, int w, int h) {
        RenderSystem.enableBlend();
        g.blitSprite(Voltaic.asResource(folder + name), x, y, w, h);
    }

    /** A sprite in white and greys, in the colour given. */
    public void sprite(String name, int x, int y, int w, int h, int color) {
        g.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f);
        sprite(name, x, y, w, h);
        g.setColor(1, 1, 1, 1);
    }

    /** One of the 12-pixel icons, tinted. */
    public void icon(String name, int x, int y, int color) {
        sprite("icon_" + name, x, y, 13, 13, color);
    }

    /** Cell {@code (col, row)} of a sheet of equal cells, tinted. */
    void cell(ResourceLocation sheet, int col, int row, int w, int h, int cols, int rows, int x, int y, int color) {
        RenderSystem.enableBlend();
        g.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f);
        g.blit(sheet, x, y, col * w, row * h, w, h, cols * w, rows * h);
        g.setColor(1, 1, 1, 1);
    }

    public void item(ItemStack stack, int x, int y) {
        g.renderItem(stack, x, y);
    }

    /** An item {@code size} pixels across instead of 16. */
    public void item(ItemStack stack, int x, int y, float size) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size / 16, size / 16, 1);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }

    public int text(String s, int x, int y, int color) {
        return g.drawString(font, s, x, y, color, false);
    }

    public int text(Component s, int x, int y, int color) {
        return g.drawString(font, s, x, y, color, false);
    }

    public int text(FormattedCharSequence s, int x, int y, int color) {
        return g.drawString(font, s, x, y, color, false);
    }

    public void centred(Component s, int x, int y, int color) {
        text(s, x - font.width(s) / 2, y, color);
    }

    /** Text {@code k} times its size. */
    public void big(FormattedCharSequence s, int x, int y, float k, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(k, k, 1);
        g.drawString(font, s, 0, 0, color, false);
        g.pose().popPose();
    }

    /** One line of text, cut short with an ellipsis to fit {@code w} pixels. */
    public FormattedCharSequence fit(Component s, int w) {
        if (font.width(s) <= w) {
            return s.getVisualOrderText();
        }
        return net.minecraft.locale.Language.getInstance().getVisualOrder(net.minecraft.network.chat.FormattedText
            .composite(font.substrByWidth(s, w - font.width("…")), net.minecraft.network.chat.FormattedText.of("…")));
    }

    /** A straight line of any slope, {@code w} pixels thick. */
    public void line(double x0, double y0, double x1, double y1, double w, int color) {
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
    public void path(List<double[]> points, double w, int color) {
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
    public List<FormattedCharSequence> wrap(Component s, int w) {
        return new ArrayList<>(font.split(s, w));
    }
}
