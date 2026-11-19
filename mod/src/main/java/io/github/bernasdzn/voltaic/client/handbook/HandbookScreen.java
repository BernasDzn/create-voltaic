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
package io.github.bernasdzn.voltaic.client.handbook;

import io.github.bernasdzn.voltaic.client.handbook.HandbookContent.Chapter;
import io.github.bernasdzn.voltaic.client.handbook.HandbookContent.Entry;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.createmod.catnip.gui.ScreenOpener;
import net.createmod.ponder.foundation.PonderIndex;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * The Engineer's Handbook: chapters and entries on the left (with search), the page on
 * the right, with each entry's items, and a button into the Ponder scenes for them.
 */
public class HandbookScreen extends Screen {
    // Create-like palette: dark walnut panel, brass trim
    private static final int FRAME_DARK = 0xFF1B1410;
    private static final int BRASS = 0xFFC8963E;
    private static final int BRASS_LIGHT = 0xFFE9C278;
    private static final int BRASS_DARK = 0xFF7A5524;
    private static final int PAGE = 0xFF2A2420;
    private static final int SIDEBAR = 0xFF201B18;
    private static final int MUTED = 0xFF9C8F7E;
    private static final int HOVER = 0x28FFFFFF;
    private static final int SELECTED = 0x50C8963E;
    private static final int RULE = 0xFF4A3E33;
    private static final int TABLE_HEAD = 0xFF3A3026;
    private static final int TABLE_ROW = 0xFF2F2823;
    private static final int CODE_BG = 0xFF1A1714;

    private static final int SIDEBAR_W = 140;
    private static final int ROW_H = 14;
    private static final int HEADER_H = 38;

    @Nullable
    private static Entry lastEntry;
    private static int lastScroll;

    private final HandbookContent book;
    private final Deque<Entry> history = new ArrayDeque<>();
    private Entry entry;

    private int left;
    private int top;
    private int w;
    private int h;
    private EditBox search;
    private final List<Object> rows = new ArrayList<>();
    private int sideScroll;
    private int pageScroll;
    private List<Piece> pieces = List.of();
    private int pageHeight;

    public static void open(@Nullable ResourceLocation subject) {
        Minecraft mc = Minecraft.getInstance();
        HandbookContent book = HandbookContent.load(mc.getResourceManager(),
            mc.getLanguageManager().getSelected());
        Entry start = subject != null ? book.about(subject) : null;
        mc.setScreen(new HandbookScreen(book, start));
    }

    private HandbookScreen(HandbookContent book, @Nullable Entry start) {
        super(Component.translatable("item.voltaic.engineers_handbook"));
        this.book = book;
        Entry remembered = lastEntry == null ? null : find(lastEntry.title());
        if (start != null) {
            entry = start;
        } else if (remembered != null) {
            entry = remembered;
            pageScroll = lastScroll;
        } else {
            entry = book.entries().isEmpty() ? null : book.entries().get(0);
        }
    }

    @Nullable
    private Entry find(String title) {
        for (Entry e : book.entries()) {
            if (e.title().equals(title)) {
                return e;
            }
        }
        return null;
    }

    // ---- layout ----

    @Override
    protected void init() {
        w = Math.min(width - 16, 460);
        h = Math.min(height - 16, 300);
        left = (width - w) / 2;
        top = (height - h) / 2;
        String query = search == null ? "" : search.getValue();
        search = new EditBox(font, left + 8, top + 8, SIDEBAR_W - 12, 14, Component.translatable("voltaic.handbook.search"));
        search.setHint(Component.translatable("voltaic.handbook.search").withStyle(s -> s.withColor(MUTED)));
        search.setValue(query);
        search.setResponder(q -> {
            sideScroll = 0;
            buildRows();
        });
        addRenderableWidget(search);
        buildRows();
        layoutPage();
        revealSelected();
    }

    /** Scrolls the sidebar so the open entry is in view. */
    private void revealSelected() {
        int i = rows.indexOf(entry);
        int view = h - 34;
        if (i >= 0 && (i * ROW_H < sideScroll || (i + 1) * ROW_H > sideScroll + view)) {
            sideScroll = i * ROW_H - view / 3;
        }
        clampScroll();
    }

