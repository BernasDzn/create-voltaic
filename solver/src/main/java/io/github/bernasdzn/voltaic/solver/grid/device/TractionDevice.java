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
import io.github.bernasdzn.voltaic.solver.element.Magnetization;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.SlidingContact;
import io.github.bernasdzn.voltaic.solver.element.TractionMotor;
import io.github.bernasdzn.voltaic.solver.grid.Connection;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Signal;
import java.util.HashSet;
import java.util.Set;

/**
 * An electric train as the line sees it: its collectors under the overhead wire, its wheels on the rails, and
 * between them the motors with their controller.
 *
 * <p>The controller is an automatic one of the kind trams had: from the pull it is asked for it works out the
 * motors' current, and then how to connect them for it. At low speed the motors make few volts of their own, so they
 * stand in series with a resistor before them, and the resistor is cut out step by step as they gather speed;
 * then they go side by side; then their fields are weakened. It takes what the line gives: on a long thin
 * line the volts at the collector sag as the train pulls, and it pulls less. To brake, it feeds the fields from an exciter
 * and lets the motors push current back into the line, as far as something there takes it.
 *
 * <p>Terminals: 0 the collectors' bus, 1 the wheels. Neither is wired to: the train joins a network by
 * what its contacts touch (see {@link #slide}).
 */
public class TractionDevice extends Device {
    /** One motor's rated voltage. */
    public static final double MOTOR_VOLTS = 240;
    /** The current it can carry without end, and that gives it rated flux. */
    public static final double MOTOR_AMPS = 45;
    /** What a motor may take for as long as it pulls hard, of its rated current. */
    private static final double OVERLOAD = 1.6;
    private static final double MOTOR_OHMS = 0.5;
    private static final double MOTOR_HENRIES = 0.01;
    /** The speed at which a motor on its rated voltage takes its rated current, m/s: geared so that it is about the top speed of an ordinary train. */
    private static final double RATED_SPEED = 27;
    /** Volts per m/s at rated flux, and newtons per ampere. */
    public static final double K = (MOTOR_VOLTS - MOTOR_OHMS * MOTOR_AMPS) / RATED_SPEED;
    /** The least of its current that the field shunt leaves the field: with less a motor sparks. */
    private static final double WEAKEST_FIELD = 0.3;
    private static final double HIGHEST_FLUX = 1.25;
    /** The starting resistor's steps, ohms for each motor in a string. */
    private static final double[] STEPS = {0, 0.18, 0.4, 0.68, 1.02, 1.42, 1.9, 2.5, 3.2};
    /** Volts at the collector for a motor, above which the line switch won't close. */
    private static final double HIGHEST_VOLTS = 1.25 * MOTOR_VOLTS;
    /** Below this the contactors don't pull in. */
    public static final double LEAST_VOLTS = 60;
    /** What a carbon strip on copper has, and steel wheels on rails. */
    private static final double COLLECTOR_OHMS = 5e-3, WHEEL_OHMS = 1e-3;
    /** The lamps of the voltmeter on the collectors' bus: all that hangs on it when the line switch is open. */
    private static final double BLEED_OHMS = 20_000;
    private static final double AMBIENT_C = 20, RISE_C = 90, HOT_C = 130, HOTTEST_C = 170, HEATS_SECONDS = 90;

    private final int motors;
    private final Magnetization curve = new Magnetization(1.5, 0, 0.1);
    private final int[] groupings;
    private TractionMotor element;
    private Circuit circuit;

    /** Where a contact is: on a wire, part of the way from its end a to its end b; or nowhere. */
    private static final class Slider {
        Connection on;
        double along;
        Device end;
        SlidingContact element;
    }

    private final Slider[] sliders;

    // what is asked of it
    private double wanted;
    private double speed;
    // what it does about it
    private double authority = 1;
    private double restVolts;
    private double temperatureC = AMBIENT_C;
    private int step;
    private int series;
    private double fieldShare = 1;
    // readings
    private Signal busVolts, amps, force;
    private double volts, meanAmps, meanForce;

