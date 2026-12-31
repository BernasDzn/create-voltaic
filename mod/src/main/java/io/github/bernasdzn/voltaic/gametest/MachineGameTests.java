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
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.gametest.GameTestHolder;

/**
 * The machines that ship with the mod (data/voltaic/structure/machines, drawn by
 * tools/machines), each printed as Create prints a schematic and then worked as a player
 * would, by its script in docs/layouts/machines/NAME.try: keys clicked, levers thrown, and
 * the digits, lamps and doors that must follow. No board may burn.
 *
 * <p>What a script may say: {@link MachineScript}.
 */
@GameTestHolder(Voltaic.MOD_ID)
public final class MachineGameTests {
    private MachineGameTests() {}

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
                        case "wait", "digits", "level", "state", "block", "screen", "copied", "hear", "rings", "ear", "line", "stands", "reads", "operate" -> Integer.parseInt(w[w.length - 1]);
                        case "voice" -> 20 * Integer.parseInt(w[w.length - 1]);
                        default -> 5;
                    };
                }
                String test = "machine_" + name;
                // (the factory is 70 blocks long, and the computer's radio is tried with an outpost some way off: by themselves,
                // for there is one frequency for all of them)
                boolean pair = script.stream().anyMatch(l -> l.startsWith("print "));
                // the other radios hear each other over the whole world too, and what one's microphone picks up would sound in all of them
                boolean onAir = pair || name.contains("radio") || name.equals("outpost") || name.equals("studio") || name.equals("television");
                String ground = name.equals("factory") || name.equals("nuclear") || pair ? ":machine_yard" : ":machine_hall";
                out.add(new TestFunction(onAir ? "machines-" + name : "machines", test, Voltaic.MOD_ID + ground, Rotation.NONE, ticks, 0, true, false, 1, 1,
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
        List<BlockPos> boards = new ArrayList<>();
        print(h, name, at, boards);
        for (String l : script) {
            if (l.startsWith("print ")) { // another machine, so far from the first one's corner
                String[] w = l.split(" ");
                print(h, w[1], at.offset(Integer.parseInt(w[2]), Integer.parseInt(w[3]), Integer.parseInt(w[4])), boards);
            }
        }
        MachineScript run = new MachineScript(h.getLevel(), h.makeMockPlayer(GameType.SURVIVAL), name, at,
            script.stream().filter(l -> !l.startsWith("print ")).toList());
        h.onEachTick(() -> {
            for (BlockPos p : boards) {
                if (LevelGrid.get(h.getLevel()).device(p) instanceof BoardDevice d && d.burnt()) {
                    h.fail(name + ": board at " + p.subtract(at).toShortString() + " burnt: " + d.burnCause());
                }
                // melted copper and failed parts smoke too, and leave the board running without them
                if (h.getLevel().getBlockEntity(p) instanceof CircuitBoardBlockEntity be && be.broken()) {
                    StringBuilder what = new StringBuilder();
                    if (LevelGrid.get(h.getLevel()).device(p) instanceof BoardDevice d) {
                        what.append(' ').append(d.design().name()).append(':');
                        for (int i = 0; i < d.design().parts().size(); i++) {
                            if (be.partFailed(i)) {
                                what.append(' ').append(d.design().parts().get(i).kind());
                            }
                        }
                    }
                    h.fail(name + ": board at " + p.subtract(at).toShortString() + " has melted copper or a failed part" + what);
                }
            }
            if (h.getTick() < 10) {
                return; // wires join and boards start in the first ticks
            }
            if (h.getTick() == 10) {
                String lost = lostWires(h, name, at);
                if (!lost.isEmpty()) {
                    h.fail(name + ": these wires aren't there:" + lost);
                }
            }
            run.tick(h.getTick());
            if (run.failure() != null) {
                h.fail(run.failure());
            } else if (run.done()) {
                h.succeed();
            }
        });
    }

    /** The wires of the schematic that nobody strung, since what they were to hang on fell off, or was too far away. */
    private static String lostWires(GameTestHelper h, String name, BlockPos at) {
        StructureTemplate t = h.getLevel().getStructureManager().get(ResourceLocation.fromNamespaceAndPath(Voltaic.MOD_ID, "machines/" + name)).orElseThrow();
        StringBuilder lost = new StringBuilder();
        for (Tag block : t.save(new CompoundTag()).getList("blocks", Tag.TAG_COMPOUND)) {
            ListTag at3 = ((CompoundTag) block).getList("pos", Tag.TAG_INT);
            BlockPos near = new BlockPos(at3.getInt(0), at3.getInt(1), at3.getInt(2));
            for (Tag tag : ((CompoundTag) block).getCompound("nbt").getList("VoltaicWires", Tag.TAG_COMPOUND)) {
                CompoundTag w = (CompoundTag) tag;
                BlockPos far = near.offset(w.getInt("DX"), w.getInt("DY"), w.getInt("DZ"));
                if (near.compareTo(far) <= 0 && LevelGrid.get(h.getLevel()).findCable(at.offset(near), w.getInt("Term"), at.offset(far), w.getInt("FarTerm")) == null) {
                    lost.append(' ').append(near.toShortString()).append('/').append(w.getInt("Term")).append(" to ").append(far.toShortString()).append('/')
                        .append(w.getInt("FarTerm")).append(';');
                }
            }
        }
        return lost.toString();
    }

    /** Prints a machine with its corner {@code at}, and adds its boards to {@code boards}. */
    private static void print(GameTestHelper h, String name, BlockPos at, List<BlockPos> boards) {
        StructureTemplate t = h.getLevel().getStructureManager().get(ResourceLocation.fromNamespaceAndPath(Voltaic.MOD_ID, "machines/" + name))
            .orElseThrow(() -> new IllegalStateException("no schematic " + name));
        ComputerGameTests.print(h, t, at, Rotation.NONE, 0);
        for (BlockPos p : BlockPos.betweenClosed(at, at.offset(t.getSize()))) {
            if (h.getLevel().getBlockEntity(p) instanceof CircuitBoardBlockEntity) {
                boards.add(p.immutable());
            }
        }
    }
}