    private void buildRows() {
        rows.clear();
        String q = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
        for (Chapter c : book.chapters) {
            List<Entry> match = new ArrayList<>();
            for (Entry e : c.entries()) {
                if (q.isEmpty() || e.searchText().contains(q)) {
                    match.add(e);
                }
            }
            if (!match.isEmpty()) {
                rows.add(c);
                rows.addAll(match);
            }
        }
    }

    private int pageX() {
        return left + SIDEBAR_W + 12;
    }

    private int pageW() {
        return w - SIDEBAR_W - 24;
    }

    private int bodyTop() {
        return top + HEADER_H + 6;
    }

    private int bodyBottom() {
        return top + h - 8;
    }

    private void layoutPage() {
        pieces = new ArrayList<>();
        pageHeight = 0;
        if (entry == null) {
            return;
        }
        int pw = pageW() - 6; // room for the scroll bar
        for (HandbookContent.Node node : entry.nodes()) {
            Piece p = switch (node) {
                case HandbookContent.Heading hd -> new TextPiece(font,
                    Inline.parse(hd.markdown(), Style.EMPTY.withColor(BRASS_LIGHT & 0xFFFFFF).withBold(true)), pw, 0, "", 4);
                case HandbookContent.Paragraph p2 -> new TextPiece(font, Inline.parse(p2.markdown()), pw, p2.indent(), p2.marker(), 0);
                case HandbookContent.Table t -> new TablePiece(font, t.rows(), pw);
                case HandbookContent.Code c -> new CodePiece(font, c.lines(), pw);
            };
            pieces.add(p);
            pageHeight += p.height() + 5;
        }
        clampScroll();
    }

    private void clampScroll() {
        pageScroll = Mth.clamp(pageScroll, 0, Math.max(0, pageHeight - (bodyBottom() - bodyTop())));
        sideScroll = Mth.clamp(sideScroll, 0, Math.max(0, rows.size() * ROW_H - (top + h - 8 - (top + 28))));
    }

    private void go(@Nullable Entry next, boolean remember) {
        if (next == null || next == entry) {
            return;
        }
        if (remember && entry != null) {
            history.push(entry);
        }
        entry = next;
        pageScroll = 0;
        layoutPage();
    }

    private boolean back() {
        if (history.isEmpty()) {
            return false;
        }
        entry = history.pop();
        pageScroll = 0;
        layoutPage();
        return true;
    }

    // ---- rendering ----

    @Override
    public void render(GuiGraphics g, int mx, int my, float partialTicks) {
        super.render(g, mx, my, partialTicks);
        // frame on top of the widgets' background? no: draw panel first, widgets after
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partialTicks) {
        super.renderBackground(g, mx, my, partialTicks);
        // brass frame
        g.fill(left - 3, top - 3, left + w + 3, top + h + 3, FRAME_DARK);
        g.fill(left - 2, top - 2, left + w + 2, top + h + 2, BRASS_DARK);
        g.fill(left - 1, top - 1, left + w + 1, top + h + 1, BRASS);
        g.fill(left, top, left + w, top + h, PAGE);
        g.fill(left, top, left + SIDEBAR_W, top + h, SIDEBAR);
        g.fill(left + SIDEBAR_W, top, left + SIDEBAR_W + 1, top + h, BRASS_DARK);
        for (int[] c : new int[][] {{left, top}, {left + w, top}, {left, top + h}, {left + w, top + h}}) {
            g.fill(c[0] - 3, c[1] - 3, c[0] + 3, c[1] + 3, BRASS_LIGHT); // rivets at the corners
            g.fill(c[0] - 2, c[1] - 2, c[0] + 2, c[1] + 2, BRASS);
        }
        renderSidebar(g, mx, my);
        renderPage(g, mx, my);
    }

