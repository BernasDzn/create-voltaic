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
import io.github.bernasdzn.voltaic.guide.Inline;
import io.github.bernasdzn.voltaic.guide.Stage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The way through the mod at a glance: its stages in a row on one wire, and under them where it goes on to. */
final class PathMap extends Element {
    /** Least width of a stage with its name, its plate, and the lines of a name. */
    private static final int COLUMN = 62, PLATE = 24, LINES = 2;
    private static final int ROW = PLATE + 4 + LINES * 10 + 8;
    private static final int LIVE = 0xFFE08A4A, DEAD = 0xFF4A3A30;

    private record Stop(Stage stage, ItemStack icon, List<FormattedCharSequence> name, int x, int y) {}

    private final PageMaker maker;
    private final List<Stop> stops = new ArrayList<>();
    private int across;
    private int column;
    /** Where the line between the main way and the rest stands, from the top. */
    private int split;

    PathMap(PageMaker maker) {
        this.maker = maker;
        above = 12;
    }

    @Override
    protected int layout(int width) {
        across = width >= 6 * COLUMN ? 6 : Math.max(1, Math.min(3, width / COLUMN));
        column = width / across;
        stops.clear();
        int at = put(true, 0);
        split = at;
        return put(false, at + 18) - 4;
    }

    private int put(boolean main, int top) {
        List<Stage> some = maker.stages().stream().filter(s -> s.main() == main).toList();
        for (int i = 0; i < some.size(); i++) {
            Stage s = some.get(i);
            List<FormattedCharSequence> name = Minecraft.getInstance().font.split(Component.literal(s.name()), column - 4);
            stops.add(new Stop(s, new ItemStack(BuiltInRegistries.ITEM.get(s.icon())), name.subList(0, Math.min(LINES, name.size())),
                i % across * column + column / 2, top + i / across * ROW));
        }
        return top + (some.size() + across - 1) / across * ROW;
    }

    @Override
    void tick() {
        Progress.refresh();
    }

    @Override
    void draw(Canvas c) {
        Stage now = maker.current();
        for (int i = 0; i + 1 < stops.size(); i++) {
            Stop a = stops.get(i), b = stops.get(i + 1);
            if (a.stage.main() && b.stage.main() && a.y == b.y) {
                c.fill(x + a.x + PLATE / 2, y + a.y + PLATE / 2 - 1, b.x - a.x - PLATE, 2, Progress.done(a.stage) ? LIVE : DEAD);
            }
        }
        Component then = Component.translatable("voltaic.guide.path.then");
        int half = (w - c.font.width(then)) / 2 - 6;
        c.fill(x, y + split + 4, half, 1, Look.LINE);
        c.fill(x + w - half, y + split + 4, half, 1, Look.LINE);
        c.centred(then, x + w / 2, y + split, Look.DIM);
        for (Stop s : stops) {
            stop(c, s, now);
        }
    }

    private void stop(Canvas c, Stop s, @Nullable Stage now) {
        int px = x + s.x - PLATE / 2, py = y + s.y;
        boolean over = over(s, c.mx, c.my) && c.over(x, y, w, h), here = s.stage == now, done = Progress.done(s.stage);
        c.sprite(over || here ? "card_hot" : "card", px, py, PLATE, PLATE);
        c.item(s.icon, px + 4, py + 4);
        if (done) {
            c.g.pose().pushPose();
            c.g.pose().translate(0, 0, 200); // in front of the item
            c.icon("check", px + PLATE - 8, py - 4, Look.GOOD);
            c.g.pose().popPose();
        }
        for (int i = 0; i < s.name.size(); i++) {
            FormattedCharSequence line = s.name.get(i);
            c.text(line, x + s.x - c.font.width(line) / 2, py + PLATE + 4 + i * 10,
                over ? Look.BRIGHT : here ? Look.BRASS : done ? Look.DIM : Look.TEXT);
        }
        if (over) {
            List<Component> tip = Words.tip(Component.literal(s.stage.name()), Inline.plain(s.stage.gives()));
            if (here) {
                tip.add(Component.translatable("voltaic.guide.path.here").withStyle(t -> t.withColor(Look.BRASS & 0xFFFFFF)));
            }
            c.tip(tip);
        }
    }

    private boolean over(Stop s, double mx, double my) {
        return Math.abs(mx - x - s.x) < column / 2.0 - 2 && my >= y + s.y && my < y + s.y + PLATE + 4 + s.name.size() * 10;
    }

    @Override
    boolean click(double mx, double my, int button) {
        for (Stop s : stops) {
            if (over(s, mx, my)) {
                Live.press();
                maker.follow("guide:" + Stage.PAGE + "#" + s.stage.id());
                return true;
            }
        }
        return false;
    }
}
