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
package io.github.bernasdzn.voltaic.solver.reactor;

import java.util.Arrays;

/**
 * The chain reaction in a core of up to 45 fuel assemblies, 7 by 7 without the corners, with five banks of control rods that
 * come in from above.
 *
 * <p>Neutrons are followed as two groups, fast and slow, through a grid of an assembly by an eighth of its length, with water round
 * it ({@link Lattice}). That gives how many come of each and where they are; how fast the power follows is a matter of the few
 * neutrons that come late, seconds after their fission. While those are needed to keep it going, a reactor is slow enough to be
 * steered; with more than that it is not.
 *
 * <p>The reactor is of real size, and all in it is in real watts and kilograms. What takes longer than an hour runs
 * {@link #HASTE} times as fast as in our world, as days do in the game.
 */
public final class Core {
    /** Places across, and in all. */
    public static final int ACROSS = 7, PLACES = 45;
    public static final int BANKS = 5;
    /** Pieces that the length of the fuel is cut into. */
    public static final int CUTS = 8;
    /** Days of the game to a day of ours. */
    public static final double HASTE = 72;
    static final double IODINE_DECAY = 2.875e-5, XENON_DECAY = 2.093e-5;
    /** Joules for a fission, in all. */
    private static final double FISSION = 3.204e-11;
    /** Neutrons a second from the source that is built in, so that there is something to start from. */
    private static final double SOURCE = 2e8;

    private static final int W = ACROSS + 2, H = CUTS + 2, N = W * W * H;
    private static final int[] COLUMN = new int[PLACES], ROW = new int[PLACES], BANK = new int[PLACES];
    /** What place a column of the grid is, -1 for water, -2 for outside. */
    private static final int[] WHAT = new int[W * W];
    private static final double CUT = Fuel.LENGTH / CUTS;
    static final double PIECE = Fuel.SIDE * Fuel.SIDE * CUT; // cm3

    /** Late neutrons: their shares and how fast their makers decay, 1/s. For uranium 235; plutonium gives a third of it. */
    private static final double[] LATE = {0.00021, 0.00142, 0.00127, 0.00257, 0.00075, 0.00027};
    private static final double[] LATE_PACE = {0.0124, 0.0305, 0.111, 0.301, 1.14, 3.01};

    static {
        int n = 0;
        Arrays.fill(WHAT, -1);
        for (int z = 0; z < ACROSS; z++) {
            for (int x = 0; x < ACROSS; x++) {
                int a = x - 3, b = z - 3;
                if (Math.abs(a) == 3 && Math.abs(b) == 3) {
                    continue;
                }
                COLUMN[n] = x;
                ROW[n] = z;
                boolean e = a >= 2, w = a <= -2, s = b >= 2, nn = b <= -2;
                // the corners go to one side each, turning round
                BANK[n] = e && !nn ? 1 : s ? 2 : w ? 3 : nn ? 4 : 0;
                WHAT[(z + 1) * W + x + 1] = n++;
            }
        }
        for (int c : new int[] {0, W - 1, W * (W - 1), W * W - 1}) {
            WHAT[c] = -2;
        }
    }

    private final Fuel[] fuel = new Fuel[PLACES];
    /** Of each bank, how far it is pulled out, 0 to 1. */
    private final double[] out = new double[BANKS];
    // what the water and the heat do to it, by place and cut
    private final double[] water = new double[H], density = new double[H];
    private final double[][] pellets = new double[PLACES][CUTS];

    private final Lattice[] cells = new Lattice[N];
    /** What each was worked out from: heat of the pellets and of the water, density, control rod. */
    private final double[][] seen = new double[N][4];
    private int turn, stir;
    private final double[] fast = new double[N], slow = new double[N];
    private final double[] s1 = new double[N], s2 = new double[N];
    private double k = 0.5;
    private double lifetime = 3e-5, late = 0.0065, doppler;
    /** Watts of fission in all, and the share of each piece in it. */
    private double watts;
    private final double[][] share = new double[PLACES][CUTS];
    private final double[] makers = new double[LATE.length];
    private double doubling = Double.POSITIVE_INFINITY;
    private boolean settled;

