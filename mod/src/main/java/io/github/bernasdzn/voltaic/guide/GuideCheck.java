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
import io.github.bernasdzn.voltaic.content.challenge.Challenge;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.locale.Language;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

/**
 * Reads the whole guide as an unforgiving reader would: every page parses, every link leads
 * somewhere, every terminal and lead it names exists, every live circuit builds and runs, and
 * everything in the mod has a page. Run by a GameTest.
 */
public final class GuideCheck {
    /** Circuit time each live block is run for, seconds, and the wall time it may take over it. */
    private static final double RUN_SECONDS = 1;
    private static final long RUN_NANOS = 8_000_000_000L;

    private final GuideBook book;
    private final List<String> problems = new ArrayList<>();
    private final List<String> unwritten = new ArrayList<>();
    private final List<String> readings = new ArrayList<>();
    private final Set<String> machines = new HashSet<>();
    private final String only;

    private GuideCheck(GuideBook book, String only) {
        this.book = book;
        this.only = only;
    }

    /**
     * Mistakes on the pages, a line each ("parts/resistor.md: ..."), what has no page yet, and what
     * every live circuit read, for whoever writes the page.
     */
    public record Report(List<String> mistakes, List<String> unwritten, List<String> readings) {}

    /**
     * Checks {@code book}. {@code hidden}: items that need no page. {@code only}: how the names
     * of the pages start whose live circuits to run (a regular expression), or "" for all.
     */
    public static Report check(GuideBook book, Set<ResourceLocation> hidden, String only) {
        GuideCheck c = new GuideCheck(book, only);
        book.problems().forEach((path, what) -> c.problems.add(path + ": " + what));
        for (GuidePage p : book.pages()) {
            c.page(p);
        }
        c.coverage(hidden);
        c.challenges();
        c.stages();
        return new Report(c.problems, c.unwritten, c.readings);
    }

    /** Every challenge has its page, which is called what the challenge is. */
    private void challenges() {
        Language words = Language.getInstance();
        for (Challenge ch : Challenge.ALL) {
            GuidePage p = book.page("challenges/" + ch.id());
            if (p == null || p.body.stream().noneMatch(n -> n instanceof Markdown.Widget w && w.type().equals("challenge"))) {
                problems.add("the challenge '" + ch.id() + "' has no page challenges/" + ch.id() + ".md with a challenge block");
            } else if (!p.title.equals(words.getOrDefault(ch.key()))) {
                bad(p, "its title is not the challenge's name, '" + words.getOrDefault(ch.key()) + "'");
            }
            for (String key : Stream.concat(Stream.of(ch.key() + ".goal"), IntStream.range(0, ch.steps().size()).mapToObj(ch::stepKey)).toList()) {
                if (!words.has(key)) {
                    problems.add("the language file lacks " + key);
                }
            }
        }
    }

    /** The way through the mod leads over real items, pages and challenges, and leaves out no challenge. */
    private void stages() {
        GuidePage p = book.page(Stage.PAGE);
        if (p == null) {
            problems.add("there is no page " + Stage.PAGE + ".md");
            return;
        }
        List<String> before = new ArrayList<>();
        List<String> met = new ArrayList<>();
        for (Stage s : book.stages()) {
            String at = "the stage '" + s.id() + "': ";
            if (before.contains(s.id())) {
                bad(p, at + "there are two");
            }
            if (!s.main() && !before.contains(s.after())) {
                bad(p, at + "no stage '" + s.after() + "' stands before it");
            }
            before.add(s.id());
            for (String page : s.read()) {
                if (book.page(page) == null) {
                    bad(p, at + "there is no page '" + page + "'");
                }
            }
            Stream.concat(Stream.of(s.icon()), s.steps().stream().map(Stage.Step::item)).forEach(item -> {
                if (item != null && !BuiltInRegistries.ITEM.containsKey(item)) {
                    bad(p, at + "there is no item '" + item + "'");
                }
            });
            s.steps().stream().map(Stage.Step::challenge).filter(java.util.Objects::nonNull).forEach(met::add);
        }
        for (Challenge ch : Challenge.ALL) {
            if (met.stream().filter(ch.id()::equals).count() != 1) {
                bad(p, "the challenge '" + ch.id() + "' should be a step of one stage");
            }
        }
        for (String id : met) {
            if (Challenge.get(id) == null) {
                bad(p, "there is no challenge '" + id + "'");
            }
        }
    }

