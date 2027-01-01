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

import io.github.bernasdzn.voltaic.client.ClientChallenges;
import io.github.bernasdzn.voltaic.client.gui.Canvas;
import io.github.bernasdzn.voltaic.content.challenge.Challenge;
import io.github.bernasdzn.voltaic.guide.GuidePage;
import io.github.bernasdzn.voltaic.guide.Stage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** A stage of the way through the mod: what it is good for, and unfolded, what it takes and its steps, ticked as they are done. */
final class StageBox extends Prose.Linked {
    private static final int PAD = 8, TEXT = 30, STEP = 38;
    /** Ticks between two times that the server is asked to look at the circuits here. */
    private static final int ASK = 30;

    /** A step's or a heading's words, and how far down they stand. */
    private record Line(@Nullable Stage.Step step, ItemStack icon, @Nullable Component label, Flow flow, int top) {}

    private final Stage stage;
    private final PageMaker maker;
    private final ItemStack icon;
    private final Component name;
    private final List<Line> lines = new ArrayList<>();
    private Flow gives;
    private int headHigh;
    private boolean open;
    /** Whether the reader has folded or unfolded it; until then it is open while the player is at it. */
    private boolean chosen;
    private int asked;

    StageBox(PageMaker maker, Stage stage) {
        super(maker::follow);
        this.maker = maker;
        this.stage = stage;
        open = maker.current() == stage;
        icon = new ItemStack(BuiltInRegistries.ITEM.get(stage.icon()));
        int number = maker.stages().stream().filter(Stage::main).toList().indexOf(stage) + 1;
        name = Component.literal(number == 0 ? stage.name() : number + ".  " + stage.name()).withStyle(s -> s.withBold(true));
        above = 7;
    }

    @Override
    String anchor() {
        return stage.id();
    }

    @Override
    boolean unfold() {
        boolean was = open;
        open = chosen = true;
        return !was;
    }

    @Override
    protected int layout(int width) {
        lines.clear();
        gives = new Flow(Words.of(stage.gives()), width - TEXT - PAD);
        headHigh = 20 + gives.height() + 4;
        if (!open) {
            return headHigh;
        }
        int at = headHigh + 4;
        at = words("needs", stage.needs(), width, at);
        if (!stage.read().isEmpty()) {
            at = words("read", String.join(", ", stage.read().stream().map(p -> "[](guide:" + p + ")").toList()), width, at);
        }
        at += 5;
        for (Stage.Step step : stage.steps()) {
            Flow flow = new Flow(words(step), width - STEP - PAD);
            lines.add(new Line(step, icon(step), null, flow, at));
            at += flow.height() + 3;
        }
        return at + 4;
    }

    private int words(String key, String text, int width, int at) {
        Component label = Component.translatable("voltaic.guide.path." + key);
        Flow flow = new Flow(Words.of(text), width - TEXT - PAD - indent());
        lines.add(new Line(null, ItemStack.EMPTY, label, flow, at));
        return at + flow.height() + 2;
    }

    /** Room for the longer of the two labels. */
    private static int indent() {
        return Math.max(Canvas.fontWidth(Component.translatable("voltaic.guide.path.needs")),
            Canvas.fontWidth(Component.translatable("voltaic.guide.path.read"))) + 8;
    }

    private ItemStack icon(Stage.Step step) {
        if (step.item() != null) {
            return new ItemStack(BuiltInRegistries.ITEM.get(step.item()));
        }
        GuidePage p = maker.page("challenges/" + step.challenge());
        return p == null ? ItemStack.EMPTY : Words.icon(p);
    }

    /** "Make: Dynamo. What it does.", the name a link. */
    private Component words(Stage.Step step) {
        Challenge challenge = step.challenge() == null ? null : Challenge.get(step.challenge());
        GuidePage page = challenge == null ? null : maker.page("challenges/" + challenge.id());
        Component what = challenge == null ? step.item() == null ? Component.empty() : BuiltInRegistries.ITEM.get(step.item()).getDescription()
            : Component.translatable(challenge.key());
        String link = challenge == null ? "item:" + step.item() : "guide:challenges/" + challenge.id();
        String text = step.text().isEmpty() && page != null ? page.summary : step.text();
        MutableComponent out = Component.empty();
        out.append(Component.translatable("voltaic.guide.path." + (challenge == null ? "make" : "do")).withStyle(s -> s.withColor(Look.DIM & 0xFFFFFF)));
        out.append(" ").append(what.copy().withStyle(Style.EMPTY.withColor(Look.LINK & 0xFFFFFF).withInsertion(link)));
        return text.isEmpty() ? out : out.append(".  ").append(Words.of(text));
    }

