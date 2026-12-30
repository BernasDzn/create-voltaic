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

import io.github.bernasdzn.voltaic.guide.Numbers;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * A line of the control room's log.
 *
 * @param time the world's day time when it happened
 * @param who  the station's name then, or null for the room itself
 * @param x    amps, volts or a share, and {@code y} the blocks to a fault, or NaN
 */
public record Entry(long time, What what, @Nullable Component who, double x, double y) {
    public enum What {
        FOUND(false), LOST(true), GONE(false), BACK(false),
        /** A breaker opened by itself: at x amps, y blocks from the fault. */
        TRIPPED(true),
        BLOWN(true), OPENED(false), CLOSED(false), ORDERED_OPEN(false), ORDERED_CLOSED(false),
        SHED(true), RESTORED(false), OVERLOAD(true), LOW_VOLTS(true), VOLTS_BACK(false), BATTERY_LOW(true),
        ON_BATTERY(true), ON_MAINS(false), LINE_SHORT(true), LINE_WELL(false);

        /** Whether somebody has to say that they have seen it. */
        public final boolean alarm;

        What(boolean alarm) {
            this.alarm = alarm;
        }
    }

    /** The hour and minute it happened, as a clock in the world shows it. */
    public String clock() {
        return clock(time);
    }

    public static String clock(long time) {
        long t = Math.floorMod(time + 6000, 24000L);
        return String.format(Locale.ROOT, "%02d:%02d", t / 1000, t % 1000 * 60 / 1000);
    }

    public Component text() {
        String key = "voltaic.control.log." + what.name().toLowerCase(Locale.ROOT);
        Component name = who == null ? Component.empty() : who;
        return switch (what) {
            case TRIPPED -> Double.isNaN(x) ? Component.translatable(key, name)
                : Double.isNaN(y) ? Component.translatable(key + ".amps", name, Numbers.of(x, "A"))
                : y < 1.5 ? Component.translatable(key + ".here", name, Numbers.of(x, "A"))
                : Component.translatable(key + ".blocks", name, Numbers.of(x, "A"), Math.round(y));
            case OVERLOAD, BATTERY_LOW -> Component.translatable(key, name, Math.round(100 * x));
            case LOW_VOLTS, VOLTS_BACK -> Component.translatable(key, Numbers.of(x, "V"));
            default -> Component.translatable(key, name);
        };
    }

    CompoundTag save(net.minecraft.core.HolderLookup.Provider registries) {
        CompoundTag t = new CompoundTag();
        t.putLong("T", time);
        t.putString("What", what.name());
        if (who != null) {
            t.putString("Who", Component.Serializer.toJson(who, registries));
        }
        if (!Double.isNaN(x)) {
            t.putFloat("X", (float) x);
        }
        if (!Double.isNaN(y)) {
            t.putFloat("Y", (float) y);
        }
        return t;
    }

    @Nullable
    static Entry load(CompoundTag t, net.minecraft.core.HolderLookup.Provider registries) {
        for (What w : What.values()) {
            if (w.name().equals(t.getString("What"))) {
                return new Entry(t.getLong("T"), w, t.contains("Who") ? Component.Serializer.fromJson(t.getString("Who"), registries) : null,
                    t.contains("X") ? t.getFloat("X") : Double.NaN, t.contains("Y") ? t.getFloat("Y") : Double.NaN);
            }
        }
        return null;
    }
}