    private void bad(GuidePage p, String what) {
        problems.add(p.id + ".md: " + what);
    }

    private void page(GuidePage p) {
        if (p.part != null && p.body.isEmpty()) {
            unwritten.add("no page is about the board part " + p.part + " (" + p.id + ".md)");
            return;
        }
        if (p.title.isEmpty() && p.item == null && p.part == null) {
            bad(p, "it has no title, and no item or part to take one from");
        }
        if (p.summary.isEmpty()) {
            bad(p, "it has no summary");
        }
        if (!p.isIndex()) {
            GuideBook.Section s = book.section(p.section);
            if (s == null) {
                bad(p, "its folder has no index.md");
            } else if (!p.group.isEmpty() && !s.index().groups.containsKey(p.group)) {
                bad(p, "its group '" + p.group + "' is not in " + s.id() + "/index.md");
            }
        }
        for (String text : p.texts()) {
            for (String link : Inline.links(text)) {
                link(p, link);
            }
        }
        for (String see : p.see) {
            if (book.page(see) == null) {
                bad(p, "see: there is no page '" + see + "'");
            }
        }
        items(p);
        BlockState shown = shown(p);
        if (!p.terminals.isEmpty()) {
            if (shown == null || !(shown.getBlock() instanceof ElectricalBlock block)) {
                bad(p, "terminals: its block has none");
            } else {
                Set<String> have = new TreeSet<>();
                for (int t : RigPart.terminals(block, shown)) {
                    have.add(RigPart.terminalKey(block, shown, t));
                }
                Set<String> wrong = new TreeSet<>(p.terminals.keySet());
                wrong.removeAll(have);
                if (!wrong.isEmpty()) {
                    bad(p, "terminals: no " + wrong + "; the block has " + have);
                }
                Set<String> missing = new TreeSet<>(have);
                missing.removeAll(p.terminals.keySet());
                if (!missing.isEmpty()) {
                    bad(p, "terminals: nothing is said about " + missing);
                }
            }
        } else if (shown != null && p.item != null && shown.getBlock() instanceof ElectricalBlock block
            && !RigPart.terminals(block, shown).isEmpty()) {
            bad(p, "its block has terminals; say what each does under 'terminals:'");
        }
        if (!p.leads.isEmpty()) {
            List<String> names = p.part == null ? List.of() : Arrays.asList(p.part.leadNames());
            for (String lead : p.leads.keySet()) {
                if (!names.contains(lead)) {
                    bad(p, "leads: no '" + lead + "'; the part has " + names);
                }
            }
        }
        for (Markdown.Widget w : p.widgets()) {
            widget(p, w);
        }
    }

