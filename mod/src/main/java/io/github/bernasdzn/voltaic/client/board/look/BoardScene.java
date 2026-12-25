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
package io.github.bernasdzn.voltaic.client.board.look;

import io.github.bernasdzn.voltaic.content.board.BoardLayout;
import io.github.bernasdzn.voltaic.content.board.PanelLayout;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.IntPredicate;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * What stands on a circuit board, where, and how its moving and shining parts are just now, as a
 * list of models under {@code models/block/board} (made by art/tools/board/gen_board_parts.py).
 *
 * <p>A part's model has the part's own point at its origin, +x along the part's direction, +z
 * across it and y up from the board, in model pixels. Knows nothing of the game, so that
 * art/tools/board can draw boards without it.
 */
public final class BoardScene {
    private BoardScene() {}

    /** How a model is put on the screen. */
    public enum Finish {
        /** Like any block, in the light of its place. */
        SOLID,
        /** Seen through. */
        GLASS,
        /** Shining by itself, as strongly as its alpha, in the colour of its tint. */
        SHINING,
        /** Light on something: added to what is behind it. */
        LIGHT
    }

    /** How bright a side of a {@link Finish#SHINING} thing is that faces {@code normal} on the board: half as shaded as a block's. */
    public static float glowing(Vector3f normal) {
        return normal.y > -0.5f ? 1 - 0.3f * normal.x * normal.x - 0.15f * normal.z * normal.z : 0.7f;
    }

    /** Takes a scene, a model at a time; {@code at} is only lent. */
    public interface Stage {
        void put(String model, Matrix4f at, Finish finish, int tint, float alpha);

        default void put(String model, Matrix4f at) {
            put(model, at, Finish.SOLID, 0xFFFFFF, 1);
        }
    }

    /** What a part shows: see CircuitBoardBlockEntity. */
    public record State(double control, float a, float b, int packed, boolean failed, double seconds) {
        public static final State PLAIN = new State(0, 0, 0, 0, false, 0);
    }

    /** Every model there is, for whoever loads them. */
    public static Set<String> models() {
        Set<String> all = new LinkedHashSet<>(List.of(("screw pin_vcc pin_gnd pin_in pin_out pin_aerial pin_earth resistor band diode schottky"
            + " tvs ferrite capacitor electrolytic inductor varistor polyfuse neon neon_glass reed_relay reed_relay_glass thermistor"
            + " photocell photodiode led_red led_yellow led_green led_blue led_white led_lit phototransistor jumper_2 jumper_3 jumper_4"
            + " jumper_5 npn pnp jfet nmos pmos darlington igbt scr triac vfet optocoupler regulator_5v regulator_12v regulator_neg5v"
            + " regulator_adj regulator_3v3 temp_sensor shunt_reference pot pot_knob slide_switch slide_nub rgb_led rgb_lit switch"
            + " switch_lever button button_cap key key_lever triode triode_glass pentode pentode_glass thyratron thyratron_glass"
            + " regulator regulator_glass barretter barretter_glass bulb bulb_glass fuse fuse_wire fuse_blown fuse_glass relay relay_glass"
            + " relay_armature relay_dpdt relay_dpdt_glass relay_dpdt_armature voltmeter ammeter rf_ammeter meter_needle meter_glass"
            + " display digit_0 digit_1 digit_2 digit_3 digit_4 digit_5 digit_6 digit_7 digit_8 digit_9 buzzer microphone speaker"
            + " speaker_cone headphones varcap varcap_rotor coil coil_slider coupler coupler_rotor crystal spark_gap coherer coherer_glass"
            + " coherer_hammer search_coil resistor_network transformer quartz bridge seven_segment segment_across segment_down"
            + " segment_dot coin_cell lamp lamp_red lamp_yellow lamp_green lamp_blue lamp_white lamp_lit glow ember haze plain").split(" ")));
        for (Kind k : Kind.values()) {
            if (k.isIntegrated()) {
                all.add(name(k));
            }
        }
        return all;
    }

    private static String name(Kind k) {
        return k.name().toLowerCase(Locale.ROOT);
    }

    // ---- where -----------------------------------------------------------------------------------------------------

