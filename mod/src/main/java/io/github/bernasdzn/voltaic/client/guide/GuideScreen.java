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
import io.github.bernasdzn.voltaic.client.gui.Canvas;
import io.github.bernasdzn.voltaic.guide.GuideBook;
import io.github.bernasdzn.voltaic.guide.GuidePage;
import io.github.bernasdzn.voltaic.guide.Stage;
import java.net.URI;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.font.TextFieldHelper;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * The guide: contents on the left, a page on the right, a search over all of it. It keeps its
 * own scale (whole window pixels, whatever the GUI scale) so that a page holds the same and
 * its circuits stay sharp on any window.
 */
final class GuideScreen extends Screen {
    private static final int BAR = 22;
    private static final int EDGE = 7;
    private static final int RESULT = 33;

    /** A page that was open: to come back to, where it was scrolled to. */
    private record Visit(String page, double scroll, @Nullable BlockPos lookedAt) {}

    @Nullable
    private final Screen parent;
    private GuideBook book;
    private Contents contents;
    private Search search;
    @Nullable
    private PageView view;
    /** Where the player was on the way through the mod when this page was laid out. */
    @Nullable
    private Stage stage;
    private final Deque<Visit> back = new ArrayDeque<>();
    private final Deque<Visit> forward = new ArrayDeque<>();

    private String query = "";
    private TextFieldHelper field;
    private boolean typing;
    private List<Search.Hit> hits = List.of();
    private int picked;
    private double hitScroll;

    private int scale = 2;
    private int width_;
    private int height_;
    private int wx;
    private int wy;
    private int ww;
    private int wh;
    private int side;
    /** What the frame's buttons are: box, and what they do. */
    private record Button(int x, int y, int w, int h, Runnable act) {}

    private final List<Button> buttons = new ArrayList<>();
    private int[] searchBox = {0, 0, 0, 0};
    private int[] pageBox = {0, 0, 0, 0};
    private boolean dragging;
    private final Bar hitBar = new Bar(to -> hitScroll = to);
    /** The bar of the contents or of the results that is being dragged. */
    @Nullable
    private Bar held;

    GuideScreen(@Nullable Screen parent, @Nullable String page, @Nullable BlockPos lookedAt) {
        super(Component.translatable("voltaic.guide.title"));
        this.parent = parent;
        load();
        GuidePage at = book.page(page == null ? GuideClient.state().last() : page);
        at = at == null ? book.page("index") : at;
        if (at != null) {
            show(at, null, lookedAt, 0);
        }
    }

    private void load() {
        book = GuideClient.book();
        contents = new Contents(book);
        search = null;
    }

    int scale() {
        return scale;
    }

    // ---- going places -----------------------------------------------------------------------

    private void show(GuidePage page, @Nullable String anchor, @Nullable BlockPos lookedAt, double scroll) {
        if (view != null) {
            view.close();
        }
        view = new PageView(page, new PageMaker(this, book, page), lookedAt);
        stage = Progress.current(book);
        view.jump(scroll);
        view.seek(anchor);
        contents.show(page);
        GuideClient.state().read(page.id);
        leaveSearch();
    }

    private void leaveSearch() {
        query = "";
        typing = false;
        hits = List.of();
    }

    private Visit here() {
        return new Visit(view.page.id, view.scrolled(), view.lookedAt);
    }

    /** Goes where a link leads: a page, a term, an item's page, or the web after asking. */
    void follow(String link) {
        int colon = link.indexOf(':');
        String to = link.substring(colon + 1);
        switch (link.substring(0, Math.max(0, colon))) {
            case "guide" -> {
                String[] at = to.split("#", 2);
                GuidePage p = at[0].isEmpty() ? view.page : book.page(at[0]);
                if (p == null) {
                    return;
                }
                if (p == view.page) {
                    leaveSearch();
                    if (at.length > 1) {
                        view.seek(at[1]);
                    } else {
                        view.to(0);
                    }
                    return;
                }
                back.push(here());
                forward.clear();
                show(p, at.length > 1 ? at[1] : null, null, 0);
            }
            case "term" -> follow("guide:" + GuideBook.GLOSSARY + "/index#" + to);
            case "item" -> {
                ResourceLocation id = ResourceLocation.tryParse(to);
                GuidePage p = id == null ? null : book.pageFor(id);
                if (p != null) {
                    follow("guide:" + p.id);
                }
            }
            case "https" -> minecraft.setScreen(new ConfirmLinkScreen(yes -> {
                if (yes) {
                    Util.getPlatform().openUri(URI.create(link));
                }
                minecraft.setScreen(this);
            }, link, true));
            default -> { }
        }
    }

    /** Opens another screen over the guide; it comes back to this page when that one closes. */
    void leaveFor(Screen other) {
        GuideClient.away(this);
        net.createmod.catnip.gui.ScreenOpener.open(this, other);
    }

