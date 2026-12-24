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

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.bernasdzn.voltaic.Voltaic;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

/**
 * The circuit diagram of a machine that ships with the mod: all of its boards on one sheet, a frame
 * for each, and what is wired between them. {@code tools/machines/diagram.py} draws it from the same
 * lists the boards were made of, and {@link DiagramCheck} reads it back against the machine itself.
 *
 * <p>Places are in steps of a grid, {@link #STEP} pixels each; symbols and words are in pixels.
 */
public final class Diagram {
    public static final int STEP = 6;
    private static final String SYMBOLS = "symbols";

    /** One stroke of a symbol: joined lines 'l', a filled shape 'f', or a word 't' at a point. */
    public record Stroke(char what, char ink, float[] points, String word) {}

    /** A lead as it is drawn. dir: 0 right, 1 down, 2 left, 3 up. net: in its drawing, or -1. */
    public record Lead(String name, int x, int y, int dir, int net) {}

    /** Words that start at a pixel. */
    public record Word(int x, int y, String text) {}

    /**
     * A part, or one gate of a chip. kind: a board part's, or a block's id. index: of the part on its
     * board; block: where the block stands in the machine, with terminals the number of each lead there.
     * box: how large the box of a chip is, in steps. art: what is drawn in it, around a point in steps.
     */
    public record Part(String kind, String name, String symbol, int turn, int x, int y, int index,
                       @Nullable BlockPos block, int[] terminals, @Nullable int[] box, @Nullable Art art,
                       List<Lead> leads, List<Word> words) {}

    public record Art(String symbol, float x, float y) {}

    /** Where a pin of a board comes out of its frame, on the left or the right edge. x: where its tag ends inside. */
    public record Port(int pin, String name, boolean left, int x, int y, int net) {}

    /** The sign of a supply rail: a bar for one above ground, else ground's. */
    public record Sign(int x, int y, int dir, boolean above, int net) {}

    /** Straight pieces of wire (x0, y0, x1, y1, ...) and the dots where they meet (x, y, ...). */
    public record Lines(int[] pieces, int[] dots) {}

    /** What is joined inside one drawing. rail: the supply's name, "" on a board, which has just the one; null for none. */
    public record Net(Lines lines, @Nullable String rail) {}

    /** The circuit of a board, without its frame. name: what the drafting table lists the board as. */
    public record Drawing(String name, int w, int h, List<Part> parts, List<Port> ports, List<Net> nets,
                          List<Sign> signs) {
        @Nullable
        public Port port(int pin) {
            for (Port p : ports) {
                if (p.pin == pin) {
                    return p;
                }
            }
            return null;
        }
    }

    /** A frame on the sheet. head: how many steps its title and text take. at: the board it is of, or null. */
    public record Frame(Drawing drawing, int x, int y, int head, String title, List<String> text,
                        @Nullable BlockPos at) {
        public int w() {
            return drawing.w;
        }

        public int h() {
            return drawing.h + head;
        }
    }

    /** A pin of a frame's board. strand: which one of a bus it is on, counted from 0. */
    public record End(int frame, int pin, int strand) {}

    /**
     * What is wired from frame to frame: one net, or a bus of them that is drawn as one thick line. Each
     * end of a bus leaves its frame level and goes over to the line at a slant, see {@link #tap}.
     * digits: the numbers in the names of a bus's strands; empty for a single net.
     */
    public record Wire(Lines lines, List<End> ends, int[] digits) {
        public boolean isBus() {
            return digits.length > 0;
        }

        public int strands() {
            return Math.max(1, digits.length);
        }
    }

    /** How far from its frame a bus runs along it, and one step up from the pin that joins it. */
    private static final int BUS_AWAY = 2;

    /** A supply rail at a pin, by its name: no wire is drawn to it. */
    public record Rail(End end, String name, boolean above) {}

    public final String machine;
    public final int w;
    public final int h;
    public final String title;
    public final List<String> text;
    public final List<Frame> frames = new ArrayList<>();
    public final List<Wire> wires = new ArrayList<>();
    public final List<Rail> rails = new ArrayList<>();
    public final Map<String, List<Stroke>> symbols;

    private Diagram(String machine, JsonObject o, Map<String, List<Stroke>> symbols) {
        this.machine = machine;
        this.symbols = symbols;
        w = o.get("w").getAsInt();
        h = o.get("h").getAsInt();
        title = o.get("title").getAsString();
        text = list(o, "text", JsonElement::getAsString);
        List<Drawing> drawings = list(o, "drawings", e -> drawing(e.getAsJsonObject()));
        frames.addAll(list(o, "boards", e -> {
            JsonObject f = e.getAsJsonObject();
            return new Frame(drawings.get(f.get("d").getAsInt()), f.get("x").getAsInt(), f.get("y").getAsInt(),
                f.get("head").getAsInt(), f.get("title").getAsString(), list(f, "text", JsonElement::getAsString),
                block(f));
        }));
        wires.addAll(list(o, "nets", e -> new Wire(lines(e.getAsJsonObject()),
            list(e.getAsJsonObject(), "ends", q -> end(q.getAsJsonArray())), ints(e.getAsJsonObject(), "bus"))));
        rails.addAll(list(o, "signs", e -> {
            JsonArray a = e.getAsJsonArray();
            return new Rail(new End(a.get(0).getAsInt(), a.get(1).getAsInt(), 0), a.get(2).getAsString(), a.get(3).getAsInt() != 0);
        }));
    }

    private static Path folder() {
        return ModList.get().getModFileById(Voltaic.MOD_ID).getFile()
            .findResource("assets", Voltaic.MOD_ID, "guide", "diagrams");
    }

