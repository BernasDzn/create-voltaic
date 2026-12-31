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
package io.github.bernasdzn.voltaic;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server settings (per world, in serverconfig/voltaic-server.toml). */
public final class VoltaicConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue CABLE_BURNOUT;
    public static final ModConfigSpec.DoubleValue BURNOUT_TEMPERATURE;
    public static final ModConfigSpec.BooleanValue LIGHTNING_SURGES;
    public static final ModConfigSpec.IntValue VILLAGE_REPAIR_JOBS;

    public static final ModConfigSpec.DoubleValue ELECTRIC_TRAIN_TOP_SPEED;
    public static final ModConfigSpec.DoubleValue MAGLEV_TRAIN_TOP_SPEED;

    public static final ModConfigSpec.BooleanValue REACTOR_BLASTS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        CABLE_BURNOUT = b
            .comment("Whether overloaded cables burn through and break. When off, they still glow and smoke.")
            .define("cableBurnout", true);
        BURNOUT_TEMPERATURE = b
            .comment("Conductor temperature (°C) at which a cable's insulation burns through.")
            .defineInRange("burnoutTemperature", 300.0, 120.0, 1000.0);
        LIGHTNING_SURGES = b
            .comment("Whether lightning sends surges down the wires it hits or passes near, which burn what isn't protected.")
            .define("lightningSurges", true);
        VILLAGE_REPAIR_JOBS = b
            .comment("How often new villages have a machine that wants repairing: the weight of the street lamps and of the pump among the village's",
                "houses, whose weights are 1 to 10; the alarm bell has a third of it. 0 for none. (The ruins with repair jobs are ordinary structures: a datapack can change them.)")
            .worldRestart()
            .defineInRange("villageRepairJobs", 3, 0, 100);
        ELECTRIC_TRAIN_TOP_SPEED = b
            .comment("The speed electric trains aim for on a live line, blocks per second. How near they come to it depends on their motors, their weight and the line.",
                "(Create's own settings decide about every train: trainTopSpeed, poweredTrainTopSpeed.)")
            .defineInRange("electricTrainTopSpeed", 100.0, 1.0, 200.0);
        MAGLEV_TRAIN_TOP_SPEED = b
            .comment("The same for maglev trains with a power station on their guideway.")
            .defineInRange("maglevTrainTopSpeed", 150.0, 1.0, 200.0);
        REACTOR_BLASTS = b
            .comment("Whether a reactor that bursts or melts down breaks the blocks round it. When off, only the reactor itself is lost.")
            .define("reactorBlasts", true);
        SPEC = b.build();
    }

    private VoltaicConfig() {}
}
