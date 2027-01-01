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

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

/**
 * The guide: every page under {@code assets/voltaic/guide/<language>/}, indexed by the item, the
 * board part and the glossary entry each explains. A language's missing pages are shown in English.
 */
public final class GuideBook {
    private static final String FOLDER = "guide";
    private static final String ENGLISH = "en_us";
    public static final String GLOSSARY = "glossary";

    /** A chapter: its index page and the pages in it, in order. */
    public record Section(String id, GuidePage index, List<GuidePage> pages) {
        /** Its pages by group, in the index page's order of groups; ungrouped pages come first, under "". */
        public Map<String, List<GuidePage>> grouped() {
            Map<String, List<GuidePage>> out = new LinkedHashMap<>();
            out.put("", new ArrayList<>());
            index.groups.keySet().forEach(g -> out.put(g, new ArrayList<>()));
            for (GuidePage p : pages) {
                out.computeIfAbsent(p.group, g -> new ArrayList<>()).add(p);
            }
            out.values().removeIf(List::isEmpty);
            return out;
        }
    }

    /** A glossary entry: its name and its definition, in Markdown. */
    public record Term(String id, String name, String definition) {}

    private final Map<String, GuidePage> pages = new TreeMap<>();
    private final Map<String, Section> sections = new LinkedHashMap<>();
    private final Map<ResourceLocation, GuidePage> byItem = new HashMap<>();
    private final Map<BoardDesign.Kind, GuidePage> byPart = new HashMap<>();
    private final Map<String, Term> terms = new TreeMap<>();
    private final Map<String, String> problems = new TreeMap<>();
    private final List<Stage> stages = new ArrayList<>();
    private final Layouts layouts;

    /**
     * @param english pages by path ({@code parts/resistor.md}), the English ones
     * @param local   pages of the reader's language, which stand before them
     * @param layouts ready-made board layouts pages may show
     */
    public GuideBook(Map<String, String> english, Map<String, String> local, Layouts layouts) {
        this.layouts = layouts;
        Map<String, String> all = new TreeMap<>(english);
        all.putAll(local);
        all.forEach((path, text) -> {
            if (!path.endsWith(".md")) {
                return;
            }
            String id = path.substring(0, path.length() - 3);
            try {
                pages.put(id, GuidePage.parse(id, text, !local.isEmpty() && !local.containsKey(path)));
            } catch (GuideException e) {
                problems.put(path, e.getMessage());
            }
        });
        for (GuidePage p : pages.values()) {
            if (p.part != null) {
                byPart.put(p.part, p);
            }
        }
        for (BoardDesign.Kind k : BoardDesign.Kind.values()) {
            GuidePage shared = k.isCell() ? pages.get("parts/chip_cells") : k.isCustom() ? pages.get("parts/custom_chip") : null;
            if (shared != null) {
                byPart.put(k, shared);
            } else if (!byPart.containsKey(k)) {
                GuidePage stub = GuidePage.stub(k);
                pages.putIfAbsent(stub.id, stub);
                byPart.put(k, pages.get(stub.id));
            }
        }
        GuidePage glossary = pages.get(GLOSSARY + "/index");
        if (glossary != null) {
            readTerms(glossary);
        }
        readStages();
        for (GuidePage p : pages.values()) {
            ResourceLocation item = itemOf(p);
            if (item != null) {
                byItem.put(item, p);
            }
        }
        for (GuidePage p : pages.values()) {
            p.items.forEach(i -> byItem.putIfAbsent(i, p));
        }
        pages.values().stream().filter(p -> p.isIndex() && !p.section.isEmpty())
            .sorted(Comparator.comparingDouble((GuidePage p) -> p.order).thenComparing(p -> p.id))
            .forEach(i -> {
                List<String> groups = new ArrayList<>(i.groups.keySet());
                List<GuidePage> in = pages.values().stream()
                    .filter(p -> p.section.equals(i.section) && p != i)
                    .sorted(Comparator.comparingInt((GuidePage p) -> groups.indexOf(p.group))
                        .thenComparingDouble(p -> p.order).thenComparing(p -> p.id))
                    .toList();
                sections.put(i.section, new Section(i.section, i, in));
            });
    }

    private void readStages() {
        GuidePage page = pages.get(Stage.PAGE);
        if (page == null) {
            return;
        }
        for (Markdown.Widget w : page.widgets()) {
            if (w.type().equals("stage")) {
                try {
                    stages.add(Stage.of(w));
                } catch (GuideException e) {
                    problems.put(Stage.PAGE + ".md", e.getMessage());
                }
            }
        }
    }

