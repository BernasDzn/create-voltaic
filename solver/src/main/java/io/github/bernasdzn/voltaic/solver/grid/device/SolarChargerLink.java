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
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.PowerMeter;
import io.github.bernasdzn.voltaic.solver.solar.HeldLine;

/**
 * A solar charger: panels on one side, a battery on the other. On the {@linkplain #panelSide() panel side} it holds the panels
 * at the voltage where they give the most, which it finds by trying: a little up, a little down, and keep to what
 * gave more. Once in a while, and when the light changes at a stroke, it goes through the whole range, for panels partly in the shade have
 * more than one such voltage. On the {@linkplain #batterySide() battery side} the same watts come out at the battery's volts, up to
 * the voltage it is set to stop at; the panels are then let up towards their open voltage, and give no more than is taken.
 *
 * <p>The two sides have only the energy in its capacitors in common and are in networks of their own, as with an
 * {@link InverterLink}.
 */
public final class SolarChargerLink {
    public enum Status {
        /** Told to rest: it takes nothing and gives nothing. */
        OFF,
        /** No light on the panels, or no panels. */
        DARK,
        /** More volts from the panels than it stands: it keeps them off. */
        OVER_VOLTS,
        /** It looks for the panels' best voltage. */
        SEARCHING,
        /** All that the panels can give goes out. */
        CHARGING,
        /** The battery is at the volts it is set to, and takes what it still needs. */
        FULL,
        /** At its most amps. */
        LIMITING
    }

    public static final double LEAST_VOLTS = 25, MOST_VOLTS = 600, MOST_AMPS = 45;
    /** What a lead-acid battery stands for good, for each volt it is called by. */
    public static final double FLOAT = 1.1;

    private static final double JOULES = 3000, EFFICIENCY = 0.97, IDLE_WATTS = 2;
    /** Seconds between two tries of another voltage, and how far off they are. */
    private static final double TRY_SECONDS = 0.2, TRY = 0.012;
    private static final double SEARCH_SECONDS = 2, SEARCH_EVERY = 90, LET_GO_SECONDS = 0.3;
    /** A full battery is one that takes less than this for so long, amps and seconds. */
    private static final double TAPER_AMPS = 1.5, TAPER_SECONDS = 30;

    private final PanelSide panels;
    private final BatterySide battery;
    /** Joules that went in and out since the beginning: each is written by its own side only. */
    private volatile double in, out;
    private volatile double held = 0.35 * JOULES;
    private volatile boolean awake;

    public SolarChargerLink(long panelId, long batteryId) {
        panels = new PanelSide(panelId);
        battery = new BatterySide(batteryId);
    }

    public PanelSide panelSide() {
        return panels;
    }

    public BatterySide batterySide() {
        return battery;
    }

    public Status status() {
        return panels.over ? Status.OVER_VOLTS : !battery.on ? Status.OFF : !awake ? Status.DARK : battery.atVolts ? Status.FULL
            : battery.atAmps || panels.atAmps ? Status.LIMITING : panels.searching >= 0 ? Status.SEARCHING : Status.CHARGING;
    }

    /** How full its capacitors are: over a half the panels are held back. */
    private double share() {
        return held / JOULES;
    }

    // ---- the panels' side ----------------------------------------------------------------

    /** Terminals: 0 the panels' +, 1 their &minus;. */
    public final class PanelSide extends Device {
        private HeldLine line;
        private PowerMeter meter;
        private double volts, amps, watts;
        private boolean over, atAmps;

        /** The voltage it thinks best, what the panels stood at when it woke, and what it is trying now. */
        private double best, rest;
        private double way = 1, since, lastWatts, sinceSearch;
        private double gathered, gatheredTime;
        private double steady;
        /** Seconds into a search, or below 0. */
        private double searching = -1;
        private double foundVolts, foundWatts;

        PanelSide(long id) {
            super(id);
        }

        public SolarChargerLink link() {
            return SolarChargerLink.this;
        }

        @Override
        public int terminalCount() {
            return 2;
        }

        @Override
        public boolean hearsSwings() {
            return false;
        }

