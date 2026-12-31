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
package io.github.bernasdzn.voltaic.solver.board;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.element.Barretter;
import io.github.bernasdzn.voltaic.solver.element.Diode;
import io.github.bernasdzn.voltaic.solver.element.Fuse;
import io.github.bernasdzn.voltaic.solver.element.GlowTube;
import io.github.bernasdzn.voltaic.solver.element.Buzzer;
import io.github.bernasdzn.voltaic.solver.element.CarbonMicrophone;
import io.github.bernasdzn.voltaic.solver.element.CurrentSource;
import io.github.bernasdzn.voltaic.solver.element.Photocell;
import io.github.bernasdzn.voltaic.solver.element.Thermistor;
import io.github.bernasdzn.voltaic.solver.element.Inductor;
import io.github.bernasdzn.voltaic.solver.element.Lamp;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.Switch;
import io.github.bernasdzn.voltaic.solver.element.Thyratron;
import io.github.bernasdzn.voltaic.solver.element.VacuumTube;
import io.github.bernasdzn.voltaic.solver.element.Varistor;

/**
 * A board part with more to it than one element: what it shows on the placed board
 * (an LED's light, a needle, a relay's armature, a digit), and how it wears and fails.
 * The board calls {@link #stepped} after every finished sub-step of its circuit.
 *
 * <p>Wear is a heat balance: a part rated {@code ratedPower} warms towards its
 * dissipation over {@code wearSeconds}; once it holds more than {@code burnRatio} times
 * its rating it fails, open or short as its kind fails in life. A failed part stays
 * failed (see {@link Board#restorePart}) until it is replaced.
 */
abstract class PartModel {
    /** The element whose current the part reports (the plate, the coil, the LED's junction). */
    final Element main;
    double ratedPower;
    double burnRatio = 2;
    double wearSeconds = 1;
    private double wear;
    private boolean failed;
    /** What else it remembers across a reload (a display's digit). */
    double memory;
    // what it shows: two channels, each a time mean or a latest value
    double showA;
    double showB;
    boolean meanA = true;
    boolean meanB = true;
    private double sumA;
    private double sumB;
    private double span;
    /** What it dissipates now, for a part with a rating (worked out once a step: {@link #dissipation} may be long). */
    double watts;

    PartModel(Element main) {
        this.main = main;
    }

    final boolean failed() {
        return failed;
    }

    /** Called after every finished sub-step. */
    final void stepped(double dt) {
        if (!failed) {
            if (ratedPower > 0) {
                double k = dt / wearSeconds;
                watts = dissipation();
                wear = (wear + k * Math.abs(watts) / ratedPower) / (1 + k);
                if (wear > burnRatio) {
                    fail();
                }
            }
            update(dt);
            if (brokeItself()) {
                failed = true;
            }
        }
        sumA += showA * dt;
        sumB += showB * dt;
        span += dt;
    }

    /** The part's own state machine (an armature, a needle), and what it shows now. */
    void update(double dt) {}

    /** Whether it failed by its own physics (a fuse melting, a filament burning through). */
    boolean brokeItself() {
        return false;
    }

    double dissipation() {
        return main.power();
    }

    /** Fails it now, the way its kind fails. */
    final void fail() {
        if (!failed) {
            failed = true;
            wear = 0;
            breakIt();
        }
        showA = 0;
        showB = 0;
    }

    abstract void breakIt();

    /**
     * Which elements carry the current between which leads, {element, from lead, to lead}, for
     * the board's copper to warm by; null to have it work that out from the main element.
     */
    Object[][] flows() {
        return null;
    }

    /** Restores saved state: before the circuit first runs. */
    void restore(boolean failed, double memory) {
        this.memory = memory;
        if (failed) {
            fail();
        }
    }

    /** What it showed since the last call: means, or latest values. */
    final float[] take() {
        float a = (float) (meanA && span > 0 ? sumA / span : showA);
        float b = (float) (meanB && span > 0 ? sumB / span : showB);
        sumA = sumB = span = 0;
        return new float[] {a, b};
    }

    // ---- kinds ---------------------------------------------------------------------

    /** Current an LED is rated for, at which it shows full brightness. */
    static final double LED_RATED = 0.02;

    /** An LED: a junction of its colour's forward drop behind its bulk resistance. Fails open. */
    static final class Led extends PartModel {
        final Resistor bulk;