    public Core() {
        Arrays.fill(water, 20);
        Arrays.fill(density, 0.998);
        for (double[] p : pellets) {
            Arrays.fill(p, 20);
        }
        for (int n = 0; n < N; n++) {
            cells[n] = new Lattice();
            fast[n] = slow[n] = 1;
        }
    }

    // ---- the places ------------------------------------------------------------------------

    /** Column and row of a place, 0 to 6, from the west and from the north for a reactor that faces north. */
    public static int column(int place) {
        return COLUMN[place];
    }

    public static int row(int place) {
        return ROW[place];
    }

    /** The place at a column and a row, or -1. */
    public static int placeAt(int column, int row) {
        return column < 0 || row < 0 || column >= ACROSS || row >= ACROSS ? -1 : Math.max(-1, WHAT[(row + 1) * W + column + 1]);
    }

    /** Which control rods go into the assembly at this place: 0 in the middle, then those of the east, south, west and north. */
    public static int bank(int place) {
        return BANK[place];
    }

    public Fuel fuel(int place) {
        return fuel[place];
    }

    /** Puts fuel into a place, or null to leave it to the water. */
    public void setFuel(int place, Fuel f) {
        fuel[place] = f;
        settled = false;
    }

    public int loaded() {
        int n = 0;
        for (Fuel f : fuel) {
            n += f == null ? 0 : 1;
        }
        return n;
    }

    /** How far a bank is pulled out, 0 to 1. */
    public double out(int bank) {
        return out[bank];
    }

    public void setOut(int bank, double share) {
        out[bank] = Math.max(0, Math.min(1, share));
    }

    // ---- what the vessel tells it ------------------------------------------------------------

    /** The water at a cut, counted from below: 0 is under the fuel, 1 to 8 beside it, 9 over it. */
    void setWater(int layer, double celsius, double gramsPerCm3) {
        water[layer] = celsius;
        density[layer] = gramsPerCm3;
    }

    void setPellets(int place, int cut, double celsius) {
        pellets[place][cut] = celsius;
    }

    // ---- neutrons ------------------------------------------------------------------------------

    /** Looks at every piece again; at those that nothing much changed in only if {@code all}. Says whether any did. */
    private boolean look(boolean all) {
        boolean any = false;
        for (int c = 0; c < W * W; c++) {
            int p = WHAT[c];
            if (p == -2) {
                continue;
            }
            for (int h = 0; h < H; h++) {
                int n = h * W * W + c;
                Lattice l = cells[n];
                Fuel f = p < 0 || h == 0 || h == H - 1 ? null : fuel[p];
                // from above: the top cut is the first to be reached
                double in = f == null ? 0 : Math.max(0, Math.min(1, (1 - out[BANK[p]]) * CUTS - (CUTS - h))), hot = f == null ? 0 : pellets[p][h - 1];
                double[] s = seen[n];
                if (!all && Math.abs(s[0] - hot) < 1 && Math.abs(s[1] - water[h]) < 0.3 && Math.abs(s[2] - density[h]) < 5e-4 && Math.abs(s[3] - in) < 2e-3) {
                    continue;
                }
                s[0] = hot;
                s[1] = water[h];
                s[2] = density[h];
                s[3] = in;
                any = true;
                l.set(f, f == null ? 0 : f.xenon, hot, water[h], density[h], in);
                double l1 = Math.sqrt(l.d1 / (l.a1 + l.slow)), l2 = Math.sqrt(l.d2 / l.a2);
                // between middles of pieces that are wider than neutrons get: the flux falls off exponentially in each
                s1[n] = l.d1 / l1;
                s2[n] = l.d2 / l2;
            }
        }
        return any;
    }

    /** What passes between two neighbours for each unit of difference, for a piece {@code width} wide. */
    private static double pass(double sa, double da, double sb, double db, double width) {
        double a = sa / Math.tanh(width * sa / (2 * da)), b = sb / Math.tanh(width * sb / (2 * db));
        return a * b / (a + b) / width;
    }

