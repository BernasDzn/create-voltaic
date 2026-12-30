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
package io.github.bernasdzn.voltaic.solver.surge;

import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Lamp;
import io.github.bernasdzn.voltaic.solver.element.SeriesRl;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Frame;
import io.github.bernasdzn.voltaic.solver.grid.Terminal;
import io.github.bernasdzn.voltaic.solver.grid.device.ArresterDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.BreakerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.CapacitorBankDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthElectrodeDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthLeakageBreakerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ElectromagnetDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.FuseDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.JunctionDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LedDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LiftingMagnetDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LoudspeakerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.MeterDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.RelayLink;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarPanelDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SwitchDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TwoTerminalDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WattHourMeterDevice;
import java.util.ArrayList;
import java.util.List;

/**
 * What each device is to a surge: which way through it the current can go, and what voltage its
 * insulation stands. The strengths are the impulse voltages that equipment of each kind is
 * built for (IEC 60664 categories for switchgear, lamps and electronics; line insulators far more).
 */
final class SurgeBodies {
    /** Impulse strengths, volts. */
    static final double LINE_INSULATOR = 40e3, SWITCHGEAR = 6e3, OPEN_CONTACTS = 5e3, LAMP_HOLDER = 4e3, BULB = 2500,
        COIL = 2500, BOARD_TO_GROUND = 2500;
    /** What it takes to flash down to the ground over the wall, the pole or the planks a thing is on: half a metre of air. */
    private static final double STAND = 250e3;
    /** Inductance and capacitance to the frame of a machine's winding, to a surge. */
    private static final double WINDING_HENRIES = 1e-3, WINDING_FARADS = 1e-9;
    /** Capacitance of each terminal, with what is on it, to the case it is in. */
    private static final double CASED_FARADS = 3e-10;
    /** Energy that finishes them, joules: a pilot light, a voice coil, a chip. */
    static final double LED_JOULES = 0.3, SPEAKER_JOULES = 10, CHIP_JOULES = 1e-3;
    /** An arc of fewer joules leaves a fine coil or a bulb as it was. */
    static final double ARC_JOULES = 1;
    /** The coil an aerial is joined to, H. */
    private static final double AERIAL_COIL = 250e-6;
    /** However badly a thing stands, the ground under it is that near, ohms. */
    private static final double MOST_FOOTING = 5e3;
    /** Resistivity of the ground that unsurveyed footings are taken to stand on. */
    private static final double EARTH = 150;

    /** An insulation that may have given: of {@code device} between its {@code terminal} and its casing, or whatever {@code other} is. */
    record Weak(Device device, int terminal, SurgeGap gap) {}

    /** Something that melts. {@code part}: a board's, or -1. */
    record Melting(Device device, Surge.CountingResistor through, double joules) {}

    record Discs(Device device, int part, int pole, Surge.CountingVaristor discs) {}

    record Fusing(FuseDevice fuse, Surge.CountingResistor link) {}

    record Earthed(Device device, GroundPath path) {}

    /** A spark through the air from one thing to another; {@code from} null: from what the lightning struck. */
    record Jump(Terminal from, Terminal to, SurgeGap gap) {}

    final List<Weak> weak = new ArrayList<>();
    final List<Melting> melting = new ArrayList<>();
    final List<Discs> discs = new ArrayList<>();
    final List<Fusing> fuses = new ArrayList<>();
    final List<Earthed> earths = new ArrayList<>();
    final List<Jump> jumps = new ArrayList<>();
    private final Surge surge;

    SurgeBodies(Surge surge) {
        this.surge = surge;
    }

    void airGap(int a, int b, Terminal ta, Terminal tb, double metres) {
        jumps.add(new Jump(ta, tb, gap(a, b, SurgeGap.Kind.AIR, Math.max(SWITCHGEAR, Surge.AIR * metres))));
    }

