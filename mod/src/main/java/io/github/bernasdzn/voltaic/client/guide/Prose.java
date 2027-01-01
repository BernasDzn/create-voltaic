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

import io.github.bernasdzn.voltaic.client.gui.Canvas;
import io.github.bernasdzn.voltaic.guide.Markdown;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** The written parts of a page: paragraphs, headings, lists, tables and callouts. */
final class Prose {
    private Prose() {}

    /** Text whose links work. */
    abstract static class Linked extends Element {
        final Consumer<String> follow;

        Linked(Consumer<String> follow) {
            this.follow = follow;
        }

        /** The link under the mouse, or null. */
        @Nullable
        abstract String linkAt(double mx, double my);

        @Override
        boolean click(double mx, double my, int button) {
            String link = linkAt(mx, my);
            if (link == null) {
                return false;
            }
            follow.accept(link);
            return true;
        }
    }

    static final class Text extends Linked {
        private final Component text;
        private final int color;
        private Flow flow;

        Text(String md, int color, Consumer<String> follow) {
            this(Words.of(md), color, follow);
        }

        Text(Component text, int color, Consumer<String> follow) {
            super(follow);
            this.text = text;
            this.color = color;
        }

        @Override
        protected int layout(int width) {
            flow = new Flow(text, width);
            return flow.height();
        }

        @Override
        void draw(Canvas c) {
            flow.draw(c, x, y, color);
        }

        @Override
        String linkAt(double mx, double my) {
            return flow.linkAt(mx, my);
        }
    }

    /** A heading: brass, with a rule under the larger ones. */
    static class Head extends Element {
        final String anchor;
        private final Component text;
        private final int level;
        Flow flow;

        Head(Component text, int level, String anchor) {
            this.text = text.copy().withStyle(s -> s.withBold(true));
            this.level = level;
            this.anchor = anchor;
            above = level <= 2 ? 16 : 11;
        }

        @Override
        String anchor() {
            return anchor;
        }

        @Override
        protected int layout(int width) {
            flow = new Flow(text, width);
            return flow.height() + (level <= 2 ? 4 : 0);
        }

        @Override
        void draw(Canvas c) {
            flow.draw(c, x, y, level <= 2 ? Look.BRASS : Look.BRIGHT);
            if (level <= 2) {
                c.fill(x, y + h - 3, w, 1, Look.LINE);
                c.fill(x, y + h - 3, Math.min(w, flow.widest()), 1, 0xFF9E7A3E);
            }
        }
    }

    /** A heading that keeps what is under it folded away until it is clicked: an answer one may want to find alone. */
    static final class Fold extends Head {
        private final List<Element> under = new ArrayList<>();
        private boolean open;

        Fold(Component text, String anchor) {
            super(text, 2, anchor);
        }

        @Override
        boolean unfold() {
            open(true);
            return true;
        }

        private void fold(Element e) {
            under.add(e);
            e.hidden = !open;
        }

        void open(boolean on) {
            open = on;
            under.forEach(e -> e.hidden = !on);
            stale = true;
        }

        @Override
        protected int layout(int width) {
            return super.layout(width - 14);
        }

        @Override
        void draw(Canvas c) {
            boolean over = c.over(x, y, w, h);
            c.icon(open ? "down" : "right", x - 2, y - 2, over ? Look.BRIGHT : Look.BRASS);
            flow.draw(c, x + 14, y, over ? Look.BRIGHT : Look.BRASS);
            c.fill(x, y + h - 3, w, 1, Look.LINE);
        }

        @Override
        boolean click(double mx, double my, int button) {
            Live.press();
            open(!open);
            return true;
        }
    }

    /** An entry of a list: its bullet or number, and text. */
    static final class Bullet extends Linked {
        private final Markdown.Item item;
        private final int indent;
        private final boolean numbered;
        private Flow flow;

        Bullet(Markdown.Item item, Consumer<String> follow) {
            super(follow);
            this.item = item;
            numbered = !item.marker().isEmpty() && Character.isDigit(item.marker().charAt(0));
            indent = 10 * item.indent() + (numbered ? 15 : 10);
            above = 2;
        }

        @Override
        protected int layout(int width) {
            flow = new Flow(Words.of(item.text()), width - indent);
            return flow.height();
        }

