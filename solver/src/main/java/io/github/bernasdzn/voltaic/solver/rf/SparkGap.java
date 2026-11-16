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
import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import java.util.ArrayList;
import java.util.List;

/**
 * A spark gap: open until the voltage across it reaches its sparking voltage, then an arc
 * of a few ohms until the current through it falls below what keeps the arc alight.
 *
 * <p>On a board with a carrier band the gap's whole point is the jump: a tank capacitor
 * charged slowly to thousands of volts discharges through the gap and the tank coil as a
 * train of radio-frequency oscillations dying away. The baseband can't carry that ringing
 * (its copies of radio-sized parts are damped on purpose), so when the gap fires the
 * charge on each tank capacitor is moved into the band: its baseband voltage goes to zero
 * and its envelope takes the same instantaneous voltage at the carrier's phase, with the
 * current unchanged. For the linear tank that is exact; the ring-down that follows (through
 * the arc, the aerial's radiation and the coil's losses) is solved like any other. When the
 * arc goes out, whatever voltage the tank holds at that instant goes back to the baseband.
 */
public final class SparkGap extends Element implements Circuit.StepListener {
    /** Resistance of the arc. */
    public static final double ARC_OHMS = 25;
    /** Resistance of the open gap (air, a little leakage). */
    /** Relative step tolerance on a board with a spark gap (others use 0.005). */
    public static final double STEP_TOLERANCE = 0.02;
    public static final double OPEN_OHMS = 1e11;
    /**
     * Capacitance between the balls. At radio frequency the open gap is that much
     * reactance; the band takes it as a resistance of the same size, which carries the
     * coil's last current when the arc goes out without ringing with it.
     */
    public static final double SELF_FARADS = 10e-12;
    /** Below this current the arc goes out. */
    public static final double HOLD_AMPS = 0.05;
    /** The shortest an arc lasts once struck. */
    static final double MIN_ARC_SECONDS = 2e-7;

    private final Circuit circuit;
    private final Resistor base;
    private final EnvResistor env;
    private final Band band;
    private final double sparkVolts;
    private final int nodeA;
    private final int nodeB;
    private final List<Capacitor> tankBase = new ArrayList<>();
    private final List<EnvCapacitor> tankEnv = new ArrayList<>();
    private final List<int[]> tankNodes = new ArrayList<>();
    /** The tank's coils, as edges {a, b} with what adds envelope current to each (a to b). */
    private final List<int[]> coilNodes = new ArrayList<>();
    private final List<CurrentAdder> coilAdders = new ArrayList<>();
    private final List<java.util.function.DoubleSupplier> coilInductances = new ArrayList<>();

    /** Adds envelope current (a to b) to a coil or winding. */
    @FunctionalInterface
    public interface CurrentAdder {
        void add(double inPhase, double quadrature);
    }
    private Runnable onStrike = () -> {};
    private boolean arcing;
    private double struck;
    private long sparks;
    private double lastSpark = Double.NEGATIVE_INFINITY;

    /**
     * {@code base}: the gap's baseband resistor (made open); {@code env}, {@code band}: its
     * envelope mirror and the board's band, or null without a band.
     */
    public SparkGap(Circuit circuit, Resistor base, EnvResistor env, Band band, double sparkVolts, int nodeA,
                    int nodeB) {
        super();
        this.circuit = circuit;
        this.nodeA = nodeA;
        this.nodeB = nodeB;
        this.base = base;
        this.env = env;
        this.band = band;
        this.sparkVolts = sparkVolts;
        base.setResistance(OPEN_OHMS);
        if (env != null) {
            env.setResistance(openEnvelopeOhms());
        }
        circuit.addStepListener(this);
    }

    /**
     * A capacitor of the tank the gap discharges, both planes (env null without a band),
     * between nodes a and b (the circuit's baseband nodes, its own orientation).
     */
    public void addTankCapacitor(Capacitor c, EnvCapacitor e, int a, int b) {
        tankBase.add(c);
        tankEnv.add(e);
        tankNodes.add(new int[] {a, b});
    }

    /** A coil or winding of the tank, between baseband nodes a and b, and how to add current to it. */
    public void addTankCoil(int a, int b, java.util.function.DoubleSupplier inductance, CurrentAdder adder) {
        coilNodes.add(new int[] {a, b});
        coilInductances.add(inductance);
        coilAdders.add(adder);
    }

    /** Called at every spark (the board's start-up watch stands down: a spark is not an oscillator starting). */
    public void setOnStrike(Runnable r) {
        onStrike = r;
    }

    /** Peak voltage across the gap now: baseband plus the carrier's envelope. */
    public double voltage() {
        double v = Math.abs(base.voltageDiff());
        if (env != null) {
            v += env.currentAmplitude() * env.resistance();
        }
        return v;
    }

    /** Peak current through it now. */
    public double currentPeak() {
        double i = Math.abs(base.current());
        if (env != null) {
            i += env.currentAmplitude();
        }
        return i;
    }

    public boolean arcing() {
        return arcing;
    }

    /** Sparks struck since it was made. */
    public long sparks() {
        return sparks;
    }

    /** Circuit time of the last spark. */
    public double lastSpark() {
        return lastSpark;
    }

    @Override
    public void stepped(double time, double dt) {
        if (!arcing) {
            if (voltage() >= sparkVolts) {
                strike(time);
            }
        } else if (time - struck >= MIN_ARC_SECONDS && currentPeak() < HOLD_AMPS) {
            quench(time);
        }
    }

