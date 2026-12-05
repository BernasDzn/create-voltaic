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
import io.github.bernasdzn.voltaic.content.board.BoardSurroundings;
import io.github.bernasdzn.voltaic.content.heater.ElectricHeaterBlock;
import io.github.bernasdzn.voltaic.content.heater.ElectricHeaterBlockEntity;
import io.github.bernasdzn.voltaic.gametest.RadioGameTests.Station;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The boards' sensors against the world: a thermistor beside a campfire, a photocell under the
 * sky, a microphone near an anvil, a search coil by an iron block. Every test waits on what the
 * board reads, never on a number of ticks.
 */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SensorGameTests {
    private SensorGameTests() {}

    /**
     * An op-amp comparator with hysteresis and an LED on its output, the sensor at the bottom of a
     * divider into IN+ (top resistor {@code top} from VCC), the reference from a source on the IN
     * pin at (3,5) into IN-. The LED lights when the sensor reads cold/dark (IN+ above the reference).
     */
    static BoardDesign comparator(Kind sensor, double value, double top, double hysteresis) {
        BoardDesign d = new BoardDesign();
        d.setSupplyVoltage(12);
        d.addPart(new Part(Kind.OPAMP, 2, 2, 0, 0));
        d.addPin(new Pin(PinKind.VCC, 0, 2, 2));
        d.addPin(new Pin(PinKind.GND, 0, 5, 5));
        d.addPart(new Part(sensor, 4, 5, 1, value));                  // (4,5)-(4,6)
        d.addPart(new Part(Kind.WIRE, 4, 6, 0, 0));                   // the sensor's bottom to GND
        d.addPart(new Part(Kind.WIRE, 2, 5, 3, 0));                   // 1OUT up
        d.addPart(new Part(Kind.RESISTOR, 2, 4, 0, hysteresis));      // output to IN+
        d.addPart(new Part(Kind.WIRE, 3, 4, 0, 0));
        d.addPart(new Part(Kind.WIRE, 4, 4, 1, 0));
        d.addPart(new Part(Kind.RESISTOR, 4, 3, 1, top));             // VCC to IN+
        d.addPart(new Part(Kind.WIRE, 2, 2, 1, 0));
        d.addPart(new Part(Kind.WIRE, 2, 3, 0, 0));
        d.addPart(new Part(Kind.WIRE, 3, 3, 0, 0));
        d.addPart(new Part(Kind.WIRE, 2, 5, 1, 0));                   // 1OUT down
        d.addPart(new Part(Kind.RESISTOR, 2, 6, 1, 470));
        d.addPart(new Part(Kind.LED, 2, 7, 1, 1));
        for (int[] w : new int[][] {{2, 8, 0}, {3, 8, 0}, {4, 8, 0}, {5, 8, 3}, {5, 7, 3}, {5, 6, 3}}) {
            d.addPart(new Part(Kind.WIRE, w[0], w[1], w[2], 0));
        }
        d.addPin(new Pin(PinKind.IN, 1, 3, 5));
        return d;
    }

    private static int made(BoardDevice d, BoardDesign design, Kind kind) {
        for (Part p : design.parts()) {
            if (p.kind() == kind) {
                return d.board().partIndexAt(kind, p.x(), p.y());
            }
        }
        throw new IllegalArgumentException(kind.name());
    }

    private static boolean ledOn(Station st) {
        BoardDevice d = st.device();
        return d != null && d.running() && d.board().partCurrent(made(d, st.design, Kind.LED)) > 0.005;
    }

    /** The first indicator of the first part of {@code kind}. */
    private static double indicator(Station st, Kind kind) {
        BoardDevice d = st.device();
        float[] ind = d == null ? new float[0] : d.indicators();
        int m = d == null ? -1 : made(d, st.design, kind);
        return m >= 0 && 2 * m < ind.length ? ind[2 * m] : 0;
    }

    /** A flat clear patch of the bench, still weather and a fixed time of day. */
    private static void prepare(GameTestHelper h, long dayTime) {
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(1, 1, 1), new BlockPos(7, 4, 7))) {
            h.setBlock(at, Blocks.AIR.defaultBlockState());
        }
        ServerLevel level = h.getLevel();
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, level.getServer());
        level.setWeatherParameters(6000, 0, false, false);
        level.setDayTime(dayTime);
    }

    /** The reference and the supply wired to the comparator board at (4,1,4). */
    private static Station comparatorStation(GameTestHelper h, String name, BoardDesign d, double reference) {
        Station st = new Station(h, name, d, new BlockPos(4, 1, 4), 0);
        st.supply(new BlockPos(4, 1, 6), st.pin(PinKind.VCC, -1), 12);
        st.supply(new BlockPos(4, 1, 2), st.pin(PinKind.IN, 1), reference);
        return st;
    }

    private static double thermistorOhms(double celsius) {
        return 10_000 * Math.exp(3950 * (1 / (celsius + 273.15) - 1 / 298.15));
    }

    /**
     * A thermistor thermostat set for 60 C with its LED as the heater: on in the cold, off once a
     * lit campfire beside the board has warmed the bead, on again after the fire is gone and the
     * bead has cooled.
     */
    @GameTest(template = "bench", timeoutTicks = 2400, batch = "sensor-thermostat")
    public static void thermostatSensesHeat(GameTestHelper h) {
        if (RadioGameTests.skip(h, "thermostatSensesHeat")) {
            return;
        }
        prepare(h, 6000);
        double rth = thermistorOhms(60);
        BoardDesign d = comparator(Kind.THERMISTOR, 10_000, 10_000, 1e6);
        Station st = comparatorStation(h, "thermostat", d, 12 * rth / (rth + 10_000));
        BlockPos fire = h.absolutePos(new BlockPos(5, 1, 4));
        TestCleanup.removeOnFinish(h, fire);
        h.startSequence()
            .thenWaitUntil(() -> {
                h.assertTrue(ledOn(st), "the heater LED is on in the cold: " + st.report());
                h.assertTrue(indicator(st, Kind.THERMISTOR) * 100 < 40, "a cool bead");
            })
            .thenExecute(() -> {
                h.getLevel().setBlock(fire, Blocks.CAMPFIRE.defaultBlockState(), 3);
                h.assertTrue(BoardSurroundings.temperature(h.getLevel(), st.board) >= 150,
                    "air beside a lit campfire: " + BoardSurroundings.temperature(h.getLevel(), st.board));
            })
            .thenWaitUntil(() -> {
                h.assertTrue(indicator(st, Kind.THERMISTOR) * 100 > 60, "the bead warms past the setpoint: "
                    + indicator(st, Kind.THERMISTOR) * 100);
                h.assertTrue(!ledOn(st), "the comparator flips and the heater LED goes off: " + st.report());
            })
            .thenExecute(() -> h.getLevel().setBlock(fire, Blocks.AIR.defaultBlockState(), 3))
            .thenWaitUntil(() -> {
                h.assertTrue(indicator(st, Kind.THERMISTOR) * 100 < 55, "the bead cools");
                h.assertTrue(ledOn(st), "and the heater LED comes back on: " + st.report());
            })
            .thenSucceed();
    }

    /** A cold electric heater leaves the air alone; a warm one next to the board heats it, a superheated one more. */
    @GameTest(template = "bench", timeoutTicks = 100, batch = "sensor-heater")
    public static void electricHeaterWarmsThermistor(GameTestHelper h) {
        if (RadioGameTests.skip(h, "electricHeaterWarmsThermistor")) {
            return;
        }
        prepare(h, 6000);
        BlockPos board = h.absolutePos(new BlockPos(4, 1, 4));
        BlockPos heater = h.absolutePos(new BlockPos(5, 1, 4));
        TestCleanup.removeOnFinish(h, heater);
        double base = BoardSurroundings.temperature(h.getLevel(), board);
        h.setBlock(new BlockPos(5, 1, 4), VoltaicBlocks.ELECTRIC_HEATER.getDefaultState());
        ElectricHeaterBlockEntity be = (ElectricHeaterBlockEntity) h.getLevel().getBlockEntity(heater);
        h.assertTrue(be != null, "the heater has its block entity");
        be.setWarmth(0);
        double cold = BoardSurroundings.temperature(h.getLevel(), board);
        be.setWarmth(1);
        double warm = BoardSurroundings.temperature(h.getLevel(), board);
        h.getLevel().setBlock(heater, h.getLevel().getBlockState(heater).setValue(ElectricHeaterBlock.SUPERHEAT, true), 3);
        ElectricHeaterBlockEntity again = (ElectricHeaterBlockEntity) h.getLevel().getBlockEntity(heater);
        again.setWarmth(1);
        double hot = BoardSurroundings.temperature(h.getLevel(), board);
        h.assertTrue(Math.abs(cold - base) < 3, "a cold heater is room temperature: " + cold + " vs " + base);
        h.assertTrue(warm > base + 100, "a heater at full warmth beside the board: " + warm + " vs " + base);
        h.assertTrue(hot > warm + 80, "superheated is hotter still: " + hot + " vs " + warm);
        h.succeed();
    }

    /**
     * A photocell daylight switch under the open sky: its LED is off at noon and on at midnight,
     * and the light the board is told about follows the sun.
     */
    @GameTest(template = "bench", timeoutTicks = 1200, batch = "sensor-daylight")
    public static void daylightSwitch(GameTestHelper h) {
        if (RadioGameTests.skip(h, "daylightSwitch")) {
            return;
        }
        prepare(h, 6000);
        double r100 = 20_000 * Math.pow(10, -0.7);
        BoardDesign d = comparator(Kind.PHOTOCELL, 20_000, 47_000, 470_000);
        Station st = comparatorStation(h, "daylight", d, 12 * r100 / (r100 + 47_000));
        BlockPos above = st.board.above();
        h.startSequence()
            .thenExecute(() -> h.assertTrue(h.getLevel().canSeeSky(above), "the test site has open sky"))
            .thenWaitUntil(() -> {
                h.assertTrue(BoardSurroundings.lux(h.getLevel(), st.board) > 5000,
                    "noon is bright: " + BoardSurroundings.lux(h.getLevel(), st.board));
                h.assertTrue(!ledOn(st), "the lamp is off at noon: " + st.report());
            })
            .thenExecute(() -> h.getLevel().setDayTime(18000))
            .thenWaitUntil(() -> {
                h.assertTrue(BoardSurroundings.lux(h.getLevel(), st.board) < 2,
                    "midnight is dark: " + BoardSurroundings.lux(h.getLevel(), st.board));
                h.assertTrue(ledOn(st), "the lamp is on at midnight: " + st.report());
            })
            .thenSucceed();
    }

    /** The shipped daylight_switch.pcb, as a player loads it: off at noon, on at midnight. */
    @GameTest(template = "bench", timeoutTicks = 1600, batch = "sensor-daylight-layout")
    public static void daylightSwitchLayout(GameTestHelper h) {
        if (RadioGameTests.skip(h, "daylightSwitchLayout")) {
            return;
        }
        prepare(h, 6000);
        BoardDesign d;
        try {
            java.nio.file.Path dir = java.nio.file.Path.of(System.getProperty("voltaic.layouts")).getParent().resolve("sensors");
            d = BoardDesign.decode(java.nio.file.Files.readString(dir.resolve("daylight_switch.pcb")).trim());
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
        Station st = new Station(h, "daylight-layout", d, new BlockPos(4, 1, 4), 0);
        st.supply(new BlockPos(4, 1, 6), st.pin(PinKind.VCC, -1), 12);
        h.startSequence()
            .thenWaitUntil(() -> {
                h.assertTrue(st.device() != null && st.device().running(), "runs: " + st.report());
                h.assertTrue(!ledOn(st), "the lamp is off at noon: " + st.report());
            })
            .thenExecute(() -> h.getLevel().setDayTime(18000))
            .thenWaitUntil(() -> {
                h.assertTrue(ledOn(st), "the lamp is on at midnight: " + st.report());
            })
            .thenSucceed();
    }

    /** A sound two blocks from a board with a microphone shows as a pressure peak on the capsule. */
    @GameTest(template = "bench", timeoutTicks = 800, batch = "sensor-microphone")
    public static void microphoneHearsANoise(GameTestHelper h) {
        if (RadioGameTests.skip(h, "microphoneHearsANoise")) {
            return;
        }
        prepare(h, 6000);
        BoardDesign d = new BoardDesign();
        d.setSupplyVoltage(6);
        d.addPart(new Part(Kind.RESISTOR, 0, 0, 0, 1000));
        d.addPart(new Part(Kind.MICROPHONE, 1, 0, 0, 100));
        d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
        d.addPin(new Pin(PinKind.GND, 0, 3, 0));
        Station st = new Station(h, "microphone", d, new BlockPos(4, 1, 4), 0);
        st.supply(new BlockPos(4, 1, 6), st.pin(PinKind.VCC, -1), 6);
        BlockPos noise = h.absolutePos(new BlockPos(4, 1, 6)).north(); // two blocks off
        double[] peak = {0};
        h.startSequence()
            .thenWaitUntil(() -> {
                BoardDevice dev = st.device();
                h.assertTrue(dev != null && dev.running(), "the board runs");
                // the sound is played again until it has been heard: the board lists its microphone on a tick of its own
                if (h.getTick() % 5 == 0) {
                    h.getLevel().playSound(null, noise, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1f, 1f);
                }
                peak[0] = Math.max(peak[0], indicator(st, Kind.MICROPHONE));
                h.assertTrue(peak[0] > 0.01, "the capsule feels the sound: peak " + peak[0] + " Pa");
            })
            .thenSucceed();
    }

    /** The coil's reading: nothing near it, an iron block beside it (+2.5 %), a copper block instead (negative). */
    @GameTest(template = "bench", timeoutTicks = 800, batch = "sensor-searchcoil")
    public static void searchCoilFindsIron(GameTestHelper h) {
        if (RadioGameTests.skip(h, "searchCoilFindsIron")) {
            return;
        }
        prepare(h, 6000);
        BoardDesign d = new BoardDesign();
        d.setSupplyVoltage(5);
        d.addPart(new Part(Kind.SEARCH_COIL, 0, 0, 0, 0.01));
        d.addPart(new Part(Kind.CAPACITOR, 2, 0, 0, 100e-9));
        d.addPin(new Pin(PinKind.GND, 0, 3, 0));
        d.addPin(new Pin(PinKind.IN, 1, 0, 0));
        Station st = new Station(h, "search-coil", d, new BlockPos(4, 1, 4), 0);
        st.supply(new BlockPos(4, 1, 6), st.pin(PinKind.IN, 1), 5);
        BlockPos block = h.absolutePos(new BlockPos(5, 1, 4));
        TestCleanup.removeOnFinish(h, block);
        h.startSequence()
            .thenExecute(() -> h.assertTrue(Math.abs(BoardSurroundings.ferrous(h.getLevel(), st.board)) < 1e-9,
                "nothing near the coil: " + BoardSurroundings.ferrous(h.getLevel(), st.board)))
            .thenExecute(() -> {
                h.getLevel().setBlock(block, Blocks.IRON_BLOCK.defaultBlockState(), 3);
                double f = BoardSurroundings.ferrous(h.getLevel(), st.board);
                h.assertTrue(f > 0.0125 && f < 0.0375, "an iron block beside it, about 2.5 %: " + f);
            })
            .thenWaitUntil(() -> {
                BoardDevice dev = st.device();
                h.assertTrue(dev != null && dev.board().surroundings().ferrous() > 0.0125,
                    "the board has been told: " + (dev == null ? "no device" : dev.board().surroundings()));
            })
            .thenExecute(() -> {
                h.getLevel().setBlock(block, Blocks.COPPER_BLOCK.defaultBlockState(), 3);
                double f = BoardSurroundings.ferrous(h.getLevel(), st.board);
                h.assertTrue(f < -0.005, "copper beside it lowers the inductance: " + f);
            })
            .thenSucceed();
    }
}
