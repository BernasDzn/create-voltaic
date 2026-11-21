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
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Two stations 50 blocks apart, built block by block as a player would and saved as two
 * Create schematics. The emitter: the Voltaic-4 computer counting in threes (with idle
 * steps after each OUT), a Data Sender on its accumulator, a Keyed Valve Transmitter on a
 * ten-block mast. The receiver: a One-Valve Receiver on its own mast, an Audio Amplifier, a
 * Tone Detector, a Data Receiver, and an Output board whose LEDs show each word.
 *
 * <p>The receiver is tuned as a player would (key held, reaction up to oscillation, dial
 * onto an 800 Hz whistle), then the computer's CLR lever is let go: the far LEDs must
 * show 3, 6, 9, 12 as they come over the air. The schematics are written to
 * {@code voltaic4_emitter.nbt} and {@code voltaic4_receiver.nbt} in the run folder (or
 * the folder {@code voltaic.export} names), with the receiver tuned and the lever off.
 */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ComputerRadioGameTests {
    private ComputerRadioGameTests() {}

    /** Count in threes, each OUT followed by eight idle steps: a word goes out every 5.5 s. */
    static final String RADIO_PROGRAM = "604310000000000000000081";

    /** A tick's wall-time budget that never runs out (1000 s; far from overflowing a deadline). */
    private static final long UNLIMITED = 1_000_000_000_000L;

    static final BlockPos EMITTER_FROM = new BlockPos(0, 0, 0), RECEIVER_FROM = new BlockPos(58, 0, 0);
    static final Vec3i EMITTER_SIZE = new Vec3i(16, 12, 8), RECEIVER_SIZE = new Vec3i(16, 12, 8);

    @GameTest(template = "radio_field", timeoutTicks = 6000, batch = "flatRadioLink")
    public static void computerByRadio(GameTestHelper h) {
        if (RadioGameTests.skip(h, "computerByRadio")) {
            return;
        }
        // ---- the emitter -------------------------------------------------------------
        Station pc = new Station(h, "pc", ComputerGameTests.layout("program_counter.pcb"), new BlockPos(1, 1, 2), 0);
        BoardDesign prom = BoardDesign.decode(ComputerGameTests.layout("program_memory.pcb").encode()
            .replace("60104381", RADIO_PROGRAM));
        Station rom = new Station(h, "rom", prom, new BlockPos(3, 1, 2), 0);
        Station acc = new Station(h, "acc", ComputerGameTests.layout("accumulator.pcb"), new BlockPos(5, 1, 2), 0);
        Station out = new Station(h, "out", ComputerGameTests.layout("output.pcb"), new BlockPos(7, 1, 2), 0);
        Station snd = new Station(h, "sender", RadioGameTests.layout("data_sender.pcb"), new BlockPos(9, 1, 2), 0);
        Station tx = new Station(h, "tx", RadioGameTests.layout("keyed_valve_transmitter.pcb"), new BlockPos(12, 1, 3), 10);
        tx.supply(new BlockPos(14, 1, 3), tx.pin(PinKind.VCC, 1), 90);
        tx.supply(new BlockPos(14, 1, 5), tx.pin(PinKind.VCC, 2), 6.3);

        LevelGrid grid = LevelGrid.get(h.getLevel());
        // what the link does, not how fast this machine runs it: no board may fall behind
        long[] budgets = grid.budgets();
        // (-Pvoltaic.realBudgets keeps the game's own: the link as a player's machine runs it)
        boolean real = Boolean.getBoolean("voltaic.realBudgets");
        if (!real) {
            grid.setBudgets(new long[] {UNLIMITED, UNLIMITED});
        }
        pc.supply(new BlockPos(1, 1, 5), pc.pin(PinKind.VCC, 1), 5);
        BlockPos supply = h.absolutePos(new BlockPos(1, 1, 5));
        for (Station b : List.of(rom, acc, out, snd)) {
            b.wire(supply, 0, b.board, b.pin(PinKind.VCC, 1));
            b.wire(supply, 1, b.board, b.pin(PinKind.GND, 1));
        }
        BlockPos clock = ComputerGameTests.source(h, grid, new BlockPos(3, 1, 5), true, s -> {
            s.putDouble("wave", 1);
            s.putDouble("frequency", ComputerGameTests.CLOCK_HZ);
            s.putDouble("amplitude", 2.5);
            s.putDouble("offset", 2.5);
        });
        // CLR: a 5 V supply switched by a lever (on = hold the computer cleared)
        BlockPos clear = ComputerGameTests.source(h, grid, new BlockPos(5, 1, 5), false, s -> {
            s.putDouble("voltage", 5);
            s.putDouble("output", 2); // on redstone
        });
        BlockPos leverRel = new BlockPos(5, 1, 6);
        h.setBlock(leverRel, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR)
            .setValue(LeverBlock.POWERED, true));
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
            link(acc, 1 + i, snd, 1 + i);  // and to the sender's BIT1-4
        }
        link(rom, 8, pc, 3);   // D7 JMP
        link(rom, 7, acc, 3);  // D6 LDA
        link(rom, 6, acc, 4);  // D5 ZERO
        link(rom, 5, out, 3);  // D4 OUTEN
        link(rom, 5, snd, 5);  // and SEND
        snd.wire(snd.board, snd.pin(PinKind.OUT, 1), tx.board, tx.pin(PinKind.IN, 1)); // LINE to KEY
        snd.wire(snd.board, snd.pin(PinKind.GND, 1), tx.board, tx.pin(PinKind.GND, 1));

        // ---- the receiver ------------------------------------------------------------
        Station rx = new Station(h, "rx", RadioGameTests.layout("one_valve_receiver.pcb"), new BlockPos(62, 1, 3), 10);
        rx.supply(new BlockPos(60, 1, 3), rx.pin(PinKind.VCC, 1), 22.5);
        rx.supply(new BlockPos(60, 1, 5), rx.pin(PinKind.VCC, 2), 6.3);
        Station amp = new Station(h, "amp", RadioGameTests.layout("audio_amplifier.pcb"), new BlockPos(65, 1, 3), 0);
        amp.supply(new BlockPos(65, 1, 6), amp.pin(PinKind.VCC, 1), 12);
        Station det = new Station(h, "detector", RadioGameTests.layout("tone_detector.pcb"), new BlockPos(67, 1, 3), 0);
        det.supply(new BlockPos(67, 1, 6), det.pin(PinKind.VCC, 1), 12);
        Station rcv = new Station(h, "receiver", RadioGameTests.layout("data_receiver.pcb"), new BlockPos(69, 1, 3), 0);
        Station show = new Station(h, "display", ComputerGameTests.layout("output.pcb"), new BlockPos(71, 1, 3), 0);
        rcv.supply(new BlockPos(70, 1, 6), rcv.pin(PinKind.VCC, 1), 5);
        BlockPos supply2 = h.absolutePos(new BlockPos(70, 1, 6));
        show.wire(supply2, 0, show.board, show.pin(PinKind.VCC, 1));
        show.wire(supply2, 1, show.board, show.pin(PinKind.GND, 1));
        rx.wire(rx.board, rx.pin(PinKind.OUT, 1), amp.board, amp.pin(PinKind.IN, 1));
        rx.wire(rx.board, rx.pin(PinKind.GND, 1), amp.board, amp.pin(PinKind.GND, 1));
        amp.wire(amp.board, amp.pin(PinKind.OUT, 1), det.board, det.pin(PinKind.IN, 1));
        amp.wire(amp.board, amp.pin(PinKind.GND, 1), det.board, det.pin(PinKind.GND, 1));
        det.wire(det.board, det.pin(PinKind.OUT, 1), rcv.board, rcv.pin(PinKind.IN, 1));
        det.wire(det.board, det.pin(PinKind.GND, 1), rcv.board, rcv.pin(PinKind.GND, 1));
        for (int i = 0; i < 4; i++) {
            link(rcv, 1 + i, show, 4 + i); // BIT1-4 to the display's A0-3
        }
        link(rcv, 5, show, 1);             // READY clocks it
        show.wire(supply2, 0, show.board, show.pin(PinKind.IN, 3)); // OUTEN held high

        // ---- tune in, then let the computer run ----------------------------------------
        List<Station> all = List.of(pc, rom, acc, out, snd, tx, rx, amp, det, rcv, show);
        Player hand = RadioGameTests.player(h, false);
        int key = tx.part(BoardDesign.Kind.KEY), coupler = rx.part(BoardDesign.Kind.COUPLER),
            varcap = rx.part(BoardDesign.Kind.VARCAP), volume = amp.part(BoardDesign.Kind.POT),
            sensitivity = det.part(BoardDesign.Kind.POT);
        int[] phase = {0};
        double[] reaction = {0}, dial = {0.5};
        long[] mark = {0};
        List<Integer> shown = new ArrayList<>();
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
            BoardDevice r = rx.device();
            switch (phase[0]) {
                case 0 -> {
                    // valves warm; volume full, sensitivity a third, dial at half, reaction off
                    if (t >= 200) {
                        set(amp, volume, 1);
                        set(det, sensitivity, 0.3);
                        set(rx, varcap, dial[0]);
                        set(rx, coupler, 0);
                        mark[0] = t;
                        phase[0] = 1;
                    }
                }
                case 1 -> {
                    // the reaction up a step at a time until the set breaks into oscillation
                    if (t - mark[0] >= 12) {
                        mark[0] = t;
                        if (r.board().largestCarrier() > 0.2) {
                            RadioGameTests.log(h, String.format(Locale.ROOT, "oscillates at reaction %.2f", reaction[0]));
                            phase[0] = 2;
                        } else if (reaction[0] >= 1) {
                            grid.setBudgets(budgets);
                            h.fail("the receiver never oscillates");
                        } else {
                            reaction[0] += 0.01;
                            set(rx, coupler, reaction[0]);
                        }
                    }
                }
                case 2 -> {
                    // the dial onto a whistle about 800 Hz above the transmitter
                    if (t - mark[0] >= 8) {
                        mark[0] = t;
                        double fTx = tx.device().board().carrierBand().frequency();
                        double fRx = r.board().carrierBand().frequency();
                        double miss = fRx - (fTx + 800);
                        if (r.board().largestCarrier() > 0.5 && Math.abs(miss) < 200) {
                            RadioGameTests.log(h, String.format(Locale.ROOT, "tuned: dial %.4f, reaction %.2f, beat %.0f Hz",
                                dial[0], reaction[0], fRx - fTx));
                            phase[0] = 3;
                        } else {
                            dial[0] = Math.max(0, Math.min(1, dial[0] + Math.signum(miss) * Math.min(0.05, Math.abs(miss) / fRx)));
                            set(rx, varcap, dial[0]);
                        }
                    }
                }
                case 3 -> {
                    // key up; once the line is quiet, the CLR lever off: the computer starts
                    if (t - mark[0] >= 40) {
                        h.pullLever(leverRel);
                        RadioGameTests.log(h, "CLR lever off: the computer runs");
                        mark[0] = t;
                        phase[0] = 4;
                    }
                }
                case 4 -> {
                    if ((t - mark[0]) % 10 == 0) {
                        RadioGameTests.log(h, String.format(Locale.ROOT, "pc %d acc %d out %d | line %.2f V key %.2f V tone %.2f V ready %.2f V",
                            ComputerGameTests.word(grid, pc.board, 4), ComputerGameTests.word(grid, acc.board, 4),
                            ComputerGameTests.word(grid, out.board, 4), snd.device().pinVoltage(snd.pin(PinKind.OUT, 1)),
                            tx.device().pinVoltage(tx.pin(PinKind.IN, 1)), det.device().pinVoltage(det.pin(PinKind.OUT, 1)),
                            rcv.device().pinVoltage(rcv.pin(PinKind.OUT, 5))) + String.format(Locale.ROOT,
                            " | tx f %.0f car %.3g | rx f %.0f car %.3g audio %.3g V amp %.3g V",
                            tx.device().board().carrierBand().frequency(), tx.device().board().largestCarrier(),
                            rx.device().board().carrierBand().frequency(), rx.device().board().largestCarrier(),
                            rx.device().pinVoltage(rx.pin(PinKind.OUT, 1)), amp.device().pinVoltage(amp.pin(PinKind.OUT, 1))));
                    }
                    int w = ComputerGameTests.word(grid, show.board, 4);
                    int sent = ComputerGameTests.word(grid, out.board, 4);
                    if (w >= 0 && (shown.isEmpty() || shown.get(shown.size() - 1) != w)) {
                        shown.add(w);
                        RadioGameTests.log(h, "far display shows " + w + " (the computer shows " + sent + ")");
                    }
                    int n = shown.size();
                    if (n >= 3 && shown.subList(n - 3, n).equals(List.of(6, 9, 12))) {
                        phase[0] = 5;
                        export(h, EMITTER_FROM, EMITTER_SIZE, "flat_emitter.nbt");
                        export(h, RECEIVER_FROM, RECEIVER_SIZE, "flat_receiver.nbt");
                        grid.setBudgets(budgets);
                        h.succeed();
                    } else if (t - mark[0] > (real ? 4000 : 1600)) {
                        grid.setBudgets(budgets);
                        h.fail("the far display showed " + shown + ", not 6, 9, 12 in turn");
                    }
                }
                default -> {}
            }
        });
    }

    /** OUT {@code out} of board {@code a} to IN {@code in} of board {@code b}. */
    private static void link(Station a, int out, Station b, int in) {
        a.wire(a.board, a.pin(PinKind.OUT, out), b.board, b.pin(PinKind.IN, in));
    }

    /** Sets a knob on the placed board, as a hand would, so the setting is saved with it. */
    private static void set(Station s, int part, double value) {
        s.be().setControl(part, value);
    }

    /** Saves a region (floor and all) as a Create schematic. */
    static void export(GameTestHelper h, BlockPos fromRel, Vec3i size, String name) {
        StructureTemplate t = new StructureTemplate();
        // from the blocks on the floor up, without the floor or the air
        t.fillFromWorld(h.getLevel(), h.absolutePos(fromRel.above()), size.offset(0, -1, 0), false, Blocks.AIR);
        Path dir = Path.of(System.getProperty("voltaic.export.dir", "."));
        Path file = dir.resolve(name);
        try {
            NbtIo.writeCompressed(t.save(new CompoundTag()), file);
            System.out.println("[computer-radio-test] schematic written to " + file.toAbsolutePath());
        } catch (java.io.IOException e) {
            throw new IllegalStateException("can't write " + file, e);
        }
    }
}