        Led(Diode junction, Resistor bulk, double forwardDrop) {
            super(junction);
            this.bulk = bulk;
            ratedPower = forwardDrop * LED_RATED;
            burnRatio = 2.5;
            wearSeconds = 0.4;
        }

        @Override
        void update(double dt) {
            showA = Math.max(0, main.current()) / LED_RATED;
        }

        @Override
        double dissipation() {
            return main.power() + bulk.power();
        }

        @Override
        void breakIt() {
            bulk.setResistance(1e9);
        }
    }

    /**
     * A logic chip. It wears from the heat of its transistors (a shorted output, a fight
     * between two outputs), and its gate oxide punches through on too high a supply. It
     * fails as chips do: shorted across the supply.
     */
    static final class Chip extends PartModel {
        /** The insulation between the supply leads of a good chip. */
        static final double HEALTHY = 1e9;
        final LogicIc ic;

        Chip(Resistor across, LogicIc ic) {
            super(across);
            this.ic = ic;
            ratedPower = 0.5;
            burnRatio = 2;
            wearSeconds = 2;
        }

        @Override
        double dissipation() {
            return ic.dissipation();
        }

        @Override
        void update(double dt) {
            showA = watts;
        }

        @Override
        boolean brokeItself() {
            if (Math.abs(main.voltageDiff()) > LogicIc.MAX_SUPPLY) {
                breakIt();
                return true;
            }
            return false;
        }

        @Override
        void breakIt() {
            ((Resistor) main).setResistance(2);
        }
    }

    /**
     * A chip of a player's own: wears from the heat of all that is on it. It fails as others do, from that, from too much supply,
     * or when something on it burns out.
     */
    static final class Custom extends PartModel {
        final CustomChip on;

        Custom(Resistor across, CustomChip on, int leads) {
            super(across);
            this.on = on;
            ratedPower = on == null ? 0 : leads <= 14 ? 0.6 : leads <= 20 ? 0.8 : 1;
            burnRatio = 2;
            wearSeconds = 2;
        }

        @Override
        double dissipation() {
            return on.dissipation() + Math.abs(main.power());
        }

        @Override
        void update(double dt) {
            showA = watts;
            if (on != null) {
                on.stepped(dt);
            }
        }

        @Override
        boolean brokeItself() {
            if (on != null && (Math.abs(main.voltageDiff()) > LogicIc.MAX_SUPPLY || on.hasFailedPart())) {
                breakIt();
                return true;
            }
            return false;
        }

        @Override
        void breakIt() {
            ((Resistor) main).setResistance(Packaged.FAILED_OHMS);
        }
    }

    /** Any other chip: wears from its die's heat, fails short across its supply leads from that or from too much supply. */
    static class Packaged extends PartModel {
        /** Resistance between the supply leads of a failed one. */
        static final double FAILED_OHMS = 20;
        private final Dissipates die;
        private final double maxVolts;
        private Object[][] flows;

        Packaged(Resistor across, Dissipates die, double maxVolts, double watts) {
            super(across);
            this.die = die;
            this.maxVolts = maxVolts;
            ratedPower = watts;
            burnRatio = 2;
            wearSeconds = 2;
        }

        /** Tells the board's copper which elements carry the current between which leads: {element, from, to}. */
        Packaged carrying(Object[][] flows) {
            this.flows = flows;
            return this;
        }

        @Override
        Object[][] flows() {
            return flows;
        }

        @Override
        double dissipation() {
            return die.dissipation();
        }

        @Override
        void update(double dt) {
            showA = watts;
        }

        @Override
        boolean brokeItself() {
            if (Math.abs(main.voltageDiff()) > maxVolts) {
                breakIt();
                return true;
            }
            return false;
        }

        @Override
        void breakIt() {
            ((Resistor) main).setResistance(FAILED_OHMS);
        }
    }

    /** An NTC thermistor: shows its body temperature; the glass cracks open above 300 degrees C. */
    static final class Ntc extends PartModel {
        final Thermistor bead;

        Ntc(Thermistor bead) {
            super(bead);
            this.bead = bead;
            meanA = false;
        }

        @Override
        void update(double dt) {
            showA = bead.bodyCelsius() / 100;
        }

        @Override
        boolean brokeItself() {
            if (bead.bodyCelsius() > Thermistor.LIMIT_KELVIN - 273.15) {
                bead.breakOpen();
                return true;
            }
            return false;
        }

        @Override
        void breakIt() {
            bead.breakOpen();
        }
    }

