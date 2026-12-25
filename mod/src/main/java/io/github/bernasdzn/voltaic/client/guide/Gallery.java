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
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

/** Blocks side by side, each to turn and to click for its page. */
final class Gallery extends Element {
    private static final int TALL = 92;
    private final PageMaker maker;
    private final List<BlockState> states;
    private final List<Scene> scenes = new ArrayList<>();
    private int wide;
    private int across;
    private int held = -1;
    private boolean moved;
    private double lastX;
    private double lastY;

    Gallery(PageMaker maker, List<BlockState> states) {
        this.maker = maker;
        this.states = states;
        for (BlockState s : states) {
            Scene scene = new Scene(180 + 32, 24, 1);
            scene.put(BlockPos.ZERO, s);
            scene.frame();
            scenes.add(scene);
        }
        above = 8;
    }

    @Override
    protected int layout(int width) {
        across = Math.max(1, Math.min(states.size(), width / 96));
        wide = width / across;
        return (states.size() + across - 1) / across * TALL;
    }

    @Override
    void draw(Canvas c) {
        for (int i = 0; i < scenes.size(); i++) {
            int bx = x + i % across * wide, by = y + i / across * TALL;
            c.sprite("well", bx, by, wide - 4, TALL - 4);
            scenes.get(i).draw(c, bx + 1, by + 1, wide - 6, TALL - 20, null);
            Component name = states.get(i).getBlock().getName();
            boolean over = c.over(bx, by, wide - 4, TALL - 4);
            net.minecraft.util.FormattedCharSequence fit = c.fit(name, wide - 10);
            c.text(fit, bx + (wide - 4 - c.font.width(fit)) / 2, by + TALL - 16, over ? Look.BRIGHT : Look.LINK);
        }
    }

    private int at(double mx, double my) {
        int i = (int) ((my - y) / TALL) * across + (int) ((mx - x) / wide);
        return i >= 0 && i < scenes.size() ? i : -1;
    }

    @Override
    boolean click(double mx, double my, int button) {
        held = at(mx, my);
        moved = false;
        lastX = mx;
        lastY = my;
        return held >= 0;
    }

    @Override
    void drag(double mx, double my, int button) {
        if (held >= 0 && (moved || Math.hypot(mx - lastX, my - lastY) > 3)) {
            moved = true;
            scenes.get(held).turn(mx - lastX, my - lastY);
            lastX = mx;
            lastY = my;
        }
    }

    @Override
    void release() {
        if (held >= 0 && !moved && BuiltInRegistries.ITEM.containsKey(
            BuiltInRegistries.BLOCK.getKey(states.get(held).getBlock()))) {
            maker.open(states.get(held).getBlock().asItem());
        }
        held = -1;
    }
}
