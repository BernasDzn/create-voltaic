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

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.SineSource;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import java.util.HashMap;
import java.util.Map;
import java.util.function.DoubleConsumer;

/** A test bench: a board with one part on it, and leads clipped to whatever a test wants on them. */
final class Bench {
    final Board board;
    final Circuit circuit;
    private final Part part;
    private final Map<String, VoltageSource> sources = new HashMap<>();
    double time;

    Bench(Kind kind) {
        this(kind, kind.defaultValue);
    }

    Bench(Kind kind, double value) {
        BoardDesign d = new BoardDesign();
        part = new Part(kind, 2, 2, 0, value);
        d.addPart(part);
        d.addPin(new Pin(PinKind.GND, 1, 15, 15));
        board = new Board(d);
        assertTrue(board.runnable(), board.problems().toString());
        circuit = board.circuit();
        if (besideLogic) {
            besideLogic();
        }
    }

    /** Whether benches solve their part {@linkplain #besideLogic() as beside logic chips}. */
    static boolean besideLogic;

    /** Solves the part as on a board with logic chips: what rests may be held, except the board's own nets. */
    private void besideLogic() {
        circuit.setLatencyEnabled(true);
        for (int[] at : part.terminals()) {
            circuit.keepAwake(board.nodeAt(at[0], at[1]));
        }
    }

    /** The node of lead {@code name}: its name, or its number from 1, "gnd", or any other name for a loose node. */
    int node(String name) {
        if (name.equals("gnd")) {
            return Circuit.GROUND;
        }
        String[] names = part.kind().leadNames();
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < part.terminals().length; i++) {
                if (pass == 0 ? i < names.length && names[i].equals(name) : name.equals("" + (i + 1))) {
                    int[] at = part.terminals()[i];
                    return board.nodeAt(at[0], at[1]);
                }
            }
        }
        return loose.computeIfAbsent(name, k -> {
            int n = circuit.addNode();
            if (besideLogic) {
                circuit.keepAwake(n);
            }
            return n;
        });
    }

    private final Map<String, Integer> loose = new HashMap<>();

    <T extends Element> T add(T e) {
        return circuit.add(e);
    }

    Resistor resistor(String a, String b, double ohms) {
        return add(new Resistor(node(a), node(b), ohms));
    }

    Capacitor capacitor(String a, String b, double farads) {
        return add(new Capacitor(node(a), node(b), farads));
    }

    /** Clips a lead to ground. */
    Bench ground(String... leads) {
        for (String l : leads) {
            resistor(l, "gnd", 1e-3);
        }
        return this;
    }

    /** Holds a lead at {@code volts}; again to change it. */
    VoltageSource hold(String lead, double volts) {
        VoltageSource s = sources.get(lead);
        if (s == null) {
            s = add(new VoltageSource(Circuit.GROUND, node(lead), volts));
            sources.put(lead, s);
        } else {
            s.setVoltage(volts);
            circuit.discontinuity();
        }
        return s;
    }

    SineSource sine(String lead, double rms, double hertz) {
        return add(new SineSource(Circuit.GROUND, node(lead), rms, hertz, 0));
    }

    double volts(String lead) {
        return circuit.nodeVoltage(node(lead));
    }

    double amps() {
        return board.partCurrent(0);
    }

    boolean failed() {
        return board.partFailed(0);
    }

    /** What the part shows, over the time since this was last asked. */
    float shows() {
        return board.takeIndicators()[0];
    }

    Bench run(double seconds) {
        return run(seconds, 0.05, t -> {});
    }

    /** Runs in pieces of {@code every} seconds, calling {@code each} with the time after each. */
    Bench run(double seconds, double every, DoubleConsumer each) {
        double done = 0;
        while (done < seconds - 1e-12) {
            double dt = Math.min(every, seconds - done);
            circuit.advance(dt, Long.MAX_VALUE);
            done += dt;
            time += dt;
            each.accept(time);
        }
        return this;
    }

    /** Lowest, mean and highest voltage on a lead over {@code seconds}, looked at every {@code every}. */
    double[] watch(String lead, double seconds, double every) {
        double[] r = {Double.POSITIVE_INFINITY, 0, Double.NEGATIVE_INFINITY};
        int[] n = {0};
        run(seconds, every, t -> {
            double v = volts(lead);
            r[0] = Math.min(r[0], v);
            r[1] += v;
            r[2] = Math.max(r[2], v);
            n[0]++;
        });
        r[1] /= n[0];
        return r;
    }
}