    private final double[][] g1 = new double[3][N], g2 = new double[3][N];
    private final double[] r1 = new double[N], r2 = new double[N];
    private static final int[] STEP = {1, W, W * W};
    private static final double[] WIDTH = {Fuel.SIDE, Fuel.SIDE, CUT};

    private static final boolean[] INSIDE = new boolean[N];

    static {
        for (int n = 0; n < N; n++) {
            INSIDE[n] = WHAT[n % (W * W)] != -2;
        }
    }

    private static boolean inside(int n) {
        return n >= 0 && n < N && INSIDE[n];
    }

    private void join() {
        Arrays.fill(r1, 0);
        Arrays.fill(r2, 0);
        int[] at = new int[3], size = {W, W, H};
        for (int n = 0; n < N; n++) {
            if (!inside(n)) {
                continue;
            }
            Lattice l = cells[n];
            r1[n] += l.a1 + l.slow;
            r2[n] += l.a2;
            at[0] = n % W;
            at[1] = n / W % W;
            at[2] = n / (W * W);
            for (int d = 0; d < 3; d++) {
                int m = n + STEP[d];
                g1[d][n] = g2[d][n] = 0;
                if (at[d] + 1 < size[d] && inside(m)) {
                    Lattice o = cells[m];
                    double c1 = pass(s1[n], l.d1, s1[m], o.d1, WIDTH[d]), c2 = pass(s2[n], l.d2, s2[m], o.d2, WIDTH[d]);
                    g1[d][n] = c1;
                    g2[d][n] = c2;
                    r1[n] += c1;
                    r1[m] += c1;
                    r2[n] += c2;
                    r2[m] += c2;
                } else {
                    lose(n, l, d);
                }
                if (at[d] == 0 || !inside(n - STEP[d])) {
                    lose(n, l, d);
                }
            }
        }
    }

    /** What goes out at an edge doesn't come back. */
    private void lose(int n, Lattice l, int d) {
        double a = s1[n] / Math.tanh(WIDTH[d] * s1[n] / (2 * l.d1)), b = s2[n] / Math.tanh(WIDTH[d] * s2[n] / (2 * l.d2));
        r1[n] += a * 0.47 / (a + 0.47) / WIDTH[d];
        r2[n] += b * 0.47 / (b + 0.47) / WIDTH[d];
    }

    private double around(double[][] g, double[] flux, int n) {
        double sum = 0;
        for (int d = 0; d < 3; d++) {
            sum += g[d][n] * (n + STEP[d] < N ? flux[n + STEP[d]] : 0);
            if (n >= STEP[d]) {
                sum += g[d][n - STEP[d]] * flux[n - STEP[d]];
            }
        }
        return sum;
    }

    /** Lets the neutrons go round {@code times} times. */
    private void iterate(int times) {
        for (int t = 0; t < times; t++) {
            double born = 0, gone = 0, scale = 0;
            for (int q = 0; q < N; q++) {
                int n = (t & 1) == 0 ? q : N - 1 - q;
                if (!inside(n)) {
                    continue;
                }
                Lattice l = cells[n];
                double source = (l.nf1 * fast[n] + l.nf2 * slow[n]) / k;
                fast[n] = (source + around(g1, fast, n)) / r1[n];
                slow[n] = (l.slow * fast[n] + around(g2, slow, n)) / r2[n];
            }
            for (int n = 0; n < N; n++) {
                if (!inside(n)) {
                    continue;
                }
                Lattice l = cells[n];
                born += l.nf1 * fast[n] + l.nf2 * slow[n];
                // what is left of what comes in and goes over: caught, or out at an edge
                gone += r1[n] * fast[n] - around(g1, fast, n) - l.slow * fast[n] + r2[n] * slow[n] - around(g2, slow, n);
                scale = Math.max(scale, fast[n]);
            }
            k = born <= 0 ? 0.01 : Math.max(0.01, born / gone);
            for (int n = 0; n < N; n++) {
                fast[n] /= scale;
                slow[n] /= scale;
            }
        }
    }

