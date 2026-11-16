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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.element.VacuumTube;
import io.github.bernasdzn.voltaic.solver.rf.AerialGeometry;
import io.github.bernasdzn.voltaic.solver.rf.RadioField;
import org.junit.jupiter.api.Test;

/** A transmitter board and a receiver board, each with an aerial in the world, talking through the field. */
class RadioLinkTest {
    private static final double TICK = 0.05;

    private static int index(BoardDesign d, Kind kind) {
        for (int i = 0; i < d.parts().size(); i++) {
            if (d.parts().get(i).kind() == kind) {
                return i;
            }
        }
        throw new AssertionError("no " + kind);
    }

    private static int aerialPin(BoardDesign d) {
        for (int i = 0; i < d.pins().size(); i++) {
            if (d.pins().get(i).kind() == BoardDesign.PinKind.AERIAL) {
                return i;
            }
        }
        throw new AssertionError("no aerial post");
    }

    /** An inverted L: a lead-in up from the board at x to 12 m, then 30 m of flat top. */
    private static AerialGeometry invertedL(double x) {
        return AerialGeometry.fedAt(x, 1, 0, 0, 1e-3).wire(x, 1, 0, x, 12, 0).wire(x, 12, 0, x, 12, 30).build();
    }

    private static void tick(RadioField field, double[] time, Board... boards) {
        for (Board b : boards) {
            b.circuit().advance(TICK, System.nanoTime() + 20_000_000_000L);
            b.tickRadio();
        }
        time[0] += TICK;
        field.exchange(time[0], TICK);
    }

    @Test
    void aKeyedTransmitterIsHeardOnACrystalSetAHundredMetresAway() {
        BoardDesign td = BoardRadioTest.transmitter();
        td.setSupplyVoltage(90);
        Board tx = new Board(td);
        tx.setPinDrive(td.pins().indexOf(td.pinAt(6, 3)), 90, 1);
        tx.setPinDrive(td.pins().indexOf(td.pinAt(9, 8)), 6.3, 0.1);
        ((VacuumTube) tx.element(index(td, Kind.TRIODE))).setHeat(1);
        BoardDesign rd = BoardRadioTest.crystalSet();
        Board rx = new Board(rd);
        rx.setControl(index(rd, Kind.COIL), 0.8);
        rx.setControl(index(rd, Kind.VARCAP), 0.72);

        RadioField field = new RadioField();
        RadioField.Station txs = field.add(tx.circuit(), tx.carrierBand(), tx.aerial(aerialPin(td)), 1,
            tx::naturalFrequency, tx::largestCarrier);
        RadioField.Station rxs = field.add(rx.circuit(), rx.carrierBand(), rx.aerial(aerialPin(rd)), 2,
            rx::naturalFrequency, rx::largestCarrier);
        txs.setGeometry(invertedL(0), 25, 1e-6);
        rxs.setGeometry(invertedL(100), 25, 1e-6);

        double[] time = {0};
        int phones = index(rd, Kind.HEADPHONES), key = index(td, Kind.KEY);
        for (int k = 0; k < 6; k++) {
            tick(field, time, tx, rx);
        }
        double quiet = rx.carrierAt(2, 0);
        tx.setControl(key, 1);
        double heardCarrier = 0, heardCurrent = 0;
        for (int k = 0; k < 12; k++) {
            tick(field, time, tx, rx);
            if (k >= 8) {
                heardCarrier = Math.max(heardCarrier, rx.carrierAt(2, 0));
                heardCurrent = Math.max(heardCurrent, Math.abs(rx.partCurrent(phones)));
            }
        }
        double txAmps = Math.hypot(tx.aerial(aerialPin(td)).currentI(), tx.aerial(aerialPin(td)).currentQ());
        assertEquals(tx.carrierBand().frequency(), rx.carrierBand().frequency(), RadioField.WINDOW,
            "the receiver's band went to the station");
        tx.setControl(key, 0);
        for (int k = 0; k < 8; k++) {
            tick(field, time, tx, rx);
        }
        double after = rx.carrierAt(2, 0);
        System.out.printf("link: tx %.3g A at %.6g Hz; rx carrier quiet %.3g V, key down %.3g V, key up %.3g V; phones %.3g A; "
                + "Z %.3g ohm%n", txAmps, tx.carrierBand().frequency(), quiet, heardCarrier, after, heardCurrent,
            Math.hypot(AerialGeometry.mutual(invertedL(0), invertedL(100), tx.carrierBand().frequency())[0],
                AerialGeometry.mutual(invertedL(0), invertedL(100), tx.carrierBand().frequency())[1]));
        assertTrue(heardCarrier > 20 * Math.max(quiet, 1e-6), "key down: the receiver's tank rings with the station");
        assertTrue(after < 0.1 * heardCarrier, "key up: it fades");
        // millivolts on a crystal: square-law detection, a faint click in the phones
        assertTrue(heardCurrent > 1e-8, "the crystal passes current to the phones: " + heardCurrent);
    }
}