    /** A part's place on a bare board: its own frame to the board's model pixels. */
    private static Matrix4f place(Part p) {
        return new Matrix4f()
            .translation((float) BoardLayout.x(p.x()), (float) BoardLayout.PLATE_TOP, (float) BoardLayout.z(p.y()))
            .rotateY((float) Math.toRadians(180 - 90 * p.dir()));
    }

    /** How far apart faces are that would else lie in one plane, which flickers: enough for the depth buffer. */
    private static final float APART = 0.03f;
    /** More would bring a face near the next step of the parts' own measures, an eighth of a pixel. */
    private static final int STEPS = 4;

    /**
     * Where each part stands, in the order of the design's. Parts that touch are moved a hair apart, up and
     * sideways: they are drawn in the same few heights and widths, so their faces would lie in one plane.
     */
    public static List<Matrix4f> places(BoardDesign d) {
        List<Part> parts = d.parts();
        List<Matrix4f> at = new ArrayList<>();
        int[] step = new int[parts.size()];
        double[][] reach = new double[parts.size()][];
        for (int i = 0; i < parts.size(); i++) {
            Part p = parts.get(i);
            Matrix4f m = place(p);
            at.add(m);
            if (body(p) == null) {
                continue;
            }
            double[] r = {p.x(), p.y(), p.x(), p.y()};
            for (int[] t : p.terminals()) {
                r[0] = Math.min(r[0], t[0]);
                r[1] = Math.min(r[1], t[1]);
                r[2] = Math.max(r[2], t[0]);
                r[3] = Math.max(r[3], t[1]);
            }
            int[] touching = new int[STEPS];
            for (Pin pin : d.pins()) { // they stay where the wires expect them
                touching[0] += touch(r, new double[] {pin.x(), pin.y(), pin.x(), pin.y()});
            }
            for (int j = 0; j < i; j++) {
                if (reach[j] != null) {
                    touching[step[j]] += touch(r, reach[j]);
                }
            }
            for (int k = 1; k < STEPS; k++) {
                if (touching[k] < touching[step[i]]) {
                    step[i] = k;
                }
            }
            reach[i] = r;
            float by = APART * step[i];
            m.translateLocal(by, by, by);
        }
        return at;
    }

    /** How much parts between these points are in each other's way: a lot if one crosses the other. */
    private static int touch(double[] a, double[] b) {
        double gap = Math.max(Math.max(a[0] - b[2], b[0] - a[2]), Math.max(a[1] - b[3], b[1] - a[3]));
        return gap <= 0 ? 100 : gap < 1 ? 10 : gap < 1.5 ? 1 : 0;
    }

    /** The pins but the {@code plugged} ones, which have no post, and a screw at every corner that has the room. */
    public static void fittings(BoardDesign d, IntPredicate plugged, Stage stage) {
        for (int i = 0; i < d.pins().size(); i++) {
            if (plugged.test(i)) {
                continue;
            }
            Pin pin = d.pins().get(i);
            stage.put("pin_" + pin.kind().name().toLowerCase(Locale.ROOT), new Matrix4f().translation(
                (float) BoardLayout.x(pin.x()), (float) BoardLayout.PLATE_TOP, (float) BoardLayout.z(pin.y())));
        }
        for (double[] at : screws(d)) {
            stage.put("screw", new Matrix4f().translation((float) at[0], (float) BoardLayout.PLATE_TOP, (float) at[1]));
        }
    }

    private static List<double[]> screws(BoardDesign d) {
        int w = BoardDesign.WIDTH, h = BoardDesign.HEIGHT;
        boolean[] taken = new boolean[4];
        for (Part p : d.parts()) {
            int x0 = p.x(), x1 = x0, y0 = p.y(), y1 = y0;
            for (int[] t : p.terminals()) {
                x0 = Math.min(x0, t[0]);
                x1 = Math.max(x1, t[0]);
                y0 = Math.min(y0, t[1]);
                y1 = Math.max(y1, t[1]);
            }
            if (p.kind() == Kind.LABEL) { // words run on from their point
                int run = (int) Math.ceil(p.text().length() * 0.62);
                x0 = Math.min(x0, p.x() + BoardDesign.DX[p.dir()] * run);
                x1 = Math.max(x1, p.x() + BoardDesign.DX[p.dir()] * run);
                y0 = Math.min(y0, p.y() + BoardDesign.DY[p.dir()] * run);
                y1 = Math.max(y1, p.y() + BoardDesign.DY[p.dir()] * run);
            }
            take(taken, x0, y0, x1, y1, w, h);
        }
        for (Pin p : d.pins()) {
            take(taken, p.x(), p.y(), p.x(), p.y(), w, h);
        }
        List<double[]> free = new ArrayList<>();
        for (int c = 0; c < 4; c++) {
            if (!taken[c]) {
                free.add(new double[] {BoardLayout.x(c % 2 == 0 ? 0.5 : w - 1.5), BoardLayout.z(c / 2 == 0 ? 0.5 : h - 1.5)});
            }
        }
        return free;
    }

