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
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.wire.WireCutterItem;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.grid.WireGeometry;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The wire cutter, used by a mock player in a real server world. */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WireGameTests {
    private WireGameTests() {}

    /**
     * Two supplies with their + joined and their - joined: two wires 5 px apart. Aiming the
     * cutter at the middle of the + wire cuts that one only, gives its spool back and wears
     * the cutter by one.
     */
    @GameTest(template = "bench", timeoutTicks = 100)
    public static void cutterCutsTheWireAimedAt(GameTestHelper h) {
        if (RadioGameTests.skip(h, "cutterCutsTheWireAimedAt")) {
            return;
        }
        // a clear space for the wires to hang in, above the bench floor
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(7, 4, 7))) {
            h.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        }
        BlockPos aRel = new BlockPos(1, 2, 1);
        h.setBlock(aRel, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
        BlockPos a = h.absolutePos(aRel);
        // run the wires square to the gap between the + and - posts, so they hang side by side
        Vec3 gap = WireGeometry.anchor(h.getLevel(), a, 1).subtract(WireGeometry.anchor(h.getLevel(), a, 0));
        BlockPos bRel = Math.abs(gap.x) > Math.abs(gap.z) ? new BlockPos(1, 2, 6) : new BlockPos(6, 2, 1);
        h.setBlock(bRel, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
        BlockPos b = h.absolutePos(bRel);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        grid.ensureDevice(a, h.getLevel().getBlockState(a));
        grid.ensureDevice(b, h.getLevel().getBlockState(b));
        grid.connect(a, 0, b, 0, Wire.Gauge.LIGHT, 5.2);
        grid.connect(a, 1, b, 1, Wire.Gauge.LIGHT, 5.2);

        Vec3 a0 = WireGeometry.anchor(h.getLevel(), a, 0), b0 = WireGeometry.anchor(h.getLevel(), b, 0);
        Vec3 a1 = WireGeometry.anchor(h.getLevel(), a, 1);
        double span = a0.distanceTo(b0);
        Vec3 target = WireGeometry.pointAt(a0, b0, 0.5, WireGeometry.sag(span));
        // look across the pair, square to both the wire and the gap to its neighbour, from above
        Vec3 view = b0.subtract(a0).cross(a1.subtract(a0)).normalize();
        if (view.y > 0) {
            view = view.scale(-1);
        }
        if (Math.abs(view.y) < 1e-3 && view.lengthSqr() > 0) {
            view = view.add(0, -0.3, 0).normalize();
        }
        Vec3 eye = target.subtract(view.scale(2.5));

        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(eye.x, eye.y - p.getEyeHeight(), eye.z);
        p.setYRot((float) Math.toDegrees(Math.atan2(-view.x, view.z)));
        p.setXRot((float) Math.toDegrees(-Math.asin(view.y)));
        ItemStack cutter = VoltaicItems.WIRE_CUTTER.asStack();
        p.setItemInHand(InteractionHand.MAIN_HAND, cutter);

        h.assertTrue(p.getViewVector(1).distanceTo(view) < 1e-3, "player looks where aimed: " + p.getViewVector(1)
            + " vs " + view);
        List<WireGeometry.Span> spans = List.of(new WireGeometry.Span(a.asLong(), 1, b.asLong(), 1),
            new WireGeometry.Span(a.asLong(), 0, b.asLong(), 0));
        WireGeometry.Hit hit = WireCutterItem.aim(h.getLevel(), p, spans, 1);
        h.assertTrue(hit != null && hit.index() == 1 && Math.abs(hit.along() - 0.5) < 0.05, "the + wire is aimed at, in its middle: " + hit);
        p.setPos(eye.x, eye.y + 20, eye.z);
        h.assertTrue(!WireCutterItem.cutWire(h.getLevel(), p, InteractionHand.MAIN_HAND, spans.get(1), hit.along()), "no cutting out of reach");
        p.setPos(eye.x, eye.y - p.getEyeHeight(), eye.z);
        WireCutterItem.cutWire(h.getLevel(), p, InteractionHand.MAIN_HAND, spans.get(1), hit.along());

        h.assertTrue(grid.findCable(a, 0, b, 0) == null, "the + wire aimed at is cut");
        h.assertTrue(grid.findCable(a, 1, b, 1) != null, "the - wire beside it stays");
        h.assertTrue(p.getInventory().countItem(VoltaicItems.COPPER_WIRE_LIGHT.get()) == 1,
            "its spool comes back: " + p.getInventory().countItem(VoltaicItems.COPPER_WIRE_LIGHT.get()));
        h.assertTrue(p.getMainHandItem().getDamageValue() == 1, "the cutter wears by one");

        // aimed at nothing now (the cut wire is gone, the other is 5 px off): nothing happens
        h.assertTrue(WireCutterItem.aim(h.getLevel(), p, spans.subList(0, 1), 1) == null, "the other wire isn't aimed at");
        h.assertTrue(!WireCutterItem.cutWire(h.getLevel(), p, InteractionHand.MAIN_HAND, spans.get(1), 0.5), "a wire is cut once");
        h.assertTrue(grid.findCable(a, 1, b, 1) != null, "a miss cuts nothing");

        // on a terminal, all of its wires go
        grid.connect(a, 0, b, 0, Wire.Gauge.LIGHT, 5.2);
        grid.connect(a, 1, b, 0, Wire.Gauge.LIGHT, 5.2);
        VoltaicItems.WIRE_CUTTER.get().useOnTerminal(h.getLevel(), p, p.getMainHandItem(), a, 1);
        h.assertTrue(grid.findCable(a, 1, b, 1) == null && grid.findCable(a, 1, b, 0) == null, "both wires on the - terminal are cut");
        h.assertTrue(grid.findCable(a, 0, b, 0) != null, "the wire on the + terminal stays");
        h.succeed();
    }
}