    private void turn(Deque<Visit> from, Deque<Visit> to) {
        while (!from.isEmpty()) {
            Visit v = from.pop();
            GuidePage p = book.page(v.page);
            if (p != null) {
                to.push(here());
                show(p, null, v.lookedAt, v.scroll);
                Live.press();
                return;
            }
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

    // ---- drawing ----------------------------------------------------------------------------

    /** Picks the scale: the largest at which a page fits comfortably, moved by the reader's own choice. */
    static int scaleFor(Window w) {
        int most = Math.max(1, Math.min(w.getWidth() / 380, w.getHeight() / 220));
        // letters one pixel wide are too small to read a page of, so a small window gets a tighter page instead
        int natural = Math.max(Math.min(2, most), Math.min(w.getWidth() / 560, w.getHeight() / 315));
        return Math.max(1, Math.min(most, natural + GuideClient.state().size()));
    }

    private void measure() {
        Window w = minecraft.getWindow();
        scale = scaleFor(w);
        width_ = w.getWidth() / scale;
        height_ = w.getHeight() / scale;
        ww = Math.min(width_ - 8, 780);
        wh = height_ - 8;
        wx = (width_ - ww) / 2;
        wy = (height_ - wh) / 2;
        side = Math.min(150, ww / 4);
    }

    /** Guide pixels per GUI pixel, for the mouse. */
    private double ratio() {
        return minecraft.getWindow().getGuiScale() / scale;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (book != GuideClient.book()) {
            Visit was = view == null ? null : here();
            load();
            GuidePage p = was == null ? null : book.page(was.page);
            if (p != null) {
                show(p, null, was.lookedAt, was.scroll);
            }
        }
        measure();
        double mx = minecraft.mouseHandler.xpos() * minecraft.getWindow().getWidth()
            / minecraft.getWindow().getScreenWidth() / scale;
        double my = minecraft.mouseHandler.ypos() * minecraft.getWindow().getHeight()
            / minecraft.getWindow().getScreenHeight() / scale;
        Canvas c = new Canvas("guide/", g, scale, width_, height_, mx, my, partialTick, Util.getNanos() / 1e9);
        float k = (float) (scale / minecraft.getWindow().getGuiScale());
        g.pose().pushPose();
        g.pose().scale(k, k, 1);
        g.flush();
        frame(c);
        g.flush();
        g.pose().popPose();
        if (!c.tipItem().isEmpty()) {
            List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, c.tipItem()));
            lines.addAll(c.tipLines());
            g.renderComponentTooltip(font, lines, mouseX, mouseY, c.tipItem());
        } else if (c.tipLines() != null) {
            g.renderComponentTooltip(font, c.tipLines(), mouseX, mouseY);
        }
    }

    private void frame(Canvas c) {
        buttons.clear();
        c.sprite("window", wx, wy, ww, wh);
        bar(c);
        int top = wy + EDGE + BAR, tall = wh - 2 * EDGE - BAR;
        contents.draw(c, wx + EDGE, top, side, tall, view == null ? null : view.heading());
        int px = wx + EDGE + side + 3, pw = ww - 2 * EDGE - side - 3;
        pageBox = new int[] {px, top, pw, tall};
        c.sprite("field", px, top, pw, tall);
        c.clip(px + 2, top + 2, pw - 4, tall - 4);
        c.sprite("paper", px + 2, top + 2, pw - 4, tall - 4);
        c.unclip();
        if (!query.isBlank()) {
            results(c, px + 2, top + 2, pw - 4, tall - 4);
        } else if (view != null) {
            hitBar.hide();
            view.draw(c, px + 2, top + 2, pw - 4, tall - 4);
        } else {
            c.centred(Component.translatable("voltaic.guide.missing"), px + pw / 2, top + tall / 2, Look.DIM);
        }
    }

    private void bar(Canvas c) {
        int y = wy + EDGE + 2;
        int x = wx + EDGE + 6;
        x = button(c, x, y, "back", "voltaic.guide.back", !back.isEmpty(), false, () -> turn(back, forward));
        x = button(c, x, y, "forward", "voltaic.guide.forward", !forward.isEmpty(), false, () -> turn(forward, back));
        x = button(c, x, y, "home", "voltaic.guide.home", true, false, () -> follow("guide:index"));
        int right = wx + ww - EDGE - 6;
        right = button(c, right - 16, y, "close", "voltaic.guide.close", true, false, this::onClose) - 34;
        right = button(c, right - 2, y, "bigger", "voltaic.guide.bigger", true, false, () -> resize(1)) - 34;
        right = button(c, right - 1, y, "smaller", "voltaic.guide.smaller", true, false, () -> resize(-1)) - 34;
        boolean pinned = view != null && GuideClient.state().pins().contains(view.page.id);
        right = button(c, right - 2, y, "pin", pinned ? "voltaic.guide.unpin" : "voltaic.guide.pin", view != null, pinned,
            () -> GuideClient.state().pin(view.page.id)) - 22;
        int sw = Math.min(150, (right - x) / 2);
        searchBox = new int[] {right - sw, y, sw, 16};
        search(c);
        if (view != null) {
            int room = searchBox[0] - x - 16;
            c.text(c.fit(title, room), x + 8, y + 4, Look.BRASS);
        }
    }