    private static void take(boolean[] taken, int x0, int y0, int x1, int y1, int w, int h) {
        for (int c = 0; c < 4; c++) {
            int cx = c % 2 == 0 ? 0 : w - 2, cy = c / 2 == 0 ? 0 : h - 2;
            if (x1 >= cx && x0 <= cx + 1 && y1 >= cy && y0 <= cy + 1) {
                taken[c] = true;
            }
        }
    }

    // ---- what never moves ---------------------------------------------------------------------------------------------

    private static final int CHARRED = 0x4E4644;

    /** The model of a part that always stands there the same, or null. */
    private static String body(Part p) {
        Kind k = p.kind();
        return switch (k) {
            case WIRE, VIA, TIE, LABEL -> null;
            case JUMPER -> "jumper_" + (int) Math.max(2, Math.min(5, Math.round(p.value())));
            case LED -> "led_" + COLOURS.get(colour(p));
            case REDSTONE_RELAY -> "reed_relay";
            default -> name(k);
        };
    }

    /** The parts' bodies: whatever of a part neither moves nor lights, burnt black if it {@code failed}. */
    public static void body(Part p, boolean failed, Matrix4f at, Stage stage) {
        String model = body(p);
        if (model == null) {
            return;
        }
        stage.put(model, at, Finish.SOLID, failed ? CHARRED : 0xFFFFFF, 1);
        if (p.kind() == Kind.RESISTOR && !failed) { // its value, as real ones wear it
            int[] rings = rings(p.value());
            for (int i = 0; i < 3; i++) {
                stage.put("band", new Matrix4f(at).translate(0.5f * i, 0, 0), Finish.SOLID, RING_COLOURS[rings[i]], 1);
            }
        }
    }

    // black brown red orange yellow green blue violet grey white, then gold and silver for tenths and hundredths
    private static final int[] RING_COLOURS = {0x3A3638, 0x8A5636, 0xD0443C, 0xEE8A3E, 0xF4D25A, 0x5EA858, 0x4E7CC4, 0x9C66C4, 0x9A9EA0,
        0xF6F4EC, 0xE2AC4C, 0xC6CCCE};

    /** The three rings a resistor of {@code ohms} wears, as opaque colours. */
    public static int[] ringColours(double ohms) {
        return java.util.Arrays.stream(rings(ohms)).map(i -> 0xFF000000 | RING_COLOURS[i]).toArray();
    }

    /** The colour code of a resistance: two digits, then how many noughts. */
    static int[] rings(double ohms) {
        if (!(ohms > 0)) {
            return new int[] {0, 0, 0};
        }
        int power = (int) Math.floor(Math.log10(ohms) + 1e-9) - 1;
        int digits = (int) Math.round(ohms / Math.pow(10, power));
        if (digits > 99) {
            digits = 10;
            power++;
        }
        return new int[] {digits / 10, digits % 10, power >= 0 ? Math.min(9, power) : power == -1 ? 10 : 11};
    }

    // ---- covered boards ------------------------------------------------------------------------------------------------

    /** A part that comes through the casing of a covered board, grown to the room it has: see {@link PanelLayout}. */
    public static void onPanel(PanelLayout.Item item, Part p, State s, Stage stage) {
        float x = (float) item.x(), z = (float) item.z();
        // a hair off, so that nothing at the edge lies in one plane with the frame
        Matrix4f at = new Matrix4f().translation(x + APART, (float) PanelLayout.TOP + APART, z + APART);
        switch (p.kind()) {
            case BUTTON -> keyCap(Cap.of(item.label()), item.halfX(), item.halfZ(), s.control >= 0.5, at, stage);
            case LED, RGB_LED -> pilotLamp(p, s, 2 * Math.min(item.halfX(), item.halfZ()), at, stage);
            default -> {
                float wide = (float) item.scale(), high = 1 + (wide - 1) * 0.5f;
                at.scale(wide, high, wide).translate(-x, (float) -BoardLayout.PLATE_TOP, -z).mul(place(p));
                body(p, s.failed, at, stage);
                live(p, s, at, stage);
            }
        }
    }

