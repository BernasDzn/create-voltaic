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

import io.github.bernasdzn.voltaic.Voltaic;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Something to get working in the world, with the guide's page {@code challenges/<id>} to help. Its steps are read off the
 * player's own circuits while they build, and with all of them ticked at once it is done, which the advancement
 * {@code voltaic:challenges/<id>} keeps. Its words are {@code challenge.voltaic.<id>} (its name), {@code .goal} and
 * {@code .step.<step>} in the language file.
 *
 * @param steps the names of its steps, in the order one gets to them
 */
public record Challenge(String id, List<String> steps, Trial trial) {
    /** All of them, in the order of the guide's chapter. */
    public static final List<Challenge> ALL = List.of(
        new Challenge("light", List.of("source", "loop", "bright"), Trials::light),
        new Challenge("switch", List.of("lit", "dark", "again"), Trials::knifeSwitch),
        new Challenge("both", List.of("two", "one"), Trials::both),
        new Challenge("measure", List.of("lamp", "wire"), Trials::measure),
        new Challenge("fuse", List.of("through", "blown", "mended"), Trials::fuse),
        new Challenge("motor", List.of("turns", "works", "far"), Trials::motor),
        new Challenge("store", List.of("charged", "rest", "shines"), Trials::store),
        new Challenge("sun", List.of("light", "charged", "alone"), Trials::sun),
        new Challenge("steady", List.of("jump", "holds"), Trials::steady),
        new Challenge("far", List.of("distance", "power", "loss"), Trials::far),
        new Challenge("critical", List.of("heat", "power", "itself"), ReactorTrials::critical),
        new Challenge("board", List.of("power", "light"), Trials::board),
        new Challenge("blink", List.of("flashes", "even"), Trials::blink),
        new Challenge("stairs", List.of("two", "four", "each"), Trials::stairs),
        new Challenge("dusk", List.of("sensor", "day", "night"), Trials::dusk),
        new Challenge("carrier", List.of("aerial", "earth", "watts"), RadioTrials::carrier),
        new Challenge("hear", List.of("sends", "reaches", "heard"), RadioTrials::hear),
        new Challenge("message", List.of("sends", "register", "sos"), RadioTrials::message));

    @Nullable
    public static Challenge get(String id) {
        for (Challenge c : ALL) {
            if (c.id.equals(id)) {
                return c;
            }
        }
        return null;
    }

    /** The advancement that keeps it. */
    public ResourceLocation advancement() {
        return Voltaic.asResource("challenges/" + id);
    }

    /** What its words in the language file begin with. */
    public String key() {
        return "challenge.voltaic." + id;
    }

    public String stepKey(int step) {
        return key() + ".step." + steps.get(step);
    }
}