    /** One of the frame's buttons; returns where the next one goes. */
    private int button(Canvas c, int x, int y, String icon, String key, boolean live, boolean lit, Runnable act) {
        boolean over = live && c.over(x, y, 16, 16);
        c.sprite(!live ? "button_off" : lit ? "button_on" : over ? "button_hot" : "button", x, y, 16, 16);
        c.icon(icon, x + 2, y + 2, !live ? 0xFF6B5846 : lit ? 0xFF2A1B0C : over ? Look.BRIGHT : Look.BRASS);
        if (over) {
            c.tip(Component.translatable(key));
        }
        if (live) {
            buttons.add(new Button(x, y, 16, 16, act));
        }
        return x + 18;
    }

    private void resize(int by) {
        int was = scale;
        int size = GuideClient.state().size();
        GuideClient.state().size(size + by);
        measure();
        if (scale == was) {
            GuideClient.state().size(size);
        }
    }

    private void search(Canvas c) {
        int x = searchBox[0], y = searchBox[1], w = searchBox[2];
        c.sprite("field", x, y, w, 16);
        c.icon("search", x + 2, y + 2, typing ? Look.BRASS : Look.DIM);
        int tx = x + 17, room = w - 21;
        if (query.isEmpty() && !typing) {
            c.text(c.fit(Component.translatable("voltaic.guide.search"), room), tx, y + 4, Look.FAINT);
            return;
        }
        String shown = c.font.plainSubstrByWidth(query, room - 2, true);
        c.text(shown, tx, y + 4, Look.BRIGHT);
        int cut = query.length() - shown.length();
        if (typing && helper().isSelecting()) {
            c.fill(tx, y + 3, c.font.width(shown), 10, 0x607FC8E8);
        } else if (typing && (int) (c.time * 2) % 2 == 0) {
            int at = Math.max(0, helper().getCursorPos() - cut);
            c.fill(tx + c.font.width(shown.substring(0, Math.min(at, shown.length()))), y + 3, 1, 10, Look.BRIGHT);
        }
    }

    private TextFieldHelper helper() {
        if (field == null) {
            Minecraft mc = Minecraft.getInstance();
            field = new TextFieldHelper(() -> query, this::ask, TextFieldHelper.createClipboardGetter(mc),
                TextFieldHelper.createClipboardSetter(mc), s -> s.length() <= 60);
        }
        return field;
    }

    private void ask(String s) {
        query = s;
        picked = 0;
        hitScroll = 0;
        if (search == null) {
            search = new Search(book);
        }
        hits = search.find(s, 40);
    }

    private void results(Canvas c, int x, int y, int w, int h) {
        c.clip(x, y, w, h);
        int total = hits.size() * RESULT + 30;
        hitScroll = Math.max(0, Math.min(Math.max(0, total - h), hitScroll));
        int at = y + 8 - (int) hitScroll;
        c.text(hits.isEmpty() ? Component.translatable("voltaic.guide.none", query)
            : search != null && search.partly ? Component.translatable("voltaic.guide.found_some")
            : hits.size() == 1 ? Component.translatable("voltaic.guide.found_one")
            : Component.translatable("voltaic.guide.found", hits.size()), x + 12, at, Look.DIM);
        at += 14;
        for (int i = 0; i < hits.size(); i++) {
            Search.Hit hit = hits.get(i);
            if (at + RESULT > y && at < y + h) {
                boolean over = c.over(x + 8, at, w - 16, RESULT - 3);
                c.sprite(over || i == picked ? "card_hot" : "card", x + 8, at, w - 16, RESULT - 3);
                c.item(Words.icon(hit.page()), x + 14, at + 7);
                int tx = x + 36;
                Component name = Words.title(hit.page());
                int end = c.text(name, tx, at + 5, over || i == picked ? Look.BRIGHT : Look.BRASS);
                GuideBook.Section s = book.section(hit.page().section);
                if (s != null) {
                    c.text(Words.title(s.index()), end + 8, at + 5, Look.FAINT);
                }
                FormattedCharSequence line = c.fit(hit.line(), w - 60);
                c.text(line, tx, at + 17, Look.DIM);
            }
            at += RESULT;
        }
        c.unclip();
        hitBar.draw(c, x + w - Bar.WIDE, y, h, total, hitScroll);
    }

