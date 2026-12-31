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
package io.github.bernasdzn.voltaic.guide;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicConfig;
import io.github.bernasdzn.voltaic.content.multiblock.MultiblockController;
import io.github.bernasdzn.voltaic.content.solar.SolarBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Connection;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarPanelDevice;
import io.github.bernasdzn.voltaic.solver.telephone.Exchange;
import io.github.bernasdzn.voltaic.solver.telephone.LineSelectorDevice;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A live piece of the world on a page (a {@code rig}): real blocks, wired terminal to terminal,
 * on an {@link ElectricalGrid} of their own. Each block makes the same grid device it makes in
 * the world, and {@link RigPart} does for it what its block entity does each tick, so nothing on
 * a page is a number someone typed in.
 * <pre>
 * block: bat lead_acid_battery[facing=south] 0 0 0 charge=0.8
 * block: lamp incandescent_lamp[facing=up,bulb=120v_60w] 3 0 0
 * wire: bat.+ lamp.+ medium
 * wire: lamp.- bat.-
 * </pre>
 * A name of {@code _} is for blocks that are only there to look right. {@code spin: shaft = dyn.rpm}
 * turns a Create block with a machine. {@code tick: 0.0005} runs the grid in shorter ticks than the
 * game's, so a page can show the shape of a waveform.
 */
public final class RigBench implements Bench {
    static final List<String> KEYS = List.of("block", "wire", "spin", "tick", "floor", "yaw", "pitch", "zoom",
        "labels", "tall", "wall");

    /** One block as the page places it. */
    public record Placed(String name, BlockState state, BlockPos pos, Map<String, String> options, int line) {
        /** Every block space it fills: a big machine's frames too. */
        List<BlockPos> fills() {
            List<BlockPos> out = new ArrayList<>(List.of(pos));
            if (state.getBlock() instanceof MultiblockController machine) {
                for (int[] o : machine.frameOffsets()) {
                    out.add(MultiblockController.offset(pos, machine.facing(state), o[0], o[1], o[2]));
                }
            }
            return out;
        }
    }

    public record Joint(String a, String b, Wire.Gauge gauge, double length, int line) {}

    public record Spin(BlockPos pos, Expr rpm) {}

    public static final class Plan {
        public final List<Placed> blocks = new ArrayList<>();
        public final List<Joint> wires = new ArrayList<>();
        public final List<Spin> spins = new ArrayList<>();
        private double tick;
    }

    public static Plan plan(Fields f) {
        Plan plan = new Plan();
        for (Fields.Field x : f.each("block")) {
            plan.blocks.add(LiveSpec.at(x, () -> block(x)));
        }
        if (plan.blocks.isEmpty()) {
            throw new GuideException("a rig needs at least one 'block'");
        }
        Map<BlockPos, Placed> taken = new HashMap<>();
        for (Placed p : plan.blocks) {
            for (BlockPos at : p.fills()) {
                Placed other = taken.putIfAbsent(at, p);
                if (other != null) {
                    throw new GuideException("line " + p.line + ": '" + p.name + "' stands in the same space as '"
                        + other.name + "', at " + at.toShortString());
                }
            }
        }
        for (Fields.Field x : f.each("wire")) {
            plan.wires.add(LiveSpec.at(x, () -> wire(x)));
        }
        for (Fields.Field x : f.each("spin")) {
            plan.spins.add(LiveSpec.at(x, () -> {
                String[] eq = x.value().split("=", 2);
                if (eq.length < 2) {
                    throw new GuideException("a spin reads 'shaft = dyn.rpm'");
                }
                for (Placed p : plan.blocks) {
                    if (p.name.equals(eq[0].strip())) {
                        return new Spin(p.pos, Expr.parse(eq[1]));
                    }
                }
                throw new GuideException("no block is called '" + eq[0].strip() + "'");
            }));
        }
        plan.tick = f.number("tick", TICK);
        if (!(plan.tick > 0) || plan.tick > TICK) {
            throw new GuideException("a rig's tick is above 0 and at most 0.05 seconds");
        }
        new RigBench(plan); // mistakes in names and terminals show up here
        return plan;
    }

    private static Placed block(Fields.Field f) {
        String[] w = f.value().split("\\s+");
        if (w.length < 5) {
            throw new GuideException("a block reads 'name block[state] x y z option=value ...'");
        }
        Map<String, String> options = new LinkedHashMap<>();
        for (int i = 5; i < w.length; i++) {
            String[] eq = w[i].split("=", 2);
            if (eq.length < 2) {
                throw new GuideException("'" + w[i] + "' is not an option=value");
            }
            options.put(eq[0], eq[1]);
        }
        try {
            Placed p = new Placed(w[0], state(w[1]), new BlockPos(Integer.parseInt(w[2]), Integer.parseInt(w[3]),
                Integer.parseInt(w[4])), options, f.line());
            // y is where a machine stands, as when a player places it, not where its controller is
            int sunk = p.fills().stream().mapToInt(BlockPos::getY).min().orElseThrow() - p.pos.getY();
            return new Placed(p.name, p.state, p.pos.above(-sunk), options, p.line);
        } catch (NumberFormatException e) {
            throw new GuideException("'" + w[2] + " " + w[3] + " " + w[4] + "' is not a position");
        }
    }

