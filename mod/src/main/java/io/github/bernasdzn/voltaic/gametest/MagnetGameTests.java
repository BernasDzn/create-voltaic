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
import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.creative.CreativeSourceBlockEntity;
import io.github.bernasdzn.voltaic.content.magnet.ElectromagnetBlock;
import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.content.magnet.ElectromagnetBlockEntity;
import io.github.bernasdzn.voltaic.content.magnet.LiftingMagnetBlock;
import io.github.bernasdzn.voltaic.content.magnet.LiftingMagnetBlockEntity;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.ElectromagnetDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LiftingMagnetDevice;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The electromagnet on a real 120 V supply: its field builds through its inductance (seconds),
 * so every test waits on the solved field, never on a fixed number of ticks.
 */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MagnetGameTests {
    private MagnetGameTests() {}

    /** A creative supply wired to a hanging magnet. */
    private record Rig(LevelGrid grid, BlockPos src, BlockPos magnet) {
        ElectromagnetDevice device() {
            return (ElectromagnetDevice) grid.device(magnet);
        }
    }

    private static final BlockPos SRC = new BlockPos(2, 2, 2);
    private static final BlockPos MAGNET = new BlockPos(5, 4, 2);

    /** Clears the bench, puts a face-down magnet at {@link #MAGNET} and wires it to a 120 V supply. */
    private static Rig rig(GameTestHelper h) {
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(7, 5, 7))) {
            h.setBlock(at, Blocks.AIR.defaultBlockState());
        }
        h.setBlock(SRC, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
        h.setBlock(MAGNET, VoltaicBlocks.ELECTROMAGNET.getDefaultState().setValue(ElectromagnetBlock.FACING, Direction.DOWN));
        BlockPos src = h.absolutePos(SRC), magnet = h.absolutePos(MAGNET);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        grid.ensureDevice(src, h.getLevel().getBlockState(src));
        grid.ensureDevice(magnet, h.getLevel().getBlockState(magnet));
        if (h.getLevel().getBlockEntity(src) instanceof CreativeSourceBlockEntity be) {
            CompoundTag s = be.settings();
            s.putDouble("voltage", 120);
            be.applySettings(s);
        } else {
            h.fail("no creative supply at " + src);
        }
        grid.connect(src, 0, magnet, 0, Wire.Gauge.HEAVY, 4);
        grid.connect(src, 1, magnet, 1, Wire.Gauge.HEAVY, 4);
        return new Rig(grid, src, magnet);
    }

    private static ElectromagnetBlockEntity magnetBe(GameTestHelper h, BlockPos magnet) {
        return (ElectromagnetBlockEntity) h.getLevel().getBlockEntity(magnet);
    }

    /** Opens the circuit by cutting the + wire. */
    private static void switchOff(GameTestHelper h, Rig rig) {
        CableLink link = rig.grid().findCable(rig.src(), 0, rig.magnet(), 0);
        h.assertTrue(link != null, "the + wire is there to cut");
        rig.grid().disconnect(link);
    }

    private static int count(ElectromagnetBlockEntity be, net.minecraft.world.item.Item item) {
        int n = 0;
        for (int i = 0; i < ElectromagnetBlockEntity.SLOTS; i++) {
            ItemStack s = be.heldItems().getStackInSlot(i);
            n += s.is(item) ? s.getCount() : 0;
        }
        return n;
    }

    private static List<ItemEntity> items(GameTestHelper h, Rig rig, net.minecraft.world.item.Item item) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(rig.magnet()).inflate(3, 4, 3),
            e -> e.getItem().is(item));
    }

    private static void spawn(GameTestHelper h, Rig rig, ItemStack stack, double below) {
        // below the face (the magnet's lower side) by {@code below} metres, to the item's centre
        Vec3 at = Vec3.atCenterOf(rig.magnet()).add(0, -0.5 - below - 0.125, 0);
        h.getLevel().addFreshEntity(new ItemEntity(h.getLevel(), at.x, at.y, at.z, stack, 0, 0, 0));
    }

    /**
     * With the field up, an iron ingot dropped 15 cm under the face is pulled into the magnet's
     * held slots, and a cobblestone dropped beside it just falls.
     */
    @GameTest(template = "bench", timeoutTicks = 1200)
    public static void electromagnetLiftsIronNotStone(GameTestHelper h) {
        if (RadioGameTests.skip(h, "electromagnetLiftsIronNotStone")) {
            return;
        }
        Rig rig = rig(h);
        ElectromagnetBlockEntity be = magnetBe(h, rig.magnet());
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(rig.device().faceField() > 0.3,
                "the field builds through the inductance: " + rig.device().faceField() + " T"))
            .thenExecute(() -> {
                spawn(h, rig, new ItemStack(Items.IRON_INGOT), 0.15);
                spawn(h, rig, new ItemStack(Items.COBBLESTONE), 0.15);
            })
            .thenWaitUntil(() -> h.assertTrue(count(be, Items.IRON_INGOT) == 1, "the iron ingot is held"))
            .thenWaitUntil(() -> h.assertTrue(items(h, rig, Items.COBBLESTONE).stream()
                .anyMatch(e -> e.getY() < rig.magnet().getY() - 1.5), "the cobblestone fell"))
            .thenExecute(() -> h.assertTrue(count(be, Items.COBBLESTONE) == 0, "stone is not held"))
            .thenSucceed();
    }

    /** What the magnet holds drops as items when the circuit opens and the field collapses. */
    @GameTest(template = "bench", timeoutTicks = 1200)
    public static void heldItemsDropWhenSwitchedOff(GameTestHelper h) {
        if (RadioGameTests.skip(h, "heldItemsDropWhenSwitchedOff")) {
            return;
        }
        Rig rig = rig(h);
        ElectromagnetBlockEntity be = magnetBe(h, rig.magnet());
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(rig.device().faceField() > 0.3, "the field builds"))
            .thenExecute(() -> spawn(h, rig, new ItemStack(Items.IRON_INGOT, 3), 0.15))
            .thenWaitUntil(() -> h.assertTrue(count(be, Items.IRON_INGOT) == 3, "the ingots are held"))
            .thenExecute(() -> switchOff(h, rig))
            .thenWaitUntil(() -> h.assertTrue(count(be, Items.IRON_INGOT) == 0
                && items(h, rig, Items.IRON_INGOT).stream().mapToInt(e -> e.getItem().getCount()).sum() == 3,
                "the ingots drop as items"))
            .thenSucceed();
    }

    /**
     * An anvil placed under the energised magnet, with nothing under it, stays up (the magnet
     * holds it and the block does not start to fall); with the circuit open it falls and lands.
     */
    @GameTest(template = "bench", timeoutTicks = 1200)
    public static void anvilHeldThenDrops(GameTestHelper h) {
        if (RadioGameTests.skip(h, "anvilHeldThenDrops")) {
            return;
        }
        Rig rig = rig(h);
        BlockPos anvil = MAGNET.below();
        ElectromagnetBlockEntity be = magnetBe(h, rig.magnet());
        int[] settled = {0};
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(rig.device().faceField() > 0.3, "the field builds"))
            .thenExecute(() -> h.setBlock(anvil, Blocks.ANVIL.defaultBlockState()))
            .thenWaitUntil(() -> h.assertTrue(be.holdsBlockInFront(), "the magnet holds the anvil: face " + rig.device().faceField() + " T, gap " + rig.device().gapField() + " T, pull " + rig.device().loadForce() + " N"))
            .thenExecute(() -> h.onEachTick(() -> {
                if (settled[0] >= 0) {
                    settled[0]++;
                    if (!h.getLevel().getBlockState(h.absolutePos(anvil)).is(Blocks.ANVIL)) {
                        h.fail("the anvil left while the magnet should hold it");
                    }
                }
            }))
            .thenIdle(40)
            .thenExecute(() -> {
                settled[0] = -1;
                h.assertTrue(be.holdsBlockInFront(), "still held after two seconds");
                switchOff(h, rig);
            })
            .thenWaitUntil(() -> h.assertTrue(h.getLevel().getBlockState(h.absolutePos(anvil)).isAir()
                && h.getLevel().getBlockState(h.absolutePos(anvil.below())).is(Blocks.ANVIL),
                "the anvil falls and lands one block lower"))
            .thenSucceed();
    }

    /**
     * A Create depot under the magnet, with iron on it: the iron is lifted off into the held slots,
     * and an automation (funnel, arm, hopper) sees it through the item handler capability, which
     * takes things out but never puts them in.
     */
    @GameTest(template = "bench", timeoutTicks = 1200)
    public static void depotIronPickedOff(GameTestHelper h) {
        if (RadioGameTests.skip(h, "depotIronPickedOff")) {
            return;
        }
        Rig rig = rig(h);
        BlockPos depot = MAGNET.below();
        h.setBlock(depot, AllBlocks.DEPOT.getDefaultState());
        ElectromagnetBlockEntity be = magnetBe(h, rig.magnet());
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(rig.device().faceField() > 0.3, "the field builds"))
            .thenExecute(() -> {
                DepotBlockEntity d = (DepotBlockEntity) h.getBlockEntity(depot);
                d.setHeldItem(new ItemStack(Items.IRON_INGOT, 5));
            })
            .thenWaitUntil(() -> h.assertTrue(count(be, Items.IRON_INGOT) == 5
                && ((DepotBlockEntity) h.getBlockEntity(depot)).getHeldItem().isEmpty(),
                "the ingots leave the depot for the magnet: face " + rig.device().faceField() + " held " + count(be, Items.IRON_INGOT) + " depot " + ((DepotBlockEntity) h.getBlockEntity(depot)).getHeldItem()))
            .thenExecute(() -> {
                IItemHandler handler = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, rig.magnet(), null);
                h.assertTrue(handler != null, "the magnet has an item handler");
                ItemStack rest = new ItemStack(Items.IRON_NUGGET, 3);
                h.assertTrue(handler.insertItem(0, rest, false) == rest && handler.insertItem(1, rest, true) == rest,
                    "nothing can be put in");
                int out = 0;
                for (int i = 0; i < handler.getSlots(); i++) {
                    out += handler.extractItem(i, 64, false).getCount();
                }
                h.assertTrue(out == 5, "automation takes the 5 held ingots out, got " + out);
                h.assertTrue(count(be, Items.IRON_INGOT) == 0, "and the magnet is empty");
            })
            .thenSucceed();
    }

    /**
     * A contraption carries the magnet off (the block is removed as moved by a piston, then put
     * down three blocks away with its saved data, as Create does): no wire is dropped, and the
     * wires now run from the magnet's new place to the same terminals on the supply.
     */
    @GameTest(template = "bench", timeoutTicks = 400)
    public static void festoonWireFollowsMove(GameTestHelper h) {
        if (RadioGameTests.skip(h, "festoonWireFollowsMove")) {
            return;
        }
        Rig rig = rig(h);
        BlockPos newRel = MAGNET.offset(0, 0, 3);
        BlockPos moved = h.absolutePos(newRel);
        h.startSequence()
            .thenIdle(5) // the block entities finish setting up (their behaviours attach) first
            .thenExecute(() -> {
                var level = h.getLevel();
                CompoundTag saved = magnetBe(h, rig.magnet()).saveWithFullMetadata(level.registryAccess());
                h.assertTrue(saved.contains("VoltaicWires"), "the wires are in the block's data: " + saved + " cables " + rig.grid().cablesAt(rig.magnet()).size());
                level.setBlock(rig.magnet(), Blocks.AIR.defaultBlockState(), Block.UPDATE_MOVE_BY_PISTON | Block.UPDATE_ALL);
                h.assertTrue(rig.grid().cablesAt(rig.magnet()).isEmpty(), "the old place has no wires");
                h.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(rig.magnet()).inflate(6)).isEmpty(),
                    "no copper spools were dropped");
                h.setBlock(newRel, VoltaicBlocks.ELECTROMAGNET.getDefaultState());
                level.getBlockEntity(moved).loadWithComponents(saved, level.registryAccess());
            })
            .thenWaitUntil(() -> h.assertTrue(rig.grid().findCable(rig.src(), 0, moved, 0) != null
                && rig.grid().findCable(rig.src(), 1, moved, 1) != null,
                "the wires run from the new place to the same terminals on the supply"))
            .thenExecute(() -> {
                CableLink link = rig.grid().findCable(rig.src(), 0, moved, 0);
                h.assertTrue(link.length() > 2 && link.length() < 8, "with a new length: " + link.length());
                h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(moved).inflate(8)).isEmpty(),
                    "still no spools on the floor");
            })
            .thenWaitUntil(() -> h.assertTrue(rig.grid().device(moved) instanceof ElectromagnetDevice d
                && d.faceField() > 0.3, "and the magnet works where it was put"))
            .thenSucceed();
    }

    // ---- the lifting magnet --------------------------------------------------------------

    /** A creative supply and a hanging lifting magnet, windings not yet wired to the + side. */
    private record LiftRig(LevelGrid grid, BlockPos src, BlockPos magnet) {
        LiftingMagnetDevice device() {
            return (LiftingMagnetDevice) grid.device(magnet);
        }

        /** Closes a switch: + of the supply to the + post of a winding (0 grab, 2 release). */
        void close(int terminal) {
            grid.connect(src, 0, magnet, terminal, Wire.Gauge.HEAVY, 4);
        }

        void open(GameTestHelper h, int terminal) {
            CableLink link = grid.findCable(src, 0, magnet, terminal);
            h.assertTrue(link != null, "the switch is closed");
            grid.disconnect(link);
        }
    }

    private static LiftRig liftRig(GameTestHelper h, BlockPos at, Direction facing) {
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(7, 5, 7))) {
            h.setBlock(p, Blocks.AIR.defaultBlockState());
        }
        h.setBlock(SRC, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
        h.setBlock(at, VoltaicBlocks.LIFTING_MAGNET.getDefaultState().setValue(LiftingMagnetBlock.FACING, facing));
        BlockPos src = h.absolutePos(SRC), magnet = h.absolutePos(at);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        grid.ensureDevice(src, h.getLevel().getBlockState(src));
        grid.ensureDevice(magnet, h.getLevel().getBlockState(magnet));
        if (h.getLevel().getBlockEntity(src) instanceof CreativeSourceBlockEntity be) {
            CompoundTag t = be.settings();
            t.putDouble("voltage", 120);
            be.applySettings(t);
        } else {
            h.fail("no creative supply at " + src);
        }
        // both windings' - posts go to the supply -
        grid.connect(src, 1, magnet, 1, Wire.Gauge.HEAVY, 4);
        grid.connect(src, 1, magnet, 3, Wire.Gauge.HEAVY, 4);
        return new LiftRig(grid, src, magnet);
    }

    private static LiftingMagnetBlockEntity liftBe(GameTestHelper h, BlockPos magnet) {
        return (LiftingMagnetBlockEntity) h.getLevel().getBlockEntity(magnet);
    }

    private static boolean attached(GameTestHelper h, BlockPos magnet, Direction towards) {
        return BlockMovementChecks.isBlockAttachedTowards(h.getLevel().getBlockState(magnet), h.getLevel(), magnet, towards);
    }

    /**
     * Pulse the grab winding until the AlNiCo has turned, then cut the supply: the magnet is still
     * magnetised, holds the iron block under it and a Create contraption would carry it. A pulse
     * on the release winding turns it back and it lets go.
     */
    @GameTest(template = "bench", timeoutTicks = 1500)
    public static void liftingMagnetGrabHoldsWithoutPower(GameTestHelper h) {
        if (RadioGameTests.skip(h, "liftingMagnetGrabHoldsWithoutPower")) {
            return;
        }
        LiftRig rig = liftRig(h, MAGNET, Direction.DOWN);
        h.setBlock(MAGNET.below(), Blocks.IRON_BLOCK.defaultBlockState());
        LiftingMagnetBlockEntity be = liftBe(h, rig.magnet());
        h.startSequence()
            .thenExecute(() -> {
                h.assertTrue(rig.device().magnetisation() < -0.99, "it starts released");
                h.assertTrue(!attached(h, rig.magnet(), Direction.DOWN), "a released magnet attaches nothing");
                rig.close(0);
            })
            .thenWaitUntil(() -> h.assertTrue(rig.device().magnetisation() > 0.9,
                "the grab pulse turns the AlNiCo: m = " + rig.device().magnetisation()))
            .thenExecute(() -> rig.open(h, 0))
            .thenIdle(20)
            .thenWaitUntil(() -> h.assertTrue(rig.device().magnetisation() > 0.9 && be.holdsBlockInFront()
                    && attached(h, rig.magnet(), Direction.DOWN),
                "magnetised, holding and attached with no power: m " + rig.device().magnetisation() + " pull "
                    + rig.device().loadForce() + " N holds " + be.holdsBlockInFront()))
            .thenExecute(() -> {
                h.assertTrue(h.getLevel().getBlockState(rig.magnet()).getValue(LiftingMagnetBlock.MAGNETIZED),
                    "the flag shows red");
                h.assertTrue(attached(h, rig.magnet().below(), Direction.UP),
                    "and the iron block answers for itself towards the magnet");
                h.assertTrue(!attached(h, rig.magnet(), Direction.UP), "only the face counts");
                rig.close(2);
            })
            .thenWaitUntil(() -> h.assertTrue(rig.device().magnetisation() < -0.9,
                "the release pulse turns it back: m = " + rig.device().magnetisation()))
            .thenExecute(() -> rig.open(h, 2))
            .thenWaitUntil(() -> h.assertTrue(!be.holdsBlockInFront() && !attached(h, rig.magnet(), Direction.DOWN)
                    && !h.getLevel().getBlockState(rig.magnet()).getValue(LiftingMagnetBlock.MAGNETIZED),
                "released: nothing attached"))
            .thenSucceed();
    }

    /** A plain electromagnet holds the iron block while powered, yet attaches nothing for a contraption. */
    @GameTest(template = "bench", timeoutTicks = 1200)
    public static void electromagnetNeverAttaches(GameTestHelper h) {
        if (RadioGameTests.skip(h, "electromagnetNeverAttaches")) {
            return;
        }
        Rig rig = rig(h);
        h.setBlock(MAGNET.below(), Blocks.IRON_BLOCK.defaultBlockState());
        ElectromagnetBlockEntity be = magnetBe(h, rig.magnet());
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(be.holdsBlockInFront(), "the powered electromagnet holds the iron block"))
            .thenExecute(() -> {
                h.assertTrue(!attached(h, rig.magnet(), Direction.DOWN), "but it does not attach it");
                h.assertTrue(!attached(h, rig.magnet().below(), Direction.UP), "nor does the block answer for it");
            })
            .thenSucceed();
    }

    /**
     * A contraption carries a magnetised magnet off (saved, removed as moved by a piston, put
     * down elsewhere with its data): the new device is magnetised from its first tick and holds
     * the iron block under the new place.
     */
    @GameTest(template = "bench", timeoutTicks = 1500)
    public static void liftingMagnetSurvivesContraptionMove(GameTestHelper h) {
        if (RadioGameTests.skip(h, "liftingMagnetSurvivesContraptionMove")) {
            return;
        }
        LiftRig rig = liftRig(h, MAGNET, Direction.DOWN);
        BlockPos newRel = MAGNET.offset(0, 0, 3);
        BlockPos moved = h.absolutePos(newRel);
        h.setBlock(newRel.below(), Blocks.IRON_BLOCK.defaultBlockState());
        CompoundTag[] saved = new CompoundTag[1];
        h.startSequence()
            .thenExecute(() -> rig.close(0))
            .thenWaitUntil(() -> h.assertTrue(rig.device().magnetisation() > 0.9, "magnetised"))
            .thenExecute(() -> rig.open(h, 0))
            .thenIdle(5)
            .thenExecute(() -> {
                var level = h.getLevel();
                saved[0] = liftBe(h, rig.magnet()).saveWithFullMetadata(level.registryAccess());
                h.assertTrue(saved[0].getDouble("Magnetization") > 0.9, "the data holds the magnetisation: " + saved[0]);
                level.setBlock(rig.magnet(), Blocks.AIR.defaultBlockState(), Block.UPDATE_MOVE_BY_PISTON | Block.UPDATE_ALL);
                h.setBlock(newRel, VoltaicBlocks.LIFTING_MAGNET.getDefaultState());
                level.getBlockEntity(moved).loadWithComponents(saved[0], level.registryAccess());
            })
            .thenWaitUntil(() -> h.assertTrue(rig.grid().device(moved) instanceof LiftingMagnetDevice, "a device exists"))
            .thenExecute(() -> h.assertTrue(rig.grid().device(moved) instanceof LiftingMagnetDevice d
                && d.magnetisation() > 0.9, "magnetised from its first tick: "
                + ((LiftingMagnetDevice) rig.grid().device(moved)).magnetisation()))
            .thenWaitUntil(() -> h.assertTrue(liftBe(h, moved).holdsBlockInFront()
                    && attached(h, moved, Direction.DOWN),
                "and it holds the iron block under the new place: pull "
                    + ((LiftingMagnetDevice) rig.grid().device(moved)).loadForce() + " N"))
            .thenSucceed();
    }

    /**
     * A mechanical bearing carries a magnetised magnet on a horizontal arm with an iron block
     * under it. Assembling collects the iron block with the magnet (the block's own answer to
     * Create's attachment check); turned half a revolution and disassembled, the iron block is
     * on the magnet's face again, now above it, and the magnet is still magnetised.
     */
    @GameTest(template = "bench", timeoutTicks = 1500)
    public static void liftingMagnetIsCarriedByAGantryOrPulley(GameTestHelper h) {
        if (RadioGameTests.skip(h, "liftingMagnetIsCarriedByAGantryOrPulley")) {
            return;
        }
        BlockPos bearing = new BlockPos(2, 3, 5);
        BlockPos magnetRel = new BlockPos(3, 3, 5);
        LiftRig rig = liftRig(h, magnetRel, Direction.DOWN);
        h.setBlock(magnetRel.below(), Blocks.IRON_BLOCK.defaultBlockState());
        h.setBlock(bearing, AllBlocks.MECHANICAL_BEARING.getDefaultState()
            .setValue(com.simibubi.create.content.contraptions.bearing.BearingBlock.FACING, Direction.EAST));
        BlockPos[] at = new BlockPos[1];
        h.startSequence()
            .thenExecute(() -> rig.close(0))
            .thenWaitUntil(() -> h.assertTrue(rig.device().magnetisation() > 0.9, "magnetised"))
            .thenExecute(() -> rig.open(h, 0))
            .thenWaitUntil(() -> h.assertTrue(liftBe(h, rig.magnet()).holdsBlockInFront(), "holding the iron block"))
            .thenExecute(() -> {
                var be = (MechanicalBearingBlockEntity) h.getBlockEntity(bearing);
                be.assemble();
                h.assertTrue(be.isRunning() && be.getMovedContraption() != null, "the contraption assembled");
                var blocks = be.getMovedContraption().getContraption().getBlocks();
                h.assertTrue(blocks.size() == 2, "the contraption carries the magnet and the iron block: " + blocks.keySet());
                h.assertTrue(h.getLevel().getBlockState(rig.magnet()).isAir()
                    && h.getLevel().getBlockState(rig.magnet().below()).isAir(), "both left the world");
                be.getMovedContraption().setAngle(180);
                be.setAngle(180);
                be.disassemble();
            })
            .thenWaitUntil(() -> {
                // the arm swung round the bearing's axis: the magnet is where it was, face up, iron above
                BlockState state = h.getLevel().getBlockState(rig.magnet());
                h.assertTrue(state.is(VoltaicBlocks.LIFTING_MAGNET.get()), "the magnet is back: " + state);
                Direction f = state.getValue(LiftingMagnetBlock.FACING);
                h.assertTrue(f == Direction.UP, "turned over: " + f);
                h.assertTrue(h.getLevel().getBlockState(rig.magnet().relative(f)).is(Blocks.IRON_BLOCK),
                    "the iron block went with it, to the magnet's face");
                h.assertTrue(h.getLevel().getBlockState(rig.magnet().below()).isAir(), "and left nothing behind");
            })
            .thenWaitUntil(() -> h.assertTrue(rig.grid().device(rig.magnet()) instanceof LiftingMagnetDevice d
                && d.magnetisation() > 0.9 && liftBe(h, rig.magnet()).holdsBlockInFront(),
                "still magnetised and holding"))
            .thenSucceed();
    }

    /**
     * An electromagnet over a depot of crushed gold ore, at full current, pulls iron nuggets out of
     * it: they end in the magnet's held slots, the depot stack is marked as separated, and it is not
     * processed a second time.
     */
    @GameTest(template = "bench", timeoutTicks = 1500)
    public static void separationOnDepot(GameTestHelper h) {
        if (RadioGameTests.skip(h, "separationOnDepot")) {
            return;
        }
        Rig rig = rig(h);
        BlockPos depot = MAGNET.below();
        h.setBlock(depot, AllBlocks.DEPOT.getDefaultState());
        ElectromagnetBlockEntity be = magnetBe(h, rig.magnet());
        var ore = BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:crushed_raw_gold"));
        int[] nuggets = {0};
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(rig.device().faceField() > 0.3, "the field builds"))
            .thenExecute(() -> ((DepotBlockEntity) h.getBlockEntity(depot)).setHeldItem(new ItemStack(ore, 32)))
            .thenWaitUntil(() -> h.assertTrue(count(be, Items.IRON_NUGGET) > 0
                && ((DepotBlockEntity) h.getBlockEntity(depot)).getHeldItem()
                    .has(VoltaicDataComponents.MAGNETICALLY_SEPARATED.get()),
                "nuggets come out of the ore: face " + rig.device().faceField() + " T, held " + count(be, Items.IRON_NUGGET)
                    + ", depot " + ((DepotBlockEntity) h.getBlockEntity(depot)).getHeldItem()))
            .thenExecute(() -> {
                nuggets[0] = count(be, Items.IRON_NUGGET);
                ItemStack left = ((DepotBlockEntity) h.getBlockEntity(depot)).getHeldItem();
                h.assertTrue(left.is(ore) && left.getCount() == 32, "the ore is still on the depot: " + left);
            })
            .thenIdle(60)
            .thenExecute(() -> h.assertTrue(count(be, Items.IRON_NUGGET) == nuggets[0],
                "no second pass: " + count(be, Items.IRON_NUGGET) + " vs " + nuggets[0]))
            .thenSucceed();
    }
}
