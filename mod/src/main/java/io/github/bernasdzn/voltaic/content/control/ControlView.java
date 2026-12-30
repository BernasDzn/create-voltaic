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
package io.github.bernasdzn.voltaic.content.control;

import io.github.bernasdzn.voltaic.solver.telecontrol.ControlRoomLink;
import io.github.bernasdzn.voltaic.solver.telecontrol.Reading;
import io.github.bernasdzn.voltaic.solver.telecontrol.Reading.Kind;
import io.github.bernasdzn.voltaic.solver.telecontrol.SingleLine;
import io.github.bernasdzn.voltaic.solver.telecontrol.SingleLine.Role;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * What a control room knows and shows: its stations, how they are joined, what they said last, and its log. The server's cabinet
 * fills one in and the players near it get a copy: what seldom changes with the block, the readings as {@linkplain #news news}.
 */
public final class ControlView {
    /** Lines of the log that are kept. */
    public static final int LOG = 48;

    /** One station. */
    public static final class Unit {
        public final int number;
        public final int serial;
        String name = "";
        ResourceLocation block = ResourceLocation.withDefaultNamespace("air");
        boolean between;
        int a = Survey.NONE, b = Survey.NONE;
        double ohms = Double.NaN;
        Knob knob = Knob.NONE;
        boolean shares;
        int gives;
        int hand;

        Reading reading = Reading.NONE;
        boolean known, lost, alarm, shed;
        /** On the server: the volts that are usual on its wires. */
        double usual;

        Unit(int number, int serial) {
            this.number = number;
            this.serial = serial;
        }

        public Reading reading() {
            return reading;
        }

        /** It has been heard since the cabinet has power, and still is. */
        public boolean heard() {
            return known && !lost;
        }

        public boolean lost() {
            return lost;
        }

        /** Something happened to it that nobody has acknowledged. */
        public boolean alarm() {
            return alarm;
        }

        /** The room switched it off because there wasn't enough for all. */
        public boolean shed() {
            return shed;
        }

        public boolean between() {
            return between;
        }

        public int a() {
            return a;
        }

        public int b() {
            return b;
        }

        public Knob knob() {
            return knob;
        }

        public boolean shares() {
            return shares;
        }

        public int gives() {
            return gives;
        }

        /** The number of the station whose knob works this one, or 0. */
        public int hand() {
            return hand;
        }

        public String givenName() {
            return name;
        }

        public ResourceLocation block() {
            return block;
        }

        /** The name it was given, or what it is and its number. */
        public Component name() {
            return !name.isEmpty() ? Component.literal(name)
                : Component.empty().append(BuiltInRegistries.BLOCK.get(block).getName()).append(" " + number);
        }

        Role role() {
            return switch (reading.kind()) {
                case SOURCE -> Role.SOURCE;
                case STORE -> Role.STORE;
                case LOAD -> Role.LOAD;
                case SWITCH, METER, CONVERTER -> between ? Role.THROUGH : a >= 0 ? Role.LOAD : Role.LOOSE;
                case NOTHING, KNOB -> Role.LOOSE;
            };
        }
    }

    private final Map<Integer, Unit> units = new TreeMap<>();
    private final Deque<Entry> log = new ArrayDeque<>();

    ControlRoomLink.Status status = ControlRoomLink.Status.OFF;
    boolean onMains, overVolts;
    float reserve, watts, supplyVolts, lineVolts, lineAmps, round;
    /** Alarms that nobody has acknowledged. */
    int alarms;
    boolean sharing, shedding;
    /** The volts it is to keep, or 0: what it found when it first saw some. */
    float hold;
    /** The volts it takes for right. */
    float nominal;
    int selected;
    /** Ticks for which touching the selected one again works it. */
    int armed;

    @Nullable
    private SingleLine drawing;
    private List<Unit> drawn = List.of();
    @Nullable
    private List<SingleLine.Item> drawnOf;

    public Collection<Unit> units() {
        return Collections.unmodifiableCollection(units.values());
    }

    @Nullable
    public Unit unit(int number) {
        return units.get(number);
    }

    Map<Integer, Unit> map() {
        return units;
    }

    public Deque<Entry> log() {
        return log;
    }

    public ControlRoomLink.Status status() {
        return status;
    }

    public boolean isOn() {
        return status != ControlRoomLink.Status.OFF;
    }

    public boolean onMains() {
        return onMains;
    }

    public boolean overVolts() {
        return overVolts;
    }

    public float reserve() {
        return reserve;
    }

    public float watts() {
        return watts;
    }

    public float supplyVolts() {
        return supplyVolts;
    }

    public float lineVolts() {
        return lineVolts;
    }

    public float lineAmps() {
        return lineAmps;
    }

    public float round() {
        return round;
    }

    public int alarms() {
        return alarms;
    }

    public boolean sharing() {
        return sharing;
    }

    public boolean shedding() {
        return shedding;
    }

    public float hold() {
        return hold;
    }

    public float nominal() {
        return nominal;
    }

    public int selected() {
        return selected;
    }

    public boolean armed() {
        return armed > 0;
    }

    /** The station whose knob is to be turned for this one: itself, or its hand; null if there is none. */
    @Nullable
    public Unit turned(@Nullable Unit u) {
        if (u == null) {
            return null;
        }
        Unit hand = u.hand == 0 ? null : units.get(u.hand);
        Unit t = hand != null && hand.reading.dialLast() > 0 ? hand : u;
        return t.reading.dialLast() > 0 && !t.knob.isNone() ? t : null;
    }

    /** What the sources give together, watts, and what the most that they can. */
    public double generated() {
        double w = 0;
        for (Unit u : units.values()) {
            if (u.heard() && u.reading.kind() == Kind.SOURCE && !Double.isNaN(u.reading.watts())) {
                w += u.reading.watts();
            }
        }
        return w;
    }

    // ---- the drawing -----------------------------------------------------------------------

    /** The network as it is drawn; {@link #drawn} has the station of each of its items. */
    public SingleLine drawing() {
        // a knob that works a machine is shown with that machine
        List<Unit> shown = units.values().stream().filter(u -> units.values().stream().noneMatch(o -> o.hand == u.number && turned(o) == u)).toList();
        List<SingleLine.Item> items = new ArrayList<>();
        shown.forEach(u -> items.add(new SingleLine.Item(u.role(), u.a, u.between ? u.b : Survey.NONE)));
        drawn = shown;
        if (drawing == null || !items.equals(drawnOf)) {
            drawnOf = items;
            drawing = new SingleLine(items);
        }
        return drawing;
    }

    /** The station drawn as an item of the last {@link #drawing}. */
    public Unit drawn(int item) {
        return drawn.get(item);
    }

    // ---- to the players ------------------------------------------------------------------------

    void save(CompoundTag t, HolderLookup.Provider registries) {
        ListTag all = new ListTag();
        for (Unit u : units.values()) {
            CompoundTag c = new CompoundTag();
            c.putInt("N", u.number);
            c.putString("Name", u.name);
            c.putString("Block", u.block.toString());
            c.putBoolean("Between", u.between);
            c.putInt("A", u.a);
            c.putInt("B", u.b);
            c.put("Knob", u.knob.save());
            c.putBoolean("Shares", u.shares);
            c.putInt("Gives", u.gives);
            c.putInt("Hand", u.hand);
            all.add(c);
        }
        t.put("Units", all);
        saveLog(t, registries);
        t.putByteArray("News", news());
    }

    void saveLog(CompoundTag t, HolderLookup.Provider registries) {
        ListTag lines = new ListTag();
        log.forEach(e -> lines.add(e.save(registries)));
        t.put("Log", lines);
    }

    void loadLog(CompoundTag t, HolderLookup.Provider registries) {
        log.clear();
        for (Tag l : t.getList("Log", Tag.TAG_COMPOUND)) {
            Entry e = Entry.load((CompoundTag) l, registries);
            if (e != null) {
                log.add(e);
            }
        }
    }

    void load(CompoundTag t, HolderLookup.Provider registries) {
        Map<Integer, Unit> before = new TreeMap<>(units);
        units.clear();
        for (Tag l : t.getList("Units", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) l;
            Unit u = new Unit(c.getInt("N"), 0);
            u.name = c.getString("Name");
            ResourceLocation block = ResourceLocation.tryParse(c.getString("Block"));
            u.block = block == null ? u.block : block;
            u.between = c.getBoolean("Between");
            u.a = c.getInt("A");
            u.b = c.getInt("B");
            u.knob = Knob.load(c.getCompound("Knob"));
            u.shares = c.getBoolean("Shares");
            u.gives = c.getInt("Gives");
            u.hand = c.getInt("Hand");
            if (before.get(u.number) != null) {
                u.reading = before.get(u.number).reading;
            }
            units.put(u.number, u);
        }
        loadLog(t, registries);
        read(t.getByteArray("News"));
    }

    private static final int HEAD = 33, EACH = 27;

    /** Everything that changes all the time, in as few bytes as will do. */
    byte[] news() {
        ByteBuffer b = ByteBuffer.allocate(HEAD + EACH * units.size());
        b.put((byte) (status.ordinal() | (onMains ? 8 : 0) | (overVolts ? 16 : 0) | (sharing ? 32 : 0) | (shedding ? 64 : 0)));
        b.put((byte) alarms).put((byte) selected).put((byte) Math.min(127, armed));
        b.put((byte) Math.round(200 * reserve));
        for (float f : new float[] {watts, supplyVolts, lineVolts, lineAmps, round, hold, nominal}) {
            b.putFloat(f);
        }
        b.position(HEAD);
        for (Unit u : units.values()) {
            Reading r = u.reading;
            b.put((byte) u.number).put((byte) (r.kind().ordinal() | (u.known ? 16 : 0) | (u.lost ? 32 : 0) | (u.alarm ? 64 : 0) | (u.shed ? 128 : 0)));
            b.put((byte) r.flags());
            for (double d : new double[] {r.volts(), r.beyond(), r.amps(), r.hertz(), r.level(), r.rated(), r.faultAmps(), r.faultOhms()}) {
                b.putShort(Float.floatToFloat16((float) d));
            }
            b.putFloat((float) r.watts()).putInt(r.dial() << 16 | r.dialLast());
        }
        return b.array();
    }

    void read(byte[] news) {
        if (news.length < HEAD) {
            return;
        }
        ByteBuffer b = ByteBuffer.wrap(news);
        int f = b.get();
        ControlRoomLink.Status[] all = ControlRoomLink.Status.values();
        status = all[Math.min(all.length - 1, f & 7)];
        onMains = (f & 8) != 0;
        overVolts = (f & 16) != 0;
        sharing = (f & 32) != 0;
        shedding = (f & 64) != 0;
        alarms = b.get() & 255;
        selected = b.get();
        armed = b.get();
        reserve = (b.get() & 255) / 200f;
        watts = b.getFloat();
        supplyVolts = b.getFloat();
        lineVolts = b.getFloat();
        lineAmps = b.getFloat();
        round = b.getFloat();
        hold = b.getFloat();
        nominal = b.getFloat();
        b.position(HEAD);
        while (b.remaining() >= EACH) {
            Unit u = units.get((int) b.get());
            int k = b.get() & 255, flags = b.get();
            double[] d = new double[8];
            for (int i = 0; i < d.length; i++) {
                d[i] = Float.float16ToFloat(b.getShort());
            }
            double w = b.getFloat();
            int dial = b.getInt();
            if (u != null) {
                u.known = (k & 16) != 0;
                u.lost = (k & 32) != 0;
                u.alarm = (k & 64) != 0;
                u.shed = (k & 128) != 0;
                Kind[] kinds = Kind.values();
                u.reading = new Reading(kinds[Math.min(kinds.length - 1, k & 15)], flags, d[0], d[1], d[2], w, d[3], d[4], dial >>> 16, dial & 0xFFFF,
                    d[5], d[6], d[7]);
            }
        }
    }
}
