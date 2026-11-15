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
package io.github.bernasdzn.voltaic.content.creative;

import static io.github.bernasdzn.voltaic.content.creative.CreativeParam.choice;
import static io.github.bernasdzn.voltaic.content.creative.CreativeParam.linear;
import static io.github.bernasdzn.voltaic.content.creative.CreativeParam.log;
import static io.github.bernasdzn.voltaic.content.creative.CreativeParam.signed;

import io.github.bernasdzn.voltaic.solver.element.ElectronicLoad;
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.CurrentSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ElectronicLoadDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ThreePhaseSourceDevice;
import java.util.List;
import net.minecraft.nbt.CompoundTag;

/**
 * The creative test instruments: what each one's panel offers and how its settings drive its
 * grid device. Every one is a real element of the time-domain solver (see the devices), so it
 * behaves on a network exactly as the waveform says: ripple, harmonics, faults and all.
 */
public enum CreativeKind {
    /** Sine, square, triangle, sawtooth or pulse, 10 mHz to 20 kHz, behind 50 ohms like a bench generator. */
    FUNCTION_GENERATOR("creative_function_generator", 1, List.of(
        choice("wave", 0, "sine", "square", "triangle", "sawtooth", "pulse"),
        log("frequency", "Hz", 0.01, 20_000, 50),
        log("amplitude", "Vpk", 1e-3, 10_000, 10),
        signed("offset", "V", 1e-3, 10_000, 0),
        linear("duty", "%", 1, 99, 50, 1),
        linear("phase", "°", 0, 345, 0, 15),
        log("impedance", "Ω", 1e-3, 1e6, 50),
        output())),
    /** An infinite battery: a stiff DC supply of either polarity. */
    DC_SOURCE("creative_dc_source", 1, List.of(
        signed("voltage", "V", 1e-3, 100_000, 24),
        log("resistance", "Ω", 1e-3, 1e6, 0.01),
        output())),
    /** Single-phase mains: a stiff sine source that sets its network's frequency. */
    AC_SOURCE("creative_ac_source", 1, List.of(
        log("voltage_rms", "V", 1e-3, 100_000, 240),
        log("frequency", "Hz", 0.1, 1000, 50),
        linear("phase", "°", 0, 345, 0, 15),
        log("resistance", "Ω", 1e-3, 1e6, 0.01),
        output())),
    /** Three-phase mains in star with neutral: L1, L2, L3 and N. */
    THREE_PHASE_SOURCE("creative_three_phase_source", 2, List.of(
        log("line_voltage", "V", 1e-3, 100_000, 400),
        log("frequency", "Hz", 0.1, 1000, 50),
        linear("phase", "°", 0, 345, 0, 15),
        choice("sequence", 0, "abc", "acb"),
        log("resistance", "Ω", 1e-3, 1e6, 0.01),
        output())),
    /** A DC current source that holds its current up to a compliance voltage. */
    CURRENT_SOURCE("creative_current_source", 1, List.of(
        signed("current", "A", 1e-6, 10_000, 1),
        log("compliance", "V", 0.1, 100_000, 1000),
        output())),
    /** A sink that draws a set resistance, current or power, DC or AC. */
    ELECTRONIC_LOAD("creative_electronic_load", 1, List.of(
        choice("mode", 1, "cr", "cc", "cp"),
        log("resistance", "Ω", 1e-3, 1e6, 10),
        log("current", "A", 1e-3, 10_000, 1),
        log("power", "W", 1e-3, 1e7, 100),
        output())),
    /** A carrier with AM or FM; redstone keys it (CW), fading in and out over 5 ms. */
    RF_GENERATOR("creative_rf_generator", 1, List.of(
        log("carrier", "Hz", 1, 200_000, 1000),
        log("amplitude", "Vpk", 1e-3, 10_000, 1),
        choice("modulation", 0, "none", "am", "fm"),
        log("mod_frequency", "Hz", 0.1, 20_000, 50),
        linear("depth", "%", 0, 100, 50, 5),
        log("deviation", "Hz", 0.1, 100_000, 100),
        log("impedance", "Ω", 1e-3, 1e6, 50),
        choice("output", 0, "on", "off", "keyed")));