    /** A CdS photocell, rated 0.1 W: shows the light on it (kilolux); fails open. */
    static final class Ldr extends PartModel {
        final Photocell cell;
        private double lux;

        Ldr(Photocell cell) {
            super(cell);
            this.cell = cell;
            ratedPower = 0.1;
            burnRatio = 2;
            wearSeconds = 2;
            meanA = false;
        }

        void setLux(double lux) {
            this.lux = lux;
            cell.setLux(lux);
        }

        @Override
        void update(double dt) {
            showA = lux / 1000;
        }

        @Override
        void breakIt() {
            cell.breakOpen();
        }
    }

    /**
     * A silicon PIN photodiode: shows its photocurrent in mA; rated 0.15 W for a 7.5 mm&sup2;
     * chip, in proportion to its area; fails short.
     */
    static final class Photo extends PartModel {
        /** Responsivity of silicon in white light: photocurrent per lux per mm&sup2;, A. */
        static final double AMPS_PER_LUX_MM2 = 6.7e-9;
        final CurrentSource photocurrent;
        final Resistor shunt;
        final double area;

        Photo(Diode junction, CurrentSource photocurrent, Resistor shunt, double areaMm2) {
            super(junction);
            this.photocurrent = photocurrent;
            this.shunt = shunt;
            this.area = areaMm2;
            ratedPower = 0.15 * areaMm2 / 7.5;
            burnRatio = 2;
            wearSeconds = 1;
            meanA = false;
        }

        void setLux(double lux) {
            photocurrent.setCurrent(AMPS_PER_LUX_MM2 * Math.max(0, lux) * area);
        }

        @Override
        void update(double dt) {
            showA = photocurrent.current() * 1e3;
        }

        @Override
        double dissipation() {
            return main.power() + shunt.power();
        }

        @Override
        void breakIt() {
            shunt.setResistance(1);
        }
    }

    /**
     * A carbon microphone, rated 0.5 W (carbon packs and burns when overdriven); shows the
     * peak sound pressure it heard, in Pa, held and decaying over 50 ms; fails open.
     */
    static final class Mic extends PartModel {
        final CarbonMicrophone capsule;

        Mic(CarbonMicrophone capsule) {
            super(capsule);
            this.capsule = capsule;
            ratedPower = 0.5;
            burnRatio = 2;
            wearSeconds = 1;
            meanA = false;
        }

        @Override
        void update(double dt) {
            showA = Math.max(Math.abs(capsule.pressure()), showA * Math.exp(-dt / 0.05));
        }

        @Override
        void breakIt() {
            capsule.breakOpen();
        }
    }

    /** The winding of a search coil, rated 1 W: its wire fuses open past that. */
    static final class SearchWinding extends PartModel {
        final Resistor wire;

        SearchWinding(Resistor wire) {
            super(wire);
            this.wire = wire;
            ratedPower = 1;
            burnRatio = 2;
            wearSeconds = 2;
        }

        @Override
        void breakIt() {
            wire.setResistance(1e9);
        }
    }

    /**
     * A dual op-amp chip. It wears from the heat of its transistors (rated 0.5 W), and its
     * junctions break down on a supply over {@link LinearIc#MAX_SUPPLY}; it fails short
     * across its supply leads. Shows each amplifier's output voltage (latest value).
     */
    static final class Opamp extends PartModel {
        /** The insulation between the supply leads of a good chip. */
        static final double HEALTHY = 1e9;
        /** Resistance between the supply leads of a failed one. */
        static final double FAILED_OHMS = 50;
        final LinearIc ic;
        private final Circuit circuit;
        private final int out1;
        private final int out2;

        Opamp(Resistor across, LinearIc ic, Circuit circuit, int out1, int out2) {
            super(across);
            this.ic = ic;
            this.circuit = circuit;
            this.out1 = out1;
            this.out2 = out2;
            ratedPower = 0.5;
            burnRatio = 2;
            wearSeconds = 1;
            meanA = false;
            meanB = false;
        }

        @Override
        double dissipation() {
            return ic.dissipation();
        }

        @Override
        void update(double dt) {
            showA = circuit.nodeVoltage(out1);
            showB = circuit.nodeVoltage(out2);
        }

        @Override
        boolean brokeItself() {
            if (Math.abs(main.voltageDiff()) > LinearIc.MAX_SUPPLY) {
                breakIt();
                return true;
            }
            return false;
        }

        @Override
        void breakIt() {
            ((Resistor) main).setResistance(FAILED_OHMS);
        }
    }

