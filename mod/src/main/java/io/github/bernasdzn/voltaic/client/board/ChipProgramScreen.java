/*
 * Create: Voltaic - realistic electricity for Create
 * Copyright (C) 2026 BernasDzn and contributors
 *
 * Portions derived from CircuitJS1, Copyright (C) Paul Falstad and Iain Sharp,
 * https://github.com/sharpie7/circuitjs1, licensed GPL-2.0-or-later.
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

import com.mojang.blaze3d.platform.Window;
import io.github.bernasdzn.voltaic.client.gui.CodeField;
import io.github.bernasdzn.voltaic.client.gui.Front;
import io.github.bernasdzn.voltaic.client.gui.Ink;
import io.github.bernasdzn.voltaic.client.gui.Key;
import io.github.bernasdzn.voltaic.client.gui.PanelScreen;
import io.github.bernasdzn.voltaic.client.gui.Scroll;
import io.github.bernasdzn.voltaic.client.gui.Spot;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.network.ChipAskPayload;
import io.github.bernasdzn.voltaic.network.ChipBurnPayload;
import io.github.bernasdzn.voltaic.network.ChipStatePayload;
import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.ChipProgram;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * The program of a microcontroller, on a board in the world or on the drafting table: written on the left, checked as it is
 * written, burnt into the chip with a key. On the right is how full the chip is, and what every number of the program that runs
 * in it is just now.
 */
public class ChipProgramScreen extends PanelScreen {
    private static final int SIDE = 132;
    private static final int GUTTER = 24;
    private static final int PAPER = 0xFF15110D, PAPER_LINE = 0xFF211A13;
    private static final int WORD = 0xFFFFC04D, NUMBER = 0xFF86D4DC, REMARK = 0xFF8C8068, NAME = 0xFFEDE3C8, SIGN = 0xFFB9A888;
    /** Asks the server for news of the chip every so many ticks. */
    private static final int ASK_TICKS = 4;

    /** Where a program is kept and what runs it. */
    interface Chip {
        /** What is burnt into it, packed; null once it is gone. */
        @Nullable
        String text();

        void burn(String text);

        /** What it is about, or null if nobody knows. */
        @Nullable
        Board.ChipState state();

        void tick();

        /** What the board is called. */
        String where();
    }

    /** What was written and not burnt when a window closed, by the chip it was for: it is there again when it opens. */
    private static final Map<Object, String> DRAFTS = new HashMap<>();

    private final Chip chip;
    private final Object id;
    @Nullable
    private final Screen back;
    private final CodeField code;
    private final Scroll watched = new Scroll();
    private ChipProgram program;
    private boolean examples;
    /** Where the mouse was as something was typed: until it moves, no words are explained over what is being written. */
    private double typedAt = Double.NaN;
    /** What each number was last, and when it became so. */
    private final Map<Integer, double[]> changes = new HashMap<>();

    protected ChipProgramScreen(Chip chip, Object id, @Nullable Screen back) {
        super(Component.translatable("voltaic.chip.title"), Front.WOOD);
        this.chip = chip;
        this.id = id;
        this.back = back;
        String burnt = chip.text(), draft = DRAFTS.get(id);
        String source = draft != null ? draft : burnt == null ? "" : ChipProgram.unpack(burnt);
        program = ChipProgram.of(source);
        code = new CodeField(source, ChipProgram.MAX_SOURCE, t -> program = ChipProgram.of(t));
    }

    /** Opens the program of microcontroller {@code part} of the board at {@code pos}. */
    public static void open(BlockPos pos, int part) {
        Minecraft.getInstance().setScreen(new ChipProgramScreen(new Placed(pos, part), pos.asLong() + "/" + part, null));
    }