    /** A key cap's colours: its lit edge, its top, its sides and its shaded edge. */
    public enum Cap {
        IVORY(0xFBF6E8, 0xE9E0CB, 0xC6B79A, 0x9B8A70), RED(0xE0644C, 0xBC3A2F, 0x8E2623, 0x641B1D), DARK(0x5D4A40, 0x3F312B, 0x2B211D, 0x1B1412);

        private final int lit, top, side, shaded;

        Cap(int lit, int top, int side, int shaded) {
            this.lit = lit;
            this.top = top;
            this.side = side;
            this.shaded = shaded;
        }

        /** Numbers are ivory, what clears or stops is red, the rest dark. */
        public static Cap of(String label) {
            return switch (label) {
                case "C", "STOP", "RESET", "CLEAR", "OFF" -> RED;
                default -> !label.isEmpty() && label.chars().allMatch(Character::isDigit) ? IVORY : DARK;
            };
        }
    }

    /** How high a key cap's top stands over the casing. */
    public static double capTop(boolean pressed) {
        return pressed ? 0.5 : 1.125;
    }

    /** A key cap in its well, its middle at the origin of {@code at}, {@code hx} by {@code hz} pixels to each side. */
    private static void keyCap(Cap cap, double hx, double hz, boolean pressed, Matrix4f at, Stage stage) {
        double top = capTop(pressed), e = 0.25;
        slab(stage, at, -hx, 0, -hz, hx, 0.125, hz, 0x23282B);
        slab(stage, at, -hx + e, 0.1, -hz + e, hx - e, top - e, hz - e, cap.side);
        // the raised top, its edges bevelled: the light comes from the drawing's top left, model +x and +z
        double x = hx - 2 * e, z = hz - 2 * e;
        slab(stage, at, -x + e, top - e, -z + e, x - e, top, z - e, cap.top);
        slab(stage, at, x - e, top - e, -z, x, top, z, cap.lit);
        slab(stage, at, -x, top - e, z - e, x - e, top, z, cap.lit);
        slab(stage, at, -x, top - e, -z, -x + e, top, z - e, cap.shaded);
        slab(stage, at, -x + e, top - e, -z, x - e, top, -z + e, cap.shaded);
    }

    /**
     * An LED or RGB LED that looks out of a casing: a pilot lamp, {@code wide} pixels across, its
     * middle on the casing at the origin of {@code at}.
     */
    private static void pilotLamp(Part p, State s, double wide, Matrix4f at, Stage stage) {
        Matrix4f m = new Matrix4f(at).scale((float) wide / 2.5f, 1, (float) wide / 2.5f);
        boolean rgb = p.kind() == Kind.RGB_LED;
        stage.put("lamp", m);
        stage.put("lamp_" + (rgb ? "white" : COLOURS.get(colour(p))), m, Finish.SOLID, s.failed ? CHARRED : 0xFFFFFF, 1);
        double lit = s.failed ? 0 : rgb ? brightest(s.packed) / 255.0 : Math.max(0, Math.min(1, s.a));
        if (lit > 0.02) {
            int c = rgb ? mixed(s.packed) : LIGHT[colour(p)];
            shine(stage, "lamp_lit", m, pale(c, 0.35 * lit), 0.35 + 0.65 * lit);
            pool(stage, m, 0, 0, 1.1 + 0.4 * lit, c, 0.7 * lit);
        }
    }

    private static void slab(Stage stage, Matrix4f at, double x0, double y0, double z0, double x1, double y1, double z1, int tint) {
        stage.put("plain", moved(at, (x0 + x1) / 2, y0, (z0 + z1) / 2).scale((float) (x1 - x0), (float) (y1 - y0), (float) (z1 - z0)),
            Finish.SOLID, tint, 1);
    }

    // ---- what does --------------------------------------------------------------------------------------------------------

