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
package io.github.bernasdzn.voltaic.content.challenge;

import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import io.github.bernasdzn.voltaic.content.acmachines.InductionMotorBlockEntity;
import io.github.bernasdzn.voltaic.content.board.BoardSurroundings;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.content.challenge.Circuit.Light;
import io.github.bernasdzn.voltaic.content.challenge.Circuit.Part;
import io.github.bernasdzn.voltaic.content.heater.ElectricHeaterBlock;
import io.github.bernasdzn.voltaic.content.motor.DcMotorBlockEntity;
import io.github.bernasdzn.voltaic.content.tools.MeterReader;
import io.github.bernasdzn.voltaic.content.tools.MultimeterItem;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.network.MeterReadingPayload;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.FuseDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarPanelDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TwoTerminalDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The challenges of lamps, power and boards: see each one's page in the guide for what it asks. */
final class Trials {
    private Trials() {}

    private static String percent(double part) {
        return String.format(Locale.ROOT, "%.0f %%", 100 * part);
    }

    private static double amps(@Nullable Device d) {
        return d instanceof TwoTerminalDevice<?> two ? two.current() : 0;
    }

    /** The shaft speed of a block, RPM, 0 for one that has none. */
    private static double rpm(Part p) {
        return p.entity() instanceof KineticBlockEntity k ? Math.abs(k.getSpeed()) : 0;
    }

    private static double blocks(BlockPos a, BlockPos b) {
        return Math.sqrt(a.distSqr(b));
    }

    // ---- the first hour ----------------------------------------------------------------------------

    static Marks light(Site site, Memory memory) {
        Marks best = new Marks(3);
        for (Circuit c : site.circuits) {
            double volts = c.sourceVolts();
            if (volts < 0.1) {
                continue;
            }
            best = Marks.better(best, new Marks(3).set(0, volts >= 10, Units.si(volts, "V")));
            for (Part p : c.lamps()) {
                LampDevice lamp = (LampDevice) p.device();
                double amps = Math.abs(lamp.current());
                best = Marks.better(best, new Marks(3).set(0, volts >= 10, Units.si(volts, "V"))
                    .set(1, amps > 0.02 * lamp.ratedPower() / lamp.ratedVoltage(), Units.si(amps, "A"))
                    .set(2, Circuit.lit(lamp), percent(Circuit.shine(lamp))));
            }
        }
        return best;
    }

    private static final class Switched {
        /** The switches that carried its current when it was last lit. */
        Set<BlockPos> by = Set.of();
        @Nullable
        BlockPos opened;
    }

    static Marks knifeSwitch(Site site, Memory memory) {
        Marks best = new Marks(3);
        for (Circuit c : site.circuits) {
            List<Part> switches = c.switches();
            if (switches.isEmpty()) {
                continue;
            }
            for (Part p : c.lamps()) {
                Switched was = memory.of(List.of("switch", p.pos()), Switched::new);
                double shine = Circuit.shine(p.device()), amps = Math.abs(amps(p.device()));
                boolean lit = Circuit.lit(p.device());
                if (lit) {
                    Set<BlockPos> by = new HashSet<>();
                    for (Part s : switches) {
                        if (Circuit.isClosed(s) && Math.abs(amps(s.device())) > 0.5 * amps) {
                            by.add(s.pos());
                        }
                    }
                    if (!by.isEmpty()) {
                        was.by = by;
                    }
                }
                // an open switch in the lamp's own loop has the whole supply across its blades
                double across = 0;
                for (Part s : switches) {
                    if (was.by.contains(s.pos()) && !Circuit.isClosed(s)) {
                        double v = Circuit.volts(s.device());
                        across = Math.max(across, v);
                        if (v >= 10 && shine < 0.05) {
                            was.opened = s.pos();
                        }
                    }
                }
                best = Marks.better(best, new Marks(3).set(0, !was.by.isEmpty(), percent(shine))
                    .set(1, was.opened != null, across > 0 ? Units.si(across, "V") : "")
                    .set(2, was.opened != null && lit && was.by.contains(was.opened)));
            }
        }
        return best;
    }