    /** Air that nobody asks about. */
    void airGap(int a, int b, double metres) {
        gap(a, b, SurgeGap.Kind.AIR, Math.max(SWITCHGEAR, Surge.AIR * metres));
    }

    private SurgeGap gap(int a, int b, SurgeGap.Kind kind, double volts) {
        return surge.circuit.add(new SurgeGap(a, b, kind, volts));
    }

    void build(Device d, double footing) {
        if (d instanceof EarthElectrodeDevice e) {
            // rods near one another share soil: each is as much worse as they all are together
            double shared = 1;
            double g = 0;
            for (Device o : e.network().devices()) {
                g += o instanceof EarthElectrodeDevice r ? 1 / r.resistance() : 0;
            }
            if (g > 0) {
                shared = Math.max(1, e.networkResistance() * g);
            }
            earths.add(new Earthed(d, surge.circuit.add(new GroundPath(node(d, 0), e.resistance() * shared, e.resistivity()))));
            return;
        }
        int body = casing(d, footing);
        inside(d, body);
        if (d instanceof ArresterDevice) {
            return; // its insulators are longer than its discs' voltage will ever need
        }
        SurgeGap.Kind kind = SurgeGap.Kind.AIR;
        double volts = SWITCHGEAR;
        if (d.frame() != null) {
            if (d.frame().isFaulted()) {
                surge.circuit.add(new Surge.CountingResistor(node(d, Math.min(d.frame().faultConductor(), d.terminalCount() - 1)), body, Frame.FAULT_OHMS));
            }
            kind = SurgeGap.Kind.SOLID;
            volts = d.frame().impulseVolts();
        } else if (d instanceof JunctionDevice) {
            volts = LINE_INSULATOR;
        } else if (d instanceof LampDevice || d instanceof LedDevice) {
            volts = LAMP_HOLDER; // over its porcelain: the arc never meets the filament
        } else if (d instanceof ElectromagnetDevice || d instanceof LiftingMagnetDevice || d instanceof LoudspeakerDevice) {
            kind = SurgeGap.Kind.FINE;
            volts = COIL;
        } else if (d instanceof BoardDevice) {
            volts = BOARD_TO_GROUND;
        }
        for (int t = 0; t < d.terminalCount(); t++) {
            if (surge.isWired(d.terminal(t))) {
                weak.add(new Weak(d, t, gap(node(d, t), body, kind, volts)));
                if (d.frame() != null || d instanceof BatteryDevice) {
                    surge.circuit.add(new Capacitor(node(d, t), body, CASED_FARADS));
                }
            }
        }
    }

    private int node(Device d, int terminal) {
        return surge.node(d.terminal(terminal));
    }

    /** The node of a device's casing: its frame, or what it is screwed to. */
    private int casing(Device d, double footing) {
        int n = d.frame() != null ? node(d, d.frameTerminal()) : surge.inner();
        if (d instanceof ArresterDevice) {
            return n; // it stands on its insulators; its earth terminal is a terminal like any other
        }
        double ohms = d.frame() != null ? d.frame().footingOhms() : footing;
        int ground = n;
        if (d.frame() == null || ohms > 1e5) { // only a machine's feet are in touch with the ground
            ground = surge.inner();
            gap(n, ground, SurgeGap.Kind.AIR, STAND);
        }
        surge.circuit.add(new GroundPath(ground, Math.max(1, Math.min(MOST_FOOTING, ohms)), EARTH));
        return n;
    }

    private void winding(int a, int b, int body, double ohms) {
        surge.circuit.add(new SeriesRl(a, b, ohms, WINDING_HENRIES));
        surge.circuit.add(new Capacitor(a, body, WINDING_FARADS / 2));
        surge.circuit.add(new Capacitor(b, body, WINDING_FARADS / 2));
    }

    private Surge.CountingResistor through(int a, int b, double ohms) {
        return surge.circuit.add(new Surge.CountingResistor(a, b, ohms));
    }

