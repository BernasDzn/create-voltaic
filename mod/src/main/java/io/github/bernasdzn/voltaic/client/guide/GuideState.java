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
package io.github.bernasdzn.voltaic.client.guide;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import io.github.bernasdzn.voltaic.Voltaic;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLPaths;

/** What the guide remembers of its reader, in {@code config/voltaic-guide.json}: pages read, pins, goals met. */
final class GuideState {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int RECENT = 12;

    private List<String> recent = new ArrayList<>();
    private Set<String> pins = new LinkedHashSet<>();
    private Set<String> done = new LinkedHashSet<>();
    /** How much larger or smaller than its own choice the reader wants the guide, in steps. */
    private int size;

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("voltaic-guide.json");
    }

    static GuideState load() {
        try {
            if (Files.exists(file())) {
                GuideState s = GSON.fromJson(Files.readString(file()), GuideState.class);
                if (s != null && s.recent != null && s.pins != null && s.done != null) {
                    return s;
                }
            }
        } catch (IOException | JsonParseException e) {
            Voltaic.LOGGER.warn("Can't read {}; starting afresh", file(), e);
        }
        return new GuideState();
    }

    private void save() {
        try {
            Files.writeString(file(), GSON.toJson(this));
        } catch (IOException e) {
            Voltaic.LOGGER.warn("Can't write {}", file(), e);
        }
    }

    /** The page last read, or "index". */
    String last() {
        return recent.isEmpty() ? "index" : recent.get(0);
    }

    List<String> recent() {
        return recent;
    }

    void read(String page) {
        if (page.equals("index") || page.equals(last())) {
            return;
        }
        recent.remove(page);
        recent.add(0, page);
        while (recent.size() > RECENT) {
            recent.remove(recent.size() - 1);
        }
        save();
    }

    Set<String> pins() {
        return pins;
    }

    void pin(String page) {
        if (!pins.remove(page)) {
            pins.add(page);
        }
        save();
    }

    boolean done(String goal) {
        return done.contains(goal);
    }

    void finish(String goal) {
        if (done.add(goal)) {
            save();
        }
    }

    int size() {
        return size;
    }

    void size(int size) {
        this.size = size;
        save();
    }
}
