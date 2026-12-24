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

import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.rf.Aerial;
import io.github.bernasdzn.voltaic.solver.rf.AerialGeometry;
import io.github.bernasdzn.voltaic.solver.rf.Band;
import io.github.bernasdzn.voltaic.solver.rf.RadioField;
import io.github.bernasdzn.voltaic.solver.rf.StartupWatch;
import java.util.ArrayList;
import java.util.List;

/**
 * The aerial of a radio board in the guide and what reaches it. The aerial is a real one, a
 * wire on a mast as a player would put up; the stations are what the page's {@code station}
 * lines say: a carrier's frequency and the volts it induces in that aerial.
 *
 * <p>In the world stations hear each other through {@link RadioField}. A page has one board
 * and no neighbours, so what it hears is written straight onto its aerial, by the field's own
 * rules: the band follows the station the board is tuned to, unless the board oscillates by
 * itself, and hears what lies within the field's window of it.
 */
final class Airwaves {
    /** The aerial: 11 m up a mast and 30 m along, on an earth stake in moist soil. */
    private static final AerialGeometry WIRE = AerialGeometry.fedAt(0, 1, 0, 0, 1e-3)
        .wire(0, 1, 0, 0, 12, 0).wire(0, 12, 0, 0, 12, 30).build();
    private static final double EARTH_OHMS = 25;
    private static final double EARTH_FARADS = 1e-6;
    /** How deep a tone swings the carrier it rides on. */
    private static final double DEPTH = 0.6;

    /** A station on the air. */
    static final class Station {
        double frequency;
        /** Peak volts its carrier induces in the aerial. */
        double volts;
        /** Hertz of the tone on it (0: a bare carrier). */
        double tone;
        boolean on = true;

        Station copy() {
            Station s = new Station();
            s.frequency = frequency;
            s.volts = volts;
            s.tone = tone;
            s.on = on;
            return s;
        }

        /** Its strength at {@code t} against its carrier's. */
        double envelope(double t) {
            return tone > 0 ? 1 + DEPTH * Math.sin(2 * Math.PI * tone * t) : 1;
        }
    }

    /** Reads {@code 610k 30m} or {@code 610k 30m tone 440}, and {@code off} after it for one that isn't sending yet. */
    static Station parse(String line) {
        boolean off = line.endsWith(" off");
        String[] w = (off ? line.substring(0, line.length() - 4).strip() : line).split("\\s+");
        if (w.length != 2 && !(w.length == 4 && w[2].equals("tone"))) {
            throw new GuideException("a station reads '610k 30m tone 440' (hertz, peak volts in the aerial)");
        }
        Station s = new Station();
        s.frequency = Bench.number(w[0]);
        s.volts = Bench.number(w[1]);
        s.on = !off;
        if (s.frequency < Band.MIN_FREQUENCY || s.frequency > Band.MAX_FREQUENCY) {
            throw new GuideException("no board can tune to " + w[0] + " Hz");
        }
        if (w.length == 4) {
            s.tone = Bench.number(w[3]);
        }
        return s;
    }

    final List<Station> stations = new ArrayList<>();
    private Board board;
    private Aerial aerial;
    private double matchedAt;
    /** What the board hears now: the stations within its window. */
    private List<Station> heard = List.of();

    Airwaves(List<Station> plan) {
        for (Station s : plan) {
            stations.add(s.copy());
        }
    }

    /** Puts up the aerial on {@code pin} of a new board. */
    void connect(Board b, int pin) {
        board = b;
        aerial = b.aerial(pin);
        matchedAt = Double.NaN;
        if (aerial != null) {
            aerial.setDrive(this::emf);
            tune();
        }
    }

    boolean connected() {
        return aerial != null;
    }

    /** Between advances: the aerial's impedance where the band is, and what the board hears. */
    void tune() {
        if (aerial == null) {
            return;
        }
        Band band = board.carrierBand();
        double now = board.circuit().time();
        double natural = board.naturalFrequency();
        Station best = null;
        double most = 0;
        double inWindow = 0;
        for (Station s : stations) {
            double weight = s.on ? s.volts * RadioField.pick(s.frequency, natural) : 0;
            if (Math.abs(s.frequency - band.frequency()) <= RadioField.WINDOW) {
                inWindow = Math.max(inWindow, weight);
            }
            if (weight > most) {
                most = weight;
                best = s;
            }
        }
        double own = board.largestCarrier();
        boolean oscillating = own >= StartupWatch.RUNNING && own > 10 * inWindow;
        if (best != null && !oscillating && Math.abs(best.frequency - band.frequency()) > RadioField.WINDOW
            && most > 2 * inWindow) {
            band.setFrequency(best.frequency, now);
        }
        double f = band.frequency();
        if (!(Math.abs(f - matchedAt) <= 0.005 * f)) {
            aerial.setImpedance(WIRE.inductance(), WIRE.capacitance(), WIRE.radiationResistance(f),
                WIRE.wireResistance(f) + EARTH_OHMS, EARTH_FARADS);
            matchedAt = f;
        }
        List<Station> near = new ArrayList<>();
        double follow = Double.POSITIVE_INFINITY;
        for (Station s : stations) {
            double off = Math.abs(s.frequency - f);
            if (!s.on || s.volts <= 0 || off > RadioField.WINDOW) {
                continue;
            }
            near.add(s);
            follow = Math.min(follow, 1 / (16 * Math.max(off, s.tone)));
        }
        heard = near;
        aerial.followWithin(follow);
    }

    private void emf(double t, double[] out) {
        double re = 0, im = 0;
        double phase = board.carrierBand().phase(t);
        for (Station s : heard) {
            double angle = Math.IEEEremainder(2 * Math.PI * s.frequency * t - phase, 2 * Math.PI);
            double e = s.volts * s.envelope(t);
            re += e * Math.cos(angle);
            im += e * Math.sin(angle);
        }
        out[0] = re;
        out[1] = im;
    }

    /** The current in the aerial, amps RMS. */
    double amps() {
        return aerial == null ? 0 : Math.hypot(aerial.currentI(), aerial.currentQ()) / Math.sqrt(2);
    }

    /** What the aerial radiates, watts. */
    double watts() {
        return aerial == null ? 0 : aerial.radiatedPower();
    }
}
