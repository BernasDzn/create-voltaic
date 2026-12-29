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
package io.github.bernasdzn.voltaic.solver.rf;

import io.github.bernasdzn.voltaic.solver.Circuit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;

/**
 * Radio between aerials: every aerial's current reaches every other aerial, as the
 * coupling of their shapes says ({@link AerialGeometry#mutual}). Waves travel instantly
 * and nothing in the world absorbs or reflects them (the radio plan's "vacuum"); each
 * station sits over its own flat, perfect earth.
 *
 * <p>Boards run on their own threads, so stations swap what their aerials carried once a
 * game tick ({@link #exchange}), as boards swap pin voltages with the grid: each receiving
 * aerial plays back, over the next tick, the EMF the other aerials' currents of the last
 * tick induce in it, one tick late.
 *
 * <p>A board's band can hold only carriers near its reference, so each receiver takes the
 * carriers within {@link #WINDOW} Hz of it. The reference goes to the station the board
 * is tuned to: the strongest carrier, weighed by how near it lies to the board's own
 * resonance. Carriers further off are left out; a real receiver's tuned circuits would
 * have attenuated them heavily anyway.
 *
 * <p>Atmospheric noise reaches every aerial: a hiss in proportion to its effective height,
 * strongest at low frequencies, with now and then the crackle of a distant lightning flash.
 */
public final class RadioField {
    /** Hz either side of a receiver's reference it takes carriers from. */
    public static final double WINDOW = 3000;
    /** Sub-steps a receiver takes per cycle of the beat between a carrier it hears and its own band. */
    static final int BEAT_POINTS = 16;
    /** Seconds a step of a receiver may last while it hears sound: a loudspeaker's sample. */
    static final double SOUND_STEP = 1.0 / 8000;
    /** What sound changes a carrier by at least, as a part of it. */
    static final double FAINT_SOUND = 2e-3;
    /** Q of the selectivity used to pick a receiver's station. */
    private static final double PICK_Q = 30;
    /**
     * A station favoured less than this, some 30 % off a receiver's tune, isn't there for it. Else one next door on another
     * wave would take the band over whenever the receiver's own station is silent, and keep it while that one calls.
     */
    private static final double FAR_OFF = 0.07;
    /** Atmospheric noise field at 1 MHz, V/m (peak, over a few kHz). */
    public static final double NOISE_FIELD = 15e-6;

    /** How far the crackle of an ordinary flash, over the horizon, rises out of the hiss. */
    private static final double FAR_FLASH = 25;
    /** The same for one of 30 kA overhead: drowns whatever a set is listening to for a moment. */
    private static final double NEAR_FLASH = 500;
    private double flashGain;
    private int flashTicks;

    /** Lightning of {@code amps} strikes close by, {@code strokes} times in as many ticks: every set crackles with it. */
    public void flash(double amps, int strokes) {
        flashGain = NEAR_FLASH * amps / 30e3;
        flashTicks = Math.max(1, strokes);
    }

    /** A board's aerial in the field. */
    public final class Station {
        final Circuit circuit;
        final Band band;
        final Aerial aerial;
        final AerialRecorder recorder;
        final DoubleSupplier naturalFrequency;
        final DoubleSupplier ownAmplitude;
        final long seed;
        AerialGeometry geometry;
        double earthResistance = 100;
        double earthCapacitance = 30e-12;
        double impedanceFrequency = Double.NaN;
        CarrierRecord record;
        double noiseHeight;
        /** What it hears this tick: the carriers in its window. */
        Source[] sources = new Source[0];
        double tickStartBoard;
        double tickStartGame;
        double tickStartPhase;
        double noise;
        double crackleAt = Double.NaN;
        /** How far that crackle rises out of the hiss. */
        double crackleGain = FAR_FLASH;
        int pin = -1;
        double lastEmf;
        /** Game time less board time when it first listened (see {@link RadioField#listen}). */
        double firstOffset = Double.NaN;
        /** Whether it goes by {@link RadioField#stepTime} instead of the game's time. */
        boolean inStep;
        /** Whether its board is still at work on the last tick it was given. */
        boolean busy;
        /** When its record ended, by its own clock. */
        double recordedTo;
        /** Where this tick's playback jumps, circuit times. */
        double[] breaks = new double[16];

