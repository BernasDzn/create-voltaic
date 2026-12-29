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
import io.github.bernasdzn.voltaic.solver.element.Diode;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.grid.Signal;

/**
 * An LED pilot light, built the way real panel indicators are: a dropping resistor, a small
 * bridge rectifier (so it works either way round and on AC) and the LED's junction. The light
 * is the junction's current and nothing else: no filament to heat or cool, so it lights and
 * goes dark within the sub-step that the current does. On AC it flickers at twice the line
 * frequency, which the per-tick mean smooths, as an eye would.
 *
 * <p>The resistor is picked for the rated voltage so the LED runs at {@link #RATED_CURRENT}.
 * Run it well above its rating and the junction overheats and fails open, as LEDs do.
 */
public class LedDevice extends TwoTerminalDevice<Resistor> {
    /** Current the LED is designed for, at which it shows full brightness. */
    public static final double RATED_CURRENT = 0.02;
    /** Forward drop of one bridge diode at the rated current. */
    static final double BRIDGE_DROP = 0.65;
    /** How far over the rated current the junction survives indefinitely. */
    static final double SAFE_RATIO = 2.5;
    /** Seconds of overcurrent the junction takes before it fails. */
    static final double WEAR_SECONDS = 0.4;
    /** Resistance of an opened (burnt) junction. */
    static final double OPEN = 1e9;

    public enum Colour {
        RED(1.9), AMBER(2.0), GREEN(2.2), BLUE(3.0), WHITE(3.1);

        /** Forward drop at the rated current. */
        public final double drop;

        Colour(double drop) {
            this.drop = drop;
        }

        public static Colour of(int ordinal) {
            Colour[] all = values();
            return all[Math.floorMod(ordinal, all.length)];
        }
    }

    private final Colour colour;
    private double ratedVoltage;
    private boolean burnt;
    private double overload;
    private double brightness;
    private double junctionCurrent;
    private Diode junction;
    private Signal junctionSignal;
    private int dcPlus;
    private int dcMinus;
    private int afterResistor;
    private Circuit circuit;
    private int nodeA;
    private int nodeB;

    public LedDevice(long id, double ratedVoltage, Colour colour, boolean burnt) {
        super(id);
        this.ratedVoltage = ratedVoltage;
        this.colour = colour;
        this.burnt = burnt;
    }

    public Colour colour() {
        return colour;
    }

    public double ratedVoltage() {
        return ratedVoltage;
    }

    /** Picks a different dropping resistor, i.e. rerates the light for another supply. */
    public void setRatedVoltage(double volts) {
        ratedVoltage = volts;
        overload = 0;
        if (element != null) {
            element.setResistance(seriesResistance());
        }
    }

    /** The dropping resistor that gives {@link #RATED_CURRENT} at the rated voltage. */
    public double seriesResistance() {
        if (burnt) {
            return OPEN;
        }
        return Math.max(1, (ratedVoltage - 2 * BRIDGE_DROP - colour.drop) / RATED_CURRENT);
    }

    public boolean isBurnt() {
        return burnt;
    }

    /** Burns the junction open now (a surge did). */
    public void burnOut() {
        burnt = true;
        brightness = 0;
        if (element != null) {
            element.setResistance(OPEN);
        }
    }

    /** Light output over the last tick: 1.0 at the rated current (mean junction current over rated). */
    public double brightness() {
        return brightness;
    }

    /** Mean current through the LED junction over the last tick, amps. */
    public double junctionCurrent() {
        return junctionCurrent;
    }

    @Override
    public Domain domain() {
        return Domain.ANY;
    }

    @Override
    protected Resistor createElement(Circuit circuit, int a, int b) {
        this.circuit = circuit;
        nodeA = a;
        nodeB = b;
        afterResistor = circuit.addNode();
        return circuit.add(new Resistor(a, afterResistor, seriesResistance()));
    }

    @Override
    protected void builtExtra(Circuit circuit, int[] t) {
        int x = afterResistor;
        int b = t[1];
        dcPlus = circuit.addNode();
        dcMinus = circuit.addNode();
        circuit.add(Diode.withForwardDrop(x, dcPlus, BRIDGE_DROP, RATED_CURRENT, 0));
        circuit.add(Diode.withForwardDrop(b, dcPlus, BRIDGE_DROP, RATED_CURRENT, 0));
        circuit.add(Diode.withForwardDrop(dcMinus, x, BRIDGE_DROP, RATED_CURRENT, 0));
        circuit.add(Diode.withForwardDrop(dcMinus, b, BRIDGE_DROP, RATED_CURRENT, 0));
        // an LED's knee is soft: emission coefficient 2
        double is = RATED_CURRENT / (Math.exp(colour.drop / (2 * Diode.VT)) - 1);
        junction = circuit.add(new Diode(dcPlus, dcMinus, is, 2, 0));
        Diode j = junction;
        junctionSignal = measure(j::current);
    }

    @Override
    protected double elementVoltage() {
        // across the whole light, not just its resistor
        Circuit c = circuit;
        return c == null ? 0 : c.nodeVoltage(nodeA) - c.nodeVoltage(nodeB);
    }

    @Override
    protected void afterStep(double dt) {
        super.afterStep(dt);
        junctionCurrent = Math.max(0, junctionSignal.mean());
        brightness = burnt ? 0 : junctionCurrent / RATED_CURRENT;
        if (burnt) {
            return;
        }
        if (junctionCurrent > SAFE_RATIO * RATED_CURRENT) {
            overload += dt * (junctionCurrent / (SAFE_RATIO * RATED_CURRENT));
        } else {
            overload = Math.max(0, overload - dt);
        }
        if (overload > WEAR_SECONDS) {
            burnt = true;
            brightness = 0;
            element.setResistance(OPEN);
        }
    }

    /** Nothing it does follows audio: a pilot light (no eye sees audio flicker). */
    @Override
    public boolean hearsSwings() {
        return false;
    }
}
