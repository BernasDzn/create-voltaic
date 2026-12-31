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
package io.github.bernasdzn.voltaic.solver.tesla;

/**
 * What happens when the gap fires: the tank capacitor empties through the spiral, the ringing goes over into the tall
 * winding beat by beat, and up there it breaks out into the air. All in a few ten-thousandths of a second, at tens of
 * thousands of waves a second, so it is worked out by itself, apart from the network that filled the capacitor.
 *
 * <p>The coils are the usual two-coil circuit, L1 C1 and L2 C2 with their mutual inductance, stepped by leapfrog (which
 * neither gains nor loses energy of its own). The arc in the gap is a constant voltage drop and goes out once the current
 * in it has died down: at a beat, when all that is left is upstairs. A spark in the air is a capacitance that grows with
 * its length, fed through a resistance as large as its reactance, which is what sparks are found to settle at. Where it
 * reaches something it is a short circuit through whatever that is.
 */
public final class Burst {
    /** The arc between the gap's electrodes, volts, and the current below which it doesn't come back after a beat. */
    static final double GAP_VOLTS = 120, GAP_HOLDS = 40;
    /** The capacitor's leads, the spiral and the electrodes, ohms. */
    static final double TANK_OHMS = 0.06;
    /** A spark that has got through: volts along a metre of it, and ohms besides. */
    static final double ARC_GRADIENT = 5e3, ARC_OHMS = 300;
    private static final int STEPS = 24;
    /** The longest it is followed, seconds. */
    static final double LONGEST = 2.5e-3;

    /**
     * The coil: tank farads and henries, the winding's, what is between them, ohms of the winding with its earth, and
     * volts at which the air on top gives way.
     */
    public record Coil(double c1, double l1, double l2, double c2, double m, double r2, double breakout) {
        public double tankHertz() {
            return CoilShape.hertz(l1, c1);
        }

        public double windingHertz() {
            return CoilShape.hertz(l2, c2);
        }

        public double coupling() {
            return m / Math.sqrt(l1 * l2);
        }
    }

    /** What a spark may hit: how far from the top, and ohms from there to earth. */
    public record Target(double metres, double ohms) {}

    /**
     * What came of it.
     *
     * @param left     volts left on the tank capacitor
     * @param peak     the most volts on top
     * @param air      joules that went into sparks in the air
     * @param target   joules that went into what was hit
     * @param hit      whether the spark got there
     * @param tank     joules that the gap and the tank's leads took
     * @param rings    seconds that the top would have had its highest volts for, to do as much to a gas tube
     */
    public record Outcome(double left, double peak, double air, double target, boolean hit, double tank, double rings) {}

    private Burst() {}

