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
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import io.github.bernasdzn.voltaic.solver.grid.Signal;

/**
 * A thermopile: four hundred thermocouples of zinc antimonide and constantan between a hot plate
 * and a finned cold plate, as in the lamp-heated radio generators of the 1950s. It makes DC from
 * the difference in temperature between the plates and from nothing else. Terminal 0 is positive.
 * <ul>
 *   <li><b>Voltage.</b> Each couple gives the integral of {@link #seebeck} from the cold to the hot
 *   temperature, about 0.25 mV a kelvin. The couples stand in two sections of 200, in series for
 *   the full voltage or in parallel for half of it at a quarter of the resistance; either way the
 *   most it can give is the same.</li>
 *   <li><b>Resistance.</b> The legs and their joints, rising with temperature. A load of the same
 *   resistance takes the most power; a short circuit takes no more than the legs allow and does
 *   no harm.</li>
 *   <li><b>Heat.</b> Each plate is one lump of metal with its own reservoir ({@link #setSurroundings}).
 *   Heat flows through the legs by conduction, and the current carries more of it: the Peltier heat
 *   at each junction, the Thomson heat along the legs and the Joule heat in them are all accounted
 *   for, so what enters the hot plate less what leaves the cold one is exactly what goes out
 *   through the terminals. A thermopile under load runs a little cooler than an idle one, and one
 *   that is driven from outside pumps heat.</li>
 *   <li><b>Overheating.</b> Zinc antimonide loses its zinc above about 450 &deg;C and comes apart at
 *   {@link #MELTING_POINT}. The loss follows Arrhenius: hours at 450 &deg;C, minutes at 500 &deg;C. It
 *   thins the legs, so the resistance rises until the pile is an open circuit.</li>
 * </ul>
 * The heat balance is solved once a tick from the mean current and the mean of its square.
 */
public class ThermopileDevice extends TwoTerminalDevice<Resistor> {
    /** Thermocouples in both sections together. */
    public static final int COUPLES = 400;
    /** Length of a leg from plate to plate, m. */
    static final double LEG_LENGTH = 0.02;
    /** Cross-section of a zinc antimonide leg, m&sup2;. */
    static final double ZNSB_AREA = 2.2e-5;
    /** Cross-section of a constantan leg, m&sup2;: thin, for constantan conducts heat far better. */
    static final double CONSTANTAN_AREA = 0.85e-6;
    /** Resistance of the soldered joints of one couple, ohms. */
    static final double JOINT_RESISTANCE = 2.5e-3;
    /** Heat that leaks through the packing between the legs, W/K. */
    static final double PACKING_LEAK = 0.15;
    /** Heat capacity of the hot plate, J/K. */
    public static final double HOT_CAPACITY = 150;
    /** Heat capacity of the cold plate and its fins, J/K. */
    public static final double COLD_CAPACITY = 400;
    /** Where zinc antimonide comes apart, &deg;C. */
    public static final double MELTING_POINT = 546;
    /** Seconds the legs last at 500 &deg;C, and the activation temperature of the loss, K. */
    static final double LIFE_AT_500 = 300;
    static final double ACTIVATION = 27_770;
    public static final double AMBIENT = 20;

    /** Resistance of a pile that has come apart. */
    private static final double OPEN = 1e9;
    /** The resistance is stamped anew once it has moved by this much of itself. */
    private static final double RESTAMP = 0.005;
    private static final double KELVIN = 273.15;

    private boolean series;
    private double hot = AMBIENT;
    private double cold = AMBIENT;
    private double wear;

    // until it is told: standing on a floor, five sides in still air
    private double hotConductance = 0.3;
    private double hotReservoir = AMBIENT;
    private double coldConductance = 6;
    private double coldReservoir = AMBIENT;

    // as the circuit has them: the heat balance must use the same figures
    private double emf;
    private double resistance;

    private VoltageSource source;
    private Signal squareSignal;
    private double heatIn;
    private double heatOut;

