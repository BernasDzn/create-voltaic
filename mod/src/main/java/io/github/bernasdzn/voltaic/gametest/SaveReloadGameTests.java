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
import io.github.bernasdzn.voltaic.content.lamp.LedColour;
import io.github.bernasdzn.voltaic.content.lamp.LedPilotLightBlock;
import io.github.bernasdzn.voltaic.grid.DeviceCodecs;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.LedDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LoudspeakerDevice;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Leaving to the title screen and coming back reads the grid back from its save. Bernas's
 * computer lost every wire to its LED pilot lights that way: the LED device had no codec, so it
 * was left out of the save and its wires were dropped as "no device" on load.
 */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SaveReloadGameTests {
    private SaveReloadGameTests() {}

    /**
     * Wires a supply to an LED pilot light and a horn speaker, saves the grid and reads it back
     * as a world load would: every wire and device must still be there. No waiting at all.
     */
    @GameTest(template = "bench", timeoutTicks = 100)
    public static void wiresToLedsSurviveReload(GameTestHelper h) {
        if (RadioGameTests.skip(h, "wiresToLedsSurviveReload")) {
            return;
        }
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(7, 4, 7))) {
            h.setBlock(at, Blocks.AIR.defaultBlockState());
        }
        BlockPos srcRel = new BlockPos(2, 2, 2), ledRel = new BlockPos(5, 2, 2), hornRel = new BlockPos(5, 2, 5);
        h.setBlock(srcRel, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
        h.setBlock(ledRel, VoltaicBlocks.LED_PILOT_LIGHT.getDefaultState()
            .setValue(LedPilotLightBlock.RATING, 2).setValue(LedPilotLightBlock.COLOR, LedColour.GREEN));
        h.setBlock(hornRel, VoltaicBlocks.HORN_SPEAKER.getDefaultState());
        BlockPos src = h.absolutePos(srcRel), led = h.absolutePos(ledRel), horn = h.absolutePos(hornRel);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        for (BlockPos p : List.of(src, led, horn)) {
            grid.ensureDevice(p, h.getLevel().getBlockState(p));
        }
        grid.connect(src, 0, led, 0, Wire.Gauge.LIGHT, 3.5);
        grid.connect(src, 1, led, 1, Wire.Gauge.LIGHT, 3.5);
        grid.connect(led, 0, horn, 0, Wire.Gauge.LIGHT, 4);
        grid.connect(led, 1, horn, 1, Wire.Gauge.LIGHT, 4);
        LedDevice before = (LedDevice) grid.device(led);

        LevelGrid back = LevelGrid.reloaded(grid, h.getLevel().registryAccess());
        h.assertTrue(back.findCable(src, 0, led, 0) != null && back.findCable(src, 1, led, 1) != null,
            "the supply's wires to the LED survive a reload");
        h.assertTrue(back.findCable(led, 0, horn, 0) != null && back.findCable(led, 1, horn, 1) != null,
            "the wires to the horn speaker survive a reload");
        h.assertTrue(back.device(led) instanceof LedDevice d && d.colour() == before.colour()
            && d.ratedVoltage() == before.ratedVoltage() && !d.isBurnt(), "the LED keeps its colour and rating");
        h.assertTrue(back.device(horn) instanceof LoudspeakerDevice, "the horn speaker is saved");
        h.succeed();
    }

    /** Every Voltaic block's device must be saveable, or its wires vanish on the next world load. */
    @GameTest(template = "bench", timeoutTicks = 100)
    public static void everyBlockDeviceHasACodec(GameTestHelper h) {
        if (RadioGameTests.skip(h, "everyBlockDeviceHasACodec")) {
            return;
        }
        Set<String> missing = new TreeSet<>();
        int checked = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            ResourceLocation key = BuiltInRegistries.BLOCK.getKey(block);
            if (!key.getNamespace().equals(Voltaic.MOD_ID) || !(block instanceof ElectricalBlock eb)) {
                continue;
            }
            BlockState state = block.defaultBlockState();
            List<Device> devices = new ArrayList<>();
            try {
                if (eb.auxPortStart(state) >= 0) {
                    devices.addAll(List.of(eb.createDevices(1L, 2L, state)));
                } else {
                    devices.add(eb.createDevice(1L, state));
                }
            } catch (RuntimeException e) {
                continue; // needs its block entity's data (a board before its card): covered elsewhere
            }
            for (Device d : devices) {
                if (d != null) {
                    checked++;
                    if (DeviceCodecs.save(d) == null) {
                        missing.add(key.getPath() + " (" + d.getClass().getSimpleName() + ")");
                    }
                }
            }
        }
        h.assertTrue(checked > 10, "found the electrical blocks (" + checked + ")");
        h.assertTrue(missing.isEmpty(), "devices with no save codec: " + missing);
        h.succeed();
    }
}