    /** Forward drop at 20 mA of LED colour {@code colour} (1 red, 2 yellow, 3 green, 4 blue, 5 white). */
    static double ledDrop(int colour) {
        return switch (colour) {
            case 2 -> 2.0;
            case 3 -> 2.2;
            case 4 -> 3.0;
            case 5 -> 3.1;
            default -> 1.9;
        };
    }

    static final class Glow extends PartModel {
        final GlowTube tube;
        final double fullCurrent;

        /** A neon lamp or regulator: glows on its cathode, either electrode for a neon on AC. */
        Glow(GlowTube tube, double fullCurrent, double ratedPower, double burnRatio) {
            super(tube);
            this.tube = tube;
            this.fullCurrent = fullCurrent;
            this.ratedPower = ratedPower;
            this.burnRatio = burnRatio;
            wearSeconds = 3;
        }

        @Override
        void update(double dt) {
            double i = tube.lit() ? tube.current() : 0;
            showA = Math.min(1.5, Math.max(0, i) / fullCurrent);  // glow on the second electrode
            showB = Math.min(1.5, Math.max(0, -i) / fullCurrent); // on the first
        }

        @Override
        void breakIt() {
            tube.breakDown();
        }
    }

    static final class Bulb extends PartModel {
        /** Filament temperature at which tungsten bulbs burn through within moments. */
        static final double BURN_K = 3400;
        final Lamp lamp;

        Bulb(Lamp lamp) {
            super(lamp);
            this.lamp = lamp;
        }

        @Override
        void update(double dt) {
            showA = Math.min(2, lamp.brightness());
        }

        @Override
        boolean brokeItself() {
            if (lamp.temperature() > BURN_K) {
                lamp.breakFilament();
                showA = 0;
                return true;
            }
            return false;
        }

        @Override
        void breakIt() {
            lamp.breakFilament();
        }
    }

    static final class Iron extends PartModel {
        final Barretter wire;

        Iron(Barretter wire) {
            super(wire);
            this.wire = wire;
        }

        @Override
        void update(double dt) {
            showA = wire.glow();
        }

        @Override
        boolean brokeItself() {
            return wire.isOpen();
        }

        @Override
        void breakIt() {
            wire.melt();
        }
    }

    static final class FuseLink extends PartModel {
        final Fuse fuse;

        FuseLink(Fuse fuse) {
            super(fuse);
            this.fuse = fuse;
            meanA = false;
        }

        @Override
        void update(double dt) {
            showA = 0;
        }

        @Override
        boolean brokeItself() {
            if (fuse.isBlown()) {
                showA = 1;
                return true;
            }
            return false;
        }

        @Override
        void breakIt() {
            fuse.restore(0, true);
        }

        @Override
        void restore(boolean failed, double memory) {
            super.restore(failed, memory);
            showA = failed() ? 1 : 0;
        }
    }

    static final class Mov extends PartModel {
        final Varistor varistor;

        Mov(Varistor varistor) {
            super(varistor);
            this.varistor = varistor;
            ratedPower = 0.25;
            burnRatio = 4;
            wearSeconds = 3;
        }

        @Override
        void breakIt() {
            varistor.shortOut();
        }
    }

    /** A tube: heater glow on A, and on B the discharge glow (a thyratron) or the plate's red heat when overloaded. */
    static final class Tube extends PartModel {
        final VacuumTube tube;

        Tube(VacuumTube tube, double plateRating) {
            super(tube);
            this.tube = tube;
            ratedPower = plateRating;
            burnRatio = 1.6;
            wearSeconds = 6;
        }

        @Override
        double dissipation() {
            return tube.electrodePower();
        }

        @Override
        void update(double dt) {
            showA = tube.heaterGlow();
            if (tube instanceof Thyratron t) {
                showB = t.fired() ? 1 : 0;
            } else {
                showB = Math.max(0, Math.min(1, tube.electrodePower() / ratedPower - 1));
            }
        }

        @Override
        boolean brokeItself() {
            return tube.isDead();
        }

        @Override
        void breakIt() {
            tube.kill();
        }
    }

    /** A relay's coil: a winding (resistance and inductance through an internal node). */
    static final class Coil {
        final Resistor winding;
        final Inductor inductance;
        final double pickup;
        final double dropout;

