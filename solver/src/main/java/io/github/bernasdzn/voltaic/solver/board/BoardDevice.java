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
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Network;

/**
 * A printed circuit board placed in the world: the grid's view of a {@link Board}.
 *
 * <p>The board has five ports. Port 0 is power: the board's VCC and GND. Ports 1 to 4
 * are its signal pins, each a pair of terminals (signal, return).
 *
 * <p>The board runs on its own circuit, many sub-steps per tick, while the grid solves
 * its own steps. The two meet once a tick in {@link #exchange()}, where each side hands
 * the other a <em>Thevenin equivalent</em> of itself at every used port, worked out from
 * its own circuit: the open-circuit voltage it would hold the port at, and the
 * driving-point resistance behind it (capacitors and inductors counted as they behave
 * over a tick, transistors and diodes as linearized where they stand). So
 * <ul>
 *   <li>the grid sees each pin, and the supply, as a source behind a resistance: an
 *   output's driver transistor and its {@link Board#OUTPUT_RESISTANCE}, an input's
 *   pull-down, the board's load and decoupling on the supply;</li>
 *   <li>the board sees the grid at each pin the same way: a supply's internal
 *   resistance and the wire to it, a lamp, a relay coil, another board's output.</li>
 * </ul>
 * For linear sides both equivalents are exact, so a pin settles in one exchange
 * whatever is on it, and analog levels (a divider, a pot, a sagging supply) cross the
 * edge as they would on one circuit. The tick of lag that remains is the price of
 * running boards in parallel with the grid.
 *
 * <p>On a placed board the signal returns are not terminals of their own: each is tied
 * to the board's GND terminal through {@link #RETURN_RESISTANCE}, as on a real board whose
 * inputs and outputs are all measured from its ground. (Old card-frame wires on a return
 * still join it, and so the board's ground.)
 *
 * <p>Hand controls (switches, buttons, potentiometers) are set from the game thread with
 * {@link #setControl} and reach the board at the next {@link #exchange()}.
 *
 * <p>A board fed more than {@link #BURN_FACTOR} times its rated voltage, or made to
 * dissipate more than {@link #MAX_POWER} watts, burns out for good.
 */
public final class BoardDevice extends Device {
    public static final int PORTS = BoardDesign.SIGNAL_PORTS + 1;
    /** Resistance of an unused pin, or of a dead board's, so it never floats. */
    public static final double OPEN_RESISTANCE = 1e9;
    public static final double BURN_FACTOR = 1.5;
    public static final double MAX_POWER = 25;
    /** The copper from a signal return to the board's ground. */
    public static final double RETURN_RESISTANCE = 1e-3;
    /** How often the two sides swap equivalents: one game tick. */
    public static final double EXCHANGE_SECONDS = 0.05;
    /** Change in the board's resistance at a port worth restamping the grid for. */
    private static final double RESTAMP_FRACTION = 0.01;

    private final Board board;
    private boolean burnt;

    // grid side, rebuilt with the network: the board's equivalent at each port
    private final Resistor[] gridResistors = new Resistor[PORTS];
    private final VoltageSource[] gridSources = new VoltageSource[PORTS];
    private final double[] boardVolts = new double[PORTS];
    private final double[] boardOhms = new double[PORTS];

    // last grid tick, read between ticks
    private final double[] portVoltage = new double[PORTS];
    private final double[] portMean = new double[PORTS];
    private final double[] portCurrent = new double[PORTS];
    private double supplyPower;
    /** Hand controls waiting for the next exchange, by part index of the design. */
    private final java.util.Map<Integer, Double> pendingControls = new java.util.concurrent.ConcurrentHashMap<>();

    public BoardDevice(long id, BoardDesign design, boolean burnt) {
        super(id);
        this.board = new Board(design);
        this.burnt = burnt;
        java.util.Arrays.fill(boardOhms, Board.OPEN);
    }

    public Board board() {
        return board;
    }

    public BoardDesign design() {
        return board.design();
    }

    /** Whether the card has burnt out. A burnt card is an open circuit. */
    public boolean burnt() {
        return burnt;
    }

    /** Whether the card's circuit is live: sound design, not burnt. */
    public boolean running() {
        return !burnt && board.runnable();
    }

    @Override
    public int terminalCount() {
        return PORTS * 2;
    }

    /** Whether port {@code k} meets the board's circuit (power, or a used pin). */
    private boolean coupled(int k) {
        return running() && board.hasEdge(k);
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        for (int k = 0; k < PORTS; k++) {
            gridResistors[k] = null;
            gridSources[k] = null;
            int sig = t[2 * k], ret = t[2 * k + 1];
            if (k > 0) {
                circuit.add(new Resistor(ret, t[1], RETURN_RESISTANCE));
            }
            if (coupled(k)) {
                int x = circuit.addNode();
                gridSources[k] = circuit.add(new VoltageSource(ret, x, boardVolts[k]));
                gridResistors[k] = circuit.add(new Resistor(sig, x, boardOhms[k]));
            } else {
                circuit.add(new Resistor(sig, ret, OPEN_RESISTANCE));
            }
        }
    }

