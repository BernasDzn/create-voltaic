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

import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.content.challenge.Attempt;
import io.github.bernasdzn.voltaic.content.challenge.Challenge;
import io.github.bernasdzn.voltaic.content.challenge.Challenges;
import io.github.bernasdzn.voltaic.content.board.PanelLayout;
import io.github.bernasdzn.voltaic.content.bus.KeyboardBlockEntity;
import io.github.bernasdzn.voltaic.content.bus.LedScreenBlock;
import io.github.bernasdzn.voltaic.content.bus.LedScreenBlockEntity;
import io.github.bernasdzn.voltaic.content.nuclear.ReactorGaugeBlockEntity;
import io.github.bernasdzn.voltaic.content.recorder.TapeRecorderBlock;
import io.github.bernasdzn.voltaic.content.recorder.TapeRecorderBlockEntity;
import io.github.bernasdzn.voltaic.content.telephone.TelephoneBlockEntity;
import io.github.bernasdzn.voltaic.content.television.SetBlockEntity;
import io.github.bernasdzn.voltaic.content.television.Televisions;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.board.LedScreen;
import io.github.bernasdzn.voltaic.solver.element.MagneticTape;
import io.github.bernasdzn.voltaic.solver.grid.device.MeterDevice;
import io.github.bernasdzn.voltaic.solver.telephone.LineSelectorDevice;
import io.github.bernasdzn.voltaic.sound.SoundStreams;
import io.github.bernasdzn.voltaic.sound.Voices;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.Tunable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;
import java.util.function.IntToDoubleFunction;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A player at a machine: works through a script a line at a time, clicking keys, throwing levers
 * and looking for what must follow. Tests run one to its end; a benchmark's says {@code loop}, and
 * from there on is played over and over, with what went wrong counted.
 *
 * <p>Lines of a script, positions from the schematic's corner:
 * <pre>
 *   wait TICKS
 *   use X Y Z                                   right-click a block
 *   key X Y Z LABEL                             click the key with that label on a covered board
 *   set X Y Z PART POSITION                     a knob or switch of a board, by part index, 0 to 1
 *   drop X Y Z ITEM                             an item falls into this place
 *   digits N  X Y Z ...  TEXT  WITHIN           the seven-segment digits of N boards, left to right (_ dark, ? any)
 *   level X Y Z TERMINAL LOW HIGH WITHIN        volts from a board's ground
 *   carrier X Y Z                               prints the radio a board's tuned circuit holds, for finding a knob's place
 *   state X Y Z PROPERTY VALUE WITHIN           a block state property
 *   block X Y Z BLOCK WITHIN                    what block stands there
 *   put X Y Z ITEM COUNT                        a stack in the first slot of a container
 *   give X Y Z ITEM COUNT                       right-click a block from the north with a stack in the hand; all of it must go in
 *   type X Y Z TEXT                             on a keyboard, \\r for its return key
 *   screen X Y Z PATTERN  WITHIN                a computer's screen says something this regular expression finds
 *   voice X Y Z SECONDS                         somebody talks at a place, and the script waits for them to finish
 *   talk X Y Z SECONDS                          the same, but it goes on meanwhile
 *   hear X Y Z LOW HIGH WITHIN                  how loud a board's loudspeaker plays: RMS over a tick, of full volume
 *   lay X Y Z                                   a telephone's handset is lifted and laid beside it
 *   dial X Y Z NUMBER                           on its dial, digit by digit
 *   hangup X Y Z
 *   rings X Y Z YES WITHIN                      whether it rings, true or false
 *   ear X Y Z LOW HIGH WITHIN                   how loud its handset is, as with hear
 *   line X Y Z STATE WITHIN                     what a line selector is doing
 *   note X Y Z PITCH                            a note block's harp sounds at a place, pitch 0.5 to 2
 *   record X Y Z SEED SECONDS                   the tape on a recorder holds that long a piece of data, another for each seed
 *   copied X Y Z SEED SECONDS WITHIN            and a recorder's tape holds a copy of it: every flip there, none further off than data stands
 *   challenge X Y Z ID TICKS                    the guide's challenge ID is met by what stands around a place
 *   loop                                        the lines from here on are played again and again
 * </pre>
 */
