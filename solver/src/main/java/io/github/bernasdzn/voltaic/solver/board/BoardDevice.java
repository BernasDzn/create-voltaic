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
package io.github.bernasdzn.voltaic.solver.board;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.PlaybackSource;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.grid.device.TapeHeadDevice;

/**
 * A printed circuit board placed in the world: the grid's view of a {@link Board}.
 *
 * <p>Every pin of the design is a terminal of the device, numbered in the design's
 * pin order, where wires attach. (The device has an even number of terminals: an odd
 * pin count leaves a spare that joins nothing.)
 *
 * <p>The board runs on its own circuit, many sub-steps per tick, while the grid solves
 * its own steps. The two meet once a tick in {@link #exchange()}, where each side hands
 * the other a <em>Thevenin equivalent</em> of itself at every pin with an edge of its
 * own, worked out from its own circuit: the open-circuit voltage it would hold the pin
 * at, from the reference pin (the first GND pin), and the driving-point resistance
 * behind it (capacitors and inductors counted as they behave over a tick, transistors
 * and diodes as linearized where they stand). So
 * <ul>
 *   <li>the grid sees each pin as a source behind a resistance: an output's driver
 *   transistor and its {@link Board#OUTPUT_RESISTANCE}, an input's pull-down, the
 *   board's load and decoupling on a VCC pin;</li>
 *   <li>the board sees the grid at each pin the same way: a supply's internal
 *   resistance and the wire to it, a lamp, a relay coil, another board's output.</li>
 * </ul>
 * For linear sides both equivalents are exact, so a pin settles in one exchange
 * whatever is on it, and analog levels (a divider, a pot, a sagging supply) cross the
 * edge as they would on one circuit. The tick of lag that remains is the price of
 * running boards in parallel with the grid.
 *
 * <p>What varies within a tick crosses too, a tick late: an OUT pin's swing about its
 * mean (a receiver's audio, a clock's edges) is recorded on the board at
 * {@link io.github.bernasdzn.voltaic.solver.element.PlaybackSource#RATE} and played on the
 * grid side, and an IN pin's the other way, so an oscilloscope on an output post shows the
 * wave and an amplifier board hears it. Only that one way, so nothing echoes back and
 * forth a tick apart; VCC pins carry their tick's mean alone.
 *
 * <p>Pins on the same net are joined on the grid side by {@link #TIE_RESISTANCE} of
 * copper, so current can pass through the board from one to the other; the ground
 * net's pins are joined to the reference pin the same way.
 *
 * <p>Hand controls (switches, buttons, potentiometers) are set from the game thread with
 * {@link #setControl} and reach the board at the next {@link #exchange()}.
 *
 * <p>A board with a pin driven past {@link #BURN_FACTOR} times its rated voltage, or
 * made to dissipate more than {@link #MAX_POWER} watts, burns out for good. A pin
 * only burns if what drives it past its rating could push {@link #BURN_AMPS}
 * into it: a valve set's line out kicking up as its B+ comes on, through 100k, is harmless,
 * and so is 24 V on a 12 V board's input that leads through 10k to its chip.
 */
public final class BoardDevice extends Device {
    /** Resistance of a pin with nothing behind it, or of a dead board's, so it never floats. */
    public static final double OPEN_RESISTANCE = 1e9;
    public static final double BURN_FACTOR = 1.5;
    public static final double MAX_POWER = 25;
    /**
     * How long the board takes to warm to its working heat, seconds: power past
     * {@link #MAX_POWER} burns it only when held that long or so (twice as much in 0.7 s),
     * so a surge of amps for the microseconds its empty capacitors take to charge doesn't.
     */
    public static final double THERMAL_SECONDS = 1;
    /** Heat held over ambient, joules: power in, less what it sheds (see {@link #THERMAL_SECONDS}). */
    private double heat;
    /** Current an over-voltage on a signal pin must be able to drive to burn the board. */
    public static final double BURN_AMPS = 0.02;
    /** The copper between two pins on the same net. */
    public static final double TIE_RESISTANCE = 1e-3;
    /** How often the two sides swap equivalents: one game tick. */
    public static final double EXCHANGE_SECONDS = 0.05;
    /** How many times a pin's resistance on the board must rise in a tick for it to have let go of what it held. */
    private static final double LETS_GO = 100;
    /** How long a transistor takes to let go: what a coil's kick comes from. */
    private static final double LETTING_GO_SECONDS = 1e-4;
    /** Change in the board's resistance at a pin worth restamping the grid for. */
    private static final double RESTAMP_FRACTION = 0.01;

    private final Board board;
    /** The bus the board is plugged into, or null. */
    private final BoardBus bus;
    private boolean burnt;
    /** What burnt the board, for reports and logs; empty while it's whole or when it was loaded burnt. */
    private String burnCause = "";
    private final int pins;
    private final int terminals;

    // grid side, rebuilt with the network: the board's equivalent at each pin
    private final Resistor[] gridResistors;
    /** The grid-side copper between each pin and the pin it is tied to, or null. */
    private final Resistor[] tieResistors;
    /** Mean current through each tie over the last grid tick, from the pin to its tie pin. */
    private final double[] tieCurrent;
    /** Design parts whose copper melted open, waiting for the game thread. */
    private final java.util.concurrent.ConcurrentLinkedQueue<Integer> meltedCopper = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private volatile double hottestCopper = Copper.AMBIENT;
    private volatile int hottestPart = -1;
    private final PlaybackSource[] gridSources;
    /** The grid's own driving-point resistance at each pin, from the last exchange (NaN: unknown). */
    private final double[] gridOhms;
    private final double[] boardVolts;
    private final double[] boardOhms;

    // last grid tick, read between ticks
    private final double[] pinReading;
    /** What the board's own resistors put between each pin and the first part they guard (see {@link Board#guardResistance}). */
    private final double[] pinGuard;
    /** The most a pin stood from the reference pin during the last grid tick, as far as can be told (for burning). */
    private final double[] pinPeak;
    /** Each pin's current in the last tick that had no kick, amps, and the coil's kick it is being tried with, volts (0: none). */
    private final double[] pinCurrentBefore, kick;
    /** Each pin's mean current as it flowed in the branch, amps: {@link #pinCurrent} is the same but for a tick in which something switched. */
    private final double[] pinFlowed;
    /** Pins whose kick comes from the board letting go of them, which the grid's reading of the pin then says nothing of. */
    private final boolean[] letGo;
    private final double[] pinMean;
    private final double[] pinCurrent;
    /** Each pin's voltage and the current into the board there at the tick's end (see {@link #exchange}). */
    private final double[] pinEnd, pinEndCurrent;
    private double supplyPower;
    private double dissipation;
    /** Hand controls waiting for the next exchange, by part index of the design. */
    private final java.util.Map<Integer, Double> pendingControls = new java.util.concurrent.ConcurrentHashMap<>();
    /** Redstone at the placed board waiting for the next exchange, or null if unchanged. */
    private volatile Boolean pendingRedstone;
    /** Surroundings waiting for the next exchange, or null if unchanged. */
    private volatile Surroundings pendingSurroundings;
    /** Most sounds that wait for an exchange; more are dropped (the board only hears a few a tick). */
    private static final int MAX_PENDING_SOUNDS = 16;
    /** Sounds heard since the last exchange: {pressure Pa, frequency Hz}. */
    private final java.util.concurrent.ArrayBlockingQueue<double[]> pendingSounds =
        new java.util.concurrent.ArrayBlockingQueue<>(MAX_PENDING_SOUNDS);
    /** Stretches of voices heard since the last exchange, pascals (see {@link Board#hearSound(float[])}). */
    private final java.util.concurrent.ArrayBlockingQueue<float[]> pendingVoices =
        new java.util.concurrent.ArrayBlockingQueue<>(MAX_PENDING_SOUNDS);
    /** What the parts showed over the last tick (see {@link Board#takeIndicators}), read from the game thread. */
    private volatile float[] indicators = new float[0];
    private volatile boolean[] partFailed = new boolean[0];
    private final java.util.Map<Integer, double[]> pendingRestores = new java.util.concurrent.ConcurrentHashMap<>();
    private volatile long exchanges;
    private volatile double[] partMemory = new double[0];
    /** The aerial in the world on each aerial post, as last set from the game; null entries: bare posts. */
    private final java.util.Map<Integer, Object[]> aerialSettings = new java.util.concurrent.ConcurrentHashMap<>();
    private volatile long aerialVersion;
    /** Stations of the radio field on this board's aerial posts, kept by {@link BoardHost}. */
    io.github.bernasdzn.voltaic.solver.rf.RadioField.Station[] stations;
    long stationsVersion = -1;
    /** What each headphone and speaker part played since the game last took it, at {@link Audio#RATE}. */
    private final java.util.Map<Integer, float[]> audio = new java.util.HashMap<>();

