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
package io.github.bernasdzn.voltaic.guide;

import io.github.bernasdzn.voltaic.content.challenge.Challenge;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * A stage of the way through the mod, from a {@code stage} block of the page {@link #PAGE}: what it takes, what it is good
 * for, and its steps in order. Those without {@code after} follow each other; the others can be done in any order once the
 * stage they name is done.
 *
 * @param needs in Markdown, as are {@code gives} and the steps' texts
 * @param read  pages to read before one begins
 * @param after the stage this one branches off from, or ""
 */
public record Stage(String id, String name, ResourceLocation icon, String gives, String needs, List<String> read,
                    List<Step> steps, String after) {
    public static final String PAGE = "start/index";

    /** Something to have made once ({@code item}) or to have got working ({@code challenge}); the other is null. */
    public record Step(@Nullable ResourceLocation item, @Nullable String challenge, String text) {}

    private static final List<String> KEYS = List.of("id", "name", "icon", "gives", "needs", "read", "after", "make", "do");

    public static Stage of(Markdown.Widget w) {
        Fields f = w.fields();
        List<Step> steps = new ArrayList<>();
        for (Fields.Field e : f.all()) {
            if (!KEYS.contains(e.key())) {
                throw new GuideException("line " + e.line() + ": a stage has no '" + e.key() + "'");
            }
            String[] at = e.value().split("\\|", 2);
            String text = at.length > 1 ? at[1].strip() : "";
            if (e.key().equals("make")) {
                steps.add(new Step(GuidePage.id(at[0].strip()), null, text));
            } else if (e.key().equals("do")) {
                steps.add(new Step(null, at[0].strip(), text));
            }
        }
        for (String key : List.of("id", "name", "icon", "gives", "needs")) {
            if (f.get(key, "").isEmpty()) {
                throw new GuideException("line " + w.line() + ": the stage has no '" + key + "'");
            }
        }
        if (steps.isEmpty()) {
            throw new GuideException("line " + w.line() + ": the stage has no steps, 'make:' or 'do:'");
        }
        return new Stage(f.get("id", ""), f.get("name", ""), GuidePage.id(f.get("icon", "")), f.get("gives", ""),
            f.get("needs", ""), f.list("read"), steps, f.get("after", ""));
    }

    /** Whether it is on the way everybody takes. */
    public boolean main() {
        return after.isEmpty();
    }

    public List<Challenge> challenges() {
        return steps.stream().filter(s -> s.challenge != null).map(s -> Challenge.get(s.challenge))
            .filter(java.util.Objects::nonNull).toList();
    }
}
