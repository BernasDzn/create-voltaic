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
package io.github.bernasdzn.voltaic.solver.grid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import io.github.bernasdzn.voltaic.solver.telephone.Exchange;
import io.github.bernasdzn.voltaic.solver.telephone.LineSelectorDevice;
import io.github.bernasdzn.voltaic.solver.telephone.LineSelectorDevice.State;
import io.github.bernasdzn.voltaic.solver.telephone.TelephoneDevice;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Calls over a step-by-step exchange, from the dial's contact to the voice in the earpiece. */
class TelephoneTest {
    private static final double DT = 0.05;

    private final ElectricalGrid grid = new ElectricalGrid();
    private final List<TelephoneDevice> phones = new ArrayList<>();
    private final List<LineSelectorDevice> selectors = new ArrayList<>();
    private double hertz;
    private double heardFor;

    private void exchange(int lines, double metres, double volts) {
        SignalSourceDevice battery = new SignalSourceDevice(1, Waveform.dc(volts), 0.05, Device.Domain.DC);
        grid.addDevice(battery);
        for (int k = 0; k < lines; k++) {
            LineSelectorDevice s = new LineSelectorDevice(100 + k, 11 + k);
            TelephoneDevice t = new TelephoneDevice(200 + k);
            grid.addDevice(s);
            grid.addDevice(t);
            selectors.add(s);
            phones.add(t);
            grid.connect(s.terminal(0), t.terminal(0), Wire.Gauge.LIGHT, metres);
            grid.connect(s.terminal(1), t.terminal(1), Wire.Gauge.LIGHT, metres);
        }
        Exchange.of(selectors);
        grid.connect(battery.terminal(0), selectors.get(0).terminal(2), Wire.Gauge.MEDIUM, 2);
        grid.connect(battery.terminal(1), selectors.get(0).terminal(3), Wire.Gauge.MEDIUM, 2);
        run(0.5);
    }

    /** What the microphones hear all the time, Pa: no room is quite still. */
    private double hiss;
    private final java.util.Random noise = new java.util.Random(9);

    private void run(double seconds) {
        for (double t = 0; t < seconds - 1e-9; t += DT) {
            for (int p = 0; hiss > 0 && p < phones.size(); p++) {
                float[] faint = new float[400];
                for (int i = 0; i < 400; i++) {
                    faint[i] = (float) (hiss * noise.nextGaussian());
                }
                phones.get(p).hear(faint);
            }
            grid.tick(DT);
            if (Boolean.getBoolean("telephone.trace")) {
                StringBuilder line = new StringBuilder(String.format("%.2f", grid.time()));
                for (LineSelectorDevice s : selectors) {
                    line.append(String.format("  %d %-9s %d.%d %5s %.0fmA", s.number(), s.state(), s.level(), s.place(), names(s.relays()), 1000 * s.amps()));
                }
                line.append("  steps ").append(phones.get(0).network().subSteps()).append(String.format(" %.1f ms", phones.get(0).network().lastSolveNanos() / 1e6));
                System.out.println(line);
            }
        }
    }

