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
package io.github.bernasdzn.voltaic;

import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.util.entry.ItemEntry;
import io.github.bernasdzn.voltaic.content.board.CircuitCardItem;
import io.github.bernasdzn.voltaic.content.fuse.FuseItem;
import io.github.bernasdzn.voltaic.content.tools.MultimeterItem;
import io.github.bernasdzn.voltaic.content.wire.WireSpoolItem;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import net.minecraft.world.item.Item;

public final class VoltaicItems {
    private static final CreateRegistrate REGISTRATE = Voltaic.registrate();

    public static final ItemEntry<WireSpoolItem> COPPER_WIRE_LIGHT = spool("copper_wire_light", Wire.Gauge.LIGHT);
    public static final ItemEntry<WireSpoolItem> COPPER_WIRE_MEDIUM = spool("copper_wire_medium", Wire.Gauge.MEDIUM);
    public static final ItemEntry<WireSpoolItem> COPPER_WIRE_HEAVY = spool("copper_wire_heavy", Wire.Gauge.HEAVY);

    public static final ItemEntry<FuseItem> FUSE = REGISTRATE.item("fuse", FuseItem::new)
        .model((c, p) -> {})
        .register();

    public static final ItemEntry<MultimeterItem> MULTIMETER = REGISTRATE.item("multimeter", MultimeterItem::new)
        .model((c, p) -> {})
        .register();

    public static final ItemEntry<Item> BLANK_CIRCUIT_CARD = REGISTRATE.item("blank_circuit_card", Item::new)
        .model((c, p) -> {})
        .register();

    public static final ItemEntry<CircuitCardItem> CIRCUIT_CARD = REGISTRATE.item("circuit_card", CircuitCardItem::new)
        .properties(p -> p.stacksTo(1))
        .model((c, p) -> {})
        .register();

    private static ItemEntry<WireSpoolItem> spool(String name, Wire.Gauge gauge) {
        return REGISTRATE.item(name, p -> new WireSpoolItem(p, gauge))
            .model((c, p) -> {})
            .register();
    }

    private VoltaicItems() {}

    static void register() {}

    public static Item spool(Wire.Gauge gauge) {
        return switch (gauge) {
            case LIGHT -> COPPER_WIRE_LIGHT.get();
            case MEDIUM -> COPPER_WIRE_MEDIUM.get();
            case HEAVY -> COPPER_WIRE_HEAVY.get();
        };
    }

    /** Spools used for a cable of {@code length} metres (one spool holds 8 m). */
    public static int spoolsFor(double length) {
        return Math.max(1, (int) Math.ceil(length / WireSpoolItem.METRES_PER_SPOOL));
    }
}