    /** Whether nothing on a part moves, lights or is seen through. */
    public static boolean isStill(Kind k) {
        return switch (k) {
            case WIRE, RESISTOR, CAPACITOR, INDUCTOR, DIODE, NMOS, PMOS, JUMPER, VIA, TIE, NPN, PNP, VFET, LABEL, VARISTOR, CRYSTAL, HEADPHONES,
                THERMISTOR, PHOTOCELL, PHOTODIODE, SEARCH_COIL, ELECTROLYTIC, RESISTOR_NETWORK, FERRITE, TRANSFORMER, QUARTZ, SCHOTTKY,
                BRIDGE, JFET, DARLINGTON, IGBT, SCR, TRIAC, TVS, OPTOCOUPLER, PHOTOTRANSISTOR, COIN_CELL -> true;
            default -> k.isIntegrated();
        };
    }

    private static final List<String> COLOURS = List.of("red", "yellow", "green", "blue", "white");
    private static final int[] LIGHT = {0xFF4A30, 0xFFC63A, 0x5CF060, 0x4A8CFF, 0xE8F0FF};
    private static final int HOT = 0xFF8A3A, EMBER = 0xFF4A24, NEON = 0xFF7A34, VIOLET = 0xB07CFF, WARM = 0xFFDC96, REDSTONE = 0xFF3020;

    private static int colour(Part p) {
        return (int) Math.max(0, Math.min(4, Math.round(p.value()) - 1));
    }

