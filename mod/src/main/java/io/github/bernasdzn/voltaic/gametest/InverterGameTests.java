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

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.inverter.ConverterBlock;
import io.github.bernasdzn.voltaic.content.inverter.MotorDriveBlock;
import io.github.bernasdzn.voltaic.content.inverter.ThreePhaseMotorBlockEntity;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.InverterLink;
import io.github.bernasdzn.voltaic.solver.grid.device.ThreePhaseMotorDevice;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The inverter, the motor drive and the three-phase motor in the world: knobs, redstone, shafts, and a world that is saved. */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class InverterGameTests {
    private static final BlockPos BATTERY = new BlockPos(2, 2, 2), CABINET = new BlockPos(4, 2, 2), LOAD = new BlockPos(6, 2, 2);

    private InverterGameTests() {}

    private static LevelGrid lay(GameTestHelper h, BlockState cabinet, BlockState load) {
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(7, 4, 7))) {
            h.setBlock(at, Blocks.AIR.defaultBlockState());
        }
        h.setBlock(BATTERY, VoltaicBlocks.LEAD_ACID_BATTERY.getDefaultState());
        h.setBlock(CABINET, cabinet);
        h.setBlock(LOAD, load);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        for (BlockPos p : List.of(BATTERY, CABINET, LOAD)) {
            grid.ensureDevice(h.absolutePos(p), h.getBlockState(p));
        }
        ((BatteryDevice) grid.device(h.absolutePos(BATTERY))).setStateOfCharge(0.9);
        wire(h, BATTERY, 0, CABINET, 0);
        wire(h, BATTERY, 1, CABINET, 1);
        return grid;
    }

    private static void wire(GameTestHelper h, BlockPos a, int t, BlockPos b, int u) {
        LevelGrid.get(h.getLevel()).connect(h.absolutePos(a), t, h.absolutePos(b), u, Wire.Gauge.HEAVY, 2);
    }

    private static void tune(GameTestHelper h, int part, int step) {
        BlockState state = h.getBlockState(CABINET);
        ((ConverterBlock) state.getBlock()).tune(state, h.getLevel(), h.absolutePos(CABINET), part, step);
    }

    /** A drive on a battery: up to the speed on its knob, then the other way by redstone, then to a stop by redstone. */
    @GameTest(template = "bench", timeoutTicks = 500)
    public static void aDriveTurnsAShaftEitherWay(GameTestHelper h) {
        if (RadioGameTests.skip(h, "aDriveTurnsAShaftEitherWay")) {
            return;
        }
        BlockState cabinet = VoltaicBlocks.MOTOR_DRIVE.getDefaultState();
        lay(h, cabinet, VoltaicBlocks.THREE_PHASE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.SOUTH));
        for (int k = 0; k < 3; k++) {
            wire(h, CABINET, 2 + k, LOAD, k);
        }
        tune(h, 0, 32 + 8); // 64 RPM
        BlockPos turning = CABINET.relative(MotorDriveBlock.turningSide(cabinet)), stopping = CABINET.relative(Direction.SOUTH);
        ThreePhaseMotorBlockEntity motor = h.getBlockEntity(LOAD);
        float[] forward = {0};
        h.startSequence()
            .thenIdle(140)
            .thenExecute(() -> {
                forward[0] = motor.getGeneratedSpeed();
                h.assertTrue(Math.abs(Math.abs(forward[0]) - 64) <= 2, "at 64 RPM on its knob the shaft turns at " + forward[0]);
                h.assertTrue(h.getBlockState(CABINET).getValue(ConverterBlock.LAMP) == ConverterBlock.Lamp.ON, "its lamp is green");
                h.setBlock(turning, Blocks.REDSTONE_BLOCK);
            })
            .thenIdle(140)
            .thenExecute(() -> {
                h.assertTrue(Math.abs(motor.getGeneratedSpeed() + forward[0]) <= 3, "a signal on its right side turns it round: "
                    + motor.getGeneratedSpeed() + " after " + forward[0]);
                h.setBlock(stopping, Blocks.REDSTONE_BLOCK);
            })
            .thenIdle(120)
            .thenExecute(() -> h.assertTrue(motor.getGeneratedSpeed() == 0, "a full signal stops it: " + motor.getGeneratedSpeed()))
            .thenSucceed();
    }

    /** An inverter lights a lamp from a battery, and goes out by redstone. */
    @GameTest(template = "bench", timeoutTicks = 300)
    public static void anInverterMakesMains(GameTestHelper h) {
        if (RadioGameTests.skip(h, "anInverterMakesMains")) {
            return;
        }
        LevelGrid grid = lay(h, VoltaicBlocks.INVERTER.getDefaultState(), VoltaicBlocks.INDUCTION_MOTOR.getDefaultState());
        wire(h, CABINET, 2, LOAD, 0);
        wire(h, CABINET, 3, LOAD, 1);
        InverterLink link = ((InverterLink.DcSide) grid.device(h.absolutePos(CABINET))).link();
        h.startSequence()
            .thenIdle(120)
            .thenExecute(() -> {
                double v = link.acSide().volts();
                h.assertTrue(v > 225 && v < 245, "volts on the AC side: " + v + ", " + link.status());
                h.setBlock(CABINET.above(), Blocks.REDSTONE_BLOCK);
            })
            .thenIdle(5)
            .thenExecute(() -> {
                h.assertTrue(link.status() == InverterLink.Status.AT_REST, "redstone switches it off: " + link.status());
                h.assertTrue(h.getBlockState(CABINET).getValue(ConverterBlock.LAMP) == ConverterBlock.Lamp.READY, "its lamp is amber");
            })
            .thenSucceed();
    }

    /** Both halves, all wires, the settings and what is under way come back when the world is opened again. */
    @GameTest(template = "bench", timeoutTicks = 300)
    public static void aRunningDriveIsSaved(GameTestHelper h) {
        if (RadioGameTests.skip(h, "aRunningDriveIsSaved")) {
            return;
        }
        LevelGrid grid = lay(h, VoltaicBlocks.MOTOR_DRIVE.getDefaultState(), VoltaicBlocks.THREE_PHASE_MOTOR.getDefaultState());
        for (int k = 0; k < 3; k++) {
            wire(h, CABINET, 2 + k, LOAD, k);
        }
        tune(h, 0, 32 - 12); // 96 RPM backward
        BlockPos at = h.absolutePos(CABINET), motor = h.absolutePos(LOAD);
        h.startSequence()
            .thenIdle(140)
            .thenExecute(() -> {
                LevelGrid back = LevelGrid.reloaded(grid, h.getLevel().registryAccess());
                for (int k = 0; k < 3; k++) {
                    h.assertTrue(back.findCable(at, 2 + k, motor, k) != null, "the wire on L" + (k + 1) + " is still there");
                }
                h.assertTrue(back.device(motor) instanceof ThreePhaseMotorDevice m && Math.abs(m.rpm() + 96) < 4, "the motor still turns");
                InverterLink link = ((InverterLink.DcSide) back.device(at)).link();
                h.assertTrue(link.status() == InverterLink.Status.RUNNING || link.dcSide().volts() == 0, "it still runs: " + link.status());
                h.assertTrue(Math.abs(link.acSide().setHertz() + 37.5) < 1e-6, "it keeps its speed: " + link.acSide().setHertz());
                h.assertTrue(Math.abs(link.acSide().signedHertz() + 37.5) < 2, "its waves go on: " + link.acSide().signedHertz());
            })
            .thenSucceed();
    }
}
