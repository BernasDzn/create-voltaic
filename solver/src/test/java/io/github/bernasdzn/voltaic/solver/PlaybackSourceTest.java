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
package io.github.bernasdzn.voltaic.solver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import io.github.bernasdzn.voltaic.solver.element.PlaybackSource;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.SignalSource;
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import org.junit.jupiter.api.Test;

/** What swings on one side of a board's edge is played on the other, tick after tick. */
class PlaybackSourceTest {
    /** One sample short, a tick's last edge was lost, and what came after it was taken for a jump. */
    @Test
    void everyTickIsRecordedToItsEnd() {
        Circuit c = new Circuit();
        int sound = c.addNode(), pin = c.addNode(), far = c.addNode();
        c.add(new SignalSource(sound, Circuit.GROUND, Waveform.sineRms(1, 440, 0), 0.1, 0));
        c.add(new Resistor(sound, pin, 1000));
        PlaybackSource listener = c.add(new PlaybackSource(Circuit.GROUND, far, 0));
        listener.setSeries(c.add(new Resistor(far, pin, 1e6)));
        listener.setOwnResistance(1000);
        double tick = 0.05;
        listener.take(tick);
        for (int i = 0; i < 100; i++) {
            c.advance(tick, Long.MAX_VALUE);
            double[] swing = listener.take(tick);
            assertNotNull(swing, "tick " + i);
            assertEquals((int) Math.round(tick * PlaybackSource.RATE) + 1, swing.length, "tick " + i);
        }
    }
}