        @Override
        void draw(Canvas c) {
            if (numbered) {
                String n = item.marker().replaceAll("\\D", "") + ".";
                c.text(n, x + indent - 4 - c.font.width(n), y, Look.BRASS);
            } else if (item.indent() == 0) {
                c.fill(x + indent - 8, y + 3, 3, 3, Look.BRASS);
            } else {
                c.fill(x + indent - 8, y + 4, 3, 1, Look.BRASS);
            }
            flow.draw(c, x + indent, y, Look.TEXT);
        }

        @Override
        String linkAt(double mx, double my) {
            return flow.linkAt(mx, my);
        }
    }

    static final class Table extends Linked {
        private static final int PAD = 5;
        private final Markdown.Table table;
        private final List<List<Flow>> cells = new ArrayList<>();
        private int[] columns;
        private int[] rows;

        Table(Markdown.Table table, Consumer<String> follow) {
            super(follow);
            this.table = table;
            above = 8;
        }

        @Override
        protected int layout(int width) {
            List<List<String>> all = new ArrayList<>();
            all.add(table.head());
            all.addAll(table.rows());
            int n = table.head().size();
            // what each column would like, and the least its longest word needs
            int[] want = new int[n], least = new int[n];
            for (List<String> row : all) {
                for (int i = 0; i < n && i < row.size(); i++) {
                    Component text = Words.of(row.get(i));
                    want[i] = Math.max(want[i], Minecraft.getInstance().font.width(text) + 2);
                    for (String word : text.getString().split(" ")) {
                        least[i] = Math.max(least[i], Minecraft.getInstance().font.width(word) + 4);
                    }
                }
            }
            columns = share(want, least, width - 2 * PAD * n);
            cells.clear();
            rows = new int[all.size()];
            int total = 0;
            for (int r = 0; r < all.size(); r++) {
                List<Flow> line = new ArrayList<>();
                int tall = Flow.LEADING;
                for (int i = 0; i < n; i++) {
                    String text = i < all.get(r).size() ? all.get(r).get(i) : "";
                    Flow f = new Flow(Words.of(text), columns[i]);
                    tall = Math.max(tall, f.height());
                    line.add(f);
                }
                cells.add(line);
                rows[r] = tall + 5;
                total += rows[r];
            }
            return total + 1;
        }

        /** Column widths: what they want if it fits, else the wide ones share what the narrow ones leave. */
        private static int[] share(int[] want, int[] least, int width) {
            int[] out = want.clone();
            int sum = 0;
            for (int v : want) {
                sum += v;
            }
            if (sum <= width) {
                for (int i = 0; i < out.length; i++) {
                    out[i] += (width - sum) / out.length;
                }
                return out;
            }
            int over = sum - width;
            int slack = 0;
            for (int i = 0; i < out.length; i++) {
                slack += Math.max(0, want[i] - Math.max(least[i], width / (2 * out.length)));
            }
            for (int i = 0; i < out.length && slack > 0; i++) {
                int own = Math.max(0, want[i] - Math.max(least[i], width / (2 * out.length)));
                out[i] -= (int) Math.min(own, Math.ceil((double) over * own / slack));
            }
            return out;
        }

        @Override
        void draw(Canvas c) {
            int cy = y;
            for (int r = 0; r < rows.length; r++) {
                c.fill(x, cy, w, rows[r], r == 0 ? 0xFF2D3F4E : r % 2 == 0 ? 0x10FFFFFF : 0x26000000);
                int cx = x;
                for (int i = 0; i < columns.length; i++) {
                    cells.get(r).get(i).draw(c, cx + PAD, cy + 3, r == 0 ? Look.BRASS : Look.TEXT);
                    cx += columns[i] + 2 * PAD;
                }
                cy += rows[r];
            }
            c.outline(x, y, w, cy - y + 1, Look.LINE);
        }

        @Override
        String linkAt(double mx, double my) {
            for (List<Flow> row : cells) {
                for (Flow f : row) {
                    String link = f.linkAt(mx, my);
                    if (link != null) {
                        return link;
                    }
                }
            }
            return null;
        }
    }

    /** A note set apart, with an icon and a coloured edge for its kind. */
    static final class Callout extends Linked {
        private final Markdown.CalloutKind kind;
        private final List<Element> body;
        private final int color;

