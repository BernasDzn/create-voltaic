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
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.rf.AerialGeometry;
import io.github.bernasdzn.voltaic.solver.rf.RadioField;
import io.github.bernasdzn.voltaic.solver.rf.SparkGap;
import org.junit.jupiter.api.Test;

/** Marconi's link: a keyed spark transmitter and a coherer receiver that knocks itself loose. */
class SparkLinkTest {
    private static final double TICK = 0.05;

    static void trace(BoardDesign d, int x0, int y0, int x1, int y1) {
        int dir = x1 > x0 ? 0 : y1 > y0 ? 1 : x1 < x0 ? 2 : 3;
        int x = x0, y = y0;
        while (x != x1 || y != y1) {
            d.addPart(new Part(Kind.WIRE, x, y, dir, 0));
            x += BoardDesign.DX[dir];
            y += BoardDesign.DY[dir];
        }
    }

    /**
     * Key and charging resistor from the supply to the tank capacitor; the gap from it into
     * the coupler's primary; the secondary feeds the aerial.
     */
    static BoardDesign sparkTransmitter() {
        BoardDesign d = new BoardDesign();
        d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
        d.addPart(new Part(Kind.KEY, 0, 0, 0, 0));               // (0,0)-(2,0)
        d.addPart(new Part(Kind.RESISTOR, 2, 0, 0, 4.7e6));      // (2,0)-(3,0)
        d.addPart(new Part(Kind.CAPACITOR, 3, 0, 1, 300e-12));   // (3,0)-(3,1)
        d.addPart(new Part(Kind.SPARK_GAP, 3, 0, 0, 600));      // (3,0)-(5,0)
        d.addPart(new Part(Kind.COUPLER, 5, 0, 0, 250e-6));      // 1 (5,0), 2 (7,0), 3 (5,1), 4 (7,1)
        trace(d, 7, 0, 7, 3);
        trace(d, 3, 1, 3, 3);
        trace(d, 3, 3, 7, 3);
        trace(d, 5, 1, 5, 2);
        d.addPin(new Pin(PinKind.AERIAL, 0, 5, 2));
        d.addPin(new Pin(PinKind.GND, 0, 7, 3));
        d.setSupplyVoltage(900);
        return d;
    }

    /**
     * A tuned tank on the aerial; the coherer from its top to the local battery through the
     * tapper's coil, with a bypass capacitor so the radio-frequency voltage falls across the
     * filings.
     */
    static BoardDesign cohererReceiver() {
        BoardDesign d = new BoardDesign();
        d.addPin(new Pin(PinKind.AERIAL, 0, 0, 0));
        d.addPart(new Part(Kind.COIL, 0, 0, 1, 250e-6));         // (0,0)-(0,2)
        d.addPart(new Part(Kind.VARCAP, 2, 0, 1, 500e-12));      // (2,0)-(2,2)
        trace(d, 0, 0, 2, 0);
        trace(d, 0, 2, 2, 2);
        d.addPin(new Pin(PinKind.GND, 0, 0, 2));
        trace(d, 2, 0, 3, 0);
        d.addPart(new Part(Kind.COHERER, 3, 0, 0, 3));           // 1 (3,0), 2 (5,0), T+ (3,1), T- (5,1)
        d.addPin(new Pin(PinKind.VCC, 0, 3, 3));
        trace(d, 3, 3, 3, 1);
        trace(d, 5, 1, 6, 1);
        trace(d, 6, 1, 6, 0);
        trace(d, 6, 0, 5, 0);
        trace(d, 6, 0, 7, 0);
        d.addPart(new Part(Kind.CAPACITOR, 7, 0, 1, 10e-9));     // (7,0)-(7,1)
        trace(d, 7, 1, 8, 1);
        trace(d, 8, 1, 8, 4);
        trace(d, 8, 4, 2, 4);
        trace(d, 2, 4, 2, 2);
        d.setSupplyVoltage(6);
        return d;
    }

    private static int index(BoardDesign d, Kind kind) {
        for (int i = 0; i < d.parts().size(); i++) {
            if (d.parts().get(i).kind() == kind) {
                return i;
            }
        }
        throw new AssertionError("no " + kind);
    }

    private static int pin(BoardDesign d, PinKind kind) {
        for (int i = 0; i < d.pins().size(); i++) {
            if (d.pins().get(i).kind() == kind) {
                return i;
            }
        }
        throw new AssertionError("no " + kind);
    }

    private static AerialGeometry invertedL(double x) {
        return AerialGeometry.fedAt(x, 1, 0, 0, 1e-3).wire(x, 1, 0, x, 12, 0).wire(x, 12, 0, x, 12, 30).build();
    }

