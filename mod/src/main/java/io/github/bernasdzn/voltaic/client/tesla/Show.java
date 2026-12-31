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
package io.github.bernasdzn.voltaic.client.tesla;

import io.github.bernasdzn.voltaic.content.tesla.TeslaCoilBlockEntity;
import io.github.bernasdzn.voltaic.content.tesla.Tower;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** What a player's own computer adds to a running coil: how its sparks lie just now, and its noise. */
final class Show {
    /** New sparks a second: the air of the last one's path is still hot, so they dance rather than jump. */
    private static final double FRESH = 24;
    private static final int MOST = 7;

    /** One that keeps growing into the air at about the same place, for a while. */
    private static final class Streamer {
        double around, up, reach, turning;
        int left;
    }

    private final RandomSource random = RandomSource.create();
    private final Streamer[] streamers = new Streamer[MOST];
    private long picture = Long.MIN_VALUE;
    /** From the middle of the block's own corner. */
    final List<Arc> arcs = new ArrayList<>();
    /** How brightly the gap flashes in this picture, 0 to 1. */
    float gap;
    CoilSound sound;

    static Show of(TeslaCoilBlockEntity be) {
        if (!(be.show instanceof Show)) {
            be.show = new Show();
        }
        return (Show) be.show;
    }

    /** Makes the sparks afresh if it is time. */
    void update(TeslaCoilBlockEntity be, float partialTicks) {
        Level level = be.getLevel();
        double bangs = be.bangs();
        // (a page of the guide goes on while the game is paused)
        double seconds = be.isVirtual() ? Util.getMillis() / 1000.0 : (level.getGameTime() + partialTicks) / 20;
        long now = (long) Math.floor(seconds * FRESH);
        if (now == picture) {
            return;
        }
        picture = now;
        arcs.clear();
        // at a few sparks a second there is nothing to see in between
        boolean fires = random.nextDouble() < bangs / FRESH;
        gap = fires ? 0.6f + 0.4f * random.nextFloat() : 0;
        double length = be.sparkLength();
        if (!fires || length < 0.05) {
            return;
        }
        Tower tower = be.tower();
        Vec3 corner = Vec3.atLowerCornerOf(be.getBlockPos());
        Vec3 tip = tower.tip(be.getBlockPos());
        float width = (float) Mth.clamp(0.014 + 0.009 * length, 0.014, 0.05);
        Vec3 struck = be.struckAt();
        if (struck != null) {
            Vec3 from = tip;
            if (struck.y < tip.y - 0.7) { // out over the toroid's edge first
                from = Tower.edge(tip, struck);
                Arc.grow(arcs, random, tip.subtract(corner), from.subtract(corner), width * 1.5f, 1, 0);
            }
            Arc.grow(arcs, random, from.subtract(corner), struck.subtract(corner), width * 1.5f, 1, 3);
        }
        int n = Mth.clamp((int) Math.round(2 + length), 2, MOST);
        for (int k = 0; k < n; k++) {
            Streamer s = streamers[k];
            if (s == null || s.left-- <= 0) {
                s = streamers[k] = new Streamer();
                s.around = random.nextDouble() * 2 * Math.PI;
                s.up = Math.toRadians(5 + 60 * random.nextDouble());
                // one is as long as they get, the rest are shorter
                s.reach = k == 0 ? 0.95 + 0.1 * random.nextDouble() : 0.4 + 0.5 * random.nextDouble();
                s.turning = random.nextGaussian() * 0.05;
                s.left = 6 + random.nextInt(30);
            }
            s.around += s.turning + 0.05 * random.nextGaussian();
            s.up = Mth.clamp(s.up + 0.04 * random.nextGaussian(), 0, 1.3);
            Vec3 way = new Vec3(Math.cos(s.around) * Math.cos(s.up), Math.sin(s.up), Math.sin(s.around) * Math.cos(s.up));
            Vec3 end = tip.add(way.scale(length * s.reach * (0.9 + 0.1 * random.nextDouble())));
            HitResult hit = level.clip(new ClipContext(tip.add(way.scale(0.3)), end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                CollisionContext.empty()));
            if (hit.getType() != HitResult.Type.MISS) {
                end = hit.getLocation();
            }
            Arc.grow(arcs, random, tip.subtract(corner), end.subtract(corner), k == 0 ? width : width * 0.8f, k == 0 ? 0.95f : 0.7f, k == 0 ? 3 : 2);
        }
    }

    void play(TeslaCoilBlockEntity be) {
        var sounds = Minecraft.getInstance().getSoundManager();
        if (be.bangs() > 0 && (sound == null || sound.isStopped() || !sounds.isActive(sound)) && be.getLevel().getGameTime() % 10 == 0) {
            sound = new CoilSound(be);
            sounds.play(sound);
        }
    }
}
