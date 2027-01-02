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

import io.github.bernasdzn.voltaic.client.board.BoardPainter;
import io.github.bernasdzn.voltaic.client.gui.Canvas;
import io.github.bernasdzn.voltaic.guide.GuideException;
import io.github.bernasdzn.voltaic.guide.GuideCheck;
import io.github.bernasdzn.voltaic.guide.GuidePage;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.createmod.ponder.foundation.PonderIndex;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The head of a page: its name, what it is in a sentence, and its picture. A block's picture is
 * the block itself, to turn, with every wire terminal tagged and explained beside it; a board
 * part's is its symbol with its leads.
 */
final class Hero extends Prose.Linked {
    private static final int VIEW = 184;
    /** A hole of a part's symbol, and the room beside one for names. */
    private static final int CELL = 12;
    private static final int SPARE = 60;

    /** A terminal or lead in the list: what it is called, and what for. */
    private record Entry(String key, Component name, int color, String text) {}

    private final GuidePage page;
    private final PageMaker maker;
    private final ItemStack icon;
    private final Component title;
    private final Component kicker;
    private final boolean ponder;
    @Nullable
    private Scene scene;
    @Nullable
    private BlockState state;
    private List<Posts.Post> posts = List.of();
    private final List<Entry> entries = new ArrayList<>();
    @Nullable
    private BoardDesign symbol;

    private Flow titleFlow;
    private Flow summary;
    private final List<Flow> texts = new ArrayList<>();
    private int[] rows = new int[0];
    private int nameWidth;
    private int leftWidth;
    private int viewHeight;
    private int viewWide;
    /** How far down the picture starts. */
    private int viewTop;
    private int[] ponderBox;
    /** The terminal the mouse is on, in the list or the picture. */
    @Nullable
    private String hot;
    private double lastX;
    private double lastY;
    private boolean turning;

    Hero(GuidePage page, PageMaker maker) {
        super(maker::follow);
        this.page = page;
        this.maker = maker;
        icon = Words.icon(page);
        title = Words.title(page).copy().withStyle(s -> s.withBold(true));
        kicker = maker.kicker(page);
        ponder = !icon.isEmpty() && page.item != null && PonderIndex.getSceneAccess().doScenesExistForId(page.item);
        above = 0;
        picture();
    }

    private void picture() {
        if (page.part != null) {
            Kind k = page.part;
            if (k != Kind.LABEL) {
                symbol = new BoardDesign();
                symbol.addPart(new Part(k, 7, 7, 0, k.defaultValue));
            }
            String[] names = k.leadNames();
            for (Map.Entry<String, String> e : page.leads.entrySet()) {
                entries.add(new Entry(e.getKey(), Component.literal(e.getKey()), Look.BRASS, e.getValue()));
            }
            if (page.leads.isEmpty() && k.leads() > 2) {
                for (String n : names) {
                    if (n != null && entries.stream().noneMatch(e -> e.key.equals(n))) {
                        entries.add(new Entry(n, Component.literal(n), Look.BRASS, ""));
                    }
                }
            }
            return;
        }
        try {
            state = GuideCheck.shownBlock(page);
        } catch (GuideException e) {
            state = null;
        }
        if (state == null || state.isAir()) {
            return;
        }
        scene = new Scene(180 + (float) page.front.number("yaw", 32), (float) page.front.number("pitch", 24),
            (float) page.front.number("zoom", 1));
        scene.put(BlockPos.ZERO, state);
        scene.height = page.front.number("height", 1);
        scene.frame();
        posts = Posts.of(scene, BlockPos.ZERO, state);
        Map<String, Posts.Post> first = new LinkedHashMap<>();
        posts.forEach(p -> first.putIfAbsent(p.key(), p));
        first.forEach((key, p) -> entries.add(new Entry(key, p.name(), p.color(), page.terminals.getOrDefault(key, ""))));
    }