    private void renderSidebar(GuiGraphics g, int mx, int my) {
        int y0 = top + 28;
        int y1 = top + h - 6;
        g.enableScissor(left, y0, left + SIDEBAR_W, y1);
        int y = y0 - sideScroll;
        for (Object row : rows) {
            if (y + ROW_H >= y0 && y <= y1) {
                boolean hover = mx >= left && mx < left + SIDEBAR_W && my >= Math.max(y, y0) && my < Math.min(y + ROW_H, y1);
                if (row instanceof Chapter c) {
                    if (c.icon() != null) {
                        smallItem(g, c.icon(), left + 5, y + 1);
                    }
                    g.drawString(font, fit(c.title(), SIDEBAR_W - 24), left + 20, y + 3, BRASS_LIGHT, false);
                    g.fill(left + 4, y + ROW_H - 1, left + SIDEBAR_W - 4, y + ROW_H, RULE);
                } else if (row instanceof Entry e) {
                    if (e == entry) {
                        g.fill(left + 2, y, left + SIDEBAR_W - 2, y + ROW_H, SELECTED);
                    } else if (hover) {
                        g.fill(left + 2, y, left + SIDEBAR_W - 2, y + ROW_H, HOVER);
                    }
                    if (!e.items().isEmpty()) {
                        smallItem(g, e.items().get(0), left + 10, y + 1);
                    }
                    g.drawString(font, fit(e.title().replaceAll("\\s*\\(.*?\\)", ""), SIDEBAR_W - 32), left + 25, y + 3,
                        e == entry ? 0xFFFFFFFF : 0xFFD8CCBA, false);
                }
            }
            y += ROW_H;
        }
        g.disableScissor();
        scrollBar(g, left + SIDEBAR_W - 4, y0, y1, sideScroll, rows.size() * ROW_H);
    }

    private void renderPage(GuiGraphics g, int mx, int my) {
        if (entry == null) {
            g.drawString(font, Component.translatable("voltaic.handbook.empty"), pageX(), top + 12, MUTED, false);
            return;
        }
        int x = pageX();
        int y = top + 8;
        // back arrow
        if (!history.isEmpty()) {
            boolean hover = inBack(mx, my);
            g.drawString(font, "<", x, y + 4, hover ? BRASS_LIGHT : BRASS, false);
            x += 10;
        }
        // breadcrumb + title
        g.drawString(font, entry.chapter().title(), x, y, MUTED, false);
        g.pose().pushPose();
        g.pose().translate(x, y + 11, 0);
        g.pose().scale(1.25f, 1.25f, 1);
        g.drawString(font, font.plainSubstrByWidth(entry.title(), (int) ((pageW() - 90) / 1.25f)), 0, 0, BRASS_LIGHT, true);
        g.pose().popPose();
        // items + ponder button on the right of the header
        int ix = pageX() + pageW() - 18;
        ResourceLocation ponder = ponderable();
        if (ponder != null) {
            int bx = ix - 44;
            boolean hover = inPonder(mx, my);
            g.fill(bx, y + 1, ix - 4, y + 15, hover ? BRASS_LIGHT : BRASS);
            g.fill(bx + 1, y + 2, ix - 5, y + 14, hover ? 0xFF4A3A26 : 0xFF3A2D1E);
            g.drawCenteredString(font, Component.translatable("voltaic.handbook.ponder"), (bx + ix - 4) / 2, y + 4,
                hover ? 0xFFFFFFFF : BRASS_LIGHT);
        }
        int shown = 0;
        int iy = y + 18;
        for (int i = entry.items().size() - 1; i >= 0 && shown < 8; i--, shown++) {
            int sx = pageX() + pageW() - 18 - shown * 17;
            ItemStack stack = stack(entry.items().get(i));
            g.renderItem(stack, sx, iy);
        }
        g.fill(pageX(), top + HEADER_H + 2, pageX() + pageW(), top + HEADER_H + 3, RULE);
        // body
        int by0 = bodyTop();
        int by1 = bodyBottom();
        g.enableScissor(pageX() - 2, by0, pageX() + pageW(), by1);
        int py = by0 - pageScroll;
        for (Piece p : pieces) {
            if (py + p.height() >= by0 && py <= by1) {
                p.render(g, pageX(), py);
            }
            py += p.height() + 5;
        }
        g.disableScissor();
        scrollBar(g, pageX() + pageW() - 2, by0, by1, pageScroll, pageHeight);
        // tooltips last
        for (int i = entry.items().size() - 1, s = 0; i >= 0 && s < 8; i--, s++) {
            int sx = pageX() + pageW() - 18 - s * 17;
            if (mx >= sx && mx < sx + 16 && my >= iy && my < iy + 16) {
                g.renderTooltip(font, stack(entry.items().get(i)), mx, my);
            }
        }
        Style hovered = styleAt(mx, my);
        if (hovered != null && hovered.getClickEvent() != null
            && hovered.getClickEvent().getAction() == ClickEvent.Action.CHANGE_PAGE) {
            Entry target = book.byAnchor(hovered.getClickEvent().getValue());
            if (target != null) {
                g.renderTooltip(font, Component.literal("→ " + target.title()), mx, my);
            }
        }
    }

