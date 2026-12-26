package io.github.bernasdzn.voltaic.solver.board;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The shipped voice radio: two stations of three boards each, on the air at the same time. */
class VoiceRadioTest {
    private static final int RATE = 8000;
    private final MachineBench bench = new MachineBench();

    /**
     * Somebody speaks up on both sides at once, after a while of silence: each side hears the other, and itself not. The
     * stations stand so near each other that there is no hiss to keep the receivers on their toes; they rested on the
     * steady carrier, then, and missed the first word.
     */
    @Test
    void bothSidesTalkAtOnce(@TempDir Path dir) throws IOException {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            tell(pool, "source ps 12 0.01");
            String[] sides = {"red", "blue"};
            int[] hertz = {700, 1100};
            for (int i = 0; i < 2; i++) {
                String n = sides[i];
                for (String b : new String[] {n + "_voice", n + "_sender", n + "_receiver"}) {
                    String file = b.endsWith("voice") ? "voiceradio_voice" : "voiceradio_" + b;
                    tell(pool, "board " + b + " " + Files.readString(Path.of("../docs/layouts/machines/" + file + ".pcb")).trim());
                    tell(pool, "wire ps.+ " + b + ".VCC");
                    tell(pool, "wire ps.- " + b + ".GND");
                }
                tell(pool, "wire " + n + "_voice.SAY " + n + "_sender.SAY");
                tell(pool, "wire " + n + "_receiver.DET " + n + "_voice.DET");
                tell(pool, "wire " + n + "_receiver.REF " + n + "_voice.REF");
                tell(pool, "mast " + n + "_sender " + 17 * i + " 12");
                tell(pool, "mast " + n + "_receiver " + (17 * i + 2) + " 12");
                tell(pool, "control " + n + "_sender " + part("voiceradio_" + n + "_sender", BoardDesign.Kind.COIL) + " " + (i == 0 ? 0.40 : 0.36));
                tell(pool, "listen " + n + "_voice " + speaker());
            }
            tell(pool, "run 70");
            for (int i = 0; i < 2; i++) {
                heard(pool, sides[i], dir);
                ByteBuffer tone = ByteBuffer.allocate(4 * RATE).order(ByteOrder.LITTLE_ENDIAN);
                for (int k = 0; k < RATE; k++) {
                    tone.putFloat((float) (0.1 * Math.sin(2 * Math.PI * hertz[i] * k / RATE)));
                }
                Files.write(dir.resolve(sides[i]), tone.array());
                tell(pool, "say " + sides[i] + "_voice " + dir.resolve(sides[i]));
            }
            // half a second for the way there, a quarter of one to look at
            tell(pool, "run 10");
            heard(pool, "red", dir);
            heard(pool, "blue", dir);
            tell(pool, "run 5");
            for (int i = 0; i < 2; i++) {
                float[] s = heard(pool, sides[i], dir);
                double other = strength(s, hertz[1 - i]), own = strength(s, hertz[i]);
                System.out.printf("voice radio: %s hears the other at %.3f, itself at %.4f%n", sides[i], other, own);
                assertTrue(other > 0.05, sides[i] + " hears the other side's first word: " + other);
                assertTrue(own < 0.05 * other, sides[i] + " doesn't hear itself: " + own);
            }
            assertEquals("none", bench.answer("burnt", pool));
        } finally {
            pool.shutdownNow();
        }
    }

    /** A tape radio's receiver sixty blocks from a voice radio that is on: silence, until its own other end sends. */
    @Test
    void aTapeRadioNearByHearsOnlyItsOwn() throws IOException {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            tell(pool, "source ps 12 0.01");
            tell(pool, "source half 6 0.01");
            tell(pool, "wire half.- ps.-");
            String[] boards = {"taperadio_receiver", "taperadio_sender", "voiceradio_red_sender", "voiceradio_blue_sender"};
            int[] at = {0, 17, 60, 77};
            for (int i = 0; i < boards.length; i++) {
                String b = boards[i];
                tell(pool, "board " + b + " " + Files.readString(Path.of("../docs/layouts/machines/" + b + ".pcb")).trim());
                tell(pool, "wire ps.+ " + b + ".VCC");
                tell(pool, "wire ps.- " + b + ".GND");
                tell(pool, "mast " + b + " " + at[i] + " 12");
            }
            for (String sound : new String[] {"voiceradio_red_sender.SAY", "voiceradio_blue_sender.SAY", "taperadio_sender.SOUND"}) {
                tell(pool, "wire half.+ " + sound);
            }
            tell(pool, "source send 0 0.01");
            tell(pool, "wire send.- ps.-");
            tell(pool, "wire send.+ taperadio_sender.SEND");
            tell(pool, "control taperadio_receiver " + part("taperadio_receiver", BoardDesign.Kind.VARCAP) + " 0.28");
            tell(pool, "control taperadio_sender " + part("taperadio_sender", BoardDesign.Kind.COIL) + " 0.39");
            tell(pool, "run 30");
            double silent = carrier(pool);
            tell(pool, "set send 12");
            tell(pool, "run 30");
            double sending = carrier(pool);
            assertTrue(silent < 0.05, "it hears the voice radio: " + silent);
            assertTrue(sending > 0.4, "it hears its other end: " + sending);
        } finally {
            pool.shutdownNow();
        }
    }

    private double carrier(ExecutorService pool) {
        return Double.parseDouble(bench.answer("v taperadio_receiver.REF", pool))
            - Double.parseDouble(bench.answer("v taperadio_receiver.DET", pool));
    }

    private void tell(ExecutorService pool, String line) {
        String answer = bench.answer(line, pool);
        assertTrue(!answer.startsWith("error"), line + ": " + answer);
    }

    private static int part(String board, BoardDesign.Kind kind) throws IOException {
        BoardDesign d = BoardDesign.decode(Files.readString(Path.of("../docs/layouts/machines/" + board + ".pcb")).trim());
        int i = 0;
        while (d.parts().get(i).kind() != kind) {
            i++;
        }
        return i;
    }

    private static int speaker() throws IOException {
        return part("voiceradio_voice", BoardDesign.Kind.SPEAKER);
    }

    /** What a side's loudspeaker has played since this was last asked. */
    private float[] heard(ExecutorService pool, String side, Path dir) throws IOException {
        Path file = dir.resolve(side + "_heard");
        tell(pool, "heard " + side + "_voice " + speaker() + " " + file);
        var b = ByteBuffer.wrap(Files.readAllBytes(file)).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer();
        float[] out = new float[b.remaining()];
        b.get(out);
        return out;
    }

    /** How much of a tone is in it, peak. */
    private static double strength(float[] s, double hertz) {
        double re = 0, im = 0;
        for (int k = 0; k < s.length; k++) {
            double w = 1 - Math.cos(2 * Math.PI * k / s.length); // (no edges for the other tone to leak over)
            re += w * s[k] * Math.cos(2 * Math.PI * hertz * k / RATE);
            im += w * s[k] * Math.sin(2 * Math.PI * hertz * k / RATE);
        }
        return 2 * Math.hypot(re, im) / Math.max(1, s.length);
    }
}