    /**
     * @param motors how many motors
     * @param collectors how many pantographs
     */
    public TractionDevice(long id, int motors, int collectors) {
        super(id);
        if (motors < 0 || collectors < 0) {
            throw new IllegalArgumentException("motors and collectors must not be negative");
        }
        this.motors = motors;
        this.sliders = new Slider[collectors + 1];
        for (int i = 0; i < sliders.length; i++) {
            sliders[i] = new Slider();
        }
        int[] all = new int[motors];
        int n = 0;
        for (int s = motors; s >= 1; s--) {
            if (motors % s == 0) {
                all[n++] = s;
            }
        }
        groupings = java.util.Arrays.copyOf(all, n);
        series = Math.max(1, motors);
    }

    public int motors() {
        return motors;
    }

    /** The number of the contact that is the wheels; those below it are the collectors. */
    public int wheels() {
        return sliders.length - 1;
    }

    @Override
    public int terminalCount() {
        return 2;
    }

    @Override
    public Domain domain() {
        return Domain.DC;
    }

    @Override
    public boolean hearsSwings() {
        return false;
    }

    // ---- contacts ----------------------------------------------------------------

    /**
     * Puts contact {@code which} on a wire, a fraction {@code along} of the way from its end a, or nowhere ({@code on}
     * null). {@code end} is the device at either end of it. Between ticks only. Returns whether the train has thereby
     * come to a network it wasn't in: the grid has to {@linkplain io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid#relink
     * put them together} before the next tick.
     */
    public boolean slide(int which, Connection on, double along, Device end) {
        Slider s = sliders[which];
        if (on != null && on == s.on && end == s.end) {
            s.along = along;
            if (s.element != null && s.element.wire() != null) {
                s.element.touch(s.element.wire(), along);
                return false;
            }
            return !joins(on);
        }
        s.on = on;
        s.along = along;
        s.end = on == null ? null : end;
        if (on == null) {
            if (s.element != null) {
                s.element.lift();
            }
            return false;
        }
        if (joins(on)) {
            place(s);
            return false;
        }
        if (s.element != null) {
            s.element.lift();
        }
        return true;
    }

    private boolean joins(Connection c) {
        return network() != null && circuit != null && c.isIn(network());
    }

    private void place(Slider s) {
        if (s.element != null && s.on != null && joins(s.on)) {
            s.element.touch(s.on.wire(), s.along);
        }
    }

    /** The wire that contact {@code which} is on, or null. */
    public Connection on(int which) {
        return sliders[which].on;
    }

    @Override
    public Device[] linkedDevices() {
        Set<Device> all = new HashSet<>();
        for (Slider s : sliders) {
            if (s.end != null) {
                all.add(s.end);
            }
        }
        return all.toArray(new Device[0]);
    }

    /** Whether a collector is on a wire and the wheels on rails. */
    public boolean isOnLine() {
        for (int i = 0; i < wheels(); i++) {
            if (sliders[i].on != null) {
                return sliders[wheels()].on != null;
            }
        }
        return false;
    }

    // ---- building ----------------------------------------------------------------

    @Override
    protected void build(Circuit circuit, int[] t) {
        this.circuit = circuit;
        element = circuit.add(new TractionMotor(t[0], t[1], K, MOTOR_OHMS, MOTOR_HENRIES, MOTOR_AMPS, curve));
        circuit.add(new Resistor(t[0], t[1], BLEED_OHMS));
        for (int i = 0; i < sliders.length; i++) {
            sliders[i].element = circuit.add(new SlidingContact(t[i == wheels() ? 1 : 0], i == wheels() ? WHEEL_OHMS : COLLECTOR_OHMS));
        }
        busVolts = measure(() -> circuit.nodeVoltage(t[0]) - circuit.nodeVoltage(t[1]));
        amps = measure(element::current);
        force = measure(element::force);
    }