    /** @param series whether the two sections are in series (full voltage) or in parallel (half) */
    public ThermopileDevice(long id, boolean series) {
        super(id);
        this.series = series;
        settle(true);
    }

    // ---- the materials ----------------------------------------------------------------

    /** Seebeck coefficient of a couple at {@code t} &deg;C, V/K: doped zinc antimonide less constantan. */
    public static double seebeck(double t) {
        return (215 + 0.272 * t - 2.74e-4 * t * t) * 1e-6;
    }

    /** Voltage of one couple between {@code tc} and {@code th} &deg;C: {@link #seebeck} integrated. */
    public static double coupleVoltage(double tc, double th) {
        return primitive(th) - primitive(tc);
    }

    private static double primitive(double t) {
        return (215 + (0.136 - 2.74e-4 / 3 * t) * t) * t * 1e-6;
    }

    /** Resistance of all the couples in series, ohms, with the legs at {@code mean} &deg;C on average. */
    private double legResistance(double mean) {
        double znsb = 2.0e-5 * (1 + 0.0022 * (mean - 27)), constantan = 4.9e-7;
        return COUPLES * (znsb * LEG_LENGTH / (ZNSB_AREA * (1 - wear)) + constantan * LEG_LENGTH / CONSTANTAN_AREA
            + JOINT_RESISTANCE);
    }

    /** Heat the legs and their packing conduct from plate to plate, W/K. */
    private double conductance(double mean) {
        double znsb = 1 + 360 / (mean + KELVIN), constantan = 19.5 + 0.035 * (mean - 23);
        return COUPLES * (znsb * ZNSB_AREA * (1 - wear) + constantan * CONSTANTAN_AREA) / LEG_LENGTH + PACKING_LEAK;
    }

    /** Seconds the legs last with their hot ends at {@code t} &deg;C. */
    public static double life(double t) {
        return t >= MELTING_POINT ? 0
            : LIFE_AT_500 * Math.exp(ACTIVATION * (1 / (t + KELVIN) - 1 / (500 + KELVIN)));
    }

    // ---- what the world does to it ----------------------------------------------------

    /**
     * What the plates touch: the heat that reaches the hot plate per kelvin and the temperature it
     * comes from, and the same for the cold plate. Game thread, between ticks.
     */
    public void setSurroundings(double hotConductance, double hotReservoir, double coldConductance,
                                double coldReservoir) {
        this.hotConductance = hotConductance;
        this.hotReservoir = hotReservoir;
        this.coldConductance = coldConductance;
        this.coldReservoir = coldReservoir;
    }

    /** Puts the two sections in series (full voltage) or in parallel (half the voltage). */
    public void setSeries(boolean series) {
        this.series = series;
        settle(true);
    }

    /** Restores saved state: the plates' temperatures in &deg;C and the wear, 0 to 1. */
    public void restore(double hot, double cold, double wear) {
        this.hot = hot;
        this.cold = cold;
        this.wear = Math.max(0, Math.min(1, wear));
        settle(true);
    }

    /** New legs. The plates keep their temperature. */
    public void repair() {
        wear = 0;
        settle(true);
    }

    // ---- the circuit ------------------------------------------------------------------

    @Override
    protected Resistor createElement(Circuit circuit, int a, int b) {
        int mid = circuit.addNode();
        source = circuit.add(new VoltageSource(b, mid, emf));
        return circuit.add(new Resistor(a, mid, resistance));
    }

    @Override
    protected void builtExtra(Circuit circuit, int[] t) {
        Resistor legs = element;
        squareSignal = measure(() -> {
            double i = legs.current();
            return i * i;
        });
    }

    @Override
    protected double elementVoltage() {
        return element.voltageDiff() + source.voltage();
    }

    /** Puts the voltage and resistance the plates' temperatures give into the circuit. */
    private void settle(boolean exact) {
        boolean open = isBurnt();
        double couples = COUPLES * coupleVoltage(cold, hot);
        emf = open ? 0 : series ? couples : couples / 2;
        double r = open ? OPEN : legResistance((hot + cold) / 2) * (series ? 1 : 0.25);
        if (exact || Math.abs(r - resistance) > RESTAMP * resistance) {
            resistance = r;
            if (element != null) {
                element.setResistance(r);
            }
        }
        if (source != null) {
            source.setVoltage(emf);
        }
    }

