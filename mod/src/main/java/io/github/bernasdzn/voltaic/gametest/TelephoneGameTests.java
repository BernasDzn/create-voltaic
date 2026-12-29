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
import io.github.bernasdzn.voltaic.content.telephone.TelephoneBlock;
import io.github.bernasdzn.voltaic.content.telephone.TelephoneBlockEntity;
import io.github.bernasdzn.voltaic.grid.Exchanges;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.telephone.LineSelectorDevice;
import io.github.bernasdzn.voltaic.solver.telephone.LineSelectorDevice.State;
import io.github.bernasdzn.voltaic.solver.telephone.TelephoneDevice;
import io.github.bernasdzn.voltaic.sound.SoundStreams;
import io.github.bernasdzn.voltaic.util.Placement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Telephones and the exchange, as placed blocks. */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TelephoneGameTests {
    private TelephoneGameTests() {}

    private static BlockPos put(GameTestHelper h, int x, int y, int z, BlockState state) {
        h.setBlock(new BlockPos(x, y, z), state);
        BlockPos at = h.absolutePos(new BlockPos(x, y, z));
        LevelGrid.get(h.getLevel()).ensureDevice(at, h.getLevel().getBlockState(at));
        return at;
    }

    private static BlockState selector(GameTestHelper h, Direction facing) {
        return VoltaicBlocks.LINE_SELECTOR.getDefaultState().setValue(Placement.HORIZONTAL_FACING, h.getTestRotation().rotate(facing));
    }

    private static LineSelectorDevice selector(GameTestHelper h, BlockPos at) {
        return (LineSelectorDevice) LevelGrid.get(h.getLevel()).device(at);
    }

    private static TelephoneBlockEntity phone(GameTestHelper h, BlockPos at) {
        return (TelephoneBlockEntity) h.getLevel().getBlockEntity(at);
    }

    private static void click(GameTestHelper h, Player player, BlockPos at, int digit) {
        BlockState state = h.getLevel().getBlockState(at);
        BlockHitResult hit = new BlockHitResult(TelephoneBlock.holeAt(state, at, digit), state.getValue(Placement.HORIZONTAL_FACING), at, false);
        state.useWithoutItem(h.getLevel(), player, hit);
    }

    /** From a lifted handset to a voice at the other end, by nothing but clicks and wires. */
    @GameTest(template = "machine_hall", timeoutTicks = 600)
    public static void aCallGoesThrough(GameTestHelper h) {
        if (RadioGameTests.skip(h, "aCallGoesThrough")) {
            return;
        }
        LevelGrid grid = LevelGrid.get(h.getLevel());
        BlockPos[] lines = new BlockPos[3], phones = new BlockPos[3];
        for (int k = 0; k < 3; k++) {
            lines[k] = put(h, 3 + k, 2, 4, selector(h, Direction.NORTH));
            phones[k] = put(h, 2 + 2 * k, 2, 7, VoltaicBlocks.TELEPHONE.getDefaultState());
            grid.connect(phones[k], 0, lines[k], 0, Wire.Gauge.LIGHT, 5);
            grid.connect(phones[k], 1, lines[k], 1, Wire.Gauge.LIGHT, 5);
        }
        BlockPos battery = put(h, 1, 2, 4, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
        CreativeSourceBlockEntity s = (CreativeSourceBlockEntity) h.getLevel().getBlockEntity(battery);
        CompoundTag st = s.settings().copy();
        st.putDouble("voltage", 48);
        s.applySettings(st);
        grid.connect(battery, 0, lines[0], 2, Wire.Gauge.MEDIUM, 3);
        grid.connect(battery, 1, lines[0], 3, Wire.Gauge.MEDIUM, 3);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        h.startSequence()
            .thenExecuteAfter(10, () -> {
                for (int k = 0; k < 3; k++) {
                    h.assertTrue(selector(h, lines[k]).exchange().selectors().size() == 3, "they are one exchange");
                    h.assertTrue(selector(h, lines[k]).number() == 11 + k, "numbered as they came: " + selector(h, lines[k]).number());
                }
                phone(h, phones[0]).lay();
            })
            .thenWaitUntil(() -> h.assertTrue(selector(h, lines[0]).state() == State.DIALLING, "the exchange answers"))
            .thenExecuteAfter(5, () -> {
                click(h, player, phones[0], 1);
                click(h, player, phones[0], 3);
            })
            .thenWaitUntil(() -> h.assertTrue(selector(h, lines[2]).state() == State.CALLED, "it rings at 13: " + selector(h, lines[0]).state()))
            .thenExecuteAfter(30, () -> {
                h.assertTrue(phone(h, phones[2]).getBlockState().getAnalogOutputSignal(h.getLevel(), phones[2]) == 15, "a comparator hears it ring");
                h.assertTrue(phone(h, phones[1]).getBlockState().getAnalogOutputSignal(h.getLevel(), phones[1]) == 0, "and nobody else is rung");
                h.assertTrue(phone(h, phones[2]).number() == 13, "it knows its number: " + phone(h, phones[2]).number());
                phone(h, phones[2]).lay();
            })
            .thenIdle(10)
            .thenExecute(() -> {
                h.assertTrue(selector(h, lines[0]).state() == State.TALKING, "they are through: " + selector(h, lines[0]).state());
                RadioGameTests.HEARD.clear();
            })
            .thenExecuteFor(40, () -> {
                float[] tone = new float[400];
                for (int i = 0; i < tone.length; i++) {
                    tone[i] = (float) (0.1 * Math.sin(2 * Math.PI * 1000 * i / 8000));
                }
                phone(h, phones[0]).hearSound(tone);
            })
            .thenExecute(() -> {
                var there = RadioGameTests.listen(SoundStreams.key(phones[2], 0));
                RadioGameTests.log(h, "heard at the other end: " + there);
                h.assertTrue(there.rms() > 0.03 && Math.abs(there.pitch() - 1000) < 30, "what one says is heard at the other end: " + there);
                LevelGrid back = LevelGrid.reloaded(grid, h.getLevel().registryAccess());
                h.assertTrue(back.device(lines[1]) instanceof LineSelectorDevice d && d.number() == 12 && d.exchange().selectors().size() == 3
                    && d.exchange().selectors().contains(back.device(lines[2])), "the exchange is one after a reload");
                h.assertTrue(back.device(phones[0]) instanceof TelephoneDevice t && t.isOffHook(), "and a handset laid aside is still off");
                phone(h, phones[2]).hangUp();
            })
            .thenWaitUntil(() -> h.assertTrue(selector(h, lines[0]).state() == State.ENGAGED, "the caller hears that they are gone"))
            .thenExecute(() -> {
                phone(h, phones[0]).hangUp();
                phone(h, phones[1]).lift(player); // who is nowhere in this world, as after a logout
            })
            .thenExecuteAfter(30, () -> {
                h.assertTrue(((TelephoneDevice) grid.device(phones[1])).isOffHook() == false, "a handset doesn't stay with someone who is gone");
                for (BlockPos l : lines) {
                    h.assertTrue(selector(h, l).state() == State.IDLE && selector(h, l).level() == 0, "all is at rest again");
                }
            })
            .thenSucceed();
    }

    /** Selectors join their neighbours, part from them, and keep their numbers apart. */
    @GameTest(template = "machine_hall", timeoutTicks = 200)
    public static void exchangesJoinAndPart(GameTestHelper h) {
        if (RadioGameTests.skip(h, "exchangesJoinAndPart")) {
            return;
        }
        BlockPos[] at = new BlockPos[4];
        h.startSequence()
            .thenExecute(() -> {
                for (int k = 0; k < 4; k++) {
                    at[k] = put(h, 2 + k % 3, 2 + k / 3, 4, selector(h, Direction.SOUTH));
                }
            })
            .thenExecuteAfter(3, () -> {
                h.assertTrue(selector(h, at[3]).exchange().selectors().size() == 4, "side by side and on top: " + selector(h, at[3]).exchange().selectors().size());
                int a = selector(h, at[0]).number(), b = selector(h, at[2]).number();
                Exchanges.setNumber(h.getLevel(), at[2], a);
                h.assertTrue(selector(h, at[2]).number() == a && selector(h, at[0]).number() == b, "two lines swap numbers");
                h.setBlock(new BlockPos(3, 2, 4), Blocks.AIR);
            })
            .thenExecuteAfter(3, () -> {
                h.assertTrue(selector(h, at[0]).exchange().selectors().size() == 2, "the left ones are left: " + selector(h, at[0]).exchange().selectors().size());
                h.assertTrue(selector(h, at[2]).exchange().selectors().size() == 1, "and the right one is alone");
                put(h, 3, 2, 4, selector(h, Direction.SOUTH));
            })
            .thenExecuteAfter(3, () -> {
                var all = selector(h, at[1]).exchange().selectors();
                h.assertTrue(all.size() == 4 && all.stream().map(LineSelectorDevice::number).distinct().count() == 4, "one again, each with its own number");
                h.setBlock(new BlockPos(3, 2, 4), selector(h, Direction.EAST)); // as a wrench does
            })
            .thenExecuteAfter(3, () -> h.assertTrue(selector(h, at[1]).exchange().selectors().size() == 1
                && selector(h, at[0]).exchange().selectors().size() == 2, "one that faces elsewhere isn't of them"))
            .thenSucceed();
    }
}
