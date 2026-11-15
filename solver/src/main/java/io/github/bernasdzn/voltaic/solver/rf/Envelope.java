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

import io.github.bernasdzn.voltaic.solver.Stamper;

/** Stamping helpers for the carrier band's envelope pairs. */
final class Envelope {
    private Envelope() {}

    /**
     * Stamps a complex admittance {@code y = g + jb} between nodes a and b of the band:
     * the envelope current from a to b is {@code y (Va - Vb)}, i.e.
     * <pre>
     *   Ii = g dVi - b dVq
     *   Iq = g dVq + b dVi
     * </pre>
     */
    static void admittance(Stamper s, int ai, int bi, int aq, int bq, double g, double b) {
        s.stampConductance(ai, bi, g);
        s.stampConductance(aq, bq, g);
        if (b != 0) {
            // Ii depends on -b dVq
            s.stampMatrix(ai, aq, -b);
            s.stampMatrix(ai, bq, b);
            s.stampMatrix(bi, aq, b);
            s.stampMatrix(bi, bq, -b);
            // Iq depends on +b dVi
            s.stampMatrix(aq, ai, b);
            s.stampMatrix(aq, bi, -b);
            s.stampMatrix(bq, ai, -b);
            s.stampMatrix(bq, bi, b);
        }
    }

    /** A complex current source {@code (ji, jq)} from a, through the source, into b. */
    static void currentSource(Stamper s, int ai, int bi, int aq, int bq, double ji, double jq) {
        s.stampCurrentSource(ai, bi, ji);
        s.stampCurrentSource(aq, bq, jq);
    }

    /**
     * Stamps a complex transadmittance {@code y = g + jb}: an envelope current
     * {@code y (V_inA - V_inB)} leaving node outA and entering node outB.
     */
    static void transadmittance(Stamper s, int oai, int obi, int oaq, int obq, int iai, int ibi, int iaq, int ibq,
                                double g, double b) {
        vccs(s, oai, obi, iai, ibi, g);
        vccs(s, oaq, obq, iaq, ibq, g);
        if (b != 0) {
            vccs(s, oai, obi, iaq, ibq, -b);
            vccs(s, oaq, obq, iai, ibi, b);
        }
    }

    private static void vccs(Stamper s, int oa, int ob, int ia, int ib, double g) {
        s.stampMatrix(oa, ia, g);
        s.stampMatrix(oa, ib, -g);
        s.stampMatrix(ob, ia, -g);
        s.stampMatrix(ob, ib, g);
    }
}
