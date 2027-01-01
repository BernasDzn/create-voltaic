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

import io.github.bernasdzn.voltaic.content.challenge.Challenge;
import io.github.bernasdzn.voltaic.guide.GuideBook;
import io.github.bernasdzn.voltaic.guide.GuideException;
import io.github.bernasdzn.voltaic.guide.GuidePage;
import io.github.bernasdzn.voltaic.guide.LiveSpec;
import io.github.bernasdzn.voltaic.guide.Markdown;
import io.github.bernasdzn.voltaic.guide.RigBench;
import io.github.bernasdzn.voltaic.guide.Stage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

/**
 * Lays out a page: its head, what its author wrote, and what the game already knows about its
 * subject (how it is made, what it goes into, where it comes in the guide).
 */
final class PageMaker {
    private final GuideScreen screen;
    private final GuideBook book;
    private final GuidePage page;

    PageMaker(GuideScreen screen, GuideBook book, GuidePage page) {
        this.screen = screen;
        this.book = book;
        this.page = page;
    }

    // ---- what the elements ask of the screen ------------------------------------------------

    int scale() {
        return screen.scale();
    }

    void follow(String link) {
        screen.follow(link);
    }

    @Nullable
    GuidePage page(String id) {
        return book.page(id);
    }

    /** The way through the mod, and where on it the player is; null at its end. */
    List<Stage> stages() {
        return book.stages();
    }

    @Nullable
    Stage current() {
        return Progress.current(book);
    }

    /** Goes to an item's page, if it has one of its own or is told of on another. */
    boolean open(Item item) {
        GuidePage p = book.pageFor(BuiltInRegistries.ITEM.getKey(item));
        if (p == null || p == page) {
            return false;
        }
        Live.press();
        follow("guide:" + p.id);
        return true;
    }

    void openScreen(Screen other) {
        screen.leaveFor(other);
    }

    /** Opens a screen of the guide's own, which goes back to the one it is given. */
    void openScreen(Function<Screen, Screen> other) {
        Minecraft.getInstance().setScreen(other.apply(screen));
    }

    /** What stands over a page's title: its chapter and its group. */
    Component kicker(GuidePage p) {
        GuideBook.Section s = book.section(p.section);
        if (s == null) {
            return Component.empty();
        }
        if (p == s.index()) {
            return Component.translatable("voltaic.guide.chapter");
        }
        String group = s.index().groups.get(p.group);
        return Words.title(s.index()).copy().append(group == null ? "" : "  ›  " + group);
    }

    // ---- the page ---------------------------------------------------------------------------

    List<Element> build(@Nullable BlockPos lookedAt) {
        List<Element> out = new ArrayList<>();
        out.add(new Hero(page, this));
        if (page.untranslated) {
            out.add(new Prose.Text(Component.translatable("voltaic.guide.untranslated"), Look.FAINT, this::follow));
        }
        if (lookedAt != null) {
            out.add(new ThisOne(this, lookedAt));
        }
        if (page.id.equals("index")) {
            home(out);
            return out;
        }
        List<Element> body = Prose.of(page.body, this);
        if (!body.isEmpty()) {
            body.get(0).above = Math.max(10, body.get(0).above);
        }
        out.addAll(body);
        if (page.isIndex()) {
            chapter(out);
        } else {
            making(out);
            see(out);
        }
        turn(out);
        return out;
    }

    private void head(List<Element> out, String key) {
        out.add(new Prose.Head(Component.translatable("voltaic.guide." + key), 2, key));
    }

    private void home(List<Element> out) {
        Stage now = current();
        if (!stages().isEmpty()) {
            head(out, now != null && Progress.fresh(book) ? "path.start" : "path.title");
            out.add(new PathMap(this));
            if (now != null) {
                out.add(new StageBox(this, now));
            }
            out.add(new Prose.Text("[" + Component.translatable("voltaic.guide.path.all").getString() + "](guide:" + Stage.PAGE + ")",
                Look.TEXT, this::follow));
        }
        out.addAll(Prose.of(page.body, this));
        GuidePage last = book.page(GuideClient.state().last());
        if (last != null && !last.id.equals("index")) {
            head(out, "continue");
            List<GuidePage> resume = new ArrayList<>();
            for (String id : GuideClient.state().recent()) {
                GuidePage p = book.page(id);
                if (p != null && !p.id.equals("index") && resume.size() < 2) {
                    resume.add(p);
                }
            }
            out.add(new Cards(this, resume));
        }
        List<GuidePage> pinned = GuideClient.state().pins().stream().map(book::page)
            .filter(java.util.Objects::nonNull).toList();
        if (!pinned.isEmpty()) {
            head(out, "pinned");
            out.add(new Cards(this, pinned));
        }
        head(out, "chapters");
        out.add(new Cards(this, book.sections().stream().map(GuideBook.Section::index).toList()));
    }