    /**
     * @param volts    on the tank capacitor
     * @param dwell    seconds that the electrodes face each other
     * @param target   the likeliest thing to hit, or null
     */
    public static Outcome fire(Coil coil, double volts, double dwell, Channel channel, Target target, Catcher... catchers) {
        double omega = 2 * Math.PI * Math.max(coil.tankHertz(), coil.windingHertz());
        double dt = 2 * Math.PI / omega / STEPS;
        double c1 = coil.c1, l1 = coil.l1, l2 = coil.l2, c2 = coil.c2, m = coil.m;
        double v1 = volts, i1 = 0, v2 = 0, i2 = 0, vs = 0;
        // currents: (L + R dt/2) i' = (L - R dt/2) i + dt (volts)
        double a = l1 + TANK_OHMS * dt / 2, d = l2 + coil.r2 * dt / 2, det = a * d - m * m;
        double a0 = l1 - TANK_OHMS * dt / 2, d0 = l2 - coil.r2 * dt / 2;
        boolean arcs = true, broke = false, hit = false;
        double cs = channel.farads(), rs = 1 / (2 * Math.PI * coil.windingHertz() * cs);
        double along = target == null ? 0 : ARC_GRADIENT * target.metres, through = target == null ? 1 : target.ohms + ARC_OHMS;
        double peak = 0, crest = 0, lastCrest = Double.POSITIVE_INFINITY, air = 0, body = 0, tank = 0, area = 0;
        double full = c1 * volts * volts / 2;
        boolean catches = false;
        for (Catcher k : catchers) {
            k.v = k.i = 0;
            catches |= k.volts < Catcher.FULL_VOLTS;
        }
        double t = 0;
        for (; t < LONGEST; t += dt) {
            // currents at the half step
            double before = i1;
            if (arcs) {
                double e1 = a0 * i1 + m * i2 + dt * (v1 - (i1 == 0 ? Math.signum(v1) : Math.signum(i1)) * GAP_VOLTS);
                double e2 = d0 * i2 + m * i1 - dt * v2;
                i1 = (d * e1 - m * e2) / det;
                i2 = (a * e2 - m * e1) / det;
            } else {
                i2 = (d0 * i2 - dt * v2) / d;
            }
            tank += arcs ? dt * (TANK_OHMS * i1 * i1 + GAP_VOLTS * Math.abs(i1)) : 0;
            double push = 0;
            for (Catcher k : catchers) {
                double drop = k.volts * k.ratio;
                double free = (k.henries - k.ohms * dt / 2) * k.i - dt * k.v, by = k.henries + k.ohms * dt / 2;
                double i = 0;
                if (k.volts < Catcher.FULL_VOLTS) {
                    // the rectifier takes its volts off whichever way the current runs, and stops it if there are no more
                    i = Math.abs(free) <= dt * drop ? 0 : (free - Math.signum(free) * dt * drop) / by;
                    k.caught(Math.abs(i) * dt);
                } else {
                    i = free / by;
                }
                k.i = i;
                push += k.through / k.farads * i;
            }
            // volts at the full step
            if (arcs) {
                v1 -= dt * i1 / c1;
            }
            double v = v2 + dt * (i2 + push) / c2;
            double up = Math.abs(v);
            if (!broke && up > coil.breakout) {
                broke = true;
            }
            if (broke && !hit && target != null && up > channel.gradient(air) * target.metres) {
                hit = true;
            }
            if (hit && up > along) {
                double is = (v - Math.signum(v) * along) / (through + dt / c2);
                v -= dt * is / c2;
                body += dt * is * is * target.ohms;
                air += dt * Math.abs(is) * (along + ARC_OHMS * Math.abs(is));
            } else if (broke && !hit) {
                double is = (v - vs) / (rs + dt / c2 + dt / cs);
                v -= dt * is / c2;
                vs += dt * is / cs;
                air += dt * is * is * rs;
            }
            double net = v - v2;
            v2 = v;
            for (Catcher k : catchers) {
                k.v += dt * k.i / k.farads + k.through / k.farads * net;
                k.top(Math.abs(k.v));
            }
            up = Math.abs(v2);
            peak = Math.max(peak, up);
            area += up * dt;
            if (arcs) {
                crest = Math.max(crest, Math.abs(i1));
                if (before * i1 < 0) {
                    // the current goes through nothing: the arc comes back unless there was little of it, or the wheel has gone on
                    if (crest < GAP_HOLDS || t > dwell && crest <= lastCrest) {
                        arcs = false;
                        i1 = 0;
                    }
                    lastCrest = crest;
                    crest = 0;
                }
            } else {
                double left = c2 * v2 * v2 / 2 + l2 * i2 * i2 / 2;
                if (left < 0.01 * full || !broke && !catches && t > dwell) {
                    // nothing more to see: it dies away in the wire
                    double q = Math.sqrt(l2 / c2) / coil.r2, tau = 2 * q * Math.sqrt(l2 * c2);
                    area += Math.sqrt(2 * left / c2) * 2 / Math.PI * tau;
                    break;
                }
            }
        }
        if (broke) {
            channel.burnt(peak, air, hit ? target.metres : Double.POSITIVE_INFINITY);
        } else {
            channel.quiet();
        }
        return new Outcome(v1, peak, air, body, hit, tank, peak > 0 ? area / peak : 0);
    }
}