        /**
         * @param damped on a board with a carrier: a coil whose transistor is off hangs on next to nothing there, and
         *               the trapezoidal rule rings on it without end, which keeps the whole board at tiny steps
         */
        Coil(Circuit c, int a, int b, double volts, double watts, double timeConstant, boolean damped) {
            double r = volts * volts / watts;
            int mid = c.addNode();
            winding = c.add(new Resistor(a, mid, r));
            inductance = c.add(new Inductor(mid, b, r * timeConstant, 0, damped ? Boolean.FALSE : null));
            pickup = 0.7 * volts / r;
            dropout = 0.25 * volts / r;
        }

        double current() {
            return Math.abs(inductance.current());
        }

        double power() {
            return winding.power();
        }

        void open() {
            winding.setResistance(1e9);
        }
    }

    /** An armature that pulls in after a moment above pickup current and falls out below dropout. */
    static final class Armature {
        static final double OPERATE = 0.006;
        static final double RELEASE = 0.003;
        boolean in;
        private double timer;

        /** Steps it; true when it moved. */
        boolean step(double current, double pickup, double dropout, double dt) {
            boolean want = in ? current > dropout : current >= pickup;
            if (want == in) {
                timer = 0;
                return false;
            }
            timer += dt;
            if (timer >= (in ? RELEASE : OPERATE)) {
                in = want;
                timer = 0;
                return true;
            }
            return false;
        }
    }

    /** A relay of one or two poles. Its armature shows on A. The coil burns open when overdriven. */
    static final class Relay extends PartModel {
        final Coil coil;
        final Switch[] normallyOpen;
        final Switch[] normallyClosed;
        final Armature armature = new Armature();

        Relay(Coil coil, Switch[] no, Switch[] nc, double coilWatts) {
            super(coil.inductance);
            this.coil = coil;
            this.normallyOpen = no;
            this.normallyClosed = nc;
            ratedPower = coilWatts;
            burnRatio = 3;
            wearSeconds = 20;
            meanA = false;
        }

        @Override
        double dissipation() {
            return coil.power();
        }

        @Override
        void update(double dt) {
            if (armature.step(coil.current(), coil.pickup, coil.dropout, dt)) {
                for (Switch s : normallyOpen) {
                    s.setClosed(armature.in);
                }
                for (Switch s : normallyClosed) {
                    s.setClosed(!armature.in);
                }
            }
            showA = armature.in ? 1 : 0;
        }

        @Override
        void breakIt() {
            coil.open();
        }
    }

    /**
     * A stepping digit indicator: the wheel moves one digit on each time the step armature
     * falls back (its spring drives the ratchet), and the reset armature, pulled in, sends
     * it home to 0. The digit shows on A, the step armature on B.
     */
    static final class Stepper extends PartModel {
        final Coil step;
        final Coil reset;
        final Armature stepArm = new Armature();
        final Armature resetArm = new Armature();

        Stepper(Coil step, Coil reset) {
            super(step.inductance);
            this.step = step;
            this.reset = reset;
            meanA = false;
            meanB = false;
        }

        @Override
        void update(double dt) {
            if (stepArm.step(step.current(), step.pickup, step.dropout, dt) && !stepArm.in && !resetArm.in) {
                memory = (memory + 1) % 10;
            }
            resetArm.step(reset.current(), reset.pickup, reset.dropout, dt);
            if (resetArm.in) {
                memory = 0;
            }
            showA = memory;
            showB = stepArm.in ? 1 : 0;
        }

        @Override
        void restore(boolean failed, double memory) {
            super.restore(failed, Math.floorMod((int) Math.round(memory), 10));
            showA = this.memory;
        }

        @Override
        void breakIt() {
            step.open();
            reset.open();
        }
    }

    /** A buzzer: how loud on A, its note (kHz) on B. The coil burns open when overdriven. */
    static final class Sounder extends PartModel {
        final Buzzer buzzer;
        final Resistor winding;

        Sounder(Buzzer buzzer, Resistor winding, double coilWatts) {
            super(buzzer);
            this.buzzer = buzzer;
            this.winding = winding;
            ratedPower = coilWatts;
            burnRatio = 3;
            wearSeconds = 10;
        }

        @Override
        double dissipation() {
            return winding.power();
        }

        @Override
        void update(double dt) {
            showA = buzzer.loudness();
            showB = buzzer.pitch() / 1000;
        }

        @Override
        void breakIt() {
            winding.setResistance(1e9);
        }
    }

