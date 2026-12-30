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
package io.github.bernasdzn.voltaic.content.control;

import io.github.bernasdzn.voltaic.grid.LevelGrid;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/** The outstations of a dimension: between the ticks it has each look at its machine and do what it was ordered. */
public final class Telecontrol {
    private final Map<Long, Outpost> posts = new LinkedHashMap<>();

    @Nullable
    public Outpost at(BlockPos pos) {
        return posts.get(pos.asLong());
    }

    void put(Outpost post) {
        posts.put(post.pos.asLong(), post);
    }

    /** The device at {@code pos} is gone. */
    public void left(long pos) {
        posts.remove(pos);
    }

    /** While networks and boards stand still. */
    public void service(@Nullable ServerLevel level, LevelGrid grid) {
        if (level == null || posts.isEmpty()) {
            return;
        }
        for (Outpost post : List.copyOf(posts.values())) {
            post.service(level, grid);
        }
    }

    public ListTag save() {
        ListTag all = new ListTag();
        posts.values().forEach(p -> all.add(p.save()));
        return all;
    }

    public void load(ListTag all) {
        for (Tag t : all) {
            Outpost p = Outpost.load((CompoundTag) t);
            if (p != null) {
                put(p);
            }
        }
    }
}
