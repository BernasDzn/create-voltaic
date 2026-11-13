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
package io.github.bernasdzn.voltaic.solver.element;

/**
 * A square-wave voltage source with finite edges: {@code low} volts, a linear rise
 * over {@code edge} seconds to {@code high}, high for the first half of each period,
 * then a linear fall. The corners of every edge are breakpoints, so
 * {@link io.github.bernasdzn.voltaic.solver.Circuit#advance} never steps over an edge.
 */
public class ClockSource extends VoltageSource {
    private final double low;
    private final double high;
    private final double period;
    private final double edge;
    private final double delay;

    /**
     * @param frequency hertz
     * @param edge      rise and fall time in seconds, shorter than half a period
     * @param delay     time of the first rising edge
     */
    public ClockSource(int negative, int positive, double low, double high, double frequency, double edge,
                       double delay) {
        super(negative, positive, low);
        if (!(frequency > 0) || !(edge > 0) || !(edge < 0.5 / frequency) || delay < 0) {
            throw new IllegalArgumentException("bad clock timing");
        }
        this.low = low;
        this.high = high;
        this.period = 1 / frequency;
        this.edge = edge;
        this.delay = delay;
    }

    /** Source voltage at time {@code t}. */
    public double voltageAt(double t) {
        if (t <= delay) {
            return low;
        }
        double phase = (t - delay) % period;
        double half = period / 2;
        if (phase < edge) {
            return low + (high - low) * phase / edge;
        }
        if (phase <= half) {
            return high;
        }
        if (phase < half + edge) {
            return high - (high - low) * (phase - half) / edge;
        }
        return low;
    }

    @Override
    protected void startIteration(double dt) {
        setVoltage(voltageAt(stepTime()));
    }

    @Override
    protected double nextBreakpoint(double time) {
        if (time < delay) {
            return delay;
        }
        double k = Math.floor((time - delay) / period);
        double half = period / 2;
        for (int extra = 0; extra < 2; extra++) {
            double base = delay + (k + extra) * period;
            for (double corner : new double[] {0, edge, half, half + edge}) {
                if (base + corner > time) {
                    return base + corner;
                }
            }
        }
        return delay + (k + 2) * period;
    }
}
