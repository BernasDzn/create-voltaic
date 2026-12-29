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
import io.github.bernasdzn.voltaic.content.television.CameraBlockEntity;
import io.github.bernasdzn.voltaic.content.television.SetBlock;
import io.github.bernasdzn.voltaic.content.television.SetBlockEntity;
import io.github.bernasdzn.voltaic.content.television.Televisions;
import io.github.bernasdzn.voltaic.content.television.TransmitterBlockEntity;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.television.Receiver;
import io.github.bernasdzn.voltaic.solver.television.SetSupplyDevice;
import io.github.bernasdzn.voltaic.solver.television.SignalDevice;
import io.github.bernasdzn.voltaic.solver.television.Standard;
import io.github.bernasdzn.voltaic.sound.SoundStreams;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** From a camera to a picture on a set, by wire and through the air. */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TelevisionGameTests {
    private TelevisionGameTests() {}

    private static BlockPos put(GameTestHelper h, int x, int y, int z, BlockState state) {
        h.setBlock(new BlockPos(x, y, z), state);
        BlockPos at = h.absolutePos(new BlockPos(x, y, z));
        LevelGrid.get(h.getLevel()).ensureDevice(at, h.getLevel().getBlockState(at));
        return at;
    }

    private static SetBlockEntity set(GameTestHelper h, BlockPos at) {
        return (SetBlockEntity) h.getLevel().getBlockEntity(at);
    }

    /** Ports: 0 mains, then its sockets. */
    private static void wire(LevelGrid g, BlockPos a, int portA, BlockPos b, int portB) {
        g.connect(a, 2 * portA, b, 2 * portB, Wire.Gauge.LIGHT, 5);
        g.connect(a, 2 * portA + 1, b, 2 * portB + 1, Wire.Gauge.LIGHT, 5);
    }

    private static String state(LevelGrid g, BlockPos at) {
        return g.device(at) instanceof SetSupplyDevice d ? d.mainsVolts() + " V " + d.power() + " W, warm " + d.heat() + (d.isBlown() ? ", blown" : "") : "none";
    }

    /** Mean light of the left and of the right half of a picture. */
    private static double[] halves(Receiver r) {
        double[] sum = new double[2];
        int[] n = new int[2];
        for (int k = 0; k < r.lineCount(); k++) {
            Receiver.Line l = r.lines()[k];
            for (int c = 20; c < Standard.COLUMNS - 20; c++) {
                if (Math.abs(c - 80) > 10 && l.y > 0.3 && l.y < 0.7) {
                    sum[c / 80] += l.light[c];
                    n[c / 80]++;
                }
            }
        }
        return new double[] {sum[0] / Math.max(1, n[0]), sum[1] / Math.max(1, n[1])};
    }

    /** One camera, a white and a black wall before it: a set on its line and another one on channel 1 show which is which. */
    @GameTest(template = "machine_hall", timeoutTicks = 700, batch = "television")
    public static void aPictureGoesOut(GameTestHelper h) {
        if (RadioGameTests.skip(h, "aPictureGoesOut")) {
            return;
        }
        Televisions.alwaysWatched = true;
        LevelGrid g = LevelGrid.get(h.getLevel());
        BlockPos mains = put(h, 1, 2, 1, VoltaicBlocks.CREATIVE_AC_SOURCE.getDefaultState());
        CreativeSourceBlockEntity s = (CreativeSourceBlockEntity) h.getLevel().getBlockEntity(mains);
        CompoundTag st = s.settings().copy();
        st.putDouble("voltage_rms", 120);
        s.applySettings(st);
        BlockPos camera = put(h, 4, 2, 1, VoltaicBlocks.TELEVISION_CAMERA.getDefaultState());
        BlockPos sender = put(h, 6, 2, 1, VoltaicBlocks.TELEVISION_TRANSMITTER.getDefaultState());
        BlockPos near = put(h, 8, 2, 1, VoltaicBlocks.TELEVISION_SET.getDefaultState()), far = put(h, 9, 2, 1, VoltaicBlocks.TELEVISION_SET.getDefaultState());
        BlockPos mast = put(h, 6, 4, 1, VoltaicBlocks.TELEVISION_AERIAL.getDefaultState()), roof = put(h, 9, 4, 1, VoltaicBlocks.TELEVISION_AERIAL.getDefaultState());
        for (BlockPos p : new BlockPos[] {camera, sender, near, far}) {
            wire(g, mains, 0, p, 0);
        }
        wire(g, camera, 1, sender, 1);
        wire(g, camera, 1, near, 1);
        g.connect(sender, 4, mast, 0, Wire.Gauge.LIGHT, 5);
        g.connect(sender, 5, mast, 1, Wire.Gauge.LIGHT, 5);
        g.connect(far, 4, roof, 0, Wire.Gauge.LIGHT, 5);
        g.connect(far, 5, roof, 1, Wire.Gauge.LIGHT, 5);
        for (int y = 2; y < 5; y++) {
            for (int x = 2; x < 7; x++) {
                h.setBlock(new BlockPos(x, y, 4), x > 4 || x == 4 && y == 9 ? Blocks.SNOW_BLOCK : Blocks.BLACK_CONCRETE);
            }
        }
        CameraBlockEntity c = (CameraBlockEntity) h.getLevel().getBlockEntity(camera);
        var ahead = h.absolutePos(new BlockPos(4, 2, 4)).getCenter().subtract(camera.getCenter());
        c.aim((float) Math.toDegrees(Math.atan2(-ahead.x, ahead.z)), 0);
        c.setLens(2);
        set(h, near).setKnob(SetBlock.CHANNEL, 0);
        set(h, far).setKnob(SetBlock.CHANNEL, 1);
        float[] tone = new float[400];
        for (int i = 0; i < tone.length; i++) {
            tone[i] = (float) (0.1 * Math.sin(2 * Math.PI * 1000 * i / 8000));
        }
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(set(h, near).steadiness() > 0.95 && set(h, far).steadiness() > 0.95, "both pictures stand: "
                + set(h, near).steadiness() + ", " + set(h, far).steadiness() + "; supply " + state(g, near) + ", " + state(g, camera)))
            .thenIdle(40)
            .thenExecute(() -> {
                for (BlockPos p : new BlockPos[] {near, far}) {
                    double[] light = halves(set(h, p).receiver());
                    RadioGameTests.log(h, "light left and right: " + light[0] + ", " + light[1]);
                    // looking south, what is further east is on the left
                    h.assertTrue(light[0] > 3 * light[1] && light[0] > 0.2, "the snow is on the left: " + light[0] + ", " + light[1]);
                    h.assertTrue(set(h, p).getBlockState().getValue(SetBlock.LIT), "it gives light");
                    h.assertTrue(set(h, p).getBlockState().getAnalogOutputSignal(h.getLevel(), p) > 8, "a comparator reads a strong station");
                }
                TransmitterBlockEntity t = (TransmitterBlockEntity) h.getLevel().getBlockEntity(sender);
                h.assertTrue(t.isOn(), "it sends");
                RadioGameTests.HEARD.clear();
            })
            .thenExecuteFor(40, () -> c.hearSound(tone))
            .thenExecute(() -> {
                for (BlockPos p : new BlockPos[] {near, far}) {
                    var heard = RadioGameTests.listen(SoundStreams.key(p, 0));
                    RadioGameTests.log(h, "heard from a set: " + heard);
                    h.assertTrue(heard.rms() > 0.03 && Math.abs(heard.pitch() - 1000) < 30, "the sound comes with the picture: " + heard);
                }
                long[] load = Televisions.of(h.getLevel()).load();
                RadioGameTests.log(h, "a tick: " + load[0] / 1e6 + " ms beside the server, " + load[1] / 1e6 + " ms on it");
                LevelGrid back = LevelGrid.reloaded(g, h.getLevel().registryAccess());
                h.assertTrue(back.device(far) instanceof SetSupplyDevice d && d.heat() > 0.9, "it is warm after a reload");
                h.assertTrue(back.auxDevice(sender) instanceof SignalDevice d && d.portCount() == 2, "and its sockets are there");
                // another channel: nothing there
                set(h, far).setKnob(SetBlock.CHANNEL, 3);
            })
            .thenIdle(40)
            .thenExecute(() -> {
                h.assertTrue(set(h, far).steadiness() < 0.7, "snow doesn't stand: " + set(h, far).steadiness());
                h.assertTrue(set(h, far).getBlockState().getAnalogOutputSignal(h.getLevel(), far) == 0, "nothing on channel 3");
            })
            .thenSucceed();
    }
}