    /** The glossary: each third-level heading is a term, defined by the paragraphs under it. */
    private void readTerms(GuidePage glossary) {
        String name = null;
        StringBuilder text = new StringBuilder();
        List<Markdown.Node> nodes = new ArrayList<>(glossary.body);
        nodes.add(new Markdown.Heading(3, "", "", false));
        for (Markdown.Node n : nodes) {
            if (n instanceof Markdown.Heading h) {
                if (name != null) {
                    String id = Markdown.anchor(name);
                    terms.put(id, new Term(id, name, text.toString()));
                }
                name = h.level() == 3 && !h.text().isEmpty() ? h.text() : null;
                text.setLength(0);
            } else if (n instanceof Markdown.Paragraph p && name != null) {
                text.append(text.isEmpty() ? "" : "\n").append(p.text());
            }
        }
    }

    // ---- loading ----------------------------------------------------------------------

    /** Reads the guide from a client's resources, in {@code language}. */
    public static GuideBook load(ResourceManager resources, String language) {
        Map<String, Map<String, String>> byLanguage = new HashMap<>();
        read(resources, FOLDER, ".md").forEach((path, text) -> {
            int slash = path.indexOf('/');
            if (slash > 0) {
                byLanguage.computeIfAbsent(path.substring(0, slash), l -> new TreeMap<>())
                    .put(path.substring(slash + 1), text);
            }
        });
        String lang = language.toLowerCase(Locale.ROOT);
        return new GuideBook(byLanguage.getOrDefault(ENGLISH, Map.of()),
            lang.equals(ENGLISH) ? Map.of() : byLanguage.getOrDefault(lang, Map.of()),
            Layouts.of(read(resources, "layouts", ".pcb")));
    }

    private static Map<String, String> read(ResourceManager resources, String folder, String extension) {
        Map<String, String> out = new TreeMap<>();
        resources.listResources(folder, id -> id.getNamespace().equals(Voltaic.MOD_ID)
            && id.getPath().endsWith(extension)).forEach((id, resource) -> {
                try (InputStream in = resource.open()) {
                    out.put(id.getPath().substring(folder.length() + 1),
                        new String(in.readAllBytes(), StandardCharsets.UTF_8));
                } catch (IOException e) {
                    Voltaic.LOGGER.warn("Can't read {}", id, e);
                }
            });
        return out;
    }

    /** Reads the English guide from an unpacked or packed {@code assets/voltaic} folder (the check, on a server). */
    public static GuideBook load(Path assets) throws IOException {
        return new GuideBook(read(assets.resolve(FOLDER).resolve(ENGLISH)), Map.of(),
            Layouts.of(read(assets.resolve("layouts"))));
    }

    private static Map<String, String> read(Path folder) throws IOException {
        Map<String, String> out = new TreeMap<>();
        if (!Files.isDirectory(folder)) {
            return out;
        }
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path p : files.filter(Files::isRegularFile).toList()) {
                out.put(folder.relativize(p).toString().replace('\\', '/'), Files.readString(p));
            }
        }
        return out;
    }

    // ---- asking -----------------------------------------------------------------------

    @Nullable
    public GuidePage page(String id) {
        GuidePage p = pages.get(id);
        return p != null ? p : pages.get(id + "/index");
    }

    public Collection<GuidePage> pages() {
        return pages.values();
    }

    public Collection<Section> sections() {
        return sections.values();
    }

    @Nullable
    public Section section(String id) {
        return sections.get(id);
    }

    /** The item a page is about: its own, or its board part's; null for neither (copper has no item). */
    @Nullable
    public static ResourceLocation itemOf(GuidePage p) {
        if (p.item != null || p.part == null) {
            return p.item;
        }
        Item i = VoltaicItems.component(p.part);
        return i == null ? null : BuiltInRegistries.ITEM.getKey(i);
    }

    @Nullable
    public GuidePage pageFor(ResourceLocation item) {
        return byItem.get(item);
    }

    public GuidePage pageFor(BoardDesign.Kind part) {
        return byPart.get(part);
    }

    @Nullable
    public Term term(String id) {
        return terms.get(id);
    }

    public Collection<Term> terms() {
        return terms.values();
    }

    /** The way through the mod, in order: first the stages everybody takes, then those that branch off. */
    public List<Stage> stages() {
        return stages;
    }

    /** Pages that couldn't be read: path to what is wrong. */
    public Map<String, String> problems() {
        return problems;
    }

    public Layouts layouts() {
        return layouts;
    }
}
