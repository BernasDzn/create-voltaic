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
package io.github.bernasdzn.voltaic.solver.grid.device;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.Varistor;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.PowerMeter;

/**
 * A surge arrester: a stack of zinc oxide discs from each of a line's two wires to earth. At the
 * working voltage the discs pass microamps; a few times above it they pass thousands of amps, so a
 * surge goes to earth through them and leaves the line at a little over a thousand volts instead
 * of a hundred thousand. Terminals: the two wires (0 and 1) and earth (2); 3 is unused.
 *
 * <p>It is only as good as its earth. The current of a surge lifts everything on the earth wire by
 * its amps times the stake's ohms, and only what is joined to the same earth goes up with it.
 *
 * <p>Discs age with every big surge and heat up with its energy. Worn out or overheated (also by
 * a working voltage above the one it is set for) a stack fails short, as real ones do; the fault
 * current then blows the disconnector in its foot, and from there on that wire is unprotected.
 */
public class ArresterDevice extends Device {
    /** Working voltages it comes for, V (RMS on AC, to earth). */
    public static final double[] RATINGS = {12, 120, 240, 600, 2400};
    /** The discs' voltage at a milliamp over the working voltage they are for. */
    public static final double KNEE = 1.8;
    public static final int POLES = 2, EARTH = 2;
    /** Joules that warm a stack by a kelvin. */
    static final double HEAT_CAPACITY = 400;
    static final double AMBIENT = 25, RUNAWAY = 220, COOLING_SECONDS = 300;
    /** A surge of this many amps uses a stack up in one go; a smaller one a part that goes with its square. */
    public static final double RATED_SURGE = 60e3;
    /** A surge of fewer amps isn't worth counting. */
    public static final double COUNTS = 20;
    /** Fault energy that blows the disconnector, joules. */
    static final double DISCONNECT_JOULES = 1500;

    /** How a stack is. */
    public enum Stack {
        SOUND, SHORTED, DISCONNECTED
    }

    private final double rating;
    private final Stack[] stacks = {Stack.SOUND, Stack.SOUND};
    private final double[] wear = new double[POLES];
    private final double[] temperature = {AMBIENT, AMBIENT};
    private final double[] faultJoules = new double[POLES];
    private final Varistor[] discs = new Varistor[POLES];
    private final PowerMeter[] meters = new PowerMeter[POLES];
    private final double[] leak = new double[POLES];
    private int surges;
    private double lastSurge;
    private double greatestSurge;
    private boolean news;

    public ArresterDevice(long id, double rating) {
        super(id);
        if (!(rating > 0)) {
            throw new IllegalArgumentException("rating " + rating);
        }
        this.rating = rating;
    }

    /** The working voltage it is for, V. */
    public double rating() {
        return rating;
    }

    /** Voltage at which its discs pass a milliamp, V. */
    public double kneeVolts() {
        return KNEE * rating;
    }

    @Override
    public int terminalCount() {
        return 4;
    }

    @Override
    public Domain domain() {
        return Domain.ANY;
    }

    @Override
    public boolean hearsSwings() {
        return false;
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        for (int p = 0; p < POLES; p++) {
            Varistor v = circuit.add(new Varistor(t[p], t[EARTH], kneeVolts()));
            discs[p] = v;
            apply(p);
            meters[p] = measurePower(v::voltageDiff, v::current);
        }
    }

    private void apply(int p) {
        if (discs[p] == null) {
            return;
        }
        if (stacks[p] == Stack.SHORTED) {
            discs[p].shortOut();
        } else if (stacks[p] == Stack.DISCONNECTED) {
            discs[p].cutOut();
        }
    }

    @Override
    protected void afterStep(double dt) {
        for (int p = 0; p < POLES; p++) {
            double watts = Math.max(0, meters[p].power());
            leak[p] = Math.abs(meters[p].current().reading());
            if (stacks[p] == Stack.SHORTED) {
                faultJoules[p] += watts * dt;
                if (faultJoules[p] > DISCONNECT_JOULES) {
                    set(p, Stack.DISCONNECTED);
                }
                continue;
            }
            temperature[p] += watts * dt / HEAT_CAPACITY;
            temperature[p] = AMBIENT + (temperature[p] - AMBIENT) * Math.exp(-dt / COOLING_SECONDS);
            check(p);
        }
    }

    private void check(int p) {
        if (stacks[p] == Stack.SOUND && (temperature[p] > RUNAWAY || wear[p] >= 1)) {
            set(p, Stack.SHORTED);
        }
    }

    private void set(int p, Stack s) {
        stacks[p] = s;
        news = true;
        apply(p);
    }

    /** Takes note of a surge that went through stack {@code p}: its crest and what it left in the discs. */
    public void tookSurge(int p, double amps, double joules) {
        if (stacks[p] != Stack.SOUND) {
            return;
        }
        double part = amps / RATED_SURGE;
        wear[p] = Math.min(1, wear[p] + part * part);
        temperature[p] += joules / HEAT_CAPACITY;
        check(p);
    }

    /** Counts a surge, as the counter on its foot does: {@code amps} went to earth at the crest. */
    public void count(double amps) {
        surges++;
        lastSurge = amps;
        greatestSurge = Math.max(greatestSurge, amps);
        news = true;
    }

    public Stack stack(int p) {
        return stacks[p];
    }

    /** Whether either wire has lost its protection. */
    public boolean isSpent() {
        return stacks[0] != Stack.SOUND || stacks[1] != Stack.SOUND;
    }

    /** How used up its more worn stack is, 0 to 1. */
    public double wear() {
        return isSpent() ? 1 : Math.max(wear[0], wear[1]);
    }

    public double wear(int p) {
        return wear[p];
    }

    public double temperature(int p) {
        return temperature[p];
    }

    public double temperature() {
        return Math.max(temperature[0], temperature[1]);
    }

    /** Current through stack {@code p} over the last tick, amps: its leakage, unless it is on its way out. */
    public double leakage(int p) {
        return leak[p];
    }

    public int surges() {
        return surges;
    }

    /** Crest of the last surge to earth, amps. */
    public double lastSurge() {
        return lastSurge;
    }

    public double greatestSurge() {
        return greatestSurge;
    }

    /** True once after a stack failed or a surge was counted, then false. */
    public boolean takeNews() {
        boolean n = news;
        news = false;
        return n;
    }

    /** Restores the state of one stack. */
    public void restore(int p, Stack stack, double wear, double temperature) {
        stacks[p] = stack;
        this.wear[p] = Math.max(0, Math.min(1, wear));
        this.temperature[p] = temperature;
        apply(p);
    }

    /** Restores what its counter shows. */
    public void restoreCounter(int surges, double last, double greatest) {
        this.surges = surges;
        lastSurge = last;
        greatestSurge = greatest;
    }

    /** The same arrester with new discs, set for {@code volts}: its counter goes on. */
    public ArresterDevice renewed(double volts) {
        ArresterDevice d = new ArresterDevice(id(), volts);
        d.restoreCounter(surges, lastSurge, greatestSurge);
        return d;
    }
}