    /** Opens the one of a chip on the drafting table, and goes back there. */
    static void open(Screen table, Object id, Supplier<String> text, Consumer<String> burn, Supplier<Board.ChipState> state, Runnable tick, String where) {
        Minecraft.getInstance().setScreen(new ChipProgramScreen(new Chip() {
            @Override
            public String text() {
                return text.get();
            }

            @Override
            public void burn(String t) {
                burn.accept(t);
            }

            @Override
            public Board.ChipState state() {
                return state.get();
            }

            @Override
            public void tick() {
                tick.run();
            }

            @Override
            public String where() {
                return where;
            }
        }, id, table));
    }

    public static void receive(ChipStatePayload news) {
        if (Minecraft.getInstance().screen instanceof ChipProgramScreen s && s.chip instanceof Placed p && p.pos.equals(news.pos())
            && p.part == news.part()) {
            p.state = news.state();
        }
    }

    /** One on a board in the world. */
    private static final class Placed implements Chip {
        final BlockPos pos;
        final int part;
        @Nullable
        Board.ChipState state;
        private int ticks;

        Placed(BlockPos pos, int part) {
            this.pos = pos;
            this.part = part;
        }

        @Nullable
        private BoardDesign.Part part() {
            Minecraft mc = Minecraft.getInstance();
            BoardDesign d = mc.level != null && mc.level.getBlockEntity(pos) instanceof CircuitBoardBlockEntity be ? be.design() : null;
            return d != null && part < d.parts().size() && d.parts().get(part).kind() == BoardDesign.Kind.MICROCONTROLLER
                ? d.parts().get(part) : null;
        }

        @Override
        public String text() {
            BoardDesign.Part p = part();
            var player = Minecraft.getInstance().player;
            return p == null || player == null || !player.canInteractWithBlock(pos, ChipAskPayload.SPARE) ? null : p.text();
        }

        @Override
        public void burn(String text) {
            state = null;
            PacketDistributor.sendToServer(new ChipBurnPayload(pos, part, text));
        }

        @Override
        public Board.ChipState state() {
            return state;
        }

        @Override
        public void tick() {
            if (ticks++ % ASK_TICKS == 0) {
                PacketDistributor.sendToServer(new ChipAskPayload(pos, part));
            }
        }

        @Override
        public String where() {
            Minecraft mc = Minecraft.getInstance();
            BoardDesign d = mc.level != null && mc.level.getBlockEntity(pos) instanceof CircuitBoardBlockEntity be ? be.design() : null;
            return d == null ? "" : d.name();
        }
    }

    // ---- its business ----------------------------------------------------------------------------

    @Override
    public String guidePage() {
        return "parts/microcontroller";
    }

    @Override
    protected int scaleFor(Window w) {
        return filling(w);
    }

    @Override
    protected boolean lowScrews() {
        return false;
    }

    private boolean dirty() {
        String burnt = chip.text();
        return burnt != null && !ChipProgram.pack(code.text()).equals(burnt);
    }

    private boolean good() {
        return program.problems().isEmpty() && ChipProgram.fits(code.text());
    }

    private void burn() {
        if (dirty() && good()) {
            chip.burn(ChipProgram.pack(code.text()));
            changes.clear();
            DRAFTS.remove(id);
            click(1.8f, 0.25f);
        }
    }

    @Override
    public void tick() {
        if (chip.text() == null) {
            onClose();
            return;
        }
        chip.tick();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(back);
    }

    @Override
    public void removed() {
        if (chip.text() != null && dirty()) {
            DRAFTS.put(id, code.text());
        } else {
            DRAFTS.remove(id);
        }
    }

    private double mouse() {
        return minecraft.mouseHandler.xpos() * 1e5 + minecraft.mouseHandler.ypos();
    }

    @Override
    public boolean charTyped(char ch, int modifiers) {
        examples = false;
        typedAt = mouse();
        return code.typed(ch);
    }

