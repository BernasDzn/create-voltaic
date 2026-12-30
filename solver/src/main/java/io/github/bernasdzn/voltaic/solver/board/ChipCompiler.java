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
package io.github.bernasdzn.voltaic.solver.board;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntBinaryOperator;

/**
 * Turns a {@link ChipProgram} into words of the chip's code. It goes over the program more than once: what a pin is for shows
 * only when all of it has been read, and the first thing the chip does is to set its pins up.
 *
 * <p>The chip works on one number, A, with what is in memory. So of two sides of a sum the harder one is worked out first
 * and put by, unless the other is a plain number or a name.
 */
final class ChipCompiler {
    // the chip's instructions, and its places beside the memory (see tools/computer/vt430.v)
    private static final int LD = 0, ADD = 1, ADC = 2, SUB = 3, AND = 4, OR = 5, XOR = 6, SHR = 7, ST = 8, LP = 9, JMP = 10, CALL = 11,
        JZ = 12, JC = 13, JL = 14, SLEEP = 15;
    private static final int MEM = 0x800, AT_X = MEM | 0x100, IO = MEM | 0x200;
    private static final int IN = IO, OUT = IO | 1, DIR = IO | 2, BEATS = IO | 3, UNTIL = IO | 4, TIME = IO | 5, TONE = IO | 6, VOLTS = IO | 7,
        X = IO | 8;
    /** The largest number an instruction holds. */
    private static final int MOST = 0x7ff;
    /** Beats of its slow clock a second, and in one of the language's sixteenths. */
    private static final int BEATS_A_SECOND = 64, BEATS_A_SIXTEENTH = 4;
    /** Numbers put by for GOSUB: so deep can they go. */
    private static final int RETURNS = 8;
    /** What the ramp takes to a pin at nothing, and to one at the supply, beats of the quick clock. */
    static final int LEVEL_LEAST = 2, LEVEL_MOST = 1000;

    private static final class Stop extends RuntimeException {
        Stop() {
            super(null, null, false, false);
        }
    }

    private static final class Label {
        int at = -1;
    }

    private record Ins(int op, int arg, Label label, int line) {
    }

    private record Token(char kind, String text, double value, int column) {
        boolean is(String s) {
            return text.equals(s);
        }
    }

    /** A sum: a number ('n'), a name in memory ('v'), or an operation or function on others. */
    private record Node(String op, int value, List<Node> of) {
        static Node number(int v) {
            return new Node("n", (short) v, List.of());
        }

        static Node of(String op, Node... of) {
            return new Node(op, 0, List.of(of));
        }

        boolean isNumber() {
            return op.equals("n");
        }

        /** Whether it is one of yes and no. */
        boolean isTruth() {
            return switch (op) {
                case "=", "<>", "<", ">", "<=", ">=", "NOT", "PIN" -> true;
                case "AND", "OR" -> of.get(0).isTruth() && of.get(1).isTruth();
                default -> false;
            };
        }
    }

    /** Something begun that a later line ends. */
    private record Open(String what, int line, int column, Label again, Label out, String name, Node step, Node limit, boolean[] otherwise) {
    }

    /** What the first reading found out. */
    private static final class Facts {
        int outputs, freed, levels;
        List<Integer> clear = List.of();
        final Map<String, Integer> dataAt = new HashMap<>();
        int data;
    }

    private final String source;
    private final List<ChipProgram.Problem> problems = new ArrayList<>();
    private Facts before = new Facts(), facts = new Facts();
    private boolean first;

    private List<Ins> code;
    private Map<String, Integer> memory;
    private Map<String, int[]> rows;
    private Map<String, Integer> constants;
    private Map<String, Label> labels;
    private Map<String, int[]> labelled, wanted;
    private Map<Integer, Label> pool;
    private Map<String, Label> library, stubs;
    private List<Integer> data;
    private Label dataStart;
    private Deque<Open> open;
    private int used, temps, line;
    private boolean broken;

    private List<Token> tokens;
    private int next;

    ChipCompiler(String source) {
        this.source = source;
    }

    ChipProgram compile() {
        String[] text = source.split("\n", -1);
        for (int pass = 0; pass < 3 && problems.isEmpty(); pass++) {
            before = facts;
            facts = new Facts();
            first = pass == 0;
            pass(text);
        }
        List<ChipProgram.Name> names = new ArrayList<>();
        memory.forEach((n, at) -> {
            if (!n.startsWith("%")) {
                names.add(new ChipProgram.Name(n, at, 0));
            }
        });
        rows.forEach((n, r) -> names.add(new ChipProgram.Name(n, r[0], r[1])));
        names.sort(java.util.Comparator.comparingInt(ChipProgram.Name::at));
        int[] words = new int[0], lines = new int[0];
        if (problems.isEmpty()) {
            if (code.size() > ChipProgram.WORDS) {
                problems.add(new ChipProgram.Problem(text.length - 1, 0, "long", List.of("" + code.size(), "" + ChipProgram.WORDS)));
            } else if (!source.isBlank()) {
                words = code.stream().mapToInt(ChipCompiler::word).toArray();
                lines = code.stream().mapToInt(Ins::line).toArray();
            }
        }
        problems.sort(java.util.Comparator.comparingInt(ChipProgram.Problem::line));
        return new ChipProgram(source, words, lines, problems, names, used);
    }

    private static int word(Ins i) {
        int arg = i.label == null ? i.arg : i.arg + i.label.at;
        return i.op < 0 ? arg & 0xffff : i.op << 12 | arg;
    }

