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
import io.github.bernasdzn.voltaic.solver.element.SeriesRl;
import io.github.bernasdzn.voltaic.solver.element.Switch;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Signal;

/**
 * An electromagnetic relay or contactor: a coil that pulls in an armature, and a
 * contact that the armature opens or closes. It is two devices so the coil can sit
 * in a small control circuit and the contact in a different one (24 V switching
 * 2400 V is the whole point), exchanging the armature state once a tick like
 * {@link RectifierLink}:
 * <ul>
 *   <li>the {@link #coil() coil} is a resistance in series with an inductance. On
 *   DC its current rises with the L/R time constant, so the relay operates a moment
 *   after the circuit closes; on AC a DC coil's reactance keeps the current far
 *   below the pickup value, so it will not pull in, as with a real DC relay;</li>
 *   <li>the {@link #contact() contact} is an inline switch, normally open or
 *   normally closed. Carrying more than its rating heats it, and enough heat welds
 *   it shut: it then stays closed whatever the coil does, until it is dressed.</li>
 * </ul>
 * The armature picks up when the coil current reaches {@link #PICKUP} of its rated
 * current and drops out below {@link #DROPOUT}, so a relay does not chatter on a
 * sagging supply.
 * <p>
 * Set as a cut-out, for a dynamo that charges a battery, the contact also minds which way the power
 * goes: it closes only once the line side stands above the load side, and a small current the wrong
 * way opens it again, as the differential cut-outs of aircraft and train-lighting dynamos did.
 */
public final class RelayLink {
    /** Fraction of the rated coil current at which the armature pulls in. */
    public static final double PICKUP = 0.7;
    /** Fraction of the rated coil current below which the armature lets go. */
    public static final double DROPOUT = 0.35;
    /** Contact weld energy, in units of rating&sup2; seconds: 2&times; rating welds in about 3 s. */
    public static final double WELD_SECONDS = 10;
    /** Cooling time constant of the contacts below their rating, in seconds. */
    public static final double COOLING_SECONDS = 3;

    /** How far a cut-out's line must stand above its load before it closes, in volts. */
    public static final double CUT_OUT_VOLTS = 0.5;
    /** The current from load to line that opens a cut-out, in amps. */
    public static final double CUT_OUT_AMPS = 0.5;

    private final double coilVoltage;
    private final double coilWatts;
    private final double timeConstant;
    private final double contactRating;
    private final Coil coil;
    private final Contact contact;
    private volatile boolean pickedUp;

    /**
     * @param coilVoltage rated coil voltage (DC)
     * @param coilWatts coil power at the rated voltage, which sets its resistance
     * @param timeConstant L/R of the coil, in seconds
     * @param contactRating continuous current the contact carries, in amps
     * @param normallyClosed whether the contact is closed while the coil is dead
     */
    public RelayLink(long coilId, long contactId, double coilVoltage, double coilWatts, double timeConstant,
                     double contactRating, boolean normallyClosed) {
        if (!(coilVoltage > 0) || !(coilWatts > 0) || !(timeConstant > 0) || !(contactRating > 0)) {
            throw new IllegalArgumentException("bad relay rating");
        }
        this.coilVoltage = coilVoltage;
        this.coilWatts = coilWatts;
        this.timeConstant = timeConstant;
        this.contactRating = contactRating;
        coil = new Coil(coilId);
        contact = new Contact(contactId, normallyClosed);
    }

    public Coil coil() {
        return coil;
    }

    public Contact contact() {
        return contact;
    }

    public double coilVoltage() {
        return coilVoltage;
    }

    public double coilWatts() {
        return coilWatts;
    }

    public double timeConstant() {
        return timeConstant;
    }

    public double contactRating() {
        return contactRating;
    }

    /** Coil resistance, from its rated voltage and power. */
    public double coilResistance() {
        return coilVoltage * coilVoltage / coilWatts;
    }

    /** Coil current at the rated voltage once settled. */
    public double ratedCoilCurrent() {
        return coilWatts / coilVoltage;
    }

    /** Whether the armature is pulled in. */
    public boolean isPickedUp() {
        return pickedUp;
    }

    /** Restores the armature after a reload, so contacts don't bounce on load. */
    public void restorePickedUp(boolean pickedUp) {
        this.pickedUp = pickedUp;
        contact.apply();
    }

