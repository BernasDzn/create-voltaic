package io.github.bernasdzn.voltaic.solver.grid;

import io.github.bernasdzn.voltaic.solver.ac.Complex;

import java.util.function.DoubleSupplier;

/**
 * A wattmeter: the voltage across something and the current through it, sampled
 * together every sub-step. Real power is the true mean of v&middot;i, with the
 * fundamental's part taken over whole cycles (so it doesn't wobble with where the tick
 * falls on the wave); reactive power is the fundamental's.
 */
public final class PowerMeter {
    private final Signal voltage;
    private final Signal current;
    private final Signal product;
    private final Metering metering;
    private double power;
    private double reactive;

    PowerMeter(Network n, Metering m, DoubleSupplier v, DoubleSupplier i) {
        this.voltage = n.newSignal(v);
        this.current = n.newSignal(i);
        this.product = n.newSignal(() -> v.getAsDouble() * i.getAsDouble());
        this.metering = m;
    }

    void finish() {
        if (!(metering.window > 0)) {
            return;
        }
        if (voltage.measuredAc()) {
            Complex s = voltage.fundamental().times(current.fundamental().conj());
            // whole-cycle power of DC and fundamental, plus whatever the harmonics carry
            double harmonics = product.mean() - metering.meanOfProduct(voltage, current);
            power = voltage.mean() * current.mean() + s.re() + harmonics;
            reactive = s.im();
        } else {
            power = product.mean();
            reactive = 0;
        }
    }

    public Signal voltage() {
        return voltage;
    }

    public Signal current() {
        return current;
    }

    /** Real power over the last tick, watts. */
    public double power() {
        return power;
    }

    /** Reactive power of the fundamental, vars: positive when the current lags (inductive). */
    public double reactivePower() {
        return reactive;
    }

    /** Apparent power, volt-amperes: RMS voltage times RMS current. */
    public double apparentPower() {
        return voltage.rms() * current.rms();
    }

    /** Real over apparent power (1 when there is none). */
    public double powerFactor() {
        double s = apparentPower();
        return s <= 0 ? 1 : Math.min(1, Math.abs(power) / s);
    }
}
