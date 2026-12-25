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
package io.github.bernasdzn.voltaic.content.board;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The front of a covered board: which parts come through the casing and how large. A part
 * has the room to itself up to its neighbours and the edge, so on a board that is all panel
 * a digit or a lamp is far larger than its bare part, and a push button gets a key cap wide
 * enough to hit, with the label that stands on it.
 *
 * <p>Both sides work it out from the design alone, the client to draw it and the server to
 * tell what a click is on.
 */
public final class PanelLayout {
    /** Top of the casing, in model pixels: just over the pin posts. */
    public static final double TOP = 3.5;
    /** Top of the raised frame round the casing. */
    public static final double FRAME = 3.75;
    /** Letters without a size of their own, in pixels from foot to head. */
    public static final double LETTERS = 1.6;
    private static final double GAP = 0.3, EDGE = 1.1;
    /** Clear of the frame, from the edge of the board. */
    private static final double INSIDE = 1.2;
    /** How small letters may get where there is little room for them. */
    private static final double SMALLEST = 0.6;

    private static final Map<BoardDesign, PanelLayout> KNOWN = new WeakHashMap<>();

    /** What stands at one place on the panel: part {@code index}, its middle and its half size, all in model pixels. */
    public record Item(int index, Kind kind, double x, double z, double halfX, double halfZ, double scale, String label) {
        public boolean holds(double px, double pz, double margin) {
            return Math.abs(px - x) <= halfX + margin && Math.abs(pz - z) <= halfZ + margin;
        }
    }

    /**
     * Words on the casing, {@code size} pixels from foot to head, and where: their start, or their middle if they
     * are {@link #centred}, in model pixels.
     */
    public record Label(Part part, double x, double z, double size) {}

    private final List<Item> items = new ArrayList<>();
    private final List<Label> labels = new ArrayList<>();

    public static synchronized PanelLayout of(BoardDesign design) {
        return KNOWN.computeIfAbsent(design, PanelLayout::new);
    }

    /** The parts that show, but for labels. */
    public List<Item> items() {
        return items;
    }

    /** The labels on the casing itself; the ones on key caps are the keys' own. */
    public List<Label> labels() {
        return labels;
    }

    /** Half the size of a part that shows, along and across it, in pixels at its own size; null for one that stays hidden. */
    private static double[] half(Kind k) {
        return switch (k) {
            case SWITCH -> new double[] {0.6, 0.45};
            case BUTTON -> new double[] {0.5, 0.5};
            case POT -> new double[] {0.85, 0.85};
            case SLIDE_SWITCH -> new double[] {1.35, 0.5};
            case KEY -> new double[] {1.7, 0.7};
            case VARCAP, COIL, COUPLER -> new double[] {1.5, 1.3};
            case LED, PHOTOTRANSISTOR, PHOTODIODE, THERMISTOR -> new double[] {0.45, 0.45};
            case RGB_LED -> new double[] {0.6, 0.6};
            case SEVEN_SEGMENT -> new double[] {2.4, 2.95};
            case DISPLAY -> new double[] {1.5, 1.25};
            case BULB, VOLTMETER, AMMETER, RF_AMMETER, BUZZER, MICROPHONE, SEARCH_COIL -> new double[] {1.1, 1.1};
            case NEON -> new double[] {0.65, 0.35};
            case PHOTOCELL -> new double[] {0.8, 0.8};
            case SPEAKER -> new double[] {1.35, 1.35};
            default -> null;
        };
    }

    /** How many times its own size a part may grow. */
    private static double most(Kind k) {
        return switch (k) {
            case BUTTON -> 6;
            case SEVEN_SEGMENT, LED, RGB_LED, NEON, SWITCH -> 2.6;
            case POT, SPEAKER, BULB, VOLTMETER, AMMETER -> 2.4;
            case SLIDE_SWITCH, DISPLAY, BUZZER, MICROPHONE, PHOTOCELL -> 1.8;
            default -> 1.4;
        };
    }

    private record Box(double x, double z, double hx, double hz, boolean fixed) {}

