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
package io.github.bernasdzn.voltaic.client.board;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * The saved board layouts, as a searchable list with a preview of the one under the
 * mouse. Clicking one loads it into the drafting table it was opened from.
 */
public class LayoutsScreen extends Screen {
    private static final int W = 300;
    private static final int H = 200;
    private static final int LIST_X = 6;
    private static final int LIST_Y = 22;
    private static final int LIST_W = 150;
    private static final int ROW = 20;
    private static final int ROWS = 7;
    private static final int PREVIEW = 128; // 16 points at 8 px
    private static final int PREVIEW_X = W - PREVIEW - 8;
    private static final int PREVIEW_Y = 22;

    private static final int FRAME = 0xFF3B2A1C;
    private static final int FRAME_EDGE = 0xFF6B4E33;
    private static final int PAPER = 0xFF1C2833;
    private static final int TEXT = 0xFFE8DCC0;
    private static final int DIM = 0xFF9A8E78;
    private static final int BAD = 0xFFE06050;
    private static final int COPPER = 0xFFCF7D3D;
    private static final int PART = 0xFFB8C4D0;

    private final Screen parent;
    private final Consumer<BoardDesign> onPick;
    private List<LayoutLibrary.Entry> all = List.of();
    private final List<LayoutLibrary.Entry> shown = new ArrayList<>();
    private int scroll;
    private int left;
    private int top;
    private EditBox search;
    @Nullable
    private LayoutLibrary.Entry hovered;

