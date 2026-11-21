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
package io.github.bernasdzn.voltaic.solver.grid.device;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.CompliantCurrentSource;
import io.github.bernasdzn.voltaic.solver.element.Waveform;

/**
 * A creative current source: a {@link CompliantCurrentSource}. Terminal 0 is positive, 1
 * negative; it pushes its current out of + and holds at the compliance voltage when the
 * load would need more.
 */
public class CurrentSourceDevice extends TwoTerminalDevice<CompliantCurrentSource> {
    private Waveform waveform;
    private double compliance;
    private boolean enabled = true;
    private boolean limiting;

    public CurrentSourceDevice(long id, Waveform waveform, double compliance) {
        super(id);
        this.waveform = waveform.copy();
        this.compliance = compliance;
    }

    @Override
    public Domain domain() {
        return Domain.ANY;
    }

    public Waveform waveform() {
        return waveform.copy();
    }

    public void setWaveform(Waveform w) {
        waveform = w.copy();
        if (element != null) {
            element.setWaveform(waveform);
        }
    }

    public double compliance() {
        return compliance;
    }

    public void setCompliance(double v) {
        compliance = v;
        if (element != null) {
            element.setCompliance(v);
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean e) {
        enabled = e;
        if (element != null) {
            element.setEnabled(e);
        }
    }

    /** Whether the output sat at the compliance voltage at the end of the last tick. */
    public boolean isLimiting() {
        return limiting;
    }

    @Override
    protected CompliantCurrentSource createElement(Circuit circuit, int a, int b) {
        CompliantCurrentSource s = circuit.add(new CompliantCurrentSource(a, b, waveform, compliance,
            network().time()));
        s.setEnabled(enabled);
        return s;
    }

    @Override
    protected void afterStep(double dt) {
        super.afterStep(dt);
        limiting = element.isLimiting();
    }

    /** Nothing it does follows audio: a source. */
    @Override
    public boolean hearsSwings() {
        return false;
    }
}
