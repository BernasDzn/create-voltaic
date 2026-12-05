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
import io.github.bernasdzn.voltaic.gametest.RadioGameTests.Station;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Voltaic-4 builds as machines: each in a copper cabinet trimmed in brass, its boards
 * inside under a glass roof, the output board hung in the front wall as its screen (in a
 * brass bezel) and, on the radio stations, the radio set's own board hung beside it as the
 * front panel, its key or dials in reach. The CLR lever is on the front wall. The aerial
 * mast stands on the roof, the earth stake behind.
 *
 * <p>Each cabinet faces north: the player stands at z &lt; 0 and looks south at the screen.
 * These tests build them, check they work, and save them as the shipped schematics
 * (voltaic4_computer.nbt, voltaic4_emitter.nbt, voltaic4_receiver.nbt in the run folder, or
 * voltaic.export.dir).
 */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CasedComputerGameTests {
    private CasedComputerGameTests() {}

    /** Cabinet height, floor to roof. */
    static final int HEIGHT = 5;
    /** Cabinet depth, front wall to back wall. */
    static final int DEPTH = 5;
    /** Mast height above the roof: its insulator stands 10 blocks up, as on the flat stations the radio link was tuned with. */
    static final int MAST = 5;
    static final int COMPUTER_WIDTH = 9, STATION_WIDTH = 13;

    private static final long UNLIMITED = 1_000_000_000_000L;

    static Block create(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", id));
    }

    /** Copper walls, brass edges and roof rim, an iron floor, a glass roof. */
    static void cabinet(GameTestHelper h, BlockPos o, int width) {
        BlockState floor = create("industrial_iron_block").defaultBlockState();
        BlockState wall = create("copper_casing").defaultBlockState();
        BlockState trim = create("brass_casing").defaultBlockState();
        BlockState glass = create("framed_glass").defaultBlockState();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < DEPTH; z++) {
                boolean edgeX = x == 0 || x == width - 1, edgeZ = z == 0 || z == DEPTH - 1;
                h.setBlock(o.offset(x, 0, z), floor);
                for (int y = 1; y < HEIGHT - 1; y++) {
                    if (edgeX || edgeZ) {
                        h.setBlock(o.offset(x, y, z), edgeX && edgeZ ? trim : wall);
                    }
                }
                h.setBlock(o.offset(x, HEIGHT - 1, z), edgeX || edgeZ ? trim : glass);
            }
        }
    }

    /** A brass bezel in the front wall round (x, 2), and a hole for the board hung there. */
    static void bezel(GameTestHelper h, BlockPos o, int x) {
        plate(h, o, x - 1, x + 1);
        h.setBlock(o.offset(x, 2, 0), Blocks.AIR.defaultBlockState());
    }

    /** A brass plate in the front wall from x0 to x1, y 1 to 3. */
    static void plate(GameTestHelper h, BlockPos o, int x0, int x1) {
        BlockState trim = create("brass_casing").defaultBlockState();
        for (int x = x0; x <= x1; x++) {
            for (int y = 1; y <= 3; y++) {
                h.setBlock(o.offset(x, y, 0), trim);
            }
        }
    }

    /** A board lying on the cabinet floor, its top row towards the back. */
    static Station floorBoard(GameTestHelper h, String name, BoardDesign design, BlockPos rel) {
        return new Station(h, name, design, rel, VoltaicBlocks.CIRCUIT_BOARD.getDefaultState());
    }

    /** A board hung in the front wall, its face to the player (north). */
    static Station panel(GameTestHelper h, String name, BoardDesign design, BlockPos rel) {
        return new Station(h, name, design, rel, VoltaicBlocks.CIRCUIT_BOARD.getDefaultState()
            .setValue(CircuitBoardBlock.FACE, AttachFace.WALL).setValue(CircuitBoardBlock.FACING, Direction.NORTH));
    }

    /** The mast on the roof over (x, z), its insulator wired to {@code s}'s aerial; the earth stake behind. */
    static void aerial(GameTestHelper h, Station s, BlockPos o, int x, int z) {
        BlockPos mast = o.offset(x, HEIGHT, z);
        for (int y = 0; y < MAST; y++) {
            h.setBlock(mast.above(y), VoltaicBlocks.AERIAL_MAST.getDefaultState());
        }
        BlockPos top = mast.above(MAST);
        h.setBlock(top, VoltaicBlocks.AERIAL_INSULATOR.getDefaultState());
        s.wire(s.board, s.pin(PinKind.AERIAL), h.absolutePos(top), 0);
        BlockPos stake = o.offset(x, 0, DEPTH);
        // The stake is driven into three blocks of clay, about 20 ohms, as a station would be.
        for (int d = 1; d <= 3; d++) {
            h.setBlock(stake.below(d), Blocks.CLAY.defaultBlockState());
        }
        h.setBlock(stake, VoltaicBlocks.EARTH_STAKE.getDefaultState());
        int earth = s.pin(PinKind.EARTH);
        s.wire(s.board, earth >= 0 ? earth : s.pin(PinKind.GND), h.absolutePos(stake), 0);
    }

    /** The CLR lever on the front wall, in front of the CLR source at (x, 1, 1); on, as shipped. */
    static BlockPos lever(GameTestHelper h, BlockPos o, int x) {
        BlockPos rel = o.offset(x, 1, -1);
        h.setBlock(rel, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL)
            .setValue(LeverBlock.FACING, Direction.NORTH).setValue(LeverBlock.POWERED, true));
        return rel;
    }

    /** First x of the lamp row; bit k's lamp is at x = LAMPS + k, so the highest bit is on the player's left. */
    static final int LAMPS = 3;

    /**
     * The lamp display: four 120 V lamps on a brass plate in the front wall (x 3 to 6, y 2),
     * each lit through a relay on the back wall (above the boards) whose coil a relay driver
     * board works from {@code register}'s Q outputs. The driver (at (4, 1, 2)) and the coils'
     * 120 V supply (at (6, 1, 2), its - joined to the logic ground) sit on the floor, and the
     * lamps' own 120 V supply (at (7, 1, 2)), wired only to the contacts and lamps.
     */
    static Station lampDisplay(GameTestHelper h, BlockPos o, Station register, BlockPos logicSupply) {
        LevelGrid grid = LevelGrid.get(h.getLevel());
        plate(h, o, LAMPS - 1, LAMPS + 4);
        Station driver = floorBoard(h, "driver", ComputerGameTests.layout("relay_driver.pcb"), o.offset(4, 1, 2));
        BlockPos mains = ComputerGameTests.source(h, grid, o.offset(6, 1, 2), false, s -> s.putDouble("voltage", 120));
        driver.wire(mains, 0, driver.board, driver.pin(PinKind.VCC, 1));
        driver.wire(logicSupply, 1, driver.board, driver.pin(PinKind.GND, 1));
        driver.wire(mains, 1, logicSupply, 1);
        // the lamps on a supply of their own through the contacts, with no wire to the logic: a
        // circuit apart, so switching 60 W filaments doesn't drag the radio boards' circuit
        // into tiny time steps (sharing one, a cased receiver cost 40 ms a tick, not 8)
        BlockPos lampMains = ComputerGameTests.source(h, grid, o.offset(7, 1, 2), false, s -> s.putDouble("voltage", 120));
        for (int k = 0; k < 4; k++) {
            link(register, 1 + k, driver, 1 + k);
            BlockPos relayRel = o.offset(LAMPS + k, 2, 3);
            h.setBlock(relayRel, VoltaicBlocks.RELAY.getDefaultState()
                .setValue(io.github.bernasdzn.voltaic.content.switchboard.RelayBlock.FACE, AttachFace.WALL)
                .setValue(io.github.bernasdzn.voltaic.content.switchboard.RelayBlock.FACING, Direction.NORTH));
            BlockPos relay = h.absolutePos(relayRel);
            BlockPos lampRel = o.offset(LAMPS + k, 2, -1);
            // LED pilot lights: they snap on and off with the contacts, where a filament fades
            h.setBlock(lampRel, VoltaicBlocks.LED_PILOT_LIGHT.getDefaultState()
                .setValue(io.github.bernasdzn.voltaic.content.lamp.LedPilotLightBlock.FACING, Direction.NORTH)
                .setValue(io.github.bernasdzn.voltaic.content.lamp.LedPilotLightBlock.FACE, AttachFace.WALL)
                .setValue(io.github.bernasdzn.voltaic.content.lamp.LedPilotLightBlock.COLOR,
                    io.github.bernasdzn.voltaic.content.lamp.LedColour.AMBER));
            BlockPos lamp = h.absolutePos(lampRel);
            driver.wire(mains, 0, relay, 0);                                   // coil +
            driver.wire(driver.board, driver.pin(PinKind.OUT, 1 + k), relay, 1); // coil - to the driver
            driver.wire(lampMains, 0, relay, 2);                               // contact line
            driver.wire(relay, 4, lamp, 0);                                    // contact load to the lamp
            driver.wire(lamp, 1, lampMains, 1);
        }
        return driver;
    }

    /** The four boards of a Voltaic-4 and what runs them: supply, clock and CLR (on a lever). */
    record Computer(Station pc, Station rom, Station acc, Station out, BlockPos supply, BlockPos clock,
                    BlockPos clear, BlockPos lever, Station driver) {}

    /**
     * Boards on the floor at the back (PC, ROM, ACC at x 2, 4, 6), the output board in front of
     * the PC (2, 1, 2) driving the lamp display; in the front row the CLR source (x 1, behind
     * its lever), the clock (x 3) and the 5 V supply (x 5).
     */
    static Computer computer(GameTestHelper h, BlockPos o, String program) {
        LevelGrid grid = LevelGrid.get(h.getLevel());
        BoardDesign prom = BoardDesign.decode(ComputerGameTests.layout("program_memory.pcb").encode()
            .replace("60104381", program));
        Station pc = floorBoard(h, "pc", ComputerGameTests.layout("program_counter.pcb"), o.offset(2, 1, 3));
        Station rom = floorBoard(h, "rom", prom, o.offset(4, 1, 3));
        Station acc = floorBoard(h, "acc", ComputerGameTests.layout("accumulator.pcb"), o.offset(6, 1, 3));
        Station out = floorBoard(h, "out", ComputerGameTests.layout("output.pcb"), o.offset(2, 1, 2));
        pc.supply(o.offset(5, 1, 1), pc.pin(PinKind.VCC, 1), 5);
        BlockPos supply = h.absolutePos(o.offset(5, 1, 1));
        for (Station b : List.of(rom, acc, out)) {
            b.wire(supply, 0, b.board, b.pin(PinKind.VCC, 1));
            b.wire(supply, 1, b.board, b.pin(PinKind.GND, 1));
        }
        BlockPos clock = ComputerGameTests.source(h, grid, o.offset(3, 1, 1), true, s -> {
            s.putDouble("wave", 1);
            s.putDouble("frequency", ComputerGameTests.CLOCK_HZ);
            s.putDouble("amplitude", 2.5);
            s.putDouble("offset", 2.5);
        });
        BlockPos clear = ComputerGameTests.source(h, grid, o.offset(1, 1, 1), false, s -> {
            s.putDouble("voltage", 5);
            s.putDouble("output", 2); // on redstone
        });
        BlockPos lever = lever(h, o, 1);
        pc.wire(clock, 1, supply, 1);
        pc.wire(clear, 1, supply, 1);
        for (Station b : List.of(pc, acc, out)) {
            b.wire(clock, 0, b.board, b.pin(PinKind.IN, 1));
            b.wire(clear, 0, b.board, b.pin(PinKind.IN, 2));
        }
        for (int i = 0; i < 4; i++) {
            link(rom, 1 + i, pc, 4 + i);   // D0-3 (IMM) to the jump address
            link(rom, 1 + i, acc, 5 + i);  // and to the adder
            link(pc, 1 + i, rom, 1 + i);   // PC0-3 address the memory
            link(acc, 1 + i, out, 4 + i);  // A0-3 to the output register
        }
        link(rom, 8, pc, 3);   // D7 JMP
        link(rom, 7, acc, 3);  // D6 LDA
        link(rom, 6, acc, 4);  // D5 ZERO
        link(rom, 5, out, 3);  // D4 OUTEN
        Station driver = lampDisplay(h, o, out, supply);
        return new Computer(pc, rom, acc, out, supply, clock, clear, lever, driver);
    }

    static void link(Station a, int out, Station b, int in) {
        a.wire(a.board, a.pin(PinKind.OUT, out), b.board, b.pin(PinKind.IN, in));
    }

    /** Show A, then add 1 and jump back to the show: the lamps count 0, 1, 2 ... 15, 0. */
    static final String PROGRAM = "6010C1";
    /** The same for the radio, with eight idle steps after each OUT so a word is sent before the next. */
    static final String RADIO_PROGRAM = "60100000000000000000C1";

    /** The cased computer counts up on its lamps once its lever is off; then it is saved. */
    @GameTest(template = "radio_field", timeoutTicks = 900)
    public static void casedComputerCounts(GameTestHelper h) {
        if (RadioGameTests.skip(h, "casedComputerCounts")) {
            return;
        }
        BlockPos o = new BlockPos(1, 1, 2);
        cabinet(h, o, COMPUTER_WIDTH);
        Computer c = computer(h, o, PROGRAM);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        List<Integer> shown = new ArrayList<>();
        Steady steady = new Steady();
        h.onEachTick(() -> {
            long t = h.getTick();
            if (t == 17) {
                h.pullLever(c.lever());
            }
            if (t < 22) {
                return;
            }
            failIfBurnt(h, List.of(c.pc(), c.rom(), c.acc(), c.out(), c.driver()));
            int w = steady.read(lamps(h, o));
            if (w >= 0 && (shown.isEmpty() || shown.get(shown.size() - 1) != w)) {
                shown.add(w);
                RadioGameTests.log(h, "cased computer's lamps show " + w + " (register " + ComputerGameTests.word(grid, c.out().board, 4) + ")");
            }
            if (shown.size() >= 5) {
                h.assertTrue(shown.subList(0, 5).equals(List.of(0, 1, 2, 3, 4)), "counts up: " + shown);
                // saved with the lever on again: printed, it waits cleared until it is flipped
                h.pullLever(c.lever());
                export(h, o, COMPUTER_WIDTH, HEIGHT, "voltaic4_computer.nbt");
                h.succeed();
            }
        });
    }

    /**
     * A lamp reading held for a few ticks: a relay drops out slower than the next one picks
     * up, so for a tick or two while the number changes the row can show both (3 to 4 flashes 7).
     */
    static final class Steady {
        private int candidate = -1, ticks;

        /** The reading once it has held for three ticks, else -1. */
        int read(int w) {
            ticks = w == candidate ? ticks + 1 : 1;
            candidate = w;
            return ticks >= 3 ? w : -1;
        }
    }

    /** The number the lamp row shows (each lamp lit or dark), or -1 while one is between. */
    static int lamps(GameTestHelper h, BlockPos o) {
        LevelGrid grid = LevelGrid.get(h.getLevel());
        int w = 0;
        for (int k = 0; k < 4; k++) {
            if (!(grid.device(h.absolutePos(o.offset(LAMPS + k, 2, -1)))
                instanceof io.github.bernasdzn.voltaic.solver.grid.device.TwoTerminalDevice<?> l)) {
                return -1;
            }
            double v = Math.abs(l.voltage());
            if (v > 20 && v < 100) {
                return -1;
            }
            w |= (v >= 100 ? 1 : 0) << k;
        }
        return w;
    }

    private static void failIfBurnt(GameTestHelper h, List<Station> all) {
        for (Station s : all) {
            BoardDevice d = s.device();
            if (d != null && d.burnt()) {
                h.fail(s.name + " burnt: " + d.burnCause());
            }
        }
    }

    /** The emitter cabinet: the computer, the data sender, the keyed transmitter as a front panel. */
    record Emitter(Computer c, Station snd, Station tx) {}

    static Emitter emitter(GameTestHelper h, BlockPos e) {
        cabinet(h, e, STATION_WIDTH);
        bezel(h, e, 9);
        Computer c = computer(h, e, RADIO_PROGRAM);
        Station snd = floorBoard(h, "sender", RadioGameTests.layout("data_sender.pcb"), e.offset(8, 1, 3));
        snd.wire(c.supply(), 0, snd.board, snd.pin(PinKind.VCC, 1));
        snd.wire(c.supply(), 1, snd.board, snd.pin(PinKind.GND, 1));
        for (int i = 0; i < 4; i++) {
            link(c.acc(), 1 + i, snd, 1 + i); // A0-3 to BIT1-4
        }
        link(c.rom(), 5, snd, 5);             // D4 OUT to SEND
        Station tx = panel(h, "tx", RadioGameTests.layout("keyed_valve_transmitter.pcb"), e.offset(9, 2, 0));
        tx.supply(e.offset(10, 1, 3), tx.pin(PinKind.VCC, 1), 90);
        tx.supply(e.offset(10, 1, 1), tx.pin(PinKind.VCC, 2), 6.3);
        snd.wire(snd.board, snd.pin(PinKind.OUT, 1), tx.board, tx.pin(PinKind.IN, 1)); // LINE to KEY
        snd.wire(snd.board, snd.pin(PinKind.GND, 1), tx.board, tx.pin(PinKind.GND, 1));
        aerial(h, tx, e, 10, 2);
        return new Emitter(c, snd, tx);
    }

    /**
     * The receiver cabinet's logic: the data receiver on the floor (2, 1, 3) and its 5 V supply
     * (2, 1, 1), the display register in front of it driving the lamp display.
     */
    record Screen(Station rcv, Station show, Station driver, BlockPos supply) {}

    static Screen screen(GameTestHelper h, BlockPos r) {
        Station rcv = floorBoard(h, "receiver", RadioGameTests.layout("data_receiver.pcb"), r.offset(2, 1, 3));
        rcv.supply(r.offset(2, 1, 1), rcv.pin(PinKind.VCC, 1), 5);
        Station show = floorBoard(h, "display", ComputerGameTests.layout("output.pcb"), r.offset(2, 1, 2));
        BlockPos supply2 = h.absolutePos(r.offset(2, 1, 1));
        show.wire(supply2, 0, show.board, show.pin(PinKind.VCC, 1));
        show.wire(supply2, 1, show.board, show.pin(PinKind.GND, 1));
        Station driver2 = lampDisplay(h, r, show, supply2);
        for (int i = 0; i < 4; i++) {
            link(rcv, 1 + i, show, 4 + i); // BIT1-4 to the display's A0-3
        }
        link(rcv, 5, show, 1);             // READY clocks it
        show.wire(supply2, 0, show.board, show.pin(PinKind.IN, 3)); // OUTEN held high
        return new Screen(rcv, show, driver2, supply2);
    }

    /**
     * The cased emitter and receiver, 30 blocks apart: tuned in as a player would, the
     * receiver's screen must follow the emitter's count. Then both are saved.
     */
    @GameTest(template = "radio_field", timeoutTicks = 3600, batch = "casedStations")
    public static void casedStationsLink(GameTestHelper h) {
        if (RadioGameTests.skip(h, "casedStationsLink")) {
            return;
        }
        LevelGrid grid = LevelGrid.get(h.getLevel());
        long[] budgets = grid.budgets();
        grid.setBudgets(new long[] {UNLIMITED, UNLIMITED});

        // ---- the emitter: the computer, the data sender, the transmitter as a front panel -------
        BlockPos e = new BlockPos(1, 1, 2);
        Emitter em = emitter(h, e);
        Computer c = em.c();
        Station snd = em.snd(), tx = em.tx();

        // ---- the receiver: the radio set as a front panel, its screen beside it ------------
        // five blocks from the emitter, as the shipped pair is placed (-Dvoltaic.far moves it)
        BlockPos r = new BlockPos(1 + Integer.getInteger("voltaic.far", 18), 1, 2);
        cabinet(h, r, STATION_WIDTH);
        bezel(h, r, 9);
        Station rx = panel(h, "rx", RadioGameTests.layout("one_valve_receiver.pcb"), r.offset(9, 2, 0));
        rx.supply(r.offset(10, 1, 3), rx.pin(PinKind.VCC, 1), 22.5);
        rx.supply(r.offset(10, 1, 1), rx.pin(PinKind.VCC, 2), 6.3);
        aerial(h, rx, r, 10, 2);
        Station amp = floorBoard(h, "amp", RadioGameTests.layout("audio_amplifier.pcb"), r.offset(6, 1, 3));
        amp.supply(r.offset(6, 1, 1), amp.pin(PinKind.VCC, 1), 12);
        Station det = floorBoard(h, "detector", RadioGameTests.layout("tone_detector.pcb"), r.offset(4, 1, 3));
        det.supply(r.offset(4, 1, 1), det.pin(PinKind.VCC, 1), 12);
        Screen sc = screen(h, r);
        Station rcv = sc.rcv(), show = sc.show(), driver2 = sc.driver();
        rx.wire(rx.board, rx.pin(PinKind.OUT, 1), amp.board, amp.pin(PinKind.IN, 1));
        rx.wire(rx.board, rx.pin(PinKind.GND, 1), amp.board, amp.pin(PinKind.GND, 1));
        amp.wire(amp.board, amp.pin(PinKind.OUT, 1), det.board, det.pin(PinKind.IN, 1));
        amp.wire(amp.board, amp.pin(PinKind.GND, 1), det.board, det.pin(PinKind.GND, 1));
        det.wire(det.board, det.pin(PinKind.OUT, 1), rcv.board, rcv.pin(PinKind.IN, 1));
        det.wire(det.board, det.pin(PinKind.GND, 1), rcv.board, rcv.pin(PinKind.GND, 1));

        // ---- tune in, then let the computer run ----------------------------------------------
        List<Station> all = List.of(c.pc(), c.rom(), c.acc(), c.out(), c.driver(), snd, tx, rx, amp, det, rcv, show, driver2);
        Player hand = RadioGameTests.player(h, false);
        int key = tx.part(BoardDesign.Kind.KEY), coupler = rx.part(BoardDesign.Kind.COUPLER),
            varcap = rx.part(BoardDesign.Kind.VARCAP), volume = amp.part(BoardDesign.Kind.POT),
            sensitivity = det.part(BoardDesign.Kind.POT);
        int[] phase = {0};
        double[] reaction = {0}, dial = {0.5};
        long[] mark = {0};
        List<Integer> shown = new ArrayList<>();
        Steady steady = new Steady();
        h.onEachTick(() -> {
            long t = h.getTick();
            if (t % 200 == 0) {
                for (Station s : all) {
                    RadioGameTests.log(h, s.report());
                }
            }
            for (Station s : all) {
                BoardDevice d = s.device();
                if (d != null && d.burnt()) {
                    grid.setBudgets(budgets);
                    h.fail(s.name + " burnt: " + d.burnCause());
                }
            }
            if (phase[0] <= 2 && t >= 100 && t % 4 == 0) {
                tx.click(hand, key); // held down while tuning in
            }
            BoardDevice rd = rx.device();
            switch (phase[0]) {
                case 0 -> {
                    if (t >= 200) {
                        amp.be().setControl(volume, 1);
                        det.be().setControl(sensitivity, 0.3);
                        rx.be().setControl(varcap, dial[0]);
                        rx.be().setControl(coupler, 0);
                        mark[0] = t;
                        phase[0] = 1;
                    }
                }
                case 1 -> {
                    if (t - mark[0] >= 12) {
                        mark[0] = t;
                        if (rd.board().largestCarrier() > 0.2) {
                            RadioGameTests.log(h, String.format(Locale.ROOT, "oscillates at reaction %.2f", reaction[0]));
                            // well past the onset, so a strong nearby station can't pull it into step
                            reaction[0] = Math.min(1, reaction[0] + Double.parseDouble(System.getProperty("voltaic.extra", "0.2")));
                            rx.be().setControl(coupler, reaction[0]);
                            phase[0] = 2;
                        } else if (reaction[0] >= 1) {
                            grid.setBudgets(budgets);
                            h.fail("the receiver never oscillates");
                        } else {
                            reaction[0] += 0.01;
                            rx.be().setControl(coupler, reaction[0]);
                        }
                    }
                }
                case 2 -> {
                    if (t - mark[0] >= 8) {
                        mark[0] = t;
                        double fTx = tx.device().board().carrierBand().frequency();
                        double fRx = rd.board().carrierBand().frequency();
                        double miss = fRx - (fTx + 800);
                        if (rd.board().largestCarrier() > 0.5 && Math.abs(miss) < 200) {
                            RadioGameTests.log(h, String.format(Locale.ROOT, "tuned: dial %.4f, reaction %.2f, beat %.0f Hz",
                                dial[0], reaction[0], fRx - fTx));
                            phase[0] = 3;
                        } else {
                            dial[0] = Math.max(0, Math.min(1, dial[0] + Math.signum(miss) * Math.min(0.05, Math.abs(miss) / fRx)));
                            rx.be().setControl(varcap, dial[0]);
                        }
                    }
                }
                case 3 -> {
                    if (t - mark[0] >= 40) {
                        h.pullLever(c.lever());
                        RadioGameTests.log(h, "CLR lever off: the computer runs");
                        mark[0] = t;
                        phase[0] = 4;
                    }
                }
                case 4 -> {
                    int w = steady.read(lamps(h, r));
                    int sent = lamps(h, e);
                    if (w >= 0 && (shown.isEmpty() || shown.get(shown.size() - 1) != w)) {
                        shown.add(w);
                        RadioGameTests.log(h, "far lamps show " + w + " (the computer's lamps show " + sent + ")");
                    }
                    int n = shown.size();
                    if (n >= 3 && shown.get(n - 1) == shown.get(n - 2) + 1 && shown.get(n - 2) == shown.get(n - 3) + 1
                        && shown.get(n - 3) > 0) {
                        phase[0] = 5;
                        // saved with the lever on again: printed, the computer waits until it is flipped
                        h.pullLever(c.lever());
                        export(h, e, STATION_WIDTH, HEIGHT + MAST + 1, "voltaic4_emitter.nbt");
                        export(h, r, STATION_WIDTH, HEIGHT + MAST + 1, "voltaic4_receiver.nbt");
                        grid.setBudgets(budgets);
                        h.succeed();
                    } else if (t - mark[0] > 1600) {
                        grid.setBudgets(budgets);
                        h.fail("the far lamps showed " + shown + ", not three counts in turn");
                    }
                }
                default -> {}
            }
        });
    }

    /**
     * The crystal receiver cabinet: the Crystal Carrier Receiver hung as the front panel (its
     * dial and CARRIER lamp in reach) does the whole radio set's work, its OUT straight into
     * the data receiver. Tuned in as a player would (key held, the dial turned for the most
     * carrier), the far lamps must follow the count; then it is saved as
     * voltaic4_crystal_receiver.nbt, dial set. Runs at the game's own budgets with
     * -Pvoltaic.realBudgets=1.
     */
    @GameTest(template = "radio_field", timeoutTicks = 24000, batch = "casedCrystal")
    public static void casedCrystalLink(GameTestHelper h) {
        if (RadioGameTests.skip(h, "casedCrystalLink")) {
            return;
        }
        LevelGrid grid = LevelGrid.get(h.getLevel());
        long[] budgets = grid.budgets();
        boolean real = Boolean.getBoolean("voltaic.realBudgets");
        if (!real) {
            grid.setBudgets(new long[] {UNLIMITED, UNLIMITED});
        }
        BlockPos e = new BlockPos(1, 1, 2);
        Emitter em = emitter(h, e);
        Computer c = em.c();
        Station tx = em.tx();

        BlockPos r = new BlockPos(1 + Integer.getInteger("voltaic.far", 18), 1, 2);
        cabinet(h, r, STATION_WIDTH);
        bezel(h, r, 9);
        Station rx = panel(h, "crystal", RadioGameTests.layout("crystal_receiver.pcb"), r.offset(9, 2, 0));
        rx.supply(r.offset(10, 1, 1), rx.pin(PinKind.VCC, 1), 5);
        aerial(h, rx, r, 10, 2);
        Screen sc = screen(h, r);
        rx.wire(rx.board, rx.pin(PinKind.OUT, 1), sc.rcv().board, sc.rcv().pin(PinKind.IN, 1));
        rx.wire(rx.board, rx.pin(PinKind.GND, 1), sc.rcv().board, sc.rcv().pin(PinKind.GND, 1));

        List<Station> all = List.of(c.pc(), c.rom(), c.acc(), c.out(), c.driver(), em.snd(), tx, rx, sc.rcv(), sc.show(),
            sc.driver());
        Player hand = RadioGameTests.player(h, false);
        int key = tx.part(BoardDesign.Kind.KEY), varcap = rx.part(BoardDesign.Kind.VARCAP), out = rx.pin(PinKind.OUT, 1);
        int[] phase = {0};
        // the sweep: dial now, its step and end, the best dial so far and its carrier
        double[] dial = {0}, step = {0.02}, end = {1}, best = {0, -1}, peak = {0};
        java.util.Map<String, List<Double>> costs = new java.util.TreeMap<>();
        List<io.github.bernasdzn.voltaic.solver.grid.Tap> probes = new ArrayList<>();
        long[] mark = {0};
        List<Integer> shown = new ArrayList<>();
        Steady steady = new Steady();
        h.onEachTick(() -> {
            long t = h.getTick();
            if (t % 200 == 0) {
                for (Station s : all) {
                    RadioGameTests.log(h, s.report());
                }
            }
            for (Station s : all) {
                BoardDevice d = s.device();
                if (d != null && d.burnt()) {
                    grid.setBudgets(budgets);
                    h.fail(s.name + " burnt: " + d.burnCause());
                }
            }
            if (phase[0] <= 3 && t >= 100 && t % 4 == 0) {
                tx.click(hand, key); // held down while tuning in
            }
            BoardDevice rd = rx.device();
            for (var p : probes) {
                p.drain((time, v) -> {});
            }
            switch (phase[0]) {
                case 0 -> {
                    if (t >= 200) {
                        if (Boolean.getBoolean("voltaic.probe")) {
                            // as a player's oscilloscope does: a probe on each side of the link
                            var g2 = grid.grid();
                            probes.add(g2.tapVoltage(rd.terminal(out), rd.terminal(rx.pin(PinKind.GND, 1))));
                            BoardDevice td = tx.device();
                            probes.add(g2.tapVoltage(td.terminal(tx.pin(PinKind.IN, 1)), td.terminal(tx.pin(PinKind.GND, 1))));
                        }
                        rx.be().setControl(varcap, dial[0]);
                        mark[0] = t;
                        phase[0] = 1;
                    }
                }
                case 1, 2 -> { // a coarse sweep of the dial, then a fine one round the best
                    if (t - mark[0] >= 2) {
                        mark[0] = t;
                        if (rd.board().largestCarrier() > best[1]) {
                            best[1] = rd.board().largestCarrier();
                            best[0] = dial[0];
                        }
                        dial[0] += step[0];
                        if (dial[0] > end[0] + 1e-9) {
                            if (phase[0] == 1) {
                                dial[0] = Math.max(0, best[0] - 0.02);
                                end[0] = Math.min(1, best[0] + 0.02);
                                step[0] = 0.002;
                                phase[0] = 2;
                            } else {
                                dial[0] = best[0];
                                phase[0] = 3;
                            }
                        }
                        rx.be().setControl(varcap, dial[0]);
                    }
                }
                case 3 -> { // the key keeps being pressed: OUT must reach the logic high
                    peak[0] = Math.max(peak[0], rd.pinVoltage(out));
                    if (t - mark[0] >= 20) {
                        double v = peak[0];
                        RadioGameTests.log(h, String.format(Locale.ROOT, "tuned: dial %.3f, carrier %.3g, OUT up to %.2f V",
                            dial[0], best[1], v));
                        if (v < 2.5) { // loaded by the data receiver's input it stands near 3 V, not 5
                            grid.setBudgets(budgets);
                            h.fail("tuned to dial " + dial[0] + " but OUT is " + v + " V with the key held");
                        }
                        mark[0] = t;
                        phase[0] = 4;
                    }
                }
                case 4 -> {
                    if (t - mark[0] >= 40) {
                        h.pullLever(c.lever());
                        RadioGameTests.log(h, "CLR lever off: the computer runs");
                        mark[0] = t;
                        phase[0] = 5;
                    }
                }
                case 5 -> {
                    if (Boolean.getBoolean("voltaic.trace")) {
                        double sum = 0;
                        for (int k = 0; k < all.size(); k++) {
                            var en = grid.boardEntry(all.get(k).device());
                            double ms = en == null ? 0 : en.lastNanos() / 1e6;
                            costs.computeIfAbsent(all.get(k).name + k, x -> new ArrayList<>()).add(ms);
                            sum += ms;
                        }
                        costs.computeIfAbsent("~all boards", x -> new ArrayList<>()).add(sum);
                    }
                    if (Boolean.getBoolean("voltaic.trace") && t - mark[0] < 4000) {
                        BoardDevice tq = tx.device(), rq = sc.rcv().device();
                        RadioGameTests.log(h, String.format(Locale.ROOT,
                            "trace key %.2f carrier %.3g OUT %.3f IN %.3f steps %d txc %.3g txcov %.4f rxcov %.4f rcvcov %.4f",
                            tq.pinVoltage(tx.pin(PinKind.IN, 1)), rd.board().largestCarrier(), rd.pinVoltage(out),
                            rq.pinVoltage(sc.rcv().pin(PinKind.IN, 1)), grid.boardEntry(rd).lastAdvance().steps(),
                            tq.board().largestCarrier(), grid.boardEntry(tq).lastAdvance().covered(),
                            grid.boardEntry(rd).lastAdvance().covered(), grid.boardEntry(rq).lastAdvance().covered()));
                    }
                    int w = steady.read(lamps(h, r));
                    if (w >= 0 && (shown.isEmpty() || shown.get(shown.size() - 1) != w)) {
                        shown.add(w);
                        RadioGameTests.log(h, "far lamps show " + w + " (the computer's lamps show " + lamps(h, e) + ")");
                    }
                    int n = shown.size();
                    // four counts in turn (-Dvoltaic.words: that many, to measure a long run)
                    int need = Integer.getInteger("voltaic.words", 4);
                    boolean inTurn = n >= need && shown.get(n - need) > 0;
                    for (int k = n - need + 1; inTurn && k < n; k++) {
                        inTurn = shown.get(k) == (shown.get(k - 1) + 1) % 16;
                    }
                    if (inTurn) {
                        phase[0] = 6;
                        h.pullLever(c.lever());
                        export(h, r, STATION_WIDTH, HEIGHT + MAST + 1, "voltaic4_crystal_receiver.nbt");
                        costs.forEach((name, list) -> {
                            List<Double> sorted = new ArrayList<>(list);
                            java.util.Collections.sort(sorted);
                            double mean = sorted.stream().mapToDouble(Double::doubleValue).average().orElse(0);
                            RadioGameTests.log(h, String.format(Locale.ROOT, "cost %-12s mean %.2f p90 %.2f p99 %.2f max %.2f ms",
                                name, mean, sorted.get((int) (sorted.size() * 0.9)), sorted.get((int) (sorted.size() * 0.99)),
                                sorted.get(sorted.size() - 1)));
                        });
                        grid.setBudgets(budgets);
                        h.succeed();
                    } else if (t - mark[0] > (real ? 4000 : 1600) * Math.max(1, need / 4)) {
                        grid.setBudgets(budgets);
                        h.fail("the far lamps showed " + shown + ", not " + need + " counts in turn");
                    }
                }
                default -> {}
            }
        });
    }

    /**
     * Saves a cabinet at {@code o} (its floor's front left corner) with the lever in front and the
     * stake behind: x from 0, y from the floor, z from -1 to the stake.
     */
    static void export(GameTestHelper h, BlockPos o, int width, int height, String name) {
        // the ground in front of and behind the cabinet stays out: it would print as a strip of grass
        java.util.Map<BlockPos, BlockState> ground = new java.util.HashMap<>();
        for (int x = 0; x < width; x++) {
            for (int z : new int[] {-1, DEPTH}) {
                BlockPos p = h.absolutePos(o.offset(x, 0, z));
                BlockState state = h.getLevel().getBlockState(p);
                if (state.is(net.minecraft.tags.BlockTags.DIRT)) {
                    ground.put(p, state);
                    h.getLevel().setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        StructureTemplate t = new StructureTemplate();
        t.fillFromWorld(h.getLevel(), h.absolutePos(o.offset(0, 0, -1)), new Vec3i(width, height, DEPTH + 2), false,
            Blocks.AIR);
        ground.forEach((p, state) -> h.getLevel().setBlock(p, state, Block.UPDATE_CLIENTS));
        Path file = Path.of(System.getProperty("voltaic.export.dir", ".")).resolve(name);
        try {
            NbtIo.writeCompressed(t.save(new CompoundTag()), file);
            System.out.println("[cased-computer-test] schematic written to " + file.toAbsolutePath());
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("can't write " + file, ex);
        }
    }
}
