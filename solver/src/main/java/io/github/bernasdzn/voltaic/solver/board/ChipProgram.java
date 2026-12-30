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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * A program for a {@link BoardDesign.Kind#MICROCONTROLLER}: what the player wrote, in a BASIC like the big computer's, and the
 * words of the chip's own code (tools/computer/vt430.v) it comes to. Only those words go into the chip; nothing here has a hand in
 * what it does with them.
 */
public final class ChipProgram {
    /** Longest program, characters, and longest it may be once packed. */
    public static final int MAX_SOURCE = 12_000, MAX_PACKED = 6_000;
    /** Words of its memory, and of its program. */
    public static final int MEMORY = BigDies.VARIABLE_WORDS, WORDS = BigDies.PROGRAM_WORDS;
    /** Pins, and how many of them, from the first, can say how many volts there are. */
    public static final int PINS = BigChips.PINS, VOLT_PINS = BigChips.VOLT_PINS;

    /** Something wrong: in which line and at which letter of it (from 0), the lang key's end, and what goes into it. */
    public record Problem(int line, int column, String key, List<String> args) {
    }

    /** Something that a program calls by a name: where in memory it is, and how many there are of it (0 for a single number). */
    public record Name(String name, int at, int count) {
    }

    private final String source;
    private final int[] words;
    /** By word: the line of the program it does, or -1 for what lines share. */
    private final int[] lines;
    private final List<Problem> problems;
    private final List<Name> names;
    private final int memory;

    ChipProgram(String source, int[] words, int[] lines, List<Problem> problems, List<Name> names, int memory) {
        this.source = source;
        this.words = words;
        this.lines = lines;
        this.problems = List.copyOf(problems);
        this.names = List.copyOf(names);
        this.memory = memory;
    }

    private static final int REMEMBERED = 64;
    private static final Map<String, ChipProgram> KNOWN = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ChipProgram> eldest) {
            return size() > REMEMBERED;
        }
    };

    /** Reads a program and works out its words; with {@link #problems} it has none. */
    public static ChipProgram of(String source) {
        synchronized (KNOWN) {
            ChipProgram p = KNOWN.get(source);
            if (p == null) {
                p = new ChipCompiler(source).compile();
                KNOWN.put(source, p);
            }
            return p;
        }
    }

    /** The program packed in a part's text. */
    public static ChipProgram ofText(String text) {
        return of(unpack(text));
    }

    public String source() {
        return source;
    }

    /** Its words, from the first; none if there is anything wrong with it. */
    public int[] words() {
        return words.clone();
    }

    public int length() {
        return words.length;
    }

    public List<Problem> problems() {
        return problems;
    }

    /** What it calls by name, in the order it comes up. */
    public List<Name> names() {
        return names;
    }

    /** Words of memory it takes. */
    public int memory() {
        return memory;
    }

    /** The line that word {@code at} is of, or -1. */
    public int lineOf(int at) {
        return at >= 0 && at < lines.length ? lines[at] : -1;
    }

    /** What goes into the chip's program memory: a chip nobody has written to is all ones. */
    byte[] image() {
        byte[] b = new byte[2 * WORDS];
        Arrays.fill(b, (byte) 0xff);
        for (int i = 0; i < words.length; i++) {
            b[2 * i] = (byte) words[i];
            b[2 * i + 1] = (byte) (words[i] >> 8);
        }
        return b;
    }

    // ---- as a part's text -------------------------------------------------------------------------

    /** A program as a part of a design carries it: packed, in letters that mean nothing to the design's own format. */
    public static String pack(String source) {
        String s = tidy(source);
        if (s.isBlank()) {
            return "";
        }
        Deflater d = new Deflater(Deflater.BEST_COMPRESSION, true);
        d.setInput(s.getBytes(StandardCharsets.UTF_8));
        d.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] some = new byte[1024];
        while (!d.finished()) {
            out.write(some, 0, d.deflate(some));
        }
        d.end();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
    }

    /** Whether a program is short enough for the chip's text. */
    public static boolean fits(String source) {
        return source.length() <= MAX_SOURCE && pack(source).length() <= MAX_PACKED;
    }

    /** The program that {@link #pack} made {@code text} of, or an empty one. */
    public static String unpack(String text) {
        if (text == null || text.isBlank() || text.length() > MAX_PACKED) {
            return "";
        }
        Inflater in = new Inflater(true);
        try {
            in.setInput(Base64.getUrlDecoder().decode(text.strip()));
            byte[] out = new byte[4 * MAX_SOURCE];
            int n = 0;
            while (!in.finished() && n < out.length) {
                int got = in.inflate(out, n, out.length - n);
                if (got == 0) {
                    break;
                }
                n += got;
            }
            return tidy(new String(out, 0, n, StandardCharsets.UTF_8));
        } catch (IllegalArgumentException | DataFormatException e) {
            return "";
        } finally {
            in.end();
        }
    }

    /** Line ends of one kind, no tabs, nothing that can't be seen, nothing past the end. */
    static String tidy(String source) {
        StringBuilder sb = new StringBuilder();
        for (char c : source.replace("\r\n", "\n").replace('\r', '\n').replace("\t", "  ").toCharArray()) {
            if (sb.length() < MAX_SOURCE && (c == '\n' || c >= ' ' && c != 0x7f && !Character.isSurrogate(c))) {
                sb.append(c);
            }
        }
        return sb.toString().stripTrailing();
    }

    /** Every word the language knows, for whoever colours or explains it. */
    public static final List<String> WORDS_KNOWN = List.of("ABS", "AND", "CONST", "DATA", "DIM", "DO", "ELSE", "END", "EXIT", "FLIP", "FOR",
        "FREE", "GOSUB", "GOTO", "HIGH", "IF", "LET", "LEVEL", "LOOP", "LOW", "MAX", "MIN", "MOD", "NEXT", "NOT", "ON", "OR", "PICK", "PIN",
        "PINS", "READ", "REM", "RESTORE", "RETURN", "RND", "SECONDS", "SGN", "SOUND", "STEP", "THEN", "TIME", "TO", "UNTIL", "WAIT", "WHILE",
        "XOR");

    /** Programs to begin with, by name, simplest first. */
    public static final List<String> EXAMPLES = List.of("blink", "night_light", "traffic_light", "doorbell", "dice", "lock");

    /** One of the {@link #EXAMPLES}, or null. */
    public static String example(String name) {
        if (!EXAMPLES.contains(name)) {
            return null;
        }
        try (InputStream in = ChipProgram.class.getResourceAsStream("chip/" + name + ".bas")) {
            return tidy(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static boolean isWord(String s) {
        return WORDS_KNOWN.contains(s.toUpperCase(Locale.ROOT));
    }

    // ---- the chip's code, for people -------------------------------------------------------------------

    private static final String[] OPS = {"LD", "ADD", "ADC", "SUB", "AND", "OR", "XOR", "SHR", "ST", "LP", "JMP", "CALL", "JZ", "JC", "JL", "SLEEP"};
    private static final Map<Integer, String> PLACES = new HashMap<>(Map.of(0, "PINS", 1, "OUT", 2, "DIR", 3, "BEATS", 4, "UNTIL", 5, "TIME",
        6, "TONE", 7, "VOLTS", 8, "X"));

    /** One word of the chip's code as it would be written by hand. */
    public static String written(int word) {
        int op = word >> 12 & 15, n = word & 0x7ff;
        boolean m = (word & 0x800) != 0;
        if (op >= 12 && op < 15) {
            return (m ? new String[] {"JNZ", "JNC", "JGE"} : new String[] {"JZ", "JC", "JL"})[op - 12] + " " + n;
        }
        if (op == 15) {
            return m ? "SLEEP UNTIL" : "SLEEP";
        }
        if (op == 9 || op == 7) {
            return OPS[op];
        }
        String at = (n & 0x100) != 0 ? "[X]" : (n & 0x200) != 0 ? PLACES.getOrDefault(n & 15, "?") : "[" + (n & 127) + "]";
        return OPS[op] + " " + (m || op == 8 ? at : "" + n);
    }
}