    public LayoutsScreen(Screen parent, Consumer<BoardDesign> onPick) {
        super(Component.translatable("voltaic.layouts.title"));
        this.parent = parent;
        this.onPick = onPick;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        all = new ArrayList<>(LayoutLibrary.list());
        all.addAll(LayoutLibrary.readyMade());
        String query = search == null ? "" : search.getValue();
        search = new EditBox(font, left + LIST_X, top + 6 + 0, LIST_W, 12, Component.translatable("voltaic.drafting.search"));
        search.setHint(Component.translatable("voltaic.drafting.search").withStyle(ChatFormatting.DARK_GRAY));
        search.setValue(query);
        search.setResponder(q -> filter());
        addRenderableWidget(search);
        filter();
        int by = top + H - 22;
        addRenderableWidget(Button.builder(Component.translatable("voltaic.layouts.open_folder"), b -> openFolder())
            .bounds(left + 6, by, 90, 16).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> onClose())
            .bounds(left + W - 66, by, 60, 16).build());
    }

    private void filter() {
        String q = search.getValue().trim().toLowerCase(Locale.ROOT);
        shown.clear();
        for (LayoutLibrary.Entry e : all) {
            if (q.isEmpty() || e.name().toLowerCase(Locale.ROOT).contains(q)
                || e.group() != null && e.group().contains(q)) {
                shown.add(e);
            }
        }
        scroll = Math.max(0, Math.min(scroll, shown.size() - ROWS));
    }

    private void openFolder() {
        try {
            Files.createDirectories(LayoutLibrary.folder());
        } catch (IOException ignored) {
            // the platform's file browser says so if it isn't there
        }
        Util.getPlatform().openFile(LayoutLibrary.folder().toFile());
    }

    @Nullable
    private LayoutLibrary.Entry rowAt(double mx, double my) {
        int x = left + LIST_X, y = top + LIST_Y;
        if (mx < x || mx >= x + LIST_W || my < y || my >= y + ROWS * ROW) {
            return null;
        }
        int i = scroll + (int) ((my - y) / ROW);
        return i < shown.size() ? shown.get(i) : null;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        LayoutLibrary.Entry e = rowAt(mx, my);
        if (e != null && e.design() != null && button == 0) {
            minecraft.setScreen(parent);
            onPick.accept(e.design().copy());
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        scroll = Math.max(0, Math.min(scroll - (int) Math.signum(scrollY), shown.size() - ROWS));
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, FRAME_EDGE);
        g.fill(left, top, left + W, top + H, FRAME);
        g.fill(left + LIST_X - 1, top + LIST_Y - 1, left + LIST_X + LIST_W + 1, top + LIST_Y + ROWS * ROW + 1, 0xFF2E2116);
        g.fill(left + PREVIEW_X - 1, top + PREVIEW_Y - 1, left + PREVIEW_X + PREVIEW + 1, top + PREVIEW_Y + PREVIEW + 1,
            FRAME_EDGE);
        g.fill(left + PREVIEW_X, top + PREVIEW_Y, left + PREVIEW_X + PREVIEW, top + PREVIEW_Y + PREVIEW, PAPER);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawString(font, title, left + LIST_X + LIST_W + 8, top + 8, TEXT, false);
        LayoutLibrary.Entry over = rowAt(mouseX, mouseY);
        if (over != null) {
            hovered = over;
        } else if (hovered == null || !shown.contains(hovered)) {
            hovered = shown.isEmpty() ? null : shown.get(0);
        }
        int x = left + LIST_X, y0 = top + LIST_Y;
        if (shown.isEmpty()) {
            Component empty = Component.translatable(all.isEmpty() ? "voltaic.layouts.empty" : "voltaic.layouts.no_match");
            g.drawWordWrap(font, empty, x + 3, y0 + 4, LIST_W - 6, DIM);
        }
        for (int r = 0; r < ROWS && scroll + r < shown.size(); r++) {
            LayoutLibrary.Entry e = shown.get(scroll + r);
            int y = y0 + r * ROW;
            if (e == hovered) {
                g.fill(x, y, x + LIST_W, y + ROW, e == over ? 0xFF6B4E33 : 0xFF45331F);
            }
            g.drawString(font, font.plainSubstrByWidth(e.name(), LIST_W - 6), x + 3, y + 2, e.design() == null ? BAD : TEXT,
                false);
            Component info = e.design() == null ? Component.translatable("voltaic.layouts.unreadable")
                : e.group() != null ? Component.translatable("voltaic.layouts.ready_made", e.group(),
                    BoardDesign.formatValue(e.design().supplyVoltage()))
                : Component.translatable("voltaic.layouts.info", e.design().parts().size(), e.design().pins().size(),
                    BoardDesign.formatValue(e.design().supplyVoltage()));
            g.drawString(font, info, x + 3, y + 11, DIM, false);
        }
        if (shown.size() > ROWS) {
            int trackH = ROWS * ROW;
            int barH = Math.max(8, trackH * ROWS / shown.size());
            int barY = y0 + (trackH - barH) * scroll / Math.max(1, shown.size() - ROWS);
            g.fill(x + LIST_W - 3, barY, x + LIST_W - 1, barY + barH, FRAME_EDGE);
        }
        if (hovered != null && hovered.design() != null) {
            preview(g, hovered.design());
            String name = hovered.design().name().isEmpty() ? hovered.name() : hovered.design().name();
            g.drawString(font, font.plainSubstrByWidth(name, PREVIEW), left + PREVIEW_X, top + PREVIEW_Y + PREVIEW + 4,
                TEXT, false);
        }
    }

    /** The layout at 8 px a point: traces in copper, other parts as their leads joined, pins as posts. */
    private void preview(GuiGraphics g, BoardDesign d) {
        int ox = left + PREVIEW_X, oy = top + PREVIEW_Y;
        for (Part p : d.parts()) {
            int[][] t = p.terminals();
            int c = p.kind() == Kind.WIRE ? COPPER : PART;
            if (t.length > 2 && p.kind() != Kind.POT) {
                int[] body = p.point(0, 0); // many-lead parts: each lead to the body
                for (int[] q : t) {
                    line(g, ox, oy, body, q, c);
                }
            } else {
                for (int i = 0; i + 1 < t.length; i++) {
                    line(g, ox, oy, t[i], t[i + 1], c);
                }
            }
            for (int[] q : t) {
                int px = ox + q[0] * 8 + 4, py = oy + q[1] * 8 + 4;
                g.fill(px - 1, py - 1, px + 2, py + 2, p.kind() == Kind.WIRE ? COPPER : 0xFFE0E4E8);
            }
        }
        for (Pin pin : d.pins()) {
            int px = ox + pin.x() * 8 + 4, py = oy + pin.y() * 8 + 4;
            int c = switch (pin.kind()) {
                case VCC -> 0xFFD04040;
                case GND -> 0xFF202020;
                case IN -> 0xFF4070E0;
                case OUT -> 0xFFE0C040;
                case AERIAL -> 0xFFD9A441;
                case EARTH -> 0xFF6E9E4A;
            };
            g.fill(px - 3, py - 3, px + 4, py + 4, 0xFFE8DCC0);
            g.fill(px - 2, py - 2, px + 3, py + 3, c);
        }
    }

    /** A 2 px line between two points, stepped as pixels so diagonals work too. */
    private static void line(GuiGraphics g, int ox, int oy, int[] a, int[] b, int c) {
        int x0 = ox + a[0] * 8 + 4, y0 = oy + a[1] * 8 + 4, x1 = ox + b[0] * 8 + 4, y1 = oy + b[1] * 8 + 4;
        int n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int k = 0; k <= n; k++) {
            int x = x0 + (n == 0 ? 0 : (x1 - x0) * k / n), y = y0 + (n == 0 ? 0 : (y1 - y0) * k / n);
            g.fill(x, y, x + 2, y + 2, c);
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    static void open(Screen parent, Consumer<BoardDesign> onPick) {
        Minecraft.getInstance().setScreen(new LayoutsScreen(parent, onPick));
    }
}
