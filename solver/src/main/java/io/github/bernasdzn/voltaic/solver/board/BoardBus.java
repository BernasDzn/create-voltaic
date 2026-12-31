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
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Connection;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.NetworkLineDevice;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.ToIntFunction;

/**
 * Boards that are plugged into the same bus: one circuit, in which the pins with the same name are one wire. Between
 * boards that wires of the world join, a signal is a tick on its way; on a bus it is there at once, so what is spread over many of
 * them runs as fast as on one.
 *
 * <p>A pin whose name no other board on the bus uses stays a post for the world's wires, as on any board, and so do the
 * supply pins and the grounds. Those are copper from board to board: a supply on one feeds them all.
 */
public final class BoardBus {
    /** The most boards on one bus. */
    public static final int MOST_BOARDS = 48;
    /** The copper of a bus's supply and ground from one board to another, in metres of heavy wire. */
    private static final double RAIL_LENGTH = 0.5;
    /** Of its volts, what the supply has to reach for fittings to do anything. */
    static final double ALIVE = 0.8;

    /** Something other than a board that works on a bus's wires (a screen, a keyboard). */
    public interface Fitting {
        /** The names of the bus's wires that it is on, besides the supply and the ground. */
        List<String> wires();

        /** Adds it to the circuit. {@code wires} gives the node of a wire by its name, "VCC" for the supply. */
        void build(Circuit circuit, ToIntFunction<String> wires, double supply);

        /** Between advances, once a tick; {@code on} while the bus has its volts. */
        default void tick(boolean on) {}

        /** What it turns into heat and light now. */
        default double watts() {
            return 0;
        }
    }

    private final Board bus;
    private final List<Fitting> fittings;
    private final List<BoardDevice> devices = new ArrayList<>();
    private final List<Connection> rails = new ArrayList<>();
    private double heat;
    private volatile double watts;
    /** Volts of its supply at the last exchange. */
    private volatile double supply;

    /** The volts most of {@code boards} are made for: what a bus with them on it runs at. The lower of two as common. */
    public static double volts(List<BoardDesign> boards) {
        Map<Double, Integer> count = new TreeMap<>();
        boards.stream().filter(BoardBus::usesSupply).forEach(d -> count.merge(d.supplyVoltage(), 1, Integer::sum));
        return count.entrySet().stream().reduce((a, b) -> b.getValue() > a.getValue() ? b : a).map(Map.Entry::getKey).orElse(5.0);
    }

    private static boolean usesSupply(BoardDesign d) {
        return d.pins().stream().anyMatch(p -> p.kind() == BoardDesign.PinKind.VCC && p.volts() == 0);
    }

    /** Whether a board can work on a bus of {@code volts}: a sound one, without radio on it, made for those volts. */
    public static boolean fits(Board board, double volts) {
        BoardDesign d = board.design();
        return board.runnable() && !Board.wantsCarrierBand(d) && (!usesSupply(d) || d.supplyVoltage() == volts);
    }

    /** {@code boards} must all {@linkplain #fits fit} on one of {@code volts}. */
    public BoardBus(double volts, List<BoardDesign> boards, List<Fitting> fittings) {
        BoardDesign ground = new BoardDesign();
        ground.setSupplyVoltage(volts);
        ground.addPin(new BoardDesign.Pin(BoardDesign.PinKind.GND, 0, 0, 0));
        this.fittings = List.copyOf(fittings);
        lines = fittings.stream().filter(NetworkPort.class::isInstance).map(f -> ((NetworkPort) f).line()).filter(java.util.Objects::nonNull).toList();
        bus = new Board(ground, boards, this.fittings);
        for (int k = 0; k < boards.size(); k++) {
            devices.add(null);
        }
        sides = new float[boards.size()][];
    }

    /** The name of the wire a pin plugs into: what the player called it, its volts for a supply pin; empty for a pin of no name. */
    public static String wireOf(BoardDesign d, BoardDesign.Pin pin) {
        return switch (pin.kind()) {
            case GND -> "GND";
            case VCC -> supplyWire(d.supplyOf(pin));
            default -> pin.name().toUpperCase(Locale.ROOT);
        };
    }

    public static String supplyWire(double volts) {
        return "+" + (volts == Math.rint(volts) ? String.valueOf((long) volts) : String.valueOf(volts)) + "V";
    }

    Circuit circuit() {
        return bus.circuit();
    }

    Board board(int place) {
        return bus.card(place);
    }

    /** The screws of its {@linkplain NetworkPort ways to other computers}. */
    List<NetworkLineDevice> lines() {
        return lines;
    }

    private final List<NetworkLineDevice> lines;

    /** The device for board {@code place}, to stand in the grid for it. */
    public BoardDevice device(long id, int place) {
        BoardDevice d = new BoardDevice(id, this, place);
        devices.set(place, d);
        if (sides[place] != null) {
            d.takeSide(sides[place]);
        }
        return d;
    }

    /** The boards on it, by place. */
    public List<BoardDevice> devices() {
        return devices;
    }

    /** Joins the grounds of its boards in the grid, and the pins of each supply: the copper they have in common. */
    public void joinRails(ElectricalGrid grid) {
        Map<String, BoardDevice> first = new HashMap<>();
        Map<String, Integer> firstPin = new HashMap<>();
        for (BoardDevice b : devices) {
            List<BoardDesign.Pin> pins = b.design().pins();
            for (int i = 0; i < pins.size(); i++) {
                BoardDesign.PinKind kind = pins.get(i).kind();
                if (kind != BoardDesign.PinKind.VCC && i != b.board().referencePin()) {
                    continue;
                }
                String wire = wireOf(b.design(), pins.get(i));
                BoardDevice lead = first.putIfAbsent(wire, b);
                if (lead == null) {
                    firstPin.put(wire, i);
                } else if (lead != b) {
                    rails.add(grid.connect(lead.terminal(firstPin.get(wire)), b.terminal(i), Wire.Gauge.HEAVY, RAIL_LENGTH));
                }
            }
        }
    }

