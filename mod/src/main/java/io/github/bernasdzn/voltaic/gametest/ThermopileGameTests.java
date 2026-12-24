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
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.fan.EncasedFanBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.lamp.LampBlock;
import io.github.bernasdzn.voltaic.content.lamp.LampBulb;
import io.github.bernasdzn.voltaic.content.thermopile.HeatContacts;
import io.github.bernasdzn.voltaic.content.thermopile.ThermopileBlock;
import io.github.bernasdzn.voltaic.content.thermopile.ThermopileBlockEntity;
import io.github.bernasdzn.voltaic.content.thermopile.ThermopileItem;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ThermopileDevice;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The thermopile in the world: what heats and cools it, a bulb run from a campfire, molten cells. */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ThermopileGameTests {
    private ThermopileGameTests() {}

    private static final BlockPos FIRE = new BlockPos(4, 2, 4), PILE = FIRE.above();

    private static void clear(GameTestHelper h) {
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(7, 6, 7))) {
            h.setBlock(at, Blocks.AIR.defaultBlockState());
        }
    }

    private static ThermopileDevice device(GameTestHelper h) {
        ThermopileDevice d = (ThermopileDevice) LevelGrid.get(h.getLevel()).device(h.absolutePos(PILE));
        h.assertTrue(d != null, "its device isn't there yet");
        return d;
    }

    private static HeatContacts contacts(GameTestHelper h) {
        return HeatContacts.of(h.getLevel(), h.absolutePos(PILE));
    }

    private static ThermopileBlockEntity entity(GameTestHelper h) {
        return (ThermopileBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(PILE));
    }

    /** A pile on a campfire warms up by itself and lights a 12 V bulb; the comparator reads its hot plate. */
    @GameTest(template = "bench", timeoutTicks = 8000)
    public static void thermopileLightsABulb(GameTestHelper h) {
        if (RadioGameTests.skip(h, "thermopileLightsABulb")) {
            return;
        }
        clear(h);
        BlockPos lampRel = new BlockPos(2, 2, 4);
        h.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState());
        h.setBlock(PILE, VoltaicBlocks.THERMOPILE.getDefaultState());
        h.setBlock(lampRel, VoltaicBlocks.INCANDESCENT_LAMP.getDefaultState().setValue(LampBlock.FACING, Direction.UP)
            .setValue(LampBlock.BULB, LampBulb.V12_10W));
        BlockPos pile = h.absolutePos(PILE), lamp = h.absolutePos(lampRel);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        grid.ensureDevice(pile, h.getLevel().getBlockState(pile));
        grid.ensureDevice(lamp, h.getLevel().getBlockState(lamp));
        grid.connect(pile, 0, lamp, 0, Wire.Gauge.LIGHT, 3);
        grid.connect(pile, 1, lamp, 1, Wire.Gauge.LIGHT, 3);
        h.startSequence()
            .thenWaitUntil(() -> {
                ThermopileDevice d = device(h);
                h.assertTrue(d.hotTemperature() > 285 && d.hotTemperature() < 340, "hot plate " + d.hotTemperature());
                h.assertTrue(d.voltage() > 8 && d.outputPower() > 5, "gives " + d.voltage() + " V, " + d.outputPower() + " W");
                h.assertTrue(((LampDevice) grid.device(lamp)).brightness() > 0.2, "the bulb glows: "
                    + ((LampDevice) grid.device(lamp)).brightness());
                h.assertTrue(entity(h).readoutCurrent() > 0, "current given counts as positive");
                int signal = h.getLevel().getBlockState(pile).getAnalogOutputSignal(h.getLevel(), pile);
                h.assertTrue(signal == 9 || signal == 10, "comparator " + signal);
                List<Component> goggles = new ArrayList<>();
                h.assertTrue(entity(h).addToGoggleTooltip(goggles, false) && goggles.size() >= 9, "goggles " + goggles);
            })
            .thenExecute(() -> {
                LevelGrid back = LevelGrid.reloaded(grid, h.getLevel().registryAccess());
                h.assertTrue(back.device(pile) instanceof ThermopileDevice d
                    && Math.abs(d.hotTemperature() - device(h).hotTemperature()) < 1e-6
                    && d.hotReservoir() == 650 && d.coldConductance() == device(h).coldConductance(),
                    "a reload keeps it warm");
                h.assertTrue(back.findCable(pile, 0, lamp, 0) != null, "and its wires");
                // out goes the fire
                h.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false));
            })
            .thenWaitUntil(() -> h.assertTrue(device(h).hotTemperature() < 60 && Math.abs(device(h).voltage()) < 1.5,
                "it cools down: " + device(h).hotTemperature()))
            .thenSucceed();
    }

    /** What every neighbour does to the plates. */
    @GameTest(template = "bench", timeoutTicks = 200)
    public static void thermopileFeelsItsNeighbours(GameTestHelper h) {
        if (RadioGameTests.skip(h, "thermopileFeelsItsNeighbours")) {
            return;
        }
        clear(h);
        h.setBlock(PILE, VoltaicBlocks.THERMOPILE.getDefaultState());
        double air = contacts(h).coldTemperature();
        h.assertTrue(contacts(h).coldConductance() >= 6, "five open faces: " + contacts(h));
        h.assertTrue(contacts(h).hotTemperature() < 60, "nothing underneath: " + contacts(h));

        record Heat(BlockState state, double least, double most) {}
        for (Heat heat : List.of(new Heat(Blocks.CAMPFIRE.defaultBlockState(), 650, 650),
            new Heat(Blocks.MAGMA_BLOCK.defaultBlockState(), 480, 480), new Heat(Blocks.LAVA.defaultBlockState(), 1100, 1100),
            new Heat(Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.LIT, true), 320, 320),
            new Heat(AllBlocks.BLAZE_BURNER.getDefaultState().setValue(
                com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HEAT_LEVEL,
                com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel.KINDLED), 620, 620),
            new Heat(Blocks.STONE.defaultBlockState(), air - 5, air + 5),
            new Heat(Blocks.BLUE_ICE.defaultBlockState(), -20, -20))) {
            h.setBlock(FIRE, heat.state);
            double t = contacts(h).hotTemperature();
            h.assertTrue(t >= heat.least - 1e-6 && t <= heat.most + 1e-6, heat.state + " underneath: " + t);
        }
        h.setBlock(FIRE, Blocks.STONE.defaultBlockState());

        double open = contacts(h).coldConductance();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            h.setBlock(PILE.relative(d), Blocks.STONE.defaultBlockState());
        }
        double walled = contacts(h).coldConductance();
        h.assertTrue(walled < 0.45 * open, "walls keep the air still: " + open + " to " + walled);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            h.setBlock(PILE.relative(d), Blocks.PACKED_ICE.defaultBlockState());
        }
        h.assertTrue(contacts(h).coldTemperature() < 0, "ice: " + contacts(h));
        h.setBlock(PILE.north(), Blocks.MAGMA_BLOCK.defaultBlockState());
        h.assertTrue(contacts(h).coldTemperature() > 0, "magma at its side: " + contacts(h));
        clear(h);
        h.succeed();
    }

    /** An Encased Fan cools it, at the speed it turns, and one behind a wall doesn't. */
    @GameTest(template = "bench", timeoutTicks = 600)
    public static void fanCoolsAThermopile(GameTestHelper h) {
        if (RadioGameTests.skip(h, "fanCoolsAThermopile")) {
            return;
        }
        clear(h);
        h.setBlock(PILE, VoltaicBlocks.THERMOPILE.getDefaultState());
        double still = contacts(h).coldConductance();
        BlockPos fan = PILE.west(2), motor = fan.west();
        h.setBlock(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.EAST));
        h.setBlock(fan, AllBlocks.ENCASED_FAN.getDefaultState().setValue(EncasedFanBlock.FACING, Direction.EAST));
        double[] blown = new double[1];
        h.startSequence()
            .thenWaitUntil(() -> {
                blown[0] = contacts(h).coldConductance();
                h.assertTrue(blown[0] > 1.6 * still, "the fan blows on it: " + still + " to " + blown[0]);
            })
            .thenExecute(() -> h.setBlock(PILE.west(), Blocks.GLASS.defaultBlockState()))
            .thenWaitUntil(() -> h.assertTrue(contacts(h).coldConductance() < still, "glass stops the wind: " + contacts(h)))
            .thenExecute(() -> clear(h))
            .thenSucceed();
    }

    /** Lava melts the cells, the item keeps the damage, and zinc mends it. */
    @GameTest(template = "bench", timeoutTicks = 3000)
    public static void lavaMeltsAThermopile(GameTestHelper h) {
        if (RadioGameTests.skip(h, "lavaMeltsAThermopile")) {
            return;
        }
        clear(h);
        // held in on all sides, so that it stays where it is
        for (Direction d : Direction.Plane.HORIZONTAL) {
            h.setBlock(FIRE.relative(d), Blocks.STONE.defaultBlockState());
        }
        h.setBlock(FIRE, Blocks.LAVA.defaultBlockState());
        h.setBlock(PILE, VoltaicBlocks.THERMOPILE.getDefaultState());
        BlockPos pile = h.absolutePos(PILE);
        TestCleanup.removeOnFinish(h, h.absolutePos(FIRE));
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(h.getLevel().getBlockState(pile).getValue(ThermopileBlock.BURNT),
                "at " + device(h).hotTemperature()))
            .thenWaitUntil(() -> {
                List<ItemStack> drops = Block.getDrops(h.getLevel().getBlockState(pile), h.getLevel(), pile, entity(h));
                h.assertTrue(drops.size() == 1 && ThermopileItem.wear(drops.get(0)) == 1, "drops " + drops);

                // placed again it is still molten
                h.setBlock(FIRE, Blocks.STONE.defaultBlockState());
                h.getLevel().setBlock(pile, Blocks.AIR.defaultBlockState(), 3);
                Player player = h.makeMockPlayer(GameType.SURVIVAL);
                player.setItemInHand(InteractionHand.MAIN_HAND, drops.get(0));
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pile.below()).add(0, 0.5, 0), Direction.UP,
                    pile.below(), false);
                drops.get(0).useOn(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, drops.get(0), hit));
                BlockState state = h.getLevel().getBlockState(pile);
                h.assertTrue(state.is(VoltaicBlocks.THERMOPILE.get()) && state.getValue(ThermopileBlock.BURNT),
                    "placed again: " + state);
            })
            .thenWaitUntil(() -> h.assertTrue(device(h).isBurnt(), "the device knows"))
            .thenWaitUntil(() -> {
                Player player = h.makeMockPlayer(GameType.SURVIVAL);
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pile), Direction.UP, pile, false);
                ItemStack zinc = new ItemStack(AllItems.ZINC_INGOT.get(), 1);
                player.setItemInHand(InteractionHand.MAIN_HAND, zinc);
                h.getLevel().getBlockState(pile).useItemOn(zinc, h.getLevel(), player, InteractionHand.MAIN_HAND, hit);
                h.assertTrue(zinc.getCount() == 1 && device(h).isBurnt(), "one ingot is too few");
                zinc.setCount(5);
                h.getLevel().getBlockState(pile).useItemOn(zinc, h.getLevel(), player, InteractionHand.MAIN_HAND, hit);
                h.assertTrue(zinc.getCount() == 3 && !device(h).isBurnt()
                    && !h.getLevel().getBlockState(pile).getValue(ThermopileBlock.BURNT), "two mend it: " + zinc);
            })
            .thenWaitUntil(() -> {
                List<ItemStack> drops = Block.getDrops(h.getLevel().getBlockState(pile), h.getLevel(), pile, entity(h));
                h.assertTrue(drops.size() == 1 && ItemStack.isSameItemSameComponents(drops.get(0),
                    VoltaicBlocks.THERMOPILE.asStack()), "a mended one stacks with new ones: " + drops.get(0).getComponentsPatch());
            })
            .thenSucceed();
    }
}
