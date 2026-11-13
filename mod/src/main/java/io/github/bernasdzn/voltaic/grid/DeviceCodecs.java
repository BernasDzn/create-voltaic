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
package io.github.bernasdzn.voltaic.grid;

import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.DcMachineDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.FuseDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.JunctionDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.MeterDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SwitchDevice;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import net.minecraft.nbt.CompoundTag;

/**
 * Saves and loads grid devices. Devices are stored with their parameters, not
 * just their block, because the grid keeps simulating devices whose chunks are
 * not loaded.
 */
public final class DeviceCodecs {
    private record Codec<D extends Device>(String key, Class<D> type, BiConsumer<D, CompoundTag> save,
                                           BiFunction<Long, CompoundTag, D> load) {
        @SuppressWarnings("unchecked")
        void write(Device d, CompoundTag tag) {
            save.accept((D) d, tag);
        }
    }

    private static final List<Codec<?>> CODECS = List.of(
        new Codec<>("dc_machine", DcMachineDevice.class, (d, t) -> {
            t.putDouble("R", d.armatureResistance());
            t.putDouble("K", d.torqueConstant());
        }, (id, t) -> new DcMachineDevice(id, t.getDouble("R"), t.getDouble("K"))),

        new Codec<>("lamp", LampDevice.class, (d, t) -> {
            t.putDouble("V", d.ratedVoltage());
            t.putDouble("W", d.ratedPower());
            t.putDouble("Temp", d.temperature());
        }, (id, t) -> {
            LampDevice d = new LampDevice(id, t.getDouble("V"), t.getDouble("W"));
            d.restore(t.getDouble("Temp"));
            return d;
        }),

        new Codec<>("switch", SwitchDevice.class, (d, t) -> {
            t.putBoolean("Closed", d.isClosed());
            t.putBoolean("Inline", d.isInline());
        }, (id, t) -> new SwitchDevice(id, t.getBoolean("Closed"), t.getBoolean("Inline"))),

        new Codec<>("fuse", FuseDevice.class, (d, t) -> {
            t.putDouble("Rating", d.rating());
            t.putBoolean("Inline", d.isInline());
            t.putDouble("Heat", d.heat());
            t.putBoolean("Blown", d.isBlown());
        }, (id, t) -> {
            FuseDevice d = new FuseDevice(id, t.getDouble("Rating"), t.getBoolean("Inline"));
            d.restore(t.getDouble("Heat"), t.getBoolean("Blown"));
            return d;
        }),

        new Codec<>("battery", BatteryDevice.class, (d, t) -> {
            t.putDouble("V", d.nominalVoltage());
            t.putDouble("Ah", d.capacityAh());
            t.putDouble("R", d.internalResistance());
            t.putDouble("Soc", d.stateOfCharge());
        }, (id, t) -> new BatteryDevice(id, t.getDouble("V"), t.getDouble("Ah"), t.getDouble("R"),
            t.getDouble("Soc"))),

        new Codec<>("resistor", ResistorDevice.class, (d, t) -> {
            t.putDouble("R", d.resistance());
            t.putBoolean("Inline", d.isInline());
        }, (id, t) -> new ResistorDevice(id, t.getDouble("R"), t.getBoolean("Inline"))),

        new Codec<>("meter", MeterDevice.class, (d, t) -> {
            t.putString("Kind", d.kind().name());
            t.putBoolean("Inline", d.isInline());
        }, (id, t) -> new MeterDevice(id, MeterDevice.Kind.valueOf(t.getString("Kind")), t.getBoolean("Inline"))),

        new Codec<>("junction", JunctionDevice.class, (d, t) -> {}, (id, t) -> new JunctionDevice(id))
    );

    private DeviceCodecs() {}

    /** Saves a device, or returns null if its type has no codec. */
    public static CompoundTag save(Device device) {
        for (Codec<?> c : CODECS) {
            if (c.type() == device.getClass()) {
                CompoundTag tag = new CompoundTag();
                tag.putString("Type", c.key());
                tag.putLong("Id", device.id());
                c.write(device, tag);
                return tag;
            }
        }
        return null;
    }

    /** Loads a device, or returns null for an unknown type. */
    public static Device load(CompoundTag tag) {
        String key = tag.getString("Type");
        for (Codec<?> c : CODECS) {
            if (c.key().equals(key)) {
                return c.load().apply(tag.getLong("Id"), tag);
            }
        }
        return null;
    }
}