    private void pass(String[] text) {
        code = new ArrayList<>();
        memory = new LinkedHashMap<>();
        rows = new LinkedHashMap<>();
        constants = new HashMap<>();
        labels = new HashMap<>();
        labelled = new HashMap<>();
        wanted = new LinkedHashMap<>();
        pool = new LinkedHashMap<>();
        library = new LinkedHashMap<>();
        stubs = new LinkedHashMap<>();
        data = new ArrayList<>();
        dataStart = new Label();
        open = new ArrayDeque<>();
        used = 0;
        line = -1;

        // the pins first, all else after
        emit(LD, 0);
        emit(ST, OUT);
        int outputs = before.outputs & ~before.freed; // (one that is let go at times begins so)
        if (outputs != 0 || before.levels != 0) {
            load(before.levels << 11 | outputs);
            emit(ST, DIR);
            emit(LD, 0);
        }
        for (int at : before.clear) {
            emit(ST, MEM | at);
        }
        broken = false;
        for (line = 0; line < text.length; line++) {
            try {
                tokens = List.of();
                tokens = read(text[line]);
                next = 0;
                temps = 0;
                inLine = 0;
                line();
            } catch (Stop e) {
                // (said already; the lines after it may have something to say for themselves)
                broken |= tokens.isEmpty() || tokens.stream().anyMatch(t -> BLOCKS.contains(t.text));
            }
        }
        line = -1;
        halt();
        for (Open o : broken ? List.<Open>of() : open) {
            problems.add(new ChipProgram.Problem(o.line, o.column, "open_" + o.what.toLowerCase(Locale.ROOT), List.of()));
        }
        wanted.forEach((name, at) -> {
            if (!labelled.containsKey(name)) {
                problems.add(new ChipProgram.Problem(at[0], at[1], "no_label", List.of(name)));
            }
        });
        finish();
        facts.data = data.size();
        facts.clear = memory.entrySet().stream().filter(e -> !e.getKey().startsWith("%") || KEPT.contains(e.getKey()))
            .map(Map.Entry::getValue).toList();
        List<Integer> clear = new ArrayList<>(facts.clear);
        rows.values().forEach(r -> {
            for (int i = 0; i < r[1]; i++) {
                clear.add(r[0] + i);
            }
        });
        facts.clear = clear;
        if (used > ChipProgram.MEMORY) {
            problems.add(new ChipProgram.Problem(Math.max(0, text.length - 1), 0, "memory", List.of("" + used, "" + ChipProgram.MEMORY)));
        }
    }

    /** What begins or ends something: with a line of these not understood, what belongs to what can't be told. */
    private static final List<String> BLOCKS = List.of("IF", "ELSE", "END", "FOR", "NEXT", "DO", "LOOP");

    /** Of the names it makes up for itself, those that have to be nothing at the start. */
    private static final List<String> KEPT = List.of("%depth", "%data");

    // ---- reading a line ----------------------------------------------------------------------------

    private RuntimeException stop(int column, String key, String... args) {
        problems.add(new ChipProgram.Problem(line, column, key, List.of(args)));
        return new Stop();
    }

