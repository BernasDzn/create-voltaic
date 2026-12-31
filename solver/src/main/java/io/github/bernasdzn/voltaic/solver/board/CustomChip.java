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
import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.board.ChipDesign.Leaf;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A player's own chip in a board's circuit: every transistor, resistor and capacitor that was drawn, between the nodes of its
 * leads. Gates are {@link LogicIc}'s, so they are solved as every chip's are, on their own clocks; what isn't a gate is in the
 * circuit as it would be on a board. A chip with hundreds of transistors that only meet each other has those on a die, solved from
 * edge to edge (see {@link ChipDesign#core}).
 */
final class CustomChip implements Dissipates {
    /** What a net on a die has against ground where something other than gates is on it. */
    private static final double METAL_FARADS = 10e-12;
    /** The bond wires and metal between two pads that the chip joins, ohms. */
    private static final double METAL_OHMS = 0.1;

    private final Board board;
    private final ChipDesign chip;
    private final int[] node;
    private Circuit.PlacedDie core;
    private int feeds;
    private final Map<List<Integer>, LogicIc> gates = new HashMap<>();
    private final List<Element> bare = new ArrayList<>();
    /** What has a model on it, and those of them that nobody else steps. */
    private final List<PartModel> modelled = new ArrayList<>(), own = new ArrayList<>();
    PartModel.Custom model;

    private CustomChip(Board board, ChipDesign chip) {
        this.board = board;
        this.chip = chip;
        node = new int[chip.nets()];
        Arrays.fill(node, -1);
    }

    /**
     * What a net of gates has against ground. No two are quite alike, as on a real die: two gates that hold each other would
     * else stand on their edge forever when the power comes on.
     */
    static double netFarads(int net) {
        return LogicIc.NODE_CAPACITANCE * (1 + 0.01 * ((net * 0x9E3779B9 >>> 29) - 3.5));
    }

    /** The chip that part {@code p} is, between the nodes {@code n} of its leads. */
    static Element build(Board b, int index, BoardDesign.Part p, int[] n) {
        ChipDesign chip = ChipDesign.of(p.text());
        Circuit c = b.circuit();
        if (chip == null || !chip.isSound() || chip.kind() != p.kind()) {
            // an empty package
            return b.model(index, new PartModel.Custom(c.add(new Resistor(n[0], n[1], PartModel.Chip.HEALTHY)), null, p.kind().leads()));
        }
        CustomChip on = new CustomChip(b, chip);
        int[] padOfLead = chip.padOfLead();
        int other = -1;
        for (int k = 0; k < n.length; k++) {
            if (padOfLead[k] < 0) {
                continue;
            }
            int net = chip.netOfPad(padOfLead[k]);
            if (on.node[net] < 0) {
                on.node[net] = n[k];
            } else if (on.node[net] != n[k]) {
                c.add(new Resistor(on.node[net], n[k], METAL_OHMS));
            }
            if (net != chip.groundNet()) {
                other = n[k];
            }
        }
        int gnd = on.node[chip.groundNet()], vcc = chip.supplyNet() >= 0 ? on.node[chip.supplyNet()] : other >= 0 ? other : c.addNode();
        Resistor across = c.add(new Resistor(vcc, gnd, PartModel.Chip.HEALTHY));
        on.model = new PartModel.Custom(across, on, p.kind().leads());
        on.lay(false);
        return b.model(index, on.model);
    }

    /** The chip that is drawn on {@code b}'s own sheet; {@code ground}: the net of its ground there. */
    static CustomChip sheet(Board b, ChipDesign chip, int ground) {
        CustomChip on = new CustomChip(b, chip);
        Circuit c = b.circuit();
        on.node[chip.groundNet()] = Circuit.GROUND;
        for (int i = 0; i < b.design().pins().size(); i++) {
            int net = chip.netOfPad(i);
            if (on.node[net] < 0) {
                on.node[net] = c.addNode();
            }
        }
        int vcc = chip.supplyNet() >= 0 ? on.node[chip.supplyNet()] : c.addNode();
        on.show(b.nodeOfNet());
        on.model = new PartModel.Custom(c.add(new Resistor(vcc, Circuit.GROUND, PartModel.Chip.HEALTHY)), on, chip.kind().leads());
        on.lay(true);
        on.show(b.nodeOfNet());
        return on;
    }

    private void show(int[] of) {
        for (int n = 0; n < of.length; n++) {
            of[n] = node[chip.netOfSheet(n)];
        }
    }

    /** Volts on net {@code n} of the sheet. */
    double volts(int n) {
        int net = chip.netOfSheet(n);
        if (node[net] >= 0) {
            return board.circuit().nodeVoltage(node[net]);
        }
        return core != null && core.high(chip.core().node()[net]) ? board.circuit().nodeVoltage(feeds) : 0;
    }

    private LogicIc gates(int vcc, int gnd) {
        return gates.computeIfAbsent(List.of(vcc, gnd), k -> new LogicIc(board.circuit(), vcc, gnd, board.supplyVoltage()));
    }

    private void lay(boolean sheet) {
        Circuit c = board.circuit();
        int vcc = chip.supplyNet() >= 0 ? node[chip.supplyNet()] : -1, gnd = node[chip.groundNet()];
        ChipDesign.Core inside = vcc < 0 ? null : chip.core();
        if (inside != null && !ChipDesign.canRun(board, vcc, gnd)) {
            inside = null;
        }
        Leaf[] leaves = chip.leaves();
        boolean[] gated = new boolean[node.length], met = new boolean[node.length], held = new boolean[node.length], used = new boolean[node.length];
        for (int i = 0; i < leaves.length; i++) {
            if (inside != null && inside.inside()[i]) {
                continue;
            }
            Leaf l = leaves[i];
            for (int n : l.net()) {
                used[n] = true;
                gated[n] |= l.isLogic();
                met[n] |= !l.isLogic();
                held[n] |= l.part().kind() == BoardDesign.Kind.CAPACITOR;
            }
        }
        if (inside != null) {
            for (int n : inside.portNet()) {
                used[n] = true;
            }
        }
        for (int n = 0; n < node.length; n++) {
            boolean pad = node[n] >= 0;
            if (!pad && (used[n] || inside == null)) {
                node[n] = c.addNode();
            }
            if (node[n] >= 0 && node[n] != vcc && node[n] != gnd && !held[n]) {
                c.add(new Capacitor(node[n], gnd, met[n] || pad ? netFarads(n) * METAL_FARADS / LogicIc.NODE_CAPACITANCE : netFarads(n), 0));
            }
            if (met[n] && node[n] >= 0) {
                c.keepAwake(node[n]);
            }
        }
        for (int i = 0; i < leaves.length; i++) {
            if (inside != null && inside.inside()[i]) {
                continue;
            }
            Leaf l = leaves[i];
            int[] n = Arrays.stream(l.net()).map(k -> node[k]).toArray();
            if (l.isLogic()) {
                if (l.supply() >= 0 && l.ground() >= 0) {
                    ChipDesign.etch(gates(node[l.supply()], node[l.ground()]), l.part(), n);
                }
                continue;
            }
            int first = c.nodeCount();
            Element e = board.element(l.part(), sheet ? l.index() : -1, n, 0.5);
            for (int k = first; k < c.nodeCount(); k++) {
                c.keepAwake(k);
            }
            PartModel m = null;
            if (!board.inner.isEmpty()) {
                m = board.inner.remove(0);
                own.add(m);
            } else if (sheet && l.index() >= 0) {
                m = board.modelOf(l.index());
                board.isPart(l.index(), e);
            }
            if (m != null) {
                modelled.add(m);
            } else if (e != null) {
                bare.add(e);
            }
        }
        if (inside != null) {
            LogicIc ic = gates(vcc, gnd);
            int[] ports = new int[inside.portNet().length];
            for (int k = 0; k < ports.length; k++) {
                int outside = node[inside.portNet()[k]];
                ports[k] = inside.isInput()[k] ? ic.inverter(ic.inverter(outside, true), false) : outside;
            }
            core = c.addDie(inside.die(), ic, vcc, ports);
            feeds = vcc;
        }
    }

    /** Called once a step of the circuit's: also has the parts on it that wear do so. */
    void stepped(double dt) {
        for (PartModel m : own) {
            m.stepped(dt);
        }
    }

    boolean hasFailedPart() {
        for (PartModel m : own) {
            if (m.failed()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public double dissipation() {
        double w = 0;
        for (LogicIc ic : gates.values()) {
            w += ic.dissipation();
        }
        for (Element e : bare) {
            w += Math.abs(e.power());
        }
        for (PartModel m : modelled) {
            w += Math.abs(m.watts);
        }
        return w;
    }
}
