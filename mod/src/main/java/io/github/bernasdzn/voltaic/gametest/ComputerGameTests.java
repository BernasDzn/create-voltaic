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
package io.github.bernasdzn.voltaic.gametest;

import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.utility.BlockHelper;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.content.board.CircuitCardItem;
import io.github.bernasdzn.voltaic.content.creative.CreativeSourceBlockEntity;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Voltaic-4 computer built in a world from the layouts in docs/layouts/computer: four
 * boards, a 5 V supply, a square-wave clock and a CLR source, wired pin to pin as the guide
 * says. It must count 0, 3, 6, 9 on the output board. Once it has, the build is saved as a
 * Create schematic (computer.nbt in the run folder, or where voltaic.export points).
 */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ComputerGameTests {
    private ComputerGameTests() {}

    /** Clock rate: each step needs a few ticks for the address and word to cross the wires. */
    static final double CLOCK_HZ = 2;

    @GameTest(template = "bench", timeoutTicks = 900)
    public static void computerCountsInThrees(GameTestHelper h) {
        if (RadioGameTests.skip(h, "computerCountsInThrees")) {
            return;
        }
        LevelGrid grid = LevelGrid.get(h.getLevel());
        BlockPos pc = board(h, new BlockPos(1, 1, 2), "program_counter.pcb");
        BlockPos rom = board(h, new BlockPos(3, 1, 2), "program_memory.pcb");
        BlockPos acc = board(h, new BlockPos(5, 1, 2), "accumulator.pcb");
        BlockPos out = board(h, new BlockPos(7, 1, 2), "output.pcb");
        BlockPos supply = source(h, grid, new BlockPos(1, 1, 5), false, s -> s.putDouble("voltage", 5));
        BlockPos clock = source(h, grid, new BlockPos(3, 1, 5), true, s -> {
            s.putDouble("wave", 1);
            s.putDouble("frequency", CLOCK_HZ);
            s.putDouble("amplitude", 2.5);
            s.putDouble("offset", 2.5);
        });
        // CLR: 5 V switched by a lever beside it (on = hold the computer cleared)
        BlockPos clear = source(h, grid, new BlockPos(5, 1, 5), false, s -> {
            s.putDouble("voltage", 5);
            s.putDouble("output", 2); // on redstone
        });
        BlockPos leverRel = new BlockPos(5, 1, 6);
        h.setBlock(leverRel, Blocks.LEVER.defaultBlockState()
            .setValue(net.minecraft.world.level.block.LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR)
            .setValue(net.minecraft.world.level.block.LeverBlock.POWERED, true));
        Wiring w = new Wiring(h, grid);
        for (BlockPos b : List.of(pc, rom, acc, out)) {
            w.wire(supply, 0, b, BoardDesign.PinKind.VCC, 1);
            w.wire(supply, 1, b, BoardDesign.PinKind.GND, 1);
        }
        w.link(clock, 1, supply, 1);
        w.link(clear, 1, supply, 1);
        for (BlockPos b : List.of(pc, acc, out)) {
            w.wire(clock, 0, b, BoardDesign.PinKind.IN, 1);
            w.wire(clear, 0, b, BoardDesign.PinKind.IN, 2);
        }
        for (int i = 0; i < 4; i++) {
            w.pins(rom, 1 + i, pc, 4 + i);   // D0-3 (IMM) to the jump address
            w.pins(rom, 1 + i, acc, 5 + i);  // and to the adder
            w.pins(pc, 1 + i, rom, 1 + i);   // PC0-3 address the memory
            w.pins(acc, 1 + i, out, 4 + i);  // A0-3 to the output register
        }
        w.pins(rom, 8, pc, 3);   // D7 JMP
        w.pins(rom, 7, acc, 3);  // D6 LDA
        w.pins(rom, 6, acc, 4);  // D5 ZERO
        w.pins(rom, 5, out, 3);  // D4 OUT
        List<Integer> shown = new ArrayList<>();
        int[] start = {-1};
        h.onEachTick(() -> {
            long t = h.getTick();
            if (t == 17) {
                // the CLR lever off: the program starts from address 0
                h.pullLever(leverRel);
            }
            if (t < 22) {
                return;
            }
            int o = word(grid, out, 4);
            int p = word(grid, pc, 4);
            if (o >= 0 && (shown.isEmpty() || shown.get(shown.size() - 1) != o)) {
                shown.add(o);
                RadioGameTests.log(h, "output " + o + " (PC " + p + ")");
            }
            if (shown.size() >= 5 && start[0] < 0) {
                start[0] = (int) t;
                h.assertTrue(shown.subList(0, 5).equals(List.of(0, 3, 6, 9, 12)), "counts in threes: " + shown);
                export(h);
                h.succeed();
            }
        });
    }

    /** Every pin of a board with its voltage to GND 1, for logs. */
    static String pins(LevelGrid grid, BlockPos board) {
        if (!(grid.device(board) instanceof BoardDevice d)) {
            return "no board";
        }
        BoardDesign design = d.board().design();
        int gnd = pin(design, BoardDesign.PinKind.GND, 1);
        StringBuilder sb = new StringBuilder(d.burnt() ? "BURNT " : "");
        for (int k = 0; k < design.parts().size(); k++) {
            if (d.partFailed(k)) {
                sb.append("failed part ").append(k).append(' ').append(design.parts().get(k).kind()).append(' ');
            }
        }
        for (int i = 0; i < design.pins().size(); i++) {
            sb.append(String.format(java.util.Locale.ROOT, "%s=%.2f ", design.pins().get(i).title(),
                d.pinVoltage(i) - d.pinVoltage(gnd)));
        }
        return sb.toString();
    }

    /** The output pins O1..On of a board as a number, or -1 while any is between levels. */
    static int word(LevelGrid grid, BlockPos board, int bits) {
        if (!(grid.device(board) instanceof BoardDevice d)) {
            return -1;
        }
        BoardDesign design = d.board().design();
        int gnd = pin(design, BoardDesign.PinKind.GND, 1);
        int w = 0;
        for (int i = 0; i < bits; i++) {
            double v = d.pinVoltage(pin(design, BoardDesign.PinKind.OUT, 1 + i)) - d.pinVoltage(gnd);
            if (v > 0.5 && v < 4.5) {
                return -1;
            }
            w |= (v > 2.5 ? 1 : 0) << i;
        }
        return w;
    }

    /** Saves the bench's floor and everything on it as a Create schematic. */
    static void export(GameTestHelper h) {
        // CLR stays low in the copy and the clock keeps running: paste it and it counts
        StructureTemplate t = new StructureTemplate();
        // from the blocks on the floor up, without the floor or the air
        BlockPos from = h.absolutePos(new BlockPos(0, 1, 1));
        t.fillFromWorld(h.getLevel(), from, new Vec3i(9, 1, 6), false, Blocks.AIR);
        Path file = Path.of(System.getProperty("voltaic.export", "computer.nbt"));
        try {
            NbtIo.writeCompressed(t.save(new CompoundTag()), file);
            System.out.println("[computer-test] schematic written to " + file.toAbsolutePath());
        } catch (java.io.IOException e) {
            throw new IllegalStateException("can't write " + file, e);
        }
    }

    static BlockPos board(GameTestHelper h, BlockPos rel, String file) {
        h.setBlock(rel, VoltaicBlocks.CIRCUIT_BOARD.getDefaultState());
        BlockPos at = h.absolutePos(rel);
        TestCleanup.removeOnFinish(h, at);
        ((CircuitBoardBlockEntity) h.getLevel().getBlockEntity(at)).setCard(CircuitCardItem.make(layout(file)));
        return at;
    }

    static BlockPos source(GameTestHelper h, LevelGrid grid, BlockPos rel, boolean generator,
                                   Consumer<CompoundTag> settings) {
        h.setBlock(rel, (generator ? VoltaicBlocks.CREATIVE_FUNCTION_GENERATOR.getDefaultState()
            : VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState()));
        BlockPos at = h.absolutePos(rel);
        TestCleanup.removeOnFinish(h, at);
        CreativeSourceBlockEntity s = (CreativeSourceBlockEntity) h.getLevel().getBlockEntity(at);
        CompoundTag st = s.settings().copy();
        settings.accept(st);
        s.applySettings(st);
        grid.ensureDevice(at, h.getLevel().getBlockState(at));
        return at;
    }

    /** Strings light wires, each a little longer than the straight line between its ends. */
    record Wiring(GameTestHelper h, LevelGrid grid) {
        void wire(BlockPos a, int termA, BlockPos board, BoardDesign.PinKind kind, int index) {
            link(a, termA, board, pin(design(board), kind, index));
        }

        void pins(BlockPos from, int out, BlockPos to, int in) {
            link(from, pin(design(from), BoardDesign.PinKind.OUT, out), to, pin(design(to), BoardDesign.PinKind.IN, in));
        }

        void link(BlockPos a, int termA, BlockPos b, int termB) {
            grid.ensureDevice(a, h.getLevel().getBlockState(a));
            grid.ensureDevice(b, h.getLevel().getBlockState(b));
            double length = Math.sqrt(a.distSqr(b)) + 1;
            grid.connect(a, termA, b, termB, Wire.Gauge.LIGHT, length);
        }

        BoardDesign design(BlockPos board) {
            return ((CircuitBoardBlockEntity) h.getLevel().getBlockEntity(board)).design();
        }
    }

    static int pin(BoardDesign d, BoardDesign.PinKind kind, int index) {
        for (int i = 0; i < d.pins().size(); i++) {
            BoardDesign.Pin p = d.pins().get(i);
            if (p.kind() == kind && p.index() == index) {
                return i;
            }
        }
        throw new IllegalArgumentException(d.name() + ": no " + kind + " " + index);
    }

    /** A layout from docs/layouts/computer (beside the radio layouts the tests are pointed at). */
    static BoardDesign layout(String file) {
        Path dir = Path.of(System.getProperty("voltaic.layouts", "docs/layouts/radio")).resolveSibling("computer");
        try {
            return BoardDesign.decode(Files.readString(dir.resolve(file)).trim());
        } catch (java.io.IOException e) {
            throw new IllegalStateException("can't read layout " + file + " in " + dir, e);
        }
    }

    /** The first circuit board named {@code name} between {@code a} and {@code b}, or null. */
    static BlockPos boardNamed(GameTestHelper h, BlockPos a, BlockPos b, String name) {
        LevelGrid grid = LevelGrid.get(h.getLevel());
        for (BlockPos p : BlockPos.betweenClosed(a, b)) {
            if (grid.device(p) instanceof BoardDevice d && d.board().design().name().equals(name)) {
                return p.immutable();
            }
        }
        return null;
    }

    /** The first lever between {@code a} and {@code b} (absolute). */
    static BlockPos leverIn(GameTestHelper h, BlockPos a, BlockPos b) {
        for (BlockPos p : BlockPos.betweenClosed(a, b)) {
            if (h.getLevel().getBlockState(p).is(Blocks.LEVER)) {
                return p.immutable();
            }
        }
        throw new IllegalStateException("no lever between " + a + " and " + b);
    }

    /** Flips the lever at an absolute position, as a player's click does. */
    static void flip(GameTestHelper h, BlockPos lever) {
        BlockState state = h.getLevel().getBlockState(lever);
        h.assertTrue(state.is(Blocks.LEVER), "a lever at " + lever);
        ((net.minecraft.world.level.block.LeverBlock) Blocks.LEVER).pull(state, h.getLevel(), lever, null);
    }

    /** The longest run of numbers shown that go up by one at a time (15 rolls over to 0). */
    static int longestCount(List<Integer> shown) {
        int best = shown.isEmpty() ? 0 : 1, run = 1;
        for (int i = 1; i < shown.size(); i++) {
            run = shown.get(i) == (shown.get(i - 1) + 1) % 16 ? run + 1 : 1;
            best = Math.max(best, run);
        }
        return best;
    }

    /** Whether the last three numbers shown count up by one. */
    static boolean countsUp(List<Integer> shown) {
        int n = shown.size();
        return n >= 3 && shown.get(n - 1) == (shown.get(n - 2) + 1) % 16 && shown.get(n - 2) == (shown.get(n - 3) + 1) % 16;
    }

    /**
     * Watches the Output board in a printed cabinet (from {@code a} to {@code b}): its CLR lever
     * (on, as shipped) comes off at tick {@code leverAt}, and the computer must count up.
     */
    static void countsOnceLeverOff(GameTestHelper h, BlockPos a, BlockPos b, long leverAt, String what) {
        LevelGrid grid = LevelGrid.get(h.getLevel());
        List<Integer> shown = new ArrayList<>();
        java.util.Set<BlockPos> burnt = new java.util.HashSet<>();
        BlockPos[] out = {null};
        h.onEachTick(() -> {
            long t = h.getTick();
            if (t == leverAt) {
                flip(h, leverIn(h, a, b));
                out[0] = boardNamed(h, a, b, "Output");
                h.assertTrue(out[0] != null, "an Output board in the " + what);
            }
            for (BlockPos p : BlockPos.betweenClosed(a, b)) {
                if (grid.device(p) instanceof BoardDevice d && d.burnt() && burnt.add(p.immutable())) {
                    h.fail(d.board().design().name() + " burnt in the " + what + ": " + d.burnCause());
                }
            }
            if (out[0] == null) {
                return;
            }
            int o = word(grid, out[0], 4);
            if (o >= 0 && (shown.isEmpty() || shown.get(shown.size() - 1) != o)) {
                shown.add(o);
                RadioGameTests.log(h, what + " shows " + o);
            }
            if (countsUp(shown)) {
                h.succeed();
            }
        });
    }

    /**
     * The shipped schematic (docs/layouts/computer/voltaic4_computer.nbt), printed as Create
     * prints it: every block must be printable, and the copy must count by itself once its CLR
     * lever comes off.
     */
    @GameTest(template = "radio_field", timeoutTicks = 900)
    public static void shippedComputerSchematicCounts(GameTestHelper h) {
        if (RadioGameTests.skip(h, "shippedComputerSchematicCounts")) {
            return;
        }
        BlockPos at = h.absolutePos(new BlockPos(1, 1, 1));
        printShipped(h, "voltaic4_computer.nbt", at);
        countsOnceLeverOff(h, at, at.offset(9, 6, 7), 20, "printed computer");
    }

    /**
     * The shipped radio emitter schematic printed as Create prints it, turned half round as a
     * player turning it would (the wires must turn too), at the game's own board budgets.
     */
    @GameTest(template = "radio_field", timeoutTicks = 1200)
    public static void shippedEmitterSchematicCounts(GameTestHelper h) {
        if (RadioGameTests.skip(h, "shippedEmitterSchematicCounts")) {
            return;
        }
        BlockPos at = h.absolutePos(new BlockPos(40, 1, 8));
        printShipped(h, "voltaic4_emitter.nbt", at, Rotation.CLOCKWISE_180);
        countsOnceLeverOff(h, at.offset(-13, 0, -7), at.offset(0, 6, 0), 20, "turned emitter");
    }

    /** Where the block at (x, 0, z) of a schematic lands when it is turned half round about {@code at}. */
    static BlockPos rotated(BlockPos at, int x, int z) {
        return at.offset(StructureTemplate.transform(new BlockPos(x, 0, z), net.minecraft.world.level.block.Mirror.NONE,
            Rotation.CLOCKWISE_180, BlockPos.ZERO));
    }

    /** Prints docs/layouts/computer/{@code name} at {@code at} as Create's printers do. */
    static void printShipped(GameTestHelper h, String name, BlockPos at) {
        printShipped(h, name, at, Rotation.NONE);
    }

    /**
     * The same, turned by {@code rotation} about {@code at} as the schematic tool turns it
     * (the template placed turned, then each block entity given Create's transform).
     */
    static void printShipped(GameTestHelper h, String name, BlockPos at, Rotation rotation) {
        printShipped(h, name, at, rotation, 0);
    }

    /**
     * The same, one block every {@code ticksPerBlock} ticks (0: all at once) as a schematicannon
     * does: x, then z, then up, with blocks that hang on others (levers) left to the end.
     */
    static void printShipped(GameTestHelper h, String name, BlockPos at, Rotation rotation, int ticksPerBlock) {
        Path file = Path.of(System.getProperty("voltaic.layouts", "docs/layouts/radio")).resolveSibling("computer").resolve(name);
        StructureTemplate t = new StructureTemplate();
        try {
            t.load(h.getLevel().holderLookup(net.minecraft.core.registries.Registries.BLOCK),
                NbtIo.readCompressed(file, net.minecraft.nbt.NbtAccounter.unlimitedHeap()));
        } catch (java.io.IOException e) {
            throw new IllegalStateException("can't read " + file, e);
        }
        print(h, t, at, rotation, ticksPerBlock);
    }

    /** Prints a schematic as Create's printers do (see {@link #printShipped}). */
    static void print(GameTestHelper h, StructureTemplate t, BlockPos at, Rotation rotation, int ticksPerBlock) {
        SchematicLevel schem = new SchematicLevel(at, h.getLevel());
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation);
        t.placeInWorld(schem, at, at, settings, schem.getRandom(), 2);
        var transform = new com.simibubi.create.content.contraptions.StructureTransform(settings.getRotationPivot(),
            net.minecraft.core.Direction.Axis.Y, settings.getRotation(), settings.getMirror());
        for (BlockEntity be : schem.getBlockEntities()) {
            transform.apply(be);
        }
        net.minecraft.world.level.levelgen.structure.BoundingBox box = t.getBoundingBox(settings, at);
        // bottom up, as the printers go, so masts stand on what's below them
        List<BlockPos> order = new ArrayList<>(), hanging = new ArrayList<>();
        for (int y = box.minY(); y <= box.maxY(); y++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int x = box.minX(); x <= box.maxX(); x++) {
                    BlockPos p = new BlockPos(x, y, z);
                    BlockState state = schem.getBlockState(p);
                    if (!state.isAir()) {
                        (state.is(Blocks.LEVER) ? hanging : order).add(p);
                    }
                }
            }
        }
        order.addAll(hanging);
        // the station stands on ground: its earth stake goes into three blocks of clay (about
        // 20 ohms), as on a player's land, not into the test floor's air
        for (BlockPos p : order) {
            if (VoltaicBlocks.EARTH_STAKE.has(schem.getBlockState(p))) {
                for (int d = 1; d <= 3; d++) {
                    h.getLevel().setBlock(p.below(d), Blocks.CLAY.defaultBlockState(), 3);
                }
            }
        }
        int i = 0;
        for (BlockPos p : order) {
            BlockState state = schem.getBlockState(p);
            BlockEntity be = schem.getBlockEntity(p);
            // (water it leaves out, and whoever prints with it brings a bucket)
            h.assertTrue(state.is(Blocks.WATER) || !ItemRequirement.of(state, be).isInvalid(), "the cannon can print " + state.getBlock());
            CompoundTag data = BlockHelper.prepareBlockEntityData(h.getLevel(), state, be);
            Runnable place = () -> {
                BlockHelper.placeSchematicBlock(h.getLevel(), state, p, ItemStack.EMPTY, data);
                if (VoltaicBlocks.CIRCUIT_BOARD.has(state)) {
                    TestCleanup.removeOnFinish(h, p);
                }
            };
            if (ticksPerBlock <= 0) {
                place.run();
            } else {
                h.runAfterDelay(1 + (long) ticksPerBlock * i++, place);
            }
        }
    }

    /**
     * The shipped emitter printed a block a tick, as a schematicannon does (its boards wait
     * unpowered while the rest goes up): nothing may burn, and it must count once its lever is off.
     */
    @GameTest(template = "radio_field", timeoutTicks = 2400)
    public static void shippedEmitterPrintedSlowly(GameTestHelper h) {
        if (RadioGameTests.skip(h, "shippedEmitterPrintedSlowly")) {
            return;
        }
        BlockPos at = h.absolutePos(new BlockPos(0, 1, 0));
        printShipped(h, "voltaic4_emitter.nbt", at, Rotation.NONE, 1);
        countsOnceLeverOff(h, at, at.offset(13, 11, 7), 1000, "slowly printed emitter");
    }

    /**
     * Both shipped radio schematics printed 5 blocks apart, as a player did, and the CLR lever
     * flipped off, on and off again: nothing may burn, the emitter must count, and the
     * receiver's lamps must follow it over the air (the receiver comes tuned). It runs in a
     * batch of its own: the other tests' transmitters, a few dozen blocks off, would jam it.
     */
    @GameTest(template = "radio_field", timeoutTicks = 2400, batch = "shippedPair")
    public static void shippedPairWithLever(GameTestHelper h) {
        if (RadioGameTests.skip(h, "shippedPairWithLever")) {
            return;
        }
        BlockPos at = h.absolutePos(new BlockPos(0, 1, 0)), far = h.absolutePos(new BlockPos(Integer.getInteger("voltaic.far", 18), 1, 0));
        printShipped(h, "voltaic4_emitter.nbt", at);
        printShipped(h, "voltaic4_receiver.nbt", far);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        // what the circuits do, not how fast this machine is: the budgets are lifted (the Data
        // Sender needs ~25 ms a tick on a 4-core runner and garbles words when cut short);
        // -Pvoltaic.slow gives the boards that share of the test runs' 1000 s: 2.5e-5 (with
        // -Pvoltaic.slowGrid=2e-5) is the game's own 25 and 20 ms on a server with nothing to spare
        double slow = Double.parseDouble(System.getProperty("voltaic.slow", "1000"));
        long[] budgets = grid.budgets();
        double slowGrid = Double.parseDouble(System.getProperty("voltaic.slowGrid", String.valueOf(slow)));
        grid.setBudgets(new long[] {(long) (budgets[0] * slow), (long) (budgets[1] * slowGrid)});
        BlockPos end = far.offset(13, 11, 7);
        BlockPos lever = leverIn(h, at, at.offset(13, 11, 7));
        BlockPos[] out = new BlockPos[1], display = new BlockPos[1];
        List<Integer> shown = new ArrayList<>(), received = new ArrayList<>();
        java.util.Set<BlockPos> burnt = new java.util.HashSet<>();
        java.util.Map<String, double[]> pace = new java.util.TreeMap<>();
        h.onEachTick(() -> {
            long t = h.getTick();
            if (out[0] == null) {
                out[0] = boardNamed(h, at, at.offset(13, 2, 7), "Output");
                display[0] = boardNamed(h, far, far.offset(13, 2, 7), "Output");
                if (out[0] == null || display[0] == null) {
                    return;
                }
            }
            // how far each board and network got: the mean speed and the dearest tick since the last line
            for (BlockPos p : BlockPos.betweenClosed(at, end)) {
                if (grid.device(p) instanceof BoardDevice d && grid.boardEntry(d) != null) {
                    var a = grid.boardEntry(d).lastAdvance();
                    double[] m = pace.computeIfAbsent(d.board().design().name() + "@" + p.subtract(at).getX(), k -> new double[3]);
                    m[0]++;
                    m[1] += a == null ? 0.05 : a.covered();
                    m[2] = Math.max(m[2], grid.boardEntry(d).lastNanos() / 1e6);
                }
            }
            int k = 0;
            for (var n : grid.grid().networks()) {
                if (n.lastResult() != null) {
                    double[] m = pace.computeIfAbsent("network " + k + " of " + n.devices().size(), q -> new double[3]);
                    m[0]++;
                    m[1] += n.lastAdvance().covered();
                    m[2] = Math.max(m[2], n.lastSolveNanos() / 1e6);
                }
                k++;
            }
            if (t % 400 == 0) {
                StringBuilder sb = new StringBuilder("speed and dearest tick:");
                pace.forEach((name, m) -> {
                    if (m[1] / m[0] < 0.0499 || m[2] > 5) {
                        sb.append(String.format(java.util.Locale.ROOT, " %s %.0f %% %.1f ms;", name, 2000 * m[1] / m[0], m[2]));
                    }
                });
                pace.clear();
                RadioGameTests.log(h, sb.toString());
            }
            if (t == 100 || t == 400 || t == 430) {
                flip(h, lever);
                RadioGameTests.log(h, "lever pulled");
            }
            for (BlockPos p : BlockPos.betweenClosed(at, end)) {
                if (grid.device(p) instanceof BoardDevice d && d.burnt() && burnt.add(p.immutable())) {
                    RadioGameTests.log(h, "BURNT " + d.board().design().name() + " at " + p.subtract(at).toShortString() + ": " + d.burnCause());
                }
            }
            int o = word(grid, out[0], 4), r = word(grid, display[0], 4);
            if (o >= 0 && (shown.isEmpty() || shown.get(shown.size() - 1) != o)) {
                shown.add(o);
                RadioGameTests.log(h, "emitter shows " + o);
            }
            if (r >= 0 && (received.isEmpty() || received.get(received.size() - 1) != r)) {
                received.add(r);
                RadioGameTests.log(h, "receiver shows " + r);
            }
            if (t == 2300) {
                grid.setBudgets(budgets);
                h.assertTrue(burnt.isEmpty(), "boards burnt: " + burnt.size());
                h.assertTrue(countsUp(shown), "the computer counts: " + shown);
                h.assertTrue(longestCount(received) >= 5, "the receiver follows: " + received);
                h.succeed();
            }
        });
    }
}