    public BoardDevice(long id, BoardDesign design, boolean burnt) {
        this(id, null, new Board(design), burnt);
    }

    /** The board at {@code place} of {@code bus} (see {@link BoardBus#device}). */
    BoardDevice(long id, BoardBus bus, int place) {
        this(id, bus, bus.board(place), false);
    }

    private BoardDevice(long id, BoardBus bus, Board board, boolean burnt) {
        super(id);
        this.board = board;
        this.bus = bus;
        this.burnt = burnt;
        pins = board.pinCount();
        terminals = Math.max(2, pins + (pins & 1));
        gridResistors = new Resistor[pins];
        tieResistors = new Resistor[pins];
        tieCurrent = new double[pins];
        gridSources = new PlaybackSource[pins];
        gridOhms = new double[pins];
        java.util.Arrays.fill(gridOhms, Double.NaN);
        boardVolts = new double[pins];
        boardOhms = new double[pins];
        pinReading = new double[pins];
        pinPeak = new double[pins];
        pinCurrentBefore = new double[pins];
        kick = new double[pins];
        pinFlowed = new double[pins];
        letGo = new boolean[pins];
        pinGuard = new double[pins];
        for (int i = 0; i < pins; i++) {
            pinGuard[i] = board.guardResistance(i);
        }
        pinMean = new double[pins];
        pinCurrent = new double[pins];
        pinEnd = new double[pins];
        pinEndCurrent = new double[pins];
        java.util.Arrays.fill(boardOhms, Board.OPEN);
        // placed, a board's pins meet only what the world wires to them: none is driven at
        // the voltage the drafting table drew it for until the first exchange says what's there
        if (board.runnable()) {
            board.openAllPins();
        }
    }

    public Board board() {
        return board;
    }

    /** The bus the board is plugged into, or null. */
    public BoardBus bus() {
        return bus;
    }

    /** Whether any part of the board had failed at the last exchange. */
    boolean anyPartFailed() {
        for (boolean f : partFailed) {
            if (f) {
                return true;
            }
        }
        return false;
    }

    /** What the board is to the grid at its pins, for the next {@link #exchange}. */
    void takeBoardSide() {
        boardSide = running() ? board.takePinEquivalents(EXCHANGE_SECONDS) : null;
    }

    private double[][] boardSide;

    /** What the board last told the grid of itself, for {@link #takeSide}: volts and ohms of each pin. */
    float[] side() {
        float[] side = new float[2 * pins];
        for (int i = 0; i < pins; i++) {
            side[2 * i] = (float) boardVolts[i];
            side[2 * i + 1] = (float) boardOhms[i];
        }
        return side;
    }

    /**
     * Has the board be to the grid what one like it was at {@link #side}, until it runs. It would be nothing at all until then,
     * and a dynamo's armature drives the current it was saved with even through that: 4 kV came of it.
     */
    void takeSide(float[] side) {
        for (int i = 0; i < pins; i++) {
            boardVolts[i] = side[2 * i];
            boardOhms[i] = side[2 * i + 1];
            if (gridResistors[i] != null) {
                gridSources[i].setVoltage(boardVolts[i]);
                gridResistors[i].setResistance(boardOhms[i]);
            }
        }
        board.hasTold();
    }

    public BoardDesign design() {
        return board.design();
    }

    /** Whether the board has burnt out. A burnt board is an open circuit. */
    public boolean burnt() {
        return burnt;
    }

    /** Whether the board's circuit is live: sound design, not burnt. */
    public boolean running() {
        return !burnt && board.runnable();
    }

    @Override
    public int terminalCount() {
        return terminals;
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        java.util.Arrays.fill(gridResistors, null);
        java.util.Arrays.fill(tieResistors, null);
        java.util.Arrays.fill(gridSources, null);
        int ref = board.referencePin();
        if (!running() || ref < 0) {
            for (int i = 1; i < terminals; i++) {
                circuit.add(new Resistor(t[i], t[0], OPEN_RESISTANCE));
            }
            return;
        }
        for (int i = 0; i < pins; i++) {
            if (i == ref) {
                continue;
            }
            int tie = board.pinTie(i);
            if (tie >= 0) {
                tieResistors[i] = circuit.add(new Resistor(t[i], t[tie], TIE_RESISTANCE));
            } else if (board.pinCoupled(i)) {
                int x = circuit.addNode();
                gridSources[i] = circuit.add(new PlaybackSource(t[ref], x, boardVolts[i]));
                gridResistors[i] = circuit.add(new Resistor(t[i], x, boardOhms[i]));
                gridSources[i].setSeries(gridResistors[i]);
                gridSources[i].setOwnResistance(gridOhms[i]);
            } else {
                circuit.add(new Resistor(t[i], t[ref], OPEN_RESISTANCE));
            }
        }
        for (int i = pins; i < terminals; i++) {
            circuit.add(new Resistor(t[i], t[ref], OPEN_RESISTANCE));
        }
    }

    @Override
    protected void afterStep(double dt) {
        Network n = network();
        int ref = board.referencePin();
        // a board that is behind hears of several of the grid's ticks at once, and what swung is a wave
        // over all of them: its mean is theirs, not the last one's, which may be a scrap of a cycle
        double latest = dt / (heardFor + dt);
        for (int i = 0; i < pins; i++) {
            if (n == null || ref < 0) {
                pinReading[i] = pinMean[i] = pinCurrent[i] = pinFlowed[i] = pinPeak[i] = pinEnd[i] = pinEndCurrent[i] = 0;
                continue;
            }
            if (!board.pinPlugged(i)) { // (else nothing of the grid's is there: see readPlugged)
                pinReading[i] = i == ref ? 0 : n.voltageBetween(this, i, ref);
            }
            double mean = n.voltage(this, i) - n.voltage(this, ref);
            pinMean[i] += (mean - pinMean[i]) * latest;
            // the true peak, not the meter's reading: a meter fits a sine at the network's
            // frequency over the tick, and an edge of a slow square wave (a 2 Hz clock) inside
            // one tick reads far past the wave's own peak. The pin's peak from the reference
            // is at least its own peak less the reference's
            double peak = i == ref ? 0
                : Math.max(Math.abs(mean), n.peakVoltage(this, i) - n.peakVoltage(this, ref));
            pinPeak[i] = exchanged ? peak : Math.max(pinPeak[i], peak); // (a board may sit out a few ticks)
            // the branch's resistance held still all tick, so the mean voltage less the mean of
            // what its source applied (swing and all, not just its held level) gives the mean
            // current exactly (into the board at the pin)
            double flowed = gridResistors[i] == null ? 0 : -gridSources[i].meanCurrent();
            double current = gridResistors[i] == null ? 0
                : (mean - gridSources[i].takeMeanApplied()) / gridResistors[i].resistance();
            pinCurrent[i] += (current - pinCurrent[i]) * latest;
            pinFlowed[i] += (flowed - pinFlowed[i]) * latest;
            pinEnd[i] = i == ref ? 0 : n.instantVoltage(this, i) - n.instantVoltage(this, ref);
            pinEndCurrent[i] = gridResistors[i] == null ? 0
                : (pinEnd[i] - gridSources[i].lastApplied()) / gridResistors[i].resistance();
            tieCurrent[i] = tieResistors[i] == null ? 0 : tieResistors[i].current();
        }
        exchanged = false;
        heardFor += dt;
    }