    private void chapter(List<Element> out) {
        GuideBook.Section s = book.section(page.section);
        if (s == null) {
            return;
        }
        for (Map.Entry<String, List<GuidePage>> e : s.grouped().entrySet()) {
            String name = page.groups.get(e.getKey());
            if (name != null) {
                out.add(new Prose.Head(Component.literal(name), 2, Markdown.anchor(name)));
            }
            out.add(new Cards(this, e.getValue()));
        }
    }

    /** Recipes, and what this goes into. */
    private void making(List<Element> out) {
        Set<Item> subject = new LinkedHashSet<>();
        if (GuideBook.itemOf(page) != null) {
            subject.add(BuiltInRegistries.ITEM.get(GuideBook.itemOf(page)));
        }
        if (page.body.stream().noneMatch(n -> n instanceof Markdown.Widget w && w.type().equals("recipe"))) {
            page.items.forEach(i -> subject.add(BuiltInRegistries.ITEM.get(i)));
            List<Recipes.Shown> recipes = new ArrayList<>();
            subject.forEach(i -> recipes.addAll(Recipes.making(i, 3)));
            if (!recipes.isEmpty()) {
                head(out, "making");
                out.add(new RecipeView(this, recipes));
            }
        }
        Set<Item> uses = new LinkedHashSet<>();
        subject.forEach(i -> uses.addAll(Recipes.uses(i)));
        uses.removeAll(subject);
        if (!uses.isEmpty()) {
            head(out, "used_in");
            out.add(new RecipeView.Shelf(this, uses.stream()
                .sorted(Comparator.comparing(i -> i.getDescription().getString())).toList()));
        }
    }

    private void see(List<Element> out) {
        List<GuidePage> see = page.see.stream().map(book::page).filter(java.util.Objects::nonNull).toList();
        if (!see.isEmpty()) {
            head(out, "see");
            out.add(new Cards(this, see));
        }
    }

    /** The pages either side of this one in its chapter. */
    private void turn(List<Element> out) {
        GuideBook.Section s = book.section(page.section);
        if (s == null) {
            return;
        }
        List<GuidePage> all = new ArrayList<>(s.pages());
        all.add(0, s.index());
        int at = all.indexOf(page);
        GuidePage before = at > 0 ? all.get(at - 1) : null;
        GuidePage after = at >= 0 && at < all.size() - 1 ? all.get(at + 1) : null;
        if (before != null || after != null) {
            out.add(new Cards.Turn(this, before, after));
        }
    }

    /** The live block a page's fence describes; a mistake in it is shown in its place. */
    Element widget(Markdown.Widget w) {
        String key = page.id + ":" + w.line();
        try {
            return switch (w.type()) {
                case "demo" -> new BoardLive(this, key, LiveSpec.of(w, book.layouts()));
                case "rig" -> new RigLive(this, key, LiveSpec.of(w, book.layouts()));
                case "curve" -> new CurvePlot(this, key, w);
                case "recipe" -> {
                    List<Recipes.Shown> recipes = new ArrayList<>();
                    for (String id : w.fields().list("item")) {
                        recipes.addAll(Recipes.making(BuiltInRegistries.ITEM.get(GuidePage.id(id)), 2));
                    }
                    yield new RecipeView(this, recipes);
                }
                case "view" -> new Gallery(this, w.fields().list("block").stream().map(RigBench::state).toList());
                case "machine" -> new MachineView(this, w.fields());
                case "challenge" -> {
                    Challenge challenge = Challenge.get(w.fields().get("id", ""));
                    if (challenge == null) {
                        throw new GuideException("line " + w.line() + ": there is no challenge '" + w.fields().get("id", "") + "'");
                    }
                    yield new ChallengeBox(this, challenge);
                }
                case "path" -> new PathMap(this);
                case "stage" -> {
                    String id = w.fields().get("id", "");
                    Stage stage = stages().stream().filter(s -> s.id().equals(id)).findFirst().orElse(null);
                    yield new StageBox(this, stage == null ? Stage.of(w) : stage);
                }
                case "cards" -> new Cards(this, w.fields().list("pages").stream().map(book::page)
                    .filter(java.util.Objects::nonNull).toList());
                default -> throw new GuideException("line " + w.line() + ": '" + w.type() + "'?");
            };
        } catch (RuntimeException e) {
            CurvePlot.failed(key, e);
            return new Prose.Text(Component.literal(page.id + ".md: " + e.getMessage()), Look.BAD, this::follow);
        }
    }
}
