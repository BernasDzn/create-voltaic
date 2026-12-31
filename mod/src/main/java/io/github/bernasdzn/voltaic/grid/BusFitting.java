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

import io.github.bernasdzn.voltaic.solver.board.BoardBus;
import io.github.bernasdzn.voltaic.solver.board.DrumPort;
import io.github.bernasdzn.voltaic.solver.board.Keyboard;
import io.github.bernasdzn.voltaic.solver.board.LedScreen;
import io.github.bernasdzn.voltaic.solver.board.LinkPort;
import io.github.bernasdzn.voltaic.solver.board.MeterPort;
import io.github.bernasdzn.voltaic.solver.board.NetworkPort;
import io.github.bernasdzn.voltaic.solver.board.Programs;
import io.github.bernasdzn.voltaic.solver.board.StockPort;
import net.minecraft.nbt.CompoundTag;

/** What a machine on a bus is, so that it can be made anew with its bus: one that was saved comes back before its block does. */
public sealed interface BusFitting {
    BoardBus.Fitting make();

    CompoundTag save();

    /** A screen of {@code across} by {@code down} blocks. */
    record Screen(int across, int down) implements BusFitting {
        @Override
        public BoardBus.Fitting make() {
            return new LedScreen(across, down, Programs.font());
        }

        @Override
        public CompoundTag save() {
            CompoundTag t = named("screen");
            t.putInt("Across", across);
            t.putInt("Down", down);
            return t;
        }
    }

    record Keys() implements BusFitting {
        @Override
        public BoardBus.Fitting make() {
            return new Keyboard();
        }

        @Override
        public CompoundTag save() {
            return named("keyboard");
        }
    }

    /** Of the ports there is one of each on a bus: another would answer at the same addresses. */
    default boolean alone() {
        return false;
    }

    record Meters() implements BusFitting {
        @Override
        public BoardBus.Fitting make() {
            return new MeterPort();
        }

        @Override
        public CompoundTag save() {
            return named("meters");
        }

        @Override
        public boolean alone() {
            return true;
        }
    }

    record Links() implements BusFitting {
        @Override
        public BoardBus.Fitting make() {
            return new LinkPort();
        }

        @Override
        public CompoundTag save() {
            return named("links");
        }

        @Override
        public boolean alone() {
            return true;
        }
    }

    record Counter() implements BusFitting {
        @Override
        public BoardBus.Fitting make() {
            return new StockPort();
        }

        @Override
        public CompoundTag save() {
            return named("counter");
        }

        @Override
        public boolean alone() {
            return true;
        }
    }

    /** The way to a cable: its screws are a device of the same block (see {@link Buses}). */
    record Net() implements BusFitting {
        @Override
        public BoardBus.Fitting make() {
            return new NetworkPort();
        }

        @Override
        public CompoundTag save() {
            return named("net");
        }

        @Override
        public boolean alone() {
            return true;
        }
    }

    record Drum() implements BusFitting {
        @Override
        public BoardBus.Fitting make() {
            return new DrumPort();
        }

        @Override
        public CompoundTag save() {
            return named("drum");
        }

        @Override
        public boolean alone() {
            return true;
        }
    }

    private static CompoundTag named(String kind) {
        CompoundTag t = new CompoundTag();
        t.putString("Kind", kind);
        return t;
    }

    static BusFitting load(CompoundTag t) {
        return switch (t.getString("Kind")) {
            case "screen" -> new Screen(t.getInt("Across"), t.getInt("Down"));
            case "keyboard" -> new Keys();
            case "meters" -> new Meters();
            case "links" -> new Links();
            case "counter" -> new Counter();
            case "net" -> new Net();
            case "drum" -> new Drum();
            default -> throw new IllegalArgumentException("no such machine on a bus: " + t);
        };
    }
}