    private void contacts(Device d, int a, int b, boolean closed) {
        if (closed) {
            through(node(d, a), node(d, b), 1e-3);
        } else {
            weak.add(new Weak(d, a, gap(node(d, a), node(d, b), SurgeGap.Kind.AIR, OPEN_CONTACTS)));
        }
    }

    /** The way through a device from terminal to terminal. */
    private void inside(Device d, int body) {
        if (d instanceof JunctionDevice) {
            return;
        }
        if (d instanceof BoardDevice b) {
            board(b);
            return;
        }
        if (d instanceof ArresterDevice a) {
            for (int p = 0; p < ArresterDevice.POLES; p++) {
                if (a.stack(p) == ArresterDevice.Stack.SOUND) {
                    var v = surge.circuit.add(new Surge.CountingVaristor(node(d, p), node(d, ArresterDevice.EARTH), a.kneeVolts()));
                    discs.add(new Discs(d, -1, p, v));
                } else if (a.stack(p) == ArresterDevice.Stack.SHORTED) {
                    through(node(d, p), node(d, ArresterDevice.EARTH), 0.5);
                }
            }
            return;
        }
        if (d instanceof TwoTerminalDevice<?> t && t.isInline()) {
            inline(t);
            return;
        }
        if (d instanceof EarthLeakageBreakerDevice e) {
            contacts(d, 0, 2, e.isClosed());
            contacts(d, 1, 3, e.isClosed());
            return;
        }
        if (d instanceof BatteryDevice) {
            surge.circuit.add(new SeriesRl(node(d, 0), node(d, 1), 0.2, 2e-6));
            return;
        }
        if (d instanceof SolarPanelDevice) { // its cells and bypass diodes both conduct long before this
            surge.circuit.add(new SeriesRl(node(d, 0), node(d, 1), 0.5, 1e-6));
            return;
        }
        if (d instanceof ResistorDevice r) {
            surge.circuit.add(new SeriesRl(node(d, 0), node(d, 1), r.resistance(), 1e-5));
            return;
        }
        if (d instanceof SwitchDevice s) {
            contacts(d, 0, 1, s.isClosed());
            return;
        }
        if (d instanceof FuseDevice f) {
            fuse(f, 0, 1);
            return;
        }
        if (d instanceof MeterDevice m) {
            through(node(d, 0), node(d, 1), m.kind().resistance);
            return;
        }
        if (d instanceof CapacitorBankDevice c) {
            if (c.steps() > 0) {
                surge.circuit.add(new Capacitor(node(d, 0), node(d, 1), c.steps() * c.stepCapacitance()));
            }
            return;
        }
        if (d instanceof LampDevice l) {
            lamp(l);
            return;
        }
        if (d instanceof LedDevice l) {
            if (!l.isBurnt()) {
                melting.add(new Melting(d, through(node(d, 0), node(d, 1), l.seriesResistance()), LED_JOULES));
            }
            return;
        }
        if (d instanceof LoudspeakerDevice s) {
            if (!s.burnt()) {
                melting.add(new Melting(d, through(node(d, 0), node(d, 1), s.impedance()), SPEAKER_JOULES));
            }
            return;
        }
        // whatever else there is has a coil or a winding on each of its ports
        for (int p = 0; p < d.portCount(); p++) {
            winding(node(d, d.positiveTerminal(p)), node(d, d.negativeTerminal(p)), body, 10);
        }
    }

    private void inline(TwoTerminalDevice<?> d) {
        if (d instanceof FuseDevice f) {
            fuse(f, 0, 2);
        } else if (d instanceof SwitchDevice s) {
            contacts(d, 0, 2, s.isClosed());
        } else if (d instanceof BreakerDevice b) {
            contacts(d, 0, 2, b.isClosed());
        } else if (d instanceof RelayLink.Contact c) {
            contacts(d, 0, 2, c.isClosed());
        } else if (d instanceof ResistorDevice r) {
            surge.circuit.add(new SeriesRl(node(d, 0), node(d, 2), r.resistance(), 1e-5));
        } else {
            through(node(d, 0), node(d, 2), 2e-3);
        }
        if (d instanceof WattHourMeterDevice) {
            through(node(d, 0), node(d, 1), WattHourMeterDevice.SHUNT_RESISTANCE);
        }
        through(node(d, 1), node(d, 3), TwoTerminalDevice.RETURN_RESISTANCE);
    }

