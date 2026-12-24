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

    /** A Pierce oscillator on a 620 kHz crystal, its drain to the aerial through 10 pF and a loading coil. */
    private static final String CRYSTAL_SENDER = "VB2|12.0|Crystal sender|1|R,9,7,0,470.0;JF,11,8,3,2.0;QZ,10,9,1,620000.0;C,11,6,0,2.1999999999999998e-11;"
        + "C,11,10,0,2.1999999999999998e-11;R,11,11,0,1000000.0;C,10,6,3,1e-11;TC,10,4,3,0.0015;R,11,4,0,100000.0;W,9,7,1,0.0;"
        + "W,10,1,1,0.0;W,10,4,0,0.0;W,10,4,1,0.0;W,10,6,0,0.0;W,10,6,1,0.0;W,10,7,1,0.0;W,10,8,1,0.0;W,10,11,0,0.0;W,11,9,1,0.0;"
        + "W,11,10,1,0.0;W,12,4,1,0.0;W,12,5,1,0.0;W,12,6,1,0.0;W,12,7,1,0.0;W,12,8,1,0.0;W,12,9,1,0.0;"
        + "W,12,10,1,0.0|A,1,10,1,0.0,AERIAL;E,1,12,7,0.0,EARTH;V,1,9,8,0.0,VCC;G,1,12,5,0.0,GND";

    /**
     * A crystal on a board with an aerial starts within half a second of its supply, however long the
     * static on the aerial had the band to itself before; and it stays where the crystal is.
     */
    @Test
    void aCrystalTransmitterStartsUnderItsAerialsStatic() {
        BoardDesign d = BoardDesign.decode(CRYSTAL_SENDER);
        Board b = new Board(d);
        int vcc = 0;
        while (d.pins().get(vcc).kind() != BoardDesign.PinKind.VCC) {
            vcc++;
        }
        b.setPinDrive(vcc, 0, 0.1);
        RadioField field = new RadioField();
        field.add(b.circuit(), b.carrierBand(), b.aerial(aerialPin(d)), 1, b::naturalFrequency, b::largestCarrier)
            .setGeometry(invertedL(0), 25, 1e-6);
        double[] time = {0};
        for (int k = 0; k < 20; k++) {
            tick(field, time, b);
        }
        b.setPinDrive(vcc, 12, 0.1);
        for (int k = 0; k < 10; k++) {
            tick(field, time, b);
        }
        assertTrue(b.carrierAt(12, 10) < 0.1 && b.carrierAt(10, 9) > 1, "the crystal rings: " + b.carrierAt(10, 9));
        double f = b.carrierBand().frequency();
        assertTrue(f > 620e3 && f < 620.62e3, "at its own frequency: " + f);
    }
}
