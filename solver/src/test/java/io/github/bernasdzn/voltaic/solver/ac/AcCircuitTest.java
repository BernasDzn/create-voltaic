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
package io.github.bernasdzn.voltaic.solver.ac;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.ac.element.AcFuse;
import io.github.bernasdzn.voltaic.solver.ac.element.AcLamp;
import io.github.bernasdzn.voltaic.solver.ac.element.AcSource;
import io.github.bernasdzn.voltaic.solver.ac.element.AcTransformer;
import io.github.bernasdzn.voltaic.solver.ac.element.InductionMotor;
import io.github.bernasdzn.voltaic.solver.ac.element.RlcBranch;
import io.github.bernasdzn.voltaic.solver.element.Lamp;
import org.junit.jupiter.api.Test;

class AcCircuitTest {
    private static final double DT = 0.05;

    @Test
    void complexArithmetic() {
        Complex a = new Complex(3, 4);
        assertEquals(5, a.abs(), 1e-12);
        Complex q = a.div(new Complex(1, 2));
        assertEquals(2.2, q.re(), 1e-12);
        assertEquals(-0.4, q.im(), 1e-12);
        assertEquals(25, a.times(a.conj()).re(), 1e-12);
    }

    @Test
    void resistiveDivider() {
        AcCircuit c = new AcCircuit();
        int a = c.addNode(), b = c.addNode();
        AcSource src = c.add(new AcSource(a, AcCircuit.GROUND, Complex.real(100), 0, 0));
        c.add(RlcBranch.resistor(a, b, 1));
        c.add(RlcBranch.resistor(b, AcCircuit.GROUND, 1));
        assertTrue(c.step(DT).ok());
        assertEquals(50, c.nodeVoltage(b).re(), 1e-6);
        assertEquals(0, c.nodeVoltage(b).im(), 1e-9);
        // the source delivers 5 kW, so it absorbs -5 kW
        assertEquals(-5000, src.power().re(), 1e-3);
    }

    @Test
    void inductiveLoadLagsByItsAngle() {
        AcCircuit c = new AcCircuit();
        c.setFrequency(50);
        int a = c.addNode();
        c.add(new AcSource(a, AcCircuit.GROUND, Complex.real(230), 0, 0));
        RlcBranch load = c.add(new RlcBranch(a, AcCircuit.GROUND, 10, 10 / (2 * Math.PI * 50), 0));
        c.step(DT);
        assertEquals(230 / (10 * Math.sqrt(2)), load.current().abs(), 1e-6);
        assertEquals(-Math.PI / 4, load.current().arg(), 1e-9);
        // reactive power is absorbed by the coil: Q = I^2 X
        assertEquals(load.current().abs2() * 10, load.power().im(), 1e-6);
        assertEquals(load.current().abs2() * 10, load.power().re(), 1e-6);
    }

    @Test
    void seriesResonanceCancelsReactance() {
        AcCircuit c = new AcCircuit();
        c.setFrequency(50);
        double w = 2 * Math.PI * 50;
        double l = 0.1, cap = 1 / (w * w * l);
        int a = c.addNode();
        c.add(new AcSource(a, AcCircuit.GROUND, Complex.real(100), 0, 0));
        RlcBranch rlc = c.add(new RlcBranch(a, AcCircuit.GROUND, 5, l, cap));
        c.step(DT);
        assertEquals(20, rlc.current().abs(), 1e-6);
        c.setFrequency(0);
        c.step(DT);
        assertEquals(0, rlc.current().abs(), 1e-6, "a capacitor blocks DC");
    }

    @Test
    void sourceImpedanceDropsTerminalVoltage() {
        AcCircuit c = new AcCircuit();
        c.setFrequency(50);
        int a = c.addNode();
        double xs = 1;
        c.add(new AcSource(a, AcCircuit.GROUND, Complex.real(240), 0, xs / (2 * Math.PI * 50)));
        c.add(RlcBranch.resistor(a, AcCircuit.GROUND, 1e12));
        c.step(DT);
        assertEquals(240, c.nodeVoltage(a).abs(), 1e-6, "open circuit shows the EMF");

        AcCircuit c2 = new AcCircuit();
        c2.setFrequency(50);
        int b = c2.addNode();
        c2.add(new AcSource(b, AcCircuit.GROUND, Complex.real(240), 0, xs / (2 * Math.PI * 50)));
        c2.add(RlcBranch.resistor(b, AcCircuit.GROUND, 1));
        c2.step(DT);
        assertEquals(240 / Math.sqrt(2), c2.nodeVoltage(b).abs(), 1e-6);
    }

