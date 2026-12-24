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

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.content.board.PanelLayout;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.util.Placement;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;

/**
 * The machines that ship with the mod (data/voltaic/structure/machines, drawn by
 * tools/machines), each printed as Create prints a schematic and then worked as a player
 * would, by its script in docs/layouts/machines/NAME.try: keys clicked, levers thrown, and
 * the digits, lamps and doors that must follow. No board may burn.
 *
 * <p>Lines of a script, positions from the schematic's corner:
 * <pre>
 *   wait TICKS
 *   use X Y Z                                   right-click a block
 *   key X Y Z LABEL                             click the key with that label on a covered board
 *   set X Y Z PART POSITION                     a knob or switch of a board, by part index, 0 to 1
 *   drop X Y Z ITEM                             an item falls into this place
 *   digits N  X Y Z ...  TEXT  WITHIN           the seven-segment digits of N boards, left to right (_ dark, ? any)
 *   level X Y Z TERMINAL LOW HIGH WITHIN        volts from a board's ground
 *   carrier X Y Z                               prints the radio a board's tuned circuit holds, for finding a knob's place
 *   state X Y Z PROPERTY VALUE WITHIN           a block state property
 *   block X Y Z BLOCK WITHIN                    what block stands there
 * </pre>
 */
@GameTestHolder(Voltaic.MOD_ID)
public final class MachineGameTests {
    private MachineGameTests() {}

    /** Seven-segment patterns by the character they show, segments a to g as bits 0 to 6. */
    private static final String[] GLYPHS = {"0abcdef", "1bc", "2abdeg", "3abcdg", "4bcfg", "5acdfg", "6acdefg", "6cdefg", "7abc",
        "8abcdefg", "9abcdfg", "9abcfg", "_", "-g"};