    @Override
    protected boolean key(int key, int scan) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (examples) {
                examples = false;
                return true;
            }
            return false;
        }
        if (hasControlDown() && (key == GLFW.GLFW_KEY_S || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            burn();
        } else {
            typedAt = mouse();
            code.key(key);
        }
        return true; // (every other key is for writing, even those that would close a menu)
    }

    // ---- drawing -----------------------------------------------------------------------------------

    @Override
    protected void draw() {
        String burnt = chip.text();
        if (burnt == null) {
            return;
        }
        ChipProgram runs = ChipProgram.ofText(burnt);
        Board.ChipState state = chip.state();
        int w = Math.min(wide - 6, 620), h = Math.min(high - 4, 400), x = (wide - w) / 2, y = (high - h) / 2;
        int left = x + RAIL + 6, right = x + w - RAIL - 6, top = y + RAIL + HEAD, bottom = y + h - RAIL - 6;
        front(x, y, w, h, title);
        int from = x + RAIL + 25 + c.font.width(title);
        write(c.fit(Component.literal(chip.where()), right - 46 - from), from, y + RAIL + 6, front.faint);

        int codeWide = right - left - SIDE - 6, codeHigh = bottom - top - 26;
        well(left - 1, top - 1, codeWide + 2, codeHigh + 2);
        c.fill(left, top, codeWide, codeHigh, PAPER);
        c.fill(left, top, GUTTER - 4, codeHigh, PAPER_LINE);
        int now = state == null || state.at() < 0 || !runs.source().equals(ChipProgram.of(code.text()).source()) ? -1 : runs.lineOf(state.at() - 1);
        code.draw(this, left + 2, top + 3, codeWide - 3, codeHigh - 5, GUTTER, dt, (n, line, tx, ty) -> line(n, line, tx, ty, left, n == now));

        side(right - SIDE, top, SIDE, bottom - top - 26, runs, state);
        foot(left, bottom - 20, right - left, burnt, state);
        if (examples) {
            above(() -> examples(left, right, bottom - 24));
        }
    }

    /** A line of the program, its number before it. */
    private void line(int n, String line, int x, int y, int left, boolean now) {
        ChipProgram.Problem wrong = program.problems().stream().filter(p -> p.line() == n).findFirst().orElse(null);
        String number = String.valueOf(n + 1);
        if (now) {
            c.fill(left, y - 1, GUTTER - 4, CodeField.LINE, 0xFF3E5A2C);
        }
        c.text(number, left + GUTTER - 7 - c.font.width(number), y, wrong != null ? Ink.BAD : now ? Ink.GOOD : n == code.line() ? Ink.CREAM : Ink.FAINT);
        c.clip(left + GUTTER, 0, 4000, 4000);
        int i = 0;
        while (i < line.length()) {
            char ch = line.charAt(i);
            int from = i, colour = SIGN;
            boolean word = false;
            if (ch == '\'') {
                i = line.length();
                colour = REMARK;
            } else if (Character.isLetter(ch) || ch == '_') {
                while (i < line.length() && (Character.isLetterOrDigit(line.charAt(i)) || line.charAt(i) == '_')) {
                    i++;
                }
                String s = line.substring(from, i).toUpperCase(Locale.ROOT);
                s = s.equals("SECOND") ? "SECONDS" : s;
                word = ChipProgram.isWord(s);
                colour = word ? WORD : NAME;
                if (s.equals("REM")) {
                    i = line.length();
                    colour = REMARK;
                }
            } else if (Character.isDigit(ch) || (ch == '$' || ch == '%') && i + 1 < line.length() && Character.digit(line.charAt(i + 1), ch == '$' ? 16 : 2) >= 0) {
                i++;
                while (i < line.length() && (Character.digit(line.charAt(i), ch == '$' ? 16 : 10) >= 0 || line.charAt(i) == '.')) {
                    i++;
                }
                colour = NUMBER;
            } else {
                i++;
            }
            String s = line.substring(from, i), key = s.equalsIgnoreCase("SECOND") ? "seconds" : s.toLowerCase(Locale.ROOT);
            int at = x + c.font.width(line.substring(0, from)), wide = c.font.width(s);
            c.text(s, at, y, colour);
            if (word && typedAt != mouse()) {
                key = "voltaic.chip.word." + key;
                tip(at, y - 1, wide, CodeField.LINE, Component.translatable(key + ".use"), Component.translatable(key));
            }
        }
        if (wrong != null) {
            int a = Math.min(wrong.column(), line.length()), b = a;
            while (b < line.length() && (b == a || Character.isLetterOrDigit(line.charAt(b)))) {
                b++;
            }
            int ax = x + c.font.width(line.substring(0, a)), bx = Math.max(ax + 5, x + c.font.width(line.substring(0, b)));
            for (int k = ax; k < bx; k++) {
                c.fill(k, y + 8 + (k & 2) / 2, 1, 1, Ink.BAD);
            }
        }
        c.unclip();
    }

    private static Component said(ChipProgram.Problem p) {
        return Component.translatable("voltaic.chip.problem." + p.key(), p.args().toArray());
    }

    /** How full it is, and what the numbers in it are. */
    private void side(int x, int y, int w, int h, ChipProgram runs, @Nullable Board.ChipState state) {
        group(x, y, w, 47);
        fill(x + 6, y + 6, w - 12, "words", program.length(), ChipProgram.WORDS);
        fill(x + 6, y + 26, w - 12, "memory", program.memory(), ChipProgram.MEMORY);
        int top = y + 51, high = h - 51;
        group(x, top, w, high);
        boolean on = state != null && state.at() >= 0;
        write(Component.translatable("voltaic.chip.now"), x + 6, top + 5);
        lamp(x + w - 15, top + 4, "green", on);
        tip(x + 2, top + 2, w - 4, 13, Component.translatable("voltaic.chip.now"), Component.translatable(on ? "voltaic.chip.now.tip" : "voltaic.chip.now.off"));
        int bx = x + 5, by = top + 17, bw = w - 10, bh = high - 22;
        well(bx - 1, by - 1, bw + 2, bh + 2);
        c.fill(bx, by, bw, bh, PAPER);
        int rows = runs.names().stream().mapToInt(n -> Math.max(1, n.count())).sum();
        watched.bar(this, "watchbar", bx + bw - 7, by, bh, rows * 10 + 4, dt);
        spot("watch", bx, by, bw - 8, bh).quiet().wheel(n -> watched.by(-n * 20));
        c.clip(bx, by, bw - 8, bh);
        int ry = by + 3 - watched.at();
        for (ChipProgram.Name n : runs.names()) {
            for (int i = 0; i < Math.max(1, n.count()); i++) {
                if (ry > by - 10 && ry < by + bh) {
                    int value = on ? state.memory()[n.at() + i] : 0;
                    String s = on ? String.valueOf(value) : "-";
                    c.text(c.fit(Component.literal(n.count() == 0 ? n.name() : n.name() + "(" + i + ")"), bw - 52), bx + 4, ry, Ink.DIM);
                    c.text(s, bx + bw - 11 - c.font.width(s), ry, Ink.mix(Ink.CREAM, Ink.VOLTS, on ? fresh(n.at() + i, value) : 0));
                }
                ry += 10;
            }
        }
        c.unclip();
        if (rows == 0) {
            var lines = c.wrap(Component.translatable("voltaic.chip.no_names"), bw - 14);
            for (int i = 0; i < lines.size(); i++) {
                c.text(lines.get(i), bx + 6, by + 6 + i * 10, Ink.FAINT);
            }
        }
    }

    /** How lately number {@code at} became what it is: 1 just now, 0 a while ago. */
    private double fresh(int at, int value) {
        double[] was = changes.computeIfAbsent(at, k -> new double[] {value, -10});
        if (was[0] != value) {
            was[0] = value;
            was[1] = c.time;
        }
        return Math.max(0, 1 - (c.time - was[1]) / 0.8);
    }

    private void fill(int x, int y, int w, String what, int used, int most) {
        Component name = Component.translatable("voltaic.chip." + what);
        write(name, x, y);
        String s = Math.round(100.0 * used / most) + "%";
        write(Component.literal(s).getVisualOrderText(), x + w - c.font.width(s), y, front.faint);
        c.fill(x, y + 11, w, 4, PAPER);
        c.fill(x, y + 11, Math.min(w, (int) Math.ceil((double) w * used / most)), 4, used > most ? Ink.BAD : used > most * 0.9 ? Ink.WARN : 0xFFC9914A);
        tip(x, y, w, 16, name, Component.translatable("voltaic.chip." + what + ".tip", used, most));
    }

    private void foot(int x, int y, int w, String burnt, @Nullable Board.ChipState state) {
        List<ChipProgram.Problem> problems = program.problems();
        boolean dirty = dirty(), good = good();
        int keys = x + w - 60;
        new Key(this, "burn", keys, y, 60, 20).icon("bolt").label(Component.translatable("voltaic.chip.burn")).cream().works(dirty && good)
            .tip(Component.translatable("voltaic.chip.burn"), Component.translatable("voltaic.chip.burn.tip")).press(this::burn);
        new Key(this, "redo", keys -= 22, y, 20, 20).icon("redo").works(code.canRedo()).tip(Component.translatable("voltaic.chip.redo"), null)
            .press(code::redo);
        new Key(this, "undo", keys -= 21, y, 20, 20).icon("undo").works(code.canUndo()).tip(Component.translatable("voltaic.chip.undo"), null)
            .press(code::undo);
        int ex = c.font.width(Component.translatable("voltaic.chip.examples")) + 14;
        new Key(this, "examples", keys -= ex + 2, y, ex, 20).label(Component.translatable("voltaic.chip.examples")).on(examples)
            .tip(Component.translatable("voltaic.chip.examples"), Component.translatable("voltaic.chip.examples.tip"))
            .press(() -> examples = !examples);
        int room = keys - x - 22;
        lamp(x + 2, y + 5, !problems.isEmpty() || !good ? "red" : dirty ? "amber" : "green", true);
        if (!problems.isEmpty()) {
            ChipProgram.Problem p = problems.stream().filter(q -> q.line() == code.line()).findFirst().orElse(problems.get(0));
            Component text = Component.translatable("voltaic.chip.line", p.line() + 1, said(p));
            Spot s = spot("problem", x, y, room + 18, 20).press(() -> code.go(p.line(), p.column()));
            write(c.fit(text, room), x + 16, y + 6, s.hot ? Ink.CREAM : front.ink);
            tip(x, y, room + 18, 20, text, null);
            return;
        }
        String say = !good ? "too_long" : dirty ? "unburnt" : burnt.isEmpty() ? "empty" : state != null && state.at() < 0 ? "no_power" : "burnt";
        Component text = Component.translatable("voltaic.chip." + say);
        write(c.fit(text, room), x + 16, y + 6, front.ink);
        tip(x, y, room + 18, 20, text, null);
    }

    /** The programs to begin with, over the key that opens them. */
    private void examples(int left, int right, int bottom) {
        int n = ChipProgram.EXAMPLES.size(), w = 250, h = n * 24 + 10;
        int x = Math.max(left, right - 104 - w), y = bottom - h;
        c.sprite("shadow", x - 3, y - 2, w + 6, h + 6);
        c.sprite("note", x, y, w, h);
        for (int i = 0; i < n; i++) {
            String name = ChipProgram.EXAMPLES.get(i);
            int ry = y + 5 + i * 24;
            Spot s = spot("example" + i, x + 4, ry, w - 8, 23).press(() -> {
                code.replace(ChipProgram.example(name) + "\n");
                examples = false;
            });
            if (s.hot) {
                c.fill(x + 4, ry, w - 8, 23, 0x30FFE0A0);
            }
            c.text(Component.translatable("voltaic.chip.example." + name), x + 9, ry + 2, Ink.VOLTS);
            c.text(c.fit(Component.translatable("voltaic.chip.example." + name + ".tip"), w - 18), x + 9, ry + 12, Ink.CREAM);
        }
    }
}
