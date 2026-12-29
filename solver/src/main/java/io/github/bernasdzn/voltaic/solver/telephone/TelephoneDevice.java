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
package io.github.bernasdzn.voltaic.solver.telephone;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Inductor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.Switch;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import java.util.ArrayList;
import java.util.List;

/**
 * A dial telephone on its two wires. It has no supply: the exchange's battery feeds it over the line.
 *
 * <pre>
 *  a o--+--- C1 --- bell --- hook (on) ---+--o b
 *       |                                 |
 *       +--- 0.1 uF --- 100 ohm ----------+          (takes the sparks)
 *       |                                 |
 *       +--- hook (off), dial --- x       |
 *            x --- 47 --- p --- carbon microphone --- b
 *                         p --- 47 --- y --- 2 uF --- 120 --- b     (as good as the line, to the microphone)
 *            x --- 2.2 uF --- earpiece --- y
 * </pre>
 *
 * What the microphone puts out goes half into the line and half into a balance made to be like it, and the earpiece
 * sits between the two: it hears what comes in over the line, and little of what is said into its own microphone.
 * While the dial is away from rest a contact shorts the earpiece, or each pulse would crack in it.
 */
public class TelephoneDevice extends Device {
    private static final double BELL_OHMS = 1000, BELL_HENRIES = 8, BELL_FARADS = 1e-6;
    private static final double MICROPHONE_OHMS = 100, ARM_OHMS = 47;
    private static final double EARPIECE_OHMS = 150, EARPIECE_SECONDS = 3e-5;
    /** The current in the earpiece that is as loud as it gets, A. */
    private static final double LOUD_AMPS = 0.7e-3;

    private final Dial dial = new Dial();
    private final Bell bell = new Bell();
    private final Earpiece heard = new Earpiece(LOUD_AMPS);
    private final List<float[]> toHear = new ArrayList<>();
    private boolean offHook;
    private LineContact contact;
    private RelayWinding ringer;
    private Resistor earpiece;
    private Switch hush;
    private Transmitter microphone;
    private Capacitor ringerCapacitor, spark, balance, coupling;
    private double chargedRinger, chargedSpark, chargedBalance, chargedCoupling;
    private Circuit circuit;
    private double lineVolts;
    private double lineAmps;

    public TelephoneDevice(long id) {
        super(id);
    }

    @Override
    public int terminalCount() {
        return 2;
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        this.circuit = circuit;
        int a = t[0], b = t[1];
        int c = circuit.addNode();
        ringerCapacitor = circuit.add(new Capacitor(a, c, BELL_FARADS, chargedRinger));
        ringer = circuit.add(new RelayWinding(c, b, BELL_OHMS, BELL_HENRIES, !offHook, 0));
        int q = circuit.addNode();
        spark = circuit.add(new Capacitor(a, q, 1e-7, chargedSpark));
        circuit.add(new Resistor(q, b, 100));
        int x = circuit.addNode(), p = circuit.addNode(), y = circuit.addNode(), z = circuit.addNode(), e = circuit.addNode(),
            f = circuit.addNode();
        contact = circuit.add(new LineContact(a, x, dial, offHook));
        circuit.add(new Resistor(x, p, ARM_OHMS));
        microphone = circuit.add(new Transmitter(p, b, MICROPHONE_OHMS));
        circuit.add(new Resistor(p, y, ARM_OHMS));
        balance = circuit.add(new Capacitor(y, z, 2e-6, chargedBalance));
        circuit.add(new Resistor(z, b, 120));
        coupling = circuit.add(new Capacitor(x, e, 2.2e-6, chargedCoupling));
        earpiece = circuit.add(new Resistor(e, f, EARPIECE_OHMS));
        circuit.add(new Inductor(f, y, EARPIECE_OHMS * EARPIECE_SECONDS));
        hush = circuit.add(new Switch(e, y, dial.holes() > 0, 0.5, 1e9));
    }

    // ---- by hand ----------------------------------------------------------------

    /** Lifts the handset or puts it back. */
    public void setOffHook(boolean offHook) {
        if (this.offHook == offHook) {
            return;
        }
        this.offHook = offHook;
        if (!offHook) {
            dial.rest();
        }
        if (contact != null) {
            contact.setOffHook(offHook);
            ringer.connect(!offHook);
        }
    }

    public boolean isOffHook() {
        return offHook;
    }

    /** Dials a digit, 0 to 9; the dial takes them one after the other. False if it was one too many. */
    public boolean dial(int digit) {
        return dial.dial(digit);
    }

    /** Holes the dial was turned by for the digit under way (10 for a 0), or 0 while it is at rest. */
    public int dialling() {
        return dial.holes();
    }

    /** Seconds since a finger began to turn it for that digit. */
    public double dialClock() {
        return dial.clock();
    }

    /** The next tick's sound at the microphone, in pascals (see {@link io.github.bernasdzn.voltaic.solver.element.CarbonMicrophone#hear}). */
    public void hear(float[] pascals) {
        if (offHook) {
            toHear.add(pascals);
        }
    }

    /** A struck note instead. */
    public void hear(double pascals, double hertz) {
        if (offHook && microphone != null) {
            microphone.hear(pascals, hertz, circuit.time());
        }
    }

    // ---- what comes of it -------------------------------------------------------

    @Override
    protected void beforeStep(double dt) {
        for (float[] sound : toHear) {
            microphone.hear(sound, circuit.time());
        }
        toHear.clear();
    }

    @Override
    protected boolean samplesSubSteps() {
        return true;
    }

    @Override
    protected void subStep(double time, double dt) {
        if (hush.isClosed() != dial.holes() > 0) {
            hush.setClosed(dial.holes() > 0);
        }
        if (offHook) {
            heard.sample(dt, earpiece.current(), microphone.pressure());
        }
        if (!offHook || !bell.isStill()) {
            bell.step(ringer.current(), dt);
        }
    }

    @Override
    public boolean carriesSound() {
        return offHook;
    }

    @Override
    protected void afterStep(double dt) {
        lineVolts = network().meanPortVoltage(this, 0);
        lineAmps = offHook ? contact.current() : 0;
        chargedRinger = ringerCapacitor.voltageDiff();
        chargedSpark = spark.voltageDiff();
        chargedBalance = balance.voltageDiff();
        chargedCoupling = coupling.voltageDiff();
    }

    /** What the earpiece sounded like since the last call, -1..1 of its loudest, without the speaker's own voice (see {@link Earpiece}). */
    public float[] takeAudio() {
        return heard.take();
    }

    /** What the bell sounded like since the last call; empty when it was still. */
    public float[] takeBell() {
        return bell.take();
    }

    /** How often the hammer hit a gong since the last call. */
    public int takeStrikes() {
        return bell.takeStrikes();
    }

    public double lineVolts() {
        return lineVolts;
    }

    /** The current in the line with the handset off the hook, A. */
    public double lineAmps() {
        return lineAmps;
    }
}