public final class MachineScript {
    /** Seven-segment patterns by the character they show, segments a to g as bits 0 to 6. */
    private static final String[] GLYPHS = {"0abcdef", "1bc", "2abdeg", "3abcdg", "4bcfg", "5acdfg", "6acdefg", "6cdefg", "7abc",
        "8abcdefg", "9abcdfg", "9abcfg", "_", "-g"};

    private final ServerLevel level;
    private final Player player;
    private final String name;
    private final BlockPos at;
    private final List<String> script;
    private int line;
    private long since;
    private long now;
    private String failure;
    private boolean told = true;
    private double patience = 1;
    private int loop = -1;
    private int rounds;
    private int failures;
    /** Who talks while the script goes on. */
    private final List<Talker> talkers = new ArrayList<>();

    /** A challenge the guide looks at while the script waits for it, and how it looks. */
    private Attempt attempt;
    private Consumer<LevelGrid> looks;

    private record Talker(UUID who, Vec3 mouth, long from, int ticks) {}

    public MachineScript(ServerLevel level, Player player, String name, BlockPos at, List<String> script) {
        this.level = level;
        this.player = player;
        this.name = name;
        this.at = at;
        this.script = script;
    }

    /** Says nothing of the lines that hold, and waits {@code patience} times as long for each. */
    public MachineScript quietly(double patience) {
        told = false;
        this.patience = patience;
        return this;
    }

    /** Goes on with the script, {@code now} ticks from whenever its clock began. */
    public void tick(long now) {
        this.now = now;
        talkers.removeIf(t -> {
            int said = (int) (now - t.from);
            if (said >= t.ticks) {
                Voices.fellSilent(t.who);
                return true;
            }
            Voices.spoke(t.who, () -> new Voices.Mouth(level, t.mouth), speech(said), false);
            return false;
        });
        while (!done() && failure == null && step(script.get(line))) {
            line++;
            since = now;
            if (line == script.size() && loop >= 0) {
                line = loop;
                rounds++;
                return;
            }
        }
        if (failure != null && loop >= 0) {
            // the player shrugs and goes on with the next line
            failures++;
            failure = null;
            line = line + 1 < script.size() ? line + 1 : loop;
            since = now;
        }
    }

    public boolean done() {
        return line >= script.size();
    }

    /** Whether it has come to what it goes on doing. */
    public boolean warm() {
        return loop >= 0 || done();
    }

    /** What went wrong, or null. */
    public String failure() {
        return failure;
    }

    /** How often a looping script has been played through. */
    public int rounds() {
        return rounds;
    }

    /** How many lines of a looping script didn't hold. */
    public int failures() {
        return failures;
    }

