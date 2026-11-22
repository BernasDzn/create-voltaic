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

import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.util.entry.FluidEntry;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;

/**
 * The PCB line's process baths and inks: ordinary fluids, so they go in plain buckets and
 * through Create's pipes, tanks, basins and spouts. Textures are drawn with their colours baked in, so the
 * fluid types aren't tinted.
 */
public final class VoltaicFluids {
    private static final CreateRegistrate REGISTRATE = Voltaic.registrate();

    /** Weak sodium carbonate solution: washes away photoresist the UV didn't harden. */
    public static final FluidEntry<BaseFlowingFluid.Flowing> DEVELOPER = bath("developer", 1010);
    /** Ferric chloride: dissolves the copper the resist doesn't cover. */
    public static final FluidEntry<BaseFlowingFluid.Flowing> ETCHANT = bath("etchant", 1400);
    /** Caustic soda solution: lifts the hardened resist off the finished traces. */
    public static final FluidEntry<BaseFlowingFluid.Flowing> STRIPPER = bath("stripper", 1040);
    /** Etchant loaded with dissolved copper until it no longer etches. */
    public static final FluidEntry<BaseFlowingFluid.Flowing> SPENT_ETCHANT = bath("spent_etchant", 1450);

    /** Solder mask: green resin ink, laid over the copper by a spout. */
    public static final FluidEntry<BaseFlowingFluid.Flowing> GREEN_MASK_INK = bath("green_mask_ink", 1200);
    /** White legend ink for the part outlines and labels, laid on by a spout. */
    public static final FluidEntry<BaseFlowingFluid.Flowing> WHITE_LEGEND_INK = bath("white_legend_ink", 1300);
    /** Acid copper sulfate: copper plates out of it onto whatever the current makes the cathode. */
    public static final FluidEntry<BaseFlowingFluid.Flowing> PLATING_BATH = bath("plating_bath", 1150);

    private static FluidEntry<BaseFlowingFluid.Flowing> bath(String name, int density) {
        return REGISTRATE.fluid(name, Voltaic.asResource("block/fluid/" + name + "_still"),
                Voltaic.asResource("block/fluid/" + name + "_flow"))
            .properties(p -> p.density(density).viscosity(1100))
            .fluidProperties(p -> p.levelDecreasePerBlock(2).tickRate(10).slopeFindDistance(3)
                .explosionResistance(100f))
            .source(BaseFlowingFluid.Source::new)
            .block().blockstate((c, p) -> {}).build()
            .bucket().model((c, p) -> {}).build()
            .register();
    }

    private VoltaicFluids() {}

    static void register() {}
}