    private static String names(int bits) {
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < LineSelectorDevice.RELAYS; k++) {
            out.append((bits >> k & 1) == 0 ? "" : "ABCDEFGHJKVRZ".charAt(k));
        }
        return out.toString();
    }

    private void dial(TelephoneDevice phone, int... digits) {
        for (int d : digits) {
            phone.dial(d);
        }
        while (phone.dialling() > 0) {
            run(DT);
        }
        run(0.4);
    }

    /** Both speak at once: what each hears is the other's voice as well as if only they spoke, and next to nothing of their own. */
    @Test
    void bothMaySpeakAtOnce() {
        exchange(2, 40, 48);
        call(phones.get(0), phones.get(1), 1, 2);
        double[] alone = bothSpeak(0), both = bothSpeak(0.12);
        assertTrue(both[0] < 0.1, "like one's own voice: " + both[0]);
        assertTrue(both[1] > 0.9 * alone[1], "like the other's: " + both[1] + ", when only they speak " + alone[1]);
    }

    /** The tones before a call, and the other's voice, while one's own microphone hears next to nothing: one's own voice stays out all the same. */
    @Test
    void aFaintHissDoesNotLetTheEchoIn() {
        for (double pascals : new double[] {1e-4, 2e-3, 1e-2}) {
            grid.devices().stream().map(Device::id).toList().forEach(grid::removeDevice);
            phones.clear();
            selectors.clear();
            exchange(2, 40, 48);
            hiss = pascals;
            phones.get(0).setOffHook(true);
            run(3);
            phones.get(0).setOffHook(false);
            run(1);
            call(phones.get(0), phones.get(1), 1, 2);
            for (int tick = 0; tick < 60; tick++) {
                float[] voice = new float[400];
                for (int i = 0; i < 400; i++) {
                    voice[i] = (float) (0.2 * noise.nextGaussian());
                }
                phones.get(1).hear(voice);
                run(DT);
            }
            hiss = 0;
            run(0.5);
            // from its very first moment on, for half a second
            double own = 0, there = 0, slow = 0;
            phones.forEach(TelephoneDevice::takeAudio);
            for (int tick = 0; tick < 10; tick++) {
                float[] voice = new float[400];
                for (int i = 0; i < 400; i++) {
                    slow += 0.4 * (noise.nextGaussian() - slow);
                    voice[i] = (float) (0.3 * slow);
                }
                phones.get(0).hear(voice);
                run(DT);
                own += Math.pow(rms(phones.get(0).takeAudio()), 2);
                there += Math.pow(rms(phones.get(1).takeAudio()), 2);
            }
            assertTrue(own < 0.2 * 0.2 * there, pascals + " Pa: " + Math.sqrt(own / there) + " of one's own voice comes back");
        }
    }

    /** How alike what the first phone gives is to what is said into it, and into the second. */
    private double[] bothSpeak(double loudness) {
        java.util.Random noise = new java.util.Random(5);
        double[] colour = new double[2];
        java.util.List<float[]> said = new java.util.ArrayList<>(), heard = new java.util.ArrayList<>();
        phones.forEach(TelephoneDevice::takeAudio);
        for (int tick = 0; tick < 120; tick++) {
            for (int p = 0; p < 2; p++) {
                float[] voice = new float[400];
                double loud = (p == 0 ? loudness : 0.12) * Math.max(0, Math.sin(tick * (p == 0 ? 0.31 : 0.43)));
                for (int i = 0; i < 400; i++) {
                    colour[p] += 0.4 * (noise.nextGaussian() - colour[p]);
                    voice[i] = (float) (loud * colour[p]);
                }
                phones.get(p).hear(voice);
                said.add(voice);
            }
            run(DT);
            heard.add(phones.get(0).takeAudio());
            phones.get(1).takeAudio();
        }
        float[] at = join(heard, 0, 1);
        return new double[] {likeness(join(said, 0, 2), at), likeness(join(said, 1, 2), at)};
    }

    /** Every {@code of}th piece from {@code first} on, of the last two thirds. */
    private static float[] join(java.util.List<float[]> pieces, int first, int of) {
        java.util.List<Float> all = new java.util.ArrayList<>();
        for (int k = first + pieces.size() / 3 / of * of; k < pieces.size(); k += of) {
            for (float v : pieces.get(k)) {
                all.add(v);
            }
        }
        float[] out = new float[all.size()];
        for (int k = 0; k < out.length; k++) {
            out[k] = all.get(k);
        }
        return out;
    }

    /** The best correlation of the two within 4 ms. */
    private static double likeness(float[] a, float[] b) {
        double best = 0;
        for (int lag = -32; lag <= 32; lag++) {
            double ab = 0, aa = 0, bb = 0;
            for (int k = 32; k < Math.min(a.length, b.length) - 32; k++) {
                ab += a[k] * b[k + lag];
                aa += a[k] * a[k];
                bb += b[k + lag] * b[k + lag];
            }
            best = Math.max(best, Math.abs(ab) / Math.sqrt(aa * bb + 1e-30));
        }
        return best;
    }

    /** Speaks a tone into {@code from} for a while, and tells how loud each phone hears it: RMS of its loudest. */
    private double[] talk(TelephoneDevice from, double pascals, double hz, double seconds) {
        double[] sum = new double[phones.size()];
        long n = 0, k = 0;
        phones.forEach(TelephoneDevice::takeAudio);
        for (double t = 0; t < seconds; t += DT) {
            float[] sound = new float[400];
            for (int i = 0; i < 400; i++) {
                sound[i] = (float) (pascals * Math.sin(2 * Math.PI * hz * k++ / 8000));
            }
            from.hear(sound);
            run(DT);
            for (int p = 0; p < sum.length; p++) {
                float[] heard = phones.get(p).takeAudio();
                if (t > 0.3) {
                    for (float v : heard) {
                        sum[p] += v * v;
                    }
                    n += p == 0 ? heard.length : 0;
                }
            }
        }
        for (int p = 0; p < sum.length; p++) {
            sum[p] = Math.sqrt(sum[p] / Math.max(1, n));
        }
        return sum;
    }

    private static double rms(float[] sound) {
        double sum = 0;
        for (float v : sound) {
            sum += v * v;
        }
        return Math.sqrt(sum / Math.max(1, sound.length));
    }

    /** Lifts one, dials the number of another (two digits), and has it answered. */
    private void call(TelephoneDevice from, TelephoneDevice to, int... number) {
        from.setOffHook(true);
        run(0.3);
        dial(from, number);
        run(0.3);
        assertEquals(State.RINGING, selectors.get(phones.indexOf(from)).state());
        to.setOffHook(true);
        run(0.3);
        assertEquals(State.TALKING, selectors.get(phones.indexOf(from)).state());
    }

    @Test
    void aCallFromLiftingTheHandsetToHangingUp() {
        exchange(3, 40, 48);
        TelephoneDevice one = phones.get(0), three = phones.get(2);
        LineSelectorDevice s = selectors.get(0);
        assertEquals(State.IDLE, s.state());
        assertEquals(0, s.amps(), 1e-6);
        one.setOffHook(true);
        run(0.5);
        one.takeAudio();
        run(0.2);
        assertEquals(State.DIALLING, s.state());
        double dialTone = rms(one.takeAudio());
        assertTrue(dialTone > 0.05 && dialTone < 0.4, "dial tone " + dialTone);
        dial(one, 1, 3);
        assertEquals(1, s.level());
        assertEquals(3, s.place());
        assertEquals(State.RINGING, s.state());
        assertEquals(State.CALLED, selectors.get(2).state());
        phones.forEach(TelephoneDevice::takeStrikes);
        run(3);
        int strikes = three.takeStrikes();
        assertTrue(strikes > 40 && strikes <= 52, "hammer hit " + strikes);
        assertEquals(0, phones.get(1).takeStrikes());
        assertEquals(State.RINGING, s.state());
        three.setOffHook(true);
        run(0.3);
        assertEquals(State.TALKING, s.state());
        for (double hz : new double[] {300, 1000, 3000}) {
            double[] there = talk(one, 0.1, hz, 1), back = talk(three, 0.1, hz, 1);
            assertTrue(there[2] > 0.02, hz + " Hz comes through at " + there[2]);
            assertEquals(there[2], back[0], 0.1 * there[2]);
            assertTrue(there[0] < 0.1 * there[2], "hears itself at " + there[0] + " of " + there[2]);
            assertEquals(0, there[1]);
        }
        three.setOffHook(false);
        run(0.6);
        assertEquals(State.ENGAGED, s.state());
        assertEquals(State.IDLE, selectors.get(2).state());
        one.setOffHook(false);
        run(1.5);
        assertEquals(State.IDLE, s.state());
        assertEquals(0, s.level() + s.place());
        assertEquals(0, s.relays());
    }

    @Test
    void aLineInUseIsEngagedAndOneThatIsNotThereDoesNotAnswer() {
        exchange(4, 40, 48);
        call(phones.get(0), phones.get(1), 1, 2);
        TelephoneDevice third = phones.get(2);
        for (int n : new int[] {1, 2, 3, 9}) { // the caller, the one called, itself, nobody
            third.setOffHook(true);
            run(0.3);
            dial(third, 1, n);
            assertEquals(n == 9 ? State.NO_SUCH_LINE : State.ENGAGED, selectors.get(2).state(), "1" + n);
            third.setOffHook(false);
            run(1);
            assertEquals(State.IDLE, selectors.get(2).state());
            assertEquals(State.TALKING, selectors.get(0).state(), "the others talk on");
        }
        // the fourth is free, and both pairs talk at once without hearing each other
        call(third, phones.get(3), 1, 4);
        double[] heard = talk(phones.get(0), 0.3, 1000, 1);
        assertTrue(heard[1] > 0.1, "heard at " + heard[1]);
        assertTrue(heard[2] < 0.01 * heard[1] && heard[3] < 0.01 * heard[1], "crosstalk " + heard[2] + " " + heard[3]);
    }

    @Test
    void everyDigitIsAsManySteps() {
        exchange(2, 40, 48);
        TelephoneDevice one = phones.get(0);
        for (int[] n : new int[][] {{0, 0}, {5, 9}, {2, 1}}) {
            one.setOffHook(true);
            run(0.3);
            selectors.get(0).takeSteps();
            dial(one, n);
            int up = n[0] == 0 ? 10 : n[0], round = n[1] == 0 ? 10 : n[1];
            assertEquals(up, selectors.get(0).level());
            assertEquals(round, selectors.get(0).place());
            assertEquals(up + round, selectors.get(0).takeSteps());
            one.setOffHook(false);
            run(1);
            assertEquals(0, selectors.get(0).level());
        }
    }

    @Test
    void itWorksOnLongLinesAndWeakBatteries() {
        for (double[] c : new double[][] {{40, 60}, {40, 32}, {20_000, 48}}) {
            grid.devices().stream().map(Device::id).toList().forEach(grid::removeDevice);
            phones.clear();
            selectors.clear();
            exchange(2, c[0], c[1]);
            call(phones.get(0), phones.get(1), 1, 2);
            double[] heard = talk(phones.get(0), 0.2, 1000, 1);
            assertTrue(heard[1] > (c[0] > 1000 ? 0.015 : 0.03), c[0] + " m, " + c[1] + " V: " + heard[1]);
        }
    }

    @Test
    void hangingUpEndsItAtAnyMoment() {
        exchange(2, 40, 48);
        TelephoneDevice one = phones.get(0);
        for (double after : new double[] {0.05, 0.4, 0.5, 0.75, 0.9, 1.3, 1.6, 3, 5}) {
            one.setOffHook(true);
            run(0.1);
            one.dial(1);
            one.dial(2);
            run(after);
            one.setOffHook(false);
            run(1.5);
            for (LineSelectorDevice s : selectors) {
                assertEquals(0, s.relays(), "after " + after);
                assertEquals(0, s.level() + s.place());
            }
        }
    }

    @Test
    void aHandsetLeftOffIsScoldedAndThenLeftAlone() {
        exchange(2, 40, 48);
        phones.get(0).setOffHook(true);
        run(35);
        assertEquals(State.ENGAGED, selectors.get(0).state());
        run(30);
        phones.get(0).takeAudio();
        run(2);
        assertTrue(rms(phones.get(0).takeAudio()) < 1e-4);
        assertTrue(phones.get(0).network().subSteps() < 5, "still at work: " + phones.get(0).network().subSteps());
        phones.get(0).setOffHook(false);
        run(1);
        call(phones.get(0), phones.get(1), 1, 2);
    }

    @Test
    void aCallOutlivesARebuiltNetwork() {
        exchange(3, 40, 48);
        call(phones.get(0), phones.get(1), 1, 2);
        grid.disconnect(grid.connectionsOf(phones.get(2).id()).get(0));
        run(0.5);
        assertEquals(State.TALKING, selectors.get(0).state());
        assertTrue(talk(phones.get(1), 0.2, 1000, 1)[0] > 0.05);
    }

    @Test
    void twoWhoCallAThirdAtOnceDoNotBothGetThem() {
        exchange(3, 40, 48);
        for (int k = 0; k < 2; k++) {
            phones.get(k).setOffHook(true);
        }
        run(0.3);
        for (int k = 0; k < 2; k++) {
            phones.get(k).dial(1);
            phones.get(k).dial(3);
        }
        run(2.5);
        assertEquals(java.util.Set.of(State.RINGING, State.ENGAGED),
            java.util.Set.of(selectors.get(0).state(), selectors.get(1).state()));
    }
}
