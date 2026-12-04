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
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.DcMachineDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.FieldControllerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.VoltageRegulatorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Field terminals, the voltage regulator and the field controller in a real world: their
 * wires and settings survive a reload, and a dynamo saved before field windings comes back
 * as a wound-field machine with its armature wires on.
 */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FieldControlGameTests {
    private FieldControlGameTests() {}

    @GameTest(template = "bench", timeoutTicks = 100)
    public static void fieldWiringSurvivesReload(GameTestHelper h) {
        if (RadioGameTests.skip(h, "fieldWiringSurvivesReload")) {
            return;
        }
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(7, 4, 7))) {
            h.setBlock(at, Blocks.AIR.defaultBlockState());
        }
        BlockPos dynRel = new BlockPos(2, 2, 2), motorRel = new BlockPos(5, 2, 2), avrRel = new BlockPos(2, 2, 5),
            ctlRel = new BlockPos(5, 2, 5), batRel = new BlockPos(3, 2, 6);
        h.setBlock(dynRel, VoltaicBlocks.DYNAMO.getDefaultState());
        h.setBlock(motorRel, VoltaicBlocks.DC_MOTOR.getDefaultState());
        h.setBlock(avrRel, VoltaicBlocks.VOLTAGE_REGULATOR.getDefaultState());
        h.setBlock(ctlRel, VoltaicBlocks.FIELD_CONTROLLER.getDefaultState());
        h.setBlock(batRel, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
        BlockPos dyn = h.absolutePos(dynRel), motor = h.absolutePos(motorRel), avr = h.absolutePos(avrRel),
            ctl = h.absolutePos(ctlRel), bat = h.absolutePos(batRel);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        for (BlockPos p : List.of(dyn, motor, avr, ctl, bat)) {
            grid.ensureDevice(p, h.getLevel().getBlockState(p));
        }
        h.assertTrue(grid.device(dyn) instanceof WoundDcMachineDevice d && d.rating().generator(),
            "the dynamo is a wound-field generator");
        h.assertTrue(grid.device(motor) instanceof WoundDcMachineDevice d && !d.rating().generator(),
            "the DC motor is a wound-field motor");

        // a Ward Leonard drive: supply -> controller -> dynamo field, dynamo armature -> motor
        grid.connect(bat, 0, ctl, 0, Wire.Gauge.LIGHT, 3);
        grid.connect(bat, 1, ctl, 1, Wire.Gauge.LIGHT, 3);
        grid.connect(ctl, 2, dyn, 2, Wire.Gauge.LIGHT, 4);
        grid.connect(ctl, 3, dyn, 3, Wire.Gauge.LIGHT, 4);
        grid.connect(dyn, 0, motor, 0, Wire.Gauge.MEDIUM, 3);
        grid.connect(dyn, 1, motor, 1, Wire.Gauge.MEDIUM, 3);
        grid.connect(bat, 0, motor, 2, Wire.Gauge.LIGHT, 4);
        grid.connect(bat, 1, motor, 3, Wire.Gauge.LIGHT, 4);
        // and the regulator's sense across the motor's armature, just to have its wires saved
        grid.connect(avr, 0, motor, 0, Wire.Gauge.LIGHT, 4);
        grid.connect(avr, 1, motor, 1, Wire.Gauge.LIGHT, 4);
        ((VoltageRegulatorDevice) grid.device(avr)).setSetpoint(240);
        ((FieldControllerDevice) grid.device(ctl)).setPosition(-0.4);
        ((WoundDcMachineDevice) grid.device(motor)).setRheostat(0.9);

        LevelGrid back = LevelGrid.reloaded(grid, h.getLevel().registryAccess());
        h.assertTrue(back.findCable(ctl, 2, dyn, 2) != null && back.findCable(ctl, 3, dyn, 3) != null,
            "the wires on the dynamo's field terminals survive a reload");
        h.assertTrue(back.findCable(bat, 0, motor, 2) != null && back.findCable(bat, 1, motor, 3) != null,
            "the wires on the motor's field terminals survive a reload");
        h.assertTrue(back.findCable(avr, 0, motor, 0) != null, "the regulator's wires survive a reload");
        h.assertTrue(back.device(avr) instanceof VoltageRegulatorDevice r && r.setpoint() == 240,
            "the regulator keeps its setting");
        h.assertTrue(back.device(ctl) instanceof FieldControllerDevice c && Math.abs(c.position() + 0.4) < 1e-9,
            "the controller keeps its handle");
        h.assertTrue(back.device(motor) instanceof WoundDcMachineDevice m && m.rheostat() == 0.9
            && !m.rating().generator(), "the motor keeps its rating and rheostat");
        h.succeed();
    }

    @GameTest(template = "bench", timeoutTicks = 100)
    public static void oldDynamoBecomesWoundField(GameTestHelper h) {
        if (RadioGameTests.skip(h, "oldDynamoBecomesWoundField")) {
            return;
        }
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(7, 4, 7))) {
            h.setBlock(at, Blocks.AIR.defaultBlockState());
        }
        BlockPos srcRel = new BlockPos(2, 2, 2), dynRel = new BlockPos(5, 2, 2);
        h.setBlock(srcRel, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
        h.setBlock(dynRel, VoltaicBlocks.DYNAMO.getDefaultState());
        BlockPos src = h.absolutePos(srcRel), dyn = h.absolutePos(dynRel);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        grid.ensureDevice(src, h.getLevel().getBlockState(src));
        grid.ensureDevice(dyn, h.getLevel().getBlockState(dyn));
        // what a save from before field windings loads as
        grid.replaceDevice(new DcMachineDevice(dyn.asLong(), 0.3, 8.95));
        grid.connect(src, 0, dyn, 0, Wire.Gauge.LIGHT, 3);
        grid.connect(src, 1, dyn, 1, Wire.Gauge.LIGHT, 3);

        BlockEntity be = h.getLevel().getBlockEntity(dyn);
        GridBlockEntityHelper.ensureDevice(be, WoundDcMachineDevice.class);
        h.assertTrue(grid.device(dyn) instanceof WoundDcMachineDevice, "the old dynamo is now wound-field");
        h.assertTrue(grid.findCable(src, 0, dyn, 0) != null && grid.findCable(src, 1, dyn, 1) != null,
            "its armature wires stay on");
        h.succeed();
    }
}
