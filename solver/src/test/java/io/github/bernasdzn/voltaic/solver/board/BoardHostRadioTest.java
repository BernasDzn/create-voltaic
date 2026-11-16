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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.element.VacuumTube;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.rf.AerialGeometry;
import org.junit.jupiter.api.Test;

/** Boards in a grid, run by the host, with aerials set as the game sets them: the host keeps the field. */
class BoardHostRadioTest {
    private static final double DT = 0.05;

    private static int index(BoardDesign d, Kind kind) {
        for (int i = 0; i < d.parts().size(); i++) {
            if (d.parts().get(i).kind() == kind) {
                return i;
            }
        }
        throw new AssertionError("no " + kind);
    }

    private static int pin(BoardDesign d, BoardDesign.PinKind kind) {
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
    void theHostLinksATransmitterAndAReceiverThroughTheirAerials() {
        ElectricalGrid g = new ElectricalGrid();
        BoardDesign td = BoardRadioTest.transmitter();
        td.setSupplyVoltage(90);
        BoardDevice tx = new BoardDevice(1, td, false);
        BoardDesign rd = BoardRadioTest.crystalSet();
        BoardDevice rx = new BoardDevice(2, rd, false);
        BatteryDevice plate = new BatteryDevice(3, 90, 10, 0.5, 1);
        BatteryDevice heater = new BatteryDevice(4, 6.3, 10, 0.01, 1);
        g.addDevice(tx);
        g.addDevice(rx);
        g.addDevice(plate);
        g.addDevice(heater);
        int vcc1 = td.pins().indexOf(td.pinAt(6, 3)), vcc2 = td.pins().indexOf(td.pinAt(9, 8));
        int gnd = pin(td, BoardDesign.PinKind.GND);
        g.connect(plate.terminal(1), tx.terminal(vcc1), Wire.Gauge.LIGHT, 2);
        g.connect(plate.terminal(0), tx.terminal(gnd), Wire.Gauge.LIGHT, 2);
        g.connect(heater.terminal(1), tx.terminal(vcc2), Wire.Gauge.LIGHT, 2);
        g.connect(heater.terminal(0), tx.terminal(gnd), Wire.Gauge.LIGHT, 2);

        int txAerial = pin(td, BoardDesign.PinKind.AERIAL), rxAerial = pin(rd, BoardDesign.PinKind.AERIAL);
        tx.setAerial(txAerial, invertedL(0), 25, 1e-6);
        rx.setAerial(rxAerial, invertedL(100), 25, 1e-6);

        BoardHost host = new BoardHost(g);
        host.tick(DT);
        assertTrue(tx.running() && rx.running(), "both boards run: " + tx.board().problems() + " " + rx.board().problems());
        ((VacuumTube) tx.board().element(index(td, Kind.TRIODE))).setHeat(1);
        rx.setControl(index(rd, Kind.COIL), 0.8);
        rx.setControl(index(rd, Kind.VARCAP), 0.72);
        for (int k = 0; k < 6; k++) {
            host.tick(DT);
        }
        assertNotNull(tx.stations, "the transmitter has a station in the field");
        assertEquals(2, host.radio().stations().size());
        double quiet = rx.aerialEmf(rxAerial);
        tx.setControl(index(td, Kind.KEY), 1);
        // the boards run against a time budget, so a slow machine may take a few more ticks
        double heard = 0;
        for (int k = 0; k < 80 && (k < 14 || heard < Math.max(2e-3, 25 * quiet)); k++) {
            host.tick(DT);
            if (k >= 8) {
                heard = Math.max(heard, rx.aerialEmf(rxAerial));
            }
        }
        System.out.printf("host link: quiet %.3g V, key down %.3g V on the receiving aerial%n", quiet, heard);
        assertTrue(heard > 1e-3, "the receiving aerial picks up millivolts: " + heard);
        assertTrue(heard > 20 * Math.max(quiet, 1e-6), "well over the noise");

        // taking the receiver's aerial down: a bare post hears next to nothing
        rx.setAerial(rxAerial, null, 100, 30e-12);
        for (int k = 0; k < 4; k++) {
            host.tick(DT);
        }
        assertTrue(rx.aerialEmf(rxAerial) < 0.05 * heard, "no aerial, no signal: " + rx.aerialEmf(rxAerial));

        // the receiver leaves the grid: its station goes
        g.removeDevice(rx.id());
        host.tick(DT);
        assertEquals(1, host.radio().stations().size());
    }

    private static void supply(ElectricalGrid g, BoardDevice b, BoardDesign d, int vcc, double v, long id) {
        BatteryDevice s = new BatteryDevice(id, v, 1000, 0.01, 1);
        g.addDevice(s);
        int pin = -1, gnd = pin(d, BoardDesign.PinKind.GND);
        for (int i = 0; i < d.pins().size(); i++) {
            if (d.pins().get(i).kind() == BoardDesign.PinKind.VCC && d.pins().get(i).index() == vcc) {
                pin = i;
            }
        }
        g.connect(s.terminal(1), b.terminal(pin), Wire.Gauge.LIGHT, 2);
        g.connect(s.terminal(0), b.terminal(gnd), Wire.Gauge.LIGHT, 2);
    }

    private static AerialGeometry mast(double x) {
        return AerialGeometry.fedAt(x, 1, 0, 0, 1e-3).wire(x, 1, 0, x, 13, 0).build();
    }

    /**
     * Two masts three blocks apart are coupled far past critical. Swapped a tick late, each
     * aerial's echo of the other came back twice as strong every tick, until both valves
     * burnt and the server crashed on a non-finite stamp (playtest, 2026-11-16).
     */
    @Test
    void valveSetsOnNeighbouringMastsStaySane() {
        ElectricalGrid g = new ElectricalGrid();
        BoardDesign td = RadioLayoutsTest.valveTransmitter(), rd = RadioLayoutsTest.oneValveReceiver();
        BoardDevice tx = new BoardDevice(1, td, false), rx = new BoardDevice(2, rd, false);
        g.addDevice(tx);
        g.addDevice(rx);
        supply(g, tx, td, 1, 90, 3);
        supply(g, tx, td, 2, 6.3, 4);
        supply(g, rx, rd, 1, 22.5, 5);
        supply(g, rx, rd, 2, 6.3, 6);
        int txAerial = pin(td, BoardDesign.PinKind.AERIAL), rxAerial = pin(rd, BoardDesign.PinKind.AERIAL);
        tx.setAerial(txAerial, mast(0), 25, 1e-6);
        rx.setAerial(rxAerial, mast(3), 25, 1e-6);
        BoardHost host = new BoardHost(g);
        host.tick(DT);
        int tTube = index(td, Kind.TRIODE), rTube = index(rd, Kind.TRIODE);
        ((VacuumTube) tx.board().element(tTube)).setHeat(1);
        ((VacuumTube) rx.board().element(rTube)).setHeat(1);
        tx.setControl(index(td, Kind.KEY), 1);
        double most = 0;
        for (int k = 0; k < 80; k++) {
            host.tick(DT);
            if (k >= 20) {
                most = Math.max(most, Math.max(tx.aerialEmf(txAerial), rx.aerialEmf(rxAerial)));
            }
        }
        System.out.printf("neighbouring masts: largest aerial EMF %.3g V%n", most);
        assertTrue(!tx.partFailed(tTube) && !rx.partFailed(rTube), "both valves live");
        assertTrue(tx.running() && rx.running(), "neither board burnt");
        assertTrue(most > 0.01 && most < 5, "the receiver hears it, within reason: " + most);
    }
}