    @Override
    protected int layout(int width) {
        boolean pictured = scene != null || symbol != null;
        // where there is no room for the picture beside the words, it stands under the summary; so does one with a long row of leads
        boolean beside = pictured && width >= VIEW + 12 + 170 && (symbol == null || across() * CELL + SPARE <= VIEW);
        leftWidth = beside ? width - VIEW - 12 : width;
        viewWide = beside || !pictured ? VIEW : width;
        int head = (leftWidth - 38) / 2;
        titleFlow = new Flow(title, head);
        summary = new Flow(Words.of(page.summary), leftWidth);
        int y = Math.max(36, 10 + titleFlow.lines().size() * 19) + 6 + summary.height();
        viewTop = pictured && !beside ? y + 6 : 0;
        if (viewTop > 0) {
            viewHeight = scene != null ? 158 : Math.max(104, down() * CELL + 52);
            y = viewTop + viewHeight + (ponder ? 20 : 0);
        }
        nameWidth = 0;
        for (Entry e : entries) {
            nameWidth = Math.max(nameWidth, font().width(e.name));
        }
        nameWidth = Math.min(nameWidth, 78);
        texts.clear();
        rows = new int[entries.size()];
        if (!entries.isEmpty()) {
            y += 20;
            for (int i = 0; i < entries.size(); i++) {
                Flow f = new Flow(Words.of(entries.get(i).text), leftWidth - nameWidth - 14);
                texts.add(f);
                rows[i] = Math.max(Flow.LEADING, f.height()) + 3;
                y += rows[i];
            }
        }
        // a block fills its picture; a symbol needs no more than the text beside it
        if (viewTop > 0) {
            return y + 4;
        }
        viewHeight = !pictured ? 0 : scene != null ? 158 : Math.max(96, Math.min(158, y - (ponder ? 20 : 0)));
        return Math.max(y, viewHeight + (ponder ? 20 : 0)) + 4;
    }

    private static net.minecraft.client.gui.Font font() {
        return net.minecraft.client.Minecraft.getInstance().font;
    }

    @Override
    void draw(Canvas c) {
        c.text(kicker, x, y, Look.BRASS);
        int ty = y + 12;
        int tx = x;
        if (!icon.isEmpty()) {
            c.item(icon, x - 2, ty - 5, 32);
            if (c.over(x, ty - 4, 28, 28)) {
                c.tip(icon);
            }
            tx = x + 36;
        }
        int lines = titleFlow.lines().size();
        for (int i = 0; i < lines; i++) {
            c.big(titleFlow.lines().get(i), tx, ty + 19 * i, 2, Look.BRIGHT);
        }
        int cy = y + Math.max(36, 10 + lines * 19) + 6;
        summary.draw(c, x, cy, Look.TEXT);
        cy += summary.height();

        String was = hot;
        hot = null;
        int vx = x + w - viewWide, vy = y + viewTop;
        if (scene != null || symbol != null) {
            c.sprite("well", vx, vy, viewWide, viewHeight);
        }
        if (scene != null) {
            block(c, vx + 1, vy + 1, was);
        } else if (symbol != null) {
            symbol(c, vx + 1, vy + 1, was);
        }
        if (ponder) {
            int bw = scene == null && symbol == null ? 96 : viewWide;
            ponderBox = new int[] {x + w - bw, vy + viewHeight + 3, bw, 16};
            boolean over = c.over(ponderBox[0], ponderBox[1], bw, 16);
            c.sprite(over ? "button_hot" : "button", ponderBox[0], ponderBox[1], bw, 16);
            Component t = Component.translatable("voltaic.guide.ponder");
            int at = ponderBox[0] + (bw - font().width(t) - 15) / 2;
            c.icon("ponder", at, ponderBox[1] + 2, over ? Look.BRIGHT : Look.BRASS);
            c.text(t, at + 15, ponderBox[1] + 4, Look.TEXT);
        }
        if (!entries.isEmpty()) {
            cy = viewTop > 0 ? vy + viewHeight + (ponder ? 20 : 0) : cy;
            cy += 8;
            c.text(Component.translatable(symbol == null ? "voltaic.guide.terminals" : "voltaic.guide.leads"), x, cy,
                Look.BRASS);
            cy += 12;
            for (int i = 0; i < entries.size(); i++) {
                Entry e = entries.get(i);
                if (c.over(x - 3, cy - 1, leftWidth, rows[i])) {
                    hot = e.key;
                }
                if (e.key.equals(hot) || e.key.equals(was)) {
                    c.fill(x - 3, cy - 2, leftWidth, rows[i], 0x18FFFFFF);
                }
                c.text(c.fit(e.name, nameWidth), x, cy, e.color);
                texts.get(i).draw(c, x + nameWidth + 9, cy, Look.TEXT);
                cy += rows[i];
            }
        }
        if (hot == null) {
            hot = over;
        }
    }