    @Override
    protected void wiresBuilt(Circuit circuit) {
        for (Slider s : sliders) {
            place(s);
        }
    }

    // ---- the controller ------------------------------------------------------------

    /**
     * What the train wants of its motors for the next tick: newtons forward, or back to brake it (0 for nothing), and
     * the speed it runs at, m/s, whichever way.
     */
    public void ask(double newtons, double speed) {
        this.wanted = newtons;
        this.speed = Math.abs(speed);
    }

    /** The most a train of {@code motors} motors can pull with, newtons. */
    public static double strongestPull(int motors) {
        return motors * K * MOTOR_AMPS * OVERLOAD * new Magnetization(1.5, 0, 0.1).flux(OVERLOAD, 1);
    }

    @Override
    protected void beforeStep(double dt) {
        element.setSpeed(speed);
        double v = Math.abs(volts);
        if (Math.abs(meanAmps) < 1 && wanted >= 0) { // (its own brakes may run the volts up)
            restVolts = v;
        }
        // the line sags under what the train draws: past some way down, more current is less power
        if (wanted > 0 && v < 0.6 * restVolts) {
            authority = Math.max(0.1, authority * 0.9);
        } else {
            authority = Math.min(1, authority + 0.03);
        }
        if (motors == 0 || wanted == 0 || !isOnLine() || v < LEAST_VOLTS) {
            openSwitch();
            return;
        }
        double most = OVERLOAD * authority * Math.max(0.3, Math.min(1, (HOTTEST_C - temperatureC) / (HOTTEST_C - HOT_C)));
        if (wanted > 0) {
            pull(v, most);
        } else {
            brake(v, most);
        }
    }

    private void openSwitch() {
        element.open();
        step = STEPS.length - 1;
        series = Math.max(1, motors);
    }

    /** Whether each motor of a string this long gets no more than it can take. */
    private static boolean bears(double v, int series) {
        return v <= HIGHEST_VOLTS * series;
    }

    private void pull(double v, double most) {
        if (motors > 0 && !bears(v, motors)) {
            openSwitch();
            return;
        }
        double f = wanted / (motors * K * MOTOR_AMPS); // = φ x, x the motor's current per unit
        double x0 = Math.min(most, fullFieldCurrent(f));
        double emf0 = K * speed * curve.flux(x0, 1);
        for (int s : groupings) {
            if (!bears(v, s)) {
                break;
            }
            double spare = v / s - emf0 - MOTOR_OHMS * x0 * MOTOR_AMPS;
            if (spare >= 0) {
                // the least resistor that keeps the current to what is wanted
                double ohms = spare / (x0 * MOTOR_AMPS);
                int to = 0;
                while (to < STEPS.length - 1 && STEPS[to] < 0.85 * ohms) {
                    to++;
                }
                // the controller's drum turns one step at a time
                step = s != series || element.mode() != TractionMotor.Mode.PULLING ? to : Math.max(step - 1, Math.min(step + 1, to));
                series = s;
                fieldShare = 1;
                element.pull(s, motors / s, STEPS[step] * s / (motors / s), 1);
                return;
            }
        }
        // no resistor left and still too few volts for it: weaken the fields
        int s = motors;
        for (int g : groupings) {
            if (bears(v, g)) {
                s = g;
            }
        }
        double volts = v / s, drop = MOTOR_OHMS * MOTOR_AMPS;
        double d = volts * volts - 4 * drop * K * speed * f;
        double x = d < 0 ? most : Math.min(most, (volts - Math.sqrt(d)) / (2 * drop));
        double flux = (volts - drop * x) / (K * Math.max(speed, 0.1));
        double to = Math.max(WEAKEST_FIELD, Math.min(1, curve.fieldFor(Math.min(2.4, flux)) / Math.max(x, 1e-3)));
        fieldShare = s != series || element.mode() != TractionMotor.Mode.PULLING ? 1
            : Math.max(fieldShare - 0.1, Math.min(fieldShare + 0.1, to));
        series = s;
        step = 0;
        element.pull(s, motors / s, 0, fieldShare);
    }

