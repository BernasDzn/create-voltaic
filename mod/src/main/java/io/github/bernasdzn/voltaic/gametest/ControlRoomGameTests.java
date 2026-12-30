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
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.control.ControlCabinetBlock;
import io.github.bernasdzn.voltaic.content.control.ControlCabinetBlockEntity;
import io.github.bernasdzn.voltaic.content.control.ControlView;
import io.github.bernasdzn.voltaic.content.control.ControlView.Unit;
import io.github.bernasdzn.voltaic.content.control.Entry;
import io.github.bernasdzn.voltaic.content.control.MimicBoardBlock;
import io.github.bernasdzn.voltaic.content.control.MimicBoardBlockEntity;
import io.github.bernasdzn.voltaic.content.control.OutstationBlock;
import io.github.bernasdzn.voltaic.content.control.OutstationBlock.Arm;
import io.github.bernasdzn.voltaic.content.dynamo.DynamoBlock;
import io.github.bernasdzn.voltaic.content.switchboard.CircuitBreakerBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.network.ControlOrderPayload;
import io.github.bernasdzn.voltaic.network.ControlOrderPayload.What;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.BreakerDevice;
import io.github.bernasdzn.voltaic.solver.telecontrol.ControlRoomLink;
import io.github.bernasdzn.voltaic.solver.telecontrol.OutstationDevice;
import io.github.bernasdzn.voltaic.solver.telecontrol.Reading;
import io.github.bernasdzn.voltaic.solver.telecontrol.Reading.Kind;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A small grid control room at work: it finds its outstations, draws the network, works breakers, shares and sheds. */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ControlRoomGameTests {
    private static final BlockPos CABINET = new BlockPos(7, 2, 6);

    private ControlRoomGameTests() {}

    private static void put(GameTestHelper h, BlockPos p, BlockState s) {
        h.setBlock(p, s);
        LevelGrid.get(h.getLevel()).ensureDevice(h.absolutePos(p), h.getBlockState(p));
    }

    private static void clear(GameTestHelper h) {
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(7, 6, 7))) {
            h.setBlock(at, Blocks.AIR.defaultBlockState());
        }
    }

    private static void wire(GameTestHelper h, BlockPos a, int t, BlockPos b, int u, Wire.Gauge gauge, double blocks) {
        LevelGrid.get(h.getLevel()).connect(h.absolutePos(a), t, h.absolutePos(b), u, gauge, blocks);
    }

    private static void wire(GameTestHelper h, BlockPos a, int t, BlockPos b, int u) {
        wire(h, a, t, b, u, Wire.Gauge.MEDIUM, 3);
    }

    /** The pair of light wires from one to the next. */
    private static void pilot(GameTestHelper h, BlockPos... all) {
        for (int i = 1; i < all.length; i++) {
            wire(h, all[i - 1], 0, all[i], 0, Wire.Gauge.LIGHT, 4);
            wire(h, all[i - 1], 1, all[i], 1, Wire.Gauge.LIGHT, 4);
        }
    }

    private static BlockState station(Arm arm) {
        return VoltaicBlocks.OUTSTATION.getDefaultState().setValue(OutstationBlock.FACE, arm == Arm.BACK ? AttachFace.FLOOR : AttachFace.WALL)
            .setValue(OutstationBlock.ARM, arm);
    }

    private static ControlCabinetBlockEntity cabinet(GameTestHelper h) {
        return h.getBlockEntity(CABINET);
    }

    /** The station at {@code rel} as the control room knows it. */
    private static Unit unit(GameTestHelper h, BlockPos rel) {
        Unit u = LevelGrid.get(h.getLevel()).device(h.absolutePos(rel)) instanceof OutstationDevice o ? cabinet(h).view().unit(o.number()) : null;
        h.assertTrue(u != null && u.heard(), "the control room hears the station at " + rel + ": " + cabinet(h).view().status()
            + ", " + cabinet(h).view().units().size() + " stations");
        return u;
    }

    private static void act(GameTestHelper h, What what, BlockPos rel, int value) {
        cabinet(h).act(new ControlOrderPayload(h.absolutePos(CABINET), what, rel == null ? 0 : unit(h, rel).number, value, ""));
    }

    private static boolean logged(GameTestHelper h, Entry.What what) {
        return cabinet(h).view().log().stream().anyMatch(e -> e.what() == what);
    }

    private static String log(GameTestHelper h) {
        StringBuilder s = new StringBuilder();
        cabinet(h).view().log().forEach(e -> s.append(e.what()).append('(').append(e.x()).append(", ").append(e.y()).append(") "));
        return s.toString();
    }

    private static final BlockPos BATTERY = new BlockPos(1, 2, 2), B1 = new BlockPos(3, 2, 2), B2 = new BlockPos(5, 2, 2),
        LOAD1 = new BlockPos(3, 2, 5), LOAD2 = new BlockPos(5, 2, 5);

    /** A battery, two feeders with a breaker each, a station on each of the three, a board of two by two on the cabinet. */
    private static LevelGrid feeders(GameTestHelper h) {
        clear(h);
        put(h, BATTERY, VoltaicBlocks.LEAD_ACID_BATTERY.getDefaultState());
        for (BlockPos p : List.of(B1, B2)) {
            put(h, p, VoltaicBlocks.CIRCUIT_BREAKER.getDefaultState().setValue(CircuitBreakerBlock.OPEN, false));
            put(h, p.above(), station(Arm.DOWN));
        }
        put(h, BATTERY.above(), station(Arm.BACK));
        put(h, LOAD1, VoltaicBlocks.ELECTRIC_HEATER.getDefaultState());
        put(h, LOAD2, VoltaicBlocks.ELECTRIC_HEATER.getDefaultState());
        put(h, CABINET, VoltaicBlocks.CONTROL_CABINET.getDefaultState());
        LevelGrid grid = LevelGrid.get(h.getLevel());
        ((BatteryDevice) grid.device(h.absolutePos(BATTERY))).setStateOfCharge(0.9);
        BlockPos[] breakers = {B1, B2}, loads = {LOAD1, LOAD2};
        for (int k = 0; k < 2; k++) {
            wire(h, BATTERY, 0, breakers[k], 0);
            wire(h, breakers[k], 2, loads[k], 0);
            wire(h, loads[k], 1, BATTERY, 1);
            wire(h, breakers[k].above(), 2, BATTERY, 1, Wire.Gauge.LIGHT, 3);
        }
        wire(h, BATTERY, 0, CABINET, 2);
        wire(h, BATTERY, 1, CABINET, 3);
        pilot(h, CABINET, B2.above(), B1.above(), BATTERY.above());
        return grid;
    }

    /** It finds every station by itself, knows how they hang together, works a breaker, and says how far away a short is. */
    @GameTest(template = "bench", timeoutTicks = 900)
    public static void aControlRoomWorksBreakers(GameTestHelper h) {
        if (RadioGameTests.skip(h, "aControlRoomWorksBreakers")) {
            return;
        }
        LevelGrid grid = feeders(h);
        for (BlockPos p : List.of(CABINET.above(), CABINET.above(2), CABINET.above().west(), CABINET.above(2).west())) {
            h.setBlock(p, VoltaicBlocks.MIMIC_BOARD.getDefaultState());
        }
        BreakerDevice first = (BreakerDevice) grid.device(h.absolutePos(B1));
        h.startSequence()
            .thenWaitUntil(() -> {
                Unit a = unit(h, B1.above()), b = unit(h, B2.above()), s = unit(h, BATTERY.above());
                h.assertTrue(s.reading().kind() == Kind.STORE && a.reading().kind() == Kind.SWITCH, "a battery and breakers: " + s.reading() + a.reading());
                h.assertTrue(a.between() && b.between() && a.a() == b.a() && a.b() != b.b() && s.a() == a.a(), "a bar with two feeders: "
                    + s.a() + "; " + a.a() + "-" + a.b() + "; " + b.a() + "-" + b.b());
                h.assertTrue(Math.abs(a.reading().amps()) > 3 && a.reading().volts() > 100 && a.reading().watts() > 300, "it reads the feeder: " + a.reading());
            })
            .thenExecute(() -> {
                RadioGameTests.log(h, "all found, log " + log(h));
                MimicBoardBlockEntity home = h.getBlockEntity(CABINET.above(2));
                MimicBoardBlock.Whole whole = MimicBoardBlock.whole(h.getLevel(), h.absolutePos(CABINET.above()), h.getBlockState(CABINET.above()));
                h.assertTrue(whole != null && whole.across() == 2 && whole.down() == 2 && whole.home().equals(h.absolutePos(CABINET.above(2))), "one board: " + whole);
                h.assertTrue(home.cabinet() == cabinet(h) && cabinet(h).boardBlocks() == 4, "it hangs on the cabinet: " + cabinet(h).boardBlocks());
                act(h, What.OPEN, B1.above(), 0);
            })
            .thenWaitUntil(() -> {
                h.assertTrue(!first.isClosed() && h.getBlockState(B1).getValue(CircuitBreakerBlock.OPEN), "the breaker opens");
                h.assertTrue(logged(h, Entry.What.ORDERED_OPEN) && !logged(h, Entry.What.OPENED), "and the log says who did it: " + log(h));
            })
            .thenExecute(() -> act(h, What.CLOSE, B1.above(), 0))
            .thenWaitUntil(() -> h.assertTrue(first.isClosed() && logged(h, Entry.What.ORDERED_CLOSED), "and closes again: " + log(h)))
            .thenExecute(() -> CircuitBreakerBlock.setClosed(h.getLevel(), h.absolutePos(B2), h.getBlockState(B2), false,
                (BreakerDevice) grid.device(h.absolutePos(B2))))
            .thenWaitUntil(() -> h.assertTrue(logged(h, Entry.What.OPENED), "a hand at the breaker is seen too: " + log(h)))
            // a short 40 blocks down the first feeder
            .thenExecute(() -> wire(h, LOAD1, 0, LOAD1, 1, Wire.Gauge.MEDIUM, 74))
            .thenWaitUntil(() -> h.assertTrue(first.isTripped() && logged(h, Entry.What.TRIPPED), "it trips: " + first.isTripped() + " " + log(h)))
            .thenExecute(() -> {
                Entry trip = cabinet(h).view().log().stream().filter(e -> e.what() == Entry.What.TRIPPED).findFirst().orElseThrow();
                RadioGameTests.log(h, "trip " + trip.x() + " A, " + trip.y() + " blocks");
                h.assertTrue(trip.x() > 30, "with its amps: " + trip.x());
                h.assertTrue(Math.abs(trip.y() - 40) < 6, "and how far away: " + trip.y());
                h.assertTrue(cabinet(h).view().alarms() == 1 && h.getBlockState(CABINET).getValue(ControlCabinetBlock.LAMP) == ControlCabinetBlock.Lamp.ALARM,
                    "one alarm: " + cabinet(h).view().alarms());
                act(h, What.ACKNOWLEDGE, null, 0);
                h.assertTrue(cabinet(h).view().alarms() == 0, "acknowledged");
                LevelGrid back = LevelGrid.reloaded(grid, h.getLevel().registryAccess());
                BlockPos at = h.absolutePos(CABINET), next = h.absolutePos(B2.above());
                h.assertTrue(back.device(at) instanceof ControlRoomLink.Line line && line.stations().size() == 3, "saved with its stations");
                h.assertTrue(back.findCable(at, 0, next, 0) != null && back.findCable(next, 2, h.absolutePos(BATTERY), 1) != null
                    && back.findCable(at, 2, h.absolutePos(BATTERY), 0) != null, "and all its wires");
                h.assertTrue(back.telecontrol().at(next) != null && back.telecontrol().at(next).target().equals(h.absolutePos(B2)), "and what they stand at");
                h.setBlock(BATTERY.above(), Blocks.AIR.defaultBlockState());
            })
            .thenWaitUntil(() -> h.assertTrue(logged(h, Entry.What.GONE) && cabinet(h).view().units().size() == 2, "one taken away is forgotten: " + log(h)))
            .thenSucceed();
    }

    /** What is left in a battery is for the feeder that matters more; the other comes back only when somebody charges. */
    @GameTest(template = "bench", timeoutTicks = 1200)
    public static void aControlRoomSparesABattery(GameTestHelper h) {
        if (RadioGameTests.skip(h, "aControlRoomSparesABattery")) {
            return;
        }
        LevelGrid grid = feeders(h);
        ((BatteryDevice) grid.device(h.absolutePos(BATTERY))).setStateOfCharge(0.35);
        h.startSequence()
            .thenWaitUntil(() -> {
                for (BlockPos p : List.of(B1, B2, BATTERY)) {
                    unit(h, p.above());
                }
            })
            .thenExecute(() -> {
                act(h, What.GIVES, B1.above(), 1);
                act(h, What.SHEDDING, null, 1);
            })
            .thenIdle(200)
            .thenExecute(() -> {
                h.assertTrue(!logged(h, Entry.What.SHED), "enough in it: " + log(h));
                ((BatteryDevice) grid.device(h.absolutePos(BATTERY))).setStateOfCharge(0.18);
            })
            .thenWaitUntil(() -> h.assertTrue(h.getBlockState(B1).getValue(CircuitBreakerBlock.OPEN), "nearly empty, it gives one up: " + log(h)
                + unit(h, BATTERY.above()).reading()))
            .thenIdle(400)
            .thenExecute(() -> h.assertTrue(h.getBlockState(B1).getValue(CircuitBreakerBlock.OPEN) && !h.getBlockState(B2).getValue(CircuitBreakerBlock.OPEN),
                "and keeps the other on: " + log(h)))
            .thenSucceed();
    }

    private static final BlockPos D1 = new BlockPos(2, 2, 6), D2 = new BlockPos(5, 2, 6);

    /** Two dynamos at different speeds carry alike after a while, at the right volts; with one stopped it gives up the lesser feeder. */
    @GameTest(template = "bench", timeoutTicks = 3600)
    public static void aControlRoomSharesAndSheds(GameTestHelper h) {
        if (RadioGameTests.skip(h, "aControlRoomSharesAndSheds")) {
            return;
        }
        clear(h);
        BlockPos[] dynamos = {D1, D2}, breakers = {B1, B2};
        BlockPos[] loads = {new BlockPos(3, 2, 4), new BlockPos(5, 2, 4)};
        for (int k = 0; k < 2; k++) {
            put(h, dynamos[k], VoltaicBlocks.DYNAMO.getDefaultState().setValue(DynamoBlock.FACING, Direction.EAST));
            h.setBlock(dynamos[k].west(), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.EAST));
            h.<CreativeMotorBlockEntity>getBlockEntity(dynamos[k].west()).generatedSpeed.setValue(k == 0 ? 128 : 144);
            put(h, dynamos[k].above(), station(Arm.BACK));
            put(h, breakers[k], VoltaicBlocks.CIRCUIT_BREAKER.getDefaultState().setValue(CircuitBreakerBlock.OPEN, false));
            put(h, breakers[k].above(), station(Arm.DOWN));
        }
        for (BlockPos p : loads) {
            put(h, p, VoltaicBlocks.ELECTRIC_HEATER.getDefaultState());
        }
        put(h, CABINET, VoltaicBlocks.CONTROL_CABINET.getDefaultState());
        wire(h, D1, 0, D2, 0);
        wire(h, D1, 1, D2, 1);
        for (int k = 0; k < 2; k++) {
            wire(h, D1, 0, breakers[k], 0);
            wire(h, breakers[k].above(), 2, D1, 1, Wire.Gauge.LIGHT, 3);
            wire(h, breakers[k], 2, loads[k], 0);
            wire(h, loads[k], 1, D1, 1);
        }
        wire(h, D2, 0, CABINET, 2);
        wire(h, D2, 1, CABINET, 3);
        pilot(h, CABINET, D2.above(), B2.above(), B1.above(), D1.above());
        double[] at = new double[2];
        h.startSequence()
            .thenWaitUntil(() -> {
                for (BlockPos p : List.of(D1, D2, B1, B2)) {
                    unit(h, p.above());
                }
                h.assertTrue(unit(h, D1.above()).reading().volts() > 90, "the dynamos build up: " + unit(h, D1.above()).reading().volts());
                h.assertTrue(unit(h, D1.above()).reading().dialLast() > 0, "with a knob each");
            })
            .thenIdle(40)
            .thenExecute(() -> {
                at[0] = unit(h, D1.above()).reading().amps();
                at[1] = unit(h, D2.above()).reading().amps();
                RadioGameTests.log(h, "before: " + at[0] + " A, " + at[1] + " A at " + unit(h, D1.above()).reading().volts() + " V");
                h.assertTrue(Math.abs(at[0] - at[1]) > 4, "the faster one carries more: " + at[0] + ", " + at[1]);
                for (BlockPos p : dynamos) {
                    act(h, What.SHARES, p.above(), 1);
                }
                act(h, What.GIVES, B1.above(), 2);
                act(h, What.GIVES, B2.above(), 1);
                act(h, What.HOLD, null, 1200);
                act(h, What.SHARING, null, 1);
                act(h, What.SHEDDING, null, 1);
            })
            .thenIdle(1200)
            .thenExecute(() -> {
                Reading a = unit(h, D1.above()).reading(), b = unit(h, D2.above()).reading();
                RadioGameTests.log(h, "after: " + a.amps() + " A, " + b.amps() + " A at " + a.volts() + " V, knobs " + a.dial() + ", " + b.dial() + "; " + log(h));
                h.assertTrue(Math.abs(a.amps() - b.amps()) < 0.12 * (a.amps() + b.amps()) / 2 + 1, "they carry alike: " + a.amps() + ", " + b.amps());
                h.assertTrue(Math.abs(a.volts() - 120) < 2.5, "at the right volts: " + a.volts());
                h.<CreativeMotorBlockEntity>getBlockEntity(D2.west()).generatedSpeed.setValue(16);
                LevelGrid grid = LevelGrid.get(h.getLevel());
                grid.disconnect(grid.findCable(h.absolutePos(D1), 0, h.absolutePos(D2), 0));
            })
            .thenWaitUntil(() -> h.assertTrue(logged(h, Entry.What.SHED), "too much for one: " + log(h)))
            .thenIdle(400)
            .thenExecute(() -> {
                RadioGameTests.log(h, "one machine left: " + unit(h, D1.above()).reading() + " " + log(h));
                ControlView v = cabinet(h).view();
                h.assertTrue(logged(h, Entry.What.SHED) && h.getBlockState(B2).getValue(CircuitBreakerBlock.OPEN) && !h.getBlockState(B1).getValue(CircuitBreakerBlock.OPEN),
                    "the lesser feeder is given up: " + log(h));
                h.assertTrue(v.isOn() && !v.onMains(), "its battery carries on: " + v.status() + " " + v.supplyVolts());
                h.<CreativeMotorBlockEntity>getBlockEntity(D2.west()).generatedSpeed.setValue(144);
                wire(h, D1, 0, D2, 0);
            })
            .thenWaitUntil(() -> h.assertTrue(logged(h, Entry.What.RESTORED) && !h.getBlockState(B2).getValue(CircuitBreakerBlock.OPEN),
                "with both again the feeder comes back: " + unit(h, D1.above()).reading() + unit(h, D2.above()).reading() + log(h)))
            .thenIdle(200)
            .thenExecute(() -> h.assertTrue(!h.getBlockState(B2).getValue(CircuitBreakerBlock.OPEN), "and stays: " + log(h)))
            .thenSucceed();
    }
}
