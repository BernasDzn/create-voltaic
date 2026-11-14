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
package io.github.bernasdzn.voltaic.content.scope;

import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.ac.Complex;
import io.github.bernasdzn.voltaic.solver.grid.Connection;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.grid.Terminal;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * What one scope channel is clipped onto.
 *
 * <p>A {@link Kind#VOLTAGE} probe reads the voltage of terminal A (the probe tip) against
 * terminal B (the ground clip). Like a real scope with floating inputs it needs both on
 * the same circuit: across two separate circuits there is no voltage to read. A
 * {@link Kind#CURRENT} probe is a clamp on the wires of terminal A and reads the
 * current flowing into the block there.
 *
 * <p>Terminals are block terminals (even = + pole, odd = − pole of a port), the same
 * numbering the wire spool uses.
 */
public record ScopeProbe(Kind kind, BlockPos posA, int termA, BlockPos posB, int termB, String labelA,
                         String labelB) {
    public enum Kind {
        VOLTAGE("V"), CURRENT("A");

        public final String unit;

        Kind(String unit) {
            this.unit = unit;
        }
    }

    /** A solved reading: the value (a phasor on AC) and the network it came from. */
    public record Reading(Complex value, Network network) {}

    /** Reads the probe from the grid, or null if its terminals are gone or not solved. */
    @Nullable
    public Reading read(ServerLevel level, LevelGrid grid) {
        if (!level.isLoaded(posA) || (kind == Kind.VOLTAGE && !level.isLoaded(posB))) {
            return null;
        }
        Terminal a = ProbeTargets.solverTerminal(level, grid, posA, termA);
        if (a == null) {
            return null;
        }
        Device da = grid.grid().device(a.device());
        if (da == null || da.network() == null || da.network().kind() == Network.Kind.MIXED
            || da.network().lastResult() == null) {
            return null;
        }
        Network net = da.network();
        if (kind == Kind.CURRENT) {
            Complex in = Complex.ZERO;
            for (Connection c : net.connections()) {
                if (c.b().equals(a)) {
                    in = in.plus(c.currentPhasor());
                }
                if (c.a().equals(a)) {
                    in = in.minus(c.currentPhasor());
                }
            }
            return new Reading(in, net);
        }
        Terminal b = ProbeTargets.solverTerminal(level, grid, posB, termB);
        Device db = b == null ? null : grid.grid().device(b.device());
        if (db == null || db.network() != net) {
            return null;
        }
        return new Reading(net.phasor(da, a.index()).minus(net.phasor(db, b.index())), net);
    }

    /** "Lamp + to Lamp −" for a voltage probe, "into Lamp +" for a current clamp. */
    public net.minecraft.network.chat.MutableComponent text() {
        return kind == Kind.VOLTAGE
            ? net.minecraft.network.chat.Component.translatable("voltaic.scope.probe.voltage",
                ProbeTargets.text(labelA), ProbeTargets.text(labelB))
            : net.minecraft.network.chat.Component.translatable("voltaic.scope.probe.current", ProbeTargets.text(labelA));
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("Kind", kind.name());
        t.putLong("A", posA.asLong());
        t.putInt("TermA", termA);
        t.putLong("B", posB.asLong());
        t.putInt("TermB", termB);
        t.putString("LabelA", labelA);
        t.putString("LabelB", labelB);
        return t;
    }

    @Nullable
    public static ScopeProbe load(CompoundTag t) {
        if (!t.contains("Kind")) {
            return null;
        }
        Kind kind;
        try {
            kind = Kind.valueOf(t.getString("Kind"));
        } catch (IllegalArgumentException e) {
            return null;
        }
        return new ScopeProbe(kind, BlockPos.of(t.getLong("A")), t.getInt("TermA"), BlockPos.of(t.getLong("B")),
            t.getInt("TermB"), t.getString("LabelA"), t.getString("LabelB"));
    }
}