    /** The terminal the mouse is on in the picture, this frame. */
    @Nullable
    private String over;

    private void block(Canvas c, int vx, int vy, @Nullable String was) {
        int vw = viewWide - 2, vh = viewHeight - 2;
        scene.draw(c, vx, vy, vw, vh, null);
        c.clip(vx, vy, vw, vh);
        Posts.Post on = Posts.tags(c, scene, posts, p -> brief(p.name()), was, vx, vy, vw, vh);
        over = on == null ? null : on.key();
        if (on != null) {
            c.tip(Words.tip(on.name(), page.terminals.getOrDefault(on.key(), "")));
        }
        if (scene.atHome()) {
            if (c.over(vx, vy, vw, vh)) {
                c.icon("turn", vx + vw - 15, vy + 3, Look.DIM);
            }
        } else {
            Live.iconButton(c, "turn", new int[] {vx + vw - 15, vy + 3, 13, 13}, "voltaic.guide.home_view");
        }
        c.unclip();
    }

    /** A terminal's name as its tag has room for: the whole of a short one, else its sign. */
    private static Component brief(Component name) {
        String s = name.getString().replaceAll(" \\(.*", "");
        return font().width(s) <= 44 ? Component.literal(s) : Component.literal(s.endsWith("+") ? "+" : s.endsWith("−") ? "−"
            : font().plainSubstrByWidth(s, 38) + "…");
    }

    /** How many holes the part's symbol is wide, and how many high. */
    private int across() {
        return holes(0);
    }

    private int down() {
        return holes(1);
    }

    private int holes(int axis) {
        int[] x = Arrays.stream(symbol.parts().get(0).terminals()).mapToInt(q -> q[axis]).sorted().toArray();
        return x[x.length - 1] - x[0] + 1;
    }

