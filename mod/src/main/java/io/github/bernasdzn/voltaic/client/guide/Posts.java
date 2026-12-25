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
import io.github.bernasdzn.voltaic.content.wire.WireSpoolItem;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.guide.RigPart;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A block's wire terminals as a 3D view labels them. */
final class Posts {
    /** One terminal: the page's name for it, the game's, its colour, and where wires land in the scene. */
    record Post(int index, String key, Component name, int color, Vec3 at) {}

    private Posts() {}

    static List<Post> of(Scene scene, BlockPos at, BlockState state) {
        List<Post> out = new ArrayList<>();
        if (!(state.getBlock() instanceof ElectricalBlock block)) {
            return out;
        }
        BlockPos pos = GuideLevel.ORIGIN.offset(at);
        for (int t : RigPart.terminals(block, state)) {
            out.add(new Post(t, RigPart.terminalKey(block, state, t),
                WireSpoolItem.terminalName(scene.level, pos, state, block, t),
                switch (block.terminalTint(scene.level, pos, state, t)) {
                    case ElectricalBlock.TINT_POSITIVE -> Look.POSITIVE;
                    case ElectricalBlock.TINT_NEGATIVE -> Look.NEGATIVE;
                    case ElectricalBlock.TINT_EARTH -> 0xFF8FD66E;
                    default -> Look.INLINE;
                }, block.terminalAnchor(scene.level, pos, state, t).add(Vec3.atLowerCornerOf(at))));
        }
        return out;
    }

    /** A tag being laid out: where its terminal is, and its box. */
    private static final class Tag {
        final Post post;
        final Component text;
        final boolean seen;
        final double px;
        final double py;
        final int w;
        double x;
        double y;

        Tag(Canvas c, Scene scene, Post post, Component text) {
            this.post = post;
            this.text = text;
            seen = scene.seen(post.at);
            double[] at = scene.project(post.at);
            px = at[0];
            py = at[1];
            w = c.font.width(text) + 7;
            x = px - w / 2.0;
            y = py - 17;
        }
    }

    private static final int TALL = 12;

    /**
     * Tags every terminal, each tag beside its terminal with a line to it and clear of the other
     * tags, inside the box. The tag of {@code hot} is lit. Returns the terminal the mouse is on.
     */
    @Nullable
    static Post tags(Canvas c, Scene scene, List<Post> posts, Function<Post, Component> text, @Nullable String hot,
                     int x, int y, int w, int h) {
        List<Tag> tags = new ArrayList<>();
        posts.forEach(p -> tags.add(new Tag(c, scene, p, text.apply(p))));
        // apart from each other, the shorter way, a little at a time
        for (int turn = 0; turn < 40; turn++) {
            boolean moved = false;
            for (int i = 0; i < tags.size(); i++) {
                for (int k = i + 1; k < tags.size(); k++) {
                    Tag a = tags.get(i), b = tags.get(k);
                    double dx = Math.min(a.x + a.w, b.x + b.w) - Math.max(a.x, b.x) + 2;
                    double dy = Math.min(a.y, b.y) + TALL - Math.max(a.y, b.y) + 2;
                    if (dx <= 0 || dy <= 0) {
                        continue;
                    }
                    moved = true;
                    if (dy <= dx * 0.7) {
                        double s = a.y < b.y || a.y == b.y && a.py <= b.py ? -1 : 1;
                        a.y += s * dy / 2;
                        b.y -= s * dy / 2;
                    } else {
                        double s = a.x + a.w / 2.0 <= b.x + b.w / 2.0 ? -1 : 1;
                        a.x += s * dx / 2;
                        b.x -= s * dx / 2;
                    }
                }
            }
            for (Tag t : tags) {
                t.x = Math.max(x + 2, Math.min(x + w - t.w - 2, t.x));
                t.y = Math.max(y + 2, Math.min(y + h - TALL - 2, t.y));
            }
            if (!moved) {
                break;
            }
        }
        Post over = null;
        for (Tag t : tags) {
            double a = t.seen ? 0.9 : 0.4;
            double tx = Math.max(t.x + 2, Math.min(t.x + t.w - 2, t.px));
            double ty = t.py < t.y ? t.y : t.py > t.y + TALL ? t.y + TALL : t.py;
            c.line(t.px, t.py, tx, ty, 1, Look.alpha(t.post.color, a));
            c.g.flush();
            c.fill((int) Math.round(t.px) - 1, (int) Math.round(t.py) - 1, 3, 3, Look.alpha(t.post.color, a + 0.1));
            if (c.over(t.x, t.y, t.w, TALL) || c.over(t.px - 4, t.py - 4, 8, 8)) {
                over = t.post;
            }
        }
        for (Tag t : tags) {
            boolean lit = t.post.key.equals(hot) || t.post == over;
            double a = lit ? 1 : t.seen ? 0.92 : 0.45;
            int tx = (int) Math.round(t.x), ty = (int) Math.round(t.y);
            c.fill(tx, ty, t.w, TALL, Look.alpha(lit ? Look.BRIGHT : t.post.color, a));
            c.fill(tx + 1, ty + 1, t.w - 2, TALL - 2, Look.alpha(0xFF101820, lit ? 1 : t.seen ? 0.97 : 0.8));
            c.text(t.text, tx + 4, ty + 2, Look.alpha(t.post.color, Math.max(0.55, a)));
        }
        return over;
    }
}