    /** What of a part moves, shines or is glass, as it is in {@code s}. */
    public static void live(Part p, State s, Matrix4f at, Stage stage) {
        double a = s.failed ? 0 : Math.max(0, s.a), b = s.failed ? 0 : Math.max(0, s.b);
        double lit = Math.min(1, a);
        int tint = s.failed ? CHARRED : 0xFFFFFF;
        // some things tremble: a step to and fro each thirtieth of a second
        double shake = (long) (s.seconds * 32) % 2 == 0 ? 1 : -1;
        switch (p.kind()) {
            case LED -> {
                if (lit > 0.02) {
                    int c = LIGHT[colour(p)];
                    shine(stage, "led_lit", at, pale(c, 0.35 * lit), 0.35 + 0.65 * lit);
                    pool(stage, at, 0.5, 0, 0.9 + 0.35 * lit, c, 0.75 * lit);
                }
            }
            case RGB_LED -> {
                int top = s.failed ? 0 : brightest(s.packed);
                if (top > 5) {
                    int c = mixed(s.packed);
                    shine(stage, "rgb_lit", at, pale(c, 0.25), 0.3 + 0.7 * top / 255);
                    pool(stage, at, 1.5, 0, 1.3, c, 0.8 * top / 255);
                }
            }
            case SEVEN_SEGMENT -> {
                int c = LIGHT[colour(p)];
                for (int i = 0; i < SEGMENTS.length; i++) {
                    double on = s.failed ? 0 : bits(s.packed, 3 * i, 3) / 7.0;
                    if (on > 0) {
                        Segment seg = SEGMENTS[i];
                        shine(stage, seg.model, moved(at, seg.x, 1.52, seg.z), pale(c, 0.3 * on), 0.25 + 0.75 * on);
                        stage.put("glow", moved(at, seg.x, 1.55, seg.z).scale(0.42f + 0.3f * (float) seg.wide, 1, 0.42f + 0.3f * (float) seg.deep),
                            Finish.LIGHT, c, (float) (0.4 * on));
                    }
                }
            }
            case SWITCH -> stage.put("switch_lever", moved(at, 0.5, 0.75, 0).rotateZ(s.control >= 0.5 ? -0.45f : 0.45f));
            case BUTTON -> stage.put("button_cap", moved(at, 0.5, s.control >= 0.5 ? 0.22 : 0.5, 0));
            case SLIDE_SWITCH -> stage.put("slide_nub", moved(at, s.control >= 0.5 ? 1.375 : 0.625, 0.625, 0));
            // 270 degrees of travel, from the first end round to the other, whichever way the part lies
            case POT -> stage.put("pot_knob", moved(at, 1, 0.75, 0).rotateY((float) Math.toRadians(90 * p.dir() - 45 - 270 * s.control)));
            case KEY -> stage.put("key_lever", moved(at, 0.125, 1.25, 0).rotateZ(s.control >= 0.5 ? -0.2f : 0.05f), Finish.SOLID, 0xFFFFFF, 1);
            case TRIODE, PENTODE, THYRATRON -> {
                double h = p.kind() == Kind.PENTODE ? 4.25 : p.kind() == Kind.THYRATRON ? 3.75 : 3.5;
                if (lit > 0.02) {
                    shine(stage, "ember", moved(at, 0, 0.5, 0).scale(0.75f, 0.5f, 0.75f), HOT, 0.3 + 0.7 * lit);
                    light(stage, "haze", moved(at, 0, 0.5, 0).scale(1.4f, 1.1f, 1.4f), HOT, 0.35 * lit);
                }
                if (b > 0.02) {
                    double f = Math.min(1, b);
                    if (p.kind() == Kind.THYRATRON) { // the gas alight
                        light(stage, "haze", moved(at, 0, 0.5, 0).scale(1.4f, (float) h - 1, 1.4f), VIOLET, 0.9 * f);
                        pool(stage, at, 0, 0, 1.1, VIOLET, 0.45 * f);
                    } else { // the anode red hot
                        light(stage, "haze", moved(at, 0, 0.8, 0).scale(0.8f, (float) h - 1.76f, 0.6f), EMBER, f);
                    }
                }
                stage.put(name(p.kind()) + "_glass", at, Finish.GLASS, tint, 1);
            }
            case REGULATOR -> {
                if (lit > 0.01) {
                    light(stage, "haze", moved(at, 0.5, 0.5, 0).scale(1.1f, (float) (0.6 + 1.8 * Math.min(1, a + 0.2)), 1.1f), VIOLET, 0.55 + 0.4 * lit);
                    pool(stage, at, 0.5, 0, 1, VIOLET, 0.5 * lit);
                }
                stage.put("regulator_glass", at, Finish.GLASS, tint, 1);
            }
            case BARRETTER -> {
                if (lit > 0.02) {
                    light(stage, "haze", moved(at, 1, 0.7, 0).scale(0.95f, 1.9f, 0.35f), EMBER, lit);
                }
                stage.put("barretter_glass", at, Finish.GLASS, tint, 1);
            }
            case BULB -> {
                if (lit > 0.02) {
                    shine(stage, "ember", moved(at, 1, 1.2, 0).scale(1.1f, 0.8f, 0.8f), pale(WARM, 0.5 * lit), 0.3 + 0.7 * lit);
                    light(stage, "haze", moved(at, 1, 0.75, 0).scale(1.55f, 1.35f, 1.55f), WARM, 0.8 * lit);
                    pool(stage, at, 1, 0, 1.6, WARM, 0.8 * lit);
                }
                stage.put("bulb_glass", at, Finish.GLASS, tint, 1);
            }
            case NEON -> {
                // the glow clings to whichever electrode is the cathode
                for (int e = 0; e < 2; e++) {
                    double g = Math.min(1, e == 0 ? b : a);
                    if (g > 0.01) {
                        shine(stage, "ember", moved(at, e == 0 ? 0.2 : 0.8, 0.2, 0).scale(1, 0.7f, 0.75f), NEON, 0.45 + 0.55 * g);
                        pool(stage, at, e == 0 ? 0.2 : 0.8, 0, 0.75, NEON, 0.55 * g);
                    }
                }
                stage.put("neon_glass", at, Finish.GLASS, tint, 1);
            }
            case FUSE -> {
                stage.put(s.failed ? "fuse_blown" : "fuse_wire", at);
                stage.put("fuse_glass", at, Finish.GLASS, tint, 1);
            }
            case POLYFUSE -> {
                if (a > 0.5) {
                    pool(stage, at, 0.5, 0, 0.8, EMBER, 0.6); // tripped, it is hot
                }
            }
            case RELAY, RELAY_DPDT -> {
                String model = name(p.kind());
                stage.put(model + "_armature", moved(at, -1.0, 1.75, 0).rotateZ(a > 0.5 ? 0 : 0.13f).translate(1, 0, 0));
                stage.put(model + "_glass", at, Finish.GLASS, tint, 1);
            }
            case REDSTONE_RELAY -> {
                if (a > 0.5) {
                    pool(stage, at, 0.5, 0, 0.8, REDSTONE, 0.7);
                }
                stage.put("reed_relay_glass", at, Finish.GLASS, tint, 1);
            }
            case VOLTMETER, AMMETER, RF_AMMETER -> {
                double low = p.kind() == Kind.RF_AMMETER ? 0 : -0.05;
                double angle = Math.toRadians(-50 + 100 * Math.max(low, Math.min(1.08, s.failed ? 0 : s.a)));
                stage.put("meter_needle", moved(at, 1.7, 1.14, 0).rotateY((float) angle));
                stage.put("meter_glass", at, Finish.GLASS, tint, 1);
            }
            case DISPLAY -> stage.put("digit_" + Math.floorMod(Math.round(s.a), 10), moved(at, 0.375, 1.5, 0), Finish.SOLID, tint, 1);
            case SPEAKER -> stage.put("speaker_cone", moved(at, 1, 0.56 + (lit < 0.02 ? 0 : 0.07 * lit * shake), 0), Finish.SOLID, tint, 1);
            case VARCAP -> stage.put("varcap_rotor", moved(at, 1, 0, 0).rotateY((float) (Math.PI * s.control)));
            case COIL -> stage.put("coil_slider", moved(at, 0.25 + 1.5 * Math.max(0, Math.min(1, s.control)), 0, 0));
            case COUPLER -> stage.put("coupler_rotor", moved(at, 1, 0, 0.5).rotateY((float) (Math.PI * s.control)));
            case SPARK_GAP -> {
                if (a > 0.02) {
                    shine(stage, "ember", moved(at, 1, 1.35, 0).scale(0.8f, 0.6f, 0.5f), pale(VIOLET, 0.6), Math.min(1, 0.6 + a));
                    pool(stage, at, 1, 0, 1.4, VIOLET, Math.min(1, 0.5 + a));
                }
            }
            case COHERER -> {
                // down in any tick it struck: it strikes for milliseconds
                stage.put("coherer_hammer", moved(at, 0, a > 0 ? 0 : 0.2, 0));
                stage.put("coherer_glass", at, Finish.GLASS, tint, 1);
            }
            default -> {}
        }
    }