    @GameTestGenerator
    public static Collection<TestFunction> shippedMachinesWork() {
        List<TestFunction> out = new ArrayList<>();
        Path dir = Path.of(System.getProperty("voltaic.layouts", "docs/layouts/radio")).resolveSibling("machines");
        if (!Files.isDirectory(dir)) {
            return out;
        }
        try (Stream<Path> files = Files.list(dir)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".try")).sorted().toList()) {
                String name = f.getFileName().toString().replace(".try", "");
                List<String> script = Files.readAllLines(f).stream().map(String::strip).filter(l -> !l.isEmpty() && l.charAt(0) != '#').toList();
                int ticks = 200;
                for (String l : script) {
                    String[] w = l.split(" ");
                    ticks += switch (w[0]) {
                        case "wait", "digits", "level", "state", "block" -> Integer.parseInt(w[w.length - 1]);
                        default -> 5;
                    };
                }
                String test = "machine_" + name;
                out.add(new TestFunction("machines", test, Voltaic.MOD_ID + ":machine_hall", Rotation.NONE, ticks, 0, true, false, 1, 1,
                    true, h -> run(h, test, name, script)));
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    private static void run(GameTestHelper h, String test, String name, List<String> script) {
        if (RadioGameTests.skip(h, test)) {
            return;
        }
        BlockPos at = h.absolutePos(new BlockPos(3, 2, 3)); // on the hall's floor
        StructureTemplate t = h.getLevel().getStructureManager().get(ResourceLocation.fromNamespaceAndPath(Voltaic.MOD_ID, "machines/" + name))
            .orElseThrow(() -> new IllegalStateException("no schematic " + name));
        ComputerGameTests.print(h, t, at, Rotation.NONE, 0);
        List<BlockPos> boards = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(at, at.offset(t.getSize()))) {
            if (h.getLevel().getBlockEntity(p) instanceof CircuitBoardBlockEntity) {
                boards.add(p.immutable());
            }
        }
        new Hand(h, name, at, script, boards).start();
    }

    /** Works through a script, a line at a time. */
    private static final class Hand {
        private final GameTestHelper h;
        private final String name;
        private final BlockPos at;
        private final List<String> script;
        private final List<BlockPos> boards;
        private final Player player;
        private int line;
        private long since;

        Hand(GameTestHelper h, String name, BlockPos at, List<String> script, List<BlockPos> boards) {
            this.h = h;
            this.name = name;
            this.at = at;
            this.script = script;
            this.boards = boards;
            this.player = h.makeMockPlayer(GameType.SURVIVAL);
        }

        void start() {
            h.onEachTick(() -> {
                for (BlockPos p : boards) {
                    if (LevelGrid.get(h.getLevel()).device(p) instanceof BoardDevice d && d.burnt()) {
                        h.fail(name + ": board at " + p.subtract(at).toShortString() + " burnt: " + d.burnCause());
                    }
                }
                if (h.getTick() < 10) {
                    return; // wires join and boards start in the first ticks
                }
                while (line < script.size() && step(script.get(line))) {
                    line++;
                    since = h.getTick();
                }
                if (line >= script.size()) {
                    h.succeed();
                }
            });
        }

        /** Does or checks a line; false to try it again next tick. */
        private boolean step(String l) {
            String[] w = l.split(" ");
            long waited = h.getTick() - since;
            switch (w[0]) {
                case "wait" -> {
                    return waited >= Integer.parseInt(w[1]);
                }
                case "use" -> {
                    BlockPos p = pos(w, 1);
                    click(p, Vec3.atCenterOf(p));
                    return true;
                }
                case "key" -> {
                    BlockPos p = pos(w, 1);
                    BlockState state = h.getLevel().getBlockState(p);
                    for (PanelLayout.Item i : PanelLayout.of(board(p).design()).items()) {
                        if (i.kind() == BoardDesign.Kind.BUTTON && i.label().equals(w[4])) {
                            click(p, Vec3.atLowerCornerOf(p).add(Placement.SURFACE_FLAT.pixel(state, i.x(), PanelLayout.TOP, i.z())));
                            return true;
                        }
                    }
                    throw new IllegalStateException(l + ": no such key");
                }
                case "set" -> {
                    if (!(LevelGrid.get(h.getLevel()).device(pos(w, 1)) instanceof BoardDevice d)) {
                        throw new IllegalStateException(l + ": no board");
                    }
                    d.setControl(Integer.parseInt(w[4]), Double.parseDouble(w[5]));
                    return true;
                }
                case "put" -> {
                    Container c = (Container) h.getLevel().getBlockEntity(pos(w, 1));
                    c.setItem(0, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(w[4])), Integer.parseInt(w[5])));
                    return true;
                }
                case "drop" -> {
                    Vec3 v = Vec3.atBottomCenterOf(pos(w, 1)).add(0, 0.6, 0);
                    ItemEntity e = new ItemEntity(h.getLevel(), v.x, v.y, v.z,
                        new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(w[4]))), 0, 0, 0);
                    h.getLevel().addFreshEntity(e);
                    return true;
                }
                case "digits" -> {
                    int n = Integer.parseInt(w[1]);
                    StringBuilder shown = new StringBuilder();
                    for (int i = 0; i < n; i++) {
                        shown.append(digits(pos(w, 2 + 3 * i)));
                    }
                    return check(l, waited, shown.toString().matches(w[2 + 3 * n].replace('?', '.')), "shows " + shown);
                }
                case "level" -> {
                    BlockPos p = pos(w, 1);
                    double v = volts(p, Integer.parseInt(w[4]));
                    return check(l, waited, v >= Double.parseDouble(w[5]) && v <= Double.parseDouble(w[6]),
                        String.format(Locale.ROOT, "stands at %.2f V", v));
                }
                case "carrier" -> {
                    CircuitBoardBlockEntity be = (CircuitBoardBlockEntity) h.getLevel().getBlockEntity(pos(w, 1));
                    System.out.printf(Locale.ROOT, "[machine-test %s t=%d] %s: %.3g V at %.0f Hz%n", name, h.getTick(), l,
                        be.device().board().largestCarrier(), be.device().board().carrierBand().frequency());
                    return true;
                }
                case "state" -> {
                    BlockState s = h.getLevel().getBlockState(pos(w, 1));
                    String v = s.getProperties().stream().filter(p -> p.getName().equals(w[4])).findFirst()
                        .map(p -> s.getValue(p).toString().toLowerCase(Locale.ROOT)).orElse("no such property");
                    return check(l, waited, v.equals(w[5]), "is " + v + " (" + s + ")");
                }
                case "block" -> {
                    BlockState s = h.getLevel().getBlockState(pos(w, 1));
                    return check(l, waited, BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString().equals(w[4]), "holds " + s);
                }
                default -> throw new IllegalStateException("unknown line " + l);
            }
        }

        private boolean check(String l, long waited, boolean holds, String now) {
            if (holds) {
                System.out.println("[machine-test " + name + " t=" + h.getTick() + "] after " + waited + ": " + l);
            } else if (waited >= Integer.parseInt(l.substring(l.lastIndexOf(' ') + 1))) {
                h.fail(name + ", line " + (line + 1) + " (" + l + "): " + now);
            }
            return holds;
        }

        private void click(BlockPos p, Vec3 hit) {
            BlockState state = h.getLevel().getBlockState(p);
            state.useWithoutItem(h.getLevel(), player, new BlockHitResult(hit, Direction.NORTH, p, false));
        }

        private BlockPos pos(String[] w, int i) {
            return at.offset(Integer.parseInt(w[i]), Integer.parseInt(w[i + 1]), Integer.parseInt(w[i + 2]));
        }

        private CircuitBoardBlockEntity board(BlockPos p) {
            if (h.getLevel().getBlockEntity(p) instanceof CircuitBoardBlockEntity be && be.design() != null) {
                return be;
            }
            throw new IllegalStateException("no board at " + p.subtract(at).toShortString());
        }

        private double volts(BlockPos p, int terminal) {
            if (!(LevelGrid.get(h.getLevel()).device(p) instanceof BoardDevice d)) {
                return Double.NaN;
            }
            List<BoardDesign.Pin> pins = board(p).design().pins();
            for (int g = 0; g < pins.size(); g++) {
                if (pins.get(g).kind() == BoardDesign.PinKind.GND) {
                    return d.pinVoltage(terminal) - d.pinVoltage(g);
                }
            }
            return d.pinVoltage(terminal);
        }

        /** What the seven-segment digits of the board at {@code p} show, in the order they were drawn. */
        private String digits(BlockPos p) {
            BoardDesign d = board(p).design();
            if (!(LevelGrid.get(h.getLevel()).device(p) instanceof BoardDevice device)) {
                return "?";
            }
            float[] shown = device.indicators();
            List<BoardDesign.Part> parts = d.parts();
            StringBuilder out = new StringBuilder();
            parts.stream().filter(q -> q.kind() == BoardDesign.Kind.SEVEN_SEGMENT)
                .sorted(java.util.Comparator.comparingInt(BoardDesign.Part::x)).forEach(q -> {
                    int i = parts.indexOf(q) * 2;
                    int packed = i < shown.length ? (int) shown[i] : 0;
                    StringBuilder lit = new StringBuilder();
                    for (int s = 0; s < 7; s++) {
                        if ((packed >> 3 * s & 7) > 1) {
                            lit.append((char) ('a' + s));
                        }
                    }
                    String c = "?";
                    for (String g : GLYPHS) {
                        if (g.substring(1).contentEquals(lit)) {
                            c = g.substring(0, 1);
                        }
                    }
                    out.append(c);
                });
            return out.toString();
        }
    }
}
