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
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.fluids.pipes.GlassFluidPipeBlock;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlock;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.creative.CreativeSourceBlockEntity;
import io.github.bernasdzn.voltaic.content.electrolysis.ElectrodeBlockEntity;
import io.github.bernasdzn.voltaic.content.magnet.ElectromagnetBlock;
import io.github.bernasdzn.voltaic.content.nuclear.HeatExchangerBlock;
import io.github.bernasdzn.voltaic.content.nuclear.Radiation;
import io.github.bernasdzn.voltaic.content.nuclear.Reading;
import io.github.bernasdzn.voltaic.content.nuclear.ReactorGaugeBlockEntity;
import io.github.bernasdzn.voltaic.content.nuclear.ReactorVesselBlock;
import io.github.bernasdzn.voltaic.content.nuclear.ReactorVesselBlockEntity;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.RodDriveDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SlideWireDevice;
import io.github.bernasdzn.voltaic.solver.reactor.Core;
import io.github.bernasdzn.voltaic.solver.reactor.Fuel;
import io.github.bernasdzn.voltaic.solver.reactor.Vessel;
import io.github.bernasdzn.voltaic.util.Placement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The reactor in the world: its water goes round through Create's pipes, its rods hang on a circuit, and what comes out of it stops at concrete. */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public class NuclearGameTests {
    private static BlockPos put(GameTestHelper h, BlockPos at, BlockState state) {
        h.setBlock(at, state);
        BlockPos p = h.absolutePos(at);
        LevelGrid.get(h.getLevel()).ensureDevice(p, h.getLevel().getBlockState(p));
        return p;
    }

    private static ReactorVesselBlockEntity vessel(GameTestHelper h, BlockPos at) {
        BlockState s = VoltaicBlocks.REACTOR_VESSEL.getDefaultState();
        h.setBlock(at, s);
        ((ReactorVesselBlock) s.getBlock()).setPlacedBy(h.getLevel(), h.absolutePos(at), s, null, ItemStack.EMPTY);
        return (ReactorVesselBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
    }

    private static BlockState corner(Direction... to) {
        BlockState s = AllBlocks.FLUID_PIPE.getDefaultState();
        for (Direction d : Direction.values()) {
            BooleanProperty p = FluidPipeBlock.PROPERTY_BY_DIRECTION.get(d);
            s = s.setValue(p, java.util.List.of(to).contains(d));
        }
        return s;
    }

    private static BlockState straight(Direction.Axis axis) {
        return AllBlocks.GLASS_FLUID_PIPE.getDefaultState().setValue(GlassFluidPipeBlock.AXIS, axis);
    }

    private static BlockPos source(GameTestHelper h, BlockPos at, double volts) {
        BlockPos src = put(h, at, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
        CreativeSourceBlockEntity s = (CreativeSourceBlockEntity) h.getLevel().getBlockEntity(src);
        CompoundTag st = s.settings().copy();
        st.putDouble("voltage", volts);
        s.applySettings(st);
        return src;
    }

    /**
     * A loop of pipes with a pump, three exchangers under a boiler of 27 tanks with six engines. The rods are drawn until the boiler is at work, with a gauge
     * that tells the heat; then the current of the magnets is cut, and it dies down.
     */
    @GameTest(template = "machine_hall", batch = "reactor", timeoutTicks = 5000)
    public static void aReactorDrivesABoiler(GameTestHelper h) {
        if (RadioGameTests.skip(h, "aReactorDrivesABoiler")) {
            return;
        }
        LevelGrid grid = LevelGrid.get(h.getLevel());
        BlockPos c = new BlockPos(4, 3, 5);
        ReactorVesselBlockEntity be = vessel(h, c);
        Vessel v = be.vessel();
        for (int p = 0; p < Core.PLACES; p++) {
            v.setFuel(p, Fuel.fresh());
        }
        // it has been run up to heat before
        v.pour(20_000, 262);
        BlockPos src = source(h, new BlockPos(1, 2, 1), 120);
        RodDriveDevice[] drives = new RodDriveDevice[Core.BANKS];
        int[][] at = {{0, 0}, {1, 0}, {0, 1}, {-1, 0}, {0, -1}};
        int[] magnets = new int[Core.BANKS];
        for (int b = 0; b < Core.BANKS; b++) {
            BlockPos d = put(h, c.offset(at[b][0], 4, at[b][1]), VoltaicBlocks.ROD_DRIVE.getDefaultState());
            magnets[b] = grid.connect(src, 0, d, 0, Wire.Gauge.MEDIUM, 3) == null ? 0 : 1;
            grid.connect(src, 1, d, 1, Wire.Gauge.MEDIUM, 3);
            drives[b] = (RodDriveDevice) grid.device(d);
        }
        BlockPos gauge = put(h, c.offset(0, 0, -2), VoltaicBlocks.REACTOR_GAUGE.getDefaultState().setValue(Placement.FACE, AttachFace.WALL)
            .setValue(Placement.HORIZONTAL_FACING, Direction.NORTH));
        ((io.github.bernasdzn.voltaic.content.nuclear.ReactorGaugeBlock) VoltaicBlocks.REACTOR_GAUGE.get()).tune(h.getLevel().getBlockState(gauge), h.getLevel(), gauge, 0,
            Reading.WATER.ordinal());
        // the loop, east of it
        int x = c.getX() + 2, z = c.getZ();
        h.setBlock(new BlockPos(x, 5, z), corner(Direction.WEST, Direction.DOWN));
        h.setBlock(new BlockPos(x, 4, z), straight(Direction.Axis.Y));
        h.setBlock(new BlockPos(x, 3, z), corner(Direction.UP, Direction.EAST));
        for (int i = 1; i <= 3; i++) {
            h.setBlock(new BlockPos(x + i, 3, z), VoltaicBlocks.HEAT_EXCHANGER.getDefaultState().setValue(HeatExchangerBlock.AXIS, Direction.Axis.X));
        }
        h.setBlock(new BlockPos(x + 4, 3, z), corner(Direction.WEST, Direction.DOWN));
        h.setBlock(new BlockPos(x + 4, 2, z), corner(Direction.UP, Direction.WEST));
        h.setBlock(new BlockPos(x + 3, 2, z), AllBlocks.MECHANICAL_PUMP.getDefaultState().setValue(PumpBlock.FACING, Direction.WEST));
        for (int i = 0; i < 3; i++) {
            h.setBlock(new BlockPos(x + i, 2, z), straight(Direction.Axis.X));
        }
        h.setBlock(new BlockPos(x + 3, 2, z + 1), AllBlocks.COGWHEEL.getDefaultState().setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.X));
        BlockPos motor = new BlockPos(x + 4, 2, z + 1);
        h.setBlock(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.WEST));
        ((CreativeMotorBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(motor))).getBehaviour(
            com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour.TYPE).setValue(256);
        for (int y = 4; y <= 6; y++) {
            for (int dx = 1; dx <= 3; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    h.setBlock(new BlockPos(x + dx, y, z + dz), AllBlocks.FLUID_TANK.getDefaultState());
                }
            }
        }
        for (int dx = 1; dx <= 3; dx++) {
            for (int y = 5; y <= 6; y++) {
                h.setBlock(new BlockPos(x + dx, y, z + 2), AllBlocks.STEAM_ENGINE.getDefaultState().setValue(SteamEngineBlock.FACE, AttachFace.WALL)
                    .setValue(SteamEngineBlock.FACING, Direction.SOUTH));
            }
        }
        BlockPos tankAt = h.absolutePos(new BlockPos(x + 2, 5, z));
        double[] most = new double[3];
        boolean[] cut = new boolean[1];
        h.onEachTick(() -> {
            var tank = h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, tankAt, Direction.UP);
            if (tank != null) {
                tank.fill(new FluidStack(Fluids.WATER, 200), FluidAction.EXECUTE);
            }
            if (cut[0] || be.isRemoved()) {
                return;
            }
            // somebody at the rods: quicker than the drives until there is power, and then no quicker, or the tubes break now and then
            double doubling = v.core().doubling(), rate = doubling > 0 ? Math.log10(2) * 60 / doubling : -1;
            double up = v.core().watts() < 1e5 ? 0.003 : 1 / (20 * RodDriveDevice.TRAVEL);
            double step = v.core().watts() > 4e8 ? -up : rate > 2 ? -up / 3 : rate < 1 ? up : 0;
            for (RodDriveDevice d : drives) {
                double to = Math.max(0, Math.min(1, d.rod() + step));
                d.restore(to, to, true, 0.5);
            }
            if (h.getTick() % 100 == 0) {
                Voltaic.LOGGER.info("reactor t={} out={} core={} MW hot={} cold={} flow={} full={} bar={} loop={}", h.getTick(), drives[0].rod(), v.core().watts() / 1e6, v.hot(), v.cold(),
                    be.view().flow, v.full(), v.pressure() / 1e5, be.view().exchangers);
            }
        });
        h.startSequence()
            .thenWaitUntil(() -> {
                FluidTankBlockEntity tank = ((FluidTankBlockEntity) h.getLevel().getBlockEntity(tankAt)).getControllerBE();
                h.assertTrue(v.core().watts() > 2e8 && tank.boiler.activeHeat >= 4 && tank.boiler.attachedEngines == 6, "boiler heat " + tank.boiler.activeHeat + ", engines " + tank.boiler.attachedEngines
                    + "; reactor " + Math.round(v.core().watts() / 1e6) + " MW, " + Math.round(v.hot()) + " \u00b0C, flow " + be.view().flow + ", exchangers " + be.view().exchangers);
            })
            .thenExecuteAfter(100, () -> {
                most[0] = v.core().watts();
                double shown = ((ReactorGaugeBlockEntity) h.getLevel().getBlockEntity(gauge)).value();
                h.assertTrue(Math.abs(shown - v.hot()) < 5, "the gauge shows " + shown + " for " + v.hot());
                h.assertTrue(Math.abs(((SlideWireDevice) grid.device(gauge)).place() - v.hot() / 350) < 0.02, "its contact is at " + ((SlideWireDevice) grid.device(gauge)).place());
                h.assertTrue(v.damage() == 0, "tubes broke");
                cut[0] = true;
                h.setBlock(new BlockPos(1, 2, 1), Blocks.AIR);
            })
            .thenExecuteAfter(60, () -> {
                h.assertTrue(drives[0].rod() < 0.01, "rods still " + drives[0].rod() + " out");
                h.assertTrue(v.core().watts() < 0.12 * most[0], "still " + v.core().watts() / 1e6 + " of " + most[0] / 1e6 + " MW");
            })
            .thenSucceed();
    }

    /** Two blocks of concrete are worth a million times the way through air. */
    @GameTest(template = "bench", batch = "radiation", timeoutTicks = 100)
    public static void radiationStopsAtConcrete(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(1, 3, 4));
        Vec3 there = Vec3.atCenterOf(h.absolutePos(new BlockPos(7, 3, 4)));
        Radiation.from(h.getLevel(), at, Vec3.atCenterOf(at), 1000);
        double open = Radiation.at(h.getLevel(), there);
        h.setBlock(new BlockPos(4, 3, 4), Blocks.WHITE_CONCRETE);
        double one = Radiation.at(h.getLevel(), there);
        h.setBlock(new BlockPos(5, 3, 4), Blocks.WHITE_CONCRETE);
        double two = Radiation.at(h.getLevel(), there);
        Radiation.stop(h.getLevel(), at);
        h.assertTrue(Math.abs(open - 1000 / 36.0) < 1, "through air: " + open);
        h.assertTrue(one < open / 500 && one > open / 5000, "behind one block: " + one);
        h.assertTrue(two < one / 500, "behind two: " + two);
        h.succeed();
    }

    /** Yellowcake in a basin with electrodes is only parted while a magnet looks into it. */
    @GameTest(template = "bench", batch = "enriching", timeoutTicks = 900)
    public static void enrichingTakesAMagnet(GameTestHelper h) {
        LevelGrid grid = LevelGrid.get(h.getLevel());
        BlockPos basin = new BlockPos(4, 2, 4);
        h.setBlock(basin, AllBlocks.BASIN.getDefaultState());
        ((BasinBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(basin))).getInputInventory().insertItem(0, VoltaicItems.YELLOWCAKE.asStack(3), false);
        BlockPos electrodes = put(h, basin.above(), VoltaicBlocks.ELECTRODES.getDefaultState());
        BlockPos magnet = put(h, basin.east(), VoltaicBlocks.ELECTROMAGNET.getDefaultState().setValue(ElectromagnetBlock.FACING, Direction.WEST));
        BlockPos src = source(h, new BlockPos(1, 2, 1), 120);
        for (int t = 0; t < 2; t++) {
            grid.connect(src, t, electrodes, t, Wire.Gauge.HEAVY, 3);
        }
        ElectrodeBlockEntity be = (ElectrodeBlockEntity) h.getLevel().getBlockEntity(electrodes);
        h.startSequence()
            .thenExecuteAfter(60, () -> h.assertTrue(be.progress() == 0, "it works without a field"))
            .thenExecute(() -> {
                for (int t = 0; t < 2; t++) {
                    grid.connect(src, t, magnet, t, Wire.Gauge.HEAVY, 3);
                }
            })
            .thenWaitUntil(() -> h.assertTrue(be.progress() > 0.02, "progress " + be.progress() + ", field "
                + ((io.github.bernasdzn.voltaic.content.magnet.AbstractMagnetBlockEntity<?>) h.getLevel().getBlockEntity(magnet)).field()))
            .thenSucceed();
    }

    /** A vessel whose bottom gives way is gone, and its fuel lies molten where it stood. */
    @GameTest(template = "machine_hall", batch = "meltdown", timeoutTicks = 200)
    public static void aMeltdownLeavesCorium(GameTestHelper h) {
        BlockPos c = new BlockPos(8, 3, 8);
        ReactorVesselBlockEntity be = vessel(h, c);
        for (int p = 0; p < 20; p++) {
            be.vessel().setFuel(p, Fuel.fresh());
        }
        double[] d = be.vessel().save();
        d[d.length - 3] = 1;
        d[d.length - 2] = 5000;
        be.vessel().load(d);
        h.succeedWhen(() -> {
            h.assertTrue(!h.getBlockState(c).is(VoltaicBlocks.REACTOR_VESSEL.get()), "it still stands");
            int n = 0;
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-1, -4, -1), c.offset(1, 0, 1))) {
                n += h.getBlockState(p).is(VoltaicBlocks.CORIUM.get()) ? 1 : 0;
            }
            h.assertTrue(n == 8, n + " blocks of corium");
            h.assertTrue(Radiation.at(h.getLevel(), Vec3.atCenterOf(h.absolutePos(c.above(3)))) > 1, "they give off nothing");
        });
    }
}