    public static final int OUTPUT_ON = 0, OUTPUT_OFF = 1, OUTPUT_REDSTONE = 2;

    private static CreativeParam output() {
        return choice("output", OUTPUT_ON, "on", "off", "redstone");
    }

    private final String id;
    private final int ports;
    private final List<CreativeParam> params;

    CreativeKind(String id, int ports, List<CreativeParam> params) {
        this.id = id;
        this.ports = ports;
        this.params = params;
    }

    public String id() {
        return id;
    }

    public int portCount() {
        return ports;
    }

    public List<CreativeParam> params() {
        return params;
    }

    public CreativeParam param(String key) {
        for (CreativeParam p : params) {
            if (p.key().equals(key)) {
                return p;
            }
        }
        throw new IllegalArgumentException(id + " has no " + key);
    }

    /** Default settings. */
    public CompoundTag defaults() {
        CompoundTag t = new CompoundTag();
        for (CreativeParam p : params) {
            t.putDouble(p.key(), p.def());
        }
        return t;
    }

    /** {@code in} made legal: every setting present and clamped, nothing else kept. */
    public CompoundTag sanitize(CompoundTag in) {
        CompoundTag t = new CompoundTag();
        for (CreativeParam p : params) {
            t.putDouble(p.key(), p.read(in));
        }
        return t;
    }

    public double get(CompoundTag s, String key) {
        return param(key).read(s);
    }

    public int choiceOf(CompoundTag s, String key) {
        return (int) Math.round(get(s, key));
    }

    /** Whether the output is live: on, or on redstone and powered. */
    public boolean live(CompoundTag s, boolean powered) {
        int o = choiceOf(s, "output");
        return o == OUTPUT_ON || o == OUTPUT_REDSTONE && powered;
    }

    // ---- devices ------------------------------------------------------------------------

    public Device createDevice(long id, CompoundTag s) {
        return switch (this) {
            case FUNCTION_GENERATOR, RF_GENERATOR -> new SignalSourceDevice(id, waveform(s), get(s, "impedance"),
                Device.Domain.ANY);
            case DC_SOURCE -> new SignalSourceDevice(id, waveform(s), get(s, "resistance"), Device.Domain.DC);
            case AC_SOURCE -> {
                SignalSourceDevice d = new SignalSourceDevice(id, waveform(s), get(s, "resistance"), Device.Domain.AC);
                d.setFrequencyWeight(1e9); // stiff mains
                yield d;
            }
            case THREE_PHASE_SOURCE -> new ThreePhaseSourceDevice(id, get(s, "line_voltage"), get(s, "frequency"),
                Math.toRadians(get(s, "phase")), get(s, "resistance"));
            case CURRENT_SOURCE -> new CurrentSourceDevice(id, waveform(s), get(s, "compliance"));
            case ELECTRONIC_LOAD -> new ElectronicLoadDevice(id, loadMode(s), get(s, "resistance"),
                get(s, "current"), get(s, "power"));
        };
    }

    /** Whether {@code d} is the kind of device this instrument drives. */
    public boolean owns(Device d) {
        return switch (this) {
            case FUNCTION_GENERATOR, RF_GENERATOR, DC_SOURCE, AC_SOURCE -> d instanceof SignalSourceDevice;
            case THREE_PHASE_SOURCE -> d instanceof ThreePhaseSourceDevice;
            case CURRENT_SOURCE -> d instanceof CurrentSourceDevice;
            case ELECTRONIC_LOAD -> d instanceof ElectronicLoadDevice;
        };
    }

