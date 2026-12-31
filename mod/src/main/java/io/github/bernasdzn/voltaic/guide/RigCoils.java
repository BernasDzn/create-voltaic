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

import io.github.bernasdzn.voltaic.content.tesla.Tower;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthElectrodeDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ReceivingCoilDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TeslaCoilDevice;
import io.github.bernasdzn.voltaic.solver.tesla.Catcher;
import io.github.bernasdzn.voltaic.solver.tesla.CoilShape;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** What Tesla coils on a page have to do with what stands on them and with each other, as their block entities see to it in the world. */
final class RigCoils {
    private final RigBench rig;
    private final Map<BlockPos, BlockState> blocks = new HashMap<>();
    private final List<RigPart> senders = new ArrayList<>(), receivers = new ArrayList<>();
    private final Map<RigPart, Catcher[]> offered = new HashMap<>();

    RigCoils(RigBench rig) {
        this.rig = rig;
        for (RigPart p : rig.parts()) {
            if (p.device() instanceof TeslaCoilDevice) {
                senders.add(p);
            } else if (p.device() instanceof ReceivingCoilDevice) {
                receivers.add(p);
            }
        }
        if (!senders.isEmpty() || !receivers.isEmpty()) {
            rig.plan().blocks.forEach(b -> blocks.put(b.pos(), b.state()));
        }
    }

    void tick() {
        for (RigPart p : receivers) {
            ReceivingCoilDevice d = (ReceivingCoilDevice) p.device();
            Tower t = tower(p);
            d.setTower(t.blocks(), t.toroid());
            d.setEarthOhms(earth(p));
        }
        for (RigPart p : senders) {
            TeslaCoilDevice d = (TeslaCoilDevice) p.device();
            Catcher[] last = offered.get(p);
            for (int k = 0; last != null && k < last.length; k++) {
                if (last[k] != null) {
                    ((ReceivingCoilDevice) receivers.get(k).device()).caught(last[k]);
                }
            }
            Tower t = tower(p);
            d.setTower(t.blocks(), t.toroid(), t.point());
            d.setEarthOhms(earth(p));
            Catcher[] now = new Catcher[receivers.size()];
            List<Catcher> there = new ArrayList<>();
            for (int k = 0; k < now.length && d.coil() != null; k++) {
                RigPart q = receivers.get(k);
                ReceivingCoilDevice r = (ReceivingCoilDevice) q.device();
                now[k] = r.catcher(d.coil().c2(), t.height(), CoilShape.topHeight(r.blocks()), Math.hypot(q.pos.getX() - p.pos.getX(), q.pos.getZ() - p.pos.getZ()));
                if (now[k] != null) {
                    there.add(now[k]);
                }
            }
            offered.put(p, now);
            d.setCatchers(there.toArray(new Catcher[0]));
        }
    }

    private Tower tower(RigPart p) {
        return Tower.on(at -> blocks.getOrDefault(at, Blocks.AIR.defaultBlockState()), p.pos);
    }

    /** By a wire straight from its frame to a stake. */
    private double earth(RigPart p) {
        int frame = p.terminal("earth");
        double siemens = 1 / TeslaCoilDevice.UNEARTHED_OHMS;
        for (RigBench.Strand s : rig.strands()) {
            RigPart other = s.a() == p && s.termA() == frame ? s.b() : s.b() == p && s.termB() == frame ? s.a() : null;
            if (other != null && other.device() instanceof EarthElectrodeDevice e) {
                siemens += 1 / Math.max(1, e.networkResistance());
            }
        }
        return 1 / siemens;
    }
}