    /** The text, cut with an ellipsis if it doesn't fit. */
    private String fit(String text, int width) {
        if (font.width(text) <= width) {
            return text;
        }
        return font.plainSubstrByWidth(text, width - font.width("...")).stripTrailing() + "...";
    }

    private void scrollBar(GuiGraphics g, int x, int y0, int y1, int scroll, int content) {
        int view = y1 - y0;
        if (content <= view) {
            return;
        }
        int bar = Math.max(12, view * view / content);
        int by = y0 + (int) ((long) (view - bar) * scroll / (content - view));
        g.fill(x, y0, x + 2, y1, 0x40000000);
        g.fill(x, by, x + 2, by + bar, BRASS);
    }

    private void smallItem(GuiGraphics g, ResourceLocation id, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.75f, 0.75f, 1);
        g.renderItem(stack(id), 0, 0);
        g.pose().popPose();
    }

    private static ItemStack stack(ResourceLocation id) {
        Item item = BuiltInRegistries.ITEM.get(id);
        return new ItemStack(item == Items.AIR ? Items.BOOK : item);
    }

    @Nullable
    private ResourceLocation ponderable() {
        if (entry == null) {
            return null;
        }
        for (ResourceLocation id : entry.items()) {
            if (PonderIndex.getSceneAccess().doScenesExistForId(id)) {
                return id;
            }
        }
        return null;
    }

    // ---- input ----

    private boolean inBack(double mx, double my) {
        return !history.isEmpty() && mx >= pageX() - 2 && mx < pageX() + 8 && my >= top + 8 && my < top + 26;
    }

    private boolean inPonder(double mx, double my) {
        int ix = pageX() + pageW() - 18;
        return ponderable() != null && mx >= ix - 44 && mx < ix - 4 && my >= top + 9 && my < top + 23;
    }

    @Nullable
    private Style styleAt(double mx, double my) {
        if (mx < pageX() || mx >= pageX() + pageW() || my < bodyTop() || my >= bodyBottom()) {
            return null;
        }
        int py = bodyTop() - pageScroll;
        for (Piece p : pieces) {
            if (my >= py && my < py + p.height()) {
                return p.styleAt((int) mx - pageX(), (int) my - py);
            }
            py += p.height() + 5;
        }
        return null;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) {
            return true;
        }
        if (button == 3 && back()) { // mouse "back" button
            return true;
        }
        if (inBack(mx, my)) {
            return back();
        }
        if (inPonder(mx, my)) {
            ResourceLocation id = ponderable();
            lastEntry = entry;
            lastScroll = pageScroll;
            ScreenOpener.open(PonderUI.of(stack(id)));
            return true;
        }
        int y0 = top + 28;
        if (mx >= left && mx < left + SIDEBAR_W && my >= y0 && my < top + h - 6) {
            int i = (int) ((my - y0 + sideScroll) / ROW_H);
            if (i >= 0 && i < rows.size() && rows.get(i) instanceof Entry e) {
                go(e, true);
                return true;
            }
            if (i >= 0 && i < rows.size() && rows.get(i) instanceof Chapter c && !c.entries().isEmpty()) {
                go(c.entries().get(0), true);
                return true;
            }
        }
        // item icons in the header open their own entry
        int iy = top + 26;
        for (int i = entry == null ? -1 : entry.items().size() - 1, s = 0; i >= 0 && s < 8; i--, s++) {
            int sx = pageX() + pageW() - 18 - s * 17;
            if (mx >= sx && mx < sx + 16 && my >= iy && my < iy + 16) {
                go(book.about(entry.items().get(i)), true);
                return true;
            }
        }
        Style style = styleAt(mx, my);
        if (style != null && style.getClickEvent() != null
            && style.getClickEvent().getAction() == ClickEvent.Action.CHANGE_PAGE) {
            go(book.byAnchor(style.getClickEvent().getValue()), true);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (mx < left + SIDEBAR_W) {
            sideScroll -= (int) (dy * ROW_H * 2);
        } else {
            pageScroll -= (int) (dy * 24);
        }
        clampScroll();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (!search.isFocused()) {
            if (key == GLFW.GLFW_KEY_BACKSPACE && back()) {
                return true;
            }
            if (key == GLFW.GLFW_KEY_PAGE_DOWN || key == GLFW.GLFW_KEY_DOWN) {
                pageScroll += key == GLFW.GLFW_KEY_DOWN ? 24 : bodyBottom() - bodyTop() - 20;
                clampScroll();
                return true;
            }
            if (key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_UP) {
                pageScroll -= key == GLFW.GLFW_KEY_UP ? 24 : bodyBottom() - bodyTop() - 20;
                clampScroll();
                return true;
            }
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void removed() {
        lastEntry = entry;
        lastScroll = pageScroll;
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- page pieces ----

    private interface Piece {
        int height();

        void render(GuiGraphics g, int x, int y);

        @Nullable
        default Style styleAt(int dx, int dy) {
            return null;
        }
    }

    private static final class TextPiece implements Piece {
        private final Font font;
        private final List<FormattedCharSequence> lines;
        private final int indent;
        private final String marker;
        private final int margin;

        TextPiece(Font font, Component text, int width, int level, String marker, int margin) {
            this.font = font;
            this.indent = level * 10;
            this.marker = marker;
            this.margin = margin;
            this.lines = font.split(text, Math.max(40, width - indent));
        }

        @Override
        public int height() {
            return margin + lines.size() * 10;
        }

        @Override
        public void render(GuiGraphics g, int x, int y) {
            if (!marker.isEmpty()) {
                g.drawString(font, marker, x + indent - font.width(marker) - 3, y + margin, BRASS, false);
            }
            for (int i = 0; i < lines.size(); i++) {
                g.drawString(font, lines.get(i), x + indent, y + margin + i * 10, 0xFFE6DCCB, false);
            }
        }

        @Override
        public Style styleAt(int dx, int dy) {
            int i = (dy - margin) / 10;
            if (i < 0 || i >= lines.size()) {
                return null;
            }
            return font.getSplitter().componentStyleAtWidth(lines.get(i), dx - indent);
        }
    }

    private static final class CodePiece implements Piece {
        private final Font font;
        private final List<FormattedCharSequence> lines = new ArrayList<>();
        private final int width;

        CodePiece(Font font, List<String> code, int width) {
            this.font = font;
            this.width = width;
            for (String s : code) {
                lines.addAll(font.split(Component.literal(s.isEmpty() ? " " : s), width - 8));
            }
        }

        @Override
        public int height() {
            return lines.size() * 10 + 6;
        }

        @Override
        public void render(GuiGraphics g, int x, int y) {
            g.fill(x, y, x + width, y + height(), CODE_BG);
            g.fill(x, y, x + 1, y + height(), BRASS_DARK);
            for (int i = 0; i < lines.size(); i++) {
                g.drawString(font, lines.get(i), x + 5, y + 4 + i * 10, 0xFF000000 | Inline.CODE, false);
            }
        }
    }

    private static final class TablePiece implements Piece {
        private final Font font;
        private final List<List<List<FormattedCharSequence>>> cells = new ArrayList<>();
        private final int[] colW;
        private final int[] rowH;
        private final int width;

        /** Too many words across for the page: each row is shown as "Heading: cell" lines instead of columns. */
        private final boolean stacked;

        TablePiece(Font font, List<List<String>> rows, int width) {
            this.font = font;
            int cols = rows.stream().mapToInt(List::size).max().orElse(1);
            int[] natural = new int[cols];
            int[] least = new int[cols]; // the longest single word: a column narrower than that breaks words
            List<List<Component>> parsed = new ArrayList<>();
            for (int r = 0; r < rows.size(); r++) {
                List<Component> row = new ArrayList<>();
                for (int c = 0; c < cols; c++) {
                    String md = c < rows.get(r).size() ? rows.get(r).get(c) : "";
                    Component comp = r == 0 ? Inline.parse(md, Style.EMPTY.withColor(BRASS_LIGHT & 0xFFFFFF).withBold(true))
                        : Inline.parse(md);
                    row.add(comp);
                    natural[c] = Math.max(natural[c], font.width(comp) + 8);
                    boolean bold = r == 0;
                    for (String word : comp.getString().split("\\s+")) {
                        Component wc = Component.literal(word).withStyle(s -> s.withBold(bold));
                        least[c] = Math.max(least[c], font.width(wc) + 8);
                    }
                }
                parsed.add(row);
            }
            // stacked once columns only just hold their longest words: every cell would be a tall sliver
            stacked = cols > 1 && java.util.Arrays.stream(least).sum() * 4 > width * 3;
            if (stacked) {
                colW = new int[] {width};
                for (int r = 1; r < parsed.size(); r++) {
                    List<FormattedCharSequence> lines = new ArrayList<>();
                    for (int c = 0; c < cols; c++) {
                        Component cell = parsed.get(r).get(c);
                        if (cell.getString().isBlank()) {
                            continue;
                        }
                        Component line = Component.empty().append(parsed.get(0).get(c)).append(": ").append(cell);
                        lines.addAll(font.split(line, width - 6));
                    }
                    cells.add(List.of(lines));
                }
            } else {
                colW = fit(natural, least, width);
                for (int r = 0; r < parsed.size(); r++) {
                    List<List<FormattedCharSequence>> row = new ArrayList<>();
                    for (int c = 0; c < cols; c++) {
                        row.add(font.split(parsed.get(r).get(c), Math.max(10, colW[c] - 6)));
                    }
                    cells.add(row);
                }
            }
            this.width = java.util.Arrays.stream(colW).sum();
            rowH = new int[cells.size()];
            for (int r = 0; r < cells.size(); r++) {
                int lines = 1;
                for (List<FormattedCharSequence> cell : cells.get(r)) {
                    lines = Math.max(lines, cell.size());
                }
                rowH[r] = lines * 10 + 4;
            }
        }

        /**
         * Column widths: as written if the table fits; else every column gets room for its
         * longest word, and the rest of the page goes to the columns with the most text.
         */
        private static int[] fit(int[] natural, int[] least, int width) {
            int total = java.util.Arrays.stream(natural).sum();
            if (total <= width) {
                return natural.clone();
            }
            int[] out = least.clone();
            int spare = width - java.util.Arrays.stream(least).sum();
            int want = 0;
            for (int i = 0; i < natural.length; i++) {
                want += Math.max(0, natural[i] - least[i]);
            }
            for (int i = 0; i < natural.length && want > 0; i++) {
                out[i] += (int) ((long) spare * Math.max(0, natural[i] - least[i]) / want);
            }
            return out;
        }

        @Override
        public int height() {
            return java.util.Arrays.stream(rowH).sum() + 1;
        }

        @Override
        public void render(GuiGraphics g, int x, int y) {
            int yy = y;
            for (int r = 0; r < cells.size(); r++) {
                int bg = stacked ? (r % 2 == 0 ? TABLE_ROW : PAGE) : r == 0 ? TABLE_HEAD : (r % 2 == 1 ? TABLE_ROW : PAGE);
                g.fill(x, yy, x + width, yy + rowH[r], bg);
                int xx = x;
                for (int c = 0; c < colW.length; c++) {
                    List<FormattedCharSequence> lines = cells.get(r).get(c);
                    for (int i = 0; i < lines.size(); i++) {
                        g.drawString(font, lines.get(i), xx + 3, yy + 3 + i * 10, 0xFFE6DCCB, false);
                    }
                    xx += colW[c];
                    if (c < colW.length - 1) {
                        g.fill(xx - 1, yy, xx, yy + rowH[r], RULE);
                    }
                }
                yy += rowH[r];
            }
            g.fill(x, y, x + width, y + 1, BRASS_DARK);
            g.fill(x, yy, x + width, yy + 1, BRASS_DARK);
        }

        @Override
        public Style styleAt(int dx, int dy) {
            int yy = 0;
            for (int r = 0; r < cells.size(); r++) {
                if (dy >= yy && dy < yy + rowH[r]) {
                    int xx = 0;
                    for (int c = 0; c < colW.length; c++) {
                        if (dx >= xx && dx < xx + colW[c]) {
                            int i = (dy - yy - 3) / 10;
                            List<FormattedCharSequence> lines = cells.get(r).get(c);
                            return i >= 0 && i < lines.size()
                                ? font.getSplitter().componentStyleAtWidth(lines.get(i), dx - xx - 3) : null;
                        }
                        xx += colW[c];
                    }
                }
                yy += rowH[r];
            }
            return null;
        }
    }
}
