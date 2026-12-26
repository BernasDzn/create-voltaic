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

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.LedBank;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * A screen of coloured LEDs on the wires of a bus: a memory cell behind every LED and one chip that writes them (see
 * {@link BigDies#screen}). It listens at $8000 to $80FF.
 *
 * <p>A place on it holds one character of 8 by 8 pixels; a pixel is a red, a green and a blue LED, each at one of three
 * currents or off.
 */
public final class LedScreen implements BoardBus.Fitting {
    /** What of a bus it is on (see {@link #wires}). */
    public static final List<String> WIRES = BusPads.wires();
    /** Characters across and down one block of screen. */
    public static final int CHARACTERS = 16;
    /** Bytes a place takes: a byte of pixels a line, its lowest bit on the left, then the colours, ground and light. */
    public static final int PLACE = 9;
    /** The most blocks across and down. */
    public static final int MOST_ACROSS = 6, MOST_DOWN = 4;
    /** Characters in the memories from one row to the next. */
    public static final int ROW = 128;
    /** Amps of one LED at full brightness, at the volts the screen is made for. */
    private static final double FULL = 20e-6;
    /** What red, green and blue LEDs drop, volts. */
    private static final double[] DROPS = {1.9, 2.4, 2.9};

    private final int across, down;
    private final byte[] font;
    private final double[] drop = new double[9], amps = new double[9];
    /** LEDs lit, by colour (red, green, blue) and by current (a third, two thirds, all). */
    private final int[] lit = new int[9];
    /** The places as they were last counted. */
    private final byte[] shown;
    private byte[] cells;
    private LedBank bank;
    /**
     * Whether its LEDs are held off, as they are from when the power comes on until something is written to it. Else the noise in
     * its memory takes half of all the current it can, from a supply that is only just coming up.
     */
    private boolean dark;
    private final BitSet changed = new BitSet();
    /** The places as they stood at the last {@link #tick}, for whoever looks while the circuit runs, and what of them is news. */
    private final byte[] seen;
    private final BitSet news = new BitSet();
    private volatile float brightness;

    public LedScreen(int across, int down, byte[] font) {
        this.across = across;
        this.down = down;
        this.font = font;
        shown = new byte[places() * PLACE];
        seen = new byte[shown.length];
        for (int k = 0; k < 9; k++) {
            drop[k] = DROPS[k / 3];
            amps[k] = FULL * (k % 3 + 1) / 3;
        }
    }

    /** Characters across and down. */
    public int columns() {
        return across * CHARACTERS;
    }

    public int rows() {
        return down * CHARACTERS;
    }

    private int places() {
        return rows() * ROW;
    }

    @Override
    public List<String> wires() {
        return WIRES;
    }

    @Override
    public void build(Circuit c, ToIntFunction<String> wire, double supply) {
        int vcc = wire.applyAsInt("VCC");
        LogicIc ic = new LogicIc(c, vcc, Circuit.GROUND, supply);
        BigChips.Pads pads = BusPads.on(ic, this, wire);
        BigDies.Drawn die = BigDies.screen(rows());
        pads.port("sel", BusPads.page(ic, pads, 0));
        pads.port("last_col", number(ic, columns() - 1, 7));
        pads.port("last_row", number(ic, rows() - 1, 6));
        pads.in("d", false, "D0", "D1", "D2", "D3", "D4", "D5", "D6", "D7");
        BusPads.answer(ic, pads);
        Circuit.PlacedDie placed = c.addDie(die.die(), ic, vcc, pads.nodes(die));
        ic.inside = placed;
        System.arraycopy(font, 0, placed.memory(BigDies.FONT), 0, font.length);
        cells = placed.memory(BigDies.PIXELS);
        placed.whenWritten(BigDies.PIXELS, this::written);
        written(-2);
        bank = c.add(new LedBank(vcc, Circuit.GROUND, drop, amps, supply));
        c.add(new Capacitor(vcc, Circuit.GROUND, 100e-6 * across * down, 0));
    }

    private static int[] number(LogicIc ic, int value, int bits) {
        int[] n = new int[bits];
        for (int i = 0; i < bits; i++) {
            n[i] = (value >> i & 1) != 0 ? ic.vcc : ic.gnd;
        }
        return n;
    }

    /** The cells of place {@code at} were written (see {@link Circuit.PlacedDie#whenWritten} for what is below 0). */
    private void written(int at) {
        dark = at == -2;
        if (at < 0) {
            Arrays.fill(lit, 0);
            Arrays.fill(shown, (byte) 0);
            for (int i = 0; i < places(); i++) {
                show(i);
            }
            return;
        }
        show(at);
    }

    private void show(int at) {
        if (at % ROW >= columns()) {
            return;
        }
        count(shown, at, -1);
        System.arraycopy(cells, at * PLACE, shown, at * PLACE, PLACE);
        count(shown, at, 1);
        changed.set(at);
    }

    private void count(byte[] of, int at, int by) {
        int light = 0;
        for (int i = 0; i < 8; i++) {
            light += Integer.bitCount(of[at * PLACE + i] & 255);
        }
        int colours = of[at * PLACE + 8];
        count(colours & 15, by * light);
        count(colours >> 4 & 15, by * (64 - light));
    }

    /** {@code pixels} more of colour {@code c}: blue, green, red, bright from the lowest bit up. */
    private void count(int c, int pixels) {
        for (int rgb = 0; rgb < 3; rgb++) {
            int level = (c >> 2 - rgb & 1) * 2 + (c >> 3);
            if (level > 0) {
                lit[3 * rgb + level - 1] += pixels;
            }
        }
    }

    @Override
    public void tick(boolean on) {
        for (int k = 0; k < 9; k++) {
            bank.light(k, dark ? 0 : lit[k]);
        }
        brightness = on && !dark ? (float) (bank.each(5) / FULL) : 0;
        for (int at = changed.nextSetBit(0); at >= 0; at = changed.nextSetBit(at + 1)) {
            System.arraycopy(shown, at * PLACE, seen, at * PLACE, PLACE);
        }
        news.or(changed);
        changed.clear();
    }

    /** The characters on it, a line a row without the spaces at its end; '?' for a place that shows none of its font. */
    public String text() {
        java.util.Map<Long, Character> of = new java.util.HashMap<>();
        for (int c = 127; c >= ' '; c--) {
            of.put(pixels(font, 8 * c), (char) c);
        }
        StringBuilder out = new StringBuilder();
        for (int row = 0; row < rows(); row++) {
            StringBuilder line = new StringBuilder();
            for (int column = 0; column < columns(); column++) {
                line.append(of.getOrDefault(pixels(seen, (row * ROW + column) * PLACE), '?'));
            }
            out.append(line.toString().stripTrailing()).append('\n');
        }
        return out.toString();
    }

    private static long pixels(byte[] of, int at) {
        long p = 0;
        for (int i = 0; i < 8; i++) {
            p |= (of[at + i] & 255L) << 8 * i;
        }
        return p;
    }

    /** How bright its LEDs are, 1 as they are made to be. */
    public float brightness() {
        return brightness;
    }

    /** Amps through all its LEDs now. */
    public double amps() {
        return bank.current();
    }

    @Override
    public double watts() {
        return bank.current() * bank.voltageDiff();
    }

    /** The places that changed since the last call, by number: {@link #ROW} a row. */
    public BitSet takeChanged() {
        BitSet b = (BitSet) news.clone();
        news.clear();
        return b;
    }

    /** The {@link #PLACE} bytes of every place, {@link #ROW} places a row, as they were when the bus was last looked at. */
    public byte[] picture() {
        return seen;
    }
}
