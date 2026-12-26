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
package io.github.bernasdzn.voltaic.solver.board;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Inductor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.rf.Band;
import io.github.bernasdzn.voltaic.solver.rf.CarrierTracker;
import io.github.bernasdzn.voltaic.solver.rf.EnvCapacitor;
import io.github.bernasdzn.voltaic.solver.rf.EnvInductor;
import io.github.bernasdzn.voltaic.solver.rf.EnvQuartz;
import io.github.bernasdzn.voltaic.solver.rf.EnvResistor;
import io.github.bernasdzn.voltaic.solver.rf.EnvSource;
import io.github.bernasdzn.voltaic.solver.rf.StartupWatch;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;

/**
 * The carrier band of a board with radio parts: an in-phase and a quadrature node for
 * every baseband node, the parts' mirrors on them, the tracker that keeps the band's
 * reference on the board's carrier, and the noise every real circuit has.
 */
final class CarrierPlane {
    /**
     * Baseband copies of capacitors up to this size and inductors up to {@link #RF_INDUCTANCE}
     * step backward Euler: their resonance is radio frequency, which lives on the band.
     */
    static final double RF_CAPACITANCE = 10e-9;
    static final double RF_INDUCTANCE = 10e-3;
    /** Thermal-noise current injected at every node with an inductor on it, peak amps (starts oscillators). */
    static final double NOISE_CURRENT = 1e-11;

    final Circuit circuit;
    final Band band;
    /** Holds the steps short while an oscillator may be starting from noise. */
    final StartupWatch watch;
    final CarrierTracker tracker;
    private final Map<Integer, int[]> pairs = new HashMap<>();
    /** Mirrors that follow their baseband element's resistance, run after every sub-step. */
    final List<Runnable> syncs = new ArrayList<>();
    /** Nodes worth watching for the carrier: (i, q) pairs of nets with an inductor or a capacitor on them. */
    final List<int[]> tankNodes = new ArrayList<>();
    private final long seed;
    /** The mirror {@link #resistor} made last. */
    EnvResistor lastMirror;

    /**
     * Envelopes smaller than this (peak volts) are not carriers the tracker follows. Thermal
     * noise and atmospheric hiss sit at microvolts to tens of microvolts with a wandering
     * phase; chasing that walked a quiet receiver's reference from 600 kHz to 13 MHz, where
     * a start-up look (an eighth of a 13 MHz cycle per step, 32 of its cycles long) could no
     * longer see its own oscillation grow and the set never started. A carrier worth
     * following is millivolts: a running oscillator, or a station tuned in.
     */
    static final double TRACK_FLOOR = 1e-3;

    /** Volts of step error allowed on every node, on top of the relative part. */
    static final double ABS_TOLERANCE = 0.01;
    /** And the part of what it stands at: with half of this, a sender on its way took half as many steps again for nothing one hears. */
    static final double REL_TOLERANCE = 0.01;

    CarrierPlane(Circuit circuit, double frequency, long seed) {
        this.circuit = circuit;
        this.band = new Band(frequency);
        this.tracker = circuit.add(new CarrierTracker(circuit, band));
        tracker.setFloor(TRACK_FLOOR);
        this.seed = seed;
        circuit.setIntegration(Circuit.Integration.TRAPEZOIDAL);
        circuit.setStepTolerance(ABS_TOLERANCE, REL_TOLERANCE);
        // envelope nodes start at microvolts of noise and must grow from there: a node at
        // rest by the volts tolerance is not at rest on the band, so nothing is frozen
        circuit.setLatencyEnabled(false);
        watch = circuit.add(new StartupWatch(circuit, band, this::largestAmplitude, this::tankEnvelopes));
        circuit.addStepListener((t, dt) -> {
            for (Runnable r : syncs) {
                r.run();
            }
        });
    }

    /** The in-phase and quadrature nodes standing for baseband node {@code node}: {b, i, q}. */
    int[] of(int node) {
        if (node == Circuit.GROUND) {
            return new int[] {Circuit.GROUND, Circuit.GROUND, Circuit.GROUND};
        }
        int[] p = pairs.get(node);
        if (p == null) {
            p = new int[] {node, circuit.addNode(), circuit.addNode()};
            circuit.pairEnvelope(p[1], p[2]);
            pairs.put(node, p);
        }
        return p;
    }

    int[] inPhase(int... nodes) {
        int[] out = new int[nodes.length];
        for (int k = 0; k < nodes.length; k++) {
            out[k] = of(nodes[k])[1];
        }
        return out;
    }

    int[] quadrature(int... nodes) {
        int[] out = new int[nodes.length];
        for (int k = 0; k < nodes.length; k++) {
            out[k] = of(nodes[k])[2];
        }
        return out;
    }

    // ---- parts on both planes --------------------------------------------------------

    Resistor resistor(int a, int b, double r) {
        Resistor base = circuit.add(new Resistor(a, b, r));
        int[] pa = of(a), pb = of(b);
        EnvResistor env = circuit.add(new EnvResistor(pa[1], pb[1], pa[2], pb[2], r));
        syncs.add(() -> env.setResistance(Math.max(1e-6, base.resistance())));
        lastMirror = env;
        return base;
    }

    /** A mirror that follows {@code ohms} each sub-step (a lamp filament, a fuse link). */
    EnvResistor follow(int a, int b, DoubleSupplier ohms) {
        int[] pa = of(a), pb = of(b);
        EnvResistor env = circuit.add(new EnvResistor(pa[1], pb[1], pa[2], pb[2], Math.max(1e-6, ohms.getAsDouble())));
        syncs.add(() -> env.setResistance(Math.max(1e-6, Math.min(1e12, ohms.getAsDouble()))));
        return env;
    }

