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

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.AllItems;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import io.github.bernasdzn.voltaic.content.multiblock.MultiblockController;
import io.github.bernasdzn.voltaic.content.radio.AerialInsulatorBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.grid.WireGeometry;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Blocks placed on floors, walls and ceilings by a player, turned with the wrench, and loaded from old saves. */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MountGameTests {
    private MountGameTests() {}

    private static final BlockPos SUPPORT = new BlockPos(4, 3, 4);

    /**
     * The horn speaker, the oscilloscope and the aerial insulator, each placed by a player on the
     * top, a side and the underside of a stone block: each takes the face it was put on, sits flush
     * against it, faces the right way, and keeps its terminals inside the block it fills.
     */
    @GameTest(template = "bench", timeoutTicks = 40)
    public static void mountsOnFloorWallAndCeiling(GameTestHelper h) {
        if (RadioGameTests.skip(h, "mountsOnFloorWallAndCeiling")) {
            return;
        }
        List<String> errors = new ArrayList<>();
        for (Block block : List.of(VoltaicBlocks.HORN_SPEAKER.get(), VoltaicBlocks.OSCILLOSCOPE.get(),
            VoltaicBlocks.AERIAL_INSULATOR.get())) {
            for (Direction clicked : Direction.values()) {
                clear(h);
                h.setBlock(SUPPORT, Blocks.STONE.defaultBlockState());
                BlockPos at = h.absolutePos(SUPPORT.relative(clicked));
                BlockState state = place(h, block, clicked);
                String what = BuiltInRegistries.BLOCK.getKey(block).getPath() + " on " + clicked;
                if (state == null || !state.is(block)) {
                    errors.add(what + ": not placed (" + state + ")");
                    continue;
                }
                // the face and facing it took
                if (block instanceof PlacedBlock pb && pb.placement() == Placement.UPRIGHT) {
                    AttachFace want = clicked == Direction.UP ? AttachFace.FLOOR
                        : clicked == Direction.DOWN ? AttachFace.CEILING : AttachFace.WALL;
                    if (state.getValue(Placement.FACE) != want) {
                        errors.add(what + ": face " + state.getValue(Placement.FACE) + ", wanted " + want);
                    }
                    if (want == AttachFace.WALL && state.getValue(Placement.HORIZONTAL_FACING) != clicked) {
                        errors.add(what + ": front faces " + state.getValue(Placement.HORIZONTAL_FACING)
                            + ", not out of the wall");
                    }
                } else if (state.getValue(AerialInsulatorBlock.FACING) != clicked) {
                    errors.add(what + ": points " + state.getValue(AerialInsulatorBlock.FACING));
                }
                // flush against the support: the shape reaches the face it hangs on
                AABB box = state.getShape(h.getLevel(), at, CollisionContext.empty()).bounds();
                double reach = switch (clicked.getOpposite()) {
                    case DOWN -> box.minY;
                    case UP -> 1 - box.maxY;
                    case NORTH -> box.minZ;
                    case SOUTH -> 1 - box.maxZ;
                    case WEST -> box.minX;
                    case EAST -> 1 - box.maxX;
                };
                if (reach > 1e-6) {
                    errors.add(what + ": floats " + reach * 16 + " px off its support");
                }
                if (block instanceof ElectricalBlock eb) {
                    for (int t = 0; t < eb.terminalCount(state); t++) {
                        Vec3 a = eb.terminalAnchor(h.getLevel(), at, state, t);
                        if (!new AABB(-0.25, -0.25, -0.25, 1.25, 1.25, 1.25).contains(a)) {
                            errors.add(what + ": terminal " + t + " at " + a);
                        }
                    }
                }
            }
        }
        h.assertTrue(errors.isEmpty(), String.join("; ", errors));
        h.succeed();
    }

    /**
     * A horn on a wall keeps its posts exactly where they are on the floor (the same horn on a
     * different bracket), so wires don't jump when one is put up on a wall instead.
     */
    @GameTest(template = "bench", timeoutTicks = 40)
    public static void uprightBlocksKeepTheirTerminalsOnEveryFace(GameTestHelper h) {
        if (RadioGameTests.skip(h, "uprightBlocksKeepTheirTerminalsOnEveryFace")) {
            return;
        }
        Block horn = VoltaicBlocks.HORN_SPEAKER.get();
        ElectricalBlock eb = (ElectricalBlock) horn;
        BlockPos at = h.absolutePos(SUPPORT);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockState floor = horn.defaultBlockState().setValue(Placement.HORIZONTAL_FACING, facing);
            for (AttachFace face : AttachFace.values()) {
                BlockState s = floor.setValue(Placement.FACE, face);
                for (int t = 0; t < 2; t++) {
                    Vec3 a = eb.terminalAnchor(h.getLevel(), at, s, t), b = eb.terminalAnchor(h.getLevel(), at, floor, t);
                    h.assertTrue(a.distanceTo(b) < 1e-9, face + " " + facing + " terminal " + t + " moved: " + a + " vs " + b);
                }
            }
        }
        h.succeed();
    }

    /**
     * A wired horn turned a quarter with Create's wrench keeps its wire; the wire's end follows the
     * post round. A horn on a wall doesn't turn (it would come off its wall).
     */
    @GameTest(template = "bench", timeoutTicks = 40)
    public static void wrenchTurnsAWiredBlockAndTheWireFollows(GameTestHelper h) {
        if (RadioGameTests.skip(h, "wrenchTurnsAWiredBlockAndTheWireFollows")) {
            return;
        }
        clear(h);
        BlockPos hornRel = new BlockPos(2, 2, 4), srcRel = new BlockPos(6, 2, 4);
        h.setBlock(hornRel, VoltaicBlocks.HORN_SPEAKER.getDefaultState().setValue(Placement.HORIZONTAL_FACING,
            Direction.NORTH));
        h.setBlock(srcRel, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
        BlockPos horn = h.absolutePos(hornRel), src = h.absolutePos(srcRel);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        grid.ensureDevice(horn, h.getLevel().getBlockState(horn));
        grid.ensureDevice(src, h.getLevel().getBlockState(src));
        grid.connect(horn, 0, src, 0, Wire.Gauge.LIGHT, 5);
        Vec3 before = WireGeometry.anchor(h.getLevel(), horn, 0);

        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        ItemStack wrench = AllItems.WRENCH.asStack();
        p.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        wrench.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(horn).add(0, 0.5, 0), Direction.UP, horn, false)));

        BlockState turned = h.getLevel().getBlockState(horn);
        h.assertTrue(turned.is(VoltaicBlocks.HORN_SPEAKER.get()), "still a horn: " + turned);
        h.assertTrue(turned.getValue(Placement.HORIZONTAL_FACING) == Direction.EAST, "turned a quarter clockwise: "
            + turned);
        h.assertTrue(grid.findCable(horn, 0, src, 0) != null, "the wire survives the turn");
        Vec3 after = WireGeometry.anchor(h.getLevel(), horn, 0);
        Vec3 want = Vec3.atLowerCornerOf(horn).add(Placement.UPRIGHT.pixel(turned, 5, 14.75, 13));
        h.assertTrue(after.distanceTo(want) < 1e-9 && after.distanceTo(before) > 0.1,
            "the wire end follows the + post: " + before + " -> " + after);

        // hung on a wall it stays put
        h.setBlock(hornRel, turned.setValue(Placement.FACE, AttachFace.WALL));
        wrench.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(horn).add(0, 0.5, 0), Direction.UP, horn, false)));
        h.assertTrue(h.getLevel().getBlockState(horn).getValue(Placement.HORIZONTAL_FACING) == Direction.EAST,
            "a wall horn doesn't turn");
        h.succeed();
    }

    /**
     * Every block on the placement framework, in every state it can be in: four wrench clicks bring
     * it back where it started, and its terminals stay near its own block.
     */
    @GameTest(template = "bench", timeoutTicks = 40)
    public static void everyPlacedBlockTurnsFullCircle(GameTestHelper h) {
        if (RadioGameTests.skip(h, "everyPlacedBlockTurnsFullCircle")) {
            return;
        }
        List<String> errors = new ArrayList<>();
        BlockPos at = h.absolutePos(SUPPORT);
        AABB near = new AABB(-0.5, -0.5, -0.5, 1.5, 1.5, 1.5);
        int checked = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            ResourceLocation key = BuiltInRegistries.BLOCK.getKey(block);
            if (!key.getNamespace().equals(Voltaic.MOD_ID) || !(block instanceof PlacedBlock pb)) {
                continue;
            }
            for (BlockState s : block.getStateDefinition().getPossibleStates()) {
                for (Direction clicked : Direction.values()) {
                    BlockState t = s;
                    for (int i = 0; i < 4; i++) {
                        t = pb.getRotatedBlockState(t, clicked);
                    }
                    if (t != s) {
                        errors.add(key.getPath() + " " + s + " clicked " + clicked + " ends at " + t);
                    }
                }
                if (block instanceof ElectricalBlock eb && !(block instanceof io.github.bernasdzn.voltaic.content.board.CircuitBoardBlock)) {
                    for (int i = 0; i < eb.terminalCount(s); i++) {
                        Vec3 a;
                        try {
                            a = eb.terminalAnchor(s, i);
                        } catch (RuntimeException e) {
                            continue; // needs its block entity (covered by its own tests)
                        }
                        if (!near.contains(a)) {
                            errors.add(key.getPath() + " " + s + " terminal " + i + " at " + a);
                        }
                    }
                }
                checked++;
            }
        }
        h.assertTrue(errors.isEmpty(), errors.size() + " problems, first: "
            + String.join("; ", errors.subList(0, Math.min(5, errors.size()))));
        h.assertTrue(checked > 100, "checked " + checked + " states");
        h.succeed();
    }

    /**
     * A wired power transformer and an alternator turned with the wrench, clicked on a frame block:
     * each turns a quarter about its controller, its frames move with it, its wire stays on its post,
     * and its block entity (tap, wires, readings) is the same one. Walled in, it doesn't turn.
     */
    @GameTest(template = "bench", timeoutTicks = 40)
    public static void wrenchTurnsAMultiblockMachine(GameTestHelper h) {
        if (RadioGameTests.skip(h, "wrenchTurnsAMultiblockMachine")) {
            return;
        }
        clear(h);
        for (Block block : List.of(VoltaicBlocks.POWER_TRANSFORMER.get(), VoltaicBlocks.ALTERNATOR.get())) {
            clear(h);
            MultiblockController mc = (MultiblockController) block;
            BlockPos cRel = new BlockPos(4, 3, 3);
            BlockPos c = h.absolutePos(cRel);
            BlockState start = mc.withFacing(block.defaultBlockState(), Direction.NORTH);
            h.setBlock(cRel, start);
            mc.placeFrames(h.getLevel(), c, Direction.NORTH, (MachineFrameBlock) VoltaicBlocks.MACHINE_FRAME.get());
            BlockPos srcRel = new BlockPos(1, 2, 1);
            h.setBlock(srcRel, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
            BlockPos src = h.absolutePos(srcRel);
            LevelGrid grid = LevelGrid.get(h.getLevel());
            grid.ensureDevice(c, h.getLevel().getBlockState(c));
            grid.ensureDevice(src, h.getLevel().getBlockState(src));
            grid.connect(c, 0, src, 0, Wire.Gauge.LIGHT, 8);
            var be = h.getLevel().getBlockEntity(c);
            String name = BuiltInRegistries.BLOCK.getKey(block).getPath();

            // wrench a frame block (the one at offset (0, 1, 1): above and behind the controller)
            BlockPos frame = MultiblockController.offset(c, Direction.NORTH, 0, 1, 1);
            h.assertTrue(h.getLevel().getBlockState(frame).getBlock() instanceof MachineFrameBlock, name + " frame at "
                + frame);
            Player p = h.makeMockPlayer(GameType.SURVIVAL);
            ItemStack wrench = AllItems.WRENCH.asStack();
            p.setItemInHand(InteractionHand.MAIN_HAND, wrench);
            wrench.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(frame).add(0, 0.5, 0), Direction.UP, frame, false)));

            BlockState turned = h.getLevel().getBlockState(c);
            h.assertTrue(turned.is(block) && mc.facing(turned) == Direction.EAST, name + " turned to east: " + turned);
            h.assertTrue(h.getLevel().getBlockEntity(c) == be, name + " keeps its block entity");
            for (int[] o : mc.frameOffsets()) {
                BlockPos f = MultiblockController.offset(c, Direction.EAST, o[0], o[1], o[2]);
                BlockState fs = h.getLevel().getBlockState(f);
                h.assertTrue(fs.getBlock() instanceof MachineFrameBlock && c.equals(MachineFrameBlock.controllerOf(f, fs)),
                    name + " frame " + java.util.Arrays.toString(o) + " follows: " + fs);
            }
            for (int[] o : mc.frameOffsets()) {
                BlockPos f = MultiblockController.offset(c, Direction.NORTH, o[0], o[1], o[2]);
                BlockState fs = h.getLevel().getBlockState(f);
                h.assertTrue(fs.isAir() || fs.getBlock() instanceof MachineFrameBlock
                    && c.equals(MachineFrameBlock.controllerOf(f, fs)), name + " leaves nothing behind at " + f + ": " + fs);
            }
            h.assertTrue(grid.findCable(c, 0, src, 0) != null, name + " keeps its wire");
            Vec3 want = Vec3.atLowerCornerOf(c).add(((ElectricalBlock) block).terminalAnchor(turned, 0));
            h.assertTrue(WireGeometry.anchor(h.getLevel(), c, 0).distanceTo(want) < 1e-9, name + " wire end follows");

            // wall it in where it would turn to next (south): it stays as it is
            java.util.Set<BlockPos> east = new java.util.HashSet<>();
            for (int[] o : mc.frameOffsets()) {
                east.add(MultiblockController.offset(c, Direction.EAST, o[0], o[1], o[2]));
            }
            BlockPos blocker = null;
            for (int[] o : mc.frameOffsets()) {
                BlockPos q = MultiblockController.offset(c, Direction.SOUTH, o[0], o[1], o[2]);
                if (!east.contains(q)) {
                    blocker = q;
                    break;
                }
            }
            h.getLevel().setBlockAndUpdate(blocker, Blocks.STONE.defaultBlockState());
            wrench.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(c).add(0, 0.5, 0), Direction.UP, c, false)));
            h.assertTrue(mc.facing(h.getLevel().getBlockState(c)) == Direction.EAST, name + " has no room: stays east");
            h.getLevel().setBlockAndUpdate(blocker, Blocks.AIR.defaultBlockState());
            h.getLevel().destroyBlock(c, false);
        }
        h.succeed();
    }

    /** Horns, scopes and insulators saved before they could mount anywhere load standing as they stood. */
    @GameTest(template = "bench", timeoutTicks = 40)
    public static void oldSavesLoadAsTheyStood(GameTestHelper h) {
        if (RadioGameTests.skip(h, "oldSavesLoadAsTheyStood")) {
            return;
        }
        var blocks = h.getLevel().holderLookup(Registries.BLOCK);
        for (String name : List.of("horn_speaker", "oscilloscope")) {
            BlockState s = NbtUtils.readBlockState(blocks, old(name, "east"));
            h.assertTrue(s.getBlock() == BuiltInRegistries.BLOCK.get(Voltaic.asResource(name)), name + " loads: " + s);
            h.assertTrue(s.getValue(Placement.FACE) == AttachFace.FLOOR
                && s.getValue(Placement.HORIZONTAL_FACING) == Direction.EAST, name + " stands as it stood: " + s);
        }
        BlockState ins = NbtUtils.readBlockState(blocks, old("aerial_insulator", null));
        h.assertTrue(ins.getValue(AerialInsulatorBlock.FACING) == Direction.UP, "an old insulator stands up: " + ins);
        h.succeed();
    }

    private static CompoundTag old(String name, String facing) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Name", Voltaic.MOD_ID + ":" + name);
        if (facing != null) {
            CompoundTag props = new CompoundTag();
            props.putString("facing", facing);
            tag.put("Properties", props);
        }
        return tag;
    }

    /** Places {@code block}'s item against the {@code clicked} face of the support, as a player would. */
    private static BlockState place(GameTestHelper h, Block block, Direction clicked) {
        Player p = h.makeMockPlayer(GameType.CREATIVE);
        BlockPos support = h.absolutePos(SUPPORT);
        BlockPos target = support.relative(clicked);
        // stand two blocks off, south of the target, eyes level with it, looking north at it
        p.setPos(target.getX() + 0.5, target.getY() - p.getEyeHeight() + 0.5, target.getZ() + 2.5);
        p.setYRot(180);
        p.setXRot(0);
        ItemStack stack = new ItemStack(block.asItem());
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        Vec3 hit = Vec3.atCenterOf(support).add(Vec3.atLowerCornerOf(clicked.getNormal()).scale(0.5));
        stack.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(hit, clicked, support, false)));
        return h.getLevel().getBlockState(target);
    }

    private static void clear(GameTestHelper h) {
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(0, 2, 0), new BlockPos(8, 5, 8))) {
            h.setBlock(at, Blocks.AIR.defaultBlockState());
        }
    }
}
