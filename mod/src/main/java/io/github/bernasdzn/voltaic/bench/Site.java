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
package io.github.bernasdzn.voltaic.bench;

import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.trains.entity.Train;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.content.board.CircuitCardItem;
import io.github.bernasdzn.voltaic.content.creative.CreativeSourceBlockEntity;
import io.github.bernasdzn.voltaic.content.multiblock.MultiblockController;
import io.github.bernasdzn.voltaic.gametest.MachineScript;
import io.github.bernasdzn.voltaic.gametest.RailwayYard;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.guide.RigBench;
import io.github.bernasdzn.voltaic.guide.RigPart;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/**
 * Flat ground that a scene is built on, plot after plot, and cleared of it again.
 */
final class Site {
    /** Ground level of a flat world: what stands on it stands here. */
    static final int FLOOR = -60;
    private static final int HALF_WIDTH = Integer.getInteger("voltaic.bench.width", 280) / 2;
    /** Free blocks between two plots. */
    private static final int GAP = 2;

    final ServerLevel level;
    final LevelGrid grid;
    private final Player hand;
    private final Path layouts;
    private final List<AABB> built = new ArrayList<>();
    final Map<String, List<MachineScript>> scripts = new TreeMap<>();
    /** Done at each tick of the scene, with the ticks it has run. */
    final List<java.util.function.LongConsumer> doings = new ArrayList<>();
    /** What clearing blocks away would leave behind. */
    private final List<Runnable> undone = new ArrayList<>();
    private int x = -HALF_WIDTH, z = -HALF_WIDTH, rowDepth;

    Site(ServerLevel level, Path layouts) {
        this.level = level;
        this.layouts = layouts;
        grid = LevelGrid.get(level);
        hand = FakePlayerFactory.getMinecraft(level);
    }

    /** The lowest corner of a free plot of this size, row by row. */
    BlockPos plot(int width, int height, int depth) {
        if (x + width > HALF_WIDTH) {
            x = -HALF_WIDTH;
            z += rowDepth + GAP;
            rowDepth = 0;
        }
        if (z + depth > HALF_WIDTH) {
            throw new IllegalStateException("the site is full");
        }
        BlockPos at = new BlockPos(x, FLOOR, z);
        x += width + GAP;
        rowDepth = Math.max(rowDepth, depth);
        built.add(new AABB(at.getX(), at.getY(), at.getZ(), at.getX() + width, at.getY() + height, at.getZ() + depth));
        return at;
    }

    void set(BlockPos p, BlockState state) {
        level.setBlock(p, state, Block.UPDATE_ALL);
        if (state.getBlock() instanceof MultiblockController m) {
            m.placeFrames(level, p, m.facing(state), VoltaicBlocks.MACHINE_FRAME.get());
        }
        if (state.getBlock() instanceof ElectricalBlock) {
            grid.ensureDevice(p, state);
        }
    }

    void wire(BlockPos a, int termA, BlockPos b, int termB, Wire.Gauge gauge) {
        Vec3 pa = anchor(a, termA), pb = anchor(b, termB);
        grid.connect(a, termA, b, termB, gauge, Math.max(0.25, pa.distanceTo(pb)));
    }

    private Vec3 anchor(BlockPos p, int term) {
        BlockState s = level.getBlockState(p);
        return Vec3.atLowerCornerOf(p).add(((ElectricalBlock) s.getBlock()).terminalAnchor(level, p, s, term));
    }

    /** Sets a creative instrument. */
    void source(BlockPos p, Map<String, Double> settings) {
        CreativeSourceBlockEntity be = (CreativeSourceBlockEntity) level.getBlockEntity(p);
        CompoundTag t = be.settings().copy();
        settings.forEach(t::putDouble);
        be.applySettings(t);
    }

    // ---- machines ----------------------------------------------------------------------

    /** Places a shipped machine; with {@code work}, a player keeps it busy. */
    void machine(String name, boolean on, boolean work) {
        StructureTemplate t = level.getStructureManager().get(ResourceLocation.fromNamespaceAndPath(Voltaic.MOD_ID, "machines/" + name))
            .orElseThrow(() -> new IllegalArgumentException("no machine " + name));
        BlockPos at = place(t);
        if (on) {
            List<String> lines = lines(layouts.resolve("machines").resolve(name + ".work"));
            int loop = lines.indexOf("loop");
            // switched on and left alone: what comes before the player starts to work it
            scripts.computeIfAbsent(name, k -> new ArrayList<>()).add(new MachineScript(level, hand, name, at,
                work ? lines : lines.subList(0, loop)).quietly(20));
        }
    }

