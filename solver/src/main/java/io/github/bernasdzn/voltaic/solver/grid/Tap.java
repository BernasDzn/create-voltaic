package io.github.bernasdzn.voltaic.solver.grid;

/**
 * A waveform tap for an oscilloscope: the voltage between two terminals, or the
 * current into one, recorded at every sub-step the solver takes (not once per game
 * tick), with the simulated time of each sample. Made with
 * {@link ElectricalGrid#tapVoltage} or {@link ElectricalGrid#tapCurrent}; it follows
 * its terminals through network rebuilds. The solver thread writes, the game thread
 * {@linkplain #drain drains} between solves.
 */
public final class Tap {
    public enum Kind {
        /** V(a) - V(b). */
        VOLTAGE,
        /** Current flowing into terminal a from the wires attached to it. */
        CURRENT
    }

    /** Samples kept between drains; older ones are dropped. */
    public static final int CAPACITY = 8192;

    private final Kind kind;
    private final Terminal a;
    private final Terminal b;
    private final double[] times = new double[CAPACITY];
    private final double[] values = new double[CAPACITY];
    private int start;
    private int count;
    private boolean live;
    // bound by the network on build
    Network network;
    int nodeA = -1;
    int nodeB = -1;
    Connection[] into = new Connection[0];
    Connection[] outOf = new Connection[0];

    Tap(Kind kind, Terminal a, Terminal b) {
        this.kind = kind;
        this.a = a;
        this.b = b;
    }

    public Kind kind() {
        return kind;
    }

    public Terminal a() {
        return a;
    }

    /** The other terminal of a voltage tap, or null for a current tap. */
    public Terminal b() {
        return b;
    }

    /** Whether the tap's terminals were in one solved network at the last solve. */
    public boolean isLive() {
        return live;
    }

    public Network network() {
        return network;
    }

    void setLive(boolean live) {
        this.live = live;
    }

    void record(double time, double value) {
        int i = (start + count) % CAPACITY;
        times[i] = time;
        values[i] = value;
        if (count < CAPACITY) {
            count++;
        } else {
            start = (start + 1) % CAPACITY;
        }
    }

    /** Receives drained samples, oldest first. */
    @FunctionalInterface
    public interface Sink {
        void accept(double time, double value);
    }

    /** Hands every sample recorded since the last drain to {@code sink} and forgets them. */
    public synchronized void drain(Sink sink) {
        for (int k = 0; k < count; k++) {
            int i = (start + k) % CAPACITY;
            sink.accept(times[i], values[i]);
        }
        start = 0;
        count = 0;
    }

    synchronized void sample(double time, Network n) {
        double v;
        if (kind == Kind.VOLTAGE) {
            v = n.nodeVoltage(nodeA) - n.nodeVoltage(nodeB);
        } else {
            v = 0;
            for (Connection c : into) {
                v += c.instantCurrent();
            }
            for (Connection c : outOf) {
                v -= c.instantCurrent();
            }
        }
        record(time, v);
    }
}
