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
import io.github.bernasdzn.voltaic.content.creative.CreativeSourceBlockEntity;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.ElectronicLoadDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WattHourMeterDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WattHourMeterGameTests {
    private WattHourMeterGameTests() {}

    /**
     * 240 V DC through a watt-hour meter into a 4 ohm load (14.4 kW). The disc spins up to the
     * load's power, a whole kilowatt-hour goes past and the comparator sees the pulse, and the
     * register survives a save and reload. Waits on conditions, never on a number of ticks.
     */
    @GameTest(template = "bench", timeoutTicks = 1200)
    public static void meterCountsAndPulses(GameTestHelper h) {
        if (RadioGameTests.skip(h, "meterCountsAndPulses")) {
            return;
        }
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(7, 4, 7))) {
            h.setBlock(at, Blocks.AIR.defaultBlockState());
        }
        LevelGrid grid = LevelGrid.get(h.getLevel());
        BlockPos srcRel = new BlockPos(2, 2, 2), meterRel = new BlockPos(4, 2, 2), loadRel = new BlockPos(6, 2, 2);
        BlockPos src = creative(h, grid, srcRel, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState(),
            s -> s.putDouble("voltage", 240));
        BlockPos load = creative(h, grid, loadRel, VoltaicBlocks.CREATIVE_ELECTRONIC_LOAD.getDefaultState(), s -> {
            s.putDouble("mode", 0);
            s.putDouble("resistance", 4);
        });
        h.setBlock(meterRel, VoltaicBlocks.WATT_HOUR_METER.getDefaultState());
        BlockPos meter = h.absolutePos(meterRel);
        grid.ensureDevice(meter, h.getLevel().getBlockState(meter));
        // five watt-hours short of the first kilowatt-hour, so the pulse comes soon
        double startTurns = (1000 - 5) / WattHourMeterDevice.WH_PER_REV;
        grid.replaceDevice(new WattHourMeterDevice(meter.asLong(), startTurns, 0));
        grid.connect(src, 0, meter, 0, Wire.Gauge.HEAVY, 2.5);
        grid.connect(src, 1, meter, 1, Wire.Gauge.HEAVY, 2.5);
        grid.connect(meter, 2, load, 0, Wire.Gauge.HEAVY, 2.5);
        grid.connect(meter, 3, load, 1, Wire.Gauge.HEAVY, 2.5);
        boolean[] pulsed = {false};

        h.startSequence()
            .thenWaitUntil(() -> {
                if (comparator(h, meter) == 15) {
                    pulsed[0] = true;
                }
                h.assertTrue(pulsed[0], "a pulse as the first kilowatt-hour goes past");
            })
            .thenExecute(() -> {
                WattHourMeterDevice m = (WattHourMeterDevice) grid.device(meter);
                h.assertTrue(m.registerKwh() >= 1, "the register passed 1 kWh: " + m.registerKwh());
                h.assertTrue(m.speed() > 0, "the disc turns forwards");
                RadioGameTests.log(h, "watt-hour meter pulsed at " + m.registerKwh() + " kWh, disc "
                    + m.discPower() + " W");
            })
            .thenWaitUntil(() -> {
                WattHourMeterDevice m = (WattHourMeterDevice) grid.device(meter);
                double p = grid.device(load) instanceof ElectronicLoadDevice l ? l.power() : 0;
                h.assertTrue(p > 10_000 && Math.abs(m.discPower() - p) < 0.02 * p,
                    "the disc settles at the load's power: " + m.discPower() + " W for " + p + " W");
            })
            .thenWaitUntil(() -> h.assertTrue(comparator(h, meter) == 0, "the pulse ends"))
            .thenExecute(() -> {
                WattHourMeterDevice m = (WattHourMeterDevice) grid.device(meter);
                LevelGrid back = LevelGrid.reloaded(grid, h.getLevel().registryAccess());
                h.assertTrue(back.device(meter) instanceof WattHourMeterDevice r
                    && Math.abs(r.revolutions() - m.revolutions()) < 1e-6, "the register survives a reload");
                h.assertTrue(back.findCable(meter, 3, load, 1) != null, "and so do its wires");
                RadioGameTests.log(h, "watt-hour meter reloaded at " + m.registerKwh() + " kWh");
            })
            .thenSucceed();
    }

    private static int comparator(GameTestHelper h, BlockPos abs) {
        return h.getLevel().getBlockState(abs).getAnalogOutputSignal(h.getLevel(), abs);
    }

    private static BlockPos creative(GameTestHelper h, LevelGrid grid, BlockPos rel,
                                     net.minecraft.world.level.block.state.BlockState state,
                                     java.util.function.Consumer<CompoundTag> settings) {
        h.setBlock(rel, state);
        BlockPos at = h.absolutePos(rel);
        CreativeSourceBlockEntity s = (CreativeSourceBlockEntity) h.getLevel().getBlockEntity(at);
        CompoundTag st = s.settings().copy();
        settings.accept(st);
        s.applySettings(st);
        grid.ensureDevice(at, h.getLevel().getBlockState(at));
        return at;
    }
}