    @Override
    protected void afterStep(double dt) {
        Network n = network();
        for (int k = 0; k < PORTS; k++) {
            portVoltage[k] = n == null ? 0 : n.voltageBetween(this, 2 * k, 2 * k + 1);
            double mean = n == null ? Double.NaN : n.meanPortVoltage(this, k);
            portMean[k] = Double.isNaN(mean) ? portVoltage[k] : mean;
            // the branch's source and resistance held still all tick, so the mean
            // voltage gives the mean current exactly (into the board at the signal)
            portCurrent[k] = gridResistors[k] == null ? 0
                : (portMean[k] - gridSources[k].voltage()) / gridResistors[k].resistance();
        }
    }

    /**
     * Swaps equivalents between the grid and the board. Call on the game thread once
     * a tick, when neither the grid nor the board is being solved.
     */
    public void exchange() {
        if (board.runnable()) {
            for (var it = pendingControls.entrySet().iterator(); it.hasNext(); ) {
                var e = it.next();
                board.setControl(e.getKey(), e.getValue());
                it.remove();
            }
        }
        if (!running()) {
            supplyPower = 0;
            return;
        }
        // both sides' equivalents first, from the tick just solved, before either changes
        double[][] boardSide = board.takeEdgeEquivalents(EXCHANGE_SECONDS);
        double[] gridParallel = gridDrivingPoints();

        double v = portVoltage[0];
        double rated = design().supplyVoltage();
        supplyPower = portMean[0] * board.meanSupplyCurrent();
        if (Math.abs(v) > rated * BURN_FACTOR || supplyPower > MAX_POWER) {
            burn();
            return;
        }
        for (int k = 0; k < PORTS; k++) {
            if (gridResistors[k] == null || !board.hasEdge(k)) {
                continue;
            }
            // the grid without the board's branch: what the board is connected to
            double rb = gridResistors[k].resistance();
            double rg = Board.without(gridParallel[k], rb);
            if (Double.isNaN(rg)) {
                rg = board.edgeResistance(k); // can't tell this tick: keep what it was
            }
            double into = portCurrent[k];
            double vg = rg >= Board.OPEN ? portMean[k] : portMean[k] + into * rg;
            board.setEdge(k, vg, rg);

            double[] eq = boardSide[k];
            if (eq != null) {
                boardVolts[k] = eq[0];
                gridSources[k].setVoltage(eq[0]);
                if (Math.abs(eq[1] - rb) > RESTAMP_FRACTION * rb) {
                    boardOhms[k] = eq[1];
                    gridResistors[k].setResistance(eq[1]);
                }
            }
        }
    }

    /** The grid's driving-point resistance at each coupled port (NaN where unknown). */
    private double[] gridDrivingPoints() {
        double[] out = new double[PORTS];
        java.util.Arrays.fill(out, Double.NaN);
        Network n = network();
        if (n == null) {
            return out;
        }
        int[] a = new int[PORTS], b = new int[PORTS];
        for (int k = 0; k < PORTS; k++) {
            a[k] = 2 * k;
            b[k] = 2 * k + 1;
        }
        try {
            return n.drivingPointResistances(this, a, b, EXCHANGE_SECONDS);
        } catch (IllegalArgumentException e) {
            return out; // the network was rebuilt without this device
        }
    }

    /**
     * Works hand control {@code index} (a part of the design, see {@link Board#setControl});
     * safe from any thread, it takes effect at the next {@link #exchange()}.
     */
    public void setControl(int index, double value) {
        pendingControls.put(index, value);
    }

    /** Burns the card out: from now on it is an open circuit. */
    public void burn() {
        burnt = true;
        supplyPower = 0;
        for (int k = 0; k < PORTS; k++) {
            boardVolts[k] = 0;
            boardOhms[k] = OPEN_RESISTANCE;
            if (gridResistors[k] != null) {
                gridSources[k].setVoltage(0);
                gridResistors[k].setResistance(OPEN_RESISTANCE);
            }
        }
    }

    /** Voltage across port {@code k} at the last grid step. */
    public double portVoltage(int k) {
        return portVoltage[k];
    }

    /** Supply voltage at the last grid step. */
    public double supplyVoltage() {
        return portVoltage[0];
    }

    /** Mean power the board drew over the last tick. */
    public double supplyPower() {
        return supplyPower;
    }

    /** Mean current out of output pin {@code k} over the last grid tick. */
    public double outputCurrent(int k) {
        return -portCurrent[k];
    }
}
