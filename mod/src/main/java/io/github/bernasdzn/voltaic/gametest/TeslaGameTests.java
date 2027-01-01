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
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.creative.CreativeSourceBlockEntity;
import io.github.bernasdzn.voltaic.content.earthing.EarthStakeBlockEntity;
import io.github.bernasdzn.voltaic.content.tesla.DischargeTubeBlock;
import io.github.bernasdzn.voltaic.content.tesla.TeslaCoilBlock;
import io.github.bernasdzn.voltaic.content.tesla.TeslaCoilBlockEntity;
import io.github.bernasdzn.voltaic.content.tesla.ToroidBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TeslaCoilDevice;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Tesla coil in the world: what stands on it, what its sparks do, what lights and runs near it with no wire. */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public class TeslaGameTests {
    private static final BlockPos FOOT = new BlockPos(4, 2, 4);

    private static BlockPos put(GameTestHelper h, BlockPos at, BlockState state) {
        h.setBlock(at, state);
        BlockPos p = h.absolutePos(at);
        LevelGrid.get(h.getLevel()).ensureDevice(p, h.getLevel().getBlockState(p));
        return p;
    }

    /** A coil two windings tall in the middle of the bench, on 240 V and a shaft, with a stake in clay. */
    private static BlockPos coil(GameTestHelper h, int rpm, boolean point) {
        LevelGrid grid = LevelGrid.get(h.getLevel());
        BlockState foot = VoltaicBlocks.TESLA_COIL.getDefaultState().setValue(HorizontalKineticBlock.HORIZONTAL_FACING, Direction.NORTH);
        BlockPos coil = put(h, FOOT, foot);
        ((TeslaCoilBlock) foot.getBlock()).setPlacedBy(h.getLevel(), coil, foot, null, net.minecraft.world.item.ItemStack.EMPTY);
        h.setBlock(FOOT.above(1), VoltaicBlocks.SECONDARY_WINDING.getDefaultState());
        h.setBlock(FOOT.above(2), VoltaicBlocks.SECONDARY_WINDING.getDefaultState());
        h.setBlock(FOOT.above(3), VoltaicBlocks.TOROID.getDefaultState().setValue(ToroidBlock.POINT, point));
        h.setBlock(FOOT.south(), AllBlocks.SHAFT.getDefaultState().setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.Z));
        h.setBlock(FOOT.south(2), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.NORTH));
        ((CreativeMotorBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(FOOT.south(2)))).getBehaviour(
            com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour.TYPE).setValue(rpm);
        BlockPos src = put(h, new BlockPos(1, 2, 1), VoltaicBlocks.CREATIVE_AC_SOURCE.getDefaultState());
        CreativeSourceBlockEntity s = (CreativeSourceBlockEntity) h.getLevel().getBlockEntity(src);
        CompoundTag st = s.settings().copy();
        st.putDouble("voltage_rms", 240);
        s.applySettings(st);
        h.setBlock(new BlockPos(7, 1, 1), Blocks.CLAY);
        BlockPos stake = put(h, new BlockPos(7, 2, 1), VoltaicBlocks.EARTH_STAKE.getDefaultState());
        ((EarthStakeBlockEntity) h.getLevel().getBlockEntity(stake)).resurvey();
        for (int t = 0; t < 2; t++) {
            grid.connect(src, t, coil, t, Wire.Gauge.HEAVY, 3);
        }
        grid.connect(coil, ((ElectricalBlock) foot.getBlock()).frameTerminal(foot), stake, 0, Wire.Gauge.MEDIUM, 3);
        // the primary's tap, for two windings
        TeslaCoilBlock block = (TeslaCoilBlock) foot.getBlock();
        block.tune(foot, h.getLevel(), coil, 0, (int) Math.round((TeslaCoilDevice.matchingTurns(2, true) + 0.3 - 1) / TeslaCoilBlock.STEP));
        return coil;
    }

    private static TeslaCoilDevice device(GameTestHelper h, BlockPos coil) {
        return (TeslaCoilDevice) LevelGrid.get(h.getLevel()).device(coil);
    }

    private static Zombie zombie(GameTestHelper h, BlockPos at, boolean mail) {
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, at);
        z.setPersistenceRequired();
        z.setItemSlot(EquipmentSlot.HEAD, (mail ? Items.CHAINMAIL_HELMET : Items.LEATHER_HELMET).getDefaultInstance());
        if (mail) {
            z.setItemSlot(EquipmentSlot.CHEST, Items.CHAINMAIL_CHESTPLATE.getDefaultInstance());
            z.setItemSlot(EquipmentSlot.LEGS, Items.CHAINMAIL_LEGGINGS.getDefaultInstance());
            z.setItemSlot(EquipmentSlot.FEET, Items.CHAINMAIL_BOOTS.getDefaultInstance());
        }
        return z;
    }

    /** It lights a tube, kills a zombie but not one in chain mail, hits a lightning rod, and a redstone signal stops it. */
    // (where each spark goes is luck: once the rod took so many that the zombie still stood after 45 s)
    @GameTest(template = "bench", batch = "tesla1", timeoutTicks = 3600, skyAccess = true)
    public static void aTeslaCoilThrowsSparks(GameTestHelper h) {
        if (RadioGameTests.skip(h, "aTeslaCoilThrowsSparks")) {
            return;
        }
        BlockPos coil = coil(h, 256, true);
        BlockPos tube = new BlockPos(8, 2, 8), rod = new BlockPos(1, 6, 4);
        h.setBlock(tube, VoltaicBlocks.DISCHARGE_TUBE.getDefaultState());
        for (int y = 2; y < 6; y++) {
            h.setBlock(rod.atY(y), Blocks.OAK_PLANKS);
        }
        h.setBlock(rod, Blocks.LIGHTNING_ROD);
        Zombie bare = zombie(h, new BlockPos(4, 2, 2), false), mailed = zombie(h, new BlockPos(6, 2, 7), true);
        int[] pulses = new int[1];
        h.onEachTick(() -> pulses[0] += h.getBlockState(rod).is(Blocks.LIGHTNING_ROD)
            && h.getBlockState(rod).getValue(net.minecraft.world.level.block.LightningRodBlock.POWERED) ? 1 : 0);
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(device(h, coil).sparkLength() > 2, "sparks: " + device(h, coil).sparkLength() + " m"))
            .thenWaitUntil(() -> h.assertTrue(h.getBlockState(FOOT.above(3)).getValue(ToroidBlock.LIT), "it lights the place"))
            .thenWaitUntil(() -> h.assertTrue(h.getBlockState(tube).getValue(DischargeTubeBlock.GLOW) > 3, "the tube glows"))
            .thenWaitUntil(() -> h.assertTrue(!bare.isAlive(), "the zombie regrets it: " + bare.getHealth() + ", struck " + device(h, coil).struckJoules() + " J, sparks " + device(h, coil).sparkLength() + " m, rod " + pulses[0]))
            .thenWaitUntil(() -> h.assertTrue(pulses[0] > 0, "the rod is hit"))
            .thenExecute(() -> {
                TeslaCoilDevice d = device(h, coil);
                RadioGameTests.log(h, "takes " + d.watts() + " W, " + d.topVolts() + " V on top, sparks " + d.sparkLength() + " m, earth " + d.earthOhms());
                h.assertTrue(mailed.getHealth() == mailed.getMaxHealth(), "chain mail keeps the sparks out");
                h.assertTrue(d.earthOhms() < 2000, "its earth is found: " + d.earthOhms());
                TeslaCoilDevice back = (TeslaCoilDevice) LevelGrid.reloaded(LevelGrid.get(h.getLevel()), h.getLevel().registryAccess()).device(coil);
                h.assertTrue(back.turns() == d.turns() && back.blocks() == 2 && back.hasToroid() && back.hasPoint(), "it is saved");
                h.setBlock(FOOT.offset(-1, 0, -2), Blocks.REDSTONE_BLOCK);
            })
            .thenWaitUntil(() -> {
                h.assertTrue(((TeslaCoilBlockEntity) h.getLevel().getBlockEntity(coil)).bangs() == 0, "redstone stops it");
                h.assertTrue(h.getBlockState(tube).getValue(DischargeTubeBlock.GLOW) == 0, "the tube is dark");
                h.assertTrue(!h.getBlockState(FOOT.above(3)).getValue(ToroidBlock.LIT), "so is the toroid");
            })
            .thenExecute(() -> {
                bare.discard();
                mailed.discard();
            })
            .thenSucceed();
    }

    /** With its point down it makes no sparks, and a second coil lights a lamp from what it sends. */
    @GameTest(template = "bench", batch = "tesla2", timeoutTicks = 900, skyAccess = true)
    public static void aTeslaCoilLightsALampWithoutWires(GameTestHelper h) {
        if (RadioGameTests.skip(h, "aTeslaCoilLightsALampWithoutWires")) {
            return;
        }
        BlockPos coil = coil(h, 128, false);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        BlockPos at = new BlockPos(1, 2, 7);
        BlockPos other = put(h, at, VoltaicBlocks.RECEIVING_COIL.getDefaultState());
        h.setBlock(at.above(1), VoltaicBlocks.SECONDARY_WINDING.getDefaultState());
        h.setBlock(at.above(2), VoltaicBlocks.SECONDARY_WINDING.getDefaultState());
        h.setBlock(at.above(3), VoltaicBlocks.TOROID.getDefaultState().setValue(ToroidBlock.POINT, false));
        BlockPos lamp = put(h, new BlockPos(3, 2, 8), VoltaicBlocks.INCANDESCENT_LAMP.getDefaultState());
        for (int t = 0; t < 2; t++) {
            grid.connect(other, t, lamp, t, Wire.Gauge.MEDIUM, 2);
        }
        h.setBlock(new BlockPos(1, 1, 6), Blocks.CLAY);
        BlockPos stake = put(h, new BlockPos(1, 2, 6), VoltaicBlocks.EARTH_STAKE.getDefaultState());
        ((EarthStakeBlockEntity) h.getLevel().getBlockEntity(stake)).resurvey();
        BlockState os = h.getLevel().getBlockState(other);
        grid.connect(other, ((ElectricalBlock) os.getBlock()).frameTerminal(os), stake, 0, Wire.Gauge.MEDIUM, 1);
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(((LampDevice) grid.device(lamp)).brightness() > 0.5, "the lamp is lit: "
                + ((LampDevice) grid.device(lamp)).brightness()))
            .thenExecute(() -> h.assertTrue(device(h, coil).sparkLength() < 0.05, "no sparks: " + device(h, coil).sparkLength()))
            .thenSucceed();
    }
}