    /** A block state as commands write it; the mod's own blocks need no namespace. */
    public static BlockState state(String text) {
        String t = text.contains(":") && (!text.contains("[") || text.indexOf(':') < text.indexOf('['))
            ? text : Voltaic.MOD_ID + ":" + text;
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), t, false).blockState();
        } catch (CommandSyntaxException e) {
            throw new GuideException("'" + text + "' is not a block state: " + e.getMessage());
        }
    }

    private static Joint wire(Fields.Field f) {
        String[] w = f.value().split("\\s+");
        if (w.length < 2) {
            throw new GuideException("a wire reads 'bat.+ lamp.+ medium 12m'");
        }
        Wire.Gauge gauge = Wire.Gauge.MEDIUM;
        double length = 0;
        for (int i = 2; i < w.length; i++) {
            if (w[i].matches("[\\d.]+m")) {
                length = Double.parseDouble(w[i].substring(0, w[i].length() - 1));
            } else {
                try {
                    gauge = Wire.Gauge.valueOf(w[i].toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    throw new GuideException("no wire gauge '" + w[i] + "' (light, medium or heavy)");
                }
            }
        }
        return new Joint(w[0], w[1], gauge, length, f.line());
    }

    /** What all the solar panels of a rig have in common. */
    private static final Set<String> SKY = Set.of("hour", "rain", "temperature", "tilt");

    /** One wire on the rig: its ends in the rig's own coordinates, and its connection on the grid. */
    public record Strand(RigPart a, int termA, RigPart b, int termB, Connection connection) {
        public Vec3 from() {
            return a.anchor(termA);
        }

        public Vec3 to() {
            return b.anchor(termB);
        }
    }

    private static final double TICK = 0.05;

    private final RigCoils coils;
    @org.jetbrains.annotations.Nullable
    private final RigReactor reactor;
    private final Plan plan;
    private final ElectricalGrid grid = new ElectricalGrid();
    private final Map<String, RigPart> parts = new LinkedHashMap<>();
    private final List<Strand> strands = new ArrayList<>();
    private final Set<Strand> burnt = new HashSet<>();
    private double time;
    private double owed;
    private double sinceWorldTick = TICK;

    RigBench(Plan plan) {
        this.plan = plan;
        long nextAux = Long.MIN_VALUE / 2;
        for (Placed p : plan.blocks) {
            if (!(p.state.getBlock() instanceof ElectricalBlock)) {
                continue;
            }
            RigPart part = new RigPart(p.name, p.pos, p.state, nextAux++);
            if (parts.putIfAbsent(p.name, part) != null) {
                throw new GuideException("line " + p.line + ": two blocks are called '" + p.name + "'");
            }
            part.join(grid);
            p.options.forEach((k, v) -> {
                try {
                    part.set(k, Bench.number(v));
                } catch (GuideException e) {
                    throw new GuideException("line " + p.line + ": " + e.getMessage());
                }
            });
        }
        // line selectors on a page are one exchange, as they stand
        List<LineSelectorDevice> lines = parts.values().stream().map(RigPart::device)
            .filter(LineSelectorDevice.class::isInstance).map(LineSelectorDevice.class::cast).toList();
        if (lines.size() > 1) {
            Exchange.of(lines);
            grid.relink(lines);
        }
        for (RigPart a : parts.values()) { // the straps along a row of solar panels
            if (a.state().getBlock() instanceof SolarBlock && a.state().getValue(SolarBlock.MINUS)) {
                RigPart b = partAt(a.pos.relative(SolarBlock.side(a.state(), true)));
                if (b != null && b.state().getBlock() == a.state().getBlock() && b.state().getValue(SolarBlock.PLUS)) {
                    grid.connect(a.gridTerminal(1), b.gridTerminal(0), Wire.Gauge.HEAVY, LevelGrid.BUSBAR_LENGTH);
                }
            }
        }
        for (Joint j : plan.wires) {
            try {
                RigPart a = part(j.a);
                RigPart b = part(j.b);
                int ta = a.terminal(after(j.a));
                int tb = b.terminal(after(j.b));
                double length = j.length > 0 ? j.length : Math.max(0.25, a.anchor(ta).distanceTo(b.anchor(tb)));
                strands.add(new Strand(a, ta, b, tb, grid.connect(a.gridTerminal(ta), b.gridTerminal(tb), j.gauge,
                    length)));
            } catch (GuideException e) {
                throw new GuideException("line " + j.line + ": " + e.getMessage());
            }
        }
        reactor = RigReactor.in(plan, parts.values());
        coils = new RigCoils(this);
        coils.tick(); // (so that they know what stands on them)
        // a page's circuit is small; it may take the time its frame allows, not a game tick's
        grid.setBudgetNanos(20_000_000L);
    }

    public Plan plan() {
        return plan;
    }

    public Iterable<RigPart> parts() {
        return parts.values();
    }

    /** The wires still in one piece. */
    public List<Strand> strands() {
        return burnt.isEmpty() ? strands : strands.stream().filter(s -> !burnt.contains(s)).toList();
    }

    @org.jetbrains.annotations.Nullable
    public RigPart partAt(BlockPos pos) {
        for (RigPart p : parts.values()) {
            if (p.pos.equals(pos)) {
                return p;
            }
        }
        return null;
    }

    private static String after(String name) {
        int dot = name.indexOf('.');
        if (dot < 0) {
            throw new GuideException("'" + name + "' names no terminal (bat.+)");
        }
        return name.substring(dot + 1);
    }

    private RigPart part(String name) {
        int dot = name.indexOf('.');
        String n = dot < 0 ? name : name.substring(0, dot);
        RigPart p = parts.get(n);
        if (p == null) {
            throw new GuideException("no electrical block is called '" + n + "'; there are "
                + String.join(", ", parts.keySet()));
        }
        return p;
    }

    /** The wire a name like {@code wire1} means (from 1, in the page's order), or null. */
    private Strand strand(String name) {
        if (!name.matches("wire\\d+\\..*")) {
            return null;
        }
        int n = Integer.parseInt(name.substring(4, name.indexOf('.')));
        if (n < 1 || n > strands.size()) {
            throw new GuideException("there are " + strands.size() + " wires, no '" + name + "'");
        }
        return strands.get(n - 1);
    }

    @Override
    public double get(String name) {
        if (name.equals("time")) {
            return time;
        }
        Strand s = strand(name);
        if (s != null) {
            return switch (after(name)) {
                case "amps" -> s.connection.current();
                case "temperature" -> s.connection.temperatureC();
                case "burnt" -> burnt.contains(s) ? 1 : 0;
                default -> throw new GuideException("a wire has amps, temperature and burnt, not '" + after(name) + "'");
            };
        }
        return isReactor(name) ? reactor.get(after(name)) : part(name).get(after(name));
    }

    private boolean isReactor(String name) {
        return reactor != null && name.startsWith(reactor.name + ".");
    }

    @Override
    public void set(String name, double value) {
        if (isReactor(name)) {
            reactor.set(after(name), value);
            return;
        }
        if (part(name).device() instanceof SolarPanelDevice && SKY.contains(after(name))) {
            parts.values().stream().filter(p -> p.device() instanceof SolarPanelDevice).forEach(p -> p.set(after(name), value));
            return;
        }
        part(name).set(after(name), value);
    }

    @Override
    public String unit(String name) {
        return isReactor(name) ? RigReactor.unit(after(name)) : name.contains(".") ? RigPart.unit(after(name)) : name.equals("time") ? "s" : "";
    }

    @Override
    public void advance(double seconds, long deadline) {
        owed = Math.min(owed + seconds, Math.max(seconds, 5 * plan.tick));
        while (owed >= plan.tick - 1e-9 && (deadline == Long.MAX_VALUE || System.nanoTime() < deadline)) {
            if (sinceWorldTick >= TICK - 1e-9) {
                sinceWorldTick = 0;
                coils.tick();
                parts.values().forEach(p -> p.worldTick(TICK));
                if (reactor != null) {
                    reactor.tick(TICK);
                }
                burn();
            }
            grid.tick(plan.tick);
            sinceWorldTick += plan.tick;
            time += plan.tick;
            owed -= plan.tick;
        }
    }

    /** Wires past the temperature at which they burn through in the world are gone here too. */
    private void burn() {
        for (Strand s : strands) {
            if (!burnt.contains(s) && s.connection.temperatureC() > VoltaicConfig.BURNOUT_TEMPERATURE.getDefault()) {
                grid.disconnect(s.connection);
                burnt.add(s);
            }
        }
    }

    /** The grid's own tick, seconds. */
    public double tick() {
        return plan.tick;
    }

    @Override
    public double time() {
        return time;
    }

    @Override
    public boolean runs() {
        return true;
    }

    @Override
    public List<String> broken() {
        List<String> out = new ArrayList<>();
        parts.values().stream().filter(RigPart::broken).forEach(p -> out.add(p.name));
        if (reactor != null && reactor.broken()) {
            out.add(reactor.name);
        }
        for (Strand s : burnt) {
            out.add("wire" + (strands.indexOf(s) + 1));
        }
        return out;
    }

    @Override
    public List<String> problems() {
        return List.of();
    }
}