    /** The coil: R in series with L. Works in either kind of network. */
    public final class Coil extends Device {
        private SeriesRl winding;
        private Signal coilCurrent;
        private double force; // RMS current: the armature's pull goes with i squared
        private double current;
        private double voltage;

        Coil(long id) {
            super(id);
        }

        public RelayLink link() {
            return RelayLink.this;
        }

        @Override
        public int terminalCount() {
            return 2;
        }

        @Override
        public Domain domain() {
            return Domain.ANY;
        }

        /** A coil of tens of milliseconds follows a tick's mean and nothing within it. */
        @Override
        public boolean hearsSwings() {
            return false;
        }

        @Override
        protected void build(Circuit circuit, int[] t) {
            double r = coilResistance();
            // keep the current through rebuilds: a network rebuild must not drop a held relay
            winding = circuit.add(new SeriesRl(t[0], t[1], r, timeConstant * r, held, true));
            coilCurrent = measure(winding::current);
        }

        private double held; // coil current at the end of the last tick, kept through rebuilds

        @Override
        protected void afterStep(double dt) {
            held = winding.current();
            current = coilCurrent.reading();
            force = coilCurrent.rms();
            voltage = network().voltageBetween(this, 0, 1);
            update();
        }

        private void update() {
            double i = force;
            double rated = ratedCoilCurrent();
            if (!pickedUp && i >= PICKUP * rated && (!contact.cutOut || contact.lead > CUT_OUT_VOLTS)) {
                pickedUp = true;
            } else if (pickedUp && (i < DROPOUT * rated || contact.cutOut && contact.meanCurrent() < -CUT_OUT_AMPS)) {
                pickedUp = false;
            }
        }

        /** Coil current at the last step (RMS on AC), in amps. */
        public double current() {
            return current;
        }

        /** Voltage across the coil at the last step (RMS on AC). */
        public double voltage() {
            return voltage;
        }
    }

    /** The contact: an inline switch driven by the armature. */
    public final class Contact extends TwoTerminalDevice<Switch> {
        private boolean normallyClosed;
        private boolean cutOut;
        private double lead; // line over load, volts
        private boolean welded;
        private double heat;

        Contact(long id, boolean normallyClosed) {
            super(id, true);
            this.normallyClosed = normallyClosed;
        }

        public RelayLink link() {
            return RelayLink.this;
        }

        @Override
        public Domain domain() {
            return Domain.ANY;
        }

        public boolean isNormallyClosed() {
            return normallyClosed;
        }

        /** Rewires the contact between normally open and normally closed. */
        public void setNormallyClosed(boolean normallyClosed) {
            this.normallyClosed = normallyClosed;
            apply();
        }

        public boolean isCutOut() {
            return cutOut;
        }

        /** Makes the contact a reverse-current cut-out (see {@link RelayLink}), or an ordinary one again. */
        public void setCutOut(boolean cutOut) {
            this.cutOut = cutOut;
        }

        /** Whether the contact is welded shut by overcurrent. */
        public boolean isWelded() {
            return welded;
        }

        /** Files the welded contact faces apart. Keeps the heat. */
        public void dress() {
            welded = false;
            apply();
        }

        public double heat() {
            return heat;
        }

        public double heatFraction() {
            return Math.min(1, heat / (WELD_SECONDS * contactRating * contactRating));
        }

        public void restore(boolean welded, double heat) {
            this.welded = welded;
            this.heat = heat;
            apply();
        }

        /** Whether the contact conducts now. */
        public boolean isClosed() {
            return welded || (pickedUp != normallyClosed);
        }

        void apply() {
            if (element != null) {
                element.setClosed(isClosed());
            }
        }

        @Override
        protected Switch createElement(Circuit circuit, int a, int b) {
            return circuit.add(new Switch(a, b, isClosed()));
        }

        @Override
        protected void afterStep(double dt) {
            super.afterStep(dt);
            lead = meter().voltage().mean();
            protect(dt);
        }

        private void protect(double dt) {
            double i = Math.abs(current());
            double limit = WELD_SECONDS * contactRating * contactRating;
            if (i > contactRating) {
                heat += (i * i - contactRating * contactRating) * dt;
            } else {
                heat *= Math.exp(-dt / COOLING_SECONDS);
            }
            if (heat >= limit && !welded && isClosed()) {
                welded = true;
            }
            heat = Math.min(heat, limit);
            apply(); // follow the armature, which the coil may have moved since the last step
        }
    }
}