    /**
     * A moving-coil meter: the needle is a damped mass on a spring, driven by the coil's
     * current; it reads the mean of what flows (so AC reads near zero), pegs against its
     * stops, and the coil burns open when held far over full scale. The needle shows on A.
     */
    static final class Meter extends PartModel {
        static final double OMEGA = 2 * Math.PI * 1.2;
        static final double DAMPING = 0.7;
        final double fullScale;
        double position;
        double velocity;

        Meter(Resistor coil, double fullScaleCurrent) {
            super(coil);
            this.fullScale = fullScaleCurrent;
            ratedPower = fullScaleCurrent * fullScaleCurrent * coil.resistance();
            burnRatio = 6;
            wearSeconds = 3;
            meanA = false;
        }

        @Override
        void update(double dt) {
            double target = main.current() / fullScale;
            // semi-implicit Euler on x'' = w^2 (target - x) - 2 z w x'
            velocity = (velocity + dt * OMEGA * OMEGA * (target - position)) / (1 + dt * 2 * DAMPING * OMEGA);
            position += dt * velocity;
            if (position > 1.08 || position < -0.05) { // the stops
                position = Math.max(-0.05, Math.min(1.08, position));
                velocity = 0;
            }
            showA = position;
        }

        @Override
        void breakIt() {
            ((Resistor) main).setResistance(1e9);
            position = 0;
            velocity = 0;
        }
    }

    /**
     * Headphones or a loudspeaker: a coil moving a diaphragm with the current through it.
     * What it plays is that current's waveform, resampled at {@link Audio#RATE}; it shows
     * its loudness on A (1 at its rated power) and the pitch of what it plays on B (kHz,
     * from zero crossings). Too much power burns the coil open.
     */
    /**
     * Holds a board to one radio-record sample a step (62.5 us) while its phones or speaker
     * play, and for a while after. The sound is a few microamps through the winding, far
     * finer than the volts tolerance the step control works to: on the long steps a quiet
     * board takes, an oscillating regenerative set's plate current wandered by tens of
     * microamps between steps and the phones clicked. So the transducer watches its own
     * current, and the moment it moves by an audible amount on a long step (or plays at
     * all) the steps come down to the sound's own scale. A silent board keeps its long
     * steps. (A fixed cap of 125 us to 1 ms was worse: a silent crystal set grew a sawtooth.)
     *
     * <p>A loudspeaker on a board without radio needs only the sound itself: there each step ends just where
     * {@link Audio} takes a sample, one step to a sample.
     */
    static final class AudioClock extends io.github.bernasdzn.voltaic.solver.Element {
        static final double STEP = 1.0 / io.github.bernasdzn.voltaic.solver.rf.AerialRecorder.RATE;
        /** How often the circuit asks again whether the steps must be short, s. */
        static final double LOOK = 5e-3;
        /** How long after the last sound the steps stay short, s. */
        static final double HOLD = 0.1;
        double quietFor = HOLD;
        /**
         * Whether anyone is near enough to hear it (set by the board's host each tick). Nobody
         * listening, the sound needs no fine steps: the circuit keeps the steps its own
         * physics asks for (a beat it hears, a step error), and what it plays is still made,
         * just coarser. One transmitter and five receivers all held to sound-sized steps ran
         * the server at 60 % speed.
         */
        volatile boolean listening = true;
        /** Whether each step ends where {@link Audio} takes a sample, rather than two to a sample. */
        final boolean onSamples;

        AudioClock(boolean onSamples) {
            this.onSamples = onSamples;
        }

        @Override
        protected double maxStep() {
            return listening && quietFor < HOLD ? onSamples ? Audio.PERIOD : STEP : Double.POSITIVE_INFINITY;
        }

        @Override
        protected double maxStepUntil(double time) {
            if (!listening) {
                return Double.POSITIVE_INFINITY;
            }
            if (quietFor < HOLD) {
                return onSamples ? Audio.sampleAfter(time) : Double.POSITIVE_INFINITY;
            }
            return time + LOOK;
        }

        @Override
        public double current() {
            return 0;
        }
    }

    static final class Transducer extends PartModel {
        final Resistor winding;
        final Audio audio;
        /** Keeps the steps short while it plays (set by the board). */
        AudioClock clock;
        private final double loudCurrent;
        private final double soundingCurrent;
        private double lastI = Double.NaN;
        private final double ratedCurrent;
        private double mean;
        private double square;
        private double span;
        private int crossings;
        private double lastAc;
        /** Seconds left of riding the circuit's settling onto fine steps. */
        private double settling;
        /** How long the circuit takes to settle from long steps onto fine ones, s. */
        static final double SETTLE_SECONDS = 2e-3;