    /** Pushes the settings (and the redstone input) into the device. */
    public void apply(Device d, CompoundTag s, boolean powered) {
        boolean live = live(s, powered);
        switch (this) {
            case FUNCTION_GENERATOR, DC_SOURCE, AC_SOURCE -> {
                SignalSourceDevice src = (SignalSourceDevice) d;
                src.setWaveform(waveform(s));
                src.setResistance(get(s, this == FUNCTION_GENERATOR ? "impedance" : "resistance"));
                src.setConnected(live);
            }
            case RF_GENERATOR -> {
                // a transmitter keys its carrier: the output stays connected and fades to 0 V
                SignalSourceDevice src = (SignalSourceDevice) d;
                src.setWaveform(waveform(s));
                src.setResistance(get(s, "impedance"));
                if (src.isKeyed() != live) {
                    src.setKeyed(live);
                }
            }
            case THREE_PHASE_SOURCE -> ((ThreePhaseSourceDevice) d).configure(get(s, "line_voltage"),
                get(s, "frequency"), Math.toRadians(get(s, "phase")), get(s, "resistance"),
                choiceOf(s, "sequence") == 1, live);
            case CURRENT_SOURCE -> {
                CurrentSourceDevice cs = (CurrentSourceDevice) d;
                cs.setWaveform(waveform(s));
                cs.setCompliance(get(s, "compliance"));
                cs.setEnabled(live);
            }
            case ELECTRONIC_LOAD -> ((ElectronicLoadDevice) d).configure(loadMode(s), get(s, "resistance"),
                get(s, "current"), get(s, "power"), live);
        }
    }

    private ElectronicLoad.Mode loadMode(CompoundTag s) {
        return ElectronicLoad.Mode.values()[choiceOf(s, "mode")];
    }

    /** The waveform a source puts out with settings {@code s}. */
    public Waveform waveform(CompoundTag s) {
        return switch (this) {
            case FUNCTION_GENERATOR -> {
                Waveform w = new Waveform();
                w.shape = waveShape(choiceOf(s, "wave"));
                w.frequency = get(s, "frequency");
                w.amplitude = get(s, "amplitude");
                w.offset = get(s, "offset");
                w.duty = get(s, "duty") / 100;
                w.phase = Math.toRadians(get(s, "phase"));
                yield w;
            }
            case DC_SOURCE -> Waveform.dc(get(s, "voltage"));
            case AC_SOURCE -> Waveform.sineRms(get(s, "voltage_rms"), get(s, "frequency"),
                Math.toRadians(get(s, "phase")));
            case CURRENT_SOURCE -> Waveform.dc(get(s, "current"));
            case RF_GENERATOR -> {
                Waveform w = new Waveform();
                w.shape = Waveform.Shape.SINE;
                w.frequency = get(s, "carrier");
                w.amplitude = get(s, "amplitude");
                w.modulation = Waveform.Modulation.values()[choiceOf(s, "modulation")];
                w.modFrequency = get(s, "mod_frequency");
                w.modDepth = get(s, "depth") / 100;
                w.deviation = get(s, "deviation");
                yield w;
            }
            default -> Waveform.dc(0);
        };
    }

    static Waveform.Shape waveShape(int choice) {
        return switch (choice) {
            case 1 -> Waveform.Shape.SQUARE;
            case 2 -> Waveform.Shape.TRIANGLE;
            case 3 -> Waveform.Shape.SAWTOOTH;
            case 4 -> Waveform.Shape.PULSE;
            default -> Waveform.Shape.SINE;
        };
    }

    /** The highest frequency it will put out with these settings, for the panel's speed warning. */
    public double fastestFrequency(CompoundTag s) {
        return switch (this) {
            case FUNCTION_GENERATOR, AC_SOURCE, THREE_PHASE_SOURCE -> get(s, "frequency");
            case RF_GENERATOR -> get(s, "carrier") + (choiceOf(s, "modulation") == 2 ? get(s, "deviation") : 0);
            default -> 0;
        };
    }
}