    static Marks both(Site site, Memory memory) {
        Marks best = new Marks(2);
        for (Circuit c : site.circuits) {
            Set<BlockPos> lit = new HashSet<>(), glowing = new HashSet<>();
            for (Part p : c.lamps()) {
                if (Circuit.lit(p.device())) {
                    lit.add(p.pos());
                }
                if (Circuit.shine(p.device()) >= 0.05) {
                    glowing.add(p.pos());
                }
            }
            Set<BlockPos> together = memory.of(List.of("both", c.key), HashSet::new);
            if (lit.size() >= 2) {
                together.clear();
                together.addAll(lit);
            }
            boolean out = together.stream().anyMatch(p -> !glowing.contains(p)), on = together.stream().anyMatch(lit::contains);
            best = Marks.better(best, new Marks(2).set(0, !together.isEmpty(), lit.size() + " / 2").set(1, out && on));
        }
        return best;
    }

    private static final class Measured {
        boolean lamp, wire;
    }

    static Marks measure(Site site, Memory memory) {
        Measured done = memory.of("measure", Measured::new);
        String lampRead = "", wireRead = "";
        if (site.player != null) {
            for (ItemStack meter : List.of(site.player.getMainHandItem(), site.player.getOffhandItem())) {
                MultimeterItem.Leads leads = meter.getItem() instanceof MultimeterItem ? MultimeterItem.leads(site.level, meter)
                    : MultimeterItem.Leads.OFF;
                if (leads.black() == null || leads.red() == null) {
                    continue;
                }
                MeterReadingPayload read = MeterReader.read(site.level, site.player, meter, null, 0, false);
                if (!Double.isFinite(read.volts())) {
                    continue;
                }
                String volts = Units.si(read.volts(), "V");
                BlockPos black = leads.black().pos(), red = leads.red().pos();
                if (black.equals(red)) {
                    if (site.grid.device(red) instanceof LampDevice lamp && site.circuitOf(red) != null) {
                        lampRead = volts;
                        done.lamp |= read.volts() > 0.9 * lamp.ratedVoltage() && read.volts() < 1.1 * lamp.ratedVoltage();
                    }
                } else if (site.circuitOf(red) != null) {
                    CableLink wire = site.grid.findCable(red, leads.red().term(), black, leads.black().term());
                    if (wire != null) {
                        wireRead = volts;
                        done.wire |= Math.abs(wire.wire().current()) >= 0.2;
                    }
                }
            }
        }
        return new Marks(2).set(0, done.lamp, lampRead).set(1, done.wire, wireRead);
    }

    private static final class Fused {
        boolean carried, blown;
    }

    static Marks fuse(Site site, Memory memory) {
        Marks best = new Marks(3);
        for (Circuit c : site.circuits) {
            List<Part> fuses = c.with(FuseDevice.class);
            if (fuses.isEmpty()) {
                continue;
            }
            boolean lit = c.lamps().stream().anyMatch(p -> Circuit.lit(p.device()));
            for (Part p : fuses) {
                FuseDevice fuse = (FuseDevice) p.device();
                Fused was = memory.of(List.of("fuse", p.pos()), Fused::new);
                double amps = Math.abs(fuse.current());
                boolean feeds = !fuse.isBlown() && lit && amps >= 0.05;
                was.carried |= feeds;
                was.blown |= was.carried && fuse.isBlown();
                best = Marks.better(best, new Marks(3).set(0, was.carried, Units.si(amps, "A")).set(1, was.blown).set(2, was.blown && feeds));
            }
        }
        return best;
    }

    // ---- power -------------------------------------------------------------------------------------

    /** Blocks from the generator to the motor it drives. */
    private static final int MOTOR_BLOCKS = 16;