    private record Segment(String model, double x, double z, double wide, double deep) {}

    /** The bars of a digit, a to g then the point: see SEGMENTS in gen_board_parts.py. */
    private static final Segment[] SEGMENTS = {
        new Segment("segment_across", 1.75, 0.875, 1, 0), new Segment("segment_down", 2.875, 1.75, 0, 0.7),
        new Segment("segment_down", 2.875, 3.5, 0, 0.7), new Segment("segment_across", 1.75, 4.375, 1, 0),
        new Segment("segment_down", 0.625, 3.5, 0, 0.7), new Segment("segment_down", 0.625, 1.75, 0, 0.7),
        new Segment("segment_across", 1.75, 2.625, 1, 0), new Segment("segment_dot", 3.625, 4.375, 0, 0)};

    private static Matrix4f moved(Matrix4f at, double x, double y, double z) {
        return new Matrix4f(at).translate((float) x, (float) y, (float) z);
    }

    private static void shine(Stage stage, String model, Matrix4f at, int tint, double alpha) {
        stage.put(model, at, Finish.SHINING, tint, (float) Math.min(1, alpha));
    }

    private static void light(Stage stage, String model, Matrix4f at, int tint, double alpha) {
        stage.put(model, at, Finish.LIGHT, tint, (float) Math.min(1, alpha));
    }

    /** Light falling on the board round (x, z). */
    private static void pool(Stage stage, Matrix4f at, double x, double z, double size, int tint, double alpha) {
        light(stage, "glow", moved(at, x, 0.04, z).scale((float) size, 1, (float) size), tint, alpha);
    }

    /** The brightest of an RGB LED's three, 0 to 255. */
    private static int brightest(int packed) {
        return Math.max(bits(packed, 0, 8), Math.max(bits(packed, 8, 8), bits(packed, 16, 8)));
    }

    /** The colour an RGB LED's three add up to, at its brightest. */
    private static int mixed(int packed) {
        int top = Math.max(1, brightest(packed));
        return bits(packed, 0, 8) * 255 / top << 16 | bits(packed, 8, 8) * 255 / top << 8 | bits(packed, 16, 8) * 255 / top;
    }

    /** {@code bits} bits of a packed indicator (see Kind#showsPacked). */
    private static int bits(int packed, int from, int bits) {
        return packed >> from & (1 << bits) - 1;
    }

    /** A colour taken {@code f} of the way to white. */
    private static int pale(int c, double f) {
        return BoardSurface.mix(c, 0xFFFFFF, f);
    }
}
