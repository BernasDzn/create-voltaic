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
package io.github.bernasdzn.voltaic.solver.telecontrol;

import io.github.bernasdzn.voltaic.solver.element.VoltageSource;

/** The control room's end of the pair: the volts it rests at, dropped for each space it sends. */
final class LineFeed extends VoltageSource {
    interface Voice {
        double voltsAt(double time);

        /** {@code amps}: what the line takes. */
        void heard(double time, double amps);

        /** Whether each bit counts now, or nothing is expected of the line. */
        boolean busy();

        /** While it isn't: when it will be, seconds. */
        double restsUntil();
    }

    private final Voice voice;

    LineFeed(int minus, int plus, Voice voice) {
        super(minus, plus, 0);
        this.voice = voice;
    }

    @Override
    protected void startIteration(double dt) {
        setVoltage(voice.voltsAt(stepTime()));
    }

    @Override
    protected void stepFinished(double dt) {
        voice.heard(stepTime(), current());
    }

    @Override
    protected double maxStep() {
        return voice.busy() ? LineCode.BIT : Double.POSITIVE_INFINITY;
    }

    @Override
    protected double maxStepUntil(double time) {
        return voice.busy() ? Double.POSITIVE_INFINITY : voice.restsUntil();
    }
}
