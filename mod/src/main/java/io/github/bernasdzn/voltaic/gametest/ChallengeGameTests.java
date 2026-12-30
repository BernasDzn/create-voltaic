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

import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.challenge.Attempt;
import io.github.bernasdzn.voltaic.content.challenge.Challenge;
import io.github.bernasdzn.voltaic.content.challenge.Challenges;
import io.github.bernasdzn.voltaic.content.challenge.Marks;
import io.github.bernasdzn.voltaic.content.challenge.MorseInk;
import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import io.github.bernasdzn.voltaic.content.multiblock.MultiblockController;
import io.github.bernasdzn.voltaic.content.telegraph.MorseRegisterBlockEntity;
import io.github.bernasdzn.voltaic.gametest.RadioGameTests.Station;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.guide.BoardBench;
import io.github.bernasdzn.voltaic.guide.GuideBook;
import io.github.bernasdzn.voltaic.guide.LiveSpec;
import io.github.bernasdzn.voltaic.guide.Markdown;
import io.github.bernasdzn.voltaic.guide.RigBench;
import io.github.bernasdzn.voltaic.guide.RigPart;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.FuseDevice;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.Tunable;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Every challenge of the guide, done in a real world with the circuit that its own page shows: nothing is ticked off
 * before that works, and all of it afterwards. Each in a batch of its own, since a challenge looks 48 blocks around.
 */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ChallengeGameTests {
    private ChallengeGameTests() {}

    /** One go at a challenge, a step after another. */
    private static final class Go {
        final GameTestHelper h;
        final Challenge challenge;
        final Attempt attempt;
        final Player hand;
        final LevelGrid grid;
        final Map<String, BlockPos> at = new HashMap<>();
        private final Deque<Runnable> steps = new ArrayDeque<>();
        private BooleanSupplier until = () -> true;
        private long since;
        private String said = "";
        boolean everDone;
        private Station station;

        Go(GameTestHelper h, String id, BlockPos centre) {
            this.h = h;
            challenge = Challenge.get(id);
            attempt = new Attempt(challenge);
            hand = h.makeMockPlayer(GameType.CREATIVE);
            Vec3 stands = Vec3.atCenterOf(h.absolutePos(centre));
            hand.setPos(stands);
            grid = LevelGrid.get(h.getLevel());
            Consumer<LevelGrid> look = g -> {
                if (g != grid) {
                    return;
                }
                Marks m = attempt.look(h.getLevel(), g, stands, hand);
                everDone |= attempt.done();
                String now = Integer.toBinaryString(m.bits());
                if (!now.equals(said) || h.getTick() % 100 < 2) {
                    said = now;
                    RadioGameTests.log(h, id + ": " + now + " " + m.readings());
                    if (station != null) {
                        RadioGameTests.log(h, station.report());
                    }
                }
            };
            Challenges.watch(look);
            TestCleanup.runOnFinish(h, () -> Challenges.unwatch(look));
            h.onEachTick(() -> {
                if (h.getTick() > 4 && until.getAsBoolean()) {
                    Runnable next = steps.poll();
                    if (next == null) {
                        h.succeed();
                        until = () -> false;
                        return;
                    }
                    until = () -> true;
                    since = h.getTick();
                    next.run();
                }
            });
        }

        Go then(Runnable r) {
            steps.add(r);
            return this;
        }

        Go await(BooleanSupplier b) {
            return then(() -> until = b);
        }

        /** Waits until the steps marked 1 hold, the first of them first. */
        Go shows(String bits) {
            int want = Integer.parseInt(new StringBuilder(bits).reverse().toString(), 2);
            return await(() -> attempt.marks().bits() == want);
        }

        Go rest(int ticks) {
            return await(() -> h.getTick() - since >= ticks);
        }

        Go notDone() {
            return then(() -> h.assertTrue(!everDone, challenge.id() + " is ticked off too early"));
        }

        void done() {
            await(() -> everDone);
        }

        /** Builds the first circuit on the challenge's page, its blocks moved by {@code where}. */
        void build(BlockPos origin, Function<String, BlockPos> where) {
            RigBench.Plan plan = RigBench.plan(answer(challenge.id()).fields());
            for (RigBench.Placed p : plan.blocks) {
                BlockPos rel = origin.offset(p.pos()).offset(where.apply(p.name())), abs = h.absolutePos(rel);
                TestCleanup.removeOnFinish(h, abs);
                BlockState state = p.state();
                h.setBlock(rel, state);
                if (state.getBlock() instanceof MultiblockController mc) {
                    mc.placeFrames(h.getLevel(), abs, mc.facing(state), (MachineFrameBlock) VoltaicBlocks.MACHINE_FRAME.get());
                }
                at.put(p.name(), abs);
                if (state.getBlock() instanceof ElectricalBlock) {
                    grid.ensureDevice(abs, state);
                }
            }
            for (RigBench.Joint w : plan.wires) {
                BlockPos a = at.get(name(w.a())), b = at.get(name(w.b()));
                double length = Math.max(1, Math.max(w.length(), Math.sqrt(a.distSqr(b))));
                grid.connect(a, terminal(a, w.a()), b, terminal(b, w.b()), w.gauge(), length);
            }
        }

        private static String name(String end) {
            return end.substring(0, end.indexOf('.'));
        }

        private int terminal(BlockPos p, String end) {
            BlockState s = h.getLevel().getBlockState(p);
            return RigPart.terminal((ElectricalBlock) s.getBlock(), s, name(end), end.substring(end.indexOf('.') + 1));
        }

        /** The page's board on a supply of its own volts. */
        Station board(BlockPos rel) {
            LiveSpec spec = LiveSpec.of(answer(challenge.id()), book().layouts());
            BoardDesign design = ((BoardBench) spec.build()).design();
            Station s = new Station(h, challenge.id(), design, rel, VoltaicBlocks.CIRCUIT_BOARD.getDefaultState());
            s.supply(rel.offset(2, 0, 0), s.pin(PinKind.VCC), design.supplyVoltage());
            station = s;
            return s;
        }

        void shaft(int rpm) {
            ((CreativeMotorBlockEntity) h.getLevel().getBlockEntity(at.get("_"))).getBehaviour(ScrollValueBehaviour.TYPE).setValue(rpm);
        }

        void press(String name) {
            BlockState s = h.getLevel().getBlockState(at.get(name));
            s.useWithoutItem(h.getLevel(), hand, new BlockHitResult(Vec3.atCenterOf(at.get(name)), Direction.UP, at.get(name), false));
        }

        void tune(String name, int step) {
            BlockPos p = at.get(name);
            BlockState s = h.getLevel().getBlockState(p);
            Dial d = ((Tunable) s.getBlock()).dial(s, h.getLevel(), p, 0);
            RadioGameTests.log(h, name + " tuned from " + d.text().apply(d.step()).getString() + " to " + d.text().apply(step).getString());
            ((Tunable) s.getBlock()).tune(s, h.getLevel(), p, 0, step);
        }
    }

    private static GuideBook book;

    private static GuideBook book() {
        if (book == null) {
            try {
                book = GuideBook.load(ModList.get().getModFileById(Voltaic.MOD_ID).getFile().findResource("assets", Voltaic.MOD_ID));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }
        return book;
    }

    private static Markdown.Widget answer(String id) {
        return book().page("challenges/" + id).body.stream().filter(n -> n instanceof Markdown.Widget w && !w.type().equals("challenge"))
            .map(n -> (Markdown.Widget) n).findFirst().orElseThrow();
    }

    private static final BlockPos YARD = new BlockPos(3, 1, 3);

    /** The rig of the page as it stands there, or null if this test is left out. */
    private static Go go(GameTestHelper h, String id) {
        if (RadioGameTests.skip(h, "challenge_" + id)) {
            return null;
        }
        Go g = new Go(h, id, YARD);
        g.then(() -> g.build(YARD, n -> BlockPos.ZERO));
        return g;
    }

    @GameTest(template = "radio_field", timeoutTicks = 1200, batch = "challenge_light")
    public static void challenge_light(GameTestHelper h) {
        Go g = go(h, "light");
        if (g != null) {
            g.then(() -> g.shaft(48)).rest(200).notDone().then(() -> g.shaft(128)).done();
        }
    }

    @GameTest(template = "radio_field", timeoutTicks = 1200, batch = "challenge_switch")
    public static void challenge_switch(GameTestHelper h) {
        Go g = go(h, "switch");
        if (g != null) {
            g.then(() -> g.shaft(128)).rest(200).notDone().then(() -> g.press("sw")).shows("100").rest(40).notDone()
                .then(() -> g.press("sw")).shows("110").rest(40).notDone().then(() -> g.press("sw")).done();
        }
    }

    @GameTest(template = "radio_field", timeoutTicks = 1200, batch = "challenge_both")
    public static void challenge_both(GameTestHelper h) {
        Go g = go(h, "both");
        if (g != null) {
            g.then(() -> g.shaft(128)).rest(200).notDone().then(() -> g.press("sw")).shows("10").rest(40).notDone()
                .then(() -> g.press("sw")).done();
        }
    }

    @GameTest(template = "radio_field", timeoutTicks = 1200, batch = "challenge_measure")
    public static void challenge_measure(GameTestHelper h) {
        Go g = go(h, "measure");
        if (g != null) {
            ItemStack stack = new ItemStack(VoltaicItems.MULTIMETER.get());
            var meter = VoltaicItems.MULTIMETER.get();
            g.hand.setItemInHand(InteractionHand.MAIN_HAND, stack);
            // the black lead goes on first, then the red one
            g.rest(60).notDone().then(() -> {
                g.hand.setPos(Vec3.atCenterOf(g.at.get("lamp")));
                meter.useOnTerminal(h.getLevel(), g.hand, stack, g.at.get("lamp"), 1);
                meter.useOnTerminal(h.getLevel(), g.hand, stack, g.at.get("lamp"), 0);
            }).shows("10").rest(40).notDone().then(() -> {
                meter.useOnTerminal(h.getLevel(), g.hand, stack, g.at.get("lamp"), 1);
                meter.useOnTerminal(h.getLevel(), g.hand, stack, g.at.get("bat"), 0);
            }).done();
        }
    }

    @GameTest(template = "radio_field", timeoutTicks = 1200, batch = "challenge_fuse")
    public static void challenge_fuse(GameTestHelper h) {
        Go g = go(h, "fuse");
        if (g != null) {
            BooleanSupplier blown = () -> g.grid.device(g.at.get("fuse")) instanceof FuseDevice f && f.isBlown();
            g.then(() -> g.tune("fuse", 1)).shows("100").rest(40).notDone().then(() -> g.press("sw")).await(blown).shows("110").rest(40)
                .notDone().then(() -> g.press("sw")).then(() -> {
                    BlockPos p = g.at.get("fuse");
                    h.getLevel().getBlockState(p).useItemOn(new ItemStack(VoltaicItems.FUSE.get()), h.getLevel(), g.hand,
                        InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(p), Direction.SOUTH, p, false));
                }).done();
        }
    }

    @GameTest(template = "radio_field", timeoutTicks = 1600, batch = "challenge_motor")
    public static void challenge_motor(GameTestHelper h) {
        if (RadioGameTests.skip(h, "challenge_motor")) {
            return;
        }
        Go g = new Go(h, "motor", YARD);
        g.then(() -> g.build(YARD, n -> n.equals("m") ? new BlockPos(14, 0, 0) : new BlockPos(0, 0, 0)))
            .then(() -> g.shaft(140)).shows("101").rest(60).notDone()
            // now something to do for it
            .then(() -> h.setBlock(YARD.offset(19, 0, 1), RigBench.state("create:encased_fan[facing=south]"))).done();
    }

    @GameTest(template = "radio_field", timeoutTicks = 3000, batch = "challenge_store")
    public static void challenge_store(GameTestHelper h) {
        Go g = go(h, "store");
        if (g != null) {
            g.then(() -> {
                BlockState s = h.getLevel().getBlockState(g.at.get("dyn"));
                Dial d = ((Tunable) s.getBlock()).dial(s, h.getLevel(), g.at.get("dyn"), 0);
                g.tune("dyn", nearest(d, "132"));
                g.shaft(128);
            }).shows("100").rest(100).notDone().then(() -> g.shaft(0)).shows("110").rest(100).notDone().done();
        }
    }

    @GameTest(template = "radio_field", timeoutTicks = 1200, batch = "challenge_sun", skyAccess = true)
    public static void challenge_sun(GameTestHelper h) {
        Go g = go(h, "sun");
        if (g != null) {
            g.then(() -> h.getLevel().setDayTime(18000)).rest(100).notDone().then(() -> h.getLevel().setDayTime(6000)).done();
        }
    }

    /** The setting of a dial whose text has this in it. */
    private static int nearest(Dial d, String text) {
        for (int i = 0; i <= d.last(); i++) {
            if (d.text().apply(i).getString().contains(text)) {
                return i;
            }
        }
        throw new IllegalStateException("no " + text + " on this dial");
    }

    @GameTest(template = "radio_field", timeoutTicks = 1600, batch = "challenge_steady")
    public static void challenge_steady(GameTestHelper h) {
        Go g = go(h, "steady");
        if (g != null) {
            g.then(() -> g.shaft(150)).rest(400).notDone().then(() -> g.press("sw")).done();
        }
    }

    /** The same without a regulator is not enough. */
    @GameTest(template = "radio_field", timeoutTicks = 3000, batch = "challenge_steady_plain")
    public static void challenge_steady_plain(GameTestHelper h) {
        if (RadioGameTests.skip(h, "challenge_steady_plain")) {
            return;
        }
        Go g = new Go(h, "steady", YARD);
        g.then(() -> {
            g.build(YARD, n -> BlockPos.ZERO);
            g.grid.removeDevice(g.at.get("avr"));
            h.setBlock(YARD.offset(1, 1, 0), Blocks.AIR);
            g.grid.removeDevice(g.at.get("dyn")); // its field wires with it: it feeds itself again
            BlockPos dyn = g.at.get("dyn"), sw = g.at.get("sw"), heater = g.at.get("h");
            g.grid.ensureDevice(dyn, h.getLevel().getBlockState(dyn));
            g.grid.connect(dyn, 0, sw, 0, Wire.Gauge.MEDIUM, 4);
            g.grid.connect(dyn, 1, heater, 1, Wire.Gauge.MEDIUM, 6);
            g.shaft(128);
        }).rest(400).then(() -> g.press("sw")).shows("10").rest(200).notDone();
    }

    @GameTest(template = "radio_field", timeoutTicks = 2000, batch = "challenge_far")
    public static void challenge_far(GameTestHelper h) {
        if (RadioGameTests.skip(h, "challenge_far")) {
            return;
        }
        Go g = new Go(h, "far", new BlockPos(90, 1, 4));
        g.then(() -> {
            g.build(new BlockPos(1, 1, 4), n -> n.equals("tr") || n.equals("h") ? new BlockPos(89, 0, 0) : BlockPos.ZERO);
            // the page leaves out what turns it
            BlockPos behind = g.at.get("alt").south();
            h.getLevel().setBlock(behind, RigBench.state("create:creative_motor[facing=north]"), 3);
            TestCleanup.removeOnFinish(h, behind);
            g.at.put("_", behind);
        }).rest(5).then(() -> g.shaft(128)).done();
    }

    @GameTest(template = "radio_field", timeoutTicks = 600, batch = "challenge_board")
    public static void challenge_board(GameTestHelper h) {
        if (!RadioGameTests.skip(h, "challenge_board")) {
            Go g = new Go(h, "board", YARD);
            g.rest(20).notDone().then(() -> g.board(YARD)).done();
        }
    }

    @GameTest(template = "radio_field", timeoutTicks = 1200, batch = "challenge_blink")
    public static void challenge_blink(GameTestHelper h) {
        if (!RadioGameTests.skip(h, "challenge_blink")) {
            Go g = new Go(h, "blink", YARD);
            g.then(() -> g.board(YARD)).rest(20).notDone().done();
        }
    }

    @GameTest(template = "radio_field", timeoutTicks = 1200, batch = "challenge_stairs")
    public static void challenge_stairs(GameTestHelper h) {
        if (RadioGameTests.skip(h, "challenge_stairs")) {
            return;
        }
        Go g = new Go(h, "stairs", YARD);
        Station[] s = {null};
        int[] sw = {0, 1};
        g.then(() -> s[0] = g.board(YARD)).rest(40);
        for (int i = 0; i < 3; i++) {
            int which = sw[i % 2];
            g.notDone().then(() -> s[0].click(g.hand, which)).rest(30);
        }
        g.done();
    }

    @GameTest(template = "radio_field", timeoutTicks = 2400, batch = "challenge_dusk")
    public static void challenge_dusk(GameTestHelper h) {
        if (RadioGameTests.skip(h, "challenge_dusk")) {
            return;
        }
        Go g = new Go(h, "dusk", YARD);
        long[] before = {0};
        g.then(() -> {
            before[0] = h.getLevel().getDayTime();
            h.getLevel().setDayTime(6000);
            g.board(YARD);
        }).shows("110").rest(60).notDone().then(() -> h.getLevel().setDayTime(18000)).await(() -> g.everDone)
            .then(() -> h.getLevel().setDayTime(before[0]));
    }

    // ---- by radio ----------------------------------------------------------------------------------

    /** Any speed and any hand, but nothing else than SOS. */
    @GameTest(template = "bench")
    public static void morseInkFindsSos(GameTestHelper h) {
        String s = "11100110001100", o = "1111111000111111100011111111000";
        h.assertTrue(MorseInk.sos("000" + s + o + s + "00") == MorseInk.SOS, "SOS, a little uneven");
        h.assertTrue(MorseInk.sos("1101100" + s + o + s) == MorseInk.SOS, "after two false starts");
        h.assertTrue(MorseInk.sos(s + o) == 6, "two thirds of it");
        h.assertTrue(MorseInk.sos(s + s + s) == 3, "dots alone are its first letter, or its last: " + MorseInk.sos(s + s + s));
        h.assertTrue(MorseInk.sos(o + s + o) == 6, "OSO ends with SO: " + MorseInk.sos(o + s + o));
        h.assertTrue(MorseInk.sos("") == 0, "nothing");
        h.succeed();
    }

    /**
     * All three on one link: the valve transmitter keyed by redstone, and 66 blocks away the one-valve set, the amplifier
     * and the tone detector, whose comparator works a Morse register.
     */
    @GameTest(template = "radio_field", timeoutTicks = 2000, batch = "challenge_radio")
    public static void challenge_radio(GameTestHelper h) {
        if (RadioGameTests.skip(h, "challenge_radio")) {
            return;
        }
        BlockPos txAt = new BlockPos(4, 1, 4), rxAt = new BlockPos(70, 1, 4), ampAt = new BlockPos(76, 1, 4), toneAt = new BlockPos(80, 1, 4);
        Go message = new Go(h, "message", toneAt);
        Go hear = new Go(h, "hear", rxAt), carrier = new Go(h, "carrier", txAt);
        BlockPos lever = txAt.offset(1, 0, 0);
        Station tx = new Station(h, "tx", RadioGameTests.layout("valve_morse_transmitter.pcb"), txAt, 10);
        tx.supply(new BlockPos(2, 1, 4), tx.pin(PinKind.VCC, 1), 90);
        tx.supply(new BlockPos(6, 1, 4), tx.pin(PinKind.VCC, 2), 6.3);
        Station rx = new Station(h, "rx", RadioGameTests.layout("one_valve_receiver.pcb"), rxAt, 10);
        rx.supply(rxAt.offset(-2, 0, 0), rx.pin(PinKind.VCC, 1), 22.5);
        rx.supply(rxAt.offset(2, 0, 0), rx.pin(PinKind.VCC, 2), 6.3);
        Station amp = new Station(h, "amp", RadioGameTests.layout("audio_amplifier.pcb"), ampAt, 0);
        amp.supply(ampAt.offset(0, 0, -2), amp.pin(PinKind.VCC, 1), 12);
        Station tone = new Station(h, "tone", RadioGameTests.layout("tone_detector.pcb"), toneAt, 0);
        tone.supply(toneAt.offset(0, 0, -2), tone.pin(PinKind.VCC), 12);
        rx.wire(rx.board, rx.pin(PinKind.OUT), amp.board, amp.pin(PinKind.IN));
        rx.wire(rx.board, rx.pin(PinKind.GND), amp.board, amp.pin(PinKind.GND));
        amp.wire(amp.board, amp.pin(PinKind.OUT), tone.board, tone.pin(PinKind.IN));
        amp.wire(amp.board, amp.pin(PinKind.GND), tone.board, tone.pin(PinKind.GND));
        // a comparator reads the board on its west and works the register on its east
        h.setBlock(toneAt.offset(1, -1, 0), Blocks.STONE);
        h.setBlock(toneAt.offset(1, 0, 0), Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.WEST));
        BlockPos register = toneAt.offset(2, 0, 0);
        h.setBlock(register, VoltaicBlocks.MORSE_REGISTER.getDefaultState());
        BlockPos reg = h.absolutePos(register);
        Runnable down = () -> h.setBlock(lever, Blocks.REDSTONE_BLOCK), up = () -> h.setBlock(lever, Blocks.AIR);
        boolean[] ready = {false};
        double[] reaction = {0}, dial = {0.5};
        int coupler = rx.part(Kind.COUPLER), varcap = rx.part(Kind.VARCAP);
        RadioGameTests.watch(h, 200, List.of(tx, rx, amp, tone));

        carrier.rest(100).notDone().then(down).rest(60).notDone()
            // as the layout comes it sends weakly; tuned higher it does better
            .then(() -> RadioGameTests.turn(tx, tx.part(Kind.VARCAP), 0.1)).await(() -> carrier.everDone)
            .then(() -> RadioGameTests.turn(tx, tx.part(Kind.VARCAP), 0.5)).await(() -> message.everDone);
        hear.await(() -> carrier.everDone && h.getTick() > 200).then(() -> {
            RadioGameTests.turn(amp, amp.part(Kind.POT), 1);
            RadioGameTests.turn(rx, varcap, dial[0]);
            RadioGameTests.turn(rx, coupler, 0);
        }).await(() -> {
            // the reaction up until it just oscillates, then the dial onto a whistle
            if (h.getTick() % 12 == 0) {
                double fTx = tx.device().board().carrierBand().frequency(), fRx = rx.device().board().carrierBand().frequency();
                double miss = fRx - (fTx + 800);
                if (rx.device().board().largestCarrier() <= 0.2) {
                    reaction[0] += 0.01;
                    RadioGameTests.turn(rx, coupler, reaction[0]);
                } else if (Math.abs(miss) < 200) {
                    ready[0] = true;
                } else {
                    dial[0] = Math.max(0, Math.min(1, dial[0] + Math.signum(miss) * Math.min(0.05, Math.abs(miss) / fRx)));
                    RadioGameTests.turn(rx, varcap, dial[0]);
                }
            }
            return ready[0];
        }).notDone();
        for (int i = 0; i < 4; i++) {
            hear.then(up).rest(24).then(down).rest(24);
        }
        hear.await(() -> hear.everDone).then(up).await(() -> message.everDone);
        message.await(() -> hear.everDone).then(up).rest(40).then(() -> h.getLevel().getBlockState(reg).useItemOn(
            new ItemStack(VoltaicItems.PAPER_TAPE.get()), h.getLevel(), message.hand, InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(reg), Direction.UP, reg, false))).rest(20).notDone();
        // (sent again if a stretched dot spoils it, as an operator would)
        for (char c : "...---... ...---... ...---...".toCharArray()) {
            if (c == ' ') {
                message.rest(60);
            } else {
                message.then(down).rest(c == '.' ? 10 : 30).then(up).rest(10);
            }
        }
        message.done();
        TestCleanup.runOnFinish(h, () -> {
            if (h.getLevel().getBlockEntity(reg) instanceof MorseRegisterBlockEntity m) {
                RadioGameTests.log(h, "on the tape: " + m.ink());
            }
        });
    }
}