    @Test
    void theKeyedSparkMakesTheCohererReceiverTap() {
        BoardDesign td = sparkTransmitter();
        Board tx = new Board(td);
        assertTrue(tx.problems().isEmpty(), "tx: " + tx.problems());
        tx.setPinDrive(pin(td, PinKind.VCC), 900, 1);
        BoardDesign rd = cohererReceiver();
        Board rx = new Board(rd);
        assertTrue(rx.problems().isEmpty(), "rx: " + rx.problems());
        rx.setPinDrive(pin(rd, PinKind.VCC), 6, 0.1);
        rx.setControl(index(rd, Kind.COIL), 0.8);
        SparkGap gap = (SparkGap) null;
        for (var e : tx.circuit().elements()) {
            if (e instanceof SparkGap g) {
                gap = g;
            }
        }
        assertTrue(gap != null);

        RadioField field = new RadioField();
        RadioField.Station txs = field.add(tx.circuit(), tx.carrierBand(), tx.aerial(pin(td, PinKind.AERIAL)), 1,
            tx::naturalFrequency, tx::largestCarrier);
        RadioField.Station rxs = field.add(rx.circuit(), rx.carrierBand(), rx.aerial(pin(rd, PinKind.AERIAL)), 2,
            rx::naturalFrequency, rx::largestCarrier);
        txs.setGeometry(invertedL(0), 25, 1e-6);
        rxs.setGeometry(invertedL(50), 25, 1e-6);
        int coherer = index(rd, Kind.COHERER);
        double[] tapper = {0};
        double[] aerialAmps = {0};
        var aerial = tx.aerial(pin(td, PinKind.AERIAL));
        rx.circuit().addStepListener((t, dt) -> tapper[0] = Math.max(tapper[0], Math.abs(rx.partCurrent(coherer))));
        tx.circuit().addStepListener((t, dt) -> aerialAmps[0] = Math.max(aerialAmps[0],
            Math.hypot(aerial.currentI(), aerial.currentQ())));

        tx.setControl(index(td, Kind.COUPLER), 0.15);
        double[] rxPeak = {0, 0};
        if (Boolean.getBoolean("rf.debug")) {
            rx.circuit().addStepListener((t, dt) -> {
                rxPeak[0] = Math.max(rxPeak[0], rxs.emfNow());
                rxPeak[1] = Math.max(rxPeak[1], rx.carrierAt(2, 0));
            });
        }
        double time = 0;
        for (int k = 0; k < 4; k++) {
            time = tick(field, time, tx, rx);
            if (k == 0) {
                // the operator turns the tuning capacitor onto the spark's ring (the aerial,
                // now up, adds its own capacitance)
                tuneTo(rx, index(rd, Kind.VARCAP), 651.5e3);
            }
            if (k == 1) {
                tapper[0] = 0; // after the bypass capacitor's first charge
            }
        }
        assertEquals(0, gap.sparks(), "key up: the capacitor never charges");
        double quietTapper = tapper[0];
        tx.setControl(index(td, Kind.KEY), 1);
        long worst = 0;
        long before = gap.sparks();
        tapper[0] = 0;
        for (int k = 0; k < 12; k++) {
            long t0 = System.nanoTime();
            time = tick(field, time, tx, rx);
            worst = Math.max(worst, System.nanoTime() - t0);
            if (Boolean.getBoolean("rf.debug")) {
                System.out.printf("  peaks: emf %.3g V, tank %.3g V%n", rxPeak[0], rxPeak[1]);
                rxPeak[0] = rxPeak[1] = 0;
                System.out.printf("  tick %d: sparks %d, rx carrier %.3g V at %.6g Hz (natural %.6g), tx %.6g Hz%n", k,
                    gap.sparks(), rx.carrierAt(2, 0), rx.carrierBand().frequency(), rx.naturalFrequency(),
                    tx.carrierBand().frequency());
            }
        }
        long sparks = gap.sparks() - before;
        double rate = sparks / (12 * TICK);
        System.out.printf("spark: %d sparks (%.0f a second) at %.6g Hz, aerial peak %.3g A; tapper peak %.3g A "
                + "(quiet %.3g A); worst tick %.1f ms%n", sparks, rate, tx.carrierBand().frequency(), aerialAmps[0],
            tapper[0], quietTapper, worst / 1e6);
        // R C ln(900 / 300): 1.55 ms between sparks, about 640 a second
        double expected = 1 / (4.7e6 * 300e-12 * Math.log(3));
        assertTrue(rate > 0.6 * expected && rate < 1.4 * expected, "the spark rate follows the charging time: " + rate);
        assertTrue(aerialAmps[0] > 0.2, "amps in the aerial on each spark");
        assertTrue(tapper[0] > 0.05, "the coherer coheres and the tapper pulls in");
        assertTrue(quietTapper < 1e-3, "nothing coheres it before the key goes down");
    }

    private static void tuneTo(Board b, int varcap, double frequency) {
        double best = 0, miss = Double.MAX_VALUE;
        for (int k = 0; k <= 1000; k++) {
            b.setControl(varcap, k / 1000.0);
            double m = Math.abs(b.naturalFrequency() - frequency);
            if (m < miss) {
                miss = m;
                best = k / 1000.0;
            }
        }
        b.setControl(varcap, best);
    }

    private static double tick(RadioField field, double time, Board... boards) {
        for (Board b : boards) {
            long t0 = System.nanoTime();
            var r = b.circuit().advance(TICK, System.nanoTime() + 20_000_000_000L);
            if (Boolean.getBoolean("rf.debug")) {
                System.out.printf("    %s: %d steps, %.1f ms%n", b == boards[0] ? "tx" : "rx", r.steps(),
                    (System.nanoTime() - t0) / 1e6);
            }
            b.tickRadio();
        }
        field.exchange(time + TICK, TICK);
        return time + TICK;
    }
}
