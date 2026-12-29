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
package io.github.bernasdzn.voltaic.solver.telephone;

/**
 * The iron of a telephone relay: what its coil's current pulls in, and lets go of again. A copper slug round the
 * core keeps the flux up for a while after the current has gone, which is how an exchange tells time: the pulses of
 * a dial are too short for a slugged relay to fall out in, and the pause after a digit isn't.
 *
 * <pre>
 *   d pull / dt = (|i| / operate - pull) / tau       tau: the slug's, one going in and another coming out
 *   it operates from pull 1 on, and falls out below release / operate
 * </pre>
 */
final class Armature {
    private final double operate;
    private final double release;
    private final double in;
    private final double out;
    private double pull;
    private boolean operated;

    /**
     * @param operate amps that just pull it in
     * @param release amps at which it falls out
     * @param in      time constant of the flux coming up, s
     * @param out     time constant of the flux going down, s
     */
    Armature(double operate, double release, double in, double out) {
        this.operate = operate;
        this.release = release / operate;
        this.in = in;
        this.out = out;
    }

    boolean operated() {
        return operated;
    }

    /** Its iron after {@code dt} at {@code amps}: whether the contacts changed over. */
    boolean step(double amps, double dt) {
        double drive = drive(amps);
        double tau = drive > pull ? in : out;
        pull = drive + (pull - drive) * Math.exp(-dt / tau);
        boolean was = operated;
        operated = operated ? pull > release + 1e-9 : pull >= 1 - 1e-9;
        return operated != was;
    }

    /** Beyond four times what operates it the iron is full: it holds no longer for being pulled harder. */
    private double drive(double amps) {
        return Math.min(4, Math.abs(amps) / operate);
    }

    /** Seconds until the contacts change over if the current stays as it is, or +&infin;. */
    double untilChange(double amps) {
        double drive = drive(amps);
        double at = operated ? release : 1;
        if (operated ? drive >= at : drive <= at) {
            return Double.POSITIVE_INFINITY;
        }
        return Math.max(1e-6, (operated ? out : in) * Math.log((pull - drive) / (at - drive)) + 1e-6);
    }

    boolean isAtRest() {
        return !operated && pull < 1e-4;
    }
}