    private static JsonObject file(String name) {
        try (Reader in = Files.newBufferedReader(folder().resolve(name + ".json"))) {
            return JsonParser.parseReader(in).getAsJsonObject();
        } catch (IOException | JsonParseException | IllegalStateException e) {
            throw new GuideException("the circuit diagram '" + name + "' can't be read: " + e);
        }
    }

    public static Diagram read(String machine) {
        Map<String, List<Stroke>> symbols = new HashMap<>();
        JsonObject o = file(SYMBOLS);
        for (String name : o.keySet()) {
            symbols.put(name, list(o, name, e -> stroke(e.getAsJsonArray())));
        }
        try {
            return new Diagram(machine, file(machine), symbols);
        } catch (RuntimeException e) {
            throw new GuideException("the circuit diagram of '" + machine + "' is wrong: " + e);
        }
    }

    // ---- reading it -------------------------------------------------------------------------

    private static <T> List<T> list(JsonObject o, String key, Function<JsonElement, T> of) {
        List<T> out = new ArrayList<>();
        if (o.has(key)) {
            o.getAsJsonArray(key).forEach(e -> out.add(of.apply(e)));
        }
        return out;
    }

    private static int[] ints(JsonObject o, String key) {
        return list(o, key, JsonElement::getAsInt).stream().mapToInt(i -> i).toArray();
    }

    private static Stroke stroke(JsonArray a) {
        char what = a.get(0).getAsString().charAt(0);
        JsonArray p = a.get(2).getAsJsonArray();
        float[] points = new float[what == 't' ? 2 : p.size()];
        for (int i = 0; i < points.length; i++) {
            points[i] = p.get(i).getAsFloat();
        }
        return new Stroke(what, a.get(1).getAsString().charAt(0), points, what == 't' ? p.get(2).getAsString() : "");
    }

    @Nullable
    private static BlockPos block(JsonObject o) {
        int[] at = ints(o, "at");
        return at.length == 3 ? new BlockPos(at[0], at[1], at[2]) : null;
    }

    private static End end(JsonArray a) {
        return new End(a.get(0).getAsInt(), a.get(1).getAsInt(), a.size() > 2 ? a.get(2).getAsInt() : 0);
    }

    private static Lines lines(JsonObject o) {
        return new Lines(ints(o, "w"), ints(o, "d"));
    }

    private static Drawing drawing(JsonObject o) {
        return new Drawing(o.get("name").getAsString(), o.get("w").getAsInt(), o.get("h").getAsInt(),
            list(o, "parts", e -> part(e.getAsJsonObject())),
            list(o, "ports", e -> {
                JsonArray a = e.getAsJsonArray();
                return new Port(a.get(0).getAsInt(), a.get(1).getAsString(), a.get(2).getAsInt() != 0,
                    a.get(5).getAsInt(), a.get(3).getAsInt(), a.get(4).getAsInt());
            }),
            list(o, "nets", e -> new Net(lines(e.getAsJsonObject()), e.getAsJsonObject().has("rail")
                ? e.getAsJsonObject().get("rail").getAsString() : null)),
            list(o, "signs", e -> {
                JsonArray a = e.getAsJsonArray();
                return new Sign(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt(), a.get(3).getAsInt() != 0,
                    a.get(4).getAsInt());
            }));
    }

    private static Part part(JsonObject o) {
        int[] box = ints(o, "box");
        JsonArray art = o.getAsJsonArray("art");
        return new Part(o.get("k").getAsString(), o.get("n").getAsString(), o.get("s").getAsString(),
            o.get("t").getAsInt(), o.get("x").getAsInt(), o.get("y").getAsInt(), o.has("i") ? o.get("i").getAsInt() : -1,
            block(o), ints(o, "terms"), box.length == 2 ? box : null, art == null ? null
                : new Art(art.get(0).getAsString(), art.get(1).getAsFloat(), art.get(2).getAsFloat()),
            list(o, "pins", e -> {
                JsonArray a = e.getAsJsonArray();
                return new Lead(a.get(0).getAsString(), a.get(1).getAsInt(), a.get(2).getAsInt(), a.get(3).getAsInt(),
                    a.get(4).getAsInt());
            }),
            list(o, "words", e -> {
                JsonArray a = e.getAsJsonArray();
                return new Word(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsString());
            }));
    }

    // ---- what the reader and the check ask ----------------------------------------------------

    /** Where a pin is on the edge of its frame, in steps of the sheet, or null when the frame has no such pin. */
    @Nullable
    public int[] edge(End e) {
        Frame f = frames.get(e.frame);
        Port p = f.drawing.port(e.pin);
        return p == null ? null : new int[] {f.x + (p.left ? 0 : f.w()), f.y + f.head + p.y};
    }

    /** Where a pin's strand comes to its bus. */
    public int[] tap(End e) {
        int[] at = edge(e);
        return new int[] {at[0] + (frames.get(e.frame).drawing.port(e.pin).left ? -BUS_AWAY : BUS_AWAY), at[1] - 1};
    }

    /** The number to write at an end of a bus whose pin isn't called by it, else "". */
    public String strandName(Wire w, End e) {
        String name = frames.get(e.frame).drawing.port(e.pin).name;
        String digit = w.isBus() ? String.valueOf(w.digits[e.strand]) : "";
        return name.endsWith(digit) ? "" : digit;
    }

    /** Turns a point of a symbol the way the part stands: + 4 when mirrored first, then quarter turns clockwise. */
    public static float[] turned(int turn, float x, float y) {
        if ((turn & 4) != 0) {
            x = -x;
        }
        for (int i = turn & 3; i > 0; i--) {
            float t = x;
            x = -y;
            y = t;
        }
        return new float[] {x, y};
    }
}
