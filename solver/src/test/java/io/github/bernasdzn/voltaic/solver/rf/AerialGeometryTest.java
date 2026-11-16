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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Aerial impedances and coupling against textbook short-aerial results. */
class AerialGeometryTest {
    private static final double C = AerialGeometry.LIGHT;

    private static AerialGeometry vertical(double x, double height) {
        return AerialGeometry.fedAt(x, 0, 0, 0, 1e-3).wire(x, 0, 0, x, height, 0).build();
    }

    @Test
    void aShortVerticalHasTheTextbookRadiationResistance() {
        AerialGeometry a = vertical(0, 10);
        double f = 1e6, lambda = C / f;
        // uniform charge along a short vertical: current falls linearly, effective height l/2
        double expected = 40 * Math.PI * Math.PI * Math.pow(10 / lambda, 2);
        assertEquals(expected, a.radiationResistance(f), 0.03 * expected);
        assertEquals(5, a.effectiveHeight(f), 0.1);
        // and its series inductance is a third of the wire's
        double perMetre = AerialGeometry.MU0 / (2 * Math.PI);
        assertTrue(a.inductance() > perMetre * 10 / 3 * 4 && a.inductance() < perMetre * 10 / 3 * 12,
            "L " + a.inductance());
        assertTrue(a.capacitance() > 40e-12 && a.capacitance() < 150e-12, "C " + a.capacitance());
    }

    @Test
    void anInvertedLRadiatesFromItsDownLead() {
        // 20 m lead-in up to a 40 m flat top, 20 m up: the top adds capacitance, so more
        // current reaches the top of the down lead than in a bare vertical
        AerialGeometry l = AerialGeometry.fedAt(0, 0, 0, 0, 1e-3)
            .wire(0, 0, 0, 0, 20, 0).wire(0, 20, 0, 40, 20, 0).build();
        AerialGeometry v = vertical(0, 20);
        double f = 1e6;
        assertTrue(l.effectiveHeight(f) > 1.4 * v.effectiveHeight(f), l.effectiveHeight(f) + " vs " + v.effectiveHeight(f));
        assertTrue(l.effectiveHeight(f) < 20, "never above the down lead's height");
        assertTrue(l.capacitance() > 2 * v.capacitance());
    }

    @Test
    void farApartTwoVerticalsCoupleAsTheRadiationFieldSays() {
        double f = 3e6, lambda = C / f, d = 2000;
        AerialGeometry tx = vertical(0, 10), rx = vertical(d, 6);
        double[] z = AerialGeometry.mutual(tx, rx, f);
        double expected = 120 * Math.PI * tx.effectiveHeight(f) * rx.effectiveHeight(f) / (lambda * d);
        assertEquals(expected, Math.hypot(z[0], z[1]), 0.05 * expected);
        // reciprocity
        double[] back = AerialGeometry.mutual(rx, tx, f);
        assertEquals(Math.hypot(z[0], z[1]), Math.hypot(back[0], back[1]), 1e-3 * expected);
    }

    @Test
    void closeByTheCouplingIsTheStaticOneAndFallsFast() {
        double f = 600e3;
        AerialGeometry tx = vertical(0, 10);
        double near = Math.hypot(AerialGeometry.mutual(tx, vertical(20, 10), f)[0],
            AerialGeometry.mutual(tx, vertical(20, 10), f)[1]);
        double mid = Math.hypot(AerialGeometry.mutual(tx, vertical(40, 10), f)[0],
            AerialGeometry.mutual(tx, vertical(40, 10), f)[1]);
        double far = Math.hypot(AerialGeometry.mutual(tx, vertical(4000, 10), f)[0],
            AerialGeometry.mutual(tx, vertical(4000, 10), f)[1]);
        assertTrue(near / mid > 4, "induction field: faster than 1/r close by (" + near / mid + ")");
        assertTrue(mid / far > 20, "far field still reaches: " + far + " ohm at 4 km");
    }
}