        @Override
        protected void build(Circuit circuit, int[] t) {
            line = circuit.add(new HeldLine(t[0], t[1]));
            circuit.add(new Resistor(t[0], t[1], 200_000));
            meter = measurePower(line::voltageDiff, line::current);
        }

        @Override
        protected void beforeStep(double dt) {
            if (volts > MOST_VOLTS) {
                over = true;
            } else if (volts < 0.95 * MOST_VOLTS) {
                over = false;
            }
            if (over || !awake && volts < 1.15 * LEAST_VOLTS || awake && volts < LEAST_VOLTS && searching < 0) {
                awake = false;
                searching = -1;
                line.set(MOST_VOLTS, 0, 0);
                return;
            }
            if (!awake) { // nothing was taken so far: this is their open voltage
                awake = true;
                rest = volts;
                search();
            }
            double hold;
            if (searching >= 0 && searching < LET_GO_SECONDS) { // what do they stand at when nothing is taken?
                line.set(MOST_VOLTS, 0, 0);
                return;
            }
            if (searching >= 0) {
                double part = Math.min(1, (searching - LET_GO_SECONDS) / (SEARCH_SECONDS - LET_GO_SECONDS));
                hold = Math.max(LEAST_VOLTS, rest * (0.97 - 0.82 * part));
            } else {
                hold = best;
            }
            // with its capacitors over half full the panels are let up, and at the full they give nothing
            double full = Math.max(0, Math.min(1, 2 * share() - 1));
            hold += full * Math.max(0, 1.05 * rest - hold);
            line.set(hold, 0, MOST_AMPS);
        }

        private void search() {
            searching = 0;
            foundWatts = 0;
        }

        @Override
        protected void afterStep(double dt) {
            volts = meter.voltage().timeMean();
            amps = meter.current().timeMean();
            watts = Math.max(0, meter.power());
            atAmps = amps > 0.98 * MOST_AMPS;
            in += watts * dt;
            if (!awake) {
                return;
            }
            if (searching >= 0 && searching < LET_GO_SECONDS) {
                rest = foundVolts = volts;
                searching += dt;
                return;
            }
            rest = Math.max(rest, volts);
            boolean heldBack = share() > 0.55;
            sinceSearch += dt;
            if (searching >= 0) {
                if (watts > foundWatts) {
                    foundWatts = watts;
                    foundVolts = volts;
                }
                searching += dt;
                if (searching > SEARCH_SECONDS) {
                    searching = -1;
                    sinceSearch = since = gathered = gatheredTime = 0;
                    best = foundVolts;
                    lastWatts = 0;
                    steady = foundWatts;
                }
                return;
            }
            if (heldBack) { // what they give now says nothing about what they could
                since = gathered = gatheredTime = lastWatts = 0;
                return;
            }
            since += dt;
            if (since > TRY_SECONDS / 2) { // (the line has settled at the new voltage)
                gathered += watts * dt;
                gatheredTime += dt;
            }
            if (since >= TRY_SECONDS - 1e-9) {
                double now = gathered / gatheredTime;
                boolean other = Math.abs(now - steady) > 0.25 * Math.max(steady, 20);
                // so near their open voltage no panel is at its best: they stand higher by now, with more light or more of them
                boolean higher = best > 0.95 * rest;
                if (sinceSearch > SEARCH_EVERY || sinceSearch > 5 && other || sinceSearch > 1 && higher) {
                    search();
                    return;
                }
                steady += 0.05 * (now - steady);
                if (now < lastWatts) {
                    way = -way;
                }
                lastWatts = now;
                best = Math.max(LEAST_VOLTS, Math.min(rest, best * (1 + way * TRY)));
                since = gathered = gatheredTime = 0;
            }
        }

        public double volts() {
            return volts;
        }

        public double amps() {
            return amps;
        }

        public double watts() {
            return watts;
        }

        public double bestVolts() {
            return best;
        }
    }

    // ---- the battery's side --------------------------------------------------------------