    private void fuse(FuseDevice f, int a, int b) {
        if (f.isBlown()) {
            contacts(f, a, b, false);
        } else {
            fuses.add(new Fusing(f, through(node(f, a), node(f, b), 1e-3)));
        }
    }

    private void lamp(LampDevice l) {
        if (l.isBurnt() || !(l.ratedPower() > 0)) {
            return;
        }
        double ohms = l.ratedVoltage() * l.ratedVoltage() / l.ratedPower() * Lamp.resistanceWhileMelting(l.temperature());
        melting.add(new Melting(l, through(node(l, 0), node(l, 1), ohms), Lamp.joulesToMelt(l.ratedPower(), l.temperature())));
        weak.add(new Weak(l, -1, gap(node(l, 0), node(l, 1), SurgeGap.Kind.FINE, BULB)));
    }

    // ---- boards ----------------------------------------------------------------------------

    /**
     * A board: its parts give way from any wired pin to its ground (or to its other pins, if it
     * has none) at a few times the voltage it is made for. A varistor or a suppressor soldered
     * across those pins takes the surge first, if the voltage it is for is low enough.
     */
    private void board(BoardDevice b) {
        Board board = b.board();
        BoardDesign design = b.design();
        int ref = board.referencePin();
        if (b.burnt() || ref < 0) {
            return;
        }
        int ground = node(b, ref);
        double strength = 50 + 3 * design.highestSupply();
        List<BoardDesign.Pin> pins = design.pins();
        for (int p = 0; p < pins.size(); p++) {
            if (p == ref || !surge.isWired(b.terminal(p))) {
                continue;
            }
            surge.circuit.add(new Capacitor(node(b, p), ground, 1e-10));
            if (pins.get(p).kind() == BoardDesign.PinKind.AERIAL) {
                // behind an aerial's post is a coil to earth, which lets go what a stroke far off lifts
                surge.circuit.add(new SeriesRl(node(b, p), ground, 10, AERIAL_COIL));
                weak.add(new Weak(b, p, gap(node(b, p), ground, SurgeGap.Kind.JUNCTION, COIL)));
                continue;
            }
            through(node(b, p), ground, 1e5);
            weak.add(new Weak(b, p, gap(node(b, p), ground, SurgeGap.Kind.JUNCTION, strength)));
        }
        List<BoardDesign.Part> parts = design.parts();
        for (int i = 0; i < parts.size(); i++) {
            BoardDesign.Part part = parts.get(i);
            if (part.kind() != BoardDesign.Kind.VARISTOR && part.kind() != BoardDesign.Kind.TVS || b.partFailed(i)) {
                continue;
            }
            int[][] leads = part.terminals();
            int x = pinOn(board, pins, board.netAt(part.layer(), leads[0][0], leads[0][1]));
            int y = pinOn(board, pins, board.netAt(part.layer(), leads[1][0], leads[1][1]));
            if (x >= 0 && y >= 0 && x != y) {
                discs.add(new Discs(b, i, 0, surge.circuit.add(new Surge.CountingVaristor(node(b, x), node(b, y), part.value()))));
            }
        }
    }

    private static int pinOn(Board board, List<BoardDesign.Pin> pins, int net) {
        for (int p = 0; net >= 0 && p < pins.size(); p++) {
            if (board.netAt(pins.get(p).x(), pins.get(p).y()) == net) {
                return p;
            }
        }
        return -1;
    }
}