    /** Places a schematic of docs/layouts/computer. */
    void computer(String name) {
        StructureTemplate t = new StructureTemplate();
        try {
            t.load(level.holderLookup(Registries.BLOCK),
                NbtIo.readCompressed(layouts.resolve("computer").resolve(name + ".nbt"), NbtAccounter.unlimitedHeap()));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        BlockPos at = place(t);
        // the levers ship down, which holds the computer at its start
        for (BlockPos p : BlockPos.betweenClosed(at, at.offset(t.getSize()))) {
            if (level.getBlockState(p).is(Blocks.LEVER)) {
                scripts.computeIfAbsent(name, k -> new ArrayList<>()).add(new MachineScript(level, hand, name, p.immutable(),
                    List.of("wait 40", "use 0 0 0")).quietly(1));
            }
        }
    }

    private BlockPos place(StructureTemplate t) {
        BlockPos at = plot(t.getSize().getX(), t.getSize().getY() + 1, t.getSize().getZ());
        t.placeInWorld(level, at, at, new StructurePlaceSettings(), level.getRandom(), Block.UPDATE_CLIENTS);
        return at;
    }

    private static List<String> lines(Path file) {
        try {
            return Files.readAllLines(file).stream().map(String::strip).filter(l -> !l.isEmpty() && l.charAt(0) != '#').toList();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---- boards ------------------------------------------------------------------------

    /** Every .pcb in docs/layouts whose path matches, each alone with supplies of its own. */
    void boards(String only) {
        try (var files = Files.walk(layouts)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".pcb") && p.toString().matches(".*" + only + ".*")).sorted().toList()) {
                board(BoardDesign.decode(Files.readString(f).strip()));
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    void board(BoardDesign d) {
        BlockPos at = plot(3, 2, 4);
        set(at, VoltaicBlocks.CIRCUIT_BOARD.getDefaultState());
        ((CircuitBoardBlockEntity) level.getBlockEntity(at)).setCard(CircuitCardItem.make(d));
        int ground = -1;
        for (int i = 0; i < d.pins().size(); i++) {
            ground = d.pins().get(i).kind() == BoardDesign.PinKind.GND ? i : ground;
        }
        Map<Double, BlockPos> supplies = new HashMap<>();
        for (int i = 0; i < d.pins().size(); i++) {
            BoardDesign.Pin p = d.pins().get(i);
            if (p.kind() != BoardDesign.PinKind.VCC || ground < 0) {
                continue;
            }
            double v = d.supplyOf(p);
            BlockPos s = supplies.get(v);
            if (s == null) {
                s = at.offset(supplies.size() % 3, 0, 2 + supplies.size() / 3);
                supplies.put(v, s);
                set(s, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
                source(s, Map.of("voltage", v));
                wire(s, 1, at, ground, Wire.Gauge.LIGHT);
            }
            wire(s, 0, at, i, Wire.Gauge.LIGHT);
        }
    }

    // ---- blocks and wires ----------------------------------------------------------------

    /** Builds a rig of the guide's for real: its blocks, its wires, and a motor on every shaft it turns. */
    void rig(RigBench.Plan plan) {
        AABB box = null;
        for (RigBench.Placed p : plan.blocks) {
            AABB b = new AABB(p.pos());
            box = box == null ? b.inflate(1, 0, 1) : box.minmax(b.inflate(1, 0, 1)); // big machines reach a block out
        }
        BlockPos at = plot((int) box.getXsize() + 2, (int) box.getYsize() + 3, (int) box.getZsize() + 2)
            .offset(1 - (int) box.minX, 1 - (int) box.minY, 1 - (int) box.minZ);
        double rpm = 0;
        for (RigBench.Placed p : plan.blocks) {
            rpm = Math.max(rpm, Double.parseDouble(p.options().getOrDefault("rpm", "0")));
        }
        Map<String, RigBench.Placed> named = new HashMap<>();
        for (RigBench.Placed p : plan.blocks) {
            named.put(p.name(), p);
            BlockPos q = p.pos().offset(at);
            boolean motor = p.state().is(com.simibubi.create.AllBlocks.CREATIVE_MOTOR.get());
            if (motor) {
                motor(q, p.state(), rpm);
            } else {
                set(q, p.state());
            }
            Map<String, Double> settings = new HashMap<>();
            p.options().forEach((k, v) -> settings.put(k, number(v)));
            if (level.getBlockEntity(q) instanceof CreativeSourceBlockEntity) {
                source(q, settings);
            } else if (grid.device(q) instanceof BatteryDevice b && settings.containsKey("charge")) {
                b.setStateOfCharge(settings.get("charge") / 100);
            }
        }
        for (RigBench.Placed p : plan.blocks) {
            if (p.options().containsKey("rpm")) {
                spin(p.pos().offset(at), rpm);
            }
        }
        for (RigBench.Joint j : plan.wires) {
            RigBench.Placed a = named.get(j.a().substring(0, j.a().indexOf('.'))), b = named.get(j.b().substring(0, j.b().indexOf('.')));
            BlockPos pa = a.pos().offset(at), pb = b.pos().offset(at);
            double length = j.length() > 0 ? j.length() : 0;
            int ta = terminal(pa, j.a()), tb = terminal(pb, j.b());
            if (length == 0) {
                wire(pa, ta, pb, tb, j.gauge());
            } else {
                grid.connect(pa, ta, pb, tb, j.gauge(), length);
            }
        }
    }

    private static double number(String s) {
        return io.github.bernasdzn.voltaic.guide.Bench.number(s);
    }

    private int terminal(BlockPos p, String name) {
        BlockState s = level.getBlockState(p);
        return RigPart.terminal((ElectricalBlock) s.getBlock(), s, name.substring(0, name.indexOf('.')), name.substring(name.indexOf('.') + 1));
    }

    private void motor(BlockPos p, BlockState state, double rpm) {
        level.setBlock(p, state, Block.UPDATE_ALL);
        BlockEntity be = level.getBlockEntity(p);
        CompoundTag t = be.saveWithoutMetadata(level.registryAccess());
        t.putInt("ScrollValue", (int) Math.min(256, rpm));
        be.loadWithComponents(t, level.registryAccess());
    }

    /** Puts a creative motor at a free end of the shaft of the machine at {@code p}, unless one is there. */
    private void spin(BlockPos p, double rpm) {
        BlockState s = level.getBlockState(p);
        if (!(s.getBlock() instanceof IRotate r)) {
            return;
        }
        Set<BlockPos> own = new HashSet<>(Set.of(p));
        if (s.getBlock() instanceof MultiblockController m) {
            for (int[] o : m.frameOffsets()) {
                own.add(MultiblockController.offset(p, m.facing(s), o[0], o[1], o[2]));
            }
        }
        for (Direction d : Direction.values()) {
            if (!r.hasShaftTowards(level, p, s, d)) {
                continue;
            }
            BlockPos q = p;
            while (own.contains(q)) {
                q = q.relative(d);
            }
            if (level.getBlockState(q).is(com.simibubi.create.AllBlocks.CREATIVE_MOTOR.get())) {
                return;
            }
            if (level.getBlockState(q).isAir()) {
                motor(q, com.simibubi.create.AllBlocks.CREATIVE_MOTOR.getDefaultState()
                    .setValue(net.minecraft.world.level.block.DirectionalBlock.FACING, d.getOpposite()), rpm);
                return;
            }
        }
    }

    /** A railway between two stations, and a train that goes from one to the other and back. */
    void railway(boolean maglev) {
        int length = 80;
        BlockPos at = plot(length, 12, 9);
        RailwayYard yard = new RailwayYard(level, at.offset(0, 0, 2), length, maglev);
        yard.track();
        if (maglev) {
            yard.power(length / 2, 1000);
        } else {
            yard.wire(4, length - 6, 10);
            yard.feed(length - 6, 240);
        }
        BlockPos west = yard.west(), east = yard.east(10);
        yard.station(west, "West " + at.toShortString());
        yard.station(east, "East " + at.toShortString());
        yard.train(east, 1, maglev ? 0 : 2);
        Train[] train = new Train[1];
        boolean[] home = {true};
        doings.add(now -> {
            if (train[0] == null) {
                train[0] = now < 10 ? null : yard.assemble(east);
            } else if (now > 60 && now % 20 == 0 && train[0].speed == 0 && train[0].navigation.destination == null) {
                home[0] = !home[0];
                trips++;
                yard.send(train[0], home[0] ? east : west);
            }
        });
        undone.add(() -> yard.clear(train[0]));
    }

    /** Journeys the trains have set out on. */
    int trips;

    /** {@code n} circuits of a supply, a switch and a lamp each, on DC or AC. */
    void lamps(int n, boolean ac) {
        for (int i = 0; i < n; i++) {
            BlockPos at = plot(3, 2, 1);
            BlockPos sw = at.offset(1, 0, 0), lamp = at.offset(2, 0, 0);
            supply(at, ac, 120);
            set(sw, RigBench.state("knife_switch[face=floor,facing=east,open=false]"));
            set(lamp, RigBench.state("incandescent_lamp[facing=up,bulb=120v_60w]"));
            wire(at, 0, sw, 0, Wire.Gauge.LIGHT);
            wire(sw, 2, lamp, 0, Wire.Gauge.LIGHT);
            wire(lamp, 1, at, 1, Wire.Gauge.LIGHT);
        }
    }

    private void supply(BlockPos at, boolean ac, double volts) {
        if (ac) {
            set(at, VoltaicBlocks.CREATIVE_AC_SOURCE.getDefaultState());
            source(at, Map.of("voltage_rms", volts, "frequency", 50.0));
        } else {
            set(at, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
            source(at, Map.of("voltage", volts));
        }
    }

    /** Lamps in a street of the grid below. */
    static final int STREET = 20;

    /**
     * One network of {@code n} lamps: streets of {@link #STREET} side by side, each with a supply
     * and a switch, tied together at their far ends. Returns the switches.
     */
    List<BlockPos> town(int n, boolean ac) {
        int streets = (n + STREET - 1) / STREET;
        List<BlockPos> switches = new ArrayList<>();
        BlockPos before = null;
        for (int s = 0; s < streets; s++) {
            BlockPos at = plot(STREET + 2, 2, 1);
            supply(at, ac, 120);
            BlockPos last = at.offset(1, 0, 0);
            switches.add(last);
            set(last, RigBench.state("knife_switch[face=floor,facing=east,open=false]"));
            wire(at, 0, last, 0, Wire.Gauge.HEAVY);
            int plus = 2;
            BlockPos minus = at;
            for (int i = 0; i < STREET; i++) {
                BlockPos lamp = at.offset(2 + i, 0, 0);
                set(lamp, RigBench.state("incandescent_lamp[facing=up,bulb=120v_60w]"));
                wire(last, plus, lamp, 0, Wire.Gauge.MEDIUM);
                wire(minus, 1, lamp, 1, Wire.Gauge.MEDIUM);
                last = minus = lamp;
                plus = 0;
            }
            if (before != null) {
                wire(before, 0, last, 0, Wire.Gauge.MEDIUM);
                wire(before, 1, last, 1, Wire.Gauge.MEDIUM);
            }
            before = last;
        }
        return switches;
    }

    /** Whether every machine has been brought up: a reactor is long in coming to its heat. */
    boolean warm() {
        return scripts.values().stream().allMatch(l -> l.stream().allMatch(MachineScript::warm));
    }

    /** The middle of all that was built. */
    Vec3 middle() {
        return bounds().getCenter();
    }

    /** All that was built. */
    AABB bounds() {
        return built.stream().reduce(AABB::minmax).orElse(new AABB(BlockPos.ZERO));
    }

    /** Clicks a block as a player's empty hand would. */
    void click(BlockPos p) {
        level.getBlockState(p).useWithoutItem(level, hand, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(p),
            Direction.UP, p, false));
    }

    /** Takes everything away again. */
    void clear() {
        undone.forEach(Runnable::run);
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
        for (AABB b : built) {
            for (int y = (int) b.maxY; y >= (int) b.minY; y--) {
                for (int i = (int) b.minX; i <= (int) b.maxX; i++) {
                    for (int k = (int) b.minZ; k <= (int) b.maxZ; k++) {
                        BlockPos p = new BlockPos(i, y, k);
                        if (!level.getBlockState(p).isAir()) {
                            level.setBlock(p, Blocks.AIR.defaultBlockState(), flags);
                        }
                    }
                }
            }
        }
        List<Entity> left = new ArrayList<>();
        level.getAllEntities().forEach(left::add);
        for (Entity e : left) {
            if (!(e instanceof Player)) {
                e.discard();
            }
        }
    }
}