    @Test
    void transformerStepsDownAndConservesPower() {
        AcCircuit c = new AcCircuit();
        c.setFrequency(50);
        int p = c.addNode(), s = c.addNode(), sn = c.addNode();
        AcSource src = c.add(new AcSource(p, AcCircuit.GROUND, Complex.real(2400), 0, 0));
        AcTransformer t = c.add(AcTransformer.rated(p, AcCircuit.GROUND, s, sn, 2400, 240, 10_000, 50));
        RlcBranch load = c.add(RlcBranch.resistor(s, sn, 240 * 240 / 10_000.0));
        assertTrue(c.step(DT).ok());

        double vs = t.secondaryVoltage().abs();
        assertTrue(vs > 0.97 * 240 && vs < 240, "full load sags by a percent or so: " + vs);
        assertEquals(load.current().abs(), t.secondaryCurrent().abs(), 1e-6);
        double in = -src.power().re();
        double out = load.power().re();
        assertTrue(in > out && in < out * 1.02, "losses are about 1%: in " + in + " out " + out);
        assertEquals(in - out, t.power().re(), 1e-2);
    }

    @Test
    void transformerPassesNoDc() {
        AcCircuit c = new AcCircuit();
        c.setFrequency(0);
        int p = c.addNode(), s = c.addNode();
        c.add(new AcSource(p, AcCircuit.GROUND, Complex.real(12), 0.5, 0));
        AcTransformer t = c.add(AcTransformer.rated(p, AcCircuit.GROUND, s, AcCircuit.GROUND, 120, 12, 500, 50));
        c.add(RlcBranch.resistor(s, AcCircuit.GROUND, 10));
        c.step(DT);
        assertEquals(0, t.secondaryVoltage().abs(), 1e-3);
        assertTrue(t.primaryCurrent().abs() > 20, "the primary is a dead short on DC");
    }

    @Test
    void inductionMotorCurrentsAndPower() {
        double v = 400, va = 20_000;
        InductionMotor[] m = new InductionMotor[1];
        AcCircuit c = new AcCircuit();
        c.setFrequency(50);
        int a = c.addNode();
        c.add(new AcSource(a, AcCircuit.GROUND, Complex.real(v), 0, 0));
        m[0] = c.add(new InductionMotor(a, AcCircuit.GROUND, v, va, 50));
        double rated = va / v;

        m[0].setSlip(1);
        c.step(DT);
        double starting = m[0].current().abs();
        assertTrue(starting > 4 * rated && starting < 8 * rated, "locked-rotor current " + starting / rated + " pu");
        double startPf = m[0].power().re() / m[0].power().abs();

        m[0].setSlip(0.03);
        c.step(DT);
        double shaft = m[0].shaftPower();
        assertTrue(shaft > 0.6 * va && shaft < 1.1 * va, "shaft power at 3% slip " + shaft / va + " pu");
        assertTrue(m[0].power().re() > shaft, "input covers the losses");
        double pf = m[0].power().re() / m[0].power().abs();
        assertTrue(pf > 0.75 && pf > startPf, "running power factor " + pf);

        m[0].setSlip(0);
        c.step(DT);
        assertTrue(m[0].current().abs() < 0.5 * rated, "no-load current is the magnetising current");
        assertEquals(0, m[0].shaftPower(), 1);

        m[0].setSlip(-0.02);
        c.step(DT);
        assertTrue(m[0].power().re() < 0, "driven past synchronous speed it generates");
    }

    @Test
    void lampSettlesAtRatedTemperature() {
        AcCircuit c = new AcCircuit();
        int a = c.addNode();
        c.add(new AcSource(a, AcCircuit.GROUND, Complex.real(120), 0, 0));
        AcLamp lamp = c.add(new AcLamp(a, AcCircuit.GROUND, 120, 60));
        for (int i = 0; i < 40; i++) {
            c.step(DT);
        }
        assertEquals(Lamp.RATED_FILAMENT_K, lamp.temperature(), 5);
        assertEquals(60, lamp.power().re(), 0.5);
        assertEquals(1, lamp.brightness(), 0.02);
    }

    @Test
    void fuseBlowsOnOverload() {
        AcCircuit c = new AcCircuit();
        int a = c.addNode(), b = c.addNode();
        c.add(new AcSource(a, AcCircuit.GROUND, Complex.real(100), 0, 0));
        AcFuse f = c.add(new AcFuse(a, b, 10));
        c.add(RlcBranch.resistor(b, AcCircuit.GROUND, 100 / 30.0));
        double t = 0;
        while (!f.isBlown() && t < 10) {
            c.step(DT);
            t += DT;
        }
        assertTrue(f.isBlown());
        assertTrue(t > 0.5 && t < 2.5, "3x rating blows in about a second: " + t);
        c.step(DT);
        assertTrue(f.current().abs() < 1e-3);
    }
}
