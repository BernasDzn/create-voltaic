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
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlock;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.network.TunePayload;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.Tunable;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The settings a hand drags. */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TuningGameTests {
    private TuningGameTests() {}

    private static final BlockPos AT = new BlockPos(4, 3, 4);

    /** Every block with a dial: set to its last position and its first, it reads back as set and says what each means. */
    @GameTest(template = "bench", timeoutTicks = 2400)
    public static void everyDialSets(GameTestHelper h) {
        if (RadioGameTests.skip(h, "everyDialSets")) {
            return;
        }
        List<Block> blocks = BuiltInRegistries.BLOCK.stream()
            .filter(b -> b instanceof Tunable && !(b instanceof CircuitBoardBlock)
                && !(b instanceof io.github.bernasdzn.voltaic.content.control.MimicBoardBlock)).toList(); // (its knobs are those of what it shows)
        h.assertTrue(blocks.size() >= 17, "blocks with dials: " + blocks);
        BlockPos pos = h.absolutePos(AT);
        GameTestSequence s = h.startSequence();
        for (Block b : blocks) {
            boolean[] dialless = {false};
            s.thenExecute(() -> h.getLevel().setBlock(pos, b.defaultBlockState(), Block.UPDATE_ALL))
                .thenIdle(3)
                .thenExecute(() -> {
                    // the synchroscope's kind of meter has one range and nothing to set
                    dialless[0] = dial(h, pos) == null && b instanceof io.github.bernasdzn.voltaic.content.meter.MeterBlock m
                        && m.rangeCount() < 2;
                    if (dialless[0]) {
                        return;
                    }
                    Dial d = dial(h, pos);
                    h.assertTrue(d != null, b + " has no dial");
                    for (int i = 0; i <= d.last(); i++) {
                        h.assertTrue(!d.text().apply(i).getString().isEmpty(), b + " position " + i + " says nothing");
                    }
                    h.assertTrue(!TunePayload.set(h.getLevel(), pos, 0, d.last() + 1), b + " goes past its end");
                    TunePayload.set(h.getLevel(), pos, 0, d.last());
                })
                .thenIdle(3)
                .thenExecute(() -> check(h, pos, b, dialless[0], true))
                .thenExecute(() -> TunePayload.set(h.getLevel(), pos, 0, 0))
                .thenIdle(3)
                .thenExecute(() -> check(h, pos, b, dialless[0], false))
                .thenExecute(() -> h.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
        }
        s.thenSucceed();
    }

    private static void check(GameTestHelper h, BlockPos pos, Block b, boolean dialless, boolean last) {
        if (dialless) {
            return;
        }
        Dial d = dial(h, pos);
        h.assertTrue(d != null && d.step() == (last ? d.last() : 0), b + " set to its " + (last ? "last" : "first")
            + " position reads " + d);
    }

    private static Dial dial(GameTestHelper h, BlockPos pos) {
        BlockState state = h.getLevel().getBlockState(pos);
        return state.getBlock() instanceof Tunable t ? t.dial(state, h.getLevel(), pos, 0) : null;
    }

    /** A receiver's knobs: each is found under the hand, goes to a thousandth of its way, and the running board has it so. */
    @GameTest(template = "bench", timeoutTicks = 400)
    public static void boardKnobsTurn(GameTestHelper h) {
        if (RadioGameTests.skip(h, "boardKnobsTurn")) {
            return;
        }
        BlockPos pos = ComputerGameTests.board(h, AT, "../radio/one_valve_receiver.pcb");
        CircuitBoardBlockEntity be = (CircuitBoardBlockEntity) h.getLevel().getBlockEntity(pos);
        BoardDesign design = be.design();
        h.startSequence().thenIdle(3).thenExecute(() -> {
            BlockState state = h.getLevel().getBlockState(pos);
            int knobs = 0;
            for (int i = 0; i < design.parts().size(); i++) {
                BoardDesign.Part p = design.parts().get(i);
                if (!p.kind().isContinuousControl()) {
                    h.assertTrue(!TunePayload.set(h.getLevel(), pos, i, 1), p.kind() + " is no knob");
                    continue;
                }
                knobs++;
                double[] c = CircuitBoardBlockEntity.controlCentre(p);
                Vec3 hit = Placement.SURFACE_FLAT.pixel(state, c[0], 2, c[1]).add(Vec3.atLowerCornerOf(pos));
                Dial d = ((Tunable) state.getBlock()).dialAt(state, h.getLevel(), pos, hit);
                h.assertTrue(d != null && d.part() == i, "the hand on " + p.kind() + " finds " + d);
                int step = d.last() * 37 / 100 + 1;
                h.assertTrue(TunePayload.set(h.getLevel(), pos, i, step), p.kind() + " turns");
                double want = (double) step / d.last();
                h.assertTrue(Math.abs(be.control(i) - want) < 1e-9, p.kind() + " stands at " + be.control(i));
            }
            h.assertTrue(knobs >= 2, "knobs on the board: " + knobs);
        }).thenWaitUntil(() -> {
            // the board takes them at its next meeting with the grid
            for (BoardDesign.Part p : design.parts()) {
                if (p.kind().isContinuousControl()) {
                    double at = be.device().board().control(be.device().board().partIndexAt(p.kind(), p.x(), p.y()));
                    h.assertTrue(Math.abs(at - be.control(design.parts().indexOf(p))) < 1e-9, p.kind() + " runs at " + at);
                }
            }
        }).thenSucceed();
    }
}
