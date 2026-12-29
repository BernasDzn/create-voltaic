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
package io.github.bernasdzn.voltaic.content.challenge;

import io.github.bernasdzn.voltaic.grid.LevelGrid;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Somebody's go at a challenge: what the circuits around them have shown so far. */
public final class Attempt {
    /** Ticks for which all steps must hold together, so that a spark is no success. */
    private static final int HOLD = 20;
    /** Ticks between two looks at how the circuits are joined. */
    private static final int REWIRED = 10;

    public final Challenge challenge;
    private Memory memory = new Memory();
    @Nullable
    private Site site;
    private long surveyed;
    private long since = -1;
    private Marks marks;

    public Attempt(Challenge challenge) {
        this.challenge = challenge;
        marks = new Marks(challenge.steps().size());
    }

    /** Looks round {@code centre}. Call it only while the grid stands idle. */
    public Marks look(ServerLevel level, LevelGrid grid, Vec3 centre, @Nullable Player player) {
        long now = level.getGameTime();
        if (site != null && site.level != level) {
            site = null;
            memory = new Memory(); // another dimension, other circuits
        }
        if (site == null || now - surveyed >= REWIRED || now < surveyed) {
            site = Site.survey(level, grid, centre, player);
            surveyed = now;
        } else {
            site = site.again(centre);
        }
        memory.begin(now);
        marks = challenge.trial().look(site, memory);
        if (!marks.all()) {
            since = -1;
        } else if (since < 0) {
            since = now;
        }
        return marks;
    }

    public Marks marks() {
        return marks;
    }

    /** Whether it has been done, once and for all. */
    public boolean done() {
        return since >= 0 && site != null && site.now - since >= HOLD;
    }
}
