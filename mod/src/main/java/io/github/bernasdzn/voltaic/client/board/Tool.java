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
package io.github.bernasdzn.voltaic.client.board;

import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * What the drafting table's pencil does: lay a part of any {@link Kind} (so new kinds appear with
 * no changes to the screen) or a pin, or work, move or erase what is there.
 */
final class Tool {
    static final List<Tool> ALL = new ArrayList<>();

    final Kind kind;
    final PinKind pin;
    /** Lang key of its name. */
    final String key;
    /** The heading it is listed under (a lang key suffix of voltaic.drafting.category), or "tools" for those with a key of their own. */
    final String category;
    /** What stands beside its name; empty for pins and labels. */
    final ItemStack icon;

    private Tool(Kind kind, PinKind pin, String key, String category) {
        this.kind = kind;
        this.pin = pin;
        this.key = key;
        this.category = category;
        Item item = kind == null ? null : VoltaicItems.component(kind);
        icon = item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    static {
        ALL.add(new Tool(null, PinKind.VCC, "voltaic.drafting.tool.vcc", "pins"));
        ALL.add(new Tool(null, PinKind.GND, "voltaic.drafting.tool.gnd", "pins"));
        ALL.add(new Tool(null, PinKind.IN, "voltaic.drafting.tool.input", "pins"));
        ALL.add(new Tool(null, PinKind.OUT, "voltaic.drafting.tool.output", "pins"));
        for (Kind k : Kind.values()) {
            ALL.add(new Tool(k, null, DraftingTableScreen.labelKeyOf(k), k.isTrace() || k.isHole() || k == Kind.JUMPER ? "tools" : k.category));
        }
        ALL.add(new Tool(null, PinKind.AERIAL, "voltaic.drafting.tool.aerial", "radio"));
        ALL.add(new Tool(null, PinKind.EARTH, "voltaic.drafting.tool.earth", "radio"));
    }

    static final Tool WIRE = of(Kind.WIRE);
    static final Tool JUMPER = of(Kind.JUMPER);
    static final Tool POT = of(Kind.POT);
    static final Tool VIA = of(Kind.VIA);
    static final Tool TIE = of(Kind.TIE);
    static final Tool INTERACT = new Tool(null, null, "voltaic.drafting.tool.interact", "tools");
    static final Tool MOVE = new Tool(null, null, "voltaic.drafting.tool.move", "tools");
    static final Tool ERASE = new Tool(null, null, "voltaic.drafting.tool.erase", "tools");

    static Tool of(Kind kind) {
        for (Tool t : ALL) {
            if (t.kind == kind) {
                return t;
            }
        }
        throw new IllegalArgumentException(String.valueOf(kind));
    }

    Component name() {
        return Component.translatable(key);
    }

    /** Its name without the type number, which is written on a line of its own. */
    String plainName() {
        String name = name().getString();
        return kind == null || !kind.isIntegrated() ? name : name.replace(" (" + kind.marking() + ")", "");
    }

    /** The headings in the order they are listed; one not named here goes last. */
    static final List<String> CATEGORIES = List.of("pins", "passive", "semiconductor", "control", "output", "protection", "sensors",
        "analog", "power", "logic", "decoders", "registers", "counters", "tubes", "radio", "other");

    static String categoryName(String cat) {
        String key = "voltaic.drafting.category." + cat;
        return I18n.exists(key) ? I18n.get(key) : cat;
    }

    /** Whether the search {@code q} (in lower case) finds it, by its name or its heading's. */
    boolean matches(String q) {
        return q.isEmpty() || name().getString().toLowerCase(Locale.ROOT).contains(q)
            || categoryName(category).toLowerCase(Locale.ROOT).contains(q);
    }
}
