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
        ((CircuitBoardBlockEntity) h.getLevel().getBlockEntity(at)).setCard(CircuitCardItem.make(layout(file)));
        return at;
    }

    static BlockPos source(GameTestHelper h, LevelGrid grid, BlockPos rel, boolean generator,
                                   Consumer<CompoundTag> settings) {
        h.setBlock(rel, (generator ? VoltaicBlocks.CREATIVE_FUNCTION_GENERATOR.getDefaultState()
            : VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState()));
        BlockPos at = h.absolutePos(rel);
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

    /**
     * The shipped schematic (docs/layouts/computer/voltaic4_computer.nbt), printed as
     * Create prints it: every block must be printable, and the copy must count in threes
     * by itself (its CLR lever comes off).
     */
    @GameTest(template = "bench", timeoutTicks = 900)
    public static void shippedComputerSchematicCounts(GameTestHelper h) {
        if (RadioGameTests.skip(h, "shippedComputerSchematicCounts")) {
            return;
        }
        Path file = Path.of(System.getProperty("voltaic.layouts", "docs/layouts/radio")).resolveSibling("computer")
            .resolve("voltaic4_computer.nbt");
        StructureTemplate t = new StructureTemplate();
        try {
            t.load(h.getLevel().holderLookup(net.minecraft.core.registries.Registries.BLOCK),
                NbtIo.readCompressed(file, net.minecraft.nbt.NbtAccounter.unlimitedHeap()));
        } catch (java.io.IOException e) {
            throw new IllegalStateException("can't read " + file, e);
        }
        BlockPos at = h.absolutePos(new BlockPos(0, 1, 1));
        SchematicLevel schem = new SchematicLevel(at, h.getLevel());
        t.placeInWorld(schem, at, at, new StructurePlaceSettings(), schem.getRandom(), 2);
        h.assertTrue(t.getSize().getY() == 1, "the schematic holds just the build, no floor: " + t.getSize());
        BlockPos board = null;
        for (BlockPos p : BlockPos.betweenClosed(at, at.offset(t.getSize()).offset(-1, -1, -1))) {
            BlockState state = schem.getBlockState(p);
            if (state.isAir()) {
                continue;
            }
            h.assertTrue(!state.is(Blocks.GRASS_BLOCK) && !state.is(Blocks.DIRT), "no ground in the schematic");
            BlockEntity be = schem.getBlockEntity(p);
            h.assertTrue(!ItemRequirement.of(state, be).isInvalid(), "the cannon can print " + state.getBlock());
            BlockHelper.placeSchematicBlock(h.getLevel(), state, p.immutable(), ItemStack.EMPTY,
                BlockHelper.prepareBlockEntityData(h.getLevel(), state, be));
        }
        LevelGrid grid = LevelGrid.get(h.getLevel());
        BlockPos out = at.offset(7, 0, 1);  // the output board
        List<Integer> shown = new ArrayList<>();
        h.onEachTick(() -> {
            int o = word(grid, out, 4);
            if (o >= 0 && (shown.isEmpty() || shown.get(shown.size() - 1) != o)) {
                shown.add(o);
                RadioGameTests.log(h, "printed computer shows " + o);
            }
            int n = shown.size();
            if (n >= 3 && shown.get(n - 1) % 3 == 0 && shown.get(n - 1) - shown.get(n - 2) == 3
                && shown.get(n - 2) - shown.get(n - 3) == 3) {
                h.succeed();
            }
        });
    }

    /**
     * The shipped radio emitter schematic printed as Create prints it, at the game's own
     * board budgets: the computer must count (its LEDs change) by itself.
     */
    @GameTest(template = "radio_field", timeoutTicks = 1200)
    public static void shippedEmitterSchematicCounts(GameTestHelper h) {
        if (RadioGameTests.skip(h, "shippedEmitterSchematicCounts")) {
            return;
        }
        // turned half round, as a player turning the schematic would: the wires must turn too
        BlockPos at = h.absolutePos(new BlockPos(40, 1, 8));
        printShipped(h, "voltaic4_emitter.nbt", at, Rotation.CLOCKWISE_180);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        BlockPos out = rotated(at, 7, 2), pc = rotated(at, 1, 2);
        List<Integer> shown = new ArrayList<>();
        h.onEachTick(() -> {
            long t = h.getTick();
            if (t % 20 == 0) {
                StringBuilder sb = new StringBuilder("t=" + t + " pc " + word(grid, pc, 4) + " out " + word(grid, out, 4));
                for (BlockPos b : List.of(pc, rotated(at, 3, 2), rotated(at, 5, 2), out, rotated(at, 9, 2), rotated(at, 12, 3))) {
                    var d = grid.device(b) instanceof BoardDevice bd ? bd : null;
                    var e = d == null ? null : grid.boardEntry(d);
                    sb.append(String.format(java.util.Locale.ROOT, " | %s rt=%.2f%s", d == null ? "none" : d.board().design().name(),
                        e == null ? -1 : e.realtimeFactor(), d != null && d.burnt() ? " BURNT" : ""));
                }
                RadioGameTests.log(h, sb.toString());
            }
            int o = word(grid, out, 4);
            if (o >= 0 && (shown.isEmpty() || shown.get(shown.size() - 1) != o)) {
                shown.add(o);
                RadioGameTests.log(h, "printed emitter shows " + o);
            }
            if (shown.size() >= 3) {
                h.succeed();
            }
        });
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
        int i = 0;
        for (BlockPos p : order) {
            BlockState state = schem.getBlockState(p);
            BlockEntity be = schem.getBlockEntity(p);
            h.assertTrue(!ItemRequirement.of(state, be).isInvalid(), "the cannon can print " + state.getBlock());
            CompoundTag data = BlockHelper.prepareBlockEntityData(h.getLevel(), state, be);
            Runnable place = () -> BlockHelper.placeSchematicBlock(h.getLevel(), state, p, ItemStack.EMPTY, data);
            if (ticksPerBlock <= 0) {
                place.run();
            } else {
                h.runAfterDelay(1 + (long) ticksPerBlock * i++, place);
            }
        }
    }

    /**
     * The shipped emitter printed a block at a time, as Bernas's schematicannon did, the lever
     * left off: the CLR line must sit low and the computer must count.
     */
    @GameTest(template = "radio_field", timeoutTicks = 1600)
    public static void shippedEmitterPrintedSlowly(GameTestHelper h) {
        if (RadioGameTests.skip(h, "shippedEmitterPrintedSlowly")) {
            return;
        }
        BlockPos at = h.absolutePos(new BlockPos(0, 1, 0));
        printShipped(h, "voltaic4_emitter.nbt", at, Rotation.NONE, 3);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        BlockPos out = at.offset(7, 0, 2), pc = at.offset(1, 0, 2), clr = at.offset(5, 0, 5);
        List<Integer> shown = new ArrayList<>();
        java.util.Set<BlockPos> burnt = new java.util.HashSet<>();
        h.onEachTick(() -> {
            long t = h.getTick();
            for (BlockPos b : BlockPos.betweenClosed(at, at.offset(15, 0, 7))) {
                if (grid.device(b) instanceof BoardDevice d && d.burnt() && burnt.add(b.immutable())) {
                    RadioGameTests.log(h, "BURNT " + d.board().design().name() + " at " + b.subtract(at).toShortString()
                        + ": " + d.burnCause() + " | " + pins(grid, b.immutable()));
                }
            }
            if (t % 40 == 0 && h.getLevel().getBlockEntity(clr) instanceof CreativeSourceBlockEntity src) {
                RadioGameTests.log(h, "t=" + t + " pc " + word(grid, pc, 4) + " out " + word(grid, out, 4)
                    + " CLR source live=" + src.isLive() + " powered=" + src.isPowered() + " V=" + src.voltage()
                    + " | PC " + pins(grid, pc));
            }
            int o = word(grid, out, 4);
            if (o >= 0 && (shown.isEmpty() || shown.get(shown.size() - 1) != o)) {
                shown.add(o);
                RadioGameTests.log(h, "slowly printed emitter shows " + o);
            }
            if (shown.size() >= 3) {
                h.succeed();
            }
        });
    }

    /**
     * Both shipped radio schematics printed 5 blocks apart, as a player did, and the CLR
     * lever flipped on and off a few times: nothing may burn, and the computer must count.
     */
    @GameTest(template = "radio_field", timeoutTicks = 1600)
    public static void shippedPairWithLever(GameTestHelper h) {
        if (RadioGameTests.skip(h, "shippedPairWithLever")) {
            return;
        }
        BlockPos at = h.absolutePos(new BlockPos(0, 1, 0)), far = h.absolutePos(new BlockPos(21, 1, 0));
        printShipped(h, "voltaic4_emitter.nbt", at);
        printShipped(h, "voltaic4_receiver.nbt", far);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        // -Dvoltaic.slow=0.3 gives the boards that share of their usual time, as a slower machine would
        double slow = Double.parseDouble(System.getProperty("voltaic.slow", "1"));
        long[] budgets = grid.budgets();
        if (slow != 1) {
            grid.setBudgets(new long[] {(long) (budgets[0] * slow), (long) (budgets[1] * slow)});
        }
        BlockPos lever = new BlockPos(5, 1, 6);
        BlockPos out = at.offset(7, 0, 2), pc = at.offset(1, 0, 2);
        List<BlockPos> boards = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(at, at.offset(40, 0, 8))) {
            if (h.getLevel().getBlockState(p).is(VoltaicBlocks.CIRCUIT_BOARD.get())) {
                boards.add(p.immutable());
            }
        }
        List<Integer> shown = new ArrayList<>();
        java.util.Set<BlockPos> burnt = new java.util.HashSet<>();
        h.onEachTick(() -> {
            long t = h.getTick();
            if (t == 200 || t == 260 || t == 500 || t == 520) {
                h.pullLever(lever);
                RadioGameTests.log(h, "lever pulled");
            }
            for (BlockPos b : boards) {
                if (grid.device(b) instanceof BoardDevice d && d.burnt() && burnt.add(b)) {
                    RadioGameTests.log(h, "BURNT " + d.board().design().name() + " at " + b.subtract(at).toShortString() + ": " + d.burnCause());
                }
            }
            if (t % 20 == 0) {
                StringBuilder sb = new StringBuilder("pc " + word(grid, pc, 4) + " out " + word(grid, out, 4));
                for (BlockPos b : boards) {
                    var d = grid.device(b) instanceof BoardDevice bd ? bd : null;
                    var e = d == null ? null : grid.boardEntry(d);
                    sb.append(String.format(java.util.Locale.ROOT, " | %s %.2f", d == null ? "none" : d.board().design().name(),
                        e == null ? -1 : e.realtimeFactor()));
                }
                RadioGameTests.log(h, sb.toString());
            }
            int o = word(grid, out, 4);
            if (o >= 0 && (shown.isEmpty() || shown.get(shown.size() - 1) != o)) {
                shown.add(o);
                RadioGameTests.log(h, "emitter shows " + o);
            }
            if (t == 1500) {
                grid.setBudgets(budgets);
                h.assertTrue(burnt.isEmpty(), "boards burnt: " + burnt.size());
                h.assertTrue(shown.size() >= 4, "the computer counts: " + shown);
                h.succeed();
            }
        });
    }
}
