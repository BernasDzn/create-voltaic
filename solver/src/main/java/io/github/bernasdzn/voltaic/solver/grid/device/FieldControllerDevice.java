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
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.PowerMeter;

/**
 * A reversing field controller, the operator's end of a Ward Leonard drive. Terminals:
 * supply + (0) and - (1) from an exciter; output + (2) and - (3) to a generator's field.
 *
 * <p>Inside are two potentiometers across the supply, their sliders geared to one handle
 * and running in opposite directions; the output is taken between the sliders. At the
 * centre notch both sit at mid-supply and the field gets nothing; push the handle forward
 * and the output rises smoothly to the full supply voltage; pull it back and it rises the
 * other way round, reversing the generator and so the motor. Being plain resistance, it
 * draws a steady current from the exciter whatever the setting, and its output sags a
 * little under the field's load except at the ends of travel.
 *
 * <p>The handle moves at a hand's pace, {@link #SLEW} of its travel per second.
 */
public class FieldControllerDevice extends Device {
    /** Each potentiometer's resistance end to end, ohms. */
    public static final double POT_OHMS = 120;
    /** What's left of a potentiometer section at the very end of its travel (contact and lead), ohms. */
    public static final double END_OHMS = 0.05;
    /** Handle travel per second, as a share of centre-to-end. */
    public static final double SLEW = 1.5;

    private double target;
    private double position;
    private Resistor a1, a2, b1, b2;
    private PowerMeter output;
    // readouts
    private double outputVoltage;
    private double outputCurrent;
    private double supplyVoltage;

    public FieldControllerDevice(long id, double position) {
        super(id);
        this.position = this.target = clamp(position);
    }

    private static double clamp(double s) {
        return Math.max(-1, Math.min(1, s));
    }

    @Override
    public int terminalCount() {
        return 4;
    }

    @Override
    public Domain domain() {
        return Domain.DC;
    }

    @Override
    public boolean hearsSwings() {
        return false;
    }

    /** Where the handle is going, -1 (full reverse) to 1 (full forward). */
    public void setTarget(double s) {
        this.target = clamp(s);
    }

    public double target() {
        return target;
    }

    /** Where the handle is now. */
    public double position() {
        return position;
    }

    /** Puts the handle straight at a position (loading, tests). */
    public void setPosition(double s) {
        position = target = clamp(s);
        apply();
    }

    @Override
    protected void beforeStep(double dt) {
        double step = SLEW * dt;
        double next = position + Math.max(-step, Math.min(step, target - position));
        if (next != position) {
            position = next;
            apply();
        }
    }

    private void apply() {
        if (a1 == null) {
            return;
        }
        double pa = (1 + position) / 2; // slider A from the - end
        double pb = (1 - position) / 2;
        a1.setResistance(section(1 - pa));
        a2.setResistance(section(pa));
        b1.setResistance(section(1 - pb));
        b2.setResistance(section(pb));
    }

    private static double section(double share) {
        return END_OHMS + POT_OHMS * share;
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        double pa = (1 + position) / 2;
        double pb = (1 - position) / 2;
        a1 = circuit.add(new Resistor(t[0], t[2], section(1 - pa)));
        a2 = circuit.add(new Resistor(t[2], t[1], section(pa)));
        b1 = circuit.add(new Resistor(t[0], t[3], section(1 - pb)));
        b2 = circuit.add(new Resistor(t[3], t[1], section(pb)));
        Resistor ra1 = a1, ra2 = a2;
        output = measurePower(() -> circuit.nodeVoltage(t[2]) - circuit.nodeVoltage(t[3]),
            // what leaves by the + output: what comes down from the supply side less what goes on to -
            () -> ra1.current() - ra2.current());
    }

    @Override
    protected void afterStep(double dt) {
        outputVoltage = output.voltage().reading();
        outputCurrent = output.current().reading();
        supplyVoltage = network().voltageBetween(this, 0, 1);
    }

    public double outputVoltage() {
        return outputVoltage;
    }

    public double outputCurrent() {
        return outputCurrent;
    }

    public double supplyVoltage() {
        return supplyVoltage;
    }
}