    /** Numbers ('0'), names ('a'), signs ('+'), and the line's end ('.'). */
    private List<Token> read(String s) {
        List<Token> out = new ArrayList<>();
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            int from = i;
            if (c == ' ') {
                i++;
            } else if (c == '\'') {
                break;
            } else if (Character.isDigit(c) || c == '.' && i + 1 < s.length() && Character.isDigit(s.charAt(i + 1))) {
                while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) {
                    i++;
                }
                double v;
                try {
                    v = Double.parseDouble(s.substring(from, i));
                } catch (NumberFormatException e) {
                    throw stop(from, "what", s.substring(from, i));
                }
                if (v > 65535) {
                    throw stop(from, "number");
                }
                out.add(new Token('0', s.substring(from, i), v, from));
            } else if ((c == '$' || c == '%') && i + 1 < s.length() && Character.digit(s.charAt(i + 1), c == '$' ? 16 : 2) >= 0) {
                int base = c == '$' ? 16 : 2;
                long v = 0;
                for (i++; i < s.length() && Character.digit(s.charAt(i), base) >= 0; i++) {
                    v = Math.min(1 << 20, v * base + Character.digit(s.charAt(i), base));
                }
                if (v > 65535) {
                    throw stop(from, "number");
                }
                out.add(new Token('0', s.substring(from, i), v, from));
            } else if (letter(c)) {
                while (i < s.length() && (letter(s.charAt(i)) || Character.isDigit(s.charAt(i)))) {
                    i++;
                }
                String name = s.substring(from, i).toUpperCase(Locale.ROOT);
                if (name.equals("REM")) {
                    break;
                }
                out.add(new Token('a', name, 0, from));
            } else {
                String two = s.substring(i, Math.min(s.length(), i + 2));
                String sign = List.of("<=", ">=", "<>").contains(two) ? two : "" + c;
                if (!"+-*/=<>(),:".contains("" + c)) {
                    throw stop(from, "what", sign);
                }
                i += sign.length();
                out.add(new Token('+', sign, 0, from));
            }
        }
        out.add(new Token('.', "", 0, s.length()));
        return out;
    }

    private static boolean letter(char c) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c == '_';
    }

    private Token peek() {
        return tokens.get(next);
    }

    private boolean sees(String s) {
        return peek().kind != '0' && peek().is(s);
    }

    private boolean take(String s) {
        if (sees(s) && peek().kind != '.') {
            next++;
            return true;
        }
        return false;
    }

    private void want(String s) {
        if (!take(s)) {
            throw stop(peek().column, "want", s);
        }
    }

    private boolean ended() {
        return peek().kind == '.' || sees(":") || sees("ELSE");
    }

    private void line() {
        if (peek().kind == '0' && peek().value == Math.rint(peek().value)) {
            label(tokens.get(next++));
            take(":");
        } else if (peek().kind == 'a' && !ChipProgram.isWord(peek().text) && tokens.get(next + 1).is(":")) {
            label(tokens.get(next));
            next += 2;
        }
        statements();
        if (peek().kind != '.') {
            throw stop(peek().column, "what", peek().text);
        }
    }

    private void label(Token t) {
        int[] there = labelled.putIfAbsent(t.text, new int[] {line, t.column});
        if (there != null) {
            throw stop(t.column, "twice", t.text);
        }
        here(labels.computeIfAbsent(t.text, k -> new Label()));
        facts.dataAt.put(t.text, data.size());
    }

    private void statements() {
        while (true) {
            while (take(":")) {
                // (nothing between two of them)
            }
            if (peek().kind == '.' || sees("ELSE") && !openIf()) {
                return;
            }
            statement();
            if (!ended()) {
                throw stop(peek().column, "what", peek().text);
            }
            if (sees("ELSE")) {
                return;
            }
        }
    }

    /** Whether an ELSE here belongs to an IF of lines before. */
    private boolean openIf() {
        return next == 0 || tokens.get(next - 1).is(":") && inLine == 0;
    }

    /** IFs begun in this line that are to end with it. */
    private int inLine;

    // ---- the statements ------------------------------------------------------------------------------

    private void statement() {
        Token t = tokens.get(next++);
        if (t.kind != 'a') {
            throw stop(t.column, "what", t.text);
        }
        switch (t.text) {
            case "LET" -> {
                Token name = tokens.get(next++);
                if (name.kind != 'a') {
                    throw stop(name.column, "want_name");
                }
                assign(name);
            }
            case "CONST" -> {
                do {
                    Token name = newName();
                    want("=");
                    constants.put(name.text, number());
                } while (take(","));
            }
            case "DIM" -> {
                do {
                    Token name = newName();
                    want("(");
                    int column = peek().column, last = number();
                    want(")");
                    if (last < 0 || last >= ChipProgram.MEMORY) {
                        throw stop(column, "range", "0", "" + (ChipProgram.MEMORY - 1));
                    }
                    rows.put(name.text, new int[] {used, last + 1});
                    used += last + 1;
                } while (take(","));
            }
            case "IF" -> condition(t);
            case "ELSE" -> otherwise(t);
            case "END" -> {
                if (take("IF")) {
                    Open o = close("IF", t);
                    if (!o.otherwise[0]) {
                        here(o.again);
                    }
                    here(o.out);
                } else {
                    halt();
                }
            }
            case "GOTO" -> jump(JMP, target());
            case "GOSUB" -> gosub(target());
            case "RETURN" -> jump(JMP, library("return"));
            case "ON" -> on();
            case "FOR" -> begin(t);
            case "NEXT" -> next(t);
            case "DO" -> {
                Label again = new Label(), out = new Label();
                here(again);
                open.push(new Open("DO", line, t.column, again, out, null, null, null, null));
                whileOrUntil(out, false);
            }
            case "LOOP" -> {
                Open o = close("DO", t);
                if (!whileOrUntil(o.again, true)) {
                    jump(JMP, o.again);
                }
                here(o.out);
            }
            case "EXIT" -> {
                Open o = open.stream().filter(p -> !p.what.equals("IF")).findFirst().orElse(null);
                if (o == null) {
                    throw stop(t.column, "exit");
                }
                jump(JMP, o.out);
            }
            case "WAIT" -> pause();
            case "HIGH", "LOW", "FLIP" -> {
                do {
                    int column = peek().column;
                    set(t.text, expression(), column);
                } while (take(","));
            }
            case "FREE" -> {
                int column = peek().column;
                do {
                    int m = mask(number(), column, ChipProgram.PINS);
                    facts.freed |= m;
                    emit(LD, DIR);
                    emit(AND, MOST & ~m);
                    if (before.levels != 0) { // (which are above what an instruction holds)
                        emitLevels();
                    }
                    emit(ST, DIR);
                } while (take(","));
            }
            case "PIN" -> {
                want("(");
                int column = peek().column;
                Node pin = expression();
                want(")");
                want("=");
                Node to = expression();
                if (to.isNumber()) {
                    set(to.value != 0 ? "HIGH" : "LOW", pin, column);
                } else {
                    Label low = new Label(), end = new Label();
                    jumpIf(to, low, false);
                    set("HIGH", pin, column);
                    jump(JMP, end);
                    here(low);
                    set("LOW", pin, column);
                    here(end);
                }
            }
            case "PINS" -> {
                int[] r = pins();
                want("=");
                Node to = expression();
                int m = (1 << r[1]) - 1 << r[0] - 1;
                facts.outputs |= m;
                value(to);
                String put = temp();
                for (int i = 1; i < r[0]; i++) {
                    emit(ST, at(put));
                    emit(ADD, at(put));
                }
                emit(AND, m);
                emit(ST, at(put));
                emit(LD, OUT);
                emit(AND, MOST & ~m);
                emit(OR, at(put));
                emit(ST, OUT);
                temps--;
                drive(m);
            }
            case "SOUND" -> sound();
            case "DATA" -> {
                do {
                    data.add(number());
                } while (take(","));
            }
            case "READ" -> {
                do {
                    Token name = tokens.get(next++);
                    if (name.kind != 'a') {
                        throw stop(name.column, "want_name");
                    }
                    if (before.data == 0 && !first) {
                        throw stop(name.column, "no_data");
                    }
                    store(name, () -> call("read"));
                } while (take(","));
            }
            case "RESTORE" -> {
                int from = 0;
                if (!ended()) {
                    Token to = tokens.get(next);
                    target();
                    from = before.dataAt.getOrDefault(to.text, 0);
                }
                emit(LD, before.data == 0 ? 0 : from % before.data);
                emit(ST, at("%data"));
            }
            default -> {
                if (ChipProgram.isWord(t.text)) {
                    throw stop(t.column, "misplaced", t.text);
                }
                assign(t);
            }
        }
    }

    private Token newName() {
        Token t = tokens.get(next++);
        if (t.kind != 'a') {
            throw stop(t.column, "want_name");
        }
        if (ChipProgram.isWord(t.text)) {
            throw stop(t.column, "word", t.text);
        }
        if (constants.containsKey(t.text) || rows.containsKey(t.text) || memory.containsKey(t.text)) {
            throw stop(t.column, "twice", t.text);
        }
        return t;
    }

    private void assign(Token name) {
        if (!sees("=") && !sees("(")) {
            throw stop(name.column, "what", name.text);
        }
        store(name, null);
    }

    /** Puts what {@code from} leaves in A, or what is written after "=", where the name (and what is in brackets after it) says. */
    private void store(Token name, Runnable from) {
        if (ChipProgram.isWord(name.text)) {
            throw stop(name.column, "word", name.text);
        }
        if (constants.containsKey(name.text)) {
            throw stop(name.column, "constant", name.text);
        }
        int[] row = rows.get(name.text);
        if (!take("(")) {
            if (row != null) {
                throw stop(name.column, "want", "(");
            }
            if (from == null) {
                want("=");
                value(expression());
            } else {
                from.run();
            }
            emit(ST, at(name.text));
            return;
        }
        if (row == null) {
            throw stop(name.column, "no_row", name.text);
        }
        int column = peek().column;
        Node which = expression();
        want(")");
        if (from == null) {
            want("=");
            value(expression());
        } else {
            from.run();
        }
        if (which.isNumber()) {
            emit(ST, MEM | inRow(row, which.value, column));
            return;
        }
        String put = temp();
        emit(ST, at(put));
        Label no = new Label();
        toRow(row, which, no);
        emit(LD, at(put));
        emit(ST, AT_X);
        here(no);
        temps--;
    }

    private int inRow(int[] row, int i, int column) {
        if (i < 0 || i >= row[1]) {
            throw stop(column, "range", "0", "" + (row[1] - 1));
        }
        return row[0] + i;
    }

    /** Has X point at the {@code which}th of a row, or goes to {@code no} if there is none. */
    private void toRow(int[] row, Node which, Label no) {
        value(which);
        emit(SUB, row[1]);
        jump(JC, no); // (without signs, one below nothing is far too many)
        emit(ADD, row[0] + row[1]);
        emit(ST, X);
    }

    private void condition(Token t) {
        Node c = expression();
        Label no = new Label(), end = new Label();
        jumpIf(c, no, false);
        if (sees("GOTO")) {
            // (as good as THEN)
        } else {
            want("THEN");
        }
        if (peek().kind == '.') {
            open.push(new Open("IF", line, t.column, no, end, null, null, null, new boolean[1]));
            return;
        }
        inLine++;
        branch();
        if (take("ELSE")) {
            jump(JMP, end);
            here(no);
            branch();
            here(end);
        } else {
            here(no);
        }
        inLine--;
    }

    /** What comes after THEN or ELSE, to the end of the line. */
    private void branch() {
        if (peek().kind == '0') {
            jump(JMP, target());
            if (sees(":")) {
                statements();
            }
            return;
        }
        statements();
    }

    private void otherwise(Token t) {
        Open o = open.peek();
        if (o == null || !o.what.equals("IF") || o.otherwise[0]) {
            if (broken) {
                throw new Stop();
            }
            throw stop(t.column, "misplaced", "ELSE");
        }
        jump(JMP, o.out);
        here(o.again);
        if (take("IF")) {
            Label no = new Label();
            jumpIf(expression(), no, false);
            want("THEN");
            if (peek().kind != '.') {
                throw stop(peek().column, "new_line");
            }
            open.pop();
            open.push(new Open("IF", o.line, o.column, no, o.out, null, null, null, new boolean[1]));
        } else {
            o.otherwise[0] = true;
            if (peek().kind != '.') {
                statements();
            }
        }
    }

    private Open close(String what, Token t) {
        Open o = open.peek();
        if (o == null || !o.what.equals(what)) {
            if (broken) {
                throw new Stop();
            }
            throw stop(t.column, "misplaced", what.equals("IF") ? "END IF" : t.text);
        }
        return open.pop();
    }

    private Label target() {
        Token t = tokens.get(next++);
        if (t.kind == '.' || t.kind == '+') {
            throw stop(t.column, "want_label");
        }
        wanted.putIfAbsent(t.text, new int[] {line, t.column});
        return labels.computeIfAbsent(t.text, k -> new Label());
    }

    /** Its way there puts by where to come back to: a few words for each place that is gone to so. */
    private void gosub(Label to) {
        String name = labels.entrySet().stream().filter(e -> e.getValue() == to).findFirst().orElseThrow().getKey();
        jump(CALL, stubs.computeIfAbsent(name, k -> new Label()));
    }

    private void on() {
        Node which = expression();
        boolean sub = take("GOSUB");
        if (!sub) {
            want("GOTO");
        }
        value(which);
        Label end = new Label();
        String left = temp();
        do {
            Label to = target();
            emit(SUB, 1);
            if (sub) {
                Label no = new Label();
                emit(ST, at(left));
                jump(JZ, no, true);
                gosub(to);
                jump(JMP, end);
                here(no);
                emit(LD, at(left));
            } else {
                jump(JZ, to);
            }
        } while (take(","));
        temps--;
        here(end);
    }

    private void begin(Token t) {
        Token name = tokens.get(next++);
        if (name.kind != 'a' || ChipProgram.isWord(name.text) || constants.containsKey(name.text) || rows.containsKey(name.text)) {
            throw stop(name.column, "want_name");
        }
        want("=");
        value(expression());
        emit(ST, at(name.text));
        want("TO");
        Node limit = kept(expression(), "%to" + open.size()), step = Node.number(1);
        if (take("STEP")) {
            step = kept(expression(), "%step" + open.size());
        }
        Label again = new Label();
        here(again);
        open.push(new Open("FOR", line, t.column, again, new Label(), name.text, step, limit, null));
    }

    /** Something that has to stay as it is now: worked out and put by, unless it is a number. */
    private Node kept(Node n, String as) {
        if (n.isNumber()) {
            return n;
        }
        value(n);
        emit(ST, at(as));
        return new Node("v", memory.get(as), List.of());
    }

    private void next(Token t) {
        Open o = close("FOR", t);
        if (peek().kind == 'a' && !ended()) {
            if (!peek().is(o.name)) {
                throw stop(peek().column, "want", o.name);
            }
            next++;
        }
        Node name = new Node("v", at(o.name) & 127, List.of());
        value(Node.of("+", name, o.step));
        emit(ST, at(o.name));
        if (o.step.isNumber()) {
            jumpIf(fold(o.step.value < 0 ? ">=" : "<=", name, o.limit), o.again, true);
        } else {
            Label down = new Label();
            jumpIf(Node.of("<", o.step, Node.number(0)), down, true);
            jumpIf(fold("<=", name, o.limit), o.again, true);
            jump(JMP, o.out);
            here(down);
            jumpIf(fold(">=", name, o.limit), o.again, true);
        }
        here(o.out);
    }

    /** WHILE or UNTIL and what comes after it: goes to {@code to} if it says to go on ({@code again}), or else if it says not to. */
    private boolean whileOrUntil(Label to, boolean again) {
        boolean until = sees("UNTIL");
        if (!take("WHILE") && !take("UNTIL")) {
            return false;
        }
        jumpIf(expression(), to, again != until);
        return true;
    }

    private static final List<String> SECONDS = List.of("S", "SEC", "SECOND", "SECONDS");

    private void pause() {
        if (take("UNTIL")) {
            Label look = new Label(), go = new Label();
            Node c = expression();
            here(look);
            jumpIf(c, go, true);
            emit(SLEEP, 0);
            jump(JMP, look);
            here(go);
            return;
        }
        Token t = peek(), unit = tokens.get(Math.min(next + 1, tokens.size() - 1));
        if (t.kind == '0' && SECONDS.contains(unit.text)) {
            next += 2;
            waitFor(t.value * BEATS_A_SECOND);
            return;
        }
        Node n = expression();
        if (SECONDS.contains(peek().text)) {
            next++;
            n = fold("*", n, Node.number(BEATS_A_SECOND / BEATS_A_SIXTEENTH));
        }
        if (n.isNumber()) {
            waitFor(n.value * (double) BEATS_A_SIXTEENTH);
        } else {
            value(n);
            call("wait");
        }
    }

    private void waitFor(double beats) {
        long b = Math.round(beats);
        if (b > MOST) {
            load((int) Math.min(Short.MAX_VALUE, b / BEATS_A_SIXTEENTH));
            call("wait");
        } else if (b > 0) {
            emit(LD, BEATS);
            emit(ADD, (int) b);
            emit(ST, UNTIL);
            emit(SLEEP, MEM);
        }
    }

    private void sound() {
        Node f = expression();
        if (f.isNumber()) {
            emit(LD, tone(f.value));
            emit(ST, TONE);
        } else {
            value(f);
            call("tone");
        }
        if (take(",")) {
            pause();
            emit(LD, 0);
            emit(ST, TONE);
        }
    }

    /** Beats of the quick clock in a round of {@code hertz}. */
    private static int tone(int hertz) {
        return hertz <= 0 ? 0 : (int) Math.max(2, Math.min(1023, Math.round(BigDies.QUICK_HERTZ / hertz)));
    }

    // ---- pins ------------------------------------------------------------------------------------------

    private int mask(int pin, int column, int most) {
        if (pin < 1 || pin > most) {
            throw stop(column, "range", "1", "" + most);
        }
        return 1 << pin - 1;
    }

    private void set(String how, Node pin, int column) {
        if (pin.isNumber()) {
            int m = mask(pin.value, column, ChipProgram.PINS);
            facts.outputs |= m;
            emit(LD, OUT);
            switch (how) {
                case "HIGH" -> emit(OR, m);
                case "LOW" -> emit(AND, MOST & ~m);
                default -> emit(XOR, m);
            }
            emit(ST, OUT);
            drive(m);
            return;
        }
        // (which pin it is shows only as it goes)
        String m = temp();
        bit(pin);
        emit(ST, at(m));
        if (how.equals("LOW")) { // (up, and over again)
            emit(OR, OUT);
            emit(XOR, at(m));
        } else {
            emit(LD, OUT);
            emit(how.equals("HIGH") ? OR : XOR, at(m));
        }
        emit(ST, OUT);
        emit(LD, DIR);
        emit(OR, at(m));
        emit(ST, DIR);
        temps--;
    }

    /** Makes outputs of pins, if they may have been let go: else they are from the start. */
    private void drive(int m) {
        if ((before.freed & m) != 0) {
            emit(LD, DIR);
            emit(OR, m);
            emit(ST, DIR);
        }
    }

    private void emitLevels() {
        String t = temp();
        emit(ST, at(t));
        load(before.levels << 11);
        emit(OR, at(t));
        temps--;
    }

    /** The bit of a pin whose number is worked out: none for a pin there isn't. */
    private void bit(Node pin) {
        value(pin);
        call("bit");
    }

    /** (4 TO 7) after PINS: its first pin, and how many. */
    private int[] pins() {
        want("(");
        int column = peek().column, from = number(), to = from;
        mask(from, column, ChipProgram.PINS);
        if (take("TO")) {
            column = peek().column;
            to = number();
            mask(to, column, ChipProgram.PINS);
            if (to < from) {
                throw stop(column, "range", "" + from, "" + ChipProgram.PINS);
            }
        }
        want(")");
        return new int[] {from, to - from + 1};
    }

    // ---- sums ----------------------------------------------------------------------------------------------

    /** A sum that comes to a number here and now. */
    private int number() {
        int column = peek().column;
        Node n = expression();
        if (!n.isNumber()) {
            throw stop(column, "want_number");
        }
        return n.value;
    }

    private Node expression() {
        Node a = conjunction();
        while (sees("OR") || sees("XOR")) {
            String op = tokens.get(next++).text;
            a = fold(op, a, conjunction());
        }
        return a;
    }

    private Node conjunction() {
        Node a = comparison();
        while (take("AND")) {
            a = fold("AND", a, comparison());
        }
        return a;
    }

    private Node comparison() {
        if (take("NOT")) {
            Node a = comparison();
            return a.isNumber() ? Node.number(a.value == 0 ? -1 : 0) : Node.of("NOT", a);
        }
        Node a = sum();
        while (peek().kind == '+' && List.of("=", "<>", "<", ">", "<=", ">=").contains(peek().text)) {
            String op = tokens.get(next++).text;
            a = fold(op, a, sum());
        }
        return a;
    }

    private Node sum() {
        Node a = product();
        while (sees("+") || sees("-")) {
            String op = tokens.get(next++).text;
            a = fold(op, a, product());
        }
        return a;
    }

    private Node product() {
        Node a = factor();
        while (sees("*") || sees("/") || sees("MOD")) {
            String op = tokens.get(next++).text;
            a = fold(op, a, factor());
        }
        return a;
    }

    private static final Map<String, IntBinaryOperator> SUMS = Map.ofEntries(
        Map.entry("+", (a, b) -> a + b), Map.entry("-", (a, b) -> a - b), Map.entry("*", (a, b) -> a * b),
        Map.entry("AND", (a, b) -> a & b), Map.entry("OR", (a, b) -> a | b), Map.entry("XOR", (a, b) -> a ^ b),
        Map.entry("=", (a, b) -> a == b ? -1 : 0), Map.entry("<>", (a, b) -> a != b ? -1 : 0),
        Map.entry("<", (a, b) -> a < b ? -1 : 0), Map.entry(">", (a, b) -> a > b ? -1 : 0),
        Map.entry("<=", (a, b) -> a <= b ? -1 : 0), Map.entry(">=", (a, b) -> a >= b ? -1 : 0));

    private static Node fold(String op, Node a, Node b) {
        if (a.isNumber() && b.isNumber()) {
            if (SUMS.containsKey(op)) {
                return Node.number(SUMS.get(op).applyAsInt(a.value, b.value));
            }
            if (b.value != 0) {
                return Node.number(op.equals("/") ? a.value / b.value : Math.floorMod(a.value, Math.abs(b.value)));
            }
        }
        return Node.of(op, a, b);
    }

    private Node factor() {
        Token t = tokens.get(next++);
        if (t.kind == '0') {
            if (t.value != Math.rint(t.value)) {
                throw stop(t.column, "whole");
            }
            return Node.number((int) t.value);
        }
        if (t.is("-") && t.kind == '+') {
            Node a = factor();
            return a.isNumber() ? Node.number(-a.value) : Node.of("-", Node.number(0), a);
        }
        if (t.is("(")) {
            Node a = expression();
            want(")");
            return a;
        }
        if (t.kind != 'a') {
            throw stop(t.column, "want_number_here");
        }
        switch (t.text) {
            case "TIME" -> {
                return Node.of("TIME");
            }
            case "PIN" -> {
                want("(");
                int column = peek().column;
                Node pin = expression();
                want(")");
                if (pin.isNumber()) {
                    mask(pin.value, column, ChipProgram.PINS);
                }
                return Node.of("PIN", pin);
            }
            case "PINS" -> {
                int[] r = pins();
                return new Node("PINS", r[0] << 8 | r[1], List.of());
            }
            case "LEVEL" -> {
                want("(");
                int column = peek().column, pin = number();
                want(")");
                facts.levels |= mask(pin, column, ChipProgram.VOLT_PINS);
                return new Node("LEVEL", pin, List.of());
            }
            case "PICK" -> {
                want("(");
                List<Node> of = new ArrayList<>(List.of(expression()));
                while (take(",")) {
                    of.add(Node.number(number()));
                }
                want(")");
                if (of.size() < 2) {
                    throw stop(t.column, "want", ",");
                }
                return new Node("PICK", 0, of);
            }
            case "ABS", "SGN", "RND" -> {
                want("(");
                Node a = expression();
                want(")");
                return Node.of(t.text, a);
            }
            case "MIN", "MAX" -> {
                want("(");
                Node a = expression();
                want(",");
                Node b = expression();
                want(")");
                return Node.of(t.text, a, b);
            }
            default -> {
                if (ChipProgram.isWord(t.text)) {
                    throw stop(t.column, "misplaced", t.text);
                }
                if (constants.containsKey(t.text)) {
                    return Node.number(constants.get(t.text));
                }
                int[] row = rows.get(t.text);
                if (row != null) {
                    want("(");
                    int column = peek().column;
                    Node which = expression();
                    want(")");
                    return which.isNumber() ? new Node("v", inRow(row, which.value, column), List.of())
                        : new Node("ROW", row[0] << 8 | row[1], List.of(which));
                }
                if (sees("(")) {
                    throw stop(t.column, "no_row", t.text);
                }
                return new Node("v", at(t.text) & 127, List.of());
            }
        }
    }

    // ---- what comes of them ------------------------------------------------------------------------------------

    /** What an instruction can name by itself: a small number, or a place in memory. Else -1. */
    private static int plain(Node n) {
        return n.isNumber() ? n.value >= 0 && n.value <= MOST ? n.value : -1 : n.op.equals("v") ? MEM | n.value : -1;
    }

    /** Works {@code n} out into A. */
    private void value(Node n) {
        switch (n.op) {
            case "n" -> load(n.value);
            case "v" -> emit(LD, MEM | n.value);
            case "TIME" -> emit(LD, TIME);
            case "+", "AND", "OR", "XOR" -> {
                Node a = n.of.get(0), b = n.of.get(1);
                if (n.op.equals("+") && b.isNumber() && b.value < 0 && b.value >= -MOST) {
                    value(a);
                    emit(SUB, -b.value);
                    return;
                }
                boolean over = plain(b) < 0 && plain(a) >= 0;
                with(switch (n.op) {
                    case "+" -> ADD;
                    case "AND" -> AND;
                    case "OR" -> OR;
                    default -> XOR;
                }, over ? b : a, over ? a : b);
            }
            case "-" -> {
                Node b = n.of.get(1);
                if (b.isNumber() && b.value < 0 && b.value >= -MOST) {
                    value(n.of.get(0));
                    emit(ADD, -b.value);
                } else {
                    with(SUB, n.of.get(0), b);
                }
            }
            case "*" -> {
                Node a = n.of.get(0), b = n.of.get(1);
                if (a.isNumber() || plain(a) >= 0 && !b.isNumber()) {
                    Node c = a;
                    a = b;
                    b = c;
                }
                if (b.isNumber() && b.value > 0 && Integer.bitCount(b.value) == 1) {
                    value(a);
                    twice(Integer.numberOfTrailingZeros(b.value));
                } else {
                    both(a, b, "mul");
                }
            }
            case "/", "MOD" -> both(n.of.get(0), n.of.get(1), n.op.equals("/") ? "div" : "mod");
            case "PIN" -> {
                Node pin = n.of.get(0);
                if (pin.isNumber() && pin.value == 1) {
                    emit(LD, IN);
                    emit(AND, 1);
                } else {
                    truth(n, 1);
                }
            }
            case "PINS" -> {
                int from = n.value >> 8, count = n.value & 255;
                emit(LD, IN);
                emit(AND, (1 << count) - 1 << from - 1);
                for (int i = 1; i < from; i++) {
                    emit(SHR, 0);
                }
            }
            case "LEVEL" -> {
                emit(LD, 16 | 1 << n.value - 1);
                call("level");
            }
            case "ROW" -> {
                Label no = new Label(), end = new Label();
                toRow(new int[] {n.value >> 8, n.value & 255}, n.of.get(0), no);
                emit(LD, AT_X);
                jump(JMP, end);
                here(no);
                emit(LD, 0);
                here(end);
            }
            case "PICK" -> {
                Label table = new Label(), no = new Label(), end = new Label();
                int size = n.of.size() - 1;
                value(n.of.get(0));
                emit(SUB, size);
                jump(JC, no);
                code.add(new Ins(ADD, size, table, line));
                emit(LP, 0);
                jump(JMP, end);
                here(table);
                for (Node v : n.of.subList(1, size + 1)) {
                    word(v.value);
                }
                here(no);
                emit(LD, 0);
                here(end);
            }
            case "ABS" -> {
                Label up = new Label();
                value(n.of.get(0));
                emit(SUB, 0);
                jump(JL, up, true);
                negate();
                here(up);
            }
            case "SGN" -> {
                Label end = new Label(), up = new Label();
                value(n.of.get(0));
                emit(SUB, 0);
                jump(JZ, end);
                jump(JL, up, true);
                minusOne();
                jump(JMP, end);
                here(up);
                emit(LD, 1);
                here(end);
            }
            case "RND" -> {
                value(n.of.get(0));
                call("rnd");
            }
            case "MIN", "MAX" -> {
                Label end = new Label();
                String a = temp(), b = temp();
                value(n.of.get(1));
                emit(ST, at(b));
                value(n.of.get(0));
                emit(ST, at(a));
                emit(SUB, at(b));
                emit(LD, at(a)); // (which leaves L as it was)
                jump(JL, end, n.op.equals("MAX"));
                emit(LD, at(b));
                here(end);
                temps -= 2;
            }
            default -> truth(n, -1);
        }
    }

    /** A = a, op, b. */
    private void with(int op, Node a, Node b) {
        int p = plain(b);
        if (p >= 0) {
            value(a);
            emit(op, p);
            return;
        }
        String put = temp();
        value(b);
        emit(ST, at(put));
        value(a);
        emit(op, at(put));
        temps--;
    }

    private void both(Node a, Node b, String how) {
        // (working out the one may need the same help as the two of them together)
        int p = plain(b);
        String put = temp();
        if (p < 0) {
            value(b);
            emit(ST, at(put));
            p = at(put);
        }
        value(a);
        emit(ST, at("%a"));
        emit(LD, p);
        emit(ST, at("%b"));
        temps--;
        jump(CALL, library(how));
    }

    private void twice(int times) {
        String put = temp();
        for (int i = 0; i < times; i++) {
            emit(ST, at(put));
            emit(ADD, at(put));
        }
        temps--;
    }

    private void negate() {
        String put = temp();
        emit(ST, at(put));
        emit(LD, 0);
        emit(SUB, at(put));
        temps--;
    }

    private void minusOne() {
        emit(LD, 0);
        emit(SUB, 1);
    }

    /** A = {@code yes} if {@code n} is so, else 0. */
    private void truth(Node n, int yes) {
        Label no = new Label(), end = new Label();
        jumpIf(n, no, false);
        if (yes < 0) {
            minusOne();
        } else {
            emit(LD, yes);
        }
        jump(JMP, end);
        here(no);
        emit(LD, 0);
        here(end);
    }

    /** Goes to {@code to} if {@code n} is so, or with {@code yes} false if it isn't. */
    private void jumpIf(Node n, Label to, boolean yes) {
        switch (n.op) {
            case "n" -> {
                if (n.value != 0 == yes) {
                    jump(JMP, to);
                }
            }
            case "NOT" -> jumpIf(n.of.get(0), to, !yes);
            case "AND", "OR" -> {
                Node a = n.of.get(0), b = n.of.get(1);
                if (!n.isTruth()) {
                    value(n);
                    jump(JZ, to, yes);
                } else if (n.op.equals("OR") == yes) { // (either will do)
                    jumpIf(a, to, yes);
                    jumpIf(b, to, yes);
                } else {
                    Label not = new Label();
                    jumpIf(a, not, !yes);
                    jumpIf(b, to, yes);
                    here(not);
                }
            }
            case "PIN" -> {
                Node pin = n.of.get(0);
                if (pin.isNumber()) {
                    emit(LD, IN);
                    emit(AND, 1 << pin.value - 1);
                } else {
                    bit(pin);
                    String m = temp();
                    emit(ST, at(m));
                    emit(LD, IN);
                    emit(AND, at(m));
                    temps--;
                }
                jump(JZ, to, yes);
            }
            case "=", "<>" -> {
                Node a = n.of.get(0), b = n.of.get(1);
                if (a.isNumber()) {
                    Node c = a;
                    a = b;
                    b = c;
                }
                if (b.isNumber() && b.value == 0) {
                    value(a);
                } else {
                    value(Node.of("XOR", a, b));
                }
                jump(JZ, to, n.op.equals("=") != yes);
            }
            case "<", ">=" -> less(n.of.get(0), n.of.get(1), to, n.op.equals("<") == yes);
            case ">", "<=" -> {
                Node a = n.of.get(0), b = n.of.get(1);
                boolean so = n.op.equals(">") == yes;
                if (b.isNumber() && b.value < Short.MAX_VALUE) {
                    less(a, Node.number(b.value + 1), to, !so); // more than 5 is no less than 6
                } else {
                    less(b, a, to, so);
                }
            }
            default -> {
                value(n);
                jump(JZ, to, yes);
            }
        }
    }

    private void less(Node a, Node b, Label to, boolean yes) {
        with(SUB, a, b);
        jump(JL, to, !yes);
    }

    // ---- the code ---------------------------------------------------------------------------------------------------

    private void emit(int op, int arg) {
        code.add(new Ins(op, arg, null, line));
    }

    private void word(int value) {
        code.add(new Ins(-1, value & 0xffff, null, line));
    }

    private void here(Label l) {
        l.at = code.size();
    }

    private void jump(int op, Label to) {
        code.add(new Ins(op, 0, to, line));
    }

    /** One that goes there if it is so, or with {@code not} if it isn't. */
    private void jump(int op, Label to, boolean not) {
        code.add(new Ins(op, not ? MEM : 0, to, line));
    }

    /** Calls for one of the pieces of {@link #write}. (The call itself puts in A where to come back to, so what is there is put by.) */
    private void call(String name) {
        if (!name.equals("read") && !name.equals("udiv") && !name.equals("gosub")) {
            emit(ST, at("%a"));
        }
        jump(CALL, library(name));
    }

    private Label library(String name) {
        return library.computeIfAbsent(name, k -> new Label());
    }

    /** Where in memory a name is, as an instruction says it. */
    private int at(String name) {
        return MEM | memory.computeIfAbsent(name, k -> used++) & 127;
    }

    private String temp() {
        return "%" + temps++;
    }

    /** A number, however large, into A. */
    private void load(int v) {
        v = (short) v;
        if (v >= 0 && v <= MOST) {
            emit(LD, v);
        } else if (v < 0 && v >= -MOST) {
            emit(LD, 0);
            emit(SUB, -v);
        } else {
            jump(LD, pool.computeIfAbsent(v, k -> new Label()));
            emit(LP, 0);
        }
    }

    /** It is over: it sleeps for as long as it can, and then again. Its pins stay as they are. */
    private void halt() {
        int here = code.size();
        emit(LD, BEATS);
        emit(SUB, 1);
        emit(ST, UNTIL);
        emit(SLEEP, MEM);
        emit(JMP, here);
    }

    /** Behind the program: what it called for. */
    private void finish() {
        stubs.forEach((name, stub) -> {
            here(stub);
            emit(ST, at("%back"));
            call("gosub");
            jump(JMP, labels.get(name));
        });
        for (int done = 0; done < library.size(); done++) {
            String name = new ArrayList<>(library.keySet()).get(done);
            here(library.get(name));
            write(name);
        }
        here(dataStart);
        data.forEach(this::word);
        pool.forEach((v, l) -> {
            here(l);
            word(v);
        });
    }

    /** One of the pieces that programs share. Each finds its number in %a (a second one in %b) and leaves its answer there. */
    private void write(String name) {
        int ret = at("%" + name), a = at("%a"), b = at("%b"), r = at("%r");
        Label again = new Label(), end = new Label(), skip = new Label();
        switch (name) {
            case "gosub" -> {
                int rows = depthRow();
                emit(ST, ret);
                emit(LD, at("%depth"));
                emit(ADD, rows);
                emit(ST, X);
                emit(LD, at("%back"));
                emit(ST, AT_X);
                emit(LD, at("%depth"));
                emit(ADD, 1);
                emit(AND, RETURNS - 1);
                emit(ST, at("%depth"));
                emit(JMP, ret);
            }
            case "return" -> {
                int rows = depthRow();
                emit(LD, at("%depth"));
                emit(SUB, 1);
                emit(AND, RETURNS - 1);
                emit(ST, at("%depth"));
                emit(ADD, rows);
                emit(ST, X);
                emit(JMP, AT_X);
            }
            case "read" -> {
                int from = at("%data"), v = at("%r");
                emit(ST, ret);
                emit(LD, from);
                code.add(new Ins(ADD, 0, dataStart, line));
                emit(LP, 0);
                emit(ST, v);
                emit(LD, from);
                emit(ADD, 1);
                emit(XOR, Math.min(MOST, data.size())); // (after the last one it begins again)
                jump(JZ, skip);
                emit(LD, from);
                emit(ADD, 1);
                here(skip);
                emit(ST, from);
                emit(LD, v);
                emit(JMP, ret);
            }
            case "bit" -> {
                Label table = new Label();
                emit(ST, ret);
                emit(LD, a);
                emit(SUB, 1);
                emit(ST, a);
                emit(SUB, ChipProgram.PINS);
                jump(JC, end); // (none, or more than there are)
                code.add(new Ins(ADD, ChipProgram.PINS, table, line));
                emit(LP, 0);
                emit(JMP, ret);
                here(end);
                emit(LD, 0);
                emit(JMP, ret);
                here(table);
                for (int i = 0; i < ChipProgram.PINS; i++) {
                    word(1 << i);
                }
            }
            case "wait" -> {
                emit(ST, ret);
                here(again);
                emit(LD, a);
                emit(SUB, 1);
                jump(JL, end); // nothing left, or less
                emit(SUB, 1023);
                jump(JL, skip);
                emit(ST, a);
                load(1024 * BEATS_A_SIXTEENTH);
                emit(ADD, BEATS);
                emit(ST, UNTIL);
                emit(SLEEP, MEM);
                jump(JMP, again);
                here(skip);
                emit(LD, a);
                emit(ADD, a);
                emit(ST, a);
                emit(ADD, a);
                emit(ADD, BEATS);
                emit(ST, UNTIL);
                emit(SLEEP, MEM);
                here(end);
                emit(JMP, ret);
            }
            case "tone" -> {
                emit(ST, ret);
                emit(LD, a);
                emit(SUB, 1);
                jump(JL, skip);
                emit(LD, a);
                emit(ST, b);
                load((int) BigDies.QUICK_HERTZ);
                emit(ST, a);
                call("udiv");
                emit(LD, a);
                emit(SUB, 1024);
                jump(JC, again); // too low: as low as it goes
                emit(ADD, 1024);
                jump(JMP, end);
                here(again);
                emit(LD, 1023);
                jump(JMP, end);
                here(skip);
                emit(LD, 0);
                here(end);
                emit(ST, TONE);
                emit(JMP, ret);
            }
            case "mul" -> {
                emit(ST, ret);
                emit(LD, 0);
                emit(ST, r);
                here(again);
                emit(LD, b);
                jump(JZ, end);
                emit(SHR, 0);
                emit(ST, b);
                jump(JC, skip, true);
                emit(LD, r);
                emit(ADD, a);
                emit(ST, r);
                here(skip);
                emit(LD, a);
                emit(ADD, a);
                emit(ST, a);
                jump(JMP, again);
                here(end);
                emit(LD, r);
                emit(JMP, ret);
            }
            case "udiv" -> {
                // a / b into a, and what is left into r, without signs; a small a takes half the time
                int k = at("%k");
                Label wide = new Label(), first = new Label();
                emit(ST, ret);
                emit(LD, 0);
                emit(ST, r);
                emit(LD, a);
                emit(SUB, 256);
                jump(JC, wide);
                emit(LD, a);
                for (int i = 0; i < 8; i++) {
                    emit(ADD, a);
                    emit(ST, a);
                }
                emit(LD, 8);
                jump(JMP, first);
                here(wide);
                emit(LD, 16);
                here(first);
                emit(ST, k);
                here(again);
                emit(LD, a);
                emit(ADD, a);
                emit(ST, a);
                emit(LD, r);
                emit(ADC, r);
                emit(ST, r);
                emit(SUB, b);
                jump(JC, skip, true);
                emit(ST, r);
                emit(LD, a);
                emit(ADD, 1);
                emit(ST, a);
                here(skip);
                emit(LD, k);
                emit(SUB, 1);
                emit(ST, k);
                jump(JZ, again, true);
                emit(JMP, ret);
            }
            case "div", "mod" -> {
                boolean div = name.equals("div");
                int sign = at("%sign");
                emit(ST, ret);
                emit(LD, a);
                if (div) {
                    emit(XOR, b);
                }
                emit(ST, sign);
                positive(a);
                positive(b);
                call("udiv");
                emit(LD, sign);
                emit(SUB, 0);
                emit(LD, div ? a : r);
                jump(JL, end, true);
                if (!div) {
                    // of a number below nothing: what is missing to the next that goes
                    jump(JZ, end);
                    emit(LD, b);
                    emit(SUB, r);
                    emit(JMP, ret);
                } else {
                    emit(LD, 0);
                    emit(SUB, a);
                }
                here(end);
                emit(JMP, ret);
            }
            case "level" -> {
                int was = at("%was");
                emit(ST, ret);
                emit(LD, VOLTS);
                emit(ST, was);
                emit(LD, a);
                emit(ST, VOLTS);
                // it takes two beats at the most, and the first one began before
                for (int i = 0; i < 3; i++) {
                    emit(SLEEP, 0);
                    emit(LD, VOLTS);
                    if (i < 2) {
                        emit(SUB, 0);
                        jump(JL, end);
                    }
                }
                here(end);
                emit(SUB, was);
                emit(AND, MOST);
                emit(ST, a);
                emit(LD, 0);
                emit(ST, VOLTS);
                emit(LD, a);
                emit(SUB, LEVEL_LEAST);
                jump(JL, again);
                emit(SUB, LEVEL_MOST + 1);
                jump(JL, skip);
                emit(LD, LEVEL_MOST);
                emit(JMP, ret);
                here(skip);
                emit(ADD, LEVEL_MOST + 1);
                emit(JMP, ret);
                here(again);
                emit(LD, 0);
                emit(JMP, ret);
            }
            case "rnd" -> {
                // what it had goes round and is mixed with the time
                int seed = at("%seed");
                emit(ST, ret);
                emit(LD, a);
                emit(ST, b);
                emit(LD, seed);
                emit(ADD, BEATS);
                jump(JZ, skip, true);
                emit(LD, 1);
                here(skip);
                emit(ST, seed);
                for (int shift : new int[] {7, -9, 8}) {
                    emit(ST, a);
                    for (int i = 0; i < Math.abs(shift); i++) {
                        if (shift < 0) {
                            emit(SHR, 0);
                        } else {
                            emit(ADD, a);
                            emit(ST, a);
                        }
                    }
                    emit(XOR, seed);
                    emit(ST, seed);
                }
                emit(ST, a);
                call("udiv");
                emit(LD, r);
                emit(ADD, 1);
                emit(JMP, ret);
            }
            default -> throw new IllegalStateException(name);
        }
    }

    private void positive(int at) {
        Label up = new Label();
        emit(LD, at);
        emit(SUB, 0);
        jump(JL, up, true);
        emit(LD, 0);
        emit(SUB, at);
        emit(ST, at);
        here(up);
    }

    private int depthRow() {
        if (!memory.containsKey("%returns")) {
            memory.put("%returns", used);
            used += RETURNS;
        }
        return memory.get("%returns");
    }
}
