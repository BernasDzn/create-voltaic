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
import io.github.bernasdzn.voltaic.guide.GuidePage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** How an item is made, one box to a recipe, side by side where they fit. */
final class RecipeView extends Element {
    private static final int SLOT = 18;
    private static final int GAP = 8;
    /** Room for the machine over its arrow. */
    private static final int BODY = 27;

    private record Box(Recipes.Shown recipe, int x, int y, int w, int h) {}

    /** An item on the page that can be clicked for its own page. */
    private record Spot(int x, int y, ItemStack stack) {}

    private final PageMaker maker;
    private final List<Recipes.Shown> recipes;
    private final List<Box> boxes = new ArrayList<>();
    private final List<Spot> spots = new ArrayList<>();

    RecipeView(PageMaker maker, List<Recipes.Shown> recipes) {
        this.maker = maker;
        this.recipes = recipes;
        above = 6;
    }

    private static int wide(Recipes.Shown r) {
        int in = Math.min(r.across(), Math.max(1, r.in().size())) * SLOT;
        int out = Math.min(3, r.out().size()) * SLOT;
        int named = Canvas.fontWidth(r.how()) + 16;
        for (Component need : r.needs()) {
            named = Math.max(named, Canvas.fontWidth(need) + 14);
        }
        return Math.max(in + 34 + out + 16, named);
    }

    private static int tall(Recipes.Shown r) {
        int in = (r.in().size() + r.across() - 1) / Math.max(1, r.across());
        int out = (r.out().size() + 2) / 3;
        return 14 + Math.max(BODY, Math.max(in, out) * SLOT) + 10 + r.needs().size() * 10;
    }

    @Override
    protected int layout(int width) {
        boxes.clear();
        int bx = 0, by = 0, row = 0;
        for (Recipes.Shown r : recipes) {
            int bw = Math.min(width, wide(r)), bh = tall(r);
            if (bx > 0 && bx + bw > width) {
                bx = 0;
                by += row + GAP;
                row = 0;
            }
            boxes.add(new Box(r, bx, by, bw, bh));
            bx += bw + GAP;
            row = Math.max(row, bh);
        }
        return by + row;
    }

    @Override
    void draw(Canvas c) {
        spots.clear();
        for (Box b : boxes) {
            int bx = x + b.x, by = y + b.y;
            Recipes.Shown r = b.recipe;
            c.sprite("card", bx, by, b.w, b.h);
            c.text(c.fit(r.how(), b.w - 12), bx + 7, by + 5, Look.BRASS);
            int rows = (r.in().size() + r.across() - 1) / Math.max(1, r.across());
            int outRows = (r.out().size() + 2) / 3;
            int body = Math.max(BODY, Math.max(rows, outRows) * SLOT);
            int sy = by + 16 + (body - rows * SLOT) / 2;
            int inWide = Math.min(r.across(), Math.max(1, r.in().size())) * SLOT;
            for (int i = 0; i < r.in().size(); i++) {
                slot(c, r.in().get(i), bx + 7 + i % r.across() * SLOT, sy + i / r.across() * SLOT);
            }
            int ax = bx + 7 + inWide + 3;
            int mid = by + 16 + body / 2;
            c.item(r.machine(), ax + 5, mid - 13, 16);
            if (c.over(ax + 5, mid - 13, 16, 16)) {
                c.tip(r.machine());
            }
            spots.add(new Spot(ax + 5, mid - 13, r.machine()));
            c.fill(ax + 1, mid + 5, 21, 2, Look.BRASS);
            c.fill(ax + 19, mid + 3, 2, 6, Look.BRASS);
            c.fill(ax + 21, mid + 4, 1, 4, Look.BRASS);
            int ox = ax + 28;
            int oy = by + 16 + (body - outRows * SLOT) / 2;
            for (int i = 0; i < r.out().size(); i++) {
                slot(c, r.out().get(i), ox + i % 3 * SLOT, oy + i / 3 * SLOT);
            }
            int ny = by + 16 + body + 3;
            for (Component need : r.needs()) {
                c.text(need, bx + 7, ny, Look.WARN);
                ny += 10;
            }
        }
    }

    private void slot(Canvas c, Recipes.Slot s, int sx, int sy) {
        c.sprite("slot", sx, sy, SLOT, SLOT);
        if (s.any().isEmpty()) {
            return;
        }
        ItemStack stack = s.any().get((int) (c.time / 1.2) % s.any().size());
        c.item(stack, sx + 1, sy + 1);
        c.g.renderItemDecorations(c.font, stack, sx + 1, sy + 1);
        if (!s.amount().isEmpty()) {
            c.g.pose().pushPose();
            c.g.pose().translate(sx + SLOT - 1 - c.font.width(s.amount()) * 0.5f, sy + SLOT - 5.5f, 200);
            c.g.pose().scale(0.5f, 0.5f, 1);
            c.g.drawString(c.font, s.amount(), 0, 0, 0xFFFFFFFF, true);
            c.g.pose().popPose();
        }
        spots.add(new Spot(sx + 1, sy + 1, stack));
        if (c.over(sx, sy, SLOT, SLOT)) {
            c.fill(sx + 1, sy + 1, 16, 16, 0x50FFFFFF);
            c.tip(stack, s.notes());
        }
    }

    @Override
    boolean click(double mx, double my, int button) {
        for (Spot s : spots) {
            if (mx >= s.x && my >= s.y && mx < s.x + 16 && my < s.y + 16) {
                return maker.open(s.stack.getItem());
            }
        }
        return false;
    }

    /** Items in a row, each leading to its page. */
    static final class Shelf extends Element {
        private final PageMaker maker;
        private final List<ItemStack> items;
        private int across;

        Shelf(PageMaker maker, List<Item> items) {
            this.maker = maker;
            this.items = items.stream().map(ItemStack::new).toList();
        }

        @Override
        protected int layout(int width) {
            across = Math.max(1, width / 20);
            return (items.size() + across - 1) / across * 20;
        }

        @Override
        void draw(Canvas c) {
            for (int i = 0; i < items.size(); i++) {
                int sx = x + i % across * 20, sy = y + i / across * 20;
                c.sprite("slot", sx, sy, SLOT, SLOT);
                c.item(items.get(i), sx + 1, sy + 1);
                if (c.over(sx, sy, SLOT, SLOT)) {
                    c.fill(sx + 1, sy + 1, 16, 16, 0x50FFFFFF);
                    GuidePage p = GuideClient.book().pageFor(BuiltInRegistries.ITEM.getKey(items.get(i).getItem()));
                    c.tip(Words.tip(items.get(i).getHoverName(), p == null ? "" : p.summary));
                }
            }
        }

        @Override
        boolean click(double mx, double my, int button) {
            int i = (int) ((my - y) / 20) * across + (int) ((mx - x) / 20);
            return mx < x + across * 20 && i >= 0 && i < items.size() && maker.open(items.get(i).getItem());
        }
    }
}
