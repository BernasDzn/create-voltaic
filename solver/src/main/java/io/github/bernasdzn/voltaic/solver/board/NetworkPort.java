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

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.LineTap;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.Switch;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import io.github.bernasdzn.voltaic.solver.grid.device.NetworkLineDevice;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * A computer's way to others: two wires go from one such port to the next, and what is written into its memory from $9B00 on goes over
 * them (see {@link BigDies#net}). The chip does all of the talking. What is between its pins and the {@linkplain #attach screws} is a
 * transformer, so the computers have no more in common than the cable.
 */
public final class NetworkPort extends BusPort {
    /** The highest number a station may have; none has 0, which is everybody. */
    public static final int STATIONS = 99;
    /** The resistor that sets how fast it speaks: 4800 bits a second. */
    private static final double PACE = 10_400;
    private static final double PULL = 10_000, CONTACT = 1, OPEN = 1e10;

    private final Switch[] own = new Switch[8];
    private NetworkLineDevice line;
    private int station = 1;
    private Ends ends;
    private int saying, hearing;

    public NetworkPort() {
        super(3, wiresOf("A7", "/IRQ", "/RES"));
    }

    @Override
    BigDies.Drawn die(Circuit c, LogicIc ic, BigChips.Pads pads, double supply) {
        pads.in("a", false, "A0", "A1", "A2", "A3", "A4", "A5", "A6", "A7");
        pads.in("res_n", true, "/RES");
        ic.fet(false, pads.given("irq")[0], pads.lead("/IRQ"), ic.gnd, LogicIc.OUT_BETA);
        int[] id = new int[8];
        for (int i = 0; i < 8; i++) {
            int wire = c.addNode();
            own[i] = c.add(new Switch(ic.vcc, wire, (station >> i & 1) != 0, CONTACT, OPEN));
            c.add(new Resistor(wire, ic.gnd, PULL));
            id[i] = ic.inverter(ic.inverter(wire, true), false);
        }
        pads.port("id", id);
        int set = c.addNode();
        c.add(new Resistor(set, ic.gnd, PACE));
        ic.fet(true, set, set, ic.vcc, LogicIc.BETA);
        pads.port("bias", set);
        // to the transformer: what drives it, and what hears it
        int tx = c.addNode(), on = c.addNode(), rx = c.addNode();
        ic.buffer(pads.given("tx")[0], tx);
        ic.buffer(pads.given("tx_on")[0], on);
        c.add(new Resistor(tx, ic.gnd, PULL));
        c.add(new Resistor(on, ic.gnd, PULL));
        ends = c.add(new Ends(c, supply, rx, tx, on));
        c.add(new Resistor(rx, ic.gnd, PULL));
        pads.port("rx", ic.inverter(ic.inverter(rx, true), false));
        return BigDies.net();
    }

    /** Has it use those screws; null for none. */
    public void attach(NetworkLineDevice line) {
        this.line = line;
    }

    public NetworkLineDevice line() {
        return line;
    }

    /** The number others know it by, from 1 on. */
    public void setStation(int number) {
        station = Math.max(1, Math.min(STATIONS, number));
        if (own[0] != null) {
            for (int i = 0; i < 8; i++) {
                own[i].setClosed((station >> i & 1) != 0);
            }
        }
    }

    public int station() {
        return station;
    }

    /** Whether it has said something lately. */
    public boolean says() {
        return isOn() && saying > 0;
    }

    /** Whether somebody has said something on the line lately, itself among them. */
    public boolean hears() {
        return isOn() && hearing > 0;
    }

    @Override
    void started(boolean goesOn) {
    }

    @Override
    void work() {
        List<LineTap.Change> said = ends.takeSaid();
        saying = said.isEmpty() ? Math.max(0, saying - 1) : 4;
        hearing = Math.max(0, hearing - 1);
        if (line != null) {
            List<LineTap.Change> heard = line.takeHeard();
            if (!heard.isEmpty()) {
                hearing = 4;
            }
            line.send(said);
            ends.hear(heard);
        }
    }

    /** The bus's side of the transformer. Everything goes over with its time, as the other side has a clock of its own. */
    private static final class Ends extends VoltageSource {
        private final Circuit circuit;
        private final double high;
        private final int tx, on;
        private final ArrayDeque<LineTap.Change> toHear = new ArrayDeque<>();
        private List<LineTap.Change> said = new ArrayList<>();
        /** When the turn began that it is in. */
        private double began;
        private int way;

        Ends(Circuit circuit, double supply, int rx, int tx, int on) {
            super(Circuit.GROUND, rx, 0);
            this.circuit = circuit;
            this.tx = tx;
            this.on = on;
            high = supply;
        }

        List<LineTap.Change> takeSaid() {
            List<LineTap.Change> s = said;
            said = new ArrayList<>();
            began = circuit.time();
            return s;
        }

        void hear(List<LineTap.Change> changes) {
            for (LineTap.Change c : changes) {
                toHear.add(new LineTap.Change(began + c.at(), c.way()));
            }
        }

        @Override
        protected double nextBreakpoint(double time) {
            return toHear.isEmpty() ? Double.POSITIVE_INFINITY : Math.max(time, toHear.peek().at());
        }

        @Override
        protected void stepFinished(double dt) {
            double t = stepTime();
            while (!toHear.isEmpty() && toHear.peek().at() <= t + 1e-9) {
                setVoltage(toHear.poll().way() > 0 ? high : 0);
            }
            int now = circuit.voltageNow(on) < high / 2 ? 0 : circuit.voltageNow(tx) > high / 2 ? 1 : -1;
            if (now != way) {
                said.add(new LineTap.Change(t - began, way = now));
            }
        }
    }
}