    /** Takes the copper {@link #joinRails} put in out of the grid again: the bus is no more. */
    public void leaveRails(ElectricalGrid grid) {
        rails.forEach(grid::disconnect);
        rails.clear();
    }

    /** Volts on a wire, by the name its pins have. Between ticks. */
    public double wireVoltage(String name) {
        return bus.wireVoltage(name);
    }

    /** Volts its boards had when they last met the grid. */
    public double supplyVoltage() {
        return supply;
    }

    /** Whether those are the volts they are made for, or nearly. */
    public boolean powered() {
        return supply > ALIVE * bus.supplyVoltage();
    }

    /** Watts everything on it took over the last tick. */
    public double watts() {
        return watts;
    }

    // ---- while the game is off ----------------------------------------------------------

    /** Ticks it stands still for after {@link #goOnFrom} until its supply is there again. */
    private static final int MOST_WAIT = 100;
    private int waits;
    /** What it is to go on from, while it waits. */
    private byte[] stood;
    /** Begins what {@link #standing} writes, before the sum of what is burnt in. Older worlds begin with a number above zero. */
    private static final int BURNT = -1;
    /** What each board was to the grid then (see {@link BoardDevice#side}), by place; null: nothing yet. */
    private final float[][] sides;

    /** Where everything on it stands, for {@link #goOnFrom}; null if its power is off. Between ticks. */
    public byte[] standing() {
        if (stood != null) {
            return stood;
        }
        if (!powered() || circuit() == null) {
            return null;
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(BURNT);
            out.writeLong(burnt());
            circuit().giveState(out);
            for (BoardDevice d : devices) {
                for (float x : d.side()) {
                    out.writeFloat(x);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    /**
     * Has it go on, once its supply is there, from where one with the same on it stood. Not for one that has run already.
     * Returns whether it will: not from what a bus with anything else on it left. Nor if a program memory holds something else
     * now, as after an update that came with a newer BASIC: the processor went on in the middle of what had been there, and hung.
     */
    public boolean goOnFrom(byte[] standing) {
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(standing));
            in.mark(Integer.BYTES);
            long was = 0;
            if (in.readInt() == BURNT) {
                was = in.readLong();
            } else {
                in.reset();
            }
            if (was != burnt()) {
                return false;
            }
            circuit().takeState(in);
            for (int place = 0; place < sides.length && in.available() > 0; place++) { // (older worlds have none)
                float[] side = new float[2 * board(place).pinCount()];
                for (int i = 0; i < side.length; i++) {
                    side[i] = in.readFloat();
                }
                sides[place] = side;
                if (devices.get(place) != null) {
                    devices.get(place).takeSide(side);
                }
            }
        } catch (IOException e) {
            return false;
        }
        waits = MOST_WAIT;
        stood = standing;
        return true;
    }

    /** A sum over what the program memories on it hold; 0 if there are none. */
    private long burnt() {
        java.util.zip.CRC32 sum = new java.util.zip.CRC32();
        for (int place = 0; place < sides.length; place++) {
            for (BoardDesign.Part p : board(place).design().parts()) {
                if (p.kind() == BoardDesign.Kind.EPROM) {
                    sum.update(Programs.of(p.text()));
                } else if (p.kind() == BoardDesign.Kind.MICROCONTROLLER) {
                    sum.update(ChipProgram.ofText(p.text()).image());
                }
            }
        }
        return sum.getValue();
    }

    /** Once a tick: whether it is still to stand where it stood, for want of a supply. */
    boolean waits() {
        if (stood != null && waits-- > 0 && devices.stream().noneMatch(b -> b.board().supplied())) {
            return true;
        }
        stood = null;
        return false;
    }

    /** Swaps every board's values with the grid (see {@link BoardDevice#exchange()}); then the fittings have their turn. */
    void exchange(List<BoardDevice> present) {
        present.forEach(BoardDevice::takeBoardSide); // (each before any changes what the next one would ask)
        present.forEach(BoardDevice::exchange);
        present.forEach(BoardDevice::readPlugged);
        double total = present.stream().mapToDouble(BoardDevice::dissipation).sum();
        double period = present.stream().mapToDouble(b -> b.board().lastPeriod()).max().orElse(0);
        if (period > 0) {
            watts = total;
        }
        double own = total - fittings.stream().mapToDouble(Fitting::watts).sum();
        heat = heat * Math.exp(-period / BoardDevice.THERMAL_SECONDS) + Math.max(0, own) * period;
        if (heat > BoardDevice.MAX_POWER * present.size() * BoardDevice.THERMAL_SECONDS) {
            // the boards that something failed on, or the one that carries it all
            List<BoardDevice> hot = present.stream().filter(BoardDevice::anyPartFailed).toList();
            (hot.isEmpty() ? present.subList(0, 1) : hot).forEach(b -> b.burn(String.format(Locale.ROOT, "%.3g W on its bus", own)));
            heat = 0;
        }
        supply = wireVoltage(supplyWire(bus.supplyVoltage()));
        boolean on = powered();
        if (stood == null) { // (what stands still while it waits for its supply does so altogether)
            fittings.forEach(f -> f.tick(on));
        }
    }

    /** On the thread that has just run the circuit. */
    void settle() {
        devices.forEach(BoardDevice::settle);
    }
}
