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
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlock;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.content.board.CircuitCardItem;
import io.github.bernasdzn.voltaic.content.bus.LedScreenBlock;
import io.github.bernasdzn.voltaic.grid.Buses;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.board.Keyboard;
import io.github.bernasdzn.voltaic.solver.board.LedScreen;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.util.Placement;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Boards that plug into a bus: the six of the Voltaic-65 (docs/layouts/machines/voltaic65_*.pcb) round three
 * backplanes, a duct to a screen of four blocks, and a keyboard on that duct.
 */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BusGameTests {
    private static final String[] CARDS = {"clock", "processor", "memory", "program", "outputs", "inputs"};

    private BusGameTests() {}

    static BoardDesign layout(String name) {
        Path dir = Path.of(System.getProperty("voltaic.layouts", "docs/layouts/radio")).resolveSibling("machines");
        try {
            return BoardDesign.decode(Files.readString(dir.resolve("voltaic65_" + name + ".pcb")).trim());
        } catch (IOException e) {
            throw new IllegalStateException("can't read layout " + name + " in " + dir, e);
        }
    }

    /** A computer round backplanes, its supply switched on. */
    private static final class Computer {
        final GameTestHelper h;
        final LevelGrid grid;
        final List<BlockPos> boards = new ArrayList<>();
        final BlockPos duct, screen, keys, supply;

        Computer(GameTestHelper h) {
            this.h = h;
            grid = LevelGrid.get(h.getLevel());
            for (int i = 0; i < CARDS.length; i++) {
                BlockPos carrier = new BlockPos(5 + i / 2, 4, 9);
                Direction side = i % 2 == 0 ? Direction.NORTH : Direction.SOUTH;
                put(carrier, VoltaicBlocks.BACKPLANE.getDefaultState());
                boards.add(put(carrier.relative(side), VoltaicBlocks.CIRCUIT_BOARD.getDefaultState()
                    .setValue(CircuitBoardBlock.FACE, AttachFace.WALL).setValue(CircuitBoardBlock.FACING, side)));
                setCard(i, CARDS[i]);
            }
            put(new BlockPos(8, 4, 9), VoltaicBlocks.BUS_DUCT.getDefaultState());
            duct = put(new BlockPos(9, 4, 9), VoltaicBlocks.BUS_DUCT.getDefaultState());
            for (int i = 0; i < 4; i++) {
                put(new BlockPos(10 + i % 2, 4 + i / 2, 9), VoltaicBlocks.LED_SCREEN.getDefaultState()
                    .setValue(LedScreenBlock.FACING, Direction.NORTH));
            }
            screen = h.absolutePos(new BlockPos(10, 4, 9));
            keys = put(new BlockPos(9, 5, 9), VoltaicBlocks.KEYBOARD.getDefaultState().setValue(Placement.HORIZONTAL_FACING, Direction.NORTH));
            supply = ComputerGameTests.source(h, grid, new BlockPos(5, 2, 9), false, s -> s.putDouble("voltage", 5));
            wire(BoardDesign.PinKind.VCC, 0);
            wire(BoardDesign.PinKind.GND, 1);
        }

        /** Another layout on board {@code i}. */
        void setCard(int i, String name) {
            BlockPos at = boards.get(i);
            ((CircuitBoardBlockEntity) h.getLevel().getBlockEntity(at)).setCard(CircuitCardItem.make(layout(name)));
            grid.ensureDevice(at, h.getLevel().getBlockState(at));
        }

        private void wire(BoardDesign.PinKind kind, int pole) {
            BlockPos clock = boards.get(0);
            grid.connect(supply, pole, clock, ComputerGameTests.pin(layout(CARDS[0]), kind, 1), Wire.Gauge.HEAVY, 3);
        }

        private BlockPos put(BlockPos rel, BlockState state) {
            BlockPos at = h.absolutePos(rel);
            TestCleanup.removeOnFinish(h, at);
            h.getLevel().setBlock(at, Block.updateFromNeighbourShapes(state, h.getLevel(), at), Block.UPDATE_ALL);
            return at;
        }

        LedScreen screen() {
            Buses.Bus bus = grid.buses().at(duct);
            return bus == null || bus.screen() == null ? null : (LedScreen) grid.buses().fitting(bus.screen());
        }

        String shows() {
            LedScreen s = screen();
            return s == null ? "" : s.text();
        }

        Keyboard keyboard() {
            return (Keyboard) grid.buses().fitting(keys);
        }

        /** Why the boards aren't one bus yet, or null. */
        String apart() {
            for (int i = 0; i < boards.size(); i++) {
                if (grid.buses().place(boards.get(i)) != Buses.Place.PLUGGED) {
                    return CARDS[i] + " is " + grid.buses().place(boards.get(i));
                }
                if (grid.device(boards.get(i)) instanceof BoardDevice d && d.burnt()) {
                    return CARDS[i] + " burnt: " + d.burnCause();
                }
            }
            return screen() == null ? "no screen" : keyboard() == null ? "no keyboard" : null;
        }
    }

    /**
     * It starts, runs what is typed, stays the same computer when a backplane is added to its bus, is saved as it stands,
     * and is another when the duct to its screen was cut or one of its boards was changed.
     */
    @GameTest(template = "machine_hall", timeoutTicks = 1200, batch = "bus")
    public static void computerStartsOnABus(GameTestHelper h) {
        if (RadioGameTests.skip(h, "computerStartsOnABus")) {
            return;
        }
        Computer c = new Computer(h);
        BlockPos cut = h.absolutePos(new BlockPos(8, 4, 9));
        Buses.Bus[] first = {null};
        List<Step> steps = new ArrayList<>(List.of(
            new Step("it says READY", () -> c.shows().contains("READY"), () -> c.keyboard().feed("PRINT 6*7\r")),
            new Step("it answers", () -> c.shows().contains("42"), () -> {
                first[0] = c.grid.buses().at(c.duct);
                LevelGrid back = LevelGrid.reloaded(c.grid, h.getLevel().registryAccess());
                Buses.Bus saved = back.buses().at(c.duct);
                h.assertTrue(saved != null && saved.boards() == CARDS.length, "the bus is saved with the world");
                h.assertTrue(saved.circuit().standing() != null, "and what the computer was at");
                c.put(new BlockPos(4, 4, 9), VoltaicBlocks.BACKPLANE.getDefaultState());
                c.keyboard().feed("PRINT 7*7\r");
            }),
            new Step("it goes on with a backplane more", () -> c.shows().contains("42") && c.shows().contains("49"), () -> {
                h.assertTrue(c.grid.buses().at(c.duct) == first[0], "it is still the same computer");
                h.assertTrue(c.grid.buses().at(h.absolutePos(new BlockPos(4, 4, 9))) == first[0], "the backplane is part of it");
                h.getLevel().removeBlock(cut, false);
            }),
            new Step("the screen is by itself", () -> c.screen() == null, () -> {
                Buses.Bus rest = c.grid.buses().at(c.boards.get(0));
                h.assertTrue(rest != null && rest.boards() == CARDS.length, "the boards still are one bus");
                c.put(new BlockPos(8, 4, 9), VoltaicBlocks.BUS_DUCT.getDefaultState());
            }),
            new Step("it says READY again", () -> c.apart() == null && c.shows().contains("READY") && !c.shows().contains("42"), () -> {
                first[0] = c.grid.buses().at(c.duct);
                c.setCard(4, "inputs");
            }),
            new Step("another board makes another bus", () -> c.apart() == null && c.grid.buses().at(c.duct) != first[0], h::succeed)));
        long[] since = {0};
        h.onEachTick(() -> {
            if (steps.isEmpty()) {
                return;
            }
            Step now = steps.get(0);
            if (now.done.getAsBoolean()) {
                RadioGameTests.log(h, now.what + " after " + (h.getTick() - since[0]) + " ticks");
                since[0] = h.getTick();
                steps.remove(0);
                now.then.run();
            } else if (h.getTick() - since[0] > 300) {
                h.fail("not so: " + now.what + "; " + c.apart() + " |" + c.shows().stripTrailing().replaceAll(" *\n", "\n").replace("\n", "/"));
            }
        });
    }

    /** What is waited for, and what is done once it is so. */
    private record Step(String what, java.util.function.BooleanSupplier done, Runnable then) {}
}
