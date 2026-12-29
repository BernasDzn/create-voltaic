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
package io.github.bernasdzn.voltaic.guide;

import io.github.bernasdzn.voltaic.content.television.BeamTrace;
import io.github.bernasdzn.voltaic.content.television.SetBlock;
import io.github.bernasdzn.voltaic.solver.television.Receiver;
import io.github.bernasdzn.voltaic.solver.television.SetSupplyDevice;
import io.github.bernasdzn.voltaic.solver.television.Standard;
import io.github.bernasdzn.voltaic.solver.television.Transmitter;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

/** What a page's television set receives: a station on channel 1 that sends its test card, as strong as the page says. */
final class RigTelevision {
    static final List<String> KNOBS = List.of("channel", "volume", "contrast", "brightness", "line_hold", "field_hold");

    private final Transmitter station = new Transmitter("Channel 1");
    private final Receiver receiver = new Receiver(1);
    private final float[] field = new float[Standard.FIELD];
    final double[] knobs = {1, 14, 10, 10, 10, 10};
    /** What the station gives at its aerial socket, microvolts. */
    double microvolts = 1000;
    private byte[] trace;
    private int number;

    void tick(SetSupplyDevice supply) {
        station.send(null, field);
        if (supply.heat() < 0.5) {
            trace = null;
            return;
        }
        double last = SetBlock.KNOB_STEPS;
        receiver.setKnobs(0.2 + 0.08 * knobs[2], knobs[3] / 10 - 1, knobs[4] / last, knobs[5] / last);
        if (knobs[0] == 0) {
            receiver.fromLine(null, supply.direct(), supply.heat());
        } else {
            receiver.fromAerial(knobs[0] == 1 && microvolts > 0.2 ? List.of(new Receiver.Carrier(field, microvolts * 1e-6, 0, 1)) : List.of(),
                supply.direct(), supply.heat());
        }
        trace = BeamTrace.pack(receiver);
        number++;
    }

    @Nullable
    Double get(String key) {
        int k = KNOBS.indexOf(key);
        return k >= 0 ? (Double) knobs[k] : switch (key) {
            case "station" -> microvolts;
            case "steady" -> 100 * receiver.steadiness();
            default -> null;
        };
    }

    boolean set(String key, double v) {
        int k = KNOBS.indexOf(key);
        if (k >= 0) {
            knobs[k] = Math.max(0, Math.min(k == 0 ? Standard.CHANNELS : SetBlock.KNOB_STEPS, Math.round(v)));
        } else if (key.equals("station")) {
            microvolts = v;
        }
        return k >= 0 || key.equals("station");
    }

    void write(CompoundTag tag) {
        int[] k = new int[knobs.length];
        for (int i = 0; i < k.length; i++) {
            k[i] = (int) knobs[i];
        }
        tag.putIntArray("Knobs", k);
        tag.putFloat("Microvolts", knobs[0] == 1 ? (float) microvolts : 0);
        tag.putFloat("Steady", (float) receiver.steadiness());
        if (trace != null) {
            tag.putByteArray("Trace", trace);
            tag.putInt("TraceNumber", number);
        }
    }
}
