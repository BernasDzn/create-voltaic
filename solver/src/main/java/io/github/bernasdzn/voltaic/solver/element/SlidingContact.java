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

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * A contact that slides along a wire between its two ends: a pantograph under an overhead line, a
 * wheel on a rail. Terminal 0 is what slides, terminals 1 and 2 are the ends of the wire it is on.
 *
 * <p>The wire stays the one resistor it is. A current {@code i} taken from it a fraction {@code x}
 * of the way along comes to the same, at its ends and at the contact, as {@code (1-x) i} taken from
 * the near end and {@code x i} from the far one, with the contact at
 * <pre>  V = (1-x) V_a + x V_b - R &Sigma; g(x, x_j) i_j,   g(x, y) = min(x, y) (1 - max(x, y))</pre>
 * summed over every contact on the wire, itself included: the exact solution of the wire cut in
 * pieces at each of them. So a train moves along a span, and on to the next, without the
 * network being laid out anew.
 */
public class SlidingContact extends Element {
    private final double contactResistance;
    private Wire wire;
    private double along;
    /** Its wire's resistance when it was last stamped. */
    private double stampedOhms;
    private double current;

    public SlidingContact(int slider, double contactResistance) {
        super(slider, 0, 0);
        Resistor.checkResistance(contactResistance);
        this.contactResistance = contactResistance;
    }

    /** Of the wire's resistance, what a current through a contact at {@code y} drops at one at {@code x}. */
    static double share(double x, double y) {
        return Math.min(x, y) * (1 - Math.max(x, y));
    }

    /**
     * Puts the contact on {@code wire}, whose ends are at nodes {@code a} and {@code b} of the same circuit, a
     * fraction {@code along} of the way from a to b. Between steps only.
     */
    public void touch(Wire wire, double along) {
        double x = Math.max(0, Math.min(1, along));
        if (wire != this.wire) {
            lift();
            this.wire = wire;
            this.along = x;
            wire.touched(this);
            rewire(node0(), wire.end(0), wire.end(1));
        } else if (x != this.along || wire.resistance() != stampedOhms) {
            this.along = x;
            for (SlidingContact c : wire.contacts()) {
                c.requestStepRestamp(); // it slides: nothing jumps
            }
        }
    }

    /** Takes it off its wire: it touches nothing. */
    public void lift() {
        if (wire != null) {
            wire.left(this);
            wire = null;
            requestRestamp();
        }
    }

    private int slider = -1;

    private int node0() {
        if (slider < 0) {
            slider = node(0);
        }
        return slider;
    }

    /** The wire it is on, or null. */
    public Wire wire() {
        return wire;
    }

    /** How far along its wire it is, 0 to 1. */
    public double along() {
        return along;
    }

    @Override
    protected int voltageSourceCount() {
        return 1;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        int row = s.voltageSourceIndex(vs(0));
        if (wire == null) {
            s.stampMatrix(row, row, 1); // no current
            return;
        }
        double r = stampedOhms = wire.resistance();
        s.stampMatrix(row, node(0), 1);
        s.stampMatrix(row, node(1), along - 1);
        s.stampMatrix(row, node(2), -along);
        for (SlidingContact c : wire.contacts()) {
            double ohms = r * share(along, c.along) + (c == this ? contactResistance : 0);
            s.stampMatrix(row, s.voltageSourceIndex(c.vs(0)), ohms);
        }
        // the current, out of the wire and into what slides
        s.stampMatrix(node(0), row, -1);
        s.stampMatrix(node(1), row, 1 - along);
        s.stampMatrix(node(2), row, along);
    }

    @Override
    protected void setVoltageSourceCurrent(int index, double current) {
        this.current = current;
    }

    /** Current from the wire into what slides, amps. */
    @Override
    public double current() {
        return wire == null ? 0 : current;
    }

    @Override
    public double voltageDiff() {
        return current() * contactResistance;
    }
}