        Station(Circuit circuit, Band band, Aerial aerial, long seed, DoubleSupplier natural, DoubleSupplier own) {
            this.circuit = circuit;
            this.band = band;
            this.aerial = aerial;
            this.seed = seed;
            this.naturalFrequency = natural;
            this.ownAmplitude = own;
            this.recorder = new AerialRecorder(circuit, band, aerial);
            aerial.setDrive(this::emf);
        }

        /** The aerial's shape (null: no wire on the post) and its earth. */
        public void setGeometry(AerialGeometry g, double earthOhms, double earthFarads) {
            if (g != geometry || earthOhms != earthResistance || earthFarads != earthCapacitance) {
                geometry = g;
                earthResistance = earthOhms;
                earthCapacitance = earthFarads;
                impedanceFrequency = Double.NaN;
                version++;
            }
        }

        /**
         * Says whether its board is one of those that all cover a tick together, however long that takes (computers that
         * talk by radio), and whether that tick isn't over yet. Those go by a clock of their own, which stands still
         * meanwhile; so what one of them sends, the others hear at the pace it was sent at.
         */
        public void keepStep(boolean inStep, boolean busy) {
            this.inStep = inStep;
            this.busy = inStep && busy;
        }

        /** Tags it with the board pin it sits on (for whoever made it). */
        public Station at(int pin) {
            this.pin = pin;
            return this;
        }

        public int pin() {
            return pin;
        }

        /** Whether there is a wire on its aerial post. */
        public boolean hasAerial() {
            return geometry != null;
        }

        /** Resistance of its earth, ohms. */
        public double earthOhms() {
            return earthResistance;
        }

        /** What its aerial radiates now, watts. Between advances only. */
        public double radiatedWatts() {
            return geometry == null ? 0 : aerial.radiatedPower();
        }

        /** Peak EMF the carrier of {@code other} induces in its aerial this tick, V; 0 if it doesn't hear that one. */
        public double emfOf(Station other) {
            for (Source s : sources) {
                if (s.record == other.record) {
                    return s.emf;
                }
            }
            return 0;
        }

        /** Peak EMF it heard at the start of this tick, V. */
        public double lastEmf() {
            return lastEmf;
        }

        public AerialGeometry geometry() {
            return geometry;
        }

        /** The last tick's record of its own current. */
        public CarrierRecord record() {
            return record;
        }

        /** Carriers it is hearing this tick. */
        public int hearing() {
            return sources.length;
        }

        /** The EMF it hears now, peak volts (for tests and meters). */
        public double emfNow() {
            double[] o = new double[2];
            emf(circuit.time(), o);
            return Math.hypot(o[0], o[1]);
        }

        /** The EMF it hears at board time t: the drive of its aerial. */
        private void emf(double t, double[] out) {
            double re = 0, im = 0;
            double game = tickStartGame + (t - tickStartBoard);
            double bandTurn = band.phase(t) - tickStartPhase;
            double[] i = scratch;
            for (Source s : sources) {
                s.record.at(game - s.lag, i);
                if (i[0] == 0 && i[1] == 0) {
                    continue;
                }
                double ang = s.phase0 + 2 * Math.PI * s.record.frequency() * (t - tickStartBoard) - bandTurn;
                double c = Math.cos(ang), sn = Math.sin(ang);
                // Z I
                double zr = s.zr * i[0] - s.zi * i[1], zi = s.zr * i[1] + s.zi * i[0];
                re += zr * c - zi * sn;
                im += zr * sn + zi * c;
            }
            if (noise > 0) {
                double n = noise * crackle(game);
                re += n * smooth(seed, game);
                im += n * smooth(seed + 7919, game);
            }
            out[0] = re;
            out[1] = im;
        }

        private final double[] scratch = new double[2];
        /** Counts up as the geometry changes. */
        long version;
        /** Its own number in this field. */
        final long id = nextId++;

        private double crackle(double game) {
            if (Double.isNaN(crackleAt) || game < crackleAt) {
                return 1;
            }
            double age = game - crackleAt;
            return 1 + crackleGain * Math.exp(-age / 1.5e-3);
        }
    }

