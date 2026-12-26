package io.github.bernasdzn.voltaic.solver.board;

import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.RelayLink;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SwitchDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import io.github.bernasdzn.voltaic.solver.lockstep.LockstepSimulator;
import io.github.bernasdzn.voltaic.solver.element.MagneticTape;
import io.github.bernasdzn.voltaic.solver.grid.device.TapeHeadDevice;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * A bench for machines of several boards, worked from a script on standard input: one
 * command a line, one line back. tools/machines/bench.py drives it.
 *
 * <pre>
 *   board NAME DESIGN        place a board (DESIGN is .pcb text, to the end of the line)
 *   source NAME VOLTS OHMS   a source; its ends are NAME.+ and NAME.-
 *   ac NAME VOLTS HZ OHMS    the same with a sine, volts RMS
 *   resistor NAME OHMS       a load; its ends are NAME.1 and NAME.2
 *   switch NAME              an open switch; NAME.1 and NAME.2
 *   wire A.PIN B.PIN         a wire between two terminals (a pin's name, or its label: "IN 2")
 *   set NAME VOLTS           sets a source
 *   close NAME 0|1           works a switch
 *   control BOARD PART X     sets a hand control
 *   redstone BOARD 0|1       a redstone signal at a board
 *   air BOARD CELSIUS LUX    the warmth and light its sensors feel
 *   sound BOARD PASCAL HZ    a sound at its microphones
 *   say BOARD FILE           a voice at its microphones from now on: a file of 32-bit little-endian floats, Pa at 8 kHz
 *   listen BOARD PART        keeps what this speaker plays from now on
 *   heard BOARD PART FILE    writes that, -1..1 at 8 kHz, and starts afresh
 *   deck NAME                a tape recorder with a fresh tape: NAME.1 records, NAME.3 plays, NAME.2 is common
 *   tape NAME STATE          works it: stop, record or play, from the start of the tape
 *   cells NAME put|get FILE  what is on its tape: 32-bit little-endian floats, -1..1, a cell each
 *   shaft NAME 0|1           stops the tape where it is, or has it go on from there
 *   place NAME               which cell is at the head
 *   mast BOARD X HEIGHT      an aerial on the board's AERIAL post, X blocks along the line, and an earth of 25 ohms
 *   aerial BOARD Y X1 Y1 Z1 X2 Y2 Z2 ...   one of these runs of wire, the first of them from the board, over earth at Y, blocks
 *   band BOARD               how a radio board's start-up watch and carrier are doing, and its steps in the last tick
 *   wave BOARD PART LEAD     how much of the carrier is at a part's lead, volts peak
 *   run TICKS                runs the whole machine
 *   until BOARD N            runs it until that board has met the grid N times more: N ticks, or more on a busy
 *                            server; answers how many it took
 *   v A.PIN                  volts there, above the board's ground (a load's: across it)
 *   trace BOARD PART LEAD    keeps the volts at a part's lead from now on, step by step; with "carrier" after it, those
 *                            of the carrier there
 *   traced BOARD PART LEAD FILE   writes them, as pairs of 64-bit little-endian floats (seconds, volts), and starts afresh
 *   show BOARD PART          the two numbers its part shows
 *   burnt                    boards that burnt, and why, or whose copper melted
 *   cost                     since the last call: ms a tick and worst ms of the grid and of each board, the grid's
 *                            sub-steps and factorizations a tick, its nodes
 * </pre>
 */
public final class MachineBench {
    private static final double DT = 0.05;

    private final ElectricalGrid grid = new ElectricalGrid();
    private final BoardHost host = new BoardHost(grid);
    private final Map<String, Device> devices = new LinkedHashMap<>();
    private final Map<String, double[]> cost = new LinkedHashMap<>();
    /** What is said at a board: the samples, and how many of them it has heard. */
    private final Map<BoardDevice, Object[]> voices = new LinkedHashMap<>();
    private final Map<String, java.io.ByteArrayOutputStream> heard = new LinkedHashMap<>();
    private final Map<String, MagneticTape> tapes = new LinkedHashMap<>();
    /** Which key of each recorder is down: stop, record or play. */
    private final Map<String, String> works = new LinkedHashMap<>();
    private long ids = 1;
    private int ticks;
    private long factored;
    /** Of the grid since the last call: ms, worst ms, sub-steps, matrices factored. */
    private final double[] gridCost = new double[4];