    /** Terminals: 0 the battery's +, 1 its &minus;. */
    public final class BatterySide extends Device {
        private HeldLine line;
        private PowerMeter meter;
        private double volts, amps, watts;
        private double given;
        private double setting = FLOAT;
        private boolean atVolts, atAmps;
        private double nominal;
        private double tapering;
        private boolean floats;
        private volatile boolean on = true;

        BatterySide(long id) {
            super(id);
        }

        public SolarChargerLink link() {
            return SolarChargerLink.this;
        }

        @Override
        public int terminalCount() {
            return 2;
        }

        @Override
        public boolean hearsSwings() {
            return false;
        }

        @Override
        protected void build(Circuit circuit, int[] t) {
            line = circuit.add(new HeldLine(t[0], t[1]));
            circuit.add(new Resistor(t[0], t[1], 200_000));
            meter = measurePower(line::voltageDiff, line::current);
        }

        /** Volts at which it stops, for each volt that the battery is called by: 1.1 is 132 V on 120 V. */
        public void setChargeVolts(double perVolt) {
            double to = Math.max(1, Math.min(1.25, perVolt));
            if (to != setting) {
                setting = to;
                floats = false;
                tapering = 0;
            }
        }

        /** Switches it on or off. */
        public void setOn(boolean on) {
            this.on = on;
        }

        public boolean isOn() {
            return on;
        }

        public double chargeVolts() {
            return setting;
        }

        /** The volts it goes up to now. */
        public double ceiling() {
            return (floats ? Math.min(setting, FLOAT) : setting) * Math.max(120, nominal);
        }

        /** Whether the battery had its full charge, and is only kept at it. */
        public boolean floats() {
            return floats;
        }

        @Override
        protected void beforeStep(double dt) {
            double passed = in, over = (passed - settled) / dt * EFFICIENCY;
            settled = passed;
            held = Math.max(0, Math.min(JOULES, held + (over - spent) * dt));
            // a bank of several in series: it is told by the volts it has while little flows
            if (nominal == 0 || given < 2) {
                nominal = 120 * Math.max(1, Math.rint(volts / 125));
            }
            brought += (over - brought) * Math.min(1, dt / 0.3);
            double power = Math.max(0, brought - IDLE_WATTS + (share() - 0.35) * JOULES);
            if (!on || !awake && held <= 0.3 * JOULES || power < 0.5) {
                given = 0;
                line.set(0, 0, 0);
                return;
            }
            double wanted = power / Math.max(volts, 20);
            // halfway there each time: into a mere resistor the volts follow the amps, and it would swing to and fro
            given = Math.min(MOST_AMPS, given > 0.05 ? Math.sqrt(given * wanted) : wanted);
            line.set(ceiling(), -given, 0);
        }

        private double settled, spent, brought;

        @Override
        protected void afterStep(double dt) {
            volts = meter.voltage().timeMean();
            amps = -meter.current().timeMean();
            watts = Math.max(0, -meter.power());
            spent = watts;
            out += watts * dt;
            double top = ceiling();
            atVolts = given > 0 && amps < 0.97 * given && volts > 0.98 * top;
            atAmps = given > 0.99 * MOST_AMPS && !atVolts;
            if (floats) {
                tapering = volts < 1.04 * nominal ? tapering + dt : 0;
                if (tapering > 10) {
                    floats = false;
                    tapering = 0;
                }
            } else {
                tapering = atVolts && amps < TAPER_AMPS ? tapering + dt : 0;
                if (tapering > TAPER_SECONDS && setting > FLOAT) {
                    floats = true;
                    tapering = 0;
                }
            }
        }

        public double volts() {
            return volts;
        }

        /** What it gives. */
        public double amps() {
            return Math.abs(amps) < 1e-3 ? 0 : amps;
        }

        public double watts() {
            return watts;
        }

        public double load() {
            return amps() / MOST_AMPS;
        }

        public void restore(double held, boolean floats) {
            SolarChargerLink.this.held = held;
            this.floats = floats;
        }

        public double joules() {
            return held;
        }
    }

    /** Joules given to the battery side since it was made. */
    public double given() {
        return out;
    }
}