    Capacitor capacitor(int a, int b, double c, EnvCapacitor[] envOut) {
        Capacitor base = circuit.add(new Capacitor(a, b, c, 0, c <= RF_CAPACITANCE ? Boolean.FALSE : null));
        int[] pa = of(a), pb = of(b);
        EnvCapacitor env = circuit.add(new EnvCapacitor(pa[1], pb[1], pa[2], pb[2], c, band));
        if (envOut != null) {
            envOut[0] = env;
        }
        tank(pa);
        tank(pb);
        return base;
    }

    Inductor inductor(int a, int b, double l, EnvInductor[] envOut) {
        Inductor base = circuit.add(new Inductor(a, b, l, 0, l <= RF_INDUCTANCE ? Boolean.FALSE : null));
        int[] pa = of(a), pb = of(b);
        EnvInductor env = circuit.add(new EnvInductor(pa[1], pb[1], pa[2], pb[2], l, band));
        if (envOut != null) {
            envOut[0] = env;
        }
        tank(pa);
        tank(pb);
        noise(pa);
        noise(pb);
        return base;
    }

    private final java.util.Set<Integer> noisy = new java.util.HashSet<>();
    private final java.util.Set<Integer> tanks = new java.util.HashSet<>();

    void tank(int[] p) {
        if (p[1] != Circuit.GROUND && tanks.add(p[1])) {
            tankNodes.add(new int[] {p[1], p[2]});
        }
    }

    /** What a crystal's current meets outside it, roughly: 22 pF. */
    private static final double CRYSTAL_OHMS = 10e3;
    /** The nodes of the board's first quartz crystal; empty without one. */
    private final List<int[]> crystalNodes = new ArrayList<>();

    /**
     * A quartz crystal of {@code hertz} between two nodes: it decides the carrier, so the band's
     * reference follows the envelope on it, and nothing else on the board.
     */
    void crystal(double hertz, EnvQuartz arm, int[] pa, int[] pb) {
        if (!crystalNodes.isEmpty()) {
            return;
        }
        crystalNodes.add(new int[] {pa[1], pa[2]});
        crystalNodes.add(new int[] {pb[1], pb[2]});
        // (what rings is the current in the quartz: it shows growth long before the nodes, where the
        // same microvolts of noise come and go)
        watch.expectCrystal(() -> arm.currentAmplitude() * CRYSTAL_OHMS, () -> arm.envelope(CRYSTAL_OHMS));
        // its load can pull it a few hundredths of a percent, no more
        band.stayNear(hertz, hertz * 1e-3);
    }

    /** Thermal noise into a node: what starts an oscillator, and the hiss under a weak signal. */
    void noise(int[] p) {
        if (p[1] == Circuit.GROUND || !noisy.add(p[1])) {
            return;
        }
        double r = 1e6;
        long s = seed * 31 + p[1];
        circuit.add(new EnvSource(p[1], Circuit.GROUND, p[2], Circuit.GROUND, r)).setDrive((t, out) -> {
            out[0] = NOISE_CURRENT * r * Noise.smooth(s, t, 2e-4);
            out[1] = NOISE_CURRENT * r * Noise.smooth(s + 7919, t, 2e-4);
        });
    }

    /** A hand has turned something on the board: an oscillation may start, or go on at another frequency. */
    void changed() {
        watch.wake();
        tracker.settle();
    }

    /**
     * Between ticks: points the tracker at the strongest carrier on the board and moves the
     * band's reference onto it.
     */
    void retune() {
        int[] best = null;
        double bestAmp = 0;
        for (int[] n : crystalNodes.isEmpty() ? tankNodes : crystalNodes) {
            double a = Math.hypot(circuit.nodeVoltage(n[0]), circuit.nodeVoltage(n[1]));
            if (a > bestAmp) {
                bestAmp = a;
                best = n;
            }
        }
        tracker.retune(2);
        if (best != null) {
            tracker.setProbe(best[0], best[1]);
            tracker.setFloor(Math.max(TRACK_FLOOR, bestAmp * 0.01));
        }
        watch.tick();
    }

    /** The largest envelope on any tank node, peak volts. */
    double largestAmplitude() {
        return largest(tankNodes);
    }

    private double largest(List<int[]> nodes) {
        double best = 0;
        for (int[] n : nodes) {
            best = Math.max(best, Math.hypot(circuit.nodeVoltage(n[0]), circuit.nodeVoltage(n[1])));
        }
        return best;
    }

    /** Every tank node's (i, q) envelope, flattened. */
    double[] tankEnvelopes() {
        return envelopes(tankNodes);
    }

    private double[] envelopes(List<int[]> nodes) {
        double[] out = new double[2 * nodes.size()];
        for (int k = 0; k < nodes.size(); k++) {
            int[] n = nodes.get(k);
            out[2 * k] = circuit.nodeVoltage(n[0]);
            out[2 * k + 1] = circuit.nodeVoltage(n[1]);
        }
        return out;
    }

    /** The envelope amplitude at baseband node {@code node}, peak volts. */
    double amplitude(int node) {
        int[] p = of(node);
        return Math.hypot(circuit.nodeVoltage(p[1]), circuit.nodeVoltage(p[2]));
    }
}