    /** Reads the pins that are plugged into a bus, at an exchange: as they stand then. */
    void readPlugged() {
        for (int i = 0; i < pins; i++) {
            if (board.pinPlugged(i)) {
                pinReading[i] = board.pinVoltage(i) - board.pinVoltage(board.referencePin());
            }
        }
    }

    /** Whether the board has swapped equivalents since the grid's last tick. */
    private boolean exchanged = true;

    /** How long the grid ran since the last {@link #exchange}, seconds. */
    private double heardFor;
    /** Whether the grid's swing at a pin carried power into the board at the last exchange: it runs on mains. */
    private boolean onMains;
    /** How long the grid had run when they last swapped. */
    private double gridTime;

    /**
     * How much mains the board was given at the last {@link #exchange}, seconds; infinite for a board
     * that doesn't live on it.
     */
    double mains() {
        return onMains ? gridTime : Double.POSITIVE_INFINITY;
    }

    /**
     * Whether it is to wait, with its pins as they are, for the grid to go on. One that keeps step with
     * others waits on a grid that had no time to run at all since they swapped: there is nothing at its pins yet
     * of what the others told it. A calculator read its keys' wires as they stood a tick before, while a key's own
     * delay went on on the board behind, and took in the digit too soon.
     *
     * <p>And one on mains waits when it has had all there was of it, but for a scrap. A scrap is less than a cycle,
     * or a tick if that is shorter. In a millisecond of a wave no mains can be seen: a power supply was given the
     * volts it ended at as if they stood still, and the direct current they drove through its transformer tripped
     * its fuse for good.
     */
    boolean waitsForGrid(boolean keepsStep) {
        Network n = network();
        if (n == null || !running()) {
            return false;
        }
        if (keepsStep && heardFor == 0 && exchanges > 0 && n.satOut()) {
            return true;
        }
        if (!onMains) {
            return false;
        }
        double cycle = n.frequency() > 0 ? 1 / n.frequency() : 0;
        return heardFor == 0 || heardFor < Math.min(cycle, EXCHANGE_SECONDS) * (1 - 1e-6);
    }

    /**
     * Reads what the grid presents at each pin over the tick just solved, before this or any
     * other board on the network swaps its equivalents. Call for every board before any
     * {@link #exchange}: read after a neighbour had swapped, a pin judged a voltage that came
     * through the neighbour's tick-long 3 kohm against the 9 ohm it switched to after, and a
     * data receiver burnt on a tone detector's 8 V that couldn't drive a milliamp into it.
     */
    void readGrid() {
        if (running() && network() != null) {
            network().prepareDrivingPoints(scale());
        }
        look();
        gridRead = true;
    }

    /**
     * The time scale to look at the network with: how long it ran since they last swapped, at most a tick, as the currents
     * that go with what is seen are means over that. A network that got a hundredth of its last tick done, after whole ones
     * that a board behind it hadn't answered yet, was judged by that scrap: the coil of a tape's head seemed twenty times what
     * it is over a tick, and what the tape had said was thrown away as wrong.
     */
    double scale() {
        return heardFor > 0.99 * EXCHANGE_SECONDS ? EXCHANGE_SECONDS : heardFor > 0 ? heardFor : network().timeCovered(EXCHANGE_SECONDS);
    }

    @Override
    protected boolean looksAtNetwork() {
        return running();
    }

    /** Reads the grid as soon as it is solved, on the thread that did; {@link #readGrid} then finds it read, if nothing has changed since. */
    @Override
    protected void lookAtNetwork() {
        // (the few that go by another time scale on a busy server have their look later: each is as dear as all of the others')
        if (scale() == network().timeCovered(EXCHANGE_SECONDS)) {
            network().prepareDrivingPoints(scale());
            look();
        }
    }

    private void look() {
        if (!running()) {
            readGrid = null;
        } else if (network() == null || readGrid == null || readNetwork != network()
            || readVersion != network().drivingPointsVersion()) {
            readGrid = gridDrivingPoints();
            readNetwork = network();
            readVersion = readNetwork == null ? 0 : readNetwork.drivingPointsVersion();
        }
    }

    /** What the grid presented at each pin when it was last read, and which look at which network that was. */
    private double[] readGrid;
    private Network readNetwork;
    private long readVersion;
    private boolean gridRead;