    /** Who shares in the power, how long a neutron lives, how much the pellets' heat holds it back. */
    private void weigh() {
        double all = 0, born = 0, alive = 0, held = 0, uranium = 0, split = 0;
        for (int p = 0; p < PLACES; p++) {
            for (int h = 0; h < CUTS; h++) {
                int n = (h + 1) * W * W + (ROW[p] + 1) * W + COLUMN[p] + 1;
                Lattice l = cells[n];
                double f = l.f1 * fast[n] + l.f2 * slow[n];
                share[p][h] = f;
                all += f;
                held += l.breed * fast[n] / (2 * Math.sqrt(pellets[p][h] + 273.15)) * 0.0077 * f;
                if (fuel[p] != null) {
                    double u = fuel[p].u235 * Lattice.U5_F, o = fuel[p].pu239 * Lattice.P9_F + fuel[p].pu241 * Lattice.P1_F;
                    uranium += f * u / (u + o);
                    split += f;
                }
            }
        }
        for (int n = 0; n < N; n++) {
            if (inside(n)) {
                Lattice l = cells[n];
                born += l.nf1 * fast[n] + l.nf2 * slow[n];
                alive += fast[n] / 1.8e7 + slow[n] / (2.48e5 * Math.sqrt((water[n / (W * W)] + 273) / 293));
            }
        }
        if (all <= 0) {
            return;
        }
        for (double[] s : share) {
            for (int h = 0; h < CUTS; h++) {
                s[h] /= all;
            }
        }
        lifetime = Math.max(1e-6, alive / born);
        late = 0.0065 * (0.35 + 0.65 * uranium / split);
        doppler = held / all / born * PLACES * CUTS;
    }

    /** Finds the neutrons' places from scratch, as after new fuel. */
    public void settle() {
        look(true);
        join();
        Arrays.fill(fast, 1);
        Arrays.fill(slow, 1);
        k = 0.8;
        iterate(400);
        weigh();
        settled = true;
    }

    /** As if it had been running at a steady power for days: the rods where they have to be for that, the ashes, the xenon and the afterglow. */
    void settle(double power) {
        double least = 0, most = 1;
        settle();
        for (int round = 0; round < 3; round++) {
            soak(power);
            while (most - least > 1e-5) {
                double mid = (least + most) / 2;
                Arrays.fill(out, mid);
                look(true);
                join();
                iterate(60);
                weigh();
                if (k > 1) {
                    most = mid;
                } else {
                    least = mid;
                }
            }
            // (with the rods elsewhere the xenon is another)
            least = Math.max(0, least - 0.05);
            most = Math.min(1, most + 0.05);
        }
        settle();
        watts = power;
        for (int i = 0; i < LATE.length; i++) {
            makers[i] = LATE[i] / 0.00649 * late / lifetime * power / LATE_PACE[i];
        }
        doubling = Double.POSITIVE_INFINITY;
    }

    /** What comes and goes by itself, brought to where it stays at this power; the fuel itself is left as it is. */
    private void soak(double power) {
        watts = power;
        double[][] was = new double[PLACES][];
        for (int p = 0; p < PLACES; p++) {
            Fuel f = fuel[p];
            was[p] = f == null ? null : new double[] {f.u235, f.u238, f.pu239, f.pu240, f.pu241, f.ash, f.burnup};
        }
        burn(1e12);
        for (int p = 0; p < PLACES; p++) {
            Fuel f = fuel[p];
            if (f != null) {
                f.u235 = was[p][0];
                f.u238 = was[p][1];
                f.pu239 = was[p][2];
                f.pu240 = was[p][3];
                f.pu241 = was[p][4];
                f.ash = was[p][5];
                f.burnup = was[p][6];
            }
        }
    }

    /** Of a piece, its share in the power. */
    double share(int place, int cut) {
        return share[place][cut];
    }

    // ---- power -----------------------------------------------------------------------------------