    public static void main(String[] args) throws IOException {
        PrintStream out = System.out;
        System.setOut(System.err); // only answers go to standard output
        MachineBench bench = new MachineBench();
        ExecutorService pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors(), r -> {
            Thread t = new Thread(r, "bench");
            t.setDaemon(true);
            return t;
        });
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        for (String line = in.readLine(); line != null; line = in.readLine()) {
            String answer;
            try {
                answer = bench.answer(line.strip(), pool);
            } catch (RuntimeException e) {
                answer = "error " + e;
            }
            out.println(answer.replace('\n', ' '));
            out.flush();
        }
    }

    String answer(String line, ExecutorService pool) {
        String[] w = line.split(" ", 3);
        switch (w[0]) {
            case "board" -> {
                BoardDesign d = BoardDesign.decode(w[2].strip());
                BoardDevice b = new BoardDevice(ids++, d, false);
                if (b.board().circuit() == null) {
                    return "error " + d.name() + ": " + b.board().problems();
                }
                add(w[1], b);
            }
            case "source" -> {
                String[] v = w[2].split(" ");
                add(w[1], new SignalSourceDevice(ids++, Waveform.dc(Double.parseDouble(v[0])), Double.parseDouble(v[1]),
                    Device.Domain.DC));
            }
            case "ac" -> {
                String[] v = w[2].split(" ");
                add(w[1], new SignalSourceDevice(ids++, Waveform.sineRms(Double.parseDouble(v[0]), Double.parseDouble(v[1]), 0),
                    Double.parseDouble(v[2]), Device.Domain.AC));
            }
            case "resistor" -> add(w[1], new ResistorDevice(ids++, Double.parseDouble(w[2])));
            case "lamp" -> { // a filament lamp: volts, watts
                String[] v = w[2].split(" ");
                add(w[1], new LampDevice(ids++, Double.parseDouble(v[0]), Double.parseDouble(v[1])));
            }
            case "switch" -> add(w[1], new SwitchDevice(ids++, false));
            // the mod's DC motor (terminals 1 to 4: armature, field), running light on its own inertia
            case "motor" -> {
                WoundDcMachineDevice d = new WoundDcMachineDevice(ids++, new WoundDcMachineDevice.Rating(120, 128, 20, 0.05, 0.03, 0.6, false));
                d.releaseShaft();
                add(w[1], d);
            }
            case "rpm" -> {
                WoundDcMachineDevice d = (WoundDcMachineDevice) device(w[1]);
                if (w.length > 2) {
                    d.setRpm(Double.parseDouble(w[2]));
                }
                return String.format(Locale.ROOT, "%.6g %.6g %.6g", d.rpm(), d.current(), d.fluxPu());
            }
            // the mod's contactor: its coil under the name, its contact under the name and _contact
            case "contactor" -> {
                RelayLink link = new RelayLink(ids++, ids++, 120, 30, 0.05, 100, false);
                add(w[1], link.coil());
                add(w[1] + "_contact", link.contact());
            }
            case "wire" -> {
                End a = end(w[1]), b = end(w[2]);
                grid.connect(a.device.terminal(a.terminal), b.device.terminal(b.terminal), Wire.Gauge.LIGHT, 3);
            }
            case "set" -> ((SignalSourceDevice) device(w[1])).setWaveform(Waveform.dc(Double.parseDouble(w[2])));
            case "live" -> ((SignalSourceDevice) device(w[1])).setConnected(w[2].equals("1"));
            case "close" -> ((SwitchDevice) device(w[1])).setClosed(w[2].equals("1"));
            case "control" -> {
                String[] v = w[2].split(" ");
                board(w[1]).setControl(Integer.parseInt(v[0]), Double.parseDouble(v[1]));
            }
            case "redstone" -> board(w[1]).setRedstone(w[2].equals("1"));
            case "air" -> {
                String[] v = w[2].split(" ");
                ((BoardDevice) device(w[1])).setSurroundings(new Surroundings(Double.parseDouble(v[0]), Double.parseDouble(v[1]), 0));
            }
            case "sound" -> {
                String[] v = w[2].split(" ");
                ((BoardDevice) device(w[1])).hearSound(Double.parseDouble(v[0]), Double.parseDouble(v[1]));
            }
            case "say" -> {
                try {
                    var b = java.nio.ByteBuffer.wrap(java.nio.file.Files.readAllBytes(java.nio.file.Path.of(w[2])))
                        .order(java.nio.ByteOrder.LITTLE_ENDIAN).asFloatBuffer();
                    float[] all = new float[b.remaining()];
                    b.get(all);
                    voices.put(board(w[1]), new Object[] {all, 0});
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }
            case "listen" -> heard.put(w[1] + " " + w[2], new java.io.ByteArrayOutputStream());
            case "heard" -> {
                String[] v = w[2].split(" ");
                try {
                    java.nio.file.Files.write(java.nio.file.Path.of(v[1]), heard.get(w[1] + " " + v[0]).toByteArray());
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
                heard.get(w[1] + " " + v[0]).reset();
            }
            case "deck" -> {
                add(w[1], new TapeHeadDevice(ids++));
                tapes.put(w[1], new MagneticTape());
            }
            case "tape" -> {
                works.put(w[1], w[2]);
                wind(w[1], 0, MagneticTape.CELLS_PER_SECOND);
            }
            case "shaft" -> wind(w[1], ((TapeHeadDevice) device(w[1])).place(), w[2].equals("1") ? MagneticTape.CELLS_PER_SECOND : 0);
            case "place" -> {
                return String.format(Locale.ROOT, "%.0f", ((TapeHeadDevice) device(w[1])).place());
            }
            case "cells" -> {
                String[] v = w[2].split(" ");
                MagneticTape tape = tapes.get(w[1]);
                java.nio.file.Path file = java.nio.file.Path.of(v[1]);
                try {
                    if (v[0].equals("put")) {
                        var b = java.nio.ByteBuffer.wrap(java.nio.file.Files.readAllBytes(file)).order(java.nio.ByteOrder.LITTLE_ENDIAN).asFloatBuffer();
                        for (int i = 0; b.hasRemaining(); i++) {
                            tape.write(i, b.get());
                        }
                    } else {
                        var b = java.nio.ByteBuffer.allocate(4 * tape.used()).order(java.nio.ByteOrder.LITTLE_ENDIAN);
                        for (int i = 0; i < tape.used(); i++) {
                            b.putFloat((float) tape.at(i));
                        }
                        java.nio.file.Files.write(file, b.array());
                    }
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }
            case "mast" -> {
                String[] v = w[2].split(" ");
                double x = Double.parseDouble(v[0]), top = 1 + Double.parseDouble(v[1]);
                BoardDevice b = board(w[1]);
                b.setAerial(end(w[1] + ".AERIAL").terminal, io.github.bernasdzn.voltaic.solver.rf.AerialGeometry.fedAt(x, 1, 0, 0, 1e-3)
                    .wire(x, 1, 0, x, top, 0).build(), 25, 1e-6);
            }
            case "aerial" -> {
                double[] p = java.util.Arrays.stream(w[2].split(" ")).mapToDouble(Double::parseDouble).toArray();
                var g = io.github.bernasdzn.voltaic.solver.rf.AerialGeometry.fedAt(p[1], p[2], p[3], p[0], 1e-3);
                for (int i = 1; i + 5 < p.length; i += 6) {
                    g.wire(p[i], p[i + 1], p[i + 2], p[i + 3], p[i + 4], p[i + 5]);
                }
                board(w[1]).setAerial(end(w[1] + ".AERIAL").terminal, g.build(), 25, 1e-6);
            }
            case "band" -> {
                BoardDevice b = board(w[1]);
                return b.board().startupReport() + String.format(Locale.ROOT, " carrier=%.4g steps=%d iterations=%d failures=%d hears=%.3g", b.board().largestCarrier(),
                    host.entry(b).lastAdvance().steps(), host.entry(b).lastAdvance().iterations(), host.entry(b).lastAdvance().failures(), b.design().pins().stream().anyMatch(q -> q.kind() == BoardDesign.PinKind.AERIAL) ? b.aerialEmf(end(w[1] + ".AERIAL").terminal) : 0);
            }
            case "wave" -> {
                Board b = board(w[1]).board();
                String[] v = w[2].split(" ");
                int[] at = b.design().parts().get(Integer.parseInt(v[0])).terminals()[Integer.parseInt(v[1])];
                return String.format(Locale.ROOT, "%.6g", b.carrierAt(at[0], at[1]));
            }
            case "run" -> run(Integer.parseInt(w[1]), pool);
            case "until" -> {
                BoardDevice b = board(w[1]);
                long to = b.exchangeCount() + Integer.parseInt(w[2]);
                int n = 0;
                for (; b.exchangeCount() < to; n++) {
                    run(1, pool);
                }
                return Integer.toString(n);
            }
            case "v" -> {
                End e = end(w[1]);
                if (e.device instanceof BoardDevice b) {
                    return String.format(Locale.ROOT, "%.4f", b.pinVoltage(e.terminal));
                }
                return String.format(Locale.ROOT, "%.4f", e.device.network() == null ? 0 : e.device.network().voltageBetween(e.device, 0, 1));
            }
            case "amps" -> { // into a board at a pin
                End e = end(w[1]);
                return String.format(Locale.ROOT, "%.6g", ((BoardDevice) e.device).pinCurrent(e.terminal));
            }
            case "swap" -> { // a pin's last exchange: the board's volts and ohms, the grid's ohms, the pin's mean and peak
                End e = end(w[1]);
                BoardDevice b = (BoardDevice) e.device;
                double[] x = b.exchangeOf(e.terminal);
                return String.format(Locale.ROOT, "%.4g V %.4g ohm, grid %.4g ohm, stands %.4g peak %.4g", x[0], x[1], x[2],
                    b.pinVoltage(e.terminal), b.pinPeak(e.terminal));
            }
            case "trace" -> {
                Board b = board(w[1]).board();
                String[] v = w[2].split(" ");
                boolean carrier = v.length > 2;
                int[] at = b.design().parts().get(Integer.parseInt(v[0])).terminals()[Integer.parseInt(v[1])];
                int net = b.netAt(at[0], at[1]);
                java.io.ByteArrayOutputStream to = new java.io.ByteArrayOutputStream();
                heard.put(w[1] + " " + v[0] + " " + v[1], to);
                b.circuit().addStepListener((time, dt) -> to.writeBytes(java.nio.ByteBuffer.allocate(16)
                    .order(java.nio.ByteOrder.LITTLE_ENDIAN).putDouble(time).putDouble(carrier ? b.carrierAt(at[0], at[1]) : b.netVoltage(net)).array()));
            }
            case "traced" -> {
                String[] v = w[2].split(" ");
                java.io.ByteArrayOutputStream from = heard.get(w[1] + " " + v[0] + " " + v[1]);
                try {
                    java.nio.file.Files.write(java.nio.file.Path.of(v[2]), from.toByteArray());
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
                from.reset();
            }
            case "show" -> {
                float[] s = board(w[1]).indicators();
                int i = Integer.parseInt(w[2]) * 2;
                return i + 1 < s.length ? String.format(Locale.ROOT, "%.9g %.6g", s[i], s[i + 1]) : "0 0";
            }
            case "failed" -> { // parts of a board that have failed, by index
                BoardDevice b = board(w[1]);
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < b.design().parts().size(); i++) {
                    if (b.partFailed(i)) {
                        sb.append(i).append(' ').append(b.design().parts().get(i).kind()).append("; ");
                    }
                }
                return sb.isEmpty() ? "none" : sb.toString();
            }
            case "burnt" -> {
                StringBuilder sb = new StringBuilder();
                devices.forEach((n, d) -> {
                    if (d instanceof BoardDevice b) {
                        if (b.burnt()) {
                            sb.append(n).append(": ").append(b.burnCause()).append("; ");
                        }
                        if (b.board().copper() != null && b.board().copper().segments().stream().anyMatch(Copper.Segment::burnt)) {
                            sb.append(n).append(": its copper melted; ");
                        }
                    }
                });
                return sb.isEmpty() ? "none" : sb.toString();
            }
            case "cost" -> {
                StringBuilder sb = new StringBuilder();
                sb.append(String.format(Locale.ROOT, "GRID %.2f %.1f;", gridCost[0] / Math.max(1, ticks), gridCost[1]));
                sb.append(String.format(Locale.ROOT, "STEPS %.1f %.1f;", gridCost[2] / Math.max(1, ticks), gridCost[3] / Math.max(1, ticks)));
                sb.append(String.format(Locale.ROOT, "NODES %d 0;", grid.networks().stream().mapToInt(n -> n.nodeCount()).sum()));
                java.util.Arrays.fill(gridCost, 0);
                cost.forEach((n, c) -> sb.append(String.format(Locale.ROOT, "%s %.2f %.1f;", n, c[0] / Math.max(1, ticks), c[1])));
                cost.clear();
                ticks = 0;
                return sb.toString();
            }
            default -> throw new IllegalArgumentException("unknown command " + w[0]);
        }
        return "ok";
    }

    /** Has a recorder do what its key says from this place on; stopped, its head is on neither wire. */
    private void wind(String name, double place, double speed) {
        String key = works.getOrDefault(name, "stop");
        ((TapeHeadDevice) device(name)).run(key.equals("stop") ? null : tapes.get(name), place, speed, key.equals("record"));
    }

    private void run(int count, ExecutorService pool) {
        for (int i = 0; i < count; i++) {
            grid.beginTick();
            voices.forEach((b, v) -> {
                float[] all = (float[]) v[0];
                int at = (int) v[1];
                if (at < all.length) {
                    b.hearSound(java.util.Arrays.copyOfRange(all, at, at + 400));
                    v[1] = at + 400;
                }
            });
            host.beginTick();
            grid.endTick(DT, pool);
            host.endTick(DT, pool);
            grid.beginTick();
            host.simulator().beginTick();
            double ms = 0;
            long made = 0;
            for (var n : grid.networks()) {
                ms = Math.max(ms, n.lastSolveNanos() / 1e6);
                gridCost[2] += n.subSteps();
                made += n.factorizations();
            }
            heard.forEach((k, to) -> {
                String[] v = k.split(" ");
                float[] a = board(v[0]).takeAudio(Integer.parseInt(v[1]));
                var b = java.nio.ByteBuffer.allocate(4 * a.length).order(java.nio.ByteOrder.LITTLE_ENDIAN);
                b.asFloatBuffer().put(a);
                to.writeBytes(b.array());
            });
            gridCost[0] += ms;
            gridCost[1] = Math.max(gridCost[1], ms);
            gridCost[3] += Math.max(0, made - factored);
            factored = made;
            ticks++;
            devices.forEach((n, d) -> {
                if (d instanceof BoardDevice b) {
                    LockstepSimulator.Board e = host.entry(b);
                    if (e != null) {
                        double spent = e.lastNanos() / 1e6;
                        double[] c = cost.computeIfAbsent(n, k -> new double[2]);
                        c[0] += spent;
                        c[1] = Math.max(c[1], spent);
                    }
                }
            });
        }
        grid.beginTick();
    }

    private void add(String name, Device d) {
        grid.addDevice(d);
        devices.put(name, d);
    }

    private Device device(String name) {
        Device d = devices.get(name);
        if (d == null) {
            throw new IllegalArgumentException("no device " + name);
        }
        return d;
    }

    private BoardDevice board(String name) {
        return (BoardDevice) device(name);
    }

    private record End(Device device, int terminal) {}

    private End end(String text) {
        int dot = text.indexOf('.');
        Device d = device(text.substring(0, dot));
        String pin = text.substring(dot + 1);
        if (d instanceof BoardDevice b) {
            List<BoardDesign.Pin> pins = b.board().design().pins();
            for (int i = 0; i < pins.size(); i++) {
                if (pins.get(i).name().equals(pin) || pins.get(i).label().equals(pin.replace('_', ' '))) {
                    return new End(d, i);
                }
            }
            throw new IllegalArgumentException("no pin " + text);
        }
        return new End(d, pin.equals("+") ? 0 : pin.equals("-") ? 1 : Integer.parseInt(pin) - 1);
    }
}