    /** A carrier a station hears this tick. */
    static final class Source {
        final CarrierRecord record;
        final double zr, zi;
        final double phase0;
        final double lag;
        /** Peak EMF it induces, volts. */
        final double emf;

        Source(CarrierRecord record, double zr, double zi, double phase0, double lag, double emf) {
            this.record = record;
            this.emf = emf;
            this.zr = zr;
            this.zi = zi;
            this.phase0 = phase0;
            this.lag = lag;
        }
    }

    private final List<Station> stations = new ArrayList<>();
    private final int[] jumpScratch = new int[AerialRecorder.RATE];
    /** The coupling from one station's aerial into another's, and what it was worked out for. */
    private record Mutual(Station from, Station to, long fromVersion, long toVersion, double frequency, double[] ohms) {}

    private final Map<Long, Mutual> mutuals = new HashMap<>();
    private long nextId;
    private long tick;
    /** The time by the clock of the stations that keep step: the game's, less what they have fallen behind. */
    private double stepTime = Double.NaN;

    /**
     * Adds a board's aerial. {@code natural}: the frequency the board is tuned to now (its
     * tank's resonance), or NaN; {@code own}: the largest carrier on the board, peak volts.
     */
    public Station add(Circuit circuit, Band band, Aerial aerial, long seed, DoubleSupplier natural, DoubleSupplier own) {
        Station s = new Station(circuit, band, aerial, seed, natural, own);
        stations.add(s);
        return s;
    }

    public void remove(Station s) {
        stations.remove(s);
        mutuals.values().removeIf(m -> m.from == s || m.to == s);
        s.aerial.clearDrive();
    }

    public List<Station> stations() {
        return java.util.Collections.unmodifiableList(stations);
    }

    /**
     * Once a game tick, while no board runs: takes every station's record of the tick
     * that ended at game time {@code end} (lasting {@code tickLength}), and sets what each
     * will hear over the next one.
     */
    public void exchange(double end, double tickLength) {
        tick++;
        boolean some = false, over = true;
        for (Station s : stations) {
            some |= s.inStep;
            over &= !s.busy;
        }
        if (!some || Double.isNaN(stepTime)) {
            stepTime = end;
        } else if (over) {
            stepTime += tickLength;
        }
        for (Station s : stations) {
            if (s.busy) {
                continue;
            }
            s.recordedTo = s.inStep ? stepTime : end;
            s.record = s.recorder.publish(s.recordedTo, tickLength);
            double f = s.band.frequency();
            if (s.geometry == null) {
                s.aerial.setImpedance(1e-9, 1e-15, 0, 1e6, 1e-15); // a bare post: nothing there
                s.noiseHeight = 0;
                s.impedanceFrequency = f;
            } else if (!(Math.abs(f - s.impedanceFrequency) <= 0.005 * f)) {
                AerialGeometry g = s.geometry;
                s.aerial.setImpedance(g.inductance(), g.capacitance(), g.radiationResistance(f),
                    g.wireResistance(f) + s.earthResistance, s.earthCapacitance);
                s.noiseHeight = g.effectiveHeight(f);
                s.impedanceFrequency = f;
            }
        }
        for (Station r : stations) {
            if (!r.busy) {
                listen(r, r.recordedTo, tickLength);
            }
        }
        flashTicks = Math.max(0, flashTicks - 1);
    }

