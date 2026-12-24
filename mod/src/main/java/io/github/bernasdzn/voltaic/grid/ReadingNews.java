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
package io.github.bernasdzn.voltaic.grid;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Tells when what a block reads is worth sending to the players around it: when a number has
 * moved far enough to see, and now and then when it has moved at all. A base has hundreds of
 * lamps, switches and meters that stand still nearly always, and sending every one of them twice
 * a second was most of what the mod sent over the network.
 *
 * <p>Blocks take turns, by where they are, so that they don't all look in the same tick.
 */
public final class ReadingNews {
    /** A reading that moved by less than this part of itself is left for later. */
    private static final double VISIBLE = 0.002;
    /** Every so many looks, a change of this much will do: what players read ends up exact, but for rounding. */
    private static final int EXACT_LOOKS = 5;
    private static final double EXACT = 1e-5;

    private final SmartBlockEntity block;
    private final int interval;
    private int looks;
    @Nullable
    private CompoundTag sent;

    /** News of {@code block}, looked for every {@code interval} ticks. */
    public ReadingNews(SmartBlockEntity block, int interval) {
        this.block = block;
        this.interval = interval;
    }

    /** Ask once a tick: whether to send the block's data now. */
    public boolean due() {
        Level level = block.getLevel();
        if (level == null || !turn(level.getGameTime(), block.getBlockPos().asLong(), interval)) {
            return false;
        }
        CompoundTag now = block.getUpdateTag(level.registryAccess());
        if (sent != null && same(sent, now, ++looks % EXACT_LOOKS == 0 ? EXACT : VISIBLE)) {
            return false;
        }
        looks = 0;
        sent = now;
        return true;
    }

    /** Whether it is the turn of the block at {@code pos} in this tick, one tick in {@code interval}. */
    public static boolean turn(long gameTime, long pos, int interval) {
        long spread = (pos ^ pos >>> 32) * 0x9E3779B97F4A7C15L >>> 33;
        return (gameTime + spread) % interval == 0;
    }

    /** Whether two readings of the same thing look the same, within {@code part} of their value. */
    public static boolean close(double a, double b, double part) {
        return a == b || a != a && b != b || Math.abs(a - b) <= part * Math.max(Math.abs(a), Math.abs(b));
    }

    private static boolean same(Tag a, Tag b, double part) {
        if (a.getId() != b.getId()) {
            return false;
        }
        if (a instanceof CompoundTag ca) {
            CompoundTag cb = (CompoundTag) b;
            if (ca.size() != cb.size()) {
                return false;
            }
            for (String key : ca.getAllKeys()) {
                Tag other = cb.get(key);
                if (other == null || !same(ca.get(key), other, part)) {
                    return false;
                }
            }
            return true;
        }
        if (a instanceof ListTag la) {
            ListTag lb = (ListTag) b;
            if (la.size() != lb.size()) {
                return false;
            }
            for (int i = 0; i < la.size(); i++) {
                if (!same(la.get(i), lb.get(i), part)) {
                    return false;
                }
            }
            return true;
        }
        if (a.getId() == Tag.TAG_FLOAT || a.getId() == Tag.TAG_DOUBLE) {
            return close(((NumericTag) a).getAsDouble(), ((NumericTag) b).getAsDouble(), part);
        }
        return a.equals(b);
    }
}