    @Override
    void tick() {
        Progress.refresh();
        boolean here = maker.current() == stage;
        if (!chosen && open != here) {
            open = here;
            stale = true;
        }
        // what stands here already may be the next challenge
        if (open && here && asked-- <= 0) {
            asked = ASK;
            stage.challenges().stream().filter(ch -> !ClientChallenges.isDone(ch.id())).findFirst()
                .ifPresent(ch -> ClientChallenges.read(ch.id()));
        }
    }

    @Override
    void draw(Canvas c) {
        boolean done = Progress.done(stage), here = maker.current() == stage;
        boolean over = c.over(x, y, w, headHigh);
        c.sprite(over ? "card_hot" : "card", x, y, w, h);
        if (here) {
            c.fill(x + 2, y + 2, 2, h - 4, Look.BRASS);
        }
        c.item(icon, x + PAD, y + 7);
        Component state = done ? Component.translatable("voltaic.guide.path.done") : here ? Component.translatable("voltaic.guide.path.here")
            : after();
        int room = w - TEXT - 26;
        int nameWide = Math.min(room, c.font.width(name));
        c.text(c.fit(name, room), x + TEXT, y + 7, over ? Look.BRIGHT : Look.BRASS);
        int left = room - nameWide - 12;
        if (left > 30) {
            FormattedCharSequence said = c.fit(state, left);
            c.text(said, x + w - 22 - c.font.width(said), y + 7, done ? Look.GOOD : here ? Look.BRASS : Look.DIM);
        }
        c.icon(open ? "down" : "right", x + w - 18, y + 4, over ? Look.BRIGHT : Look.BRASS);
        gives.draw(c, x + TEXT, y + 19, Look.TEXT);
        if (!open) {
            return;
        }
        c.fill(x + PAD, y + headHigh - 1, w - 2 * PAD, 1, Look.LINE);
        Stage.Step next = Progress.next(stage);
        for (Line line : lines) {
            int ly = y + line.top;
            if (line.step == null) {
                c.text(line.label, x + TEXT, ly, Look.DIM);
                line.flow.draw(c, x + TEXT + indent(), ly, Look.TEXT);
                continue;
            }
            boolean met = Progress.done(stage, line.step);
            if (here && line.step == next) {
                c.fill(x + PAD - 2, ly - 2, w - 2 * PAD + 4, line.flow.height() + 1, 0x28E7B95B);
            }
            c.icon(met ? "check" : "todo", x + PAD, ly - 2, met ? Look.GOOD : Look.BRASS);
            if (!line.icon.isEmpty()) {
                c.item(line.icon, x + PAD + 16, ly - 1, 10);
            }
            line.flow.draw(c, x + STEP, ly, met ? Look.DIM : Look.TEXT);
        }
    }

    /** What comes before a branch, as long as that isn't done. */
    private Component after() {
        for (Stage s : maker.stages()) {
            if (s.id().equals(stage.after()) && !Progress.done(s)) {
                return Component.translatable("voltaic.guide.path.after", s.name());
            }
        }
        return Component.empty();
    }

    @Override
    String linkAt(double mx, double my) {
        if (my < y + headHigh) {
            return gives.linkAt(mx, my);
        }
        for (Line line : lines) {
            if (my >= y + line.top && my < y + line.top + line.flow.height()) {
                return line.flow.linkAt(mx, my);
            }
        }
        return null;
    }

    @Override
    boolean click(double mx, double my, int button) {
        if (super.click(mx, my, button)) {
            return true;
        }
        if (my >= y + headHigh) {
            return false;
        }
        Live.press();
        open = !open;
        chosen = stale = true;
        return true;
    }
}