    /**
     * Another {@code dt} seconds.
     *
     * @param warming degrees that the pellets as a whole get warmer by for each joule
     */
    void step(double dt, double warming) {
        if (loaded() == 0) {
            watts = 0;
            k = 0;
            Arrays.fill(makers, 0);
            doubling = Double.POSITIVE_INFINITY;
            return;
        }
        if (!settled) {
            settle();
        }
        // ashes and xenon change slowly: a look at all of it every 3 s
        if (look(++turn % 64 == 0)) {
            join();
            stir = 40;
        }
        if (stir > 0) {
            stir--;
            iterate(2);
            weigh();
        }
        double rho = 1 - 1 / k, before = watts;
        double source = SOURCE * FISSION / Lattice.U5_NU / lifetime;
        double left = dt, warmer = 0;
        for (int turn = 0; left > 1e-12 && turn < 2000; turn++) {
            double now = rho - doppler * warmer;
            double pace = Math.abs(now - late) / lifetime;
            double h = now > 0.7 * late ? Math.min(left, 0.05 / Math.max(1, pace)) : Math.min(left, 0.025);
            double come = 0, back = 0;
            for (int i = 0; i < LATE.length; i++) {
                double keep = 1 / (1 + LATE_PACE[i] * h);
                come += LATE_PACE[i] * makers[i] * keep;
                back += LATE_PACE[i] * h * keep * LATE[i] / 0.00649 * late / lifetime;
            }
            double next = (watts + h * (source + come)) / Math.max(1e-3, 1 - h * ((now - late) / lifetime + back));
            next = Math.min(next, 1e14);
            for (int i = 0; i < LATE.length; i++) {
                makers[i] = (makers[i] + h * LATE[i] / 0.00649 * late / lifetime * next) / (1 + LATE_PACE[i] * h);
            }
            warmer += Math.max(0, next - before) * h * warming;
            watts = next;
            left -= h;
        }
        double growth = Math.log(watts / Math.max(1e-9, before)) / dt;
        // a needle that doesn't shake
        double was = 1 / doubling;
        double is = growth / Math.log(2);
        doubling = 1 / (was + (is - was) * Math.min(1, dt / 0.5));
        burn(dt * HASTE);
    }

    /** What the neutrons turn into what, over {@code dt} seconds. */
    void burn(double dt) {
        for (int p = 0; p < PLACES; p++) {
            Fuel f = fuel[p];
            if (f == null) {
                continue;
            }
            double mine = 0, made = 0, met = 0, bred = 0, all = 0;
            for (int h = 0; h < CUTS; h++) {
                int n = (h + 1) * W * W + (ROW[p] + 1) * W + COLUMN[p] + 1;
                Lattice l = cells[n];
                double here = l.f1 * fast[n] + l.f2 * slow[n];
                mine += share[p][h];
                all += here;
                // seen by an atom in a pellet, for a unit of flux
                met += l.pace * l.inFuel * slow[n];
                bred += l.breed * fast[n];
                made += l.f1 * fast[n];
            }
            double pellets = CUTS * PIECE * FUEL_SHARE;
            double splits = mine * watts / FISSION / pellets * 1e-24; // of 1e-24 cm3, 1/s
            // flux over all cuts, barns to a hit
            double flux = splits * FUEL_SHARE * CUTS / Math.max(1e-30, all) * met / CUTS;
            double catches = splits * bred / Math.max(1e-30, all) + flux * f.u238 * Lattice.U8_A;
            double bySlow = 1 - made / Math.max(1e-30, all);
            double u = f.u235 * Lattice.U5_F, nine = 1.2 * f.pu239 * Lattice.P9_F, one = f.pu241 * Lattice.P1_F, sum = u + nine + one;
            // those split while still fast go by the same shares
            double boost = 1 / Math.max(0.3, bySlow);
            double x5 = flux * Lattice.U5_A * boost, x9 = 1.2 * flux * Lattice.P9_A * boost, x0 = flux * Lattice.P0_A * 1.8, x1 = flux * Lattice.P1_A * boost;
            double p9 = f.pu239, p0 = f.pu240;
            f.u235 *= Math.exp(-x5 * dt);
            f.u238 = Math.max(0, f.u238 - catches * dt);
            f.pu239 = (p9 + catches * dt) / (1 + x9 * dt);
            f.pu240 = (p0 + x9 * (1 - Lattice.P9_F / Lattice.P9_A) * f.pu239 * dt) / (1 + x0 * dt);
            f.pu241 = (f.pu241 + x0 * f.pu240 * dt) / (1 + x1 * dt);
            f.ash += splits * dt;
            f.burnup += mine * watts * 1e-6 * dt / 86_400 / Fuel.TONNES;
            f.iodine = (f.iodine + 0.0639 * splits * dt) / (1 + IODINE_DECAY * dt);
            f.xenon = (f.xenon + (0.0025 * splits + IODINE_DECAY * f.iodine) * dt) / (1 + (XENON_DECAY + flux * Lattice.XENON * 1.15) * dt);
            Afterglow.decay(f.afterglow, mine * watts, dt / HASTE);
        }
    }