    private void link(GuidePage p, String link) {
        int colon = link.indexOf(':');
        String scheme = colon < 0 ? "" : link.substring(0, colon);
        String to = link.substring(colon + 1);
        switch (scheme) {
            case "guide" -> {
                String[] at = to.split("#", 2);
                GuidePage target = at[0].isEmpty() ? p : book.page(at[0]);
                if (target == null) {
                    bad(p, "a link leads to '" + at[0] + "', which is no page");
                } else if (at.length > 1 && target.body.stream().noneMatch(n -> n instanceof Markdown.Heading h
                    && h.anchor().equals(at[1]))) {
                    bad(p, "a link leads to '" + to + "', but that page has no such heading");
                }
            }
            case "term" -> {
                if (book.term(to) == null) {
                    bad(p, "the glossary has no '" + to + "'");
                }
            }
            case "item" -> {
                ResourceLocation id = ResourceLocation.tryParse(to);
                if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) {
                    bad(p, "there is no item '" + to + "'");
                }
            }
            case "key", "https" -> { }
            default -> bad(p, "a link leads to '" + link + "': use guide:, term:, item:, key: or https:");
        }
    }

    private void items(GuidePage p) {
        List<ResourceLocation> all = new ArrayList<>(p.items);
        if (p.item != null) {
            all.add(p.item);
        }
        if (!p.icon.isEmpty()) {
            all.add(GuidePage.id(p.icon));
        }
        for (ResourceLocation id : all) {
            if (!BuiltInRegistries.ITEM.containsKey(id)) {
                bad(p, "there is no item '" + id + "'");
            }
        }
    }

    /** The block a page's picture shows, or null. */
    @Nullable
    private BlockState shown(GuidePage p) {
        try {
            return shownBlock(p);
        } catch (GuideException e) {
            bad(p, "block: " + e.getMessage());
            return null;
        }
    }

    /** The block state page {@code p}'s picture shows: its {@code block}, or its item's own; null for none. */
    @Nullable
    public static BlockState shownBlock(GuidePage p) {
        if (!p.block.isEmpty()) {
            return RigBench.state(p.block);
        }
        Item item = p.item == null ? null : BuiltInRegistries.ITEM.get(p.item);
        if (!(item instanceof BlockItem b)) {
            return null;
        }
        // its front to the camera
        BlockState state = b.getBlock().defaultBlockState();
        return state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
            ? state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
            : state.hasProperty(BlockStateProperties.FACING) && state.getValue(BlockStateProperties.FACING) == Direction.NORTH
            ? state.setValue(BlockStateProperties.FACING, Direction.SOUTH) : state;
    }

    private void widget(GuidePage p, Markdown.Widget w) {
        String at = "line " + w.line() + " (" + w.type() + "): ";
        if (!p.id.matches("(" + only + ").*") && List.of("demo", "rig", "curve").contains(w.type())) {
            return;
        }
        try {
            switch (w.type()) {
                case "demo", "rig" -> run(p, at, LiveSpec.of(w, book.layouts()));
                case "curve" -> {
                    for (Curve.Line line : new Curve(w, book.layouts()).measure()) {
                        double lo = Double.POSITIVE_INFINITY, hi = Double.NEGATIVE_INFINITY;
                        for (double y : line.y()) {
                            lo = Math.min(lo, y);
                            hi = Math.max(hi, y);
                        }
                        read(p, at + line.label() + " from " + Numbers.of(line.y()[0], "") + " to "
                            + Numbers.of(line.y()[line.y().length - 1], "") + ", low " + Numbers.of(lo, "") + ", high "
                            + Numbers.of(hi, ""));
                        if (!(hi > lo)) {
                            bad(p, at + "the line '" + line.label() + "' is flat or empty");
                        }
                    }
                }
                case "recipe", "view" -> {
                    for (String id : w.fields().list(w.type().equals("recipe") ? "item" : "block")) {
                        if (w.type().equals("view")) {
                            RigBench.state(id);
                        } else if (!BuiltInRegistries.ITEM.containsKey(GuidePage.id(id))) {
                            bad(p, at + "there is no item '" + id + "'");
                        }
                    }
                }
                case "machine" -> {
                    MachineFile machine = MachineFile.read(w.fields().get("file", ""));
                    machines.add(machine.name);
                    if (!machine.unknown.isEmpty()) {
                        bad(p, at + "the machine is made of " + machine.unknown + ", which aren't in the game");
                    }
                    DiagramCheck.check(machine, what -> bad(p, at + what));
                }
                case "cards" -> {
                    for (String id : w.fields().list("pages")) {
                        if (book.page(id) == null) {
                            bad(p, at + "there is no page '" + id + "'");
                        }
                    }
                }
                case "challenge" -> {
                    String id = w.fields().get("id", "");
                    if (Challenge.get(id) == null || !p.id.equals("challenges/" + id)) {
                        bad(p, at + "the page of the challenge '" + id + "' is challenges/" + id);
                    }
                }
                default -> { }
            }
        } catch (GuideException e) {
            bad(p, e.getMessage().startsWith("line ") ? e.getMessage() : at + e.getMessage());
        } catch (RuntimeException e) {
            Voltaic.LOGGER.error("guide page {}", p.id, e);
            bad(p, at + e);
        }
    }

    private void run(GuidePage p, String at, LiveSpec spec) {
        Bench bench = spec.build();
        for (String s : bench.problems()) {
            bad(p, at + s);
        }
        List<Bench.Reading> all = new ArrayList<>(spec.readings(bench));
        all.addAll(spec.plots(bench));
        List<Bench.Goal> goals = spec.goals();
        spec.toggles().forEach(t -> bench.set(t.name(), bench.get(t.name())));
        spec.sliders(bench).forEach(t -> bench.get(t.name()));
        double seconds = RUN_SECONDS * Math.min(1, spec.speed);
        double left = spec.warm;
        if (left > 0 && spec.warmUp(bench, left, System.nanoTime()) == 0) {
            bad(p, at + "a slow frame ends its warm-up");
        }
        while (left > 0) {
            double next = spec.warmUp(bench, left, System.nanoTime() + RUN_NANOS);
            if (next == left) {
                bad(p, at + "its warm-up gets nowhere");
                break;
            }
            left = next;
        }
        bench.advance(0.05 * Math.min(1, spec.speed), System.nanoTime() + RUN_NANOS);
        advance(bench, seconds);
        read(p, at + show(all, bench));
        if (bench.time() < 0.9 * (spec.warm + seconds)) {
            bad(p, at + "it fell behind: " + bench.time() + " s of " + (spec.warm + seconds) + " s");
        }
        for (Bench.Reading r : all) {
            if (!Double.isFinite(r.expr().eval(bench::get))) {
                bad(p, at + "'" + r.expr() + "' reads " + r.expr().eval(bench::get));
            }
        }
        for (Bench.Goal g : goals) {
            if (g.done().holds(bench::get)) {
                bad(p, at + "the goal '" + g.text() + "' is met before the reader does anything");
            }
        }
        for (String s : bench.broken()) {
            bad(p, at + s + " burns out as the page opens");
        }
        if (spec.warm > 0 && bench instanceof BoardBench b) {
            for (String s : b.coldValves()) {
                bad(p, at + s + " is still cold as the page opens");
            }
        }
        solve(p, at, spec, bench, all, new ArrayList<>(goals));
    }

    /** Does what the page's solve lines say and sees each goal met on the way. */
    private void solve(GuidePage p, String at, LiveSpec spec, Bench bench, List<Bench.Reading> all, List<Bench.Goal> goals) {
        for (LiveSpec.Step step : spec.solution()) {
            step.set().forEach(bench::set);
            advance(bench, step.seconds());
            read(p, at + step.set() + ": " + show(all, bench));
            goals.removeIf(g -> g.done().holds(bench::get));
        }
        for (Bench.Goal g : goals) {
            if (spec.solution().isEmpty()) {
                unwritten.add(p.id + ".md: " + at + "no solve line says how to reach '" + g.text() + "'");
            } else {
                bad(p, at + "the solve lines don't reach the goal '" + g.text() + "'");
            }
        }
    }

    private static void advance(Bench bench, double seconds) {
        for (double left = seconds; left > 0; left -= 0.05) {
            bench.advance(Math.min(left, 0.05), System.nanoTime() + RUN_NANOS);
        }
    }

    private void read(GuidePage p, String what) {
        readings.add(p.id + ".md: " + what);
    }

    private static String show(List<Bench.Reading> all, Bench bench) {
        return all.stream().map(r -> r.label() + " " + Numbers.of(r.expr().eval(bench::get), r.unit())).distinct()
            .collect(Collectors.joining(", "));
    }

    /** Everything a player can hold or lay on a board has a page. */
    private void coverage(Set<ResourceLocation> hidden) {
        Set<ResourceLocation> missing = new TreeSet<>();
        for (ResourceLocation id : BuiltInRegistries.ITEM.keySet()) {
            if (id.getNamespace().equals(Voltaic.MOD_ID) && !hidden.contains(id) && book.pageFor(id) == null) {
                missing.add(id);
            }
        }
        for (ResourceLocation id : missing) {
            unwritten.add("no page is about the item " + id);
        }
        try {
            for (String machine : MachineFile.names()) {
                if (!machines.contains(machine)) {
                    unwritten.add("no page shows the machine " + machine);
                }
            }
        } catch (java.io.IOException e) {
            problems.add("the machines can't be listed: " + e);
        }
        Set<BoardDesign.Kind> two = new HashSet<>();
        for (GuidePage p : book.pages()) {
            if (p.part != null && !two.add(p.part)) {
                bad(p, "the part " + p.part + " has two pages");
            }
        }
    }
}
