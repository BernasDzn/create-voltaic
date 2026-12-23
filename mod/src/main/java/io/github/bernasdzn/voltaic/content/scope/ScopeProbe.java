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

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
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

    /** "Lamp + to Lamp −" for a voltage probe, "into Lamp +" for a current clamp. */
    public net.minecraft.network.chat.MutableComponent text() {
        return kind == Kind.VOLTAGE
            ? net.minecraft.network.chat.Component.translatable("voltaic.scope.probe.voltage",
                ProbeTargets.text(labelA), ProbeTargets.text(labelB))
            : net.minecraft.network.chat.Component.translatable("voltaic.scope.probe.current", ProbeTargets.text(labelA));
    }

    /** The same lead with its ends somewhere else. */
    public ScopeProbe moved(java.util.function.UnaryOperator<BlockPos> move) {
        return new ScopeProbe(kind, move.apply(posA), termA, move.apply(posB), termB, labelA, labelB);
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