    private void go(Search.Hit hit) {
        follow("guide:" + hit.page().id + (hit.anchor().isEmpty() ? "" : "#" + hit.anchor()));
        leaveSearch();
    }

    // ---- input ------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        double mx = x * ratio(), my = y * ratio();
        if (button == 3) {
            turn(back, forward);
            return true;
        }
        if (button == 4) {
            turn(forward, back);
            return true;
        }
        for (Button b : List.copyOf(buttons)) {
            if (mx >= b.x && my >= b.y && mx < b.x + b.w && my < b.y + b.h) {
                Live.press();
                b.act.run();
                return true;
            }
        }
        boolean was = typing;
        typing = mx >= searchBox[0] && my >= searchBox[1] && mx < searchBox[0] + searchBox[2] && my < searchBox[1] + 16;
        if (typing) {
            if (!was) {
                helper().setCursorToEnd();
            }
            return true;
        }
        for (Bar bar : List.of(contents.bar(), hitBar)) {
            if (bar.press(mx, my)) {
                held = bar;
                return true;
            }
        }
        String link = contents.click(mx, my);
        if (link != null) {
            Live.press();
            if (!link.isEmpty()) {
                follow(link);
            }
            return true;
        }
        if (!query.isBlank()) {
            int i = (int) Math.floor((my - pageBox[1] - 24 + hitScroll) / RESULT);
            if (mx >= pageBox[0] && my >= pageBox[1] && i >= 0 && i < hits.size()) {
                Live.press();
                go(hits.get(i));
            }
            return true;
        }
        dragging = view != null && view.click(mx, my, button);
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (held != null) {
            held.drag(y * ratio());
        } else if (dragging) {
            view.drag(x * ratio(), y * ratio(), button);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (held != null) {
            held.release();
            held = null;
        }
        if (dragging) {
            dragging = false;
            view.release();
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        double mx = x * ratio(), my = y * ratio();
        if (contents.wheel(mx, my, dy)) {
            return true;
        }
        if (!query.isBlank()) {
            hitScroll -= dy * RESULT;
        } else if (view != null) {
            view.wheel(mx, my, dy);
        }
        return true;
    }

    @Override
    public boolean charTyped(char ch, int modifiers) {
        return typing && helper().charTyped(ch);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (hasControlDown() && key == GLFW.GLFW_KEY_F) {
            typing = true;
            helper().selectAll();
            return true;
        }
        if (typing || !query.isEmpty()) {
            switch (key) {
                case GLFW.GLFW_KEY_ESCAPE -> {
                    leaveSearch();
                    return true;
                }
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                    if (picked < hits.size()) {
                        go(hits.get(picked));
                    }
                    return true;
                }
                case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_UP -> {
                    if (!hits.isEmpty()) {
                        picked = Math.floorMod(picked + (key == GLFW.GLFW_KEY_DOWN ? 1 : -1), hits.size());
                        hitScroll = Math.max(Math.min(hitScroll, picked * RESULT),
                            (picked + 1) * RESULT + 24 - pageBox[3]);
                    }
                    return true;
                }
                default -> {
                    return typing && (helper().keyPressed(key) || true);
                }
            }
        }
        if (GuideClient.KEY.matches(key, scan) || minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        boolean alt = hasAltDown();
        switch (key) {
            case GLFW.GLFW_KEY_BACKSPACE -> turn(back, forward);
            case GLFW.GLFW_KEY_LEFT -> {
                if (alt) {
                    turn(back, forward);
                }
            }
            case GLFW.GLFW_KEY_RIGHT -> {
                if (alt) {
                    turn(forward, back);
                }
            }
            case GLFW.GLFW_KEY_DOWN -> scroll(40);
            case GLFW.GLFW_KEY_UP -> scroll(-40);
            case GLFW.GLFW_KEY_PAGE_DOWN, GLFW.GLFW_KEY_SPACE -> scroll(pageBox[3] - 40);
            case GLFW.GLFW_KEY_PAGE_UP -> scroll(40 - pageBox[3]);
            case GLFW.GLFW_KEY_HOME -> scroll(-1e6);
            case GLFW.GLFW_KEY_END -> scroll(1e6);
            default -> {
                return super.keyPressed(key, scan, modifiers);
            }
        }
        return true;
    }

    private void scroll(double by) {
        if (view != null) {
            view.by(by);
        }
    }

    @Override
    public void tick() {
        // the home page shows the stage one is at
        if (view != null && query.isBlank() && !typing && view.page.id.equals("index") && stage != Progress.current(book)) {
            show(view.page, null, view.lookedAt, view.scrolled());
        }
        if (view != null && query.isBlank()) {
            view.tick();
        }
    }

    @Override
    public void removed() {
        if (view != null) {
            view.release();
        }
    }
}