    private static final double FUEL_SHARE = Fuel.FILLED * Math.PI * Fuel.PELLET * Fuel.PELLET / (Fuel.PITCH * Fuel.PITCH);

    // ---- readings --------------------------------------------------------------------------------

    /** How many neutrons come of one: 1 keeps the power as it is. */
    public double multiplication() {
        return k;
    }

    /** By how much it is over (or under) that, in shares of what late neutrons do: at 1 it runs away. */
    public double dollars() {
        return k <= 0 ? -1000 : (1 - 1 / k) / late;
    }

    /** Watts of fission. */
    public double watts() {
        return watts;
    }

    /** Watts that the ashes give. */
    public double afterglow() {
        double sum = 0;
        for (Fuel f : fuel) {
            sum += f == null ? 0 : f.glow();
        }
        return sum;
    }

    /** Heat that comes free now in a piece of an assembly. */
    double heat(int place, int cut) {
        Fuel f = fuel[place];
        if (f == null) {
            return 0;
        }
        return share[place][cut] * watts * (1 - Afterglow.MOST) + f.glow() * LEFT[cut];
    }

    /** Where in an assembly its ash lies: most in the middle, where it was split over the days. */
    private static final double[] LEFT = new double[CUTS];

    static {
        double sum = 0;
        for (int h = 0; h < CUTS; h++) {
            sum += LEFT[h] = Math.cos(Math.PI * ((h + 0.5) / CUTS - 0.5) * 0.88);
        }
        for (int h = 0; h < CUTS; h++) {
            LEFT[h] /= sum;
        }
    }

    /** Of the power, what comes from a place, for one that has them all alike 1. */
    public double relative(int place) {
        double mine = 0;
        for (double s : share[place]) {
            mine += s;
        }
        return mine * Math.max(1, loaded());
    }

    /** Seconds in which the neutrons double; negative while they become fewer. */
    public double doubling() {
        return doubling;
    }

    /** By how much xenon holds it back, as a share. */
    public double xenon() {
        double sum = 0, all = 0;
        for (Fuel f : fuel) {
            if (f != null) {
                sum += f.xenon * Lattice.XENON * 1.15;
                all += f.u235 * Lattice.U5_A + f.u238 * Lattice.U8_A + f.pu239 * Lattice.P9_A * 1.2 + f.pu241 * Lattice.P1_A;
            }
        }
        return all <= 0 ? 0 : sum / all;
    }

    // ---- saved ------------------------------------------------------------------------------------

    /** What else but the fuel has to be kept: power, late neutrons, rods. */
    double[] save() {
        double[] d = new double[1 + LATE.length + BANKS];
        d[0] = watts;
        System.arraycopy(makers, 0, d, 1, LATE.length);
        System.arraycopy(out, 0, d, 1 + LATE.length, BANKS);
        return d;
    }

    void load(double[] d) {
        if (d.length == 1 + LATE.length + BANKS) {
            watts = d[0];
            System.arraycopy(d, 1, makers, 0, LATE.length);
            System.arraycopy(d, 1 + LATE.length, out, 0, BANKS);
        }
    }
}