    private void listen(Station r, double end, double tickLength) {
        r.tickStartBoard = r.circuit.time();
        r.tickStartGame = end;
        r.tickStartPhase = r.band.phase(r.tickStartBoard);
        if (r.geometry == null) {
            r.sources = new Source[0];
            r.noise = 0;
            r.lastEmf = 0;
            r.aerial.followWithin(Double.POSITIVE_INFINITY);
            r.aerial.breakAt(r.breaks, 0);
            return;
        }
        // what reaches it, and how strongly
        double natural = r.naturalFrequency.getAsDouble();
        List<double[]> heard = new ArrayList<>(); // {station index, |E|, zr, zi}
        for (int j = 0; j < stations.size(); j++) {
            Station x = stations.get(j);
            if (x == r || x.geometry == null || x.record == null || x.record.silent()) {
                continue;
            }
            if (pick(x.record.frequency(), natural) < FAR_OFF) {
                continue;
            }
            double[] z = mutual(x, r, x.record.frequency());
            double e = Math.hypot(z[0], z[1]) * x.record.peak();
            heard.add(new double[] {j, e, z[0], z[1]});
        }
        double f = r.band.frequency();
        double fNoise = Math.max(Band.MIN_FREQUENCY, f);
        r.noise = NOISE_FIELD * Math.pow(1e6 / fNoise, 1.5) * r.noiseHeight;
        if (!Double.isNaN(r.crackleAt) && end - r.crackleAt > 0.02) {
            r.crackleAt = Double.NaN;
        }
        if (flashTicks > 0) {
            // the same instant for everyone: this one is close
            r.crackleAt = end + (hash(41, tick) & 1023) / 1024.0 * tickLength;
            r.crackleGain = flashGain;
        } else if (Double.isNaN(r.crackleAt) && hash(r.seed, tick) % 7 == 0) {
            r.crackleGain = FAR_FLASH;
            r.crackleAt = end + (hash(r.seed + 1, tick) & 1023) / 1024.0 * tickLength;
        }
        // retune a receiver onto the station it is tuned to, unless it carries its own oscillation
        double inWindow = 0, best = 0;
        double bestF = f;
        for (double[] h : heard) {
            double fj = stations.get((int) h[0]).record.frequency();
            double weight = h[1] * pick(fj, natural);
            if (Math.abs(fj - f) <= WINDOW) {
                inWindow = Math.max(inWindow, weight);
            }
            if (weight > best && r.band.reaches(fj)) {
                best = weight;
                bestF = fj;
            }
        }
        boolean oscillating = r.ownAmplitude.getAsDouble() >= StartupWatch.RUNNING
            && r.ownAmplitude.getAsDouble() > 10 * Math.max(inWindow, r.noise);
        if (!oscillating && Math.abs(bestF - f) > WINDOW && best > 2 * inWindow) {
            r.band.setFrequency(bestF, r.tickStartBoard);
            f = r.band.frequency();
            r.tickStartPhase = r.band.phase(r.tickStartBoard);
        }
        if (Double.isNaN(r.firstOffset)) {
            r.firstOffset = end - r.tickStartBoard;
        }
        double missed = end - r.tickStartBoard - r.firstOffset;
        List<Source> sources = new ArrayList<>();
        for (double[] h : heard) {
            Station x = stations.get((int) h[0]);
            CarrierRecord rec = x.record;
            if (Math.abs(rec.frequency() - f) > WINDOW) {
                continue;
            }
            // playing back the last tick: the envelope from T - tick, the carrier's phase at T
            // (a constant turn of 2 pi f tick, which nothing can tell from the delay), written
            // in the receiver's frame: angle = 2 pi f (T - start) - phase_r(t)
            // less the game time this board has missed (fallen behind) since it first listened:
            // it hears each tick from where the game is, so past a tick it covered only in part
            // the carrier would come back turned by 2 pi f times what it missed, a jump on the
            // tank every tick (records join seamlessly in game time, see AerialRecorder)
            double phase0 = Math.IEEEremainder(2 * Math.PI * rec.frequency() * (end - rec.start() - missed)
                - r.tickStartPhase, 2 * Math.PI);
            sources.add(new Source(rec, h[2], h[3], phase0, tickLength + end - x.recordedTo, h[1]));
        }
        r.sources = sources.toArray(new Source[0]);
        // step often enough to follow what it hears: BEAT_POINTS times a cycle of a carrier's
        // offset from the band, once for each sample of the sound that rides on it, and a step
        // landing where each jump in a record starts (a key closing, a spark's burst), so
        // none is stepped over; between them the step control follows the envelope as it does
        // any other waveform
        // A carrier fainter than the atmospheric hiss on this aerial is lost in it: it still
        // plays, but sets no pace (a transmitter or a receiver hearing the faint oscillation
        // of every regenerative set around it stepped to each one's beat for nothing)
        double follow = Double.POSITIVE_INFINITY;
        int nb = 0;
        for (Source src : r.sources) {
            if (src.emf < r.noise) {
                continue;
            }
            CarrierRecord rec = src.record;
            int jumps = rec.jumps(jumpScratch);
            for (int k = 0; k < jumps; k++) {
                // where it starts: from there the steps grow from microseconds, so none of it is passed over, and a computer
                // that keys a carrier does so a thousand times a second
                if (k == 0 || jumpScratch[k - 1] != jumpScratch[k] - 1) {
                    int m = jumpScratch[k] - 1;
                    // sample m plays at game time start + m dt + lag
                    double t = r.tickStartBoard + rec.start() + m * rec.dt() + src.lag - r.tickStartGame;
                    if (t > r.tickStartBoard && t < r.tickStartBoard + 2 * tickLength) {
                        if (nb == r.breaks.length) {
                            r.breaks = java.util.Arrays.copyOf(r.breaks, 2 * nb);
                        }
                        r.breaks[nb++] = t;
                    }
                }
            }
            if (rec.sounds(rec.peak() * Math.max(FAINT_SOUND, r.noise / src.emf))) {
                follow = Math.min(follow, SOUND_STEP);
            }
            double beat = Math.abs(rec.frequency() - f);
            if (beat > 0) {
                follow = Math.min(follow, Math.max(1.0 / AerialRecorder.RATE, 1 / (BEAT_POINTS * beat)));
            }
        }
        java.util.Arrays.sort(r.breaks, 0, nb);
        r.aerial.breakAt(r.breaks, nb);
        r.aerial.followWithin(follow);
        r.lastEmf = r.emfNow();
    }