        /**
         * {@code loudWatts}: the power at which it plays at full volume. Ears hear a
         * microwatt in headphones, so this sits far below the rating.
         */
        /** Time constant of the diaphragm's low-frequency roll-off, s. */
        static final double DIAPHRAGM_SECONDS = 1e-3;

        Transducer(Resistor winding, double ratedWatts, double loudWatts) {
            this(winding, ratedWatts, loudWatts, loudWatts);
        }

        /**
         * {@code finestWatts}: the power from which it counts as sounding and holds the board
         * to fine steps (a quieter whisper still plays, on the steps the circuit takes anyway).
         */
        Transducer(Resistor winding, double ratedWatts, double loudWatts, double finestWatts) {
            super(winding);
            this.winding = winding;
            ratedPower = ratedWatts;
            burnRatio = 4;
            wearSeconds = 2;
            ratedCurrent = Math.sqrt(ratedWatts / winding.resistance());
            loudCurrent = Math.sqrt(loudWatts / winding.resistance());
            soundingCurrent = Math.sqrt(finestWatts / winding.resistance());
            // phones (fine steps from louder than full volume) sit on an ear, which limits softly
            audio = new Audio(loudCurrent, finestWatts > loudWatts);
        }

        @Override
        void update(double dt) {
            double i = winding.current();
            if (settling > 0) {
                // the phones just woke from quiet, long steps, which solve the current only to
                // the volts tolerance: microamps off the path fine steps take. On fine steps
                // the circuit relaxes onto that path over a millisecond or so, and that,
                // played, was a full-volume click every time the phones woke (five times a
                // second on an oscillating set). It is not a sound: the diaphragm rides it.
                mean = i;
                settling -= dt;
            }
            // the mean follows the DC and the slow drift through the coil, which a small
            // diaphragm doesn't play: it rolls off below about 150 Hz, so retuning a set or a
            // valve warming up gives a click, not a thump
            mean += (i - mean) * Math.min(1, dt / DIAPHRAGM_SECONDS);
            double ac = i - mean;
            if (clock != null) {
                // audible: a twentieth of full volume playing, or a tenth moving on one long step
                boolean sounding = Math.abs(ac) > 0.05 * soundingCurrent
                    || dt > 1.5 * (clock.onSamples ? Audio.PERIOD : AudioClock.STEP) && !Double.isNaN(lastI) && Math.abs(i - lastI) > 0.1 * soundingCurrent;
                if (sounding && clock.quietFor >= AudioClock.HOLD) {
                    settling = SETTLE_SECONDS;
                }
                clock.quietFor = sounding ? 0 : clock.quietFor + dt;
            }
            lastI = i;
            audio.sample(dt, ac);
            square += ac * ac * dt;
            span += dt;
            if (lastAc < 0 && ac >= 0 && Math.abs(ac) > 1e-3 * ratedCurrent) {
                crossings++;
            }
            lastAc = ac;
            if (span >= 0.05) {
                showA = Math.min(2, Math.sqrt(square / span) / ratedCurrent);
                showB = crossings / span / 1000;
                square = 0;
                span = 0;
                crossings = 0;
            }
        }

        @Override
        void breakIt() {
            winding.setResistance(1e9);
        }
    }

    /**
     * A thermocouple ammeter: its heater warms with the true mean square of the current
     * through it, baseband and carrier alike, and the needle follows the heater's
     * temperature (so the scale is square-law, crowded at the bottom). Shows on A.
     */
    static final class ThermoMeter extends PartModel {
        final double fullScale;
        final io.github.bernasdzn.voltaic.solver.rf.EnvResistor carrier;
        private double heat;

        ThermoMeter(Resistor heater, io.github.bernasdzn.voltaic.solver.rf.EnvResistor carrier, double fullScale) {
            super(heater);
            this.fullScale = fullScale;
            this.carrier = carrier;
            ratedPower = fullScale * fullScale * heater.resistance();
            burnRatio = 2.2;
            wearSeconds = 0.5;
            meanA = false;
        }

        @Override
        double dissipation() {
            return main.power() + (carrier != null ? carrier.carrierPower() : 0);
        }

        @Override
        void update(double dt) {
            double i = main.current();
            double rf = carrier != null ? carrier.currentAmplitude() : 0;
            double sq = (i * i + 0.5 * rf * rf) / (fullScale * fullScale);
            heat += (sq - heat) * Math.min(1, dt / 0.8);
            showA = Math.min(1.08, Math.sqrt(Math.max(0, heat)));
        }