    /**
     * Swaps equivalents between the grid and the board. Call on the game thread once
     * a tick, when neither the grid nor the board is being solved.
     */
    public void exchange() {
        exchanged = true;
        if (board.runnable()) {
            for (var it = pendingControls.entrySet().iterator(); it.hasNext(); ) {
                var e = it.next();
                board.setControl(e.getKey(), e.getValue());
                it.remove();
            }
            for (var it = pendingRestores.entrySet().iterator(); it.hasNext(); ) {
                var e = it.next();
                int i = e.getKey();
                double[] v = e.getValue();
                if (v[0] > 0 && !board.partFailed(i)) {
                    board.failPart(i);
                }
                if (board.partHasState(i)) {
                    board.restorePart(i, false, v[1]);
                }
                it.remove();
            }
            Boolean rs = pendingRedstone;
            if (rs != null) {
                pendingRedstone = null;
                board.setRedstone(rs);
            }
            Surroundings around = pendingSurroundings;
            if (around != null) {
                pendingSurroundings = null;
                board.setSurroundings(around);
            }
            for (double[] sound; (sound = pendingSounds.poll()) != null; ) {
                board.hearSound(sound[0], sound[1]);
            }
            for (float[] voice; (voice = pendingVoices.poll()) != null; ) {
                board.hearSound(voice);
            }
            board.setListening(listening);
            indicators = running() ? board.takeIndicators() : new float[0];
            board.tickRadio();
            collectAudio();
            int n = design().parts().size();
            boolean[] failed = new boolean[n];
            double[] memory = new double[n];
            for (int i = 0; i < n; i++) {
                failed[i] = board.partFailed(i);
                memory[i] = board.partMemory(i);
            }
            partFailed = failed;
            partMemory = memory;
            exchanges++;
        }
        if (!running()) {
            supplyPower = 0;
            dissipation = 0;
            return;
        }
        // both sides' equivalents first, from the tick just solved, before either changes
        if (boardSide == null) {
            takeBoardSide();
        }
        double[][] boardSide = this.boardSide;
        this.boardSide = null;
        if (!gridRead) {
            readGrid();
        }
        gridRead = false;
        double[] gridParallel = readGrid;
        // and what swung within the tick (audio, a clock's edges), to play back a tick late: an
        // OUT pin's from the board into the grid, an IN pin's from the grid into the board.
        // One way only, so nothing echoes back and forth a tick apart; supply pins carry only
        // their tick's mean, so a board's ripple doesn't make the grid step finely
        double[][] boardSwing = new double[pins][], gridSwing = new double[pins][];
        for (int i = 0; i < pins; i++) {
            if (gridResistors[i] != null) {
                BoardDesign.PinKind kind = design().pins().get(i).kind();
                // a logic board trades only each tick's level, not the swing within it: a
                // played edge glides over a sample (125 us), and a chip's flip-flops caught on
                // such a ramp, or on data replayed a tick late into a held latch, came out
                // wrong (a computer's registers took values they were never given). Each pin
                // steps to its new level at the tick, where the board restarts finely
                // (but what a tape's head writes and reads is nothing but swing, and lasts only as long as the tape runs;
                // and so is what a serial port says to a radio and hears from one, hundreds of bits a second)
                // Nor is a swing recorded where nothing takes it: a board's output into a
                // network with nothing that follows audio on it, or the grid's side
                // of a chip board's input. Keeping sound-sized steps (8 kHz) for those held a
                // crystal receiver feeding a Data Receiver to 400 steps a tick for the
                // microvolts its saturated output transistor wobbled by
                // But mains that swings into a board swings out of it to anything there is, not only to
                // what listens: a triac's lamp lives on it, and got a seventh of its volts from the means
                boolean level = board.hasChips() && !tapeRuns(i) && !onAir(i);
                if (kind == BoardDesign.PinKind.OUT && !level && swingHeard(i) < Double.POSITIVE_INFINITY) {
                    boardSwing[i] = board.takePinSwing(i, EXCHANGE_SECONDS, swingHeard(i));
                } else if (kind == BoardDesign.PinKind.OUT && !board.hasChips() && stirred) {
                    // (less than that isn't worth fine steps: a power supply's ripple held it to sound-sized ones)
                    double[] swing = board.takePinSwing(i, EXCHANGE_SECONDS, power(pinMean[i]));
                    boardSwing[i] = swing != null && alternates(swing) ? swing : null;
                } else if (kind == BoardDesign.PinKind.OUT) {
                    board.ignorePinSwing(i);
                } else if (kind == BoardDesign.PinKind.IN && !level && swingSent(i)) {
                    gridSwing[i] = gridSources[i].take(EXCHANGE_SECONDS, leastHeard());
                } else if (kind == BoardDesign.PinKind.IN) {
                    gridSources[i].ignore();
                }
            }
        }
        stirred = onMains = false;
        for (int i = 0; i < pins; i++) {
            stirred |= gridSwing[i] != null;
            onMains |= gridSwing[i] != null && carriesPower(gridSwing[i], pinMean[i]);
        }
        gridTime = heardFor;
        heardFor = 0;

        double highest = design().highestSupply();
        double supply = 0, total = 0;
        boolean over = false;
        for (int i = 0; i < pins; i++) {
            // the power the board itself took over the tick, not the grid side's: the grid
            // holds the board's last equivalent for a whole tick, and a board whose supply
            // came on (printed before it, or its wire just joined) looks like its empty
            // decoupling capacitors there, 0.7 ohm, so the grid side reads amps for the whole
            // tick where the board took them for microseconds. That burnt half-printed computers.
            // Nor one side's volts times the other's amps: a transistor that turns a lamp on has
            // the lamp's current while the grid, a tick behind, still sees it hold the whole supply,
            // 200 W by that sum, and a few flashes of a lighthouse burnt its board
            double p = board.runnable() ? board.meanPinPower(i) : pinMean[i] * pinCurrent[i];
            total += p;
            BoardDesign.Pin pin = design().pins().get(i);
            if (pin.kind() == BoardDesign.PinKind.VCC) {
                supply += p;
            }
            // a pin with a supply of its own is rated for that; any other for the board's highest
            double rated = pin.kind() == BoardDesign.PinKind.VCC ? design().supplyOf(pin) : highest;
            // the aerial and earth posts carry radio, not the grid's volts: the wire on them is
            // the aerial itself, floating as far as the grid can tell
            Network n = network();
            boolean coils = n != null && n.hasCoils();
            // (where a bus's supply is another board's to swap with the grid, it is that one's to try out what a coil does, below:
            // here only what comes of it counts)
            boolean met = bus == null || gridResistors[i] != null || board.pinTie(i) >= 0;
            double peak = met || !coils ? pinPeak[i] : Math.abs(board.pinVoltage(i) - board.pinVoltage(board.referencePin()));
            double excess = peak - rated * BURN_FACTOR;
            if (excess > 0 && !letGo[i] && !Board.isRadioPin(pin.kind())) {
                // a pin burns only if what drives it there is stiff enough to push real current
                // into it (the grid's own resistance there). That holds for VCC too: a board
                // printed before its supply, its VCC wired only to other boards, floats behind
                // 100 Mohm, and what it reads there is no supply at all
                double rg = gridResistors[i] == null ? Double.NaN
                    : Board.without(gridParallel[i], gridResistors[i].resistance());
                // and a signal pin has the board's own resistors to hold that current back: a
                // speed governor's TACHO, rated 24 V on a 12 V board, meets a 30k divider
                double path = (rg > 0 ? rg : 0) + (pin.kind() == BoardDesign.PinKind.VCC ? 0 : pinGuard[i]);
                boolean burns = !(path > 0) || excess / path > BURN_AMPS;
                // (once, but for as long as it takes until the board has had that tick)
                if (burns && met && (kick[i] == 0 || !(board.lastPeriod() > 0)) && coils) {
                    // a transistor that lets go of a relay's coil: for a tick the grid knows the pin
                    // only as open, and the coil's current shoots up to kilovolts there, whatever
                    // the board has to catch it with (and the third of a milliamp a coil had as its
                    // supply came on did too). So the board is given that current for a tick (below)
                    // and burns if the pin is still too high then; or if the grid says so again,
                    // which a coil that has lost its current can't
                    kick[i] = (pinCurrentBefore[i] < 0 ? -1 : 1) * pinPeak[i];
                    burns = false;
                }
                if (burns && !over) {
                    burnCause = String.format(java.util.Locale.ROOT, "%s at %.3g V (rated %.3g V, grid %.3g ohm)",
                        pin.label(), peak, rated, rg);
                }
                over |= burns;
            } else if (kick[i] != 0 && board.lastPeriod() > 0) { // (else it hasn't had its tick yet)
                double stands = Math.abs(board.pinVoltage(i) - board.pinVoltage(board.referencePin()));
                if (stands > rated * BURN_FACTOR && !over) {
                    over = true;
                    burnCause = String.format(java.util.Locale.ROOT, "%s at %.3g V (rated %.3g V, a coil let go with nothing to catch it)",
                        pin.label(), stands, rated);
                }
                kick[i] = 0;
                letGo[i] = false;
                // that was to see whether the board lives through it. What the board is like while a coil's current goes
                // through its surge arrester (18 V behind next to nothing) is not for the network, whose own coil
                // let go in the same tick: it took 20 A from an arrester that gives none
                boardSide[i] = null;
            }
        }
        supplyPower = supply;
        dissipation = total;
        for (int i = 0; i < pins; i++) {
            board.setTieCurrent(i, tieCurrent[i]);
        }
        // the board's own time this tick: the period its mean currents cover
        double period = board.runnable() ? board.lastPeriod() : EXCHANGE_SECONDS;
        heat = heat * Math.exp(-period / THERMAL_SECONDS) + Math.max(0, total) * period;
        if (over || bus == null && heat > MAX_POWER * THERMAL_SECONDS) { // (a bus sees to its boards' heat itself)
            if (!over) {
                StringBuilder sb = new StringBuilder(String.format(java.util.Locale.ROOT, "dissipating %.3g W", total));
                for (int i = 0; i < pins; i++) {
                    double into = board.runnable() ? -board.meanPinCurrent(i) : pinCurrent[i];
                    double p = board.runnable() ? board.meanPinPower(i) : pinMean[i] * pinCurrent[i];
                    if (Math.abs(p) > 0.1) {
                        sb.append(String.format(java.util.Locale.ROOT, "; %s %.3g V %.3g A %.3g W", design().pins().get(i).label(),
                            pinMean[i], into, p));
                    }
                }
                burnCause = sb.toString();
            }
            burn();
            return;
        }
        Network net = network();
        // (or of the board's own supply, while the network is still coming up)
        double span = net == null ? Double.NaN : Math.max(net.mostHeld(), design().highestSupply());
        double refVolts = net == null ? 0 : net.voltage(this, board.referencePin());
        for (int i = 0; i < pins; i++) {
            if (gridResistors[i] == null) {
                continue;
            }
            // the grid without the board's branch: what the board is connected to
            double rb = gridResistors[i].resistance();
            double rg = Board.without(gridParallel[i], rb);
            if (Double.isNaN(rg)) {
                rg = board.pinDriveResistance(i); // can't tell this tick: keep what it was
            }
            // a pin with nothing on it (or only other unpowered boards) is held at nothing: the
            // board's own leakage takes it to ground. Holding it at its last mean let a board
            // printed before its supply feed its own drift back to itself until its VCC read
            // 17 V, a chip failed short, and the supply burnt the board when it came
            // a pin traded as a level (nothing played into the grid, nothing recorded from it)
            // meets the grid as it stands at the tick's end, as the board side does (see
            // Board.takePinEquivalents): rg is the grid's resistance then, and the tick's mean
            // current through it, while the other end changed its equivalent, once told a
            // crystal receiver its output was held at 172 V through 100k
            boolean level = !gridSources[i].isRecording() && !gridSources[i].isPlaying();
            double vg = rg >= Board.OPEN ? 0
                : level ? pinEnd[i] + pinEndCurrent[i] * rg : pinMean[i] + pinCurrent[i] * rg;
            // nothing on the grid holds a pin further from the network's ground than its sources
            // and charged parts stand (twice that where a coil can kick). Past that, vg is a mean
            // current that didn't settle in the tick (a pin swinging through the board's own low
            // output resistance), magnified by a high grid resistance: it once told a tone
            // detector its output was pulled to 2.3 kV through 50k, which threw the next tick's
            // equivalent to -10 V and burnt the logic board on the other end. And without coils
            // the limit is once, not twice: two boards on a wire, each a part of a tick behind,
            // doubled what they told each other every tick up to 240 V on a 5 V supply
            if (Double.isFinite(span)) {
                double most = net.hasCoils() ? 2 * span : span;
                vg = Math.max(-most - refVolts, Math.min(most - refVolts, vg));
            }
            double[] eq = boardSide[i];
            // what a coil behind the pin may have in it: no more than what really flowed. In the tick a switch opens or a transistor
            // turns on, the pin's mean volts over its ohms make tens of amps of nothing, and a station's rod keeper, its
            // catch diodes and all, burnt on the kick of those when its breaker was switched off
            double coilAmps = Math.abs(pinFlowed[i]) < Math.abs(pinCurrent[i]) ? pinFlowed[i] : pinCurrent[i];
            if (kick[i] == 0 && eq != null && net != null && net.hasCoils() && eq[1] > LETS_GO * rb
                && Math.abs(coilAmps) > BURN_AMPS) {
                // the board let go of a pin with current in it: if that is a coil's, it goes on for
                // now whatever the board does, so the board's next tick is spent under it and the
                // board judged by what it has to take it (above). A coil's kick goes with how fast
                // its current falls, and the grid's steps, a tick long when nothing hurries
                // them, make little of it
                double henries = coilBehind(i, rb);
                if (henries > 0) {
                    letGo[i] = true;
                    pinCurrentBefore[i] = coilAmps;
                    kick[i] = coilAmps * henries / LETTING_GO_SECONDS;
                }
            }
            if (kick[i] != 0 && Math.abs(pinCurrentBefore[i]) > BURN_AMPS) {
                board.setPinDrive(i, kick[i], Math.abs(kick[i] / pinCurrentBefore[i]));
            } else {
                board.setPinDrive(i, vg, rg);
                pinCurrentBefore[i] = coilAmps;
            }
            if (gridSwing[i] != null && Double.isFinite(span) && !net.hasCoils()) {
                within(gridSwing[i], vg, -span - refVolts, span - refVolts); // as for the level
            }
            board.playPinSwing(i, gridSwing[i]);
            gridOhms[i] = rg < Board.OPEN ? rg : Double.NaN;
            gridSources[i].setOwnResistance(gridOhms[i]);
            double[] swing = boardSwing[i];
            if (swing != null && board.swingLimit() > 0) {
                within(swing, eq != null ? eq[0] : boardVolts[i], -board.swingLimit(), board.swingLimit());
            }
            gridSources[i].play(swing);

            if (eq != null) {
                boardVolts[i] = eq[0];
                gridSources[i].setVoltage(eq[0]);
                if (Math.abs(eq[1] - rb) > RESTAMP_FRACTION * rb) {
                    boardOhms[i] = eq[1];
                    gridResistors[i].setResistance(eq[1]);
                }
            }
        }
        board.stepBySamples();
    }