    private void symbol(Canvas c, int vx, int vy, @Nullable String was) {
        int vw = viewWide - 2, vh = viewHeight - 2;
        Part p = symbol.parts().get(0);
        int[][] t = p.terminals();
        int lx = p.x(), ly = p.y(), hx = p.x(), hy = p.y();
        for (int[] q : t) {
            lx = Math.min(lx, q[0]);
            ly = Math.min(ly, q[1]);
            hx = Math.max(hx, q[0]);
            hy = Math.max(hy, q[1]);
        }
        int cell = CELL;
        double most = Math.min((vw - (double) SPARE) / ((hx - lx + 1) * cell), (vh - 44.0) / ((hy - ly + 1) * cell));
        float k = (float) Math.max(1, Math.floor(Math.min(4, most) * maker.scale()) / maker.scale());
        c.clip(vx, vy, vw, vh);
        double ox = vx + vw / 2.0 - ((lx + hx) / 2.0 + 0.5) * cell * k;
        double oy = vy + vh / 2.0 - ((ly + hy) / 2.0 + 0.5) * cell * k;
        c.g.pose().pushPose();
        c.g.pose().translate(ox, oy, 0);
        c.g.pose().scale(k, k, 1);
        new BoardPainter(c.g, symbol, null, 0, 0, cell, 0, c.time, pin -> false).part(p, 0);
        c.g.pose().popPose();
        over = null;
        String[] names = page.part.leadNames();
        double mx = (lx + hx) / 2.0, my = (ly + hy) / 2.0;
        boolean cased = page.part == Kind.RELAY || page.part == Kind.RELAY_DPDT; // its names go outside the case
        double pad = Math.max(5, (cased ? 6 : 3) * k);
        // names that would run into each other go in two rows
        boolean crowded = t.length > 8 && Arrays.stream(names).anyMatch(n -> n != null && font().width(n) * 0.5 > cell * k - 2);
        for (int i = 0; i < t.length && i < names.length; i++) {
            if (names[i] == null || t.length == 2 && names[i].equals(String.valueOf(i + 1))) {
                continue;
            }
            double px = ox + (t[i][0] + 0.5) * cell * k, py = oy + (t[i][1] + 0.5) * cell * k;
            double dx = t[i][0] - mx, dy = t[i][1] - my;
            if (cased && dy == 0 && t[i][0] < hx) {
                continue; // COM in the middle of the case, as the one beside it
            }
            boolean side = Math.abs(dx) * (hy - ly + 0.5) > Math.abs(dy) * (hx - lx + 0.5);
            int nw = font().width(names[i]);
            float small = t.length > 8 && !side && nw > cell * k - 2 ? 0.5f : 1;
            double nx = side ? dx < 0 ? px - nw - pad - 1 : px + pad + 2 : px - nw * small / 2.0;
            double ny = side ? py - 4 : dy < 0 ? py - pad - 9 : py + pad + 2;
            if (crowded && !side && (t[i][0] - lx) % 2 == 1) {
                ny += dy < 0 ? -6 : 6;
            }
            boolean on = c.over(nx - 2, ny - 2, nw * small + 4, 12) || Math.hypot(c.mx - px, c.my - py) < pad && c.over(vx, vy, vw, vh);
            if (on) {
                over = names[i];
                c.tip(Words.tip(Component.literal(names[i]), page.leads.getOrDefault(names[i], "")));
            }
            c.g.pose().pushPose();
            c.g.pose().translate((int) nx, (int) ny, 0);
            c.g.pose().scale(small, small, 1);
            c.text(names[i], 0, 0, names[i].equals(was) ? Look.BRIGHT : Look.BRASS);
            c.g.pose().popPose();
        }
        c.unclip();
    }

    @Override
    String linkAt(double mx, double my) {
        String link = summary.linkAt(mx, my);
        for (int i = 0; link == null && i < texts.size(); i++) {
            link = texts.get(i).linkAt(mx, my);
        }
        return link;
    }

    /** Whether this point is in the block's picture. */
    private boolean inView(double mx, double my) {
        return scene != null && mx >= x + w - viewWide && my >= y + viewTop && my < y + viewTop + viewHeight;
    }

    @Override
    boolean click(double mx, double my, int button) {
        if (ponderBox != null && mx >= ponderBox[0] && my >= ponderBox[1] && mx < ponderBox[0] + ponderBox[2]
            && my < ponderBox[1] + ponderBox[3]) {
            Live.press();
            maker.openScreen(PonderUI.of(icon));
            return true;
        }
        if (inView(mx, my)) {
            if (!scene.atHome() && mx >= x + w - 18 && my < y + viewTop + 18) {
                scene.home();
                return true;
            }
            lastX = mx;
            lastY = my;
            turning = true;
            return true;
        }
        return super.click(mx, my, button);
    }

    @Override
    void drag(double mx, double my, int button) {
        if (turning) {
            scene.turn(mx - lastX, my - lastY);
            lastX = mx;
            lastY = my;
        }
    }

    @Override
    void release() {
        turning = false;
    }

    @Override
    boolean wheel(double mx, double my, double by) {
        if (scene != null && net.minecraft.client.gui.screens.Screen.hasControlDown() && inView(mx, my)) {
            scene.zoom(by);
            return true;
        }
        return false;
    }

    @Override
    void tick() {
        if (scene != null) {
            scene.level.tickEntities();
        }
    }
}
