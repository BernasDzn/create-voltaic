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
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.recorder.TapeLibrary;
import io.github.bernasdzn.voltaic.content.recorder.TapeRecorderBlock;
import io.github.bernasdzn.voltaic.content.recorder.TapeRecorderBlockEntity;
import io.github.bernasdzn.voltaic.content.recorder.TapeRecorderBlockEntity.Key;
import io.github.bernasdzn.voltaic.content.recorder.TapeRecording;
import io.github.bernasdzn.voltaic.solver.board.Audio;
import io.github.bernasdzn.voltaic.sound.PlaybackQueue;
import io.github.bernasdzn.voltaic.sound.SoundStreams;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The tape recorder, and voices on their way through a microphone, a tape and a loudspeaker. */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecorderGameTests {
    private RecorderGameTests() {}

    /** Seconds that are said, and that are listened to. */
    private static final int SAID = 3, PLAYED = 4;

    /** What the printed voice recorder plays is what was said to it: the same wave, not only as loud. */
    @GameTest(template = "machine_hall", timeoutTicks = 600, batch = "recorder-voice")
    public static void aVoiceComesBackOffTheTape(GameTestHelper h) {
        if (RadioGameTests.skip(h, "aVoiceComesBackOffTheTape")) {
            return;
        }
        BlockPos at = h.absolutePos(new BlockPos(3, 2, 3));
        StructureTemplate t = h.getLevel().getStructureManager()
            .get(ResourceLocation.fromNamespaceAndPath(Voltaic.MOD_ID, "machines/recorder")).orElseThrow();
        ComputerGameTests.print(h, t, at, Rotation.NONE, 0);
        MachineScript run = new MachineScript(h.getLevel(), h.makeMockPlayer(GameType.SURVIVAL), "recorder", at, List.of(
            "use 1 1 0", "put 2 2 1 voltaic:magnetic_tape 1", "wait 40", "press 2 2 1 RECORD", "voice 3 2 0 " + SAID, "wait 10",
            "press 2 2 1 REWIND", "wait 15", "press 2 2 1 PLAY"));
        int[] heardFrom = {-1};
        h.onEachTick(() -> {
            if (h.getTick() < 10 || heardFrom[0] >= 0) {
                return;
            }
            run.tick(h.getTick());
            if (run.done()) {
                heardFrom[0] = (int) h.getTick();
                RadioGameTests.HEARD.clear();
            }
        });
        h.onEachTick(() -> {
            if (heardFrom[0] < 0 || h.getTick() != heardFrom[0] + PLAYED * 20) {
                return;
            }
            List<Float> heard = null;
            for (int part = 0; part < 100 && heard == null; part++) {
                heard = RadioGameTests.HEARD.get(SoundStreams.key(at.offset(3, 2, 0), part));
            }
            h.assertTrue(heard != null, "the loudspeaker plays");
            float[] played = new float[PLAYED * 8000], said = new float[SAID * 8000];
            for (int i = 0; i < Math.min(played.length, heard.size()); i++) {
                played[i] = heard.get(i);
            }
            for (int tick = 0; tick < SAID * 20; tick++) {
                short[] s = MachineScript.speech(tick);
                for (int i = 0; i < s.length; i++) {
                    said[tick * 400 + i / 6] += s[i] / 6f / 32767;
                }
            }
            double like = likeness(said, played);
            System.out.println("[recorder] what is played is like what was said: " + like + ", loud " + rms(played) + " of " + rms(said));
            h.assertTrue(like > 0.6, "what is played is like what was said: only " + like);
            h.succeed();
        });
    }

    /**
     * Sound that comes a tick's worth at a time, now sooner and now later, is played without a
     * hole in it for a minute, and not much later than it came. Plays the sound engine's part:
     * it looks once a tick, takes back the buffers that have played and asks for as many.
     */
    @GameTest(template = "bench")
    public static void soundPlaysWithoutHoles(GameTestHelper h) {
        if (RadioGameTests.skip(h, "soundPlaysWithoutHoles")) {
            return;
        }
        java.util.Random uneven = new java.util.Random(1);
        PlaybackQueue queue = new PlaybackQueue();
        java.util.ArrayDeque<short[]> held = new java.util.ArrayDeque<>();
        int ticks = 1200, tick = Audio.RATE / 20;
        int next = 0, wanted = 1, at = 0;
        double comes = 0;
        // a sample at a time; those sent count 1, 2, 3 ... so that a hole or a skip shows
        for (int now = 0; next < ticks; now++) {
            if (now >= comes) {
                short[] samples = new short[tick];
                for (int i = 0; i < tick; i++) {
                    samples[i] = (short) ((next * tick + i) % 30000 + 1);
                }
                queue.push(samples);
                next++;
                comes = (next + 0.4 * uneven.nextDouble()) * tick;
            }
            if (now % tick == 170) {
                int played = 0;
                while (!held.isEmpty() && held.peekFirst().length == 0) {
                    held.removeFirst();
                    played++;
                }
                for (int i = now < tick ? PlaybackQueue.BUFFERS : played; i > 0; i--) {
                    held.addLast(queue.read(now * 1_000_000_000L / Audio.RATE));
                }
            }
            // what has played stays in line, as an empty one, until the engine looks again
            short[] playing = null;
            int skip = 0;
            for (short[] b : held) {
                if (b.length > 0) {
                    playing = b;
                    break;
                }
                skip++;
            }
            if (now < tick) {
                continue;
            }
            h.assertTrue(playing != null, "the engine ran out of sound after " + now + " samples");
            short v = playing[at++];
            if (at == playing.length) {
                short[][] all = held.toArray(new short[0][]);
                all[skip] = new short[0];
                held.clear();
                held.addAll(List.of(all));
                at = 0;
            }
            if (v == wanted % 30000 || v == 30000 && wanted % 30000 == 0) {
                wanted++;
            } else {
                h.assertTrue(v == 0 && wanted == 1 || wanted > 1 && v == (wanted - 2) % 30000 + 1,
                    "a hole after " + wanted + " samples: " + v);
            }
        }
        int late = ticks * tick - wanted;
        h.assertTrue(late < Audio.RATE * 0.3, "it plays " + late + " samples late");
        h.succeed();
    }

    private static double rms(float[] x) {
        double s = 0;
        for (float v : x) {
            s += v * v;
        }
        return Math.sqrt(s / x.length);
    }

    /** The largest correlation between two waves, whichever way up, with either up to a second behind. */
    private static double likeness(float[] a, float[] b) {
        double best = 0, all = 0;
        for (float v : a) {
            all += v * v;
        }
        for (int lag = -8000; lag <= 8000; lag++) {
            double sum = 0, power = 0;
            for (int i = Math.max(0, -lag); i < a.length && i + lag < b.length; i++) {
                sum += a[i] * b[i + lag];
                power += b[i + lag] * b[i + lag];
            }
            best = Math.max(best, Math.abs(sum) / Math.sqrt(all * power + 1e-12));
        }
        return best;
    }

    /** Redstone plays the tape from its start and winds it back; the reel and its sound outlive a reload. */
    @GameTest(template = "bench", timeoutTicks = 400, batch = "recorder-redstone")
    public static void theTapeRecorderFollowsRedstone(GameTestHelper h) {
        if (RadioGameTests.skip(h, "theTapeRecorderFollowsRedstone")) {
            return;
        }
        BlockPos deckAt = new BlockPos(4, 2, 4), signal = deckAt.below();
        h.setBlock(deckAt.south(), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.NORTH));
        h.setBlock(deckAt, VoltaicBlocks.TAPE_RECORDER.getDefaultState().setValue(TapeRecorderBlock.HORIZONTAL_FACING, Direction.NORTH));
        TestCleanup.removeOnFinish(h, h.absolutePos(deckAt));
        TapeRecorderBlockEntity deck = h.getBlockEntity(deckAt);
        deck.setReel(new ItemStack(VoltaicItems.MAGNETIC_TAPE.get()));
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(deck.getSpeed() != 0, "the shaft turns"))
            .thenExecute(() -> deck.press(Key.RECORD, null))
            .thenIdle(60)
            .thenExecute(() -> {
                h.assertTrue(deck.key() == Key.RECORD && deck.place() > 0, "the tape runs: " + deck.place());
                h.setBlock(signal, Blocks.REDSTONE_BLOCK);
            })
            .thenWaitUntil(() -> h.assertTrue(deck.key() == Key.PLAY, "it plays once it is wound back"))
            .thenExecute(() -> {
                h.assertTrue(deck.place() < 1600, "from the start: " + deck.place());
                TapeRecording label = deck.reel().get(VoltaicDataComponents.TAPE_RECORDING.get());
                h.assertTrue(label != null && label.used() > 1000, "the reel says how much is on it: " + label);
                TapeLibrary onIt = TapeLibrary.open(h.getLevel().getServer(), label.id());
                h.assertTrue(onIt.tape().used() == label.used() && onIt.isDirty(), "its sound is kept with the world");
                CompoundTag saved = deck.saveWithFullMetadata(h.getLevel().registryAccess());
                TapeRecorderBlockEntity back = (TapeRecorderBlockEntity) net.minecraft.world.level.block.entity.BlockEntity
                    .loadStatic(deck.getBlockPos(), deck.getBlockState(), saved, h.getLevel().registryAccess());
                h.assertTrue(back != null && back.key() == Key.PLAY && ItemStack.isSameItemSameComponents(back.reel(), deck.reel())
                    && back.place() == deck.place(), "the reel, the key and the place outlive a reload");
            })
            .thenIdle(20)
            .thenExecute(() -> h.setBlock(signal, Blocks.STONE))
            .thenWaitUntil(() -> h.assertTrue(deck.key() == Key.STOP && deck.place() == 0, "it winds back and stops"))
            .thenSucceed();
    }
}