    /**
     * What there is to work out of the board once it has come to where the next {@link #exchange} will find
     * it, on the thread that ran it: the dearest part of its equivalents, and the heat in its copper.
     */
    void settle() {
        board.prepareEquivalents(EXCHANGE_SECONDS);
        heatCopper();
    }

    /**
     * Warms the board's copper by what has just run (the current through the board between
     * tied pins, carried on the grid side, included) and hands any piece that melted open to
     * the game thread.
     */
    private void heatCopper() {
        Copper copper = board.copper();
        double now = board.runnable() ? board.circuit().time() : 0;
        double dt = now - copperTime;
        copperTime = now;
        if (copper == null || !(dt > 0)) {
            return;
        }
        for (int part : copper.update(dt)) {
            meltedCopper.add(part);
        }
        Copper.Segment hot = copper.hottest();
        hottestCopper = hot == null ? Copper.AMBIENT : hot.temperature();
        hottestPart = hot == null ? -1 : hot.part;
    }

    /** The board's own time when its copper was last warmed. */
    private double copperTime;

    /**
     * Takes the design parts (of the board as made) whose copper has melted open since the
     * last call: traces, vias, jumpers. The board keeps running without them only once it
     * is rebuilt from a design that leaves them out.
     */
    public int[] takeMeltedCopper() {
        java.util.List<Integer> out = new java.util.ArrayList<>();
        for (Integer p; (p = meltedCopper.poll()) != null; ) {
            out.add(p);
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Temperature of the board's hottest copper at the last exchange, °C. */
    public double hottestCopper() {
        return hottestCopper;
    }

    /** The design part (of the board as made) holding the hottest copper, or -1 (a plane, or none). */
    public int hottestCopperPart() {
        return hottestPart;
    }

    /** Henries in the way of a change in pin {@code pin}'s current on the grid, or 0; {@code own}: the board's ohms there. */
    private double coilBehind(int pin, double own) {
        try {
            int[] a = {pin}, b = {board.referencePin()};
            double tick = Board.without(network().drivingPointResistances(this, a, b, EXCHANGE_SECONDS)[0], own);
            double settled = Board.without(network().drivingPointResistances(this, a, b, 1e6 * EXCHANGE_SECONDS)[0], own);
            double henries = (tick - settled) * EXCHANGE_SECONDS;
            return henries > 1e-3 * tick * EXCHANGE_SECONDS ? henries : 0;
        } catch (IllegalArgumentException e) {
            return 0; // the network was rebuilt without this device
        }
    }

    /** The grid's driving-point resistance at each coupled pin, from the reference pin (NaN where unknown). */
    private double[] gridDrivingPoints() {
        double[] out = new double[pins];
        java.util.Arrays.fill(out, Double.NaN);
        Network n = network();
        int ref = board.referencePin();
        if (n == null || ref < 0) {
            return out;
        }
        int[] a = new int[pins], b = new int[pins];
        for (int i = 0; i < pins; i++) {
            a[i] = i;
            b[i] = gridResistors[i] == null ? i : ref;
        }
        try {
            double[] r = n.preparedDrivingPoints(this, a, b);
            for (int i = 0; i < pins; i++) {
                if (gridResistors[i] != null) {
                    out[i] = r[i];
                }
            }
        } catch (IllegalArgumentException e) {
            // the network was rebuilt without this device
        }
        return out;
    }

    /**
     * Works hand control {@code index} (a part of the design, see {@link Board#setControl});
     * safe from any thread, it takes effect at the next {@link #exchange()}.
     */
    public void setControl(int index, double value) {
        pendingControls.put(index, value);
    }

    private volatile boolean listening = true;

    /**
     * Sets whether anyone is near enough to hear the board's headphones or speakers; safe
     * from any thread, it takes effect at the next {@link #exchange()}.
     */
    public void setListening(boolean listening) {
        this.listening = listening;
    }

    /** Sets the world around the placed board; safe from any thread, it takes effect at the next {@link #exchange()}. */
    public void setSurroundings(Surroundings s) {
        pendingSurroundings = s;
    }

    /**
     * A sound reaches the placed board's microphones; safe from any thread, heard at the next
     * {@link #exchange()}. At most {@value #MAX_PENDING_SOUNDS} wait for it: more are dropped.
     */
    public void hearSound(double pressurePa, double frequencyHz) {
        pendingSounds.offer(new double[] {pressurePa, frequencyHz});
    }

    /**
     * The next tick of a sound that reaches the placed board's microphones as it is made: pressures in
     * pascals at {@link io.github.bernasdzn.voltaic.solver.element.CarbonMicrophone#RATE}. Safe from any
     * thread, and like {@link #hearSound(double, double)} heard at the next exchange.
     */
    public void hearSound(float[] pascals) {
        pendingVoices.offer(pascals);
    }

    /** Whether the board has parts that sense its surroundings (from the design: true even when not running). */
    public boolean hasSensors() {
        return design().hasSensors();
    }

    /** Whether the board has a microphone. */
    public boolean hasMicrophone() {
        return design().hasMicrophone();
    }

    /** Sets whether the placed board gets a redstone signal; safe from any thread, it takes effect at the next {@link #exchange()}. */
    public void setRedstone(boolean powered) {
        pendingRedstone = powered;
    }

    /**
     * What each part showed over the last tick, two numbers a part (see
     * {@link Board#takeIndicators}); empty while the board isn't running. Read-only.
     */
    public float[] indicators() {
        return indicators;
    }

    /**
     * The aerial wired to aerial post {@code pin} in the world (null: nothing on it) and the
     * earth under it: an earth stake's resistance and capacitance, or a poor earth without
     * one. Safe from any thread; takes effect at the next exchange.
     */
    public void setAerial(int pin, io.github.bernasdzn.voltaic.solver.rf.AerialGeometry geometry, double earthOhms,
                          double earthFarads) {
        Object[] old = aerialSettings.get(pin);
        if (old != null && old[0] == geometry && (double) old[1] == earthOhms && (double) old[2] == earthFarads) {
            return;
        }
        aerialSettings.put(pin, new Object[] {geometry, earthOhms, earthFarads});
        aerialVersion++;
    }

    /** The aerial setting of post {@code pin}: {geometry, earth ohms, earth farads}, or null. */
    Object[] aerialSetting(int pin) {
        return aerialSettings.get(pin);
    }

    long aerialVersion() {
        return aerialVersion;
    }

    /** What the board's aerial on post {@code pin} hears, peak volts (0 without one). */
    public double aerialEmf(int pin) {
        var st = stations;
        if (st == null || pin < 0 || pin >= st.length || st[pin] == null) {
            return 0;
        }
        return st[pin].lastEmf();
    }

    /** Its aerial on post {@code pin} in the radio field, or null. */
    public io.github.bernasdzn.voltaic.solver.rf.RadioField.Station station(int pin) {
        var st = stations;
        return st == null || pin < 0 || pin >= st.length ? null : st[pin];
    }

    private void collectAudio() {
        var parts = design().parts();
        synchronized (audio) {
            for (int i = 0; i < parts.size(); i++) {
                Kind k = parts.get(i).kind();
                if (k != Kind.HEADPHONES && k != Kind.SPEAKER) {
                    continue;
                }
                float[] add = board.takeAudio(i);
                if (add == null || add.length == 0) {
                    continue;
                }
                float[] old = audio.get(i);
                if (old == null) {
                    audio.put(i, add);
                } else {
                    // keep at most a second waiting, in case nobody takes it
                    int keep = Math.min(old.length, Audio.RATE - add.length);
                    float[] joined = new float[Math.max(0, keep) + add.length];
                    System.arraycopy(old, old.length - Math.max(0, keep), joined, 0, Math.max(0, keep));
                    System.arraycopy(add, 0, joined, Math.max(0, keep), add.length);
                    audio.put(i, joined);
                }
            }
        }
    }

    /**
     * What headphone or speaker part {@code index} played since the last call, oldest
     * first, -1..1 of its full volume, at {@link Audio#RATE}; empty if nothing. Safe from any thread.
     */
    public float[] takeAudio(int index) {
        synchronized (audio) {
            float[] a = audio.remove(index);
            return a != null ? a : new float[0];
        }
    }

    /** Whether part {@code index} (of the design as made) had failed at the last exchange. */
    public boolean partFailed(int index) {
        boolean[] f = partFailed;
        return index >= 0 && index < f.length && f[index];
    }

    /** What part {@code index} remembered at the last exchange (see {@link Board#partMemory}). */
    public double partMemory(int index) {
        double[] m = partMemory;
        return index >= 0 && index < m.length ? m[index] : 0;
    }

    /**
     * Puts back a part's saved state (see {@link Board#restorePart}): a failed part fails
     * again, a display goes back to its digit. Safe from any thread; it takes effect at the
     * next {@link #exchange()}, before the board runs again.
     */
    public void restorePart(int index, boolean failed, double memory) {
        pendingRestores.put(index, new double[] {failed ? 1 : 0, memory});
    }

    /** How many times {@link #exchange()} has run: state read from the device is fresh once this passes a mark. */
    public long exchangeCount() {
        return exchanges;
    }

    /**
     * Where a wire on terminal {@code old} of a board saved before boards had a terminal
     * per pin now belongs: old terminal 0 was VCC, 1 GND, and 2k and 2k + 1 the signal and
     * return of signal pin k (1..4), the return being the board's ground. Gives the index
     * of the matching pin of {@code design}, or -1 if it has none.
     */
    public static int legacyTerminal(BoardDesign design, int old) {
        java.util.List<BoardDesign.Pin> pins = design.pins();
        for (int i = 0; i < pins.size(); i++) {
            BoardDesign.Pin p = pins.get(i);
            boolean signal = p.kind() == BoardDesign.PinKind.IN || p.kind() == BoardDesign.PinKind.OUT;
            if (old == 0 ? p.kind() == BoardDesign.PinKind.VCC
                : old % 2 == 1 ? p.kind() == BoardDesign.PinKind.GND
                : signal && p.index() == old / 2) {
                return i;
            }
        }
        return -1;
    }

    /** Pin {@code pin}'s exchange this tick, {board's Thevenin volts, its ohms, the grid's ohms}, for reports. */
    public double[] exchangeOf(int pin) {
        return new double[] {boardVolts[pin], boardOhms[pin], gridOhms[pin]};
    }

    /** What burnt the board (a pin's over-voltage or too much power), or empty. */
    public String burnCause() {
        return burnCause;
    }

    void burn(String cause) {
        burnCause = cause;
        burn();
    }

    /** Burns the board out: from now on it is an open circuit. */
    public void burn() {
        burnt = true;
        supplyPower = 0;
        dissipation = 0;
        for (int i = 0; i < pins; i++) {
            boardVolts[i] = 0;
            boardOhms[i] = OPEN_RESISTANCE;
            if (gridResistors[i] != null) {
                gridSources[i].setVoltage(0);
                gridSources[i].play(null);
                gridResistors[i].setResistance(OPEN_RESISTANCE);
            }
        }
    }

    /** What a meter reads at pin {@code pin} from the reference pin over the last grid tick. */
    public double pinVoltage(int pin) {
        return pin >= 0 && pin < pins ? pinReading[pin] : 0;
    }

    /** The highest voltage pin {@code pin} reached from the reference pin over the last grid tick (what burns it). */
    public double pinPeak(int pin) {
        return pin >= 0 && pin < pins ? pinPeak[pin] : 0;
    }

    /** Mean current into the board at pin {@code pin} over the last grid tick (0 for a tied pin). */
    public double pinCurrent(int pin) {
        return pin >= 0 && pin < pins ? pinCurrent[pin] : 0;
    }

    /** Voltage at the first VCC pin on the board's supply over the last grid tick, or 0 without one. */
    public double supplyVoltage() {
        for (int i = 0; i < pins; i++) {
            BoardDesign.Pin p = design().pins().get(i);
            if (p.kind() == BoardDesign.PinKind.VCC && p.volts() == 0) {
                return pinReading[i];
            }
        }
        return 0;
    }

    /** Mean power the board drew through its VCC pins over the last tick. */
    public double supplyPower() {
        return supplyPower;
    }

    /** Mean power the board turned into heat over the last tick: what goes in at all its pins. */
    public double dissipation() {
        return dissipation;
    }

    @Override
    public boolean hearsSwings() {
        if (board == null || board.hasChips()) {
            return false;
        }
        for (BoardDesign.Pin p : design().pins()) {
            if (p.kind() == BoardDesign.PinKind.IN) {
                return true;
            }
        }
        return false;
    }

    /** Whether a swing is more than the ripple on a supply. */
    private static boolean carriesPower(double[] swing, double mean) {
        double peak = 0;
        for (double v : swing) {
            peak = Math.max(peak, Math.abs(v));
        }
        return peak > power(mean);
    }

    /** The peak of what is more than the ripple on a supply: a tenth of the volts it rides on. */
    private static double power(double mean) {
        return Math.max(0.5, 0.1 * Math.abs(mean));
    }

    /**
     * Whether it swings to and fro, not just from one level to another. A power supply's smoothing
     * capacitors that fill up as its load eases off say no wave: played to the grid as one, their
     * current times the board's resistance there made 47 V of 17.
     */
    private static boolean alternates(double[] swing) {
        double peak = 0;
        for (double v : swing) {
            peak = Math.max(peak, Math.abs(v));
        }
        int side = 0, turns = 0;
        for (double v : swing) {
            int now = v > 0.2 * peak ? 1 : v < -0.2 * peak ? -1 : side;
            turns += now * side < 0 ? 1 : 0;
            side = now;
        }
        return turns >= 2;
    }

    /** Cuts {@code swing} about {@code base} off at {@code low} and {@code high}. */
    private static void within(double[] swing, double base, double low, double high) {
        for (int k = 0; k < swing.length; k++) {
            swing[k] = Math.max(low, Math.min(high, base + swing[k])) - base;
        }
    }

    /**
     * The least swing, volts, that means anything to a board of nothing but keys, lamps, displays
     * and the transistors that work them: under it, not even a transistor's junction (26 mV for
     * each time its current grows by e) tells the difference.
     */
    static final double PLAIN_SWING = 0.01;

    /**
     * The least swing on an input that this board does anything with. The microvolts a sign lamp's
     * wire moved by, as the boards beside it drew more or less, are sound to an amplifier; taken
     * for sound, they held a calculator of forty boards to steps of a sample, a third of its speed.
     */
    private double leastHeard() {
        return board.isPlain() ? PLAIN_SWING : PlaybackSource.MIN_SWING;
    }

    /**
     * The least swing out of pin {@code pin} that anything wired to it does something with,
     * infinite if nothing there takes any: followed from the pin along wires, and on through
     * junctions, switches, fuses and breakers, which only join wires. Not the whole network: a
     * receiver's ground is shared with a lamp driver, and that board listening on its own inputs
     * is no reason to record the receiver's output.
     */
    private double swingHeard(int pin) {
        Network n = network();
        // (a scope's probe doesn't count: it watches what the circuit does, and recording for
        // it put the output back on the swing trade, where a crystal receiver probed on CARRIER
        // got one word in four wrong that it got right unprobed)
        if (n == null) {
            return PlaybackSource.MIN_SWING;
        }
        follow(n);
        if (Double.isNaN(heard[pin])) {
            heard[pin] = reaches(n, pin, (d, terminal) -> d.hearsSwings() && !(d instanceof BoardDevice b && b.board.isPlain())
                || d instanceof BoardDevice b && terminal < b.pins && b.onAir(terminal))
                ? PlaybackSource.MIN_SWING
                : reaches(n, pin, (d, terminal) -> d.hearsSwings()) ? PLAIN_SWING : Double.POSITIVE_INFINITY;
        }
        return heard[pin];
    }

    /**
     * Whether anything wired to input {@code pin} could move within a tick: anything but boards
     * that trade levels, other boards' inputs, and what only joins wires (an insulator a machine's
     * wire hangs on moves nothing itself). A lamp board worked by chips has nothing to
     * record, and recording it anyway kept the whole network of a machine in audio-sized steps.
     */
    boolean swingSent(int pin) {
        Network n = network();
        if (n == null) {
            return true;
        }
        follow(n);
        if (Double.isNaN(heard[pin])) {
            heard[pin] = reaches(n, pin, (d, terminal) -> !(d instanceof BoardDevice b) ? !onlyJoins(d)
                : (!b.board.hasChips() || b.hasSerialPort()) && terminal < b.pins && b.design().pins().get(terminal).kind() != BoardDesign.PinKind.IN)
                ? leastHeard() : Double.POSITIVE_INFINITY;
        }
        return heard[pin] < Double.POSITIVE_INFINITY;
    }

    /**
     * Whether the board keeps step with the boards it works and is worked by (see
     * {@link io.github.bernasdzn.voltaic.solver.lockstep.LockstepSimulator.Team}): any but those that trade sound, or radio, with the
     * world or with another board. What those hear and say goes by the game's time, and
     * what they miss of it is gone. But a radio that a computer talks through does keep step, with the computer
     * and with all other such radios (see {@link #worksForComputer}).
     */
    boolean keepsStep() {
        if (!running() || network() == null) {
            return false;
        }
        if (worksForComputer()) {
            return true;
        }
        if (board.streamsPerTick()) {
            return false;
        }
        if (board.hasChips() || board.isPlain()) {
            return true;
        }
        if (board.hasMicrophone()) {
            return false;
        }
        for (int i = 0; i < pins; i++) {
            BoardDesign.PinKind own = design().pins().get(i).kind();
            BoardDesign.PinKind other = own == BoardDesign.PinKind.OUT ? BoardDesign.PinKind.IN : BoardDesign.PinKind.OUT;
            if ((own == BoardDesign.PinKind.OUT || own == BoardDesign.PinKind.IN) && reaches(network(), i,
                (d, terminal) -> d instanceof BoardDevice b && terminal < b.pins && b.design().pins().get(terminal).kind() == other
                    && !b.board.hasChips() && !b.board.isPlain())) {
                return false;
            }
        }
        return true;
    }

    /** Whether pin {@code pin} is on the head of a tape that is running: recording what the pin says, or playing to it. */
    private boolean tapeRuns(int pin) {
        return runningTape(pin) != null;
    }

    /** The heads of the running tapes that record what a pin of the board's says, or play to one. */
    java.util.List<TapeHeadDevice> runningTapes() {
        java.util.List<TapeHeadDevice> out = new java.util.ArrayList<>();
        for (int i = 0; i < pins; i++) {
            BoardDesign.PinKind kind = design().pins().get(i).kind();
            TapeHeadDevice head = kind == BoardDesign.PinKind.IN || kind == BoardDesign.PinKind.OUT ? runningTape(i) : null;
            if (head != null && !out.contains(head)) {
                out.add(head);
            }
        }
        return out;
    }

    private TapeHeadDevice runningTape(int pin) {
        Network n = network();
        if (n == null) {
            return null;
        }
        follow(n);
        if (tapes[pin] == null) {
            java.util.List<TapeHeadDevice> found = new java.util.ArrayList<>();
            reaches(n, pin, (d, terminal) -> {
                if (d instanceof TapeHeadDevice head && terminal == (design().pins().get(pin).kind() == BoardDesign.PinKind.IN
                    ? TapeHeadDevice.PLAY : TapeHeadDevice.RECORD)) {
                    found.add(head);
                }
                return false;
            });
            tapes[pin] = found;
        }
        for (TapeHeadDevice head : tapes[pin]) {
            if (head.isRunning() && head.isRecording() == (design().pins().get(pin).kind() == BoardDesign.PinKind.OUT)) {
                return head;
            }
        }
        return null;
    }

    private boolean hasSerialPort() {
        return design().parts().stream().anyMatch(p -> p.kind() == Kind.SERIAL_PORT);
    }

    /** Whether pin {@code pin} of a board with a serial port is wired to a radio's: an output to an input there, or the other way round. */
    private boolean onAir(int pin) {
        Network n = network();
        BoardDesign.PinKind own = design().pins().get(pin).kind();
        if (n == null || own != BoardDesign.PinKind.IN && own != BoardDesign.PinKind.OUT || !hasSerialPort()) {
            return false;
        }
        follow(n);
        if (radios[pin] == null) {
            BoardDesign.PinKind other = own == BoardDesign.PinKind.OUT ? BoardDesign.PinKind.IN : BoardDesign.PinKind.OUT;
            radios[pin] = reaches(n, pin, (d, terminal) -> d instanceof BoardDevice b && terminal < b.pins
                && b.design().pins().get(terminal).kind() == other && b.board.isRadio() && !b.board.hasChips());
        }
        return radios[pin];
    }

    /**
     * Whether it is a radio a serial port sends or listens by. Computers that talk by radio go by one clock, like boards joined by a
     * wire (see {@link BoardHost}): on a server that can't keep up a message takes longer, and arrives. Each left to cover what it
     * could, the bits came at another pace than they had been sent at, and none of them got across.
     */
    boolean worksForComputer() {
        Network n = network();
        if (n == null || !board.isRadio() || board.hasChips()) {
            return false;
        }
        follow(n);
        if (forComputer == null) {
            forComputer = false;
            for (int i = 0; i < pins && !forComputer; i++) {
                BoardDesign.PinKind k = design().pins().get(i).kind();
                forComputer = (k == BoardDesign.PinKind.IN || k == BoardDesign.PinKind.OUT)
                    && reaches(n, i, (d, terminal) -> d instanceof BoardDevice b && terminal < b.pins && b.onAir(terminal));
            }
        }
        return forComputer;
    }

    /** Whether it {@linkplain #worksForComputer works for a computer}; null until followed. */
    private Boolean forComputer;
    /** By pin: whether it is {@link #onAir}; null until followed. */
    private Boolean[] radios;
    /** By pin: the tapes' heads it is wired to; null until followed. */
    private java.util.List<TapeHeadDevice>[] tapes;

    /** A network's wiring never changes (a change makes a new one), so it is followed once. */
    @SuppressWarnings("unchecked")
    private void follow(Network n) {
        if (n != heardIn) {
            heardIn = n;
            heard = new double[pins];
            java.util.Arrays.fill(heard, Double.NaN);
            tapes = new java.util.List[pins];
            radios = new Boolean[pins];
            forComputer = null;
        }
    }

    private Network heardIn;
    /** Whether anything swung into the board on an input last tick: AC, or sound. */
    private boolean stirred;
    /** By pin: the least of an output's swing that is heard, or of an input's that is sent (infinite: none); NaN until followed. */
    private double[] heard;

    private boolean reaches(Network n, int pin, java.util.function.BiPredicate<Device, Integer> wanted) {
        java.util.Map<Long, Device> byId = new java.util.HashMap<>();
        for (Device d : n.devices()) {
            byId.put(d.id(), d);
        }
        java.util.Set<io.github.bernasdzn.voltaic.solver.grid.Terminal> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<io.github.bernasdzn.voltaic.solver.grid.Terminal> open = new java.util.ArrayDeque<>();
        open.add(terminal(pin));
        seen.add(terminal(pin));
        while (!open.isEmpty()) {
            var at = open.poll();
            for (var c : n.connections()) {
                var other = c.a().equals(at) ? c.b() : c.b().equals(at) ? c.a() : null;
                if (other == null || !seen.add(other)) {
                    continue;
                }
                open.add(other); // more wires may leave from there
                Device d = byId.get(other.device());
                if (d == null || d == this) {
                    continue;
                }
                if (wanted.test(d, other.index())) {
                    return true;
                }
                if (onlyJoins(d)) {
                    for (int k = 0; k < d.terminalCount(); k++) {
                        var t = d.terminal(k);
                        if (seen.add(t)) {
                            open.add(t);
                        }
                    }
                }
            }
        }
        return false;
    }

    /** Whether a device only joins wires. */
    static boolean onlyJoins(Device d) {
        return d instanceof io.github.bernasdzn.voltaic.solver.grid.device.JunctionDevice
            || d instanceof io.github.bernasdzn.voltaic.solver.grid.device.SwitchDevice
            || d instanceof io.github.bernasdzn.voltaic.solver.grid.device.FuseDevice
            || d instanceof io.github.bernasdzn.voltaic.solver.grid.device.BreakerDevice;
    }
}