    static Marks motor(Site site, Memory memory) {
        Marks best = new Marks(3);
        for (Circuit c : site.circuits) {
            for (Part p : c.parts) {
                if (!(p.entity() instanceof DcMotorBlockEntity || p.entity() instanceof InductionMotorBlockEntity)) {
                    continue;
                }
                KineticBlockEntity motor = (KineticBlockEntity) p.entity();
                double rpm = Math.abs(motor.getSpeed()), load = 0, away = 0;
                KineticNetwork shaft = motor.hasNetwork() ? motor.getOrCreateNetwork() : null;
                if (shaft != null) {
                    load = shaft.calculateStress();
                }
                for (Part s : c.sources()) {
                    // (one on the motor's own shaft would be turned by it)
                    boolean gives = Circuit.volts(s.device()) >= 10 && Math.abs(amps(s.device())) > 0.05;
                    if (gives && !(s.entity() instanceof KineticBlockEntity k && k.network != null && k.network.equals(motor.network))) {
                        away = Math.max(away, blocks(p.pos(), s.pos()));
                    }
                }
                boolean turns = rpm >= 32 && Math.abs(amps(p.device())) > 0.05;
                best = Marks.better(best, new Marks(3).set(0, turns, String.format(Locale.ROOT, "%.0f RPM", rpm))
                    .set(1, turns && load >= 1, String.format(Locale.ROOT, "%.0f SU", load))
                    .set(2, turns && away >= MOTOR_BLOCKS, String.format(Locale.ROOT, "%.0f m", away)));
            }
        }
        return best;
    }

    private static final class Stored {
        boolean charged;
        long since = -1;
    }

    /** Ticks that a battery must keep the lamp lit. */
    private static final int STORE_TICKS = 400;

    static Marks store(Site site, Memory memory) {
        Marks best = new Marks(3);
        for (Circuit c : site.circuits) {
            List<Part> batteries = c.with(BatteryDevice.class);
            if (batteries.isEmpty()) {
                continue;
            }
            Stored was = memory.of(List.of("store", c.key), Stored::new);
            double out = batteries.stream().mapToDouble(p -> amps(p.device())).sum();
            // what runs back into a generator at rest turns it as a motor, and empties the battery
            double back = 0;
            boolean rest = true, generators = false;
            for (Part s : c.sources()) {
                if (!(s.device() instanceof BatteryDevice)) {
                    generators = true;
                    back = Math.max(back, Math.abs(amps(s.device())));
                    rest &= rpm(s) == 0;
                }
            }
            was.charged |= generators && -out >= 0.2;
            boolean lit = c.lamps().stream().anyMatch(p -> Circuit.lit(p.device()));
            boolean alone = generators && rest && back < 0.1;
            if (!(was.charged && alone && lit && out > 0.05)) {
                was.since = -1;
            } else if (was.since < 0) {
                was.since = site.now;
            }
            long held = was.since < 0 ? 0 : Math.min(STORE_TICKS, site.now - was.since);
            best = Marks.better(best, new Marks(3).set(0, was.charged, out < 0 ? Units.si(-out, "A") : "")
                .set(1, was.charged && alone, generators && rest ? Units.si(back, "A") : "")
                .set(2, held >= STORE_TICKS, held / 20 + " / " + STORE_TICKS / 20 + " s"));
        }
        return best;
    }

    static Marks sun(Site site, Memory memory) {
        Marks best = new Marks(3);
        for (Circuit c : site.circuits) {
            double watts = 0;
            for (Part p : c.with(SolarPanelDevice.class)) {
                watts += Math.max(0, ((SolarPanelDevice) p.device()).outputPower());
            }
            if (watts < 1) {
                continue;
            }
            double in = -c.with(BatteryDevice.class).stream().mapToDouble(p -> amps(p.device())).sum();
            boolean alone = c.sources().stream().allMatch(p -> p.device() instanceof SolarPanelDevice || p.device() instanceof BatteryDevice
                || Circuit.isGenerator(p.state()) && rpm(p) == 0);
            boolean charged = in >= 0.5;
            best = Marks.better(best, new Marks(3).set(0, watts >= 100, Units.si(watts, "W"))
                .set(1, charged, in > 0 ? Units.si(in, "A") : "").set(2, charged && alone));
        }
        return best;
    }

