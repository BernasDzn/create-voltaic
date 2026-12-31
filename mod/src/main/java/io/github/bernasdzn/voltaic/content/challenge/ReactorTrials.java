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
package io.github.bernasdzn.voltaic.content.challenge;

import io.github.bernasdzn.voltaic.content.challenge.Circuit.Part;
import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import io.github.bernasdzn.voltaic.content.nuclear.ReactorVesselBlockEntity;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.AlternatorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.RodDriveDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import io.github.bernasdzn.voltaic.solver.reactor.Vessel;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.HashMap;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/** The challenge at a reactor. */
final class ReactorTrials {
    private ReactorTrials() {}

    /** The heat it must make, and what must come of it, watts. */
    private static final double HEAT = 100_000, POWER = 2_000;

    /** Critical, with a generator on its steam, and that generator holding its rods up. */
    static Marks critical(Site site, Memory memory) {
        // everything that runs off a generator around here: a shaft has no wires to follow, so what the steam turns is anything that turns
        double most = 0;
        Map<Circuit, Double> made = new HashMap<>();
        for (Circuit c : site.circuits) {
            double watts = 0;
            for (Part p : c.sources()) {
                if (Circuit.isGenerator(p.state())) {
                    watts += watts(p.device());
                }
            }
            made.put(c, watts);
            most += watts;
        }
        Marks best = new Marks(3);
        for (Circuit c : site.circuits) {
            for (Part p : c.with(RodDriveDevice.class)) {
                if (!(site.level.getBlockEntity(MachineFrameBlock.resolve(site.level, p.pos().below())) instanceof ReactorVesselBlockEntity be)) {
                    continue;
                }
                double heat = be.vessel().watts() / Vessel.SCALE;
                best = Marks.better(best, new Marks(3).set(0, heat >= HEAT, Units.si(heat, "W")).set(1, most >= POWER, Units.si(most, "W"))
                    .set(2, heat >= HEAT && ((RodDriveDevice) p.device()).holds() && made.get(c) >= POWER / 4, Units.si(made.get(c), "W")));
            }
        }
        return best;
    }

    private static double watts(@Nullable Device d) {
        return d instanceof AlternatorDevice a ? Math.max(0, a.outputPower()) : d instanceof WoundDcMachineDevice m ? Math.max(0, -m.power()) : 0;
    }
}