    /** How a tuned circuit at {@code natural} Hz favours {@code f} Hz (1 on tune). */
    public static double pick(double f, double natural) {
        if (!(natural > 0)) {
            return 1;
        }
        double x = PICK_Q * (f / natural - natural / f);
        return 1 / Math.sqrt(1 + x * x);
    }

    /** Share of critical coupling the exchange lets a pair of aerials reach (see {@link #mutual}). */
    static final double CRITICAL_SHARE = 0.5;

    /** The aerial's own series resistance at f: radiation, wire and earth, ohms. */
    private static double seriesResistance(Station s, double f) {
        return Math.max(1e-3, s.geometry.radiationResistance(f) + s.geometry.wireResistance(f) + s.earthResistance);
    }

    /** Mutual impedance from x to r at f, cached until either moves or f drifts. */
    private double[] mutual(Station x, Station r, double f) {
        long key = x.id << 32 | r.id;
        Mutual c = mutuals.get(key);
        if (c != null && c.fromVersion == x.version && c.toVersion == r.version
            && Math.abs(c.frequency - f) <= 0.002 * f) {
            return c.ohms;
        }
        double[] z = AerialGeometry.mutual(x.geometry, r.geometry, f);
        // Past critical coupling (|Zm|^2 = Rx Rr, two masts a few blocks apart) the pair is one
        // system: the receiver loads the sender, which then gives it no more than critical
        // coupling would. Played back a tick late, as here, that load is missing, and each
        // aerial's echo of the other's current came back stronger every tick until both
        // valves were driven to destruction. So the coupling saturates smoothly at
        // CRITICAL_SHARE of critical: untouched when weak (any mast more than about 15 blocks
        // off at 1 MHz), a round trip always weaker than what went out.
        double m2 = z[0] * z[0] + z[1] * z[1];
        double bound = CRITICAL_SHARE * seriesResistance(x, f) * seriesResistance(r, f);
        double k = 1 / Math.sqrt(1 + m2 / bound);
        z = new double[] {z[0] * k, z[1] * k};
        mutuals.put(key, new Mutual(x, r, x.version, r.version, f, z));
        return z;
    }

    // ---- noise -----------------------------------------------------------------------

    private static long hash(long seed, long k) {
        long h = seed * 0x9E3779B97F4A7C15L + k * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        return h & Long.MAX_VALUE;
    }

    private static double value(long seed, long k) {
        return (hash(seed, k) % 2_000_001) / 1_000_000.0 - 1;
    }

    /** Smooth noise of about 4 kHz bandwidth, between -1 and 1, at game time t. */
    static double smooth(long seed, double t) {
        double x = t / 1.25e-4;
        double fl = Math.floor(x);
        long k = (long) fl;
        double w = x - fl;
        w = w * w * (3 - 2 * w);
        return value(seed, k) + (value(seed, k + 1) - value(seed, k)) * w;
    }
}