    @Override
    protected void afterStep(double dt) {
        super.afterStep(dt);
        // current through each leg, out of the positive terminal counted positive
        double legs = series ? 1 : 2;
        advanceThermal(-meter.current().timeMean() / legs, squareSignal.timeMean() / (legs * legs), dt);
    }

    /**
     * Advances the plates by {@code dt} seconds with a mean current {@code amps} in every leg whose
     * square has the mean {@code squared}. {@link #afterStep} calls it once a tick; tests may call it
     * to warm a pile up quickly.
     */
    public void advanceThermal(double amps, double squared, double dt) {
        double legFactor = series ? 1 : 4;
        double couples = emf * (series ? 1 : 2);
        double joule = isBurnt() ? 0 : squared * resistance * legFactor;
        double peltierHot = COUPLES * seebeck(hot) * (hot + KELVIN);
        double peltierCold = COUPLES * seebeck(cold) * (cold + KELVIN);
        // what the junctions take in less what the legs turn into electricity: heat the current drops on its way
        double thomson = peltierHot - peltierCold - couples;
        double fromHot = isBurnt() ? 0 : (peltierHot - thomson / 2) * amps - joule / 2;
        double toCold = isBurnt() ? 0 : (peltierCold + thomson / 2) * amps + joule / 2;

        // both plates at the end of the step, whatever its length
        double k = conductance((hot + cold) / 2);
        double a = HOT_CAPACITY / dt + hotConductance + k;
        double b = COLD_CAPACITY / dt + coldConductance + k;
        double p = HOT_CAPACITY / dt * hot + hotConductance * hotReservoir - fromHot;
        double q = COLD_CAPACITY / dt * cold + coldConductance * coldReservoir + toCold;
        double det = a * b - k * k;
        hot = (p * b + k * q) / det;
        cold = (a * q + k * p) / det;
        heatIn = hotConductance * (hotReservoir - hot);
        heatOut = coldConductance * (cold - coldReservoir);

        double hottest = Math.max(hot, cold);
        boolean was = isBurnt();
        wear = hottest >= MELTING_POINT ? 1 : Math.min(1, wear + dt / life(hottest));
        settle(was != isBurnt());
    }

    // ---- readings ---------------------------------------------------------------------

    public boolean isSeries() {
        return series;
    }

    /** Hot plate, &deg;C. */
    public double hotTemperature() {
        return hot;
    }

    /** Cold plate, &deg;C. */
    public double coldTemperature() {
        return cold;
    }

    /** Voltage it makes, before its own resistance takes its share. */
    public double emf() {
        return emf;
    }

    /** Its own resistance, ohms. */
    public double internalResistance() {
        return resistance;
    }

    /** The most it can give at these temperatures, watts: to a load of its own resistance. */
    public double matchedPower() {
        return emf * emf / (4 * resistance);
    }

    /** Power delivered to the network over the last tick, watts. */
    public double outputPower() {
        return -power();
    }

    /** Heat taken in by the hot plate over the last tick, watts. */
    public double heatIn() {
        return heatIn;
    }

    /** Heat given off by the cold plate over the last tick, watts. */
    public double heatOut() {
        return heatOut;
    }

    /** How much of the legs is gone, 0 to 1. */
    public double wear() {
        return wear;
    }

    /** Whether the legs have come apart. */
    public boolean isBurnt() {
        return wear >= 1;
    }

    public double hotConductance() {
        return hotConductance;
    }

    public double hotReservoir() {
        return hotReservoir;
    }

    public double coldConductance() {
        return coldConductance;
    }

    public double coldReservoir() {
        return coldReservoir;
    }

    /** Nothing it does follows audio: a source. */
    @Override
    public boolean hearsSwings() {
        return false;
    }
}