    /** The current, per unit, whose product with the flux it makes in the whole field is {@code f}. */
    private double fullFieldCurrent(double f) {
        // (1 + k) x² / (k + x) = f
        double k = 1.5;
        double b = f / (1 + k);
        return (b + Math.sqrt(b * b + 4 * b * k)) / 2;
    }

    private void brake(double v, double most) {
        double power = -wanted * speed;
        double ceiling = 1.2 * Math.max(restVolts, LEAST_VOLTS);
        for (int g = groupings.length - 1; g >= 0; g--) {
            int s = groupings[g];
            if (!bears(v, s)) {
                continue;
            }
            int strings = motors / s;
            double ohms = MOTOR_OHMS * s / strings;
            double emf = (v + Math.sqrt(v * v + 4 * ohms * power)) / 2;
            emf = Math.min(emf, v + ohms * most * MOTOR_AMPS * strings);
            // nothing on the line takes it: the volts run up, and that is where it ends
            // (the current that does flow drops some of it in the motors)
            double flows = meanAmps * volts < 0 ? 0.9 * Math.abs(meanAmps) : 0;
            emf = Math.min(emf, Math.max(ceiling, v * 0.98) + ohms * flows);
            double flux = emf / (s * K * Math.max(speed, 0.1));
            if (flux <= HIGHEST_FLUX) {
                series = s;
                element.brake(s, strings, flux * (volts < 0 ? -1 : 1));
                return;
            }
        }
        openSwitch(); // too slow to reach the line's volts: the brake blocks do the rest
    }

    // ---- readings ------------------------------------------------------------------

    @Override
    protected void afterStep(double dt) {
        volts = busVolts.mean();
        meanAmps = amps.mean();
        meanForce = force.mean();
        double x = meanAmps / Math.max(1, motors / series) / MOTOR_AMPS;
        double steady = AMBIENT_C + RISE_C * x * x;
        temperatureC += (steady - temperatureC) * (1 - Math.exp(-dt / HEATS_SECONDS));
    }

    /** Volts between the collectors and the wheels over the last tick. */
    public double volts() {
        return volts;
    }

    /** What the train draws from the line, amps; negative when it gives some back. */
    public double amps() {
        return meanAmps * (volts < 0 ? -1 : 1);
    }

    /** What the motors pushed the train with over the last tick, newtons; negative when they braked it. */
    public double force() {
        return meanForce;
    }

    /** Watts from the line; negative when it gives some back. */
    public double watts() {
        return volts * meanAmps;
    }

    /** Whether it is on a line with enough volts for its motors. */
    public boolean isLive() {
        return isOnLine() && Math.abs(volts) >= LEAST_VOLTS && motors > 0 && bears(Math.abs(volts), motors);
    }

    public double temperatureC() {
        return temperatureC;
    }

    public void setTemperatureC(double temperatureC) {
        this.temperatureC = temperatureC;
    }

    /** Whether the line has more volts than the motors, all in series, can take. */
    public boolean isOverVolts() {
        return motors > 0 && !bears(Math.abs(volts), motors);
    }

    /** The most volts its motors can be switched on to, all of them in series. */
    public double mostVolts() {
        return HIGHEST_VOLTS * motors;
    }

    public TractionMotor.Mode mode() {
        return element == null ? TractionMotor.Mode.OPEN : element.mode();
    }

    /** Motors in each string now. */
    public int series() {
        return series;
    }

    /** Steps of the starting resistor now in circuit, 0 for none. */
    public int resistorStep() {
        return mode() == TractionMotor.Mode.PULLING ? step : 0;
    }

    /** The part of the current that the fields get, 1 unless they are weakened. */
    public double fieldShare() {
        return fieldShare;
    }
}