    private PanelLayout(BoardDesign d) {
        List<Integer> shown = new ArrayList<>();
        List<Box> boxes = new ArrayList<>();
        List<Part> words = new ArrayList<>();
        for (int i = 0; i < d.parts().size(); i++) {
            Part p = d.parts().get(i);
            double[] h = half(p.kind());
            if (h != null) {
                double[] c = BoardLayout.bodyCentre(p);
                boolean alongX = p.dir() % 2 == 0;
                shown.add(i);
                boxes.add(new Box(c[0], c[1], alongX ? h[0] : h[1], alongX ? h[1] : h[0], false));
            } else if (p.kind() == Kind.LABEL && !p.text().isEmpty()) {
                words.add(p);
            }
        }
        String[] caps = new String[shown.size()];
        List<Part> printed = new ArrayList<>();
        for (Part w : words) {
            double x = BoardLayout.x(w.x()), z = BoardLayout.z(w.y());
            int on = -1;
            for (int k = 0; k < caps.length && on < 0; k++) {
                Box b = boxes.get(k);
                if (d.parts().get(shown.get(k)).kind() == Kind.BUTTON && Math.abs(b.x - x) < 1.1 && Math.abs(b.z - z) < 1.1) {
                    on = k;
                }
            }
            if (on >= 0) {
                caps[on] = w.text();
                continue;
            }
            // near enough: the width of its letters, about five sixths of their height each
            double hw = w.text().length() * size(w) * 0.42, hh = size(w) * 0.5;
            double at = centred(w) ? 0 : hw;
            boolean alongX = w.dir() % 2 == 0;
            double hx = alongX ? hw : hh, hz = alongX ? hh : hw;
            double mx = x - at * BoardDesign.DX[w.dir()], mz = z - at * BoardDesign.DY[w.dir()];
            boxes.add(new Box(inFrame(mx, hx), inFrame(mz, hz), hx, hz, true));
            printed.add(w);
        }
        double[] scale = new double[shown.size()];
        Map<Kind, Double> least = new EnumMap<>(Kind.class);
        for (int k = 0; k < shown.size(); k++) {
            Box b = boxes.get(k);
            Kind kind = d.parts().get(shown.get(k)).kind();
            double s = most(kind);
            s = Math.min(s, (Math.min(b.x, 16 - b.x) - EDGE) / b.hx);
            s = Math.min(s, (Math.min(b.z, 16 - b.z) - EDGE) / b.hz);
            for (int j = 0; j < boxes.size(); j++) {
                Box o = boxes.get(j);
                if (j == k) {
                    continue;
                }
                double dx = Math.abs(o.x - b.x) - GAP, dz = Math.abs(o.z - b.z) - GAP;
                s = Math.min(s, o.fixed ? Math.max((dx - o.hx) / b.hx, (dz - o.hz) / b.hz)
                    : Math.max(dx / (b.hx + o.hx), dz / (b.hz + o.hz)));
            }
            scale[k] = Math.max(1, s);
            least.merge(kind, scale[k], Math::min);
        }
        for (int k = 0; k < shown.size(); k++) {
            // a row of digits, lamps or keys is one size: as large as the most cramped of them
            Box b = boxes.get(k);
            Kind kind = d.parts().get(shown.get(k)).kind();
            double s = least.get(kind);
            items.add(new Item(shown.get(k), kind, b.x, b.z, b.hx * s, b.hz * s, s, caps[k] == null ? "" : caps[k]));
        }
        for (int k = 0; k < printed.size(); k++) {
            labels.add(fit(printed.get(k), boxes.get(shown.size() + k)));
        }
    }

    /**
     * Prints words where they have room: clear of the frame and of what stands beside them in their line, moved
     * along it as far as it takes and, if the gap is too short for them, in smaller letters.
     */
    private Label fit(Part w, Box box) {
        boolean alongX = w.dir() % 2 == 0;
        double at = alongX ? box.x : box.z, half = alongX ? box.hx : box.hz;
        double from = INSIDE, to = 16 - INSIDE;
        for (Item i : items) {
            double across = alongX ? Math.abs(i.z - box.z) - i.halfZ - box.hz : Math.abs(i.x - box.x) - i.halfX - box.hx;
            if (across >= 0) {
                continue;
            }
            double middle = alongX ? i.x : i.z, reach = (alongX ? i.halfX : i.halfZ) + GAP;
            if (middle < at) {
                from = Math.max(from, middle + reach);
            } else {
                to = Math.min(to, middle - reach);
            }
        }
        double shrink = Math.max(SMALLEST, Math.min(1, (to - from) / (2 * half)));
        half *= shrink;
        at = to - from <= 2 * half ? (from + to) / 2 : Math.max(from + half, Math.min(to - half, at));
        double start = centred(w) ? 0 : half;
        double x = (alongX ? at : box.x) + start * BoardDesign.DX[w.dir()], z = (alongX ? box.z : at) + start * BoardDesign.DY[w.dir()];
        return new Label(w, x, z, size(w) * shrink);
    }

    /** Where the middle of words {@code half} pixels to each side goes so that the frame doesn't cut them off. */
    private static double inFrame(double at, double half) {
        double least = INSIDE + half;
        return least > 8 ? 8 : Math.max(least, Math.min(16 - least, at));
    }

    /** Height a label's letters are meant to have on the casing, in pixels: its value, if it has one. */
    private static double size(Part label) {
        return label.value() > 0 ? Math.min(12, label.value()) : LETTERS;
    }

    /** A label with a size stands in the middle of its words, one without at their start, as on the bare board. */
    public static boolean centred(Part label) {
        return label.value() > 0;
    }

    /** The hand control at model pixel (x, z), as a part's index, or -1. */
    public int controlAt(double x, double z) {
        for (Item i : items) {
            if (i.kind.isControl() && i.holds(x, z, 0.25)) {
                return i.index;
            }
        }
        return -1;
    }
}