    private record Sample(long at, double volts, double amps) {}

    private static final class Samples {
        /** The last second as it was, and the last half minute where it stood still. */
        final Deque<Sample> raw = new ArrayDeque<>(), still = new ArrayDeque<>();
    }

    /** Amps by which a generator's load must jump, and the part of its volts that it may lose over it. */
    private static final double STEADY_AMPS = 5, STEADY_PART = 0.04;

    static Marks steady(Site site, Memory memory) {
        Marks best = new Marks(2);
        for (Circuit c : site.circuits) {
            for (Part p : c.sources()) {
                if (!Circuit.isGenerator(p.state())) {
                    continue;
                }
                Samples s = memory.of(List.of("steady", p.pos()), Samples::new);
                Sample now = new Sample(site.now, Circuit.volts(p.device()), Math.abs(amps(p.device())));
                s.raw.add(now);
                while (site.now - s.raw.peek().at > 20) {
                    s.raw.poll();
                }
                // a dip while the regulator catches up doesn't count, where it comes to rest does
                boolean settled = s.raw.size() >= 5 && now.volts > 50 && s.raw.stream().allMatch(
                    o -> Math.abs(o.volts - now.volts) < 0.01 * now.volts && Math.abs(o.amps - now.amps) < 0.05 * now.amps + 0.1);
                if (settled) {
                    s.still.add(now);
                }
                while (!s.still.isEmpty() && site.now - s.still.peek().at > 600) {
                    s.still.poll();
                }
                double low = 1e9, high = 0, least = 1e9, most = 0;
                for (Sample o : s.still) {
                    low = Math.min(low, o.volts);
                    high = Math.max(high, o.volts);
                    least = Math.min(least, o.amps);
                    most = Math.max(most, o.amps);
                }
                boolean any = !s.still.isEmpty();
                boolean jump = any && most - least >= STEADY_AMPS;
                best = Marks.better(best, new Marks(2)
                    .set(0, jump, any ? String.format(Locale.ROOT, "%.1f - %.1f A", least, most) : Units.si(now.amps, "A"))
                    .set(1, jump && high - low <= STEADY_PART * high,
                        any ? String.format(Locale.ROOT, "%.0f - %.0f V", low, high) : Units.si(now.volts, "V")));
            }
        }
        return best;
    }

    /** How far, how much, and the part that the wires may keep. */
    private static final double FAR_BLOCKS = 96, FAR_WATTS = 1000, FAR_LOSS = 0.05;

    static Marks far(Site site, Memory memory) {
        Marks best = new Marks(3);
        for (Circuit c : site.circuits) {
            List<Part> sources = c.sources().stream().filter(p -> Circuit.volts(p.device()) >= 10).toList();
            if (sources.isEmpty()) {
                continue;
            }
            double distance = 0, watts = 0, lost = 0;
            for (Part p : c.parts) {
                boolean load = p.device() instanceof LampDevice || p.state().getBlock() instanceof ElectricHeaterBlock
                    || p.entity() instanceof DcMotorBlockEntity || p.entity() instanceof InductionMotorBlockEntity;
                double used = load && p.device() instanceof TwoTerminalDevice<?> d ? Math.abs(d.power()) : 0;
                if (used < 1) {
                    continue;
                }
                double away = sources.stream().mapToDouble(s -> blocks(p.pos(), s.pos())).min().orElse(0);
                distance = Math.max(distance, away);
                watts += away >= FAR_BLOCKS ? used : 0;
            }
            for (CableLink w : c.wires) {
                lost += w.wire().loss();
            }
            double part = watts + lost > 0 ? lost / (watts + lost) : 0;
            boolean enough = watts >= FAR_WATTS;
            best = Marks.better(best, new Marks(3)
                .set(0, distance >= FAR_BLOCKS, String.format(Locale.ROOT, "%.0f m", distance))
                .set(1, enough, Units.si(watts, "W"))
                .set(2, enough && part <= FAR_LOSS, enough ? String.format(Locale.ROOT, "%.1f %%", 100 * part) : ""));
        }
        return best;
    }