        @Override
        void breakIt() {
            ((Resistor) main).setResistance(1e9);
            heat = 0;
        }
    }

    /**
     * A spark gap: shows a spark on A for a moment after each one strikes (the arc itself
     * lasts microseconds).
     */
    static final class Spark extends PartModel {
        final io.github.bernasdzn.voltaic.solver.rf.SparkGap gap;
        private long seen;
        private double glow;

        Spark(Resistor base, io.github.bernasdzn.voltaic.solver.rf.SparkGap gap) {
            super(base);
            this.gap = gap;
            meanA = false;
        }

        @Override
        void update(double dt) {
            if (gap.sparks() != seen) {
                seen = gap.sparks();
                glow = 0.06;
            }
            glow -= dt;
            showA = glow > 0 || gap.arcing() ? 1 : 0;
        }

        @Override
        void breakIt() {}
    }

    /**
     * A coherer and its tapper. The filings (leads 1-2) are loose, near enough an open
     * circuit, until radio-frequency voltage across them (or a stiff DC voltage) sparks
     * between the grains and welds them into a path of a couple of hundred ohms, which
     * stays until a knock shakes it loose. The tapper (leads 3-4) is a small coil whose
     * hammer strikes the tube each time its armature pulls in. Wired in the coherer's own
     * battery circuit it knocks it loose straight after every signal, the classic
     * self-restoring receiver. Shows the hammer on A and the filings cohered on B.
     */
    static final class Coherer extends PartModel {
        static final double LOOSE_OHMS = 1e6;
        static final double COHERED_OHMS = 40;
        /** Peak radio-frequency volts across the tube that cohere it. */
        static final double COHERE_VOLTS = 0.3;
        /** DC volts that cohere it too (a coherer is not a good insulator). */
        static final double DC_COHERE_VOLTS = 30;
        final Resistor filings;
        final io.github.bernasdzn.voltaic.solver.rf.EnvResistor carrier;
        final Coil tapper;
        /**
         * The hammer is a trembler: while its coil pulls it in it keeps striking the tube, so
         * filings that re-cohere under a long signal are knocked loose again and again (the
         * tapper buzzes for as long as the station sends).
         */
        static final double TAP_SECONDS = 0.05;
        /** After a knock the filings are still settling; nothing coheres them for this long. */
        static final double SHAKE_SECONDS = 0.008;
        final Armature hammer = new Armature();
        private boolean cohered;
        private double sinceKnock = 1;
        private double shake;

        Coherer(Resistor filings, io.github.bernasdzn.voltaic.solver.rf.EnvResistor carrier, Coil tapper,
                double tapperWatts) {
            super(tapper.inductance);
            this.filings = filings;
            this.carrier = carrier;
            this.tapper = tapper;
            ratedPower = tapperWatts;
            burnRatio = 3;
            wearSeconds = 20;
            meanA = false;
            meanB = false;
        }

        @Override
        double dissipation() {
            return tapper.power();
        }

        @Override
        void update(double dt) {
            sinceKnock += dt;
            shake = Math.max(0, shake - dt);
            double rf = carrier != null ? carrier.currentAmplitude() * carrier.resistance() : 0;
            if (!cohered && shake == 0
                && (rf >= COHERE_VOLTS || Math.abs(filings.voltageDiff()) >= DC_COHERE_VOLTS)) {
                cohered = true;
                filings.setResistance(COHERED_OHMS);
            }
            boolean struck = hammer.step(tapper.current(), tapper.pickup, tapper.dropout, dt);
            if (hammer.in && cohered && (struck || sinceKnock >= TAP_SECONDS)) {
                cohered = false; // the knock
                filings.setResistance(LOOSE_OHMS);
                sinceKnock = 0;
                shake = SHAKE_SECONDS;
            }
            showA = hammer.in ? 1 : 0;
            showB = cohered ? 1 : 0;
        }

        @Override
        void breakIt() {
            tapper.open();
        }
    }

    /** A reed contact closed while the placed board gets a redstone signal. Shows its contact on A. */
    static final class Reed extends PartModel {
        final Switch contact;

        Reed(Switch contact) {
            super(contact);
            this.contact = contact;
            meanA = false;
        }

        @Override
        void update(double dt) {
            showA = contact.isClosed() ? 1 : 0;
        }

        @Override
        void breakIt() {}
    }
}
