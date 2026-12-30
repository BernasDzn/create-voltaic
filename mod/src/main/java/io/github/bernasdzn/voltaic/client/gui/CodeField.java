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
package io.github.bernasdzn.voltaic.client.gui;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Many lines of text to write in, with all that one's fingers expect: arrows, whole words with Ctrl, Shift to mark, the mouse,
 * the clipboard, and undo. It holds the text and where one is in it; whoever draws it (see {@link #draw}) says what each line
 * looks like.
 */
public final class CodeField {
    /** From one line to the next, pixels. */
    public static final int LINE = 10;
    private static final int UNDOS = 200;
    /** How long after one another letters may come to be undone together, seconds. */
    private static final double TOGETHER = 1.2;

    private record State(String text, int caret, int mark) {
    }

    private final int most;
    private final Consumer<String> changed;
    private String text = "";
    private String[] lines = {""};
    private int caret, mark;
    /** Where along its line the caret wants to be when it goes up and down, pixels, or -1. */
    private double along = -1;
    private final Deque<State> done = new ArrayDeque<>(), undone = new ArrayDeque<>();
    private double lastLetter = -10;
    private final Scroll scroll = new Scroll();
    private int side;
    private boolean follow;
    private int room = 10;
    @Nullable
    private ToIntFunction<String> width;
    private int textX, textY;

    /** @param changed gets the text whenever it is another */
    public CodeField(String text, int most, Consumer<String> changed) {
        this.most = most;
        this.changed = changed;
        this.text = text;
        lines = text.split("\n", -1);
    }

    public String text() {
        return text;
    }

    public String[] lines() {
        return lines;
    }

    /** The line the caret is in, from 0. */
    public int line() {
        return lineAt(caret);
    }

    /** Puts another text in, which can be undone. */
    public void replace(String with) {
        remember(false);
        become(with, 0, 0);
        scroll.top();
    }

    /** Goes to a letter of a line. */
    public void go(int line, int column) {
        int l = Mth.clamp(line, 0, lines.length - 1);
        caret = mark = start(l) + Mth.clamp(column, 0, lines[l].length());
        moved();
    }

    // ---- text --------------------------------------------------------------------------------

    private int lineAt(int index) {
        int l = 0;
        for (int i = text.indexOf('\n'); i >= 0 && i < index; i = text.indexOf('\n', i + 1)) {
            l++;
        }
        return l;
    }

    private int start(int line) {
        int s = 0;
        for (int l = 0; l < line; l++) {
            s += lines[l].length() + 1;
        }
        return s;
    }

    private void become(String to, int caret, int mark) {
        text = to;
        lines = to.split("\n", -1);
        this.caret = Mth.clamp(caret, 0, to.length());
        this.mark = Mth.clamp(mark, 0, to.length());
        changed.accept(to);
        moved();
    }

    private void moved() {
        follow = true;
        along = -1;
    }

    private void remember(boolean letter) {
        double now = net.minecraft.Util.getNanos() / 1e9;
        boolean goesOn = letter && now - lastLetter < TOGETHER && !done.isEmpty();
        lastLetter = letter ? now : -10;
        if (!goesOn) {
            done.push(new State(text, caret, mark));
            if (done.size() > UNDOS) {
                done.removeLast();
            }
        }
        undone.clear();
    }

    private void put(String s, boolean letter) {
        int a = Math.min(caret, mark), b = Math.max(caret, mark);
        if (text.length() - (b - a) + s.length() > most) {
            return;
        }
        remember(letter && a == b);
        become(text.substring(0, a) + s + text.substring(b), a + s.length(), a + s.length());
    }

    private void cut(int from, int to) {
        if (from != to) {
            remember(true);
            become(text.substring(0, from) + text.substring(to), from, from);
        }
    }

    public boolean canUndo() {
        return !done.isEmpty();
    }

    public boolean canRedo() {
        return !undone.isEmpty();
    }

    public void undo() {
        swap(done, undone);
    }

    public void redo() {
        swap(undone, done);
    }

    private void swap(Deque<State> from, Deque<State> to) {
        if (!from.isEmpty()) {
            State s = from.pop();
            to.push(new State(text, caret, mark));
            lastLetter = -10;
            become(s.text, s.caret, s.mark);
        }
    }

    // ---- keys ----------------------------------------------------------------------------------

    public boolean typed(char ch) {
        if (ch >= ' ' && ch != 0x7f && !Character.isSurrogate(ch)) {
            put(String.valueOf(ch), true);
            return true;
        }
        return false;
    }

    private boolean wordAt(int i) {
        return i >= 0 && i < text.length() && (Character.isLetterOrDigit(text.charAt(i)) || text.charAt(i) == '_');
    }

    private int wordFrom(int i, int way) {
        int at = i;
        while (at + way >= 0 && at + way <= text.length() && !wordAt(way < 0 ? at - 1 : at)) {
            at += way;
        }
        while (at + way >= 0 && at + way <= text.length() && wordAt(way < 0 ? at - 1 : at)) {
            at += way;
        }
        return at;
    }

    private void to(int index) {
        caret = Mth.clamp(index, 0, text.length());
        if (!Screen.hasShiftDown()) {
            mark = caret;
        }
        moved();
    }

    private void vertical(int by) {
        int l = line(), column = caret - start(l), to = Mth.clamp(l + by, 0, lines.length - 1);
        double want = along >= 0 || width == null ? along : width.applyAsInt(lines[l].substring(0, column));
        if (l + by < 0 || l + by >= lines.length) {
            to(by < 0 ? 0 : text.length());
        } else {
            to(start(to) + nearest(lines[to], want));
        }
        along = want;
    }

    private int nearest(String line, double x) {
        if (width == null) {
            return 0;
        }
        int i = 0;
        while (i < line.length() && width.applyAsInt(line.substring(0, i + 1)) - width.applyAsInt(line.substring(i, i + 1)) / 2.0 <= x) {
            i++;
        }
        return i;
    }

    /** A key of the keyboard. Returns whether it means anything here. */
    public boolean key(int key) {
        boolean ctrl = Screen.hasControlDown();
        int l = line(), from = start(l), a = Math.min(caret, mark), b = Math.max(caret, mark);
        var clip = Minecraft.getInstance().keyboardHandler;
        if (Screen.isSelectAll(key)) {
            mark = 0;
            caret = text.length();
            along = -1;
        } else if (Screen.isCopy(key) || Screen.isCut(key)) {
            int c = a == b ? from : a, d = a == b ? Math.min(text.length(), from + lines[l].length() + 1) : b; // (nothing marked: the whole line)
            clip.setClipboard(text.substring(c, d));
            if (Screen.isCut(key)) {
                cut(c, d);
            }
        } else if (Screen.isPaste(key)) {
            put(clip.getClipboard().replace("\r\n", "\n").replace('\r', '\n').replace("\t", "  "), false);
        } else if (ctrl && key == GLFW.GLFW_KEY_Z) {
            if (Screen.hasShiftDown()) {
                redo();
            } else {
                undo();
            }
        } else if (ctrl && key == GLFW.GLFW_KEY_Y) {
            redo();
        } else {
            switch (key) {
                case GLFW.GLFW_KEY_LEFT -> to(ctrl ? wordFrom(caret, -1) : a != b && !Screen.hasShiftDown() ? a : caret - 1);
                case GLFW.GLFW_KEY_RIGHT -> to(ctrl ? wordFrom(caret, 1) : a != b && !Screen.hasShiftDown() ? b : caret + 1);
                case GLFW.GLFW_KEY_UP -> vertical(-1);
                case GLFW.GLFW_KEY_DOWN -> vertical(1);
                case GLFW.GLFW_KEY_PAGE_UP -> vertical(-room);
                case GLFW.GLFW_KEY_PAGE_DOWN -> vertical(room);
                case GLFW.GLFW_KEY_HOME -> {
                    int first = from + lines[l].length() - lines[l].stripLeading().length();
                    to(ctrl ? 0 : caret == first ? from : first);
                }
                case GLFW.GLFW_KEY_END -> to(ctrl ? text.length() : from + lines[l].length());
                case GLFW.GLFW_KEY_BACKSPACE -> cut(a == b ? ctrl ? wordFrom(caret, -1) : back(from) : a, b);
                case GLFW.GLFW_KEY_DELETE -> cut(a, a == b ? ctrl ? wordFrom(caret, 1) : Math.min(text.length(), caret + 1) : b);
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                    String so = lines[lineAt(a)];
                    int in = Math.min(so.length() - so.stripLeading().length(), a - start(lineAt(a)));
                    put("\n" + " ".repeat(Math.max(0, in)), false);
                }
                case GLFW.GLFW_KEY_TAB -> shift(a, b, Screen.hasShiftDown());
                default -> {
                    return false;
                }
            }
        }
        return true;
    }

    /** One letter back, or both of the spaces a line is moved in by. */
    private int back(int from) {
        boolean in = caret - from >= 2 && text.substring(from, caret).isBlank() && (caret - from) % 2 == 0;
        return Math.max(0, caret - (in ? 2 : 1));
    }

    /** Moves the marked lines in or out by two spaces, or puts two in. */
    private void shift(int a, int b, boolean out) {
        int first = lineAt(a), last = lineAt(b);
        if (first == last && !out) {
            put("  ", false);
            return;
        }
        remember(false);
        StringBuilder sb = new StringBuilder();
        for (int l = 0; l < lines.length; l++) {
            String s = lines[l];
            if (l >= first && l <= last) {
                s = !out ? s.isEmpty() ? s : "  " + s : s.startsWith("  ") ? s.substring(2) : s.stripLeading();
            }
            sb.append(l == 0 ? "" : "\n").append(s);
        }
        become(sb.toString(), 0, 0);
        mark = start(first);
        caret = start(last) + lines[last].length();
    }

    // ---- on the screen ---------------------------------------------------------------------------

    /** Draws one line's letters. */
    public interface Look {
        void line(int number, String text, int x, int y);
    }

    /** Draws it, {@code w} by {@code h}, with {@code gutter} pixels at the left for what {@code look} puts there. */
    public void draw(PanelScreen s, int x, int y, int w, int h, int gutter, double dt, Look look) {
        Canvas c = s.c;
        width = t -> c.font.width(t);
        room = Math.max(1, h / LINE - 1);
        int l = line();
        String before = lines[l].substring(0, caret - start(l));
        int cx = c.font.width(before), wide = w - gutter - 10;
        if (follow) {
            scroll.show(l * LINE, LINE + 1, h);
            side = Mth.clamp(side, Math.max(0, cx - wide + 6), Math.max(0, cx - 10));
            follow = false;
        }
        textX = x + gutter - side;
        textY = y - scroll.at();
        s.spot("code", x, y, w - 8, h).quiet().wheel(n -> scroll.by(-n * 3 * LINE)).press(() -> {
            caret = at(s.atX, s.atY);
            if (!Screen.hasShiftDown()) {
                mark = caret;
            }
            along = -1;
        }).drag((dx, dy, mx, my) -> {
            caret = at(mx, my);
            follow = true;
            along = -1;
        });
        scroll.bar(s, "codebar", x + w - 7, y, h, lines.length * LINE + LINE, dt);
        textY = y - scroll.at();
        int a = Math.min(caret, mark), b = Math.max(caret, mark), from = 0;
        for (int i = 0; i < lines.length; i++) {
            int ty = textY + i * LINE;
            if (ty > y - LINE && ty < y + h) {
                c.clip(x + gutter - 1, y, w - gutter - 7, h);
                int p = Math.max(a, from), q = Math.min(b, from + lines[i].length());
                if (a != b && p <= q && b > from) {
                    int x0 = c.font.width(lines[i].substring(0, p - from)), x1 = c.font.width(lines[i].substring(0, q - from));
                    c.fill(textX + x0, ty - 1, x1 - x0 + (b > from + lines[i].length() ? 4 : 0), LINE, 0x805C86B8);
                }
                c.unclip();
                c.clip(x, y, w - 8, h);
                look.line(i, lines[i], textX, ty);
                c.unclip();
            }
            from += lines[i].length() + 1;
        }
        if ((int) (c.time * 2.5) % 2 == 0) {
            c.clip(x + gutter - 1, y, w - gutter - 7, h);
            c.fill(textX + cx, textY + l * LINE - 1, 1, LINE, Ink.CREAM);
            c.unclip();
        }
    }

    private int at(double mx, double my) {
        int l = Mth.clamp((int) Math.floor((my - textY + 1) / LINE), 0, lines.length - 1);
        return start(l) + nearest(lines[l], mx - textX);
    }
}