    // ---- boards ------------------------------------------------------------------------------------

    static Marks board(Site site, Memory memory) {
        Marks best = new Marks(2);
        for (Circuit c : site.circuits) {
            for (CircuitBoardBlockEntity b : c.boards()) {
                if (b.device() == null || b.burnt()) {
                    continue;
                }
                double volts = b.device().supplyVoltage();
                boolean own = b.design().parts().stream().anyMatch(p -> p.kind() == Kind.COIN_CELL);
                boolean runs = b.device().running() && (own || volts >= 1);
                double shine = Circuit.lights(b).stream().mapToDouble(Light::shine).max().orElse(0);
                best = Marks.better(best, new Marks(2).set(0, runs, own ? "" : Units.si(volts, "V"))
                    .set(1, runs && shine >= 0.2, percent(shine)));
            }
        }
        return best;
    }

    /** One light's flashes: when each of the last ones began. */
    private static final class Flashes {
        boolean on;
        final Deque<Long> began = new ArrayDeque<>();
        int hands;
    }

    private static final int FLASHES = 5;
    /** Ticks from one flash to the next, at least and at most. */
    private static final int QUICKEST = 6, SLOWEST = 100;

    static Marks blink(Site site, Memory memory) {
        Marks best = new Marks(2);
        for (Circuit c : site.circuits) {
            List<Light> lights = c.lights();
            int hands = lights.isEmpty() ? 0 : c.hands();
            for (Light l : lights) {
                Flashes f = memory.of(List.of("blink", l.key()), Flashes::new);
                if (f.hands != hands) {
                    f.hands = hands;
                    f.began.clear();
                }
                if (!f.on && l.on()) {
                    f.began.add(site.now);
                    if (f.began.size() > FLASHES) {
                        f.began.poll();
                    }
                }
                f.on = l.on() || f.on && !l.off();
                if (!f.began.isEmpty() && site.now - f.began.peekLast() > 2 * SLOWEST) {
                    f.began.clear();
                }
                double shortest = 1e9, longest = 0, sum = 0;
                Long before = null;
                for (long at : f.began) {
                    if (before != null) {
                        shortest = Math.min(shortest, at - before);
                        longest = Math.max(longest, at - before);
                        sum += at - before;
                    }
                    before = at;
                }
                double mean = f.began.size() > 1 ? sum / (f.began.size() - 1) : 0;
                boolean all = f.began.size() >= FLASHES;
                best = Marks.better(best, new Marks(2).set(0, all, f.began.size() + " / " + FLASHES)
                    .set(1, all && mean >= QUICKEST && mean <= SLOWEST && longest - shortest <= 0.25 * mean + 2 * Challenges.LOOK,
                        mean > 0 ? String.format(Locale.ROOT, "%.1f s", mean / 20) : ""));
            }
        }
        return best;
    }

    /** What the lights of a circuit did at each setting of its switches. */
    private static final class Settings {
        int now = -1, count;
        long since;
        final Map<Integer, Map<List<Object>, Boolean>> seen = new HashMap<>();
    }

    /** The most switches tried in pairs, and ticks after a throw until the lights have followed. */
    private static final int MOST_SWITCHES = 10, FOLLOW = 12;

