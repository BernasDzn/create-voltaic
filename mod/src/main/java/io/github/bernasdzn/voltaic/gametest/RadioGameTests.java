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
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.content.board.CircuitCardItem;
import io.github.bernasdzn.voltaic.content.creative.CreativeSourceBlockEntity;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.sound.SoundStreams;
import io.github.bernasdzn.voltaic.util.Placement;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The radio test document, played out on a real server: the layouts Bernas loads, placed as
 * cards on boards, wired to creative supplies, masts and earth stakes, and worked through
 * the same clicks a player makes. Run with {@code ./gradlew :mod:runGameTestServer}.
 */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RadioGameTests {
    private RadioGameTests() {}

    /** What each audio stream played over the last tick: key to RMS (of full volume). */
    static final Map<Long, Double> AUDIO = new ConcurrentHashMap<>();

    /** Everything each stream played, for writing out as WAV files to study. */
    static final Map<Long, java.io.ByteArrayOutputStream> RECORDED = new ConcurrentHashMap<>();

    static {
        SoundStreams.tap = (key, samples) -> {
            double s = 0;
            for (float x : samples) {
                s += x * x;
            }
            AUDIO.merge(key, Math.sqrt(s / samples.length), Math::max);
            var heard = RadioGameTests.HEARD.computeIfAbsent(key, k -> new ArrayList<>());
            synchronized (heard) {
                for (float x : samples) {
                    heard.add(x);
                }
            }
            var out = RECORDED.computeIfAbsent(key, k -> new java.io.ByteArrayOutputStream());
            synchronized (out) {
                for (float x : samples) {
                    int v = Math.round(Math.max(-1, Math.min(1, x)) * 32767);
                    out.write(v & 0xff);
                    out.write((v >> 8) & 0xff);
                }
            }
        };
    }

    /** What each stream played since it was last taken. */
    static final Map<Long, List<Float>> HEARD = new ConcurrentHashMap<>();

    /** What a stretch of a stream sounds like: loudness, and the pitch and clarity of any tone in it. */
    record Sound(double rms, double pitch, double tonal, int samples) {
        boolean whistle() {
            return tonal > 0.5 && pitch > 150 && pitch < 3000 && rms > 0.003;
        }

        @Override
        public String toString() {
            return String.format(Locale.ROOT, "rms %.3g, %s", rms,
                whistle() ? String.format(Locale.ROOT, "TONE %.0f Hz (%.2f)", pitch, tonal)
                    : String.format(Locale.ROOT, "noise (%.2f at %.0f Hz)", tonal, pitch));
        }
    }

    /** Takes what stream {@code key} played since the last take and listens to it. */
    static Sound listen(long key) {
        List<Float> heard = HEARD.get(key);
        float[] x;
        if (heard == null) {
            x = new float[0];
        } else {
            synchronized (heard) {
                x = new float[heard.size()];
                for (int i = 0; i < x.length; i++) {
                    x[i] = heard.get(i);
                }
                heard.clear();
            }
        }
        double e = 0;
        for (float v : x) {
            e += v * v;
        }
        double rms = x.length == 0 ? 0 : Math.sqrt(e / x.length);
        // normalised autocorrelation over 150 Hz to 2.7 kHz: a clear tone repeats itself
        // (past the first dip below zero, so smooth noise's short-lag likeness doesn't count)
        // (past the first dip below zero, so smooth noise's short-lag likeness doesn't count; the
        // shortest lag nearly as alike as the best is the pitch, not a multiple of its period)
        double[] r = new double[54];
        boolean dipped = false;
        double best = 0;
        for (int lag = 1; lag <= 53 && lag < x.length / 2; lag++) {
            double c = 0, a = 0, b = 0;
            for (int i = 0; i + lag < x.length; i++) {
                c += x[i] * x[i + lag];
                a += x[i] * x[i];
                b += x[i + lag] * x[i + lag];
            }
            double v = a > 0 && b > 0 ? c / Math.sqrt(a * b) : 0;
            dipped |= v < 0;
            if (dipped && lag >= 3) {
                r[lag] = v;
                best = Math.max(best, v);
            }
        }
        int bestLag = 0;
        for (int lag = 3; lag <= 53 && best > 0; lag++) {
            if (r[lag] >= 0.9 * best && r[lag] >= r[lag - 1] && (lag == 53 || r[lag] >= r[lag + 1])) {
                bestLag = lag;
                break;
            }
        }
        return new Sound(rms, bestLag == 0 ? 0 : 8000.0 / bestLag, best, x.length);
    }

    /** Writes what stream {@code key} played to {@code name}.wav in the run folder (8 kHz mono). */
    static void writeWav(long key, String name) {
        var out = RECORDED.remove(key);
        if (out == null) {
            return;
        }
        byte[] pcm = out.toByteArray();
        try (var f = new java.io.DataOutputStream(Files.newOutputStream(Path.of("radio-" + name + ".wav")))) {
            java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            b.put("RIFF".getBytes()).putInt(36 + pcm.length).put("WAVE".getBytes()).put("fmt ".getBytes())
                .putInt(16).putShort((short) 1).putShort((short) 1).putInt(8000).putInt(16000)
                .putShort((short) 2).putShort((short) 16).put("data".getBytes()).putInt(pcm.length);
            f.write(b.array());
            f.write(pcm);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static BoardDesign layout(String file) {
        String dir = System.getProperty("voltaic.layouts", "docs/layouts/radio");
        try {
            return BoardDesign.decode(Files.readString(Path.of(dir, file)).trim());
        } catch (IOException e) {
            throw new IllegalStateException("can't read layout " + file + " in " + dir, e);
        }
    }

    /** A station: a board with its card, masts, insulator and earth stake, all wired. */
    static final class Station {
        final GameTestHelper h;
        final BlockPos board; // absolute
        final BoardDesign design;
        final String name;

        Station(GameTestHelper h, String name, BoardDesign design, BlockPos rel, int mastHeight) {
            this(h, name, design, rel, VoltaicBlocks.CIRCUIT_BOARD.getDefaultState(), mastHeight);
        }

        /** A board placed as {@code state} (on a floor, or hung on a wall), without a mast. */
        Station(GameTestHelper h, String name, BoardDesign design, BlockPos rel, BlockState state) {
            this(h, name, design, rel, state, 0);
        }

        private Station(GameTestHelper h, String name, BoardDesign design, BlockPos rel, BlockState state, int mastHeight) {
            this.h = h;
            this.name = name;
            this.design = design;
            h.setBlock(rel, state);
            board = h.absolutePos(rel);
            TestCleanup.removeOnFinish(h, board);
            CircuitBoardBlockEntity be = (CircuitBoardBlockEntity) h.getLevel().getBlockEntity(board);
            be.setCard(CircuitCardItem.make(design));
            if (mastHeight > 0) {
                BlockPos mast = rel.offset(0, 0, 2);
                for (int y = 0; y < mastHeight; y++) {
                    h.setBlock(mast.above(y), VoltaicBlocks.AERIAL_MAST.getDefaultState());
                }
                h.setBlock(mast.above(mastHeight), VoltaicBlocks.AERIAL_INSULATOR.getDefaultState());
                wire(board, pin(BoardDesign.PinKind.AERIAL), h.absolutePos(mast.above(mastHeight)), 0);
            }
            if (mastHeight > 0) {
                BlockPos stake = rel.offset(0, 0, -2);
                // The stake is driven into three blocks of clay, about 20 ohms, as a station would be.
                for (int d = 1; d <= 3; d++) {
                    h.setBlock(stake.below(d), Blocks.CLAY.defaultBlockState());
                }
                h.setBlock(stake, VoltaicBlocks.EARTH_STAKE.getDefaultState());
                int earth = pin(BoardDesign.PinKind.EARTH);
                wire(board, earth >= 0 ? earth : pin(BoardDesign.PinKind.GND), h.absolutePos(stake), 0);
            }
        }

        int pin(BoardDesign.PinKind kind) {
            return pin(kind, -1);
        }

        int pin(BoardDesign.PinKind kind, int index) {
            for (int i = 0; i < design.pins().size(); i++) {
                BoardDesign.Pin p = design.pins().get(i);
                if (p.kind() == kind && (index < 0 || p.index() == index)) {
                    return i;
                }
            }
            return -1;
        }

        int part(BoardDesign.Kind kind) {
            for (int i = 0; i < design.parts().size(); i++) {
                if (design.parts().get(i).kind() == kind) {
                    return i;
                }
            }
            return -1;
        }

        /** A creative DC source of {@code volts} beside the board, + to {@code pin}, - to GND. */
        void supply(BlockPos rel, int pin, double volts) {
            h.setBlock(rel, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
            BlockPos abs = h.absolutePos(rel);
            CreativeSourceBlockEntity src = (CreativeSourceBlockEntity) h.getLevel().getBlockEntity(abs);
            CompoundTag s = src.settings().copy();
            s.putDouble("voltage", volts);
            src.applySettings(s);
            wire(abs, 0, board, pin);
            wire(abs, 1, board, pin(BoardDesign.PinKind.GND));
        }

        void wire(BlockPos a, int ta, BlockPos b, int tb) {
            LevelGrid grid = LevelGrid.get(h.getLevel());
            grid.ensureDevice(a, h.getLevel().getBlockState(a));
            grid.ensureDevice(b, h.getLevel().getBlockState(b));
            grid.connect(a, ta, b, tb, Wire.Gauge.LIGHT, Math.max(1, Math.sqrt(a.distSqr(b)) * 1.1));
        }

        CircuitBoardBlockEntity be() {
            return (CircuitBoardBlockEntity) h.getLevel().getBlockEntity(board);
        }

        BoardDevice device() {
            return LevelGrid.get(h.getLevel()).device(board) instanceof BoardDevice d ? d : null;
        }

        private int knob = -1, dragged;
        private long draggedAt;

        /**
         * Works part {@code index} as a player's hand does: presses a key, or drags a knob a little up,
         * or down if {@code player} sneaks. Called every few ticks it is one drag that gathers speed,
         * from 0.1 % at a time to 1.2 %: slow enough to hear a station's whistle as the dial passes it.
         */
        void click(Player player, int index) {
            if (design.parts().get(index).kind().isContinuousControl()) {
                long now = h.getTick();
                dragged = index == knob && now - draggedAt <= 6 ? dragged + 1 : 0;
                knob = index;
                draggedAt = now;
                BlockState at = h.getLevel().getBlockState(board);
                io.github.bernasdzn.voltaic.util.Dial d = ((io.github.bernasdzn.voltaic.util.Tunable) at.getBlock())
                    .dial(at, h.getLevel(), board, index);
                int by = Math.max(1, (int) Math.round(d.last() * (dragged < 5 ? 0.001 : dragged < 30 ? 0.004 : 0.012)));
                int to = Math.max(0, Math.min(d.last(), d.step() + (player.isShiftKeyDown() ? -by : by)));
                io.github.bernasdzn.voltaic.network.TunePayload.set(h.getLevel(), board, index, to);
                return;
            }
            BlockState state = h.getLevel().getBlockState(board);
            double[] c = CircuitBoardBlockEntity.controlCentre(design.parts().get(index));
            Vec3 hit = Placement.SURFACE_FLAT.pixel(state, c[0], 2, c[1]).add(Vec3.atLowerCornerOf(board));
            if (be().controlAt(hit) != index) {
                log(h, name + ": click on part " + index + " at " + hit + " finds control " + be().controlAt(hit));
            }
            BlockHitResult r = new BlockHitResult(hit, Direction.UP, board, false);
            var a = state.useItemOn(player.getMainHandItem(), h.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND, r);
            var b = state.useWithoutItem(h.getLevel(), player, r);
        }

        double audio(int part) {
            Double v = AUDIO.get(SoundStreams.key(board, part));
            return v == null ? 0 : v;
        }

        String report() {
            BoardDevice d = device();
            if (d == null) {
                return name + ": NO DEVICE";
            }
            StringBuilder sb = new StringBuilder(name);
            sb.append(d.burnt() ? " BURNT (" + d.burnCause() + ")" : "").append(d.running() ? "" : " NOT-RUNNING ")
                .append(d.board().problems().isEmpty() ? "" : " problems=" + d.board().problems());
            var entry = LevelGrid.get(h.getLevel()).boardEntry(d);
            var adv = entry == null ? null : entry.lastAdvance();
            sb.append(String.format(Locale.ROOT, " rt=%.2f (%d steps, %d fails, %.1f ms) f=%.6g carrier=%.3g",
                entry == null ? -1 : entry.realtimeFactor(), adv == null ? 0 : adv.steps(), adv == null ? 0 : adv.failures(),
                entry == null ? 0 : entry.lastNanos() / 1e6, d.board().naturalFrequency(), d.board().largestCarrier()));
            sb.append(' ').append(d.board().startupReport());
            for (int i = 0; i < design.pins().size(); i++) {
                sb.append(String.format(Locale.ROOT, " %s=%.3gV", design.pins().get(i).label(), d.pinVoltage(i)));
            }
            int aerial = pin(BoardDesign.PinKind.AERIAL);
            if (aerial >= 0) {
                sb.append(String.format(Locale.ROOT, " emf=%.3g", d.aerialEmf(aerial)));
                var scan = io.github.bernasdzn.voltaic.content.radio.AerialScan.scan(h.getLevel(), board, d.design(), aerial);
                sb.append(" aerial=").append(scan.geometry() == null ? "none" : "wire")
                    .append(" at ").append(board.toShortString());
            }
            float[] ind = d.indicators();
            for (int i = 0; i < design.parts().size(); i++) {
                BoardDesign.Kind k = design.parts().get(i).kind();
                int made = d.board().partIndexAt(k, design.parts().get(i).x(), design.parts().get(i).y());
                if (k == BoardDesign.Kind.WIRE || made < 0) {
                    continue;
                }
                boolean failed = d.board().partFailed(made);
                boolean shows = 2 * made + 1 < ind.length && (ind[2 * made] != 0 || ind[2 * made + 1] != 0);
                if (failed || shows || k == BoardDesign.Kind.HEADPHONES || k == BoardDesign.Kind.SPEAKER) {
                    sb.append(' ').append(k.name());
                    if (failed) {
                        sb.append("(FAILED)");
                    }
                    if (shows) {
                        sb.append(String.format(Locale.ROOT, "[%.3g,%.3g]", ind[2 * made], ind[2 * made + 1]));
                    }
                    if (k == BoardDesign.Kind.HEADPHONES || k == BoardDesign.Kind.SPEAKER) {
                        sb.append(String.format(Locale.ROOT, "{audio %.3g}", audio(i)));
                    }
                }
            }
            return sb.toString();
        }
    }

    static Player player(GameTestHelper h, boolean sneaking) {
        Player p = h.makeMockPlayer(GameType.CREATIVE);
        p.setShiftKeyDown(sneaking);
        return p;
    }

    /** Whether {@code name} is left out by -Dvoltaic.gametests=a,b (it then passes at once). */
    static boolean skip(GameTestHelper h, String name) {
        String only = System.getProperty("voltaic.gametests", "");
        if (only.isEmpty() || java.util.Arrays.asList(only.split(",")).contains(name)) {
            return false;
        }
        h.succeed();
        return true;
    }

    static void log(GameTestHelper h, String s) {
        System.out.println("[radio-test t=" + h.getTick() + "] " + s);
    }

    /** Runs {@code each} every tick and logs the stations every {@code every} ticks. */
    static void watch(GameTestHelper h, int every, List<Station> stations) {
        h.onEachTick(() -> {
            if (h.getTick() % every == 0) {
                for (Station s : stations) {
                    log(h, s.report());
                }
                AUDIO.clear();
            }
        });
    }

    // ---- test 5: the valve sets side by side ---------------------------------------------

    /**
     * Both valve sets on masts four blocks apart, the key held for a minute while the
     * receiver's reaction is turned up: nothing burns and both keep up with the game.
     */
    // Each test with a transmitter runs in a batch of its own: the radio field is the whole
    // world's, so stations of tests running side by side hear each other (a crystal set heard
    // the valve transmitter of the test beside it at every dial setting, its key up or down).
    @GameTest(template = "radio_field", timeoutTicks = 1600, batch = "radio-valveNeighbours")
    public static void valveNeighbours(GameTestHelper h) {
        if (skip(h, "valveNeighbours")) {
            return;
        }
        Station tx = new Station(h, "valve-tx", layout("valve_morse_transmitter.pcb"), new BlockPos(4, 1, 4), 10);
        tx.supply(new BlockPos(2, 1, 4), tx.pin(BoardDesign.PinKind.VCC, 1), 90);
        tx.supply(new BlockPos(6, 1, 4), tx.pin(BoardDesign.PinKind.VCC, 2), 6.3);
        BlockPos rxAt = new BlockPos(Integer.getInteger("voltaic.neighbourGap", 4) + 4, 1, 4);
        Station rx = new Station(h, "one-valve-rx", layout("one_valve_receiver.pcb"), rxAt, 10);
        rx.supply(rxAt.offset(0, 0, 4), rx.pin(BoardDesign.PinKind.VCC, 1), 22.5);
        rx.supply(rxAt.offset(2, 0, 0), rx.pin(BoardDesign.PinKind.VCC, 2), 6.3);
        watch(h, 50, List.of(tx, rx));
        Player hand = player(h, false);
        int key = tx.part(BoardDesign.Kind.KEY), coupler = rx.part(BoardDesign.Kind.COUPLER);
        double[] slowest = {9, 9};
        h.onEachTick(() -> {
            long t = h.getTick();
            if (t >= 60 && t % 4 == 0) {
                tx.click(hand, key);
            }
            if (t >= 600 && t % 20 == 0) {
                rx.click(hand, coupler);
            }
            if (t >= 200) {
                var a = LevelGrid.get(h.getLevel()).boardEntry(tx.device());
                var b = LevelGrid.get(h.getLevel()).boardEntry(rx.device());
                slowest[0] = Math.min(slowest[0], a == null ? 0 : a.realtimeFactor());
                slowest[1] = Math.min(slowest[1], b == null ? 0 : b.realtimeFactor());
            }
            if (t == 1500) {
                String r = tx.report() + " | " + rx.report();
                log(h, String.format(Locale.ROOT, "neighbours: slowest rt %.2f / %.2f, coupler %.3f", slowest[0],
                    slowest[1], rx.be().control(coupler)));
                if (r.contains("FAILED") || r.contains("BURNT")) {
                    h.fail("a valve burnt: " + r);
                } else {
                    h.succeed();
                }
            }
        });
    }

    // ---- test 6: the one-valve set through the amplifier to a horn ------------------------

    /** Sets knob {@code index} of the station's design straight on its board (the test's hand). */
    static void turn(Station s, int index, double value) {
        BoardDesign.Part p = s.design.parts().get(index);
        BoardDevice d = s.device();
        int made = d.board().partIndexAt(p.kind(), p.x(), p.y());
        d.setControl(made, value);
    }

    /**
     * The valve transmitter keyed 60 blocks off; the one-valve set's line out wired to the
     * audio amplifier board and that to a horn speaker. The set is brought just into
     * oscillation and tuned to a whistle: the horn sounds it, and falls quiet with the key up.
     */
    /**
     * The loop receiver layout 40 blocks from the keyed valve transmitter, the loop aerial
     * block beside it side-on to the transmitter: the set's reaction up to oscillation and
     * its dial onto a whistle, then the loop's own capacitor swept for the loudest.
     */
    @GameTest(template = "radio_field", timeoutTicks = 2400, batch = "radio-loopReceiver")
    public static void loopReceiver(GameTestHelper h) {
        if (skip(h, "loopReceiver")) {
            return;
        }
        Station tx = new Station(h, "valve-tx", layout("valve_morse_transmitter.pcb"), new BlockPos(4, 1, 4), 10);
        tx.supply(new BlockPos(2, 1, 4), tx.pin(BoardDesign.PinKind.VCC, 1), 90);
        tx.supply(new BlockPos(6, 1, 4), tx.pin(BoardDesign.PinKind.VCC, 2), 6.3);
        BlockPos rxAt = new BlockPos(Integer.getInteger("voltaic.loopDistance", 40) + 4, 1, 4);
        Station rx = new Station(h, "loop-rx", layout("loop_receiver.pcb"), rxAt, 0);
        rx.supply(rxAt.offset(-2, 0, 0), rx.pin(BoardDesign.PinKind.VCC, 1), 22.5);
        rx.supply(rxAt.offset(2, 0, 0), rx.pin(BoardDesign.PinKind.VCC, 2), 6.3);
        h.setBlock(rxAt.offset(0, 0, 2), VoltaicBlocks.LOOP_AERIAL.getDefaultState());
        BlockPos loopAt = h.absolutePos(rxAt.offset(0, 0, 2));
        rx.wire(loopAt, 0, rx.board, rx.pin(BoardDesign.PinKind.AERIAL));
        rx.wire(loopAt, 1, rx.board, rx.pin(BoardDesign.PinKind.EARTH));
        watch(h, 200, List.of(tx, rx));
        Player hand = player(h, false);
        int key = tx.part(BoardDesign.Kind.KEY), coupler = rx.part(BoardDesign.Kind.COUPLER),
            dialPart = rx.part(BoardDesign.Kind.VARCAP), loopTune = -1;
        for (int i = 0; i < rx.design.parts().size(); i++) {
            if (rx.design.parts().get(i).kind() == BoardDesign.Kind.VARCAP) {
                loopTune = i;
            }
        }
        int tune = loopTune;
        long phones = SoundStreams.key(rx.board, rx.part(BoardDesign.Kind.HEADPHONES));
        int[] phase = {0};
        double[] reaction = {0}, dial = {0.5}, loop = {0.0}, best = {0, -1};
        long[] mark = {0};
        StringBuilder sweep = new StringBuilder();
        h.onEachTick(() -> {
            long t = h.getTick();
            if (t < 100 || t % 4 != 0) {
                return;
            }
            if (phase[0] <= 4) {
                tx.click(hand, key); // held down
            }
            BoardDevice r = rx.device();
            switch (phase[0]) {
                case 0 -> {
                    if (t >= 200) {
                        turn(rx, dialPart, dial[0]);
                        turn(rx, coupler, 0);
                        turn(rx, tune, 0.5);
                        mark[0] = t;
                        phase[0] = 1;
                    }
                }
                case 1 -> {
                    if (t - mark[0] >= 12) {
                        mark[0] = t;
                        if (r.board().largestCarrier() > 0.2) {
                            log(h, String.format(Locale.ROOT, "oscillates at reaction %.2f", reaction[0]));
                            phase[0] = 2;
                        } else {
                            reaction[0] += 0.01;
                            turn(rx, coupler, reaction[0]);
                        }
                    }
                }
                case 2 -> {
                    if (t - mark[0] >= 8) {
                        mark[0] = t;
                        double fTx = tx.device().board().carrierBand().frequency();
                        double fRx = r.board().carrierBand().frequency();
                        double miss = fRx - (fTx + 800);
                        if (r.board().largestCarrier() > 0.5 && Math.abs(miss) < 200) {
                            log(h, String.format(Locale.ROOT, "tuned: dial %.4f, beat %.0f Hz", dial[0], fRx - fTx));
                            turn(rx, tune, loop[0]);
                            listen(phones);
                            phase[0] = 3;
                        } else {
                            dial[0] = Math.max(0, Math.min(1, dial[0] + Math.signum(miss) * Math.min(0.05, Math.abs(miss) / fRx)));
                            turn(rx, dialPart, dial[0]);
                        }
                    }
                }
                case 3 -> {
                    // the loop's capacitor from 0 to 100 % in 2 % steps, listening at each
                    if (t - mark[0] == 4) {
                        listen(phones);
                    } else if (t - mark[0] >= 12) {
                        mark[0] = t;
                        Sound s = listen(phones);
                        sweep.append(String.format(Locale.ROOT, " %.2f:%.3g", loop[0], s.rms()));
                        if (s.whistle() && s.rms() > best[0]) {
                            best[0] = s.rms();
                            best[1] = loop[0];
                        }
                        loop[0] += 0.02;
                        if (loop[0] > 1.0001) {
                            log(h, "loop sweep (setting:rms)" + sweep);
                            log(h, String.format(Locale.ROOT, "loudest whistle %.3g at loop %.2f", best[0], best[1]));
                            if (best[1] < 0) {
                                h.fail("no whistle anywhere on the loop's capacitor");
                                phase[0] = 9;
                                return;
                            }
                            turn(rx, tune, best[1]);
                            phase[0] = 4;
                        } else {
                            turn(rx, tune, loop[0]);
                        }
                    }
                }
                case 4 -> {
                    if (t - mark[0] == 24) {
                        listen(phones);
                    } else if (t - mark[0] >= 64) {
                        Sound down = listen(phones);
                        log(h, "phones at the best loop setting, key down: " + down);
                        mark[0] = t;
                        phase[0] = down.whistle() ? 5 : 9;
                        if (!down.whistle()) {
                            h.fail("no whistle at the best loop setting: " + down);
                        }
                    }
                }
                case 5 -> {
                    if (t - mark[0] == 24) {
                        listen(phones);
                    } else if (t - mark[0] >= 64) {
                        Sound up = listen(phones);
                        log(h, "key up: " + up);
                        phase[0] = 9;
                        h.succeed();
                    }
                }
                default -> { }
            }
        });
    }

    /** The amplifier alone on its supply, driving the horn: it must not burn. */
    @GameTest(template = "radio_field", timeoutTicks = 400)
    public static void ampAlone(GameTestHelper h) {
        if (skip(h, "ampAlone")) {
            return;
        }
        BlockPos ampAt = new BlockPos(10, 1, 4);
        Station amp = new Station(h, "amp", layout("audio_amplifier.pcb"), ampAt, 0);
        amp.supply(ampAt.offset(2, 0, 0), amp.pin(BoardDesign.PinKind.VCC, 1), 12);
        BlockPos hornRel = ampAt.offset(0, 0, 3);
        h.setBlock(hornRel, VoltaicBlocks.HORN_SPEAKER.getDefaultState());
        BlockPos horn = h.absolutePos(hornRel);
        amp.wire(amp.board, amp.pin(BoardDesign.PinKind.OUT), horn, 0);
        amp.wire(horn, 1, amp.board, amp.pin(BoardDesign.PinKind.GND));
        h.onEachTick(() -> {
            long t = h.getTick();
            if (t < 60 || t % 20 == 0) {
                int o = amp.pin(BoardDesign.PinKind.OUT);
                double[] e = amp.device().exchangeOf(o);
                log(h, String.format(Locale.ROOT, "amp OUT grid %.3g V, board-side %.3g V, Thevenin %.3g V / %.3g ohm, grid %.3g ohm, mid %.3g; %s",
                    amp.device().pinVoltage(o), amp.device().board().probe(15, 7), e[0], e[1], e[2],
                    amp.device().board().probe(12, 7), amp.report()));
            }
            if (t == 300) {
                if (amp.device().burnt()) {
                    h.fail("the amplifier burnt: " + amp.device().burnCause());
                } else {
                    h.succeed();
                }
            }
        });
    }

    @GameTest(template = "radio_field", timeoutTicks = 2400, batch = "radio-ampChain")
    public static void ampChain(GameTestHelper h) {
        if (skip(h, "ampChain")) {
            return;
        }
        Station tx = new Station(h, "valve-tx", layout("valve_morse_transmitter.pcb"), new BlockPos(4, 1, 4), 10);
        tx.supply(new BlockPos(2, 1, 4), tx.pin(BoardDesign.PinKind.VCC, 1), 90);
        tx.supply(new BlockPos(6, 1, 4), tx.pin(BoardDesign.PinKind.VCC, 2), 6.3);
        BlockPos rxAt = new BlockPos(64, 1, 4);
        Station rx = new Station(h, "one-valve-rx", layout("one_valve_receiver.pcb"), rxAt, 10);
        rx.supply(rxAt.offset(-2, 0, 0), rx.pin(BoardDesign.PinKind.VCC, 1), 22.5);
        rx.supply(rxAt.offset(2, 0, 0), rx.pin(BoardDesign.PinKind.VCC, 2), 6.3);
        BlockPos ampAt = new BlockPos(70, 1, 4);
        Station amp = new Station(h, "amp", layout("audio_amplifier.pcb"), ampAt, 0);
        amp.supply(ampAt.offset(2, 0, 0), amp.pin(BoardDesign.PinKind.VCC, 1), 12);
        BlockPos hornRel = ampAt.offset(0, 0, 3);
        h.setBlock(hornRel, VoltaicBlocks.HORN_SPEAKER.getDefaultState());
        BlockPos horn = h.absolutePos(hornRel);
        rx.wire(rx.board, rx.pin(BoardDesign.PinKind.OUT), amp.board, amp.pin(BoardDesign.PinKind.IN));
        rx.wire(rx.board, rx.pin(BoardDesign.PinKind.GND), amp.board, amp.pin(BoardDesign.PinKind.GND));
        amp.wire(amp.board, amp.pin(BoardDesign.PinKind.OUT), horn, 0);
        amp.wire(horn, 1, amp.board, amp.pin(BoardDesign.PinKind.GND));
        watch(h, 100, List.of(tx, rx, amp));
        Player hand = player(h, false);
        int key = tx.part(BoardDesign.Kind.KEY), coupler = rx.part(BoardDesign.Kind.COUPLER),
            varcap = rx.part(BoardDesign.Kind.VARCAP), volume = amp.part(BoardDesign.Kind.POT);
        long hornKey = SoundStreams.key(horn, 0);
        int[] phase = {0};
        double[] reaction = {0}, dial = {0.5};
        long[] mark = {0};
        Sound[] down = {null};
        h.onEachTick(() -> {
            long t = h.getTick();
            if (t < 100 || t % 4 != 0 || phase[0] >= 9) {
                return;
            }
            if (phase[0] <= 3) {
                tx.click(hand, key); // held down
            }
            BoardDevice r = rx.device();
            switch (phase[0]) {
                case 0 -> {
                    // warm up, volume full, the set's dial at half and its reaction off
                    if (t >= 200) {
                        turn(amp, volume, 1);
                        turn(rx, varcap, dial[0]);
                        turn(rx, coupler, 0);
                        mark[0] = t;
                        phase[0] = 1;
                    }
                }
                case 1 -> {
                    // the reaction up a step at a time until the set breaks into oscillation
                    if (t - mark[0] >= 12) {
                        mark[0] = t;
                        if (r.board().largestCarrier() > 0.2) {
                            log(h, String.format(Locale.ROOT, "oscillates at reaction %.2f", reaction[0]));
                            phase[0] = 2;
                        } else {
                            reaction[0] += 0.01;
                            turn(rx, coupler, reaction[0]);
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
                            log(h, String.format(Locale.ROOT, "tuned: dial %.4f, beat %.0f Hz", dial[0], fRx - fTx));
                            listen(hornKey);
                            phase[0] = 3;
                        } else {
                            dial[0] = Math.max(0, Math.min(1, dial[0] + Math.signum(miss) * Math.min(0.05, Math.abs(miss) / fRx)));
                            turn(rx, varcap, dial[0]);
                        }
                    }
                }
                case 3 -> {
                    // listen to the horn for two seconds, then let go of the key
                    if (t - mark[0] == 12) {
                        listen(hornKey);
                    } else if (t - mark[0] >= 52) {
                        down[0] = listen(hornKey);
                        double beat = r.board().carrierBand().frequency() - tx.device().board().carrierBand().frequency();
                        log(h, String.format(Locale.ROOT, "horn, key down: %s (beat %.0f Hz)", down[0], beat));
                        mark[0] = t;
                        phase[0] = 4;
                    }
                }
                case 4 -> {
                    if (t - mark[0] == 24) {
                        listen(hornKey);
                    } else if (t - mark[0] >= 64) {
                        Sound up = listen(hornKey);
                        log(h, "horn, key up: " + up + " | " + amp.report());
                        writeWav(hornKey, "amp-horn");
                        phase[0] = 9;
                        if (!down[0].whistle()) {
                            h.fail("no whistle from the horn: " + down[0]);
                        } else if (up.rms() > down[0].rms() / 5) {
                            h.fail("the horn doesn't fall quiet with the key up: " + up);
                        } else {
                            h.succeed();
                        }
                    }
                }
                default -> {}
            }
        });
    }

    // ---- test 3: valve transmitter and one-valve receiver --------------------------------

    @GameTest(template = "radio_field", timeoutTicks = 2400, batch = "radio-valveLink")
    public static void valveLink(GameTestHelper h) {
        if (!skip(h, "valveLink")) {
            valveLink(h, false);
        }
    }

    /**
     * Test 4: a loop aerial on the one-valve receiver, 40 blocks east of the keyed valve
     * transmitter, turned through half a circle: what it picks up should fall away when its
     * face points at the transmitter (west). (A one-block loop of four turns picks up about
     * a hundredth of what a mast does, too little for the one-valve set to whistle on.)
     */
    @GameTest(template = "radio_field", timeoutTicks = 3600, batch = "radio-loopAerial")
    public static void loopAerial(GameTestHelper h) {
        if (!skip(h, "loopAerial")) {
            valveLink(h, true);
        }
    }

    static void valveLink(GameTestHelper h, boolean loop) {
        Station tx = new Station(h, "valve-tx", layout("valve_morse_transmitter.pcb"), new BlockPos(4, 1, 4), 10);
        tx.supply(new BlockPos(2, 1, 4), tx.pin(BoardDesign.PinKind.VCC, 1), 90);
        tx.supply(new BlockPos(6, 1, 4), tx.pin(BoardDesign.PinKind.VCC, 2), 6.3);
        BlockPos rxAt = loop ? new BlockPos(44, 1, 4) : new BlockPos(64, 1, 4);
        Station rx = new Station(h, loop ? "loop-rx" : "one-valve-rx", layout("one_valve_receiver.pcb"), rxAt,
            loop ? 0 : 10);
        BlockPos loopAt = h.absolutePos(rxAt.offset(0, 0, 2));
        if (loop) {
            h.setBlock(rxAt.offset(0, 0, 2), VoltaicBlocks.LOOP_AERIAL.getDefaultState());
            rx.wire(loopAt, 0, rx.board, rx.pin(BoardDesign.PinKind.AERIAL));
            rx.wire(loopAt, 1, rx.board, rx.pin(BoardDesign.PinKind.EARTH));
        }
        int[] bearing = {0};
        double[] byBearing = new double[13];
        double[] emfSum = {0, 0};
        rx.supply(rxAt.offset(-2, 0, 0), rx.pin(BoardDesign.PinKind.VCC, 1), 22.5);
        rx.supply(rxAt.offset(2, 0, 0), rx.pin(BoardDesign.PinKind.VCC, 2), 6.3);
        watch(h, 100, List.of(tx, rx));
        Player hand = player(h, false), sneak = player(h, true);
        int key = tx.part(BoardDesign.Kind.KEY), coupler = rx.part(BoardDesign.Kind.COUPLER),
            varcap = rx.part(BoardDesign.Kind.VARCAP);
        long phones = SoundStreams.key(rx.board, rx.part(BoardDesign.Kind.HEADPHONES));
        // the operator: warms up, holds the reaction down to 6 %, then holds the key while
        // sweeping the dial from the middle down to 30 % and up to 70 %, listening
        int[] phase = {0};
        double[] bestDial = {-1, 0};
        long[] mark = {0};
        h.onEachTick(() -> {
            long t = h.getTick();
            if (t < 100 || t % 4 != 0) {
                return;
            }
            if (phase[0] >= 2 && phase[0] <= 5 || phase[0] == 20 || phase[0] == 30 || loop && t >= 200) {
                tx.click(hand, key); // held down
            }
            switch (phase[0]) {
                case 0 -> {
                    if (loop) {
                        // the loop test: the set kept below oscillation (its own carrier would
                        // take the band) and tuned onto the transmitter, then the loop turned
                        if (t < 200) {
                            return;
                        }
                        if (rx.be().control(coupler) > 0.0005) {
                            rx.click(sneak, coupler);
                            return;
                        }
                        double fTx = tx.device().board().carrierBand().frequency();
                        double fRx = rx.device().board().naturalFrequency();
                        if (Math.abs(fRx - fTx) > 600) {
                            if (t - mark[0] >= 8) {
                                log(h, String.format(Locale.ROOT, "loop set at %.6g Hz, transmitter %.6g Hz", fRx, fTx));
                                rx.click(fRx > fTx ? hand : sneak, varcap);
                                mark[0] = t;
                            }
                            return;
                        }
                        log(h, String.format(Locale.ROOT, "loop set tuned to %.6g Hz, transmitter %.6g Hz", fRx, fTx));
                        mark[0] = t;
                        phase[0] = 30;
                        return;
                    }
                    // reaction down until the set stops oscillating (the plop, then quiet)
                    if (rx.device().board().largestCarrier() > 0.2) {
                        rx.click(sneak, coupler);
                    } else {
                        log(h, "stops oscillating at reaction " + rx.be().control(coupler));
                        mark[0] = t;
                        phase[0] = 1;
                    }
                }
                case 1 -> {
                    // then tap it back up until it just breaks into oscillation
                    if (t - mark[0] < 12) {
                        return;
                    }
                    mark[0] = t;
                    if (rx.device().board().largestCarrier() < 0.2) {
                        rx.click(hand, coupler);
                    } else {
                        log(h, "oscillates again at reaction " + rx.be().control(coupler) + " ("
                            + rx.device().board().largestCarrier() + " V); key down, stepping");
                        listen(phones);
                        mark[0] = t;
                        phase[0] = 20;
                    }
                }
                case 20 -> {
                    // a tap at a time, listening two seconds at each
                    long since = t - mark[0];
                    if (since == 8) {
                        listen(phones);
                    } else if (since >= 40) {
                        Sound s = listen(phones);
                        double dial = rx.be().control(varcap);
                        log(h, String.format(Locale.ROOT, "held at dial %.1f%%: %s (rx %.6g Hz, %.3g V)",
                            dial * 100, s, rx.device().board().naturalFrequency(), rx.device().board().largestCarrier()));
                        if (s.whistle() && s.rms > bestDial[1]) {
                            bestDial[0] = dial;
                            bestDial[1] = s.rms;
                        }
                        mark[0] = t;
                        if (dial < 0.4935) {
                            phase[0] = bestDial[0] < 0 ? 9 : 4;
                        } else {
                            rx.click(sneak, varcap);
                        }
                    }
                }
                case 2, 3 -> {
                    Sound s = listen(phones);
                    double dial = rx.be().control(varcap);
                    log(h, String.format(Locale.ROOT, "dial %.1f%%: %s (rx %.6g Hz, %.3g V; tx %.3g V)", dial * 100, s,
                        rx.device().board().naturalFrequency(), rx.device().board().largestCarrier(),
                        tx.device().board().largestCarrier()));
                    if (s.whistle() && s.rms > bestDial[1]) {
                        bestDial[0] = dial;
                        bestDial[1] = s.rms;
                    }
                    if (phase[0] == 2 && dial > 0.3) {
                        rx.click(sneak, varcap);
                    } else if (dial < 0.7) {
                        phase[0] = 3;
                        rx.click(hand, varcap);
                    } else {
                        phase[0] = bestDial[0] < 0 ? 9 : 4;
                    }
                }
                case 4 -> {
                    // tap back to where it whistled loudest
                    double dial = rx.be().control(varcap);
                    if (Math.abs(dial - bestDial[0]) > 0.0015) {
                        if (t - mark[0] > 8) {
                            rx.click(dial > bestDial[0] ? sneak : hand, varcap);
                            mark[0] = t;
                        }
                    } else {
                        listen(phones);
                        mark[0] = t;
                        phase[0] = 5;
                    }
                }
                case 5 -> {
                    if (t - mark[0] == 8) {
                        listen(phones);
                    }
                    if (t - mark[0] >= 40) {
                        Sound down = listen(phones);
                        log(h, "tuned to " + rx.be().control(varcap) + ", key down: " + down);
                        bestDial[1] = down.rms;
                        mark[0] = t;
                        phase[0] = loop ? 30 : 6;
                    }
                }
                case 30 -> {
                    // turn the loop 15 degrees at a time through half a circle, listening at each
                    var frame = (io.github.bernasdzn.voltaic.content.radio.LoopAerialBlockEntity) h.getLevel()
                        .getBlockEntity(loopAt);
                    long since = t - mark[0];
                    if (since >= 12 && since < 44) {
                        emfSum[0] += rx.device().aerialEmf(rx.pin(BoardDesign.PinKind.AERIAL));
                        emfSum[1]++;
                    } else if (since >= 44) {
                        double emf = emfSum[0] / Math.max(1, emfSum[1]);
                        emfSum[0] = emfSum[1] = 0;
                        byBearing[bearing[0]] = emf;
                        var txg = io.github.bernasdzn.voltaic.content.radio.AerialScan.scan(h.getLevel(), tx.board,
                            tx.design, tx.pin(BoardDesign.PinKind.AERIAL)).geometry();
                        var rxg = io.github.bernasdzn.voltaic.content.radio.AerialScan.scan(h.getLevel(), rx.board,
                            rx.design, rx.pin(BoardDesign.PinKind.AERIAL)).geometry();
                        double[] zm = io.github.bernasdzn.voltaic.solver.rf.AerialGeometry.mutual(txg, rxg, 620e3);
                        log(h, String.format(Locale.ROOT, "loop bearing %d: emf %.3g V; mutual %.3g ohm, loop %s",
                            frame.bearing(), emf, Math.hypot(zm[0], zm[1]), rxg.isLoop()));
                        mark[0] = t;
                        if (++bearing[0] < byBearing.length) {
                            frame.setBearing(frame.bearing() + 15);
                        } else {
                            double lo = Double.MAX_VALUE, hi = 0;
                            int null_ = 0;
                            for (int b = 0; b < byBearing.length; b++) {
                                if (byBearing[b] < lo) {
                                    lo = byBearing[b];
                                    null_ = 15 * b;
                                }
                                hi = Math.max(hi, byBearing[b]);
                            }
                            log(h, String.format(Locale.ROOT, "loop: strongest %.3g V, faintest %.3g V at bearing %d", hi, lo, null_));
                            phase[0] = 11;
                            if (hi <= 0) {
                                h.fail("the loop picks up nothing");
                            } else if (lo > hi / 4 || Math.abs(null_ - 90) > 30) {
                                h.fail("no null towards the transmitter (west, bearing 90): faintest " + lo
                                    + " at " + null_ + ", loudest " + hi);
                            } else {
                                // (listening on it is another matter: on the one-valve set the
                                // loop's few tens of microvolts come out as hiss, not a whistle)
                                h.succeed();
                            }
                        }
                    }
                }
                case 6 -> {
                    if (t - mark[0] == 24) {
                        listen(phones); // let the key's click and the last of it die away
                    }
                    if (t - mark[0] >= 64) {
                        Sound up = listen(phones);
                        log(h, "key up: " + up);
                        phase[0] = up.rms < bestDial[1] / 5 ? 10 : 8;
                    }
                }
                default -> {}
            }
            if (phase[0] == 8) {
                writeWav(phones, "one-valve-rx");
                h.fail("the whistle doesn't stop with the key up");
            }
            if (phase[0] == 9) {
                writeWav(phones, "one-valve-rx");
                h.fail("no whistle near the transmitter's dial setting");
            }
            if (phase[0] == 10) {
                phase[0] = 11;
                writeWav(phones, "one-valve-rx");
                h.succeed();
            }
        });
    }

    // ---- tests 1 and 2: spark transmitter, crystal set and coherer -----------------------

    /** Holds a knob through {@code from}..{@code to} and back to the best of {@code score}, one step at a time. */
    static final class Sweep {
        final Station st;
        final int part;
        final double from, to;
        final java.util.function.DoubleSupplier score;
        final String label;
        int phase; // 0 to the start, 1 sweeping, 2 to the best, 3 done
        double best = -1, bestScore = -1;
        long last;

        Sweep(Station st, int part, double from, double to, String label, java.util.function.DoubleSupplier score) {
            this.st = st;
            this.part = part;
            this.from = from;
            this.to = to;
            this.label = label;
            this.score = score;
        }

        boolean done() {
            return phase == 3;
        }

        /** One use repeat (call every 4 ticks while held). */
        void step(Player hand, Player sneak) {
            double at = st.be().control(part);
            switch (phase) {
                case 0 -> {
                    // held while far (it speeds up the longer it's held), single taps when close
                    if (Math.abs(at - from) <= 0.003) {
                        phase = 1;
                        score.getAsDouble(); // whatever built up on the way is not this setting's
                    } else if (Math.abs(at - from) > 0.03 || st.h.getTick() - last >= 8) {
                        last = st.h.getTick();
                        st.click(at > from ? sneak : hand, part);
                    }
                }
                case 1 -> {
                    double s = score.getAsDouble();
                    log(st.h, String.format(Locale.ROOT, "%s %.1f%%: %.4g", label, at * 100, s));
                    if (s > bestScore) {
                        bestScore = s;
                        best = at;
                    }
                    if (at >= to - 1e-9) {
                        phase = 2;
                    } else {
                        st.click(hand, part);
                    }
                }
                case 2 -> {
                    // taps back to the best, a pause between them so the knob doesn't run on
                    if (Math.abs(at - best) <= 0.0015) {
                        log(st.h, String.format(Locale.ROOT, "%s set to %.1f%% (best %.4g)", label, at * 100, bestScore));
                        phase = 3;
                    } else if (st.h.getTick() - last >= 8) {
                        last = st.h.getTick();
                        if (Math.abs(at - best) > 0.02) {
                            // far: hold it (repeats every 4 ticks) until close
                            last = 0;
                        }
                        st.click(at > best ? sneak : hand, part);
                    }
                }
                default -> {}
            }
        }
    }

    @GameTest(template = "radio_field", timeoutTicks = 4000, batch = "radio-sparkLink")
    public static void sparkLink(GameTestHelper h) {
        if (skip(h, "sparkLink")) {
            return;
        }
        Station tx = new Station(h, "spark-tx", layout("spark_transmitter.pcb"), new BlockPos(4, 1, 4), 10);
        tx.supply(new BlockPos(2, 1, 4), tx.pin(BoardDesign.PinKind.VCC), 900);
        Station xtal = new Station(h, "crystal-set", layout("crystal_set.pcb"), new BlockPos(34, 1, 4), 10);
        Station coh = new Station(h, "coherer-rx", layout("coherer_receiver.pcb"), new BlockPos(54, 1, 4), 10);
        coh.supply(new BlockPos(52, 1, 4), coh.pin(BoardDesign.PinKind.VCC), 6);
        watch(h, 100, List.of(tx, xtal, coh));
        Player hand = player(h, false), sneak = player(h, true);
        int key = tx.part(BoardDesign.Kind.KEY), ammeter = tx.part(BoardDesign.Kind.RF_AMMETER),
            gap = tx.part(BoardDesign.Kind.SPARK_GAP), coherer = coh.part(BoardDesign.Kind.COHERER);
        long phones = SoundStreams.key(xtal.board, xtal.part(BoardDesign.Kind.HEADPHONES));
        Sweep coil = new Sweep(tx, tx.part(BoardDesign.Kind.COIL), 0.0, 1.0, "loading coil",
            () -> tx.be().indicator(ammeter, 0));
        Sweep dial = new Sweep(xtal, xtal.part(BoardDesign.Kind.VARCAP), 0.2, 0.8, "crystal dial",
            () -> listen(phones).rms);
        // the coherer's hammer flicks in and out between samples: score the taps seen each tick
        double[] taps = {0};
        Sweep cohDial = new Sweep(coh, coh.part(BoardDesign.Kind.VARCAP), 0.2, 0.8, "coherer dial", () -> {
            double t = taps[0];
            taps[0] = 0;
            return t;
        });
        int[] phase = {0};
        long[] mark = {0};
        double[] seen = new double[4];
        h.onEachTick(() -> {
            long t = h.getTick();
            taps[0] += coh.be().indicator(coherer, 0) + coh.be().indicator(coherer, 1);
            if (t < 100 && coh.be().indicator(coherer, 0) + coh.be().indicator(coherer, 1) > 0) {
                log(h, "key up, the coherer shows " + coh.be().indicator(coherer, 0) + " / "
                    + coh.be().indicator(coherer, 1) + "; " + coh.report());
            }
            if (t >= 60 && t < 100) {
                // key up, once the boards have settled (a coherer answers any click, the
                // board's own start-up too, and knocks itself loose): nothing should tap
                seen[0] = Math.max(seen[0], coh.be().indicator(coherer, 0) + coh.be().indicator(coherer, 1));
            }
            if (t < 100 || t % 4 != 0) {
                return;
            }
            if (phase[0] < 4) {
                tx.click(hand, key); // held down
                seen[1] = Math.max(seen[1], tx.be().indicator(gap, 0));
            }
            switch (phase[0]) {
                case 0 -> {
                    listen(phones);
                    coil.step(hand, sneak);
                    if (coil.done()) {
                        phase[0] = 1;
                    }
                }
                case 1 -> {
                    dial.step(hand, sneak);
                    if (dial.done()) {
                        phase[0] = 2;
                        taps[0] = 0;
                    }
                }
                case 2 -> {
                    cohDial.step(hand, sneak);
                    if (cohDial.done()) {
                        listen(phones);
                        mark[0] = t;
                        phase[0] = 3;
                    }
                }
                case 3 -> {
                    seen[2] = Math.max(seen[2], coh.be().indicator(coherer, 0));
                    if (t - mark[0] >= 40) {
                        Sound down = listen(phones);
                        log(h, "key down: crystal set " + down + "; coherer hammer seen " + seen[2]);
                        seen[3] = down.rms;
                        mark[0] = t;
                        phase[0] = 4;
                    }
                }
                case 4 -> {
                    if (t - mark[0] == 24) {
                        listen(phones);
                        taps[0] = 0;
                    }
                    if (t - mark[0] >= 64) {
                        Sound up = listen(phones);
                        double cohered = coh.be().indicator(coherer, 1);
                        double quietTaps = taps[0];
                        log(h, "key up: crystal set " + up + "; coherer cohered " + cohered + ", taps " + quietTaps);
                        writeWav(phones, "crystal-set");
                        phase[0] = 5;
                        if (seen[1] <= 0) {
                            h.fail("the spark gap never fired");
                        } else if (coil.bestScore <= 0.05) {
                            h.fail("the RF ammeter never moved: " + coil.bestScore);
                        } else if (seen[3] < 0.01 || up.rms > seen[3] / 5) {
                            h.fail("the crystal set's buzz doesn't come and go with the key: " + seen[3] + " / " + up.rms);
                        } else if (seen[0] > 0 || cohDial.bestScore <= 0 && seen[2] <= 0 || quietTaps > 0) {
                            h.fail("the coherer: cohered with key up " + seen[0] + ", tapped with key down " + seen[2]
                                + ", after key up " + quietTaps);
                        } else {
                            h.succeed();
                        }
                    }
                }
                default -> {}
            }
        });
    }

    // ---- test 5: the horn loudspeaker on a function generator ------------------------------

    /** Sets the function generator at {@code abs}: wave (0 sine, 1 square), frequency, amplitude, impedance. */
    static void generator(GameTestHelper h, BlockPos abs, int wave, double hz, double volts, double ohms) {
        CreativeSourceBlockEntity src = (CreativeSourceBlockEntity) h.getLevel().getBlockEntity(abs);
        CompoundTag s = src.settings().copy();
        s.putDouble("wave", wave);
        s.putDouble("frequency", hz);
        s.putDouble("amplitude", volts);
        s.putDouble("impedance", ohms);
        src.applySettings(s);
    }

    @GameTest(template = "bench", timeoutTicks = 600)
    public static void hornSpeaker(GameTestHelper h) {
        if (skip(h, "hornSpeaker")) {
            return;
        }
        BlockPos genRel = new BlockPos(2, 1, 4), hornRel = new BlockPos(6, 1, 4);
        h.setBlock(genRel, VoltaicBlocks.CREATIVE_FUNCTION_GENERATOR.getDefaultState());
        h.setBlock(hornRel, VoltaicBlocks.HORN_SPEAKER.getDefaultState());
        BlockPos gen = h.absolutePos(genRel), horn = h.absolutePos(hornRel);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        grid.ensureDevice(gen, h.getLevel().getBlockState(gen));
        grid.ensureDevice(horn, h.getLevel().getBlockState(horn));
        grid.connect(gen, 0, horn, 0, Wire.Gauge.LIGHT, 5);
        grid.connect(gen, 1, horn, 1, Wire.Gauge.LIGHT, 5);
        // 3 V behind 1 ohm: about half a watt into the horn's 8 ohms
        generator(h, gen, 0, 440, 3, 1);
        long key = SoundStreams.key(horn, 0);
        Sound[] heard = new Sound[2];
        long[] burntAt = {-1};
        h.onEachTick(() -> {
            long t = h.getTick();
            var be = (io.github.bernasdzn.voltaic.content.radio.HornSpeakerBlockEntity) h.getLevel().getBlockEntity(horn);
            boolean burnt = grid.device(horn) instanceof io.github.bernasdzn.voltaic.solver.grid.device.LoudspeakerDevice d
                && d.burnt();
            if (t == 40 || t == 120) {
                listen(key);
            } else if (t == 80) {
                heard[0] = listen(key);
                log(h, "horn, 440 Hz sine: " + heard[0] + ", " + be.readoutVoltage() + " V");
                generator(h, gen, 1, 440, 3, 1);
            } else if (t == 160) {
                heard[1] = listen(key);
                log(h, "horn, 440 Hz square: " + heard[1] + ", " + be.readoutVoltage() + " V");
                writeWav(key, "horn");
                if (!heard[0].whistle() || Math.abs(heard[0].pitch() - 440) > 30) {
                    h.fail("no clear 440 Hz tone from the horn: " + heard[0]);
                } else if (!heard[1].whistle() || Math.abs(heard[1].pitch() - 440) > 30
                    || heard[1].rms() < heard[0].rms()) {
                    h.fail("the square wave should be the same pitch and louder: " + heard[1]);
                }
                // overdrive it: 40 V behind 1 ohm is about 80 watts into a 10 watt horn
                generator(h, gen, 0, 440, 40, 1);
            } else if (t > 160 && burnt && burntAt[0] < 0) {
                burntAt[0] = t;
                listen(key);
            } else if (burntAt[0] > 0 && t == burntAt[0] + 40) {
                Sound after = listen(key);
                log(h, "horn burnt at t=" + burntAt[0] + "; after: " + after);
                if (after.rms() > 1e-4) {
                    h.fail("a burnt horn still plays: " + after);
                } else {
                    h.succeed();
                }
            } else if (t == 500 && burntAt[0] < 0) {
                h.fail("overdriven, the horn never burnt");
            }
        });
    }
}
