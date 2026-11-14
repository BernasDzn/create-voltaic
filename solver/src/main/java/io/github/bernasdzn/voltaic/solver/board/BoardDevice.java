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
 * A printed circuit card in a card frame: the grid's view of a {@link Board}.
 *
 * <p>The card has five ports. Port 0 is power: the board's VCC and GND. Ports 1 to 4
 * are its signal pins, each a pair of terminals (signal, return) so a pin can be
 * read or driven against any reference.
 *
 * <p>The board runs on its own circuit, many sub-steps per tick, while the grid solves
 * one step per tick. The two meet once a tick in {@link #exchange()}, each seeing the
 * other's last state:
 * <ul>
 *   <li>power: the grid sees a resistor drawing the board's mean supply current at
 *   the supply voltage; the board runs at the voltage the grid delivered;</li>
 *   <li>an input pin: the grid sees {@link #INPUT_RESISTANCE}; the board sees a
 *   voltage source at the pin's voltage;</li>
 *   <li>an output pin: the grid sees a source at the board's output voltage behind
 *   {@link Board#OUTPUT_RESISTANCE}; the board sees the same resistance into the
 *   load the grid put on the pin, worked out from its voltage and current.</li>
 * </ul>
 * Both sides of each coupling are passive and agree at rest, so the exchange settles
 * instead of ringing; the tick of lag is the price of running boards in parallel.
 *
 * <p>On a placed board the signal returns are not terminals of their own: each is tied
 * to the board's GND terminal through {@link #RETURN_RESISTANCE}, as on a real board whose
 * inputs and outputs are all measured from its ground. (Old card-frame wires on a return
 * still join it, and so the board's ground.)
 *
 * <p>Hand controls (switches, buttons, potentiometers) are set from the game thread with
 * {@link #setControl} and reach the board at the next {@link #exchange()}.
 *
 * <p>A card fed more than {@link #BURN_FACTOR} times its rated voltage, or made to
 * dissipate more than {@link #MAX_POWER} watts, burns out for good.
 */
public final class BoardDevice extends Device {
    public static final int PORTS = BoardDesign.SIGNAL_PORTS + 1;
    public static final double INPUT_RESISTANCE = 100_000;
    /** Resistance of an unused pin, so it never floats. */
    public static final double OPEN_RESISTANCE = 1e9;
    public static final double MIN_LOAD_RESISTANCE = 0.01;
    public static final double MAX_LOAD_RESISTANCE = 1e8;
    public static final double BURN_FACTOR = 1.5;
    public static final double MAX_POWER = 25;
    /** The copper from a signal return to the board's ground. */
    public static final double RETURN_RESISTANCE = 1e-3;

    private final Board board;
    private boolean burnt;

    // grid side, rebuilt with the network
    private Resistor powerLoad;
    private final Resistor[] outputResistors = new Resistor[PORTS];
    private final VoltageSource[] outputSources = new VoltageSource[PORTS];
    private double loadResistance = MAX_LOAD_RESISTANCE;
    private final double[] outputVoltage = new double[PORTS];

    // last grid step, read between ticks
    private final double[] portVoltage = new double[PORTS];
    private final double[] portCurrent = new double[PORTS];
    private double supplyPower;
    /** Hand controls waiting for the next exchange, by part index of the design. */
    private final java.util.Map<Integer, Double> pendingControls = new java.util.concurrent.ConcurrentHashMap<>();

    public BoardDevice(long id, BoardDesign design, boolean burnt) {
        super(id);
        this.board = new Board(design);
        this.burnt = burnt;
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

    @Override
    protected void build(Circuit circuit, int[] t) {
        powerLoad = circuit.add(new Resistor(t[0], t[1], running() ? loadResistance : MAX_LOAD_RESISTANCE));
        for (int k = 1; k < PORTS; k++) {
            outputResistors[k] = null;
            outputSources[k] = null;
            int sig = t[2 * k], ret = t[2 * k + 1];
            circuit.add(new Resistor(ret, t[1], RETURN_RESISTANCE));
            BoardDesign.PinKind kind = design().portKind(k);
            if (kind == BoardDesign.PinKind.OUT) {
                int x = circuit.addNode();
                outputSources[k] = circuit.add(new VoltageSource(ret, x, running() ? outputVoltage[k] : 0));
                outputResistors[k] = circuit.add(new Resistor(x, sig, Board.OUTPUT_RESISTANCE));
            } else {
                circuit.add(new Resistor(sig, ret, kind == BoardDesign.PinKind.IN ? INPUT_RESISTANCE : OPEN_RESISTANCE));
            }
        }
    }

    @Override
    protected void afterStep(double dt) {
        Network n = network();
        for (int k = 0; k < PORTS; k++) {
            portVoltage[k] = n == null ? 0 : n.voltageBetween(this, 2 * k, 2 * k + 1);
            portCurrent[k] = outputResistors[k] != null ? outputResistors[k].current() : 0;
        }
        portCurrent[0] = powerLoad.current();
    }

    /**
     * Swaps values between the grid and the board. Call on the game thread once a
     * tick, when neither the grid nor the board is being solved.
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
        double v = portVoltage[0];
        double rated = design().supplyVoltage();
        double i = board.takeMeanSupplyCurrent();
        supplyPower = v * i;
        if (Math.abs(v) > rated * BURN_FACTOR || supplyPower > MAX_POWER) {
            burn();
            return;
        }
        board.setSupplyVoltage(v);
        loadResistance = Math.abs(i) > 1e-12 ? clamp(v / i) : MAX_LOAD_RESISTANCE;
        if (powerLoad != null) {
            powerLoad.setResistance(loadResistance);
        }
        for (int k = 1; k < PORTS; k++) {
            BoardDesign.PinKind kind = design().portKind(k);
            if (kind == BoardDesign.PinKind.IN) {
                board.setInput(k, portVoltage[k]);
            } else if (kind == BoardDesign.PinKind.OUT) {
                board.setOutside(k, outsideVoltage(k), outsideResistance(k));
                outputVoltage[k] = board.outputVoltage(k);
                if (outputSources[k] != null) {
                    outputSources[k].setVoltage(outputVoltage[k]);
                }
            }
        }
    }

    /*
     * What the board's output sees of the grid. Most loads are passive (a lamp, a relay
     * coil, a resistor), so V/I is their resistance and the board can solve its side
     * exactly against it, which settles the exchange in one round. A pin the grid drives
     * itself (V/I negative) is seen as a voltage source instead.
     */
    private boolean passiveOutside(int k) {
        double v = portVoltage[k], i = portCurrent[k];
        // near zero the sign of V/I is solver noise (microvolts against nanoamps of
        // insulation leakage), not a source: only a clear reverse reading counts
        return Math.abs(i) < 1e-6 || Math.abs(v) < 1e-3 || v / i >= 0;
    }

    private double outsideVoltage(int k) {
        return passiveOutside(k) ? 0 : portVoltage[k];
    }

    private double outsideResistance(int k) {
        double v = portVoltage[k], i = portCurrent[k];
        if (!passiveOutside(k)) {
            return 0;
        }
        return Math.abs(i) < 1e-9 ? Board.OPEN : v / i;
    }

    private static double clamp(double r) {
        return r < MIN_LOAD_RESISTANCE ? MIN_LOAD_RESISTANCE : Math.min(r, MAX_LOAD_RESISTANCE);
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
        if (powerLoad != null) {
            powerLoad.setResistance(MAX_LOAD_RESISTANCE);
        }
        for (int k = 1; k < PORTS; k++) {
            outputVoltage[k] = 0;
            if (outputSources[k] != null) {
                outputSources[k].setVoltage(0);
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

    /** Current out of output pin {@code k} at the last grid step. */
    public double outputCurrent(int k) {
        return portCurrent[k];
    }
}
