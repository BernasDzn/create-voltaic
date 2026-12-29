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
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * The motors of an electric train as its controller has them connected: {@code series} equal series-wound
 * machines in each string and {@code strings} such strings side by side, with a resistor before them all.
 * Terminal 0 is the collector's side, terminal 1 the wheels'.
 *
 * <p>Pulling, the field windings carry the armature current (or the part of it that the field shunt
 * leaves them), so the flux follows the current along a saturating curve, and the volts the motors make
 * against the line are {@code K v φ(i)}: a great pull from a standstill, and less and less current the
 * faster they turn. Braking, the fields are fed by an exciter instead, to a flux of the controller's
 * choosing, and the motors make more volts than the line has: the current runs back into it.
 *
 * <p>K is in volts per metre a second at rated flux, which is newtons per ampere.
 */
public class TractionMotor extends Element {
    /** How the machines are connected. */
    public enum Mode {
        OPEN, PULLING, BRAKING
    }

    private final double k;
    private final double ohms;
    private final double henries;
    private final double ratedAmps;
    private final Magnetization curve;

    private Mode mode = Mode.OPEN;
    private int series = 1;
    private int strings = 1;
    private double resistor;
    private double fieldShare = 1;
    private double excitedFlux;
    private double speed;

    private double h;
    private double i;       // this iterate
    private double i0;      // at the end of the last step
    private double lastI;
    private double lastSlope = Double.NaN;

    /**
     * @param k one motor's volts per m/s at rated flux
     * @param ohms one motor's armature and field together
     * @param henries one motor's inductance
     * @param ratedAmps one motor's current for rated flux
     */
    public TractionMotor(int collector, int wheels, double k, double ohms, double henries, double ratedAmps, Magnetization curve) {
        super(collector, wheels);
        if (!(k > 0) || !(ohms > 0) || !(henries > 0) || !(ratedAmps > 0)) {
            throw new IllegalArgumentException("bad motor");
        }
        this.k = k;
        this.ohms = ohms;
        this.henries = henries;
        this.ratedAmps = ratedAmps;
        this.curve = curve;
    }

    /** The train's speed, m/s, never negative: the reverser sees to the direction. */
    public void setSpeed(double speed) {
        this.speed = Math.max(0, speed);
    }

    /** Opens the line switch. */
    public void open() {
        change(Mode.OPEN, series, strings);
        i = i0 = 0;
    }

    /** Pulling, with {@code resistor} ohms before the motors and {@code fieldShare} of the current through their fields. */
    public void pull(int series, int strings, double resistor, double fieldShare) {
        change(Mode.PULLING, series, strings);
        this.resistor = resistor;
        this.fieldShare = fieldShare;
    }

    /** Braking into the line, with the fields at {@code flux} per unit; its sign is the line's polarity. */
    public void brake(int series, int strings, double flux) {
        change(Mode.BRAKING, series, strings);
        this.resistor = 0;
        this.excitedFlux = flux;
    }

    private void change(Mode mode, int series, int strings) {
        if (mode != this.mode || series != this.series || strings != this.strings) {
            if (this.mode != mode || this.series != series) {
                i = i0 = 0; // the contactors part and close again
            }
            this.mode = mode;
            this.series = series;
            this.strings = strings;
            requestRestamp();
        }
    }

    public Mode mode() {
        return mode;
    }

    /** Flux per unit of rated at a line current. */
    private double flux(double amps) {
        return mode == Mode.BRAKING ? excitedFlux : curve.flux(fieldShare * amps / strings / ratedAmps, 1);
    }

    private double slope(double amps) {
        return mode == Mode.BRAKING ? 0
            : curve.slope(fieldShare * amps / strings / ratedAmps, 1) * fieldShare / strings / ratedAmps;
    }

    /** Ohms of motors and resistor together, as connected. */
    public double totalOhms() {
        return resistor + ohms * series / strings;
    }

    /** What pushes the train at the end of the last step, newtons; negative when the motors brake it. */
    public double force() {
        return mode == Mode.OPEN ? 0 : series * k * flux(i0) * i0;
    }

    @Override
    public double current() {
        return i0;
    }

    @Override
    protected int voltageSourceCount() {
        return 1;
    }

    @Override
    public boolean isNonLinear() {
        return true;
    }

    @Override
    protected boolean storesEnergy() {
        return true;
    }

    @Override
    protected boolean storesInBranchCurrent() {
        return true;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        int row = s.voltageSourceIndex(vs(0));
        s.stampMatrix(node(0), row, 1);
        s.stampMatrix(node(1), row, -1);
    }

    @Override
    protected void startIteration(double dt) {
        h = dt;
        i = i0;
        lastI = Double.NaN;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        // V(0) - V(1) = R i + L di/dt + K v φ(i): backward Euler, as it can meet the coils of dynamos at a node
        int row = s.voltageSourceIndex(vs(0));
        boolean closed = mode != Mode.OPEN;
        s.stampMatrix(row, node(0), closed ? 1 : 0);
        s.stampMatrix(row, node(1), closed ? -1 : 0);
        if (!closed) {
            s.stampMatrix(row, row, 1);
            return;
        }
        double kv = series * k * speed;
        double rate = henries * series / strings / h;
        double steep = kv * slope(i);
        s.stampMatrix(row, row, -(totalOhms() + rate + steep));
        s.stampRightSide(row, kv * flux(i) - steep * i - rate * i0);
        double total = totalOhms() + rate + steep;
        if (Iteration.movedFar(lastSlope, total)) {
            it.jacobianMoved();
        }
        lastSlope = total;
        if (!(Math.abs(i - lastI) <= 1e-5 * (ratedAmps + Math.abs(i)))) {
            it.notConverged();
        }
        lastI = i;
    }

    @Override
    protected void setVoltageSourceCurrent(int index, double current) {
        i = current;
    }

    @Override
    protected void stepFinished(double dt) {
        i0 = i;
    }

    @Override
    protected void rollback() {
        i = i0;
    }
}
