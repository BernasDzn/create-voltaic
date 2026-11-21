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

import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.scope.OscilloscopeBlockEntity;
import io.github.bernasdzn.voltaic.content.scope.ScopeHistory;
import io.github.bernasdzn.voltaic.content.scope.ScopeProbe;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The oscilloscope reads board pins and grid blocks alike. */
@GameTestHolder("voltaic")
@PrefixGameTestTemplate(false)
public final class ScopeGameTests {
    private ScopeGameTests() {}

    /**
     * A one-valve receiver and an audio amplifier, receiver AUDIO OUT into the amplifier: the
     * scope must see the supply, a board's VCC pin and the audio line, wired or not.
     */
    @GameTest(template = "radio_field", timeoutTicks = 400, batch = "scope")
    public static void scopeReadsBoardPins(GameTestHelper h) {
        if (RadioGameTests.skip(h, "scopeReadsBoardPins")) {
            return;
        }
        RadioGameTests.Station rx = new RadioGameTests.Station(h, "rx",
            RadioGameTests.layout("one_valve_receiver.pcb"), new BlockPos(6, 1, 4), 0);
        rx.supply(new BlockPos(4, 1, 4), rx.pin(PinKind.VCC, 1), 22.5);
        rx.supply(new BlockPos(8, 1, 4), rx.pin(PinKind.VCC, 2), 6.3);
        RadioGameTests.Station amp = new RadioGameTests.Station(h, "amp",
            RadioGameTests.layout("audio_amplifier.pcb"), new BlockPos(12, 1, 4), 0);
        amp.supply(new BlockPos(14, 1, 4), amp.pin(PinKind.VCC, 1), 12);
        rx.wire(rx.board, rx.pin(PinKind.OUT, 1), amp.board, amp.pin(PinKind.IN, 1));
        rx.wire(rx.board, rx.pin(PinKind.GND, 1), amp.board, amp.pin(PinKind.GND, 1));
        BlockPos scopeRel = new BlockPos(9, 1, 1);
        h.setBlock(scopeRel, VoltaicBlocks.OSCILLOSCOPE.getDefaultState());
        OscilloscopeBlockEntity scope = (OscilloscopeBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(scopeRel));
        BlockPos supply = h.absolutePos(new BlockPos(4, 1, 4));
        int gnd = rx.pin(PinKind.GND, 1);
        String[] names = {"22.5 V supply +/-", "rx VCC 1 / GND", "rx AUDIO OUT / GND", "amp OUT / GND"};
        scope.attach(new ScopeProbe(ScopeProbe.Kind.VOLTAGE, supply, 0, supply, 1, "a", "b"), 0);
        scope.attach(new ScopeProbe(ScopeProbe.Kind.VOLTAGE, rx.board, rx.pin(PinKind.VCC, 1), rx.board, gnd, "a", "b"), 1);
        scope.attach(new ScopeProbe(ScopeProbe.Kind.VOLTAGE, rx.board, rx.pin(PinKind.OUT, 1), rx.board, gnd, "a", "b"), 2);
        scope.attach(new ScopeProbe(ScopeProbe.Kind.VOLTAGE, amp.board, amp.pin(PinKind.OUT, 1), amp.board,
            amp.pin(PinKind.GND, 1), "a", "b"), 3);
        h.onEachTick(() -> {
            if (h.getTick() % 50 != 0 || h.getTick() == 0) {
                return;
            }
            ScopeHistory hist;
            try {
                var f = OscilloscopeBlockEntity.class.getDeclaredField("history");
                f.setAccessible(true);
                hist = (ScopeHistory) f.get(scope);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            long k = hist.nextTick() - 1;
            boolean all = true;
            for (int c = 0; c < 4; c++) {
                long n = hist.rawNext(c);
                RadioGameTests.log(h, String.format(Locale.ROOT, "ch%d %s: raw %d, tick min %.4g max %.4g mean %.4g",
                    c, names[c], n, hist.tickMin(c, k), hist.tickMax(c, k), hist.tickMean(c, k)));
                all &= n > 0;
            }
            if (h.getTick() >= 300) {
                h.assertTrue(all, "every channel has samples");
                h.succeed();
            }
        });
    }

    /** The same on the shipped receiver cabinet, its receiver hung on the wall. */
    @GameTest(template = "radio_field", timeoutTicks = 400, batch = "scope2")
    public static void scopeReadsCasedReceiver(GameTestHelper h) {
        if (RadioGameTests.skip(h, "scopeReadsCasedReceiver")) {
            return;
        }
        BlockPos at = h.absolutePos(new BlockPos(0, 1, 0));
        ComputerGameTests.printShipped(h, "voltaic4_receiver.nbt", at);
        BlockPos scopeRel = new BlockPos(6, 1, -3);
        h.setBlock(scopeRel, VoltaicBlocks.OSCILLOSCOPE.getDefaultState());
        OscilloscopeBlockEntity scope = (OscilloscopeBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(scopeRel));
        BlockPos[] rx = new BlockPos[1];
        h.onEachTick(() -> {
            long t = h.getTick();
            if (t == 5) {
                rx[0] = ComputerGameTests.boardNamed(h, at, at.offset(13, 4, 7), "One-Valve Receiver");
                h.assertTrue(rx[0] != null, "a receiver");
                var d = (io.github.bernasdzn.voltaic.solver.board.BoardDevice) io.github.bernasdzn.voltaic.grid.LevelGrid
                    .get(h.getLevel()).device(rx[0]);
                var pins = d.board().design().pins();
                int out = -1, gnd = -1, vcc = -1;
                for (int i = 0; i < pins.size(); i++) {
                    if (pins.get(i).kind() == PinKind.OUT && out < 0) out = i;
                    if (pins.get(i).kind() == PinKind.GND && gnd < 0) gnd = i;
                    if (pins.get(i).kind() == PinKind.VCC && vcc < 0) vcc = i;
                }
                RadioGameTests.log(h, "receiver at " + rx[0].subtract(at).toShortString() + " state "
                    + h.getLevel().getBlockState(rx[0]) + " pins out " + out + " gnd " + gnd + " vcc " + vcc);
                scope.attach(new ScopeProbe(ScopeProbe.Kind.VOLTAGE, rx[0], out, rx[0], gnd, "a", "b"), 0);
                scope.attach(new ScopeProbe(ScopeProbe.Kind.VOLTAGE, rx[0], vcc, rx[0], gnd, "a", "b"), 1);
                scope.attach(new ScopeProbe(ScopeProbe.Kind.CURRENT, rx[0], vcc, rx[0], vcc, "a", "b"), 2);
            }
            if (t % 50 != 0 || t == 0) {
                return;
            }
            ScopeHistory hist = dump(h, scope, new String[] {"AUDIO OUT/GND", "VCC/GND", "VCC current", "-"});
            if (t >= 300) {
                // a network a few ticks behind the game (it lagged while printing) must still read
                long k = hist.nextTick() - 1;
                h.assertTrue(!Float.isNaN(hist.tickMean(0, k)) && !Float.isNaN(hist.tickMean(1, k)), "readings");
                h.succeed();
            }
        });
    }

    static ScopeHistory dump(GameTestHelper h, OscilloscopeBlockEntity scope, String[] names) {
        try {
            var f = OscilloscopeBlockEntity.class.getDeclaredField("history");
            f.setAccessible(true);
            ScopeHistory hist = (ScopeHistory) f.get(scope);
            var tf = OscilloscopeBlockEntity.class.getDeclaredField("taps");
            tf.setAccessible(true);
            io.github.bernasdzn.voltaic.solver.grid.Tap[] taps = (io.github.bernasdzn.voltaic.solver.grid.Tap[]) tf.get(scope);
            long k = hist.nextTick() - 1;
            for (int c = 0; c < 4; c++) {
                long n = hist.rawNext(c);
                var net = taps[c] == null ? null : taps[c].network();
                RadioGameTests.log(h, String.format(Locale.ROOT,
                    "ch%d %s: tap %s live %s, raw %d, mean %.4g, last sample t %.4f, history end %.4f, net t %.4f speed %.2f",
                    c, names[c], taps[c] == null ? "none" : "yes", taps[c] != null && taps[c].isLive(), n, hist.tickMean(c, k),
                    n > 0 ? hist.rawTime(c, n - 1) : Double.NaN, hist.endTime(), net == null ? Double.NaN : net.time(),
                    net == null ? Double.NaN : net.simulationSpeed()));
            }
            return hist;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Grid and board cost per tick of a printed emitter + receiver pair (-Dvoltaic.pair=old|voltaic4). */
    @GameTest(template = "radio_field", timeoutTicks = 800, batch = "cost")
    public static void pairCost(GameTestHelper h) {
        if (RadioGameTests.skip(h, "pairCost")) {
            return;
        }
        String prefix = System.getProperty("voltaic.pair", "voltaic4");
        BlockPos at = h.absolutePos(new BlockPos(0, 1, 0)), far = h.absolutePos(new BlockPos(18, 1, 0));
        ComputerGameTests.printShipped(h, prefix + "_emitter.nbt", at);
        ComputerGameTests.printShipped(h, prefix + "_receiver.nbt", far);
        var lg = io.github.bernasdzn.voltaic.grid.LevelGrid.get(h.getLevel());
        double[] gridNs = {0}, boardNs = {0};
        int[] n = {0};
        h.onEachTick(() -> {
            long t = h.getTick();
            if (t == 30) {
                for (BlockPos p : BlockPos.betweenClosed(at, at.offset(13, 2, 7))) {
                    if (h.getLevel().getBlockState(p).is(net.minecraft.world.level.block.Blocks.LEVER)
                        && h.getLevel().getBlockState(p).getValue(net.minecraft.world.level.block.LeverBlock.POWERED)) {
                        ComputerGameTests.flip(h, p.immutable());
                    }
                }
            }
            if (t < 200) {
                return;
            }
            long g = 0;
            for (var net : lg.grid().networks()) {
                g += net.lastSolveNanos();
            }
            long b = 0;
            for (BlockPos p : BlockPos.betweenClosed(at, far.offset(13, 2, 7))) {
                if (lg.device(p) instanceof io.github.bernasdzn.voltaic.solver.board.BoardDevice d) {
                    var e = lg.boardEntry(d);
                    b += e == null ? 0 : e.lastNanos();
                }
            }
            gridNs[0] += g;
            boardNs[0] += b;
            n[0]++;
            if (t == 200) {
                for (var net : lg.grid().networks()) {
                    java.util.Map<String, Integer> kinds = new java.util.TreeMap<>();
                    for (var d : net.devices()) {
                        kinds.merge(d.getClass().getSimpleName(), 1, Integer::sum);
                    }
                    RadioGameTests.log(h, prefix + " network: " + net.nodeCount() + " nodes, " + kinds);
                }
            }
            if (t == 700) {
                RadioGameTests.log(h, String.format(Locale.ROOT, "%s pair: grid %.1f ms/tick, boards %.1f ms/tick (sum of board times)",
                    prefix, gridNs[0] / n[0] / 1e6, boardNs[0] / n[0] / 1e6));
                h.succeed();
            }
        });
    }
}