    private void strike(double time) {
        arcing = true;
        struck = time;
        lastSpark = time;
        sparks++;
        base.setResistance(ARC_OHMS);
        if (env != null) {
            env.setResistance(ARC_OHMS);
            double phi = band.phase(time);
            double c = Math.cos(phi), s = Math.sin(phi);
            java.util.Map<Integer, double[]> inject = new java.util.HashMap<>();
            double capEnergy = 0;
            for (int k = 0; k < tankBase.size(); k++) {
                EnvCapacitor e = tankEnv.get(k);
                if (e == null) {
                    continue;
                }
                double v = tankBase.get(k).voltageDiff();
                // real = i cos(phi) - q sin(phi): adding (v cos, -v sin) adds v now
                e.setEnvelope(e.voltageI() + v * c, e.voltageQ() - v * s);
                tankBase.get(k).setVoltage(0);
                // as the ringing it now is, the capacitor carries j omega C dV (a to b), real part
                // zero now; omega comes after, from the tank's own resonance
                double ir = e.capacitance() * v * s, iq = e.capacitance() * v * c;
                capEnergy += e.capacitance() * v * v;
                int[] n = tankNodes.get(k);
                inject.computeIfAbsent(n[0], x -> new double[2]);
                inject.computeIfAbsent(n[1], x -> new double[2]);
                inject.get(n[0])[0] -= ir;
                inject.get(n[0])[1] -= iq;
                inject.get(n[1])[0] += ir;
                inject.get(n[1])[1] += iq;
            }
            double[][] flow = coilFlows(inject);
            // the tank rings at its own frequency (Rayleigh: peak energies in C and L equal), not
            // the band's: a current for another frequency would also start the band's mirror mode
            double lEnergy = 0;
            for (int k = 0; k < flow.length; k++) {
                lEnergy += coilInductances.get(k).getAsDouble() * (flow[k][0] * flow[k][0] + flow[k][1] * flow[k][1]);
            }
            double w = lEnergy > 0 ? Math.sqrt(capEnergy / lEnergy) : band.omega();
            for (int k = 0; k < flow.length; k++) {
                if (flow[k][0] != 0 || flow[k][1] != 0) {
                    coilAdders.get(k).add(w * flow[k][0], w * flow[k][1]);
                }
            }
        }
        onStrike.run();
        circuit.discontinuity();
    }

    /**
     * The currents (per unit omega) the capacitors' new ringing draws through the tank's
     * coils, so the
     * band holds one clean oscillation (with the coils at zero the band would also hold
     * its mirror image at minus twice the carrier, which takes the steps down to
     * nanoseconds and loses half the energy as it is damped). The currents follow
     * Kirchhoff's law over a spanning tree of the coils and the arc.
     */
    private double[][] coilFlows(java.util.Map<Integer, double[]> inject) {
        double[][] flows = new double[coilNodes.size()][2];
        // edges: the coils, then the arc (no state of its own)
        java.util.Map<Integer, List<int[]>> adj = new java.util.HashMap<>();
        int coils = coilNodes.size();
        for (int k = 0; k <= coils; k++) {
            int[] n = k < coils ? coilNodes.get(k) : new int[] {nodeA, nodeB};
            adj.computeIfAbsent(n[0], x -> new ArrayList<>()).add(new int[] {n[1], k, 1});
            adj.computeIfAbsent(n[1], x -> new ArrayList<>()).add(new int[] {n[0], k, -1});
        }
        // breadth first from the gap: parent edge of each node, then children before parents
        java.util.Map<Integer, int[]> parent = new java.util.HashMap<>();
        List<Integer> order = new ArrayList<>();
        java.util.ArrayDeque<Integer> todo = new java.util.ArrayDeque<>();
        parent.put(nodeA, null);
        todo.add(nodeA);
        while (!todo.isEmpty()) {
            int x = todo.poll();
            order.add(x);
            for (int[] e : adj.getOrDefault(x, List.of())) {
                if (!parent.containsKey(e[0])) {
                    parent.put(e[0], new int[] {x, e[1], e[2]});
                    todo.add(e[0]);
                }
            }
        }
        java.util.Map<Integer, double[]> sum = new java.util.HashMap<>();
        for (int i = order.size() - 1; i >= 0; i--) {
            int x = order.get(i);
            double[] own = inject.getOrDefault(x, new double[2]);
            double[] tot = sum.computeIfAbsent(x, k -> new double[2]);
            tot[0] += own[0];
            tot[1] += own[1];
            int[] p = parent.get(x);
            if (p == null) {
                continue;
            }
            // the subtree under x gains tot from its capacitors: the edge brings it -tot, parent to x
            double fr = -tot[0], fq = -tot[1];
            if (p[1] < coils) {
                // p[2] = 1: the edge runs a (parent) to b (x), the coil's own direction
                flows[p[1]][0] = p[2] * fr;
                flows[p[1]][1] = p[2] * fq;
            }
            double[] up = sum.computeIfAbsent(p[0], k -> new double[2]);
            up[0] += tot[0];
            up[1] += tot[1];
        }
        return flows;
    }

    private void quench(double time) {
        arcing = false;
        base.setResistance(OPEN_OHMS);
        if (env != null) {
            env.setResistance(openEnvelopeOhms());
            double phi = band.phase(time);
            double c = Math.cos(phi), s = Math.sin(phi);
            for (int k = 0; k < tankBase.size(); k++) {
                EnvCapacitor e = tankEnv.get(k);
                if (e == null) {
                    continue;
                }
                double real = e.voltageI() * c - e.voltageQ() * s;
                tankBase.get(k).setVoltage(tankBase.get(k).voltageDiff() + real);
                e.setEnvelope(0, 0);
            }
        }
        circuit.discontinuity();
    }

    /** The open gap's reactance at the carrier, 1 / (omega C). */
    private double openEnvelopeOhms() {
        return 1 / (band.omega() * SELF_FARADS);
    }

    @Override
    public double current() {
        return base.current();
    }
}