    static Marks stairs(Site site, Memory memory) {
        Marks best = new Marks(3);
        for (Circuit c : site.circuits) {
            List<Boolean> thrown = new ArrayList<>();
            c.switches().forEach(s -> thrown.add(Circuit.isClosed(s)));
            for (CircuitBoardBlockEntity b : c.boards()) {
                List<BoardDesign.Part> parts = b.design().parts();
                for (int i = 0; i < parts.size(); i++) {
                    if (parts.get(i).kind() == Kind.SWITCH || parts.get(i).kind() == Kind.SLIDE_SWITCH) {
                        thrown.add(b.control(i) >= 0.5);
                    }
                }
            }
            List<Light> lights = c.lights();
            int n = Math.min(MOST_SWITCHES, thrown.size());
            if (n == 0 || lights.isEmpty()) {
                continue;
            }
            int setting = 0;
            for (int i = 0; i < n; i++) {
                setting |= thrown.get(i) ? 1 << i : 0;
            }
            Settings was = memory.of(List.of("stairs", c.key), Settings::new);
            if (was.count != n) {
                was.count = n;
                was.seen.clear();
            }
            if (was.now != setting) {
                was.now = setting;
                was.since = site.now;
            } else if (site.now - was.since >= FOLLOW) {
                Map<List<Object>, Boolean> shown = new HashMap<>();
                for (Light l : lights) {
                    if (l.on() || l.off()) {
                        shown.put(l.key(), l.on());
                    }
                }
                was.seen.put(setting, shown);
            }
            int most = 0;
            boolean each = false;
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    int a = 1 << i, b = 1 << j, rest = setting & ~a & ~b;
                    List<Map<List<Object>, Boolean>> four = new ArrayList<>();
                    for (int s : new int[] {rest, rest | a, rest | a | b, rest | b}) { // one throw apart, all the way round
                        if (was.seen.containsKey(s)) {
                            four.add(was.seen.get(s));
                        }
                    }
                    most = Math.max(most, four.size());
                    for (Light l : four.size() == 4 && !each ? lights : List.<Light>of()) {
                        each = true;
                        for (int k = 0; k < 4; k++) {
                            Boolean x = four.get(k).get(l.key()), y = four.get((k + 1) % 4).get(l.key());
                            each &= x != null && y != null && !x.equals(y);
                        }
                        if (each) {
                            break;
                        }
                    }
                }
            }
            best = Marks.better(best, new Marks(3).set(0, n >= 2).set(1, n >= 2 && most == 4, n >= 2 ? most + " / 4" : "").set(2, each));
        }
        return best;
    }

    private static final class Dusk {
        int hands;
        double day = -1, night = -1;
    }

    static Marks dusk(Site site, Memory memory) {
        Marks best = new Marks(3);
        for (Circuit c : site.circuits) {
            for (CircuitBoardBlockEntity b : c.boards()) {
                if (b.device() == null || !b.device().running() || b.design().parts().stream().noneMatch(p -> p.kind().sensesLight())) {
                    continue;
                }
                double lux = BoardSurroundings.lux(site.level, b.getBlockPos());
                String here = Units.si(lux, "lx");
                best = Marks.better(best, new Marks(3).set(0, true, here));
                int hands = c.hands();
                for (Light l : c.lights()) {
                    Dusk was = memory.of(List.of("dusk", b.getBlockPos(), l.key()), Dusk::new);
                    if (was.hands != hands) {
                        was.hands = hands; // lit by hand is no night light
                        was.day = was.night = -1;
                    }
                    if (l.off() && lux >= 5) {
                        was.day = Math.max(was.day, lux);
                    }
                    if (l.on() && lux < was.day / 4) {
                        was.night = lux;
                    }
                    best = Marks.better(best, new Marks(3).set(0, true, here)
                        .set(1, was.day > 0, was.day > 0 ? Units.si(was.day, "lx") : "")
                        .set(2, was.night >= 0 && l.on(), was.night >= 0 ? Units.si(was.night, "lx") : ""));
                }
            }
        }
        return best;
    }
}