        Callout(Markdown.CalloutKind kind, List<Element> body, Consumer<String> follow) {
            super(follow);
            this.kind = kind;
            this.body = body;
            color = switch (kind) {
                case NOTE -> Look.LINK;
                case TIP -> Look.GOOD;
                case IMPORTANT -> Look.BRASS;
                case WARNING -> Look.WARN;
                case DANGER -> Look.BAD;
            };
            above = 9;
        }

        @Override
        protected int layout(int width) {
            int total = 8;
            for (int i = 0; i < body.size(); i++) {
                Element e = body.get(i);
                e.fit(width - 30);
                total += e.h + (i == 0 ? 0 : Math.min(5, e.above));
            }
            return Math.max(total + 6, 24);
        }

        @Override
        void draw(Canvas c) {
            c.fill(x, y, w, h, Look.mix(0xFF1B2630, color, 0.10));
            c.fill(x, y, 2, h, color);
            c.icon(kind.name().toLowerCase(Locale.ROOT), x + 8, y + 6, color);
            int cy = y + 8;
            for (int i = 0; i < body.size(); i++) {
                Element e = body.get(i);
                cy += i == 0 ? 0 : Math.min(5, e.above);
                e.x = x + 25;
                e.y = cy;
                e.draw(c);
                cy += e.h;
            }
        }

        @Override
        String linkAt(double mx, double my) {
            for (Element e : body) {
                if (e instanceof Linked l && e.inside(mx, my)) {
                    return l.linkAt(mx, my);
                }
            }
            return null;
        }
    }

    /** Text as typed: a formula, a layout. */
    /** Text to be typed somewhere, as it is; a key takes it to the clipboard. */
    static final class Code extends Element {
        private static final int COPY_WIDE = 52, COPY_HIGH = 14;
        private final List<String> lines;
        private boolean copied;

        Code(List<String> lines) {
            this.lines = lines;
            above = 8;
        }

        private int[] copy() {
            return new int[] {x + w - COPY_WIDE - 4, y + h - COPY_HIGH - 4, COPY_WIDE, COPY_HIGH};
        }

        @Override
        boolean click(double mx, double my, int button) {
            if (!MachineView.in(copy(), mx, my)) {
                return false;
            }
            Minecraft.getInstance().keyboardHandler.setClipboard(String.join("\n", lines));
            copied = true;
            return true;
        }

        @Override
        protected int layout(int width) {
            return Math.max(lines.size() * 10 + 9, COPY_HIGH + 8);
        }

        @Override
        void draw(Canvas c) {
            c.sprite("well", x, y, w, h);
            for (int i = 0; i < lines.size(); i++) {
                c.text(lines.get(i), x + 7, y + 5 + i * 10, Look.CODE);
            }
            MachineView.button(c, copy(), Component.translatable(copied ? "voltaic.guide.copied" : "voltaic.guide.copy"));
        }
    }

    static final class Rule extends Element {
        @Override
        protected int layout(int width) {
            return 5;
        }

        @Override
        void draw(Canvas c) {
            c.fill(x + w / 4, y + 2, w / 2, 1, Look.LINE);
        }
    }

    /** The elements for a run of the page's nodes, live blocks and all. */
    static List<Element> of(List<Markdown.Node> nodes, PageMaker maker) {
        List<Element> out = new ArrayList<>();
        for (Markdown.Node n : nodes) {
            out.add(switch (n) {
                case Markdown.Heading t when t.folded() -> new Fold(Words.of(t.text()), t.anchor());
                case Markdown.Heading t -> new Head(Words.of(t.text()), t.level(), t.anchor());
                case Markdown.Paragraph t -> new Text(t.text(), Look.TEXT, maker::follow);
                case Markdown.Item t -> new Bullet(t, maker::follow);
                case Markdown.Table t -> new Table(t, maker::follow);
                case Markdown.Callout t -> new Callout(t.kind(), of(t.body(), maker), maker::follow);
                case Markdown.Code t -> new Code(t.lines());
                case Markdown.Widget t -> maker.widget(t);
                case Markdown.Rule t -> new Rule();
            });
        }
        Fold under = null;
        for (Element e : out) {
            if (e instanceof Head head && head.level <= 2) {
                under = head instanceof Fold fold ? fold : null;
            } else if (under != null) {
                under.fold(e);
            }
        }
        return out;
    }
}
