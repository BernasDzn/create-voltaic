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
package io.github.bernasdzn.voltaic.solver.rf;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The loop aerial's frame: its inductance, and its figure-of-eight with nulls along its bearing. */
class LoopFrameTest {
    static final double F = 650e3;

    private static AerialGeometry loopAt(double x, double z, double bearingDeg) {
        double[] plus = {x - 0.5 + 5 / 16.0, 3 / 16.0, z - 0.5 + 3 / 16.0};
        double[] minus = {x - 0.5 + 11 / 16.0, 3 / 16.0, z - 0.5 + 3 / 16.0};
        return AerialGeometry.loop(LoopFrame.path(plus, minus, x - 0.5, 0, z - 0.5, Math.toRadians(bearingDeg)), 0,
            LoopFrame.WIRE_RADIUS);
    }

    private static AerialGeometry mast(double x, double z) {
        return AerialGeometry.fedAt(x, 1, z, 0, 1e-3).wire(x, 1, z, x, 12, z).wire(x, 12, z, x + 20, 12, z).build();
    }

    @Test
    void itIsACoilOfAFewMicrohenries() {
        AerialGeometry g = loopAt(0, 0, 0);
        System.out.printf("loop: %.1f m of wire, L %.2f uH, Rrad %.3g ohm, wire %.3g ohm at 650 kHz%n", g.length(),
            g.inductance() * 1e6, g.radiationResistance(F), g.wireResistance(F));
        assertTrue(g.isLoop());
        assertTrue(g.inductance() > 3e-6 && g.inductance() < 30e-6, "L " + g.inductance());
    }

    @Test
    void itHearsNothingAlongItsBearing() {
        // a plain vertical transmitting aerial due north of the loop, 60 m away (a flat top
        // has horizontal current, whose field fills the nulls in, as on real loops)
        AerialGeometry tx = AerialGeometry.fedAt(0, 1, -60, 0, 1e-3).wire(0, 1, -60, 0, 14, -60).build();
        double[] heard = new double[36];
        double most = 0;
        for (int k = 0; k < 36; k++) {
            double[] z = AerialGeometry.mutual(tx, loopAt(0, 0, k * 10), F);
            heard[k] = Math.hypot(z[0], z[1]);
            most = Math.max(most, heard[k]);
        }
        for (int k = 0; k < 36; k += 3) {
            System.out.printf("  bearing %3d: %.3g ohm%n", k * 10, heard[k]);
        }
        // bearing 0 and 180 point the null at it; 90 and 270 put it in the loop's plane
        assertTrue(heard[0] < 0.05 * most, "a null due north: " + heard[0] / most);
        assertTrue(heard[18] < 0.05 * most, "and due south: " + heard[18] / most);
        assertTrue(heard[9] > 0.9 * most && heard[27] > 0.9 * most, "loudest side on");
        // a figure of eight: |sin| of the angle off the null
        assertTrue(Math.abs(heard[3] / most - Math.sin(Math.toRadians(30))) < 0.1, "30 degrees off: " + heard[3] / most);
        // and a mast hears it far better than the little loop does
        double[] m = AerialGeometry.mutual(tx, mast(0, 0), F);
        System.out.printf("  a mast instead: %.3g ohm%n", Math.hypot(m[0], m[1]));
    }
}
