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

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.packager.PackagerBlock;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBehaviour;
import com.simibubi.create.content.logistics.packagerLink.PackagerLinkBlock;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlock;
import com.simibubi.create.content.redstone.link.RedstoneLinkBlock;
import com.simibubi.create.content.redstone.link.RedstoneLinkBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.solver.board.DrumPort;
import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.content.bus.MagneticDrumBlockEntity;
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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
            this(h, 5);
        }

        /** {@code volts}: 5, or more for its regulator card to make 5 of. */
        Computer(GameTestHelper h, double volts) {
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
            supply = ComputerGameTests.source(h, grid, new BlockPos(5, 2, 9), false, s -> s.putDouble("voltage", volts));
            if (volts == 5) {
                wire(boards.get(0), CARDS[0], "VCC", 0);
                wire(boards.get(0), CARDS[0], "GND", 1);
            } else {
                BlockPos card = put(new BlockPos(8, 4, 8), VoltaicBlocks.CIRCUIT_BOARD.getDefaultState()
                    .setValue(CircuitBoardBlock.FACE, AttachFace.WALL).setValue(CircuitBoardBlock.FACING, Direction.NORTH));
                put(new BlockPos(8, 4, 9), VoltaicBlocks.BACKPLANE.getDefaultState());
                setCard(card, "regulators");
                wire(card, "regulators", "RAW", 0);
                wire(card, "regulators", "GND", 1);
            }
        }

        /** Another layout on board {@code i}. */
        void setCard(int i, String name) {
            setCard(boards.get(i), name);
        }

        private void setCard(BlockPos at, String name) {
            ((CircuitBoardBlockEntity) h.getLevel().getBlockEntity(at)).setCard(CircuitCardItem.make(layout(name)));
            grid.ensureDevice(at, h.getLevel().getBlockState(at));
        }

        private void wire(BlockPos board, String name, String pin, int pole) {
            BoardDesign d = layout(name);
            int i = 0;
            while (!d.pins().get(i).name().equals(pin)) {
                i++;
            }
            grid.connect(supply, pole, board, i, Wire.Gauge.HEAVY, 3);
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
        play(c, steps);
    }

    /** Waits for one step after another. */
    private static void play(Computer c, List<Step> steps) {
        GameTestHelper h = c.h;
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

    /**
     * The three ports: a Display Link writes a voltage on one, one is in the net of Redstone Links both ways, and one counts a barrel
     * and has a packager send from it.
     */
    @GameTest(template = "machine_hall", timeoutTicks = 1200, batch = "ports")
    public static void portsReachCreate(GameTestHelper h) {
        if (RadioGameTests.skip(h, "portsReachCreate")) {
            return;
        }
        Computer c = new Computer(h);
        List<BlockPos> ports = new ArrayList<>();
        for (var block : List.of(VoltaicBlocks.METER_PORT, VoltaicBlocks.LINK_PORT, VoltaicBlocks.STOCK_PORT)) {
            ports.add(c.put(new BlockPos(5 + ports.size(), 5, 9), block.getDefaultState().setValue(Placement.HORIZONTAL_FACING, Direction.NORTH)));
        }
        BlockPos second = c.put(new BlockPos(8, 5, 9), VoltaicBlocks.METER_PORT.getDefaultState().setValue(Placement.HORIZONTAL_FACING, Direction.NORTH));
        // the supply's volts on line 1
        BlockPos link = c.put(new BlockPos(4, 2, 9), AllBlocks.DISPLAY_LINK.getDefaultState().setValue(DisplayLinkBlock.FACING, Direction.WEST));
        CompoundTag tag = h.getLevel().getBlockEntity(link).saveWithoutMetadata(h.getLevel().registryAccess());
        tag.put("TargetOffset", NbtUtils.writeBlockPos(ports.get(0).subtract(link)));
        CompoundTag source = new CompoundTag();
        source.putString("Id", "voltaic:voltage");
        tag.put("Source", source);
        h.getLevel().getBlockEntity(link).loadWithComponents(tag, h.getLevel().registryAccess());
        // a link that sends and one that hears
        ItemStack family = new ItemStack(Items.IRON_NUGGET);
        BlockEntityBehaviour.get(h.getLevel(), ports.get(1), FilteringBehaviour.TYPE).setFilter(family);
        c.put(new BlockPos(2, 1, 2), Blocks.REDSTONE_BLOCK.defaultBlockState());
        BlockPos sends = radio(c, new BlockPos(2, 2, 2), false, family, Items.ORANGE_DYE);
        BlockPos hears = radio(c, new BlockPos(4, 2, 2), true, family, Items.MAGENTA_DYE);
        // forty ingots, a packager and its link
        BlockPos barrel = c.put(new BlockPos(2, 2, 5), Blocks.BARREL.defaultBlockState());
        ((Container) h.getLevel().getBlockEntity(barrel)).setItem(3, new ItemStack(Items.IRON_INGOT, 40));
        BlockPos packager = c.put(new BlockPos(3, 2, 5), AllBlocks.PACKAGER.getDefaultState().setValue(PackagerBlock.FACING, Direction.EAST));
        BlockPos stock = c.put(new BlockPos(3, 3, 5), AllBlocks.STOCK_LINK.getDefaultState().setValue(PackagerLinkBlock.FACE, AttachFace.FLOOR));
        LogisticallyLinkedBehaviour counter = BlockEntityBehaviour.get(h.getLevel(), ports.get(2), LogisticallyLinkedBehaviour.TYPE);
        counter.freqId = BlockEntityBehaviour.get(h.getLevel(), stock, LogisticallyLinkedBehaviour.TYPE).freqId;
        PackagerBlockEntity packs = (PackagerBlockEntity) h.getLevel().getBlockEntity(packager);
        play(c, new ArrayList<>(List.of(
            new Step("it says READY", () -> c.shows().contains("READY"), () -> {
                h.assertTrue(c.grid.buses().fitting(ports.get(0)) == null ^ c.grid.buses().fitting(second) == null, "one Meter Port to a bus");
                c.keyboard().feed("wait 20:print meter(1);\" \";meter$(1)\r");
            }),
            new Step("it reads the supply's volts", () -> c.shows().contains("5 5"), () -> c.keyboard().feed("link 3,9:print 100+link(2)\r")),
            new Step("it hears a link", () -> c.shows().contains("115"), () -> {}),
            new Step("and is heard by one", () -> ((RedstoneLinkBlockEntity) h.getLevel().getBlockEntity(hears)).getReceivedSignal() == 9, () -> {
                h.getLevel().setBlock(sends.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                c.keyboard().feed("link 3,0:wait 8:print 2*150+link(2)\r");
            }),
            new Step("the link goes quiet", () -> c.shows().contains("300"), () -> {
                h.assertTrue(((RedstoneLinkBlockEntity) h.getLevel().getBlockEntity(hears)).getReceivedSignal() == 0, "and so does the port");
                c.keyboard().feed("print stock(\"iron ingot\");stock(\"dirt\");stock$(1)\r");
            }),
            new Step("it counts the barrel", () -> c.shows().contains("400IRON INGOT"), () ->
                c.keyboard().feed("order 12,\"iron ingot\",\"press\":print sent;\" of \";sent+stock(\"minecraft:iron ingot\")\r")),
            new Step("it has some sent", () -> c.shows().contains("12 OF 40"), () -> {}),
            new Step("in a package", () -> !packs.heldBox.isEmpty(), () -> {
                h.assertTrue(PackageItem.getAddress(packs.heldBox).equals("PRESS"), "to where it was sent: " + PackageItem.getAddress(packs.heldBox));
                h.assertTrue(PackageItem.getContents(packs.heldBox).getStackInSlot(0).getCount() == 12, "with all that was asked for");
                h.succeed();
            }))));
    }

    /** Its five volts made by the bus's own regulator card out of a rough ten, with the whole screen white and with it dark. */
    @GameTest(template = "machine_hall", timeoutTicks = 1200, batch = "ports")
    public static void computerRunsFromRoughVolts(GameTestHelper h) {
        if (RadioGameTests.skip(h, "computerRunsFromRoughVolts")) {
            return;
        }
        Computer c = new Computer(h, 10);
        long[] since = {0};
        java.util.function.DoubleSupplier volts = () -> c.grid.buses().at(c.duct).circuit().wireVoltage("+5V");
        play(c, new ArrayList<>(List.of(
            new Step("it says READY", () -> c.shows().contains("READY"), () -> c.keyboard().feed("color 15,15:cls:wait 60:color 15,0:cls:print 6*7\r")),
            new Step("the screen is white", () -> c.shows().isBlank(), () -> since[0] = h.getTick()),
            new Step("for a second", () -> h.getTick() == since[0] + 20, () -> {
                RadioGameTests.log(h, "volts with a white screen " + volts.getAsDouble());
                h.assertTrue(volts.getAsDouble() > 4.7, "five volts for a white screen, not " + volts.getAsDouble());
            }),
            new Step("it still runs", () -> c.shows().contains("42"), () -> {
                RadioGameTests.log(h, "volts with a dark one " + volts.getAsDouble());
                h.assertTrue(volts.getAsDouble() < 5.2, "not more than five either, " + volts.getAsDouble());
                h.succeed();
            }))));
    }

    /** One of Create's Redstone Links on the floor. */
    private static BlockPos radio(Computer c, BlockPos at, boolean hears, ItemStack family, Item colour) {
        BlockPos p = c.put(at, AllBlocks.REDSTONE_LINK.getDefaultState().setValue(RedstoneLinkBlock.FACING, Direction.UP).setValue(RedstoneLinkBlock.RECEIVER, hears));
        var registries = c.h.getLevel().registryAccess();
        CompoundTag tag = c.h.getLevel().getBlockEntity(p).saveWithoutMetadata(registries);
        tag.putBoolean("Transmitter", !hears);
        tag.put("FrequencyFirst", family.saveOptional(registries));
        tag.put("FrequencyLast", new ItemStack(colour).saveOptional(registries));
        c.h.getLevel().getBlockEntity(p).loadWithComponents(tag, registries);
        c.h.getLevel().neighborChanged(p, Blocks.REDSTONE_BLOCK, p.below());
        return p;
    }

    /** What is waited for, and what is done once it is so. */
    private record Step(String what, java.util.function.BooleanSupplier done, Runnable then) {}

    /** What is on a drum goes with it when it is picked up, and is there where it is put down again. */
    @GameTest(template = "bench", timeoutTicks = 100)
    public static void aDrumKeepsWhatIsOnIt(GameTestHelper h) {
        if (RadioGameTests.skip(h, "aDrumKeepsWhatIsOnIt")) {
            return;
        }
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1)), other = h.absolutePos(new BlockPos(3, 2, 1));
        BlockState state = VoltaicBlocks.MAGNETIC_DRUM.getDefaultState();
        h.getLevel().setBlock(at, state, Block.UPDATE_ALL);
        MagneticDrumBlockEntity drum = (MagneticDrumBlockEntity) h.getLevel().getBlockEntity(at);
        List<ItemStack> blank = Block.getDrops(state, h.getLevel(), at, drum);
        h.assertTrue(blank.size() == 1 && !blank.get(0).has(VoltaicDataComponents.DRUM_RECORDING.get()), "a blank one is like any other: " + blank);
        byte[] skin = new byte[DrumPort.BYTES];
        new java.util.Random(65).nextBytes(skin);
        drum.load(skin.clone());
        List<ItemStack> drops = Block.getDrops(state, h.getLevel(), at, drum);
        h.assertTrue(drops.size() == 1 && drops.get(0).has(VoltaicDataComponents.DRUM_RECORDING.get()), "it takes along what is on it: " + drops);
        h.getLevel().removeBlock(at, false);
        h.getLevel().setBlock(other, state, Block.UPDATE_ALL);
        state.getBlock().setPlacedBy(h.getLevel(), other, state, null, drops.get(0));
        h.assertTrue(java.util.Arrays.equals(skin, ((MagneticDrumBlockEntity) h.getLevel().getBlockEntity(other)).skin()), "and has all of it at its new place");
        h.succeed();
    }
}
