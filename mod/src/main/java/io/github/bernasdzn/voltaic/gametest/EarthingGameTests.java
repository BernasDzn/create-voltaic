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
import io.github.bernasdzn.voltaic.content.earthing.EarthLeakageBreakerBlock;
import io.github.bernasdzn.voltaic.content.earthing.EarthStakeBlockEntity;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Frame;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthElectrodeDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthLeakageBreakerDevice;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Earth stakes in real ground, machine frames, and the earth-leakage breaker, in a server world. */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EarthingGameTests {
    private EarthingGameTests() {}

    private static void clear(GameTestHelper h) {
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(7, 4, 7))) {
            h.setBlock(at, Blocks.AIR.defaultBlockState());
        }
    }

    /** A stake standing on a column of {@code soil} three deep, surveyed. */
    private static EarthElectrodeDevice stakeOn(GameTestHelper h, LevelGrid grid, BlockPos rel, BlockState soil) {
        for (int k = 1; k <= 3; k++) {
            h.setBlock(rel.below(k), soil);
        }
        h.setBlock(rel, VoltaicBlocks.EARTH_STAKE.getDefaultState());
        BlockPos at = h.absolutePos(rel);
        grid.ensureDevice(at, h.getLevel().getBlockState(at));
        ((EarthStakeBlockEntity) h.getLevel().getBlockEntity(at)).resurvey();
        return (EarthElectrodeDevice) grid.device(at);
    }

    /** Stakes in clay, loam, sand and on rock: the ground sets the resistance, and water lowers it. */
    @GameTest(template = "bench", timeoutTicks = 100)
    public static void stakesReadTheirGround(GameTestHelper h) {
        if (RadioGameTests.skip(h, "stakesReadTheirGround")) {
            return;
        }
        clear(h);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        EarthElectrodeDevice clay = stakeOn(h, grid, new BlockPos(1, 4, 1), Blocks.CLAY.defaultBlockState());
        EarthElectrodeDevice loam = stakeOn(h, grid, new BlockPos(7, 4, 1), Blocks.DIRT.defaultBlockState());
        EarthElectrodeDevice sand = stakeOn(h, grid, new BlockPos(1, 4, 7), Blocks.SAND.defaultBlockState());
        EarthElectrodeDevice rock = stakeOn(h, grid, new BlockPos(7, 4, 7), Blocks.STONE.defaultBlockState());
        RadioGameTests.log(h, String.format("earth stakes: clay %.1f, loam %.1f, sand %.1f, rock %.0f ohms",
            clay.resistance(), loam.resistance(), sand.resistance(), rock.resistance()));
        h.assertTrue(clay.resistance() < loam.resistance(), "clay earths better than loam");
        h.assertTrue(loam.resistance() < sand.resistance(), "loam earths better than dry sand");
        h.assertTrue(sand.resistance() < rock.resistance(), "a stake can't be driven into rock");
        h.assertTrue(rock.length() < 1, "and only bears on its surface: " + rock.length());
        // water beside the dry sand wets it
        double dry = sand.resistance();
        h.setBlock(new BlockPos(2, 2, 7), Blocks.WATER.defaultBlockState());
        ((EarthStakeBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(1, 4, 7)))).resurvey();
        h.assertTrue(sand.resistance() < 0.5 * dry, "wet sand earths far better: " + sand.resistance() + " vs " + dry);
        h.succeed();
    }

    /**
     * 120 V mains with its neutral earthed at a stake, through an earth-leakage breaker to an
     * electric heater whose element fails to its frame. A villager standing on the ground beside
     * the heater is the only path to earth: the breaker sees the current through it and trips,
     * and the frame goes dead. Then the frame's own earth wire and the breaker survive a reload.
     */
    @GameTest(template = "bench", timeoutTicks = 400)
    public static void leakageBreakerSavesAVillager(GameTestHelper h) {
        if (RadioGameTests.skip(h, "leakageBreakerSavesAVillager")) {
            return;
        }
        clear(h);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        BlockPos src = creativeAc(h, grid, new BlockPos(1, 2, 4), s -> s.putDouble("voltage_rms", 120));
        BlockPos rcdRel = new BlockPos(3, 2, 4), heaterRel = new BlockPos(5, 2, 4);
        h.setBlock(rcdRel, VoltaicBlocks.EARTH_LEAKAGE_BREAKER.getDefaultState()
            .setValue(EarthLeakageBreakerBlock.OPEN, false));
        h.setBlock(heaterRel, VoltaicBlocks.ELECTRIC_HEATER.getDefaultState());
        BlockPos rcd = h.absolutePos(rcdRel), heater = h.absolutePos(heaterRel);
        grid.ensureDevice(rcd, h.getLevel().getBlockState(rcd));
        grid.ensureDevice(heater, h.getLevel().getBlockState(heater));
        EarthElectrodeDevice stake = stakeOn(h, grid, new BlockPos(1, 4, 7), Blocks.DIRT.defaultBlockState());
        BlockPos stakePos = h.absolutePos(new BlockPos(1, 4, 7));
        grid.connect(src, 0, rcd, 0, Wire.Gauge.MEDIUM, 2.5);
        grid.connect(src, 1, rcd, 1, Wire.Gauge.MEDIUM, 2.5);
        grid.connect(rcd, 2, heater, 0, Wire.Gauge.MEDIUM, 2.5);
        grid.connect(rcd, 3, heater, 1, Wire.Gauge.MEDIUM, 2.5);
        grid.connect(src, 1, stakePos, 0, Wire.Gauge.MEDIUM, 3.5);
        Frame frame = grid.device(heater).frame();
        h.assertTrue(frame != null, "the heater has a frame");
        // the heater stands on a dry wooden floor (so its own feet don't earth it); the villager
        // stands on the ground right against the heater's side
        h.setBlock(new BlockPos(5, 1, 4), Blocks.OAK_PLANKS.defaultBlockState());
        h.setBlock(new BlockPos(6, 1, 4), Blocks.DIRT.defaultBlockState());
        double[] felt = {0};
        Vec3 beside = Vec3.atLowerCornerOf(h.absolutePos(heaterRel)).add(1.27, 0, 0.5);
        Villager v = h.spawnWithNoFreeWill(EntityType.VILLAGER, h.relativeVec(beside));
        v.moveTo(beside.x, beside.y, beside.z);

        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(grid.device(rcd) instanceof EarthLeakageBreakerDevice b
                && b.isClosed() && b.loadCurrent() > 1, "the heater runs through the closed breaker"))
            .thenExecute(() -> frame.fail(0))
            .thenWaitUntil(() -> {
                grid.device(rcd); // waits for the tick's solve
                felt[0] = Math.max(felt[0], frame.touchCurrent());
                h.assertTrue(((EarthLeakageBreakerDevice) grid.device(rcd)).isTripped(),
                    "the breaker trips on the current through the villager");
            })
            .thenWaitUntil(() -> h.assertTrue(h.getLevel().getBlockState(rcd).getValue(EarthLeakageBreakerBlock.TRIPPED),
                "the toggle is thrown"))
            .thenExecute(() -> {
                EarthLeakageBreakerDevice b = (EarthLeakageBreakerDevice) grid.device(rcd);
                RadioGameTests.log(h, "earth leakage breaker tripped; stake " + stake.resistance()
                    + " ohms, frame footing " + frame.footingOhms() + " ohms, most through the villager "
                    + felt[0] * 1000 + " mA, villager health " + v.getHealth());
                h.assertTrue(felt[0] > 0.0225, "the villager carried the leak: " + felt[0]);
                h.assertTrue(v.isAlive(), "the villager lives");
                h.assertTrue(!b.isClosed(), "its contacts are open");
            })
            .thenWaitUntil(() -> h.assertTrue(frame.frameVoltage() < 1, "the frame is dead: " + frame.frameVoltage()))
            .thenExecute(() -> {
                // bond the frame to the stake and read everything back as a world load would
                ElectricalBlock eb = (ElectricalBlock) h.getLevel().getBlockState(heater).getBlock();
                int ft = eb.frameTerminal(h.getLevel().getBlockState(heater));
                grid.connect(heater, ft, stakePos, 0, Wire.Gauge.MEDIUM, 4);
                LevelGrid back = LevelGrid.reloaded(grid, h.getLevel().registryAccess());
                h.assertTrue(back.findCable(heater, ft, stakePos, 0) != null, "the frame's earth wire survives a reload");
                h.assertTrue(back.device(heater).frame() != null && back.device(heater).frame().isFaulted(),
                    "and so does the frame, still faulted");
                h.assertTrue(back.device(rcd) instanceof EarthLeakageBreakerDevice r && r.isTripped(),
                    "and the breaker, still tripped");
                h.assertTrue(back.device(stakePos) instanceof EarthElectrodeDevice e
                    && Math.abs(e.resistance() - stake.resistance()) < 1e-6, "and the stake's soil");
            })
            .thenSucceed();
    }

    private static BlockPos creativeAc(GameTestHelper h, LevelGrid grid, BlockPos rel, Consumer<CompoundTag> settings) {
        h.setBlock(rel, VoltaicBlocks.CREATIVE_AC_SOURCE.getDefaultState());
        BlockPos at = h.absolutePos(rel);
        CreativeSourceBlockEntity s = (CreativeSourceBlockEntity) h.getLevel().getBlockEntity(at);
        CompoundTag st = s.settings().copy();
        settings.accept(st);
        s.applySettings(st);
        grid.ensureDevice(at, h.getLevel().getBlockState(at));
        return at;
    }
}
