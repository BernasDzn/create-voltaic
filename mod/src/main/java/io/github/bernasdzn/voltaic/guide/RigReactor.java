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

import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.motor.DcMotorBlock;
import io.github.bernasdzn.voltaic.content.nuclear.HeatExchangerBlockEntity;
import io.github.bernasdzn.voltaic.content.nuclear.ReactorVesselBlock;
import io.github.bernasdzn.voltaic.solver.grid.device.RodDriveDevice;
import io.github.bernasdzn.voltaic.solver.reactor.Core;
import io.github.bernasdzn.voltaic.solver.reactor.Fuel;
import io.github.bernasdzn.voltaic.solver.reactor.Steam;
import io.github.bernasdzn.voltaic.solver.reactor.Vessel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * A reactor on a page, with a plant round it that isn't drawn in full: every DC motor there turns a pump of its loop at twice its speed, and the steam
 * engines take what they are asked for. Rod drives that stand on its lid move its rods; without any they are set by hand.
 */
final class RigReactor {
    /** What one Mechanical Pump moves for each RPM of its own, kg/s. */
    private static final double PER_RPM = 5;

    final String name;
    private final Vessel vessel = new Vessel();
    private final RigPart[] drives = new RigPart[Core.BANKS];
    private final List<RigPart> motors = new ArrayList<>();
    /** kg/s if no motor is there to say, and watts that the engines ask for. */
    private double pumped = 2560, asked;
    private double flow, taken;

    private RigReactor(RigBench.Placed block, Iterable<RigPart> parts, Map<String, String> options) {
        name = block.name();
        double watts = 330, degrees = 260;
        int fuel = Core.PLACES;
        for (var o : options.entrySet()) {
            double v = Bench.number(o.getValue());
            switch (o.getKey()) {
                case "heat" -> watts = v;
                case "water" -> degrees = v;
                default -> throw new GuideException(name + " starts with heat and water, not '" + o.getKey() + "'");
            }
        }
        for (int p = 0; p < fuel; p++) {
            vessel.setFuel(p, Fuel.fresh());
        }
        vessel.settle(watts * 1e6, degrees, pumped);
        asked = watts * 1e6;
        for (RigPart p : parts) {
            if (p.device() instanceof RodDriveDevice d) {
                for (int b = 0; b < drives.length; b++) {
                    if (p.pos.equals(ReactorVesselBlock.drive(block.pos(), b))) {
                        drives[b] = p;
                        d.restore(vessel.core().out(b), vessel.core().out(b), true, 0.5);
                    }
                }
            } else if (p.state().getBlock() instanceof DcMotorBlock) {
                motors.add(p);
            }
        }
    }

    @Nullable
    static RigReactor in(RigBench.Plan plan, Iterable<RigPart> parts) {
        for (RigBench.Placed b : plan.blocks) {
            if (b.state().is(VoltaicBlocks.REACTOR_VESSEL.get())) {
                return new RigReactor(b, parts, b.options());
            }
        }
        return null;
    }

    /** Another {@code dt} seconds. */
    void tick(double dt) {
        Core core = vessel.core();
        for (int b = 0; b < drives.length; b++) {
            if (drives[b] != null) {
                core.setOut(b, ((RodDriveDevice) drives[b].device()).rod());
            }
        }
        double want = 0;
        for (RigPart m : motors) {
            want += 2 * Math.abs(m.shaftRpm()) * PER_RPM;
        }
        double hot = vessel.hot(), kg = vessel.draw((motors.isEmpty() ? pumped : want) * dt), carries = kg / dt * Steam.capacity(hot);
        taken = 0;
        if (kg > 0) {
            taken = Math.min(asked, Math.max(0, carries * (hot - HeatExchangerBlockEntity.BOILS) * (1 - Math.exp(-6 * HeatExchangerBlockEntity.HANDS_ON / carries))));
            vessel.pour(kg, hot - taken / carries);
        }
        flow = kg / dt;
        vessel.setFlow(flow);
        if (!vessel.isBreached()) {
            vessel.step(dt);
        }
    }

    double get(String key) {
        Core core = vessel.core();
        return switch (key) {
            case "heat" -> vessel.watts() / 1e6;
            case "neutrons" -> core.watts() / 1e6;
            case "afterglow" -> core.afterglow() / 1e6;
            case "steam" -> taken / 1e6;
            case "asked" -> asked / 1e6;
            case "rods" -> core.out(0) * 100;
            case "flow" -> flow;
            case "pumped" -> pumped;
            case "water" -> vessel.hot();
            case "bars" -> vessel.pressure() / 1e5;
            case "tubes" -> vessel.hottestTube();
            case "level" -> vessel.full() * 100;
            case "damage" -> vessel.damage() * 100;
            default -> throw new GuideException(name + " has no '" + key + "'");
        };
    }

    void set(String key, double v) {
        switch (key) {
            case "asked" -> asked = v * 1e6;
            case "pumped" -> pumped = v;
            case "rods" -> {
                for (int b = 0; b < drives.length; b++) {
                    vessel.core().setOut(b, v / 100);
                }
            }
            default -> throw new GuideException("nobody can set " + name + "." + key);
        }
    }

    boolean broken() {
        return vessel.isBreached() || vessel.damage() > 0;
    }

    static String unit(String key) {
        return switch (key) {
            case "heat", "neutrons", "afterglow", "steam", "asked" -> "kW";
            case "rods", "level", "damage" -> "%";
            case "flow", "pumped" -> "kg/s";
            case "water", "tubes" -> "\u00b0C";
            case "bars" -> "bar";
            default -> "";
        };
    }
}