    /** Does or checks a line; false to try it again next tick. */
    private boolean step(String l) {
        String[] w = l.split(" ");
        long waited = now - since;
        switch (w[0]) {
            case "loop" -> {
                loop = line + 1;
                return true;
            }
            case "wait" -> {
                return waited >= Integer.parseInt(w[1]);
            }
            case "use" -> {
                BlockPos p = pos(w, 1);
                click(p, Vec3.atCenterOf(p));
                return true;
            }
            case "key" -> {
                BlockPos p = pos(w, 1);
                BlockState state = level.getBlockState(p);
                for (PanelLayout.Item i : PanelLayout.of(board(p).design()).items()) {
                    if (i.kind() == BoardDesign.Kind.BUTTON && i.label().equals(w[4])) {
                        click(p, Vec3.atLowerCornerOf(p).add(Placement.SURFACE_FLAT.pixel(state, i.x(), PanelLayout.TOP, i.z())));
                        return true;
                    }
                }
                throw new IllegalStateException(l + ": no such key");
            }
            case "set" -> {
                // (by the block, as a hand does it: it tells its board again whenever it is loaded)
                if (!(level.getBlockEntity(pos(w, 1)) instanceof CircuitBoardBlockEntity b)) {
                    throw new IllegalStateException(l + ": no board");
                }
                b.setControl(Integer.parseInt(w[4]), Double.parseDouble(w[5]));
                return true;
            }
            case "put" -> {
                ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(w[4])), Integer.parseInt(w[5]));
                if (level.getBlockEntity(pos(w, 1)) instanceof TapeRecorderBlockEntity deck) {
                    deck.setReel(stack);
                } else {
                    ((Container) level.getBlockEntity(pos(w, 1))).setItem(0, stack);
                }
                return true;
            }
            case "give" -> {
                BlockPos p = pos(w, 1);
                ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(w[4])), Integer.parseInt(w[5]));
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                level.getBlockState(p).useItemOn(stack, level, player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(p), Direction.NORTH, p, false));
                if (!player.getMainHandItem().isEmpty()) {
                    failure = name + ", line " + (line + 1) + " (" + l + "): " + player.getMainHandItem() + " is left";
                }
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                return true;
            }
            case "press" -> {
                BlockPos p = pos(w, 1);
                BlockState state = level.getBlockState(p);
                click(p, TapeRecorderBlock.keyAt(state, p, TapeRecorderBlockEntity.Key.valueOf(w[4])), state.getValue(Placement.HORIZONTAL_FACING));
                return true;
            }
            case "record" -> {
                boolean[] data = data(Integer.parseInt(w[4]), Integer.parseInt(w[5]));
                MagneticTape tape = deck(w).recorded();
                for (int i = 0; i < data.length; i++) {
                    tape.write(i, data[i] ? 1 : -1);
                }
                return true;
            }
            case "copied" -> {
                String worst = compare(data(Integer.parseInt(w[4]), Integer.parseInt(w[5])), deck(w).recorded());
                return check(l, waited, worst == null, worst);
            }
            case "voice" -> {
                Vec3 mouth = Vec3.atCenterOf(pos(w, 1));
                int said = (int) waited, words = Integer.parseInt(w[4]) * 20;
                if (said < words) {
                    Voices.spoke(VOICE, () -> new Voices.Mouth(level, mouth), speech(said), false);
                    return false;
                }
                Voices.fellSilent(VOICE);
                return true;
            }
            case "talk" -> {
                talkers.add(new Talker(UUID.randomUUID(), Vec3.atCenterOf(pos(w, 1)), now, Integer.parseInt(w[4]) * 20));
                return true;
            }
            case "lay" -> {
                phone(w).lay();
                return true;
            }
            case "hangup" -> {
                phone(w).hangUp();
                return true;
            }
            case "dial" -> {
                for (char c : w[4].toCharArray()) {
                    phone(w).dial(c - '0');
                }
                return true;
            }
            case "rings" -> {
                BlockPos p = pos(w, 1);
                boolean rings = level.getBlockState(p).getAnalogOutputSignal(level, p) == 15;
                return check(l, waited, rings == Boolean.parseBoolean(w[4]), rings ? "rings" : "is silent");
            }
            case "ear" -> {
                Double loud = RadioGameTests.AUDIO.remove(SoundStreams.key(pos(w, 1), 0));
                if (waited == 0) {
                    return false;
                }
                double rms = loud == null ? 0 : loud;
                return check(l, waited, rms >= Double.parseDouble(w[4]) && rms <= Double.parseDouble(w[5]),
                    String.format(Locale.ROOT, "says %.4f", rms));
            }
            case "line" -> {
                String state = LevelGrid.get(level).device(pos(w, 1)) instanceof LineSelectorDevice d ? d.state().name().toLowerCase(Locale.ROOT) : "nothing";
                return check(l, waited, state.equals(w[4]), "is " + state);
            }
            case "stands" -> {
                Televisions.alwaysWatched = true; // there is nobody here to look at it
                double steady = level.getBlockEntity(pos(w, 1)) instanceof SetBlockEntity set ? set.steadiness() : -1;
                return check(l, waited, waited > 20 && steady >= Double.parseDouble(w[4]) && steady <= Double.parseDouble(w[5]),
                    String.format(Locale.ROOT, "stands %.2f", steady));
            }
            case "hear" -> {
                BlockPos p = pos(w, 1);
                List<BoardDesign.Part> parts = board(p).design().parts();
                int speaker = 0;
                while (parts.get(speaker).kind() != BoardDesign.Kind.SPEAKER) {
                    speaker++;
                }
                Double loud = RadioGameTests.AUDIO.remove(SoundStreams.key(p, speaker));
                if (waited == 0) {
                    return false; // that was played before
                }
                double rms = loud == null ? 0 : loud;
                return check(l, waited, rms >= Double.parseDouble(w[4]) && rms <= Double.parseDouble(w[5]),
                    String.format(Locale.ROOT, "plays at %.3f", rms));
            }
            case "type" -> {
                ((KeyboardBlockEntity) level.getBlockEntity(pos(w, 1))).keys()
                    .feed(l.substring(String.join(" ", w[0], w[1], w[2], w[3], "").length()).replace("\\r", "\r"));
                return true;
            }
            case "screen" -> {
                BlockPos p = pos(w, 1);
                LedScreenBlock.Whole whole = LedScreenBlock.whole(level, p, level.getBlockState(p));
                LedScreen screen = whole == null ? null : ((LedScreenBlockEntity) level.getBlockEntity(whole.home())).screen();
                String text = screen == null ? "" : screen.text();
                String pattern = l.substring(String.join(" ", w[0], w[1], w[2], w[3], "").length(), l.lastIndexOf(' '));
                return check(l, waited, Pattern.compile(pattern).matcher(text).find(), "says " + text.replaceAll("\\s+", " "));
            }
            case "note" -> {
                level.playSound(null, pos(w, 1), SoundEvents.NOTE_BLOCK_HARP.value(), SoundSource.RECORDS, 3, Float.parseFloat(w[4]));
                return true;
            }
            case "drop" -> {
                Vec3 v = Vec3.atBottomCenterOf(pos(w, 1)).add(0, 0.6, 0);
                ItemEntity e = new ItemEntity(level, v.x, v.y, v.z,
                    new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(w[4]))), 0, 0, 0);
                level.addFreshEntity(e);
                return true;
            }
            case "digits" -> {
                int n = Integer.parseInt(w[1]);
                StringBuilder shown = new StringBuilder();
                for (int i = 0; i < n; i++) {
                    shown.append(digits(pos(w, 2 + 3 * i)));
                }
                return check(l, waited, shown.toString().matches(w[2 + 3 * n].replace('?', '.')), "shows " + shown);
            }
            case "level" -> {
                BlockPos p = pos(w, 1);
                double v = volts(p, Integer.parseInt(w[4]));
                return check(l, waited, v >= Double.parseDouble(w[5]) && v <= Double.parseDouble(w[6]),
                    String.format(Locale.ROOT, "stands at %.2f V", v));
            }
            case "carrier" -> {
                CircuitBoardBlockEntity be = (CircuitBoardBlockEntity) level.getBlockEntity(pos(w, 1));
                int aerial = -1;
                for (int i = 0; i < be.design().pins().size(); i++) {
                    aerial = be.design().pins().get(i).kind() == BoardDesign.PinKind.AERIAL ? i : aerial;
                }
                System.out.printf(Locale.ROOT, "[machine-test %s t=%d] %s: %.3g V at %.0f Hz, hears %.3g V%n", name, now, l,
                    be.device().board().largestCarrier(), be.device().board().carrierBand().frequency(), aerial < 0 ? 0 : be.device().aerialEmf(aerial));
                return true;
            }
            case "tune" -> {
                BlockPos p = pos(w, 1);
                BlockState s = level.getBlockState(p);
                ((Tunable) s.getBlock()).tune(s, level, p, Integer.parseInt(w[4]), Integer.parseInt(w[5]));
                return true;
            }
            case "reads" -> {
                double v = shows(pos(w, 1));
                return check(l, waited, v >= Double.parseDouble(w[4]) && v <= Double.parseDouble(w[5]), String.format(Locale.ROOT, "reads %.4g", v));
            }
            case "challenge" -> {
                if (attempt == null) {
                    Attempt a = attempt = new Attempt(Challenge.get(w[4]));
                    Vec3 stands = pos(w, 1).getCenter();
                    looks = g -> {
                        if (g == LevelGrid.get(level)) {
                            a.look(level, g, stands, player);
                        }
                    };
                    Challenges.watch(looks);
                }
                boolean met = check(l, waited, attempt.done(), "shows " + attempt.marks().readings());
                if (met || failure != null) {
                    Challenges.unwatch(looks);
                    attempt = null;
                }
                return met;
            }
            case "operate" -> {
                // somebody at the lever of a reactor's rods: a little out while it makes less heat than wanted and doesn't rise fast
                double heat = shows(pos(w, 4)), rate = shows(pos(w, 7)), end = shows(pos(w, 10)), want = Double.parseDouble(w[13]);
                boolean there = end >= Double.parseDouble(w[14]);
                BlockPos p = pos(w, 1);
                BlockState s = level.getBlockState(p);
                if (waited % 10 == 0 || there) {
                    ((Tunable) s.getBlock()).tune(s, level, p, 0, there ? 10 : heat > 1.5 * want ? 5 : heat < want && rate < (heat < 1e3 ? 4 : 1.5) ? 14 : 10);
                }
                return check(l, waited, there, String.format(Locale.ROOT, "%.4g W, %.4g", heat, end));
            }
            case "state" -> {
                BlockState s = level.getBlockState(pos(w, 1));
                String v = s.getProperties().stream().filter(p -> p.getName().equals(w[4])).findFirst()
                    .map(p -> s.getValue(p).toString().toLowerCase(Locale.ROOT)).orElse("no such property");
                return check(l, waited, v.equals(w[5]), "is " + v + " (" + s + ")");
            }
            case "block" -> {
                BlockState s = level.getBlockState(pos(w, 1));
                return check(l, waited, BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString().equals(w[4]), "holds " + s);
            }
            default -> throw new IllegalStateException("unknown line " + l);
        }
    }

    private TelephoneBlockEntity phone(String[] w) {
        return (TelephoneBlockEntity) level.getBlockEntity(pos(w, 1));
    }

    private TapeRecorderBlockEntity deck(String[] w) {
        return (TapeRecorderBlockEntity) level.getBlockEntity(pos(w, 1));
    }

    /** Cells in half a bit of the Voltaic-65's: it writes 640 of them a second. */
    private static final double HALF = MagneticTape.CELLS_PER_SECOND / 640.0 / 2;

    /** Which way a tape of random bits is magnetised, as the Voltaic-65 writes them: over at the start of every bit, and in the middle of a 1. */
    private static boolean[] data(int seed, int seconds) {
        Random random = new Random(seed);
        boolean[] out = new boolean[seconds * MagneticTape.CELLS_PER_SECOND];
        boolean up = false;
        int cell = 0;
        for (int half = 0; cell < out.length; half++) {
            // (ones to begin with, as a program has)
            up ^= half % 2 == 0 || half < out.length / HALF / 4 || random.nextBoolean();
            for (; cell < out.length && cell < (half + 1) * HALF; cell++) {
                out[cell] = up;
            }
        }
        return out;
    }

    /** The lengths between the flips of a tape, cells; the last one's end isn't on it. */
    private static List<Double> flips(int cells, IntToDoubleFunction at) {
        List<Double> out = new ArrayList<>();
        double last = Double.NaN;
        int way = 0;
        for (int i = 1; i < cells; i++) {
            double m = at.applyAsDouble(i), before = at.applyAsDouble(i - 1);
            // (past the hiss, and past what is left between two bits that went by without a flip)
            if (Math.abs(m) > 0.1 && (int) Math.signum(m) != way) {
                double where = before * m < 0 ? i - m / (m - before) : i;
                out.add(where - last);
                last = where;
                way = (int) Math.signum(m);
            }
        }
        return out;
    }

    /** What is wrong with a copy of {@code data} that stands somewhere on a tape, or null. */
    private static String compare(boolean[] data, MagneticTape copy) {
        List<Double> want = flips(data.length, i -> data[i] ? 1 : -1), got = flips(copy.used(), copy::at);
        // what goes for a long one there and what for a short is told apart halfway: a third of a half to either side
        int from = want.size() / 2, best = 0;
        for (int shift = -from; shift + from < got.size(); shift++) {
            int same = 0;
            while (from + same < want.size() - 1 && from + shift + same < got.size() && from + shift + same >= 0
                && want.get(from + same) > 1.5 * HALF == got.get(from + shift + same) > 1.5 * HALF) {
                same++;
            }
            best = Math.max(best, same);
        }
        return from + best >= want.size() - 1 ? null
            : "holds " + best + " of the " + (want.size() - 1 - from) + " flips in a row, of " + got.size() + " on " + copy.used() + " cells";
    }

    private static final UUID VOICE = UUID.randomUUID();

    /** A tick of something like speech, as a voice chat hands it over: four syllables a second, each a buzz that glides through two vowels. */
    static short[] speech(int tick) {
        short[] out = new short[Voices.RATE / 20];
        for (int i = 0; i < out.length; i++) {
            double t = tick / 20.0 + (double) i / Voices.RATE, syllable = Math.sin(Math.PI * 4 * t % Math.PI);
            double pitch = 130 * t + 0.6 * Math.sin(2 * Math.PI * 1.3 * t), v = 0;
            for (int k = 1; k <= 24; k++) {
                double f = 130 * k, a = f / (450 + 250 * Math.sin(2 * Math.PI * 2 * t)), b = f / (1500 + 500 * Math.cos(2 * Math.PI * t));
                v += (Math.exp(-8 * (a - 1) * (a - 1)) + 0.5 * Math.exp(-20 * (b - 1) * (b - 1))) * Math.sin(2 * Math.PI * k * pitch);
            }
            out[i] = (short) (32767 * 0.1 * syllable * v);
        }
        return out;
    }

    private boolean check(String l, long waited, boolean holds, String shows) {
        if (holds) {
            if (told) {
                System.out.println("[machine-test " + name + " t=" + now + "] after " + waited + ": " + l + " (" + shows + ")");
            }
        } else if (waited >= Integer.parseInt(l.substring(l.lastIndexOf(' ') + 1)) * patience) {
            failure = name + ", line " + (line + 1) + " (" + l + "): " + shows;
        }
        return holds;
    }

    private void click(BlockPos p, Vec3 hit) {
        click(p, hit, Direction.NORTH);
    }

    private void click(BlockPos p, Vec3 hit, Direction side) {
        BlockState state = level.getBlockState(p);
        state.useWithoutItem(level, player, new BlockHitResult(hit, side, p, false));
    }

    private BlockPos pos(String[] w, int i) {
        return at.offset(Integer.parseInt(w[i]), Integer.parseInt(w[i + 1]), Integer.parseInt(w[i + 2]));
    }

    private CircuitBoardBlockEntity board(BlockPos p) {
        if (level.getBlockEntity(p) instanceof CircuitBoardBlockEntity be && be.design() != null) {
            return be;
        }
        throw new IllegalStateException("no board at " + p.subtract(at).toShortString());
    }

    private double shows(BlockPos p) {
        return level.getBlockEntity(p) instanceof ReactorGaugeBlockEntity g ? g.value()
            : LevelGrid.get(level).device(p) instanceof MeterDevice m ? m.reading() : Double.NaN;
    }

    private double volts(BlockPos p, int terminal) {
        if (!(LevelGrid.get(level).device(p) instanceof BoardDevice d)) {
            return Double.NaN;
        }
        List<BoardDesign.Pin> pins = board(p).design().pins();
        for (int g = 0; g < pins.size(); g++) {
            if (pins.get(g).kind() == BoardDesign.PinKind.GND) {
                return d.pinVoltage(terminal) - d.pinVoltage(g);
            }
        }
        return d.pinVoltage(terminal);
    }

    /** What the seven-segment digits of the board at {@code p} show, in the order they were drawn. */
    private String digits(BlockPos p) {
        BoardDesign d = board(p).design();
        if (!(LevelGrid.get(level).device(p) instanceof BoardDevice device)) {
            return "?";
        }
        float[] shown = device.indicators();
        List<BoardDesign.Part> parts = d.parts();
        StringBuilder out = new StringBuilder();
        parts.stream().filter(q -> q.kind() == BoardDesign.Kind.SEVEN_SEGMENT)
            .sorted(java.util.Comparator.comparingInt(BoardDesign.Part::x)).forEach(q -> {
                int i = parts.indexOf(q) * 2;
                int packed = i < shown.length ? (int) shown[i] : 0;
                StringBuilder lit = new StringBuilder();
                for (int s = 0; s < 7; s++) {
                    if ((packed >> 3 * s & 7) > 1) {
                        lit.append((char) ('a' + s));
                    }
                }
                String c = "?";
                for (String g : GLYPHS) {
                    if (g.substring(1).contentEquals(lit)) {
                        c = g.substring(0, 1);
                    }
                }
                out.append(c);
            });
        return out.toString();
    }
}
