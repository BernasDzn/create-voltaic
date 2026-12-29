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
package io.github.bernasdzn.voltaic.content.repair;

import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.content.board.BoardSurroundings;
import io.github.bernasdzn.voltaic.content.wire.WireSpoolItem;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.grid.WireGeometry;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.FuseDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.RelayLink;
import io.github.bernasdzn.voltaic.solver.grid.device.ThermopileDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TwoTerminalDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.Nullable;

/** The machine of a {@link RepairJob} where it stands: finds its blocks from the order's place, breaks them, reads them. */
public record RepairSite(ServerLevel level, RepairJob job, BlockPos order, Rotation turned) {
    /** A terminal of one of its blocks. */
    public record End(BlockPos pos, int term) {}

    /** A conductor that has parted inside its insulation, ohms. */
    public static final double PARTED = 5e7;

    /** @param facing which way the order faces here */
    public static RepairSite of(ServerLevel level, RepairJob job, BlockPos order, net.minecraft.core.Direction facing) {
        Rotation turned = Rotation.NONE;
        for (Rotation r : Rotation.values()) {
            if (r.rotate(job.facing()) == facing) {
                turned = r;
            }
        }
        return new RepairSite(level, job, order, turned);
    }

    public BlockPos pos(String part) {
        RepairJob.Part p = job.parts().get(part);
        if (p == null) {
            throw new IllegalArgumentException("no part " + part);
        }
        return order.offset(StructureTemplate.transform(p.at(), Mirror.NONE, turned, BlockPos.ZERO));
    }

    /** An end by its name, {@code part.terminal}. */
    public End end(String name) {
        int dot = name.indexOf('.');
        String part = name.substring(0, dot);
        BlockPos pos = pos(part);
        Integer term = job.parts().get(part).ends().get(name.substring(dot + 1));
        if (term == null) {
            throw new IllegalArgumentException("no terminal " + name);
        }
        return new End(pos, term);
    }

    @Nullable
    public CableLink wire(List<String> ends) {
        End a = end(ends.get(0)), b = end(ends.get(1));
        return LevelGrid.get(level).findCable(a.pos, a.term, b.pos, b.term);
    }

    public boolean isLoaded() {
        return job.parts().keySet().stream().allMatch(p -> level.isLoaded(pos(p)));
    }

    /** Whether all of it is there and wired. */
    public boolean isWhole() {
        LevelGrid grid = LevelGrid.get(level);
        for (String p : job.parts().keySet()) {
            BlockPos at = pos(p);
            if (level.getBlockState(at).getBlock() instanceof ElectricalBlock && grid.device(at) == null) {
                return false;
            }
        }
        return job.wires().stream().allMatch(w -> wire(w) != null);
    }

    /** A number that changes with the wires on the machine and with what is in its parts, but not with what it does. */
    public int layout() {
        LevelGrid grid = LevelGrid.get(level);
        int all = 0;
        for (String p : job.parts().keySet()) {
            BlockPos at = pos(p);
            BlockState state = level.getBlockState(at);
            int here = state.getBlock().hashCode();
            for (Property<?> q : state.getProperties()) {
                if (q.getName().equals("bulb") || q.getName().equals("blown")) {
                    here = 31 * here + state.getValue(q).hashCode();
                }
            }
            for (CableLink c : grid.cablesAt(at)) { // (in no order)
                here += java.util.Objects.hash(c.a(), c.termA(), c.b(), c.termB(), System.identityHashCode(c.wire()));
            }
            if (level.getBlockEntity(at) instanceof CircuitBoardBlockEntity board) {
                for (int i = 0; board.design() != null && i < board.design().parts().size(); i++) {
                    here = 31 * here + (board.partFailed(i) ? 1 : 0);
                }
            }
            all = 31 * all + here;
        }
        return all;
    }

    // ---- breaking it -----------------------------------------------------------------------------

    /** Does to the machine all that makes up a fault. False if some of it couldn't be done. */
    public boolean apply(RepairJob.Fault fault) {
        boolean all = true;
        for (RepairJob.Act a : fault.acts()) {
            all &= act(a);
        }
        return all;
    }

    private boolean act(RepairJob.Act a) {
        LevelGrid grid = LevelGrid.get(level);
        switch (a.what()) {
            // a wire that looks sound: a bad joint of so many ohms, or parted inside
            case "corrode", "part" -> {
                CableLink wire = wire(a.on());
                if (wire == null) {
                    return false;
                }
                grid.spoil(wire, a.what().equals("part") ? PARTED : a.amount());
                return true;
            }
            // a wire that is gone, and one that somebody has put in the wrong place
            case "cut" -> {
                CableLink wire = wire(a.on());
                if (wire == null) {
                    return false;
                }
                grid.disconnect(wire);
                return true;
            }
            case "join" -> {
                return join(a.on(), a.state().getOrDefault("gauge", "LIGHT"));
            }
            default -> {}
        }
        BlockPos pos = pos(a.on().get(0));
        BlockState state = level.getBlockState(pos);
        Device device = grid.device(pos);
        switch (a.what()) {
            case "blow" -> {
                if (!(device instanceof FuseDevice fuse)) {
                    return false;
                }
                fuse.restore(0, true);
            }
            case "burn" -> {
                if (!(device instanceof LampDevice lamp)) {
                    return false;
                }
                lamp.burnOut();
            }
            case "weld" -> {
                if (!(device instanceof RelayLink.Coil coil)) {
                    return false;
                }
                coil.link().contact().restore(true, 0);
            }
            // a thermopile whose fire has been out for long
            case "chill" -> {
                if (!(device instanceof ThermopileDevice pile)) {
                    return false;
                }
                double air = BoardSurroundings.ambientAir(level, pos);
                pile.restore(air, air, pile.wear());
            }
            // a battery's charge, water, sulphate or wear, from 0 to 1
            case "charge", "water", "sulphate", "wear" -> {
                if (!(device instanceof BatteryDevice battery)) {
                    return false;
                }
                var s = battery.state();
                if (a.what().equals("charge")) {
                    battery.setStateOfCharge(a.amount());
                } else {
                    s.setCondition(a.what().equals("sulphate") ? a.amount() : s.sulphate(), a.what().equals("wear") ? a.amount() : s.wear(),
                        a.what().equals("water") ? a.amount() : s.water());
                }
                battery.stateChanged();
            }
            case "fail" -> {
                return level.getBlockEntity(pos) instanceof CircuitBoardBlockEntity board && board.failPart((int) a.amount());
            }
            case "remove" -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            case "state" -> {
                BlockState changed = state;
                for (Map.Entry<String, String> e : a.state().entrySet()) {
                    changed = with(changed, e.getKey(), e.getValue());
                }
                if (state.getBlock() instanceof io.github.bernasdzn.voltaic.content.lamp.LampBlock lamp) {
                    // (its bulb is part of its device)
                    lamp.fit(level, pos, state, changed.getValue(io.github.bernasdzn.voltaic.content.lamp.LampBlock.BULB), 0);
                } else {
                    level.setBlock(pos, changed, Block.UPDATE_ALL);
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Strings a wire between two ends, as with a spool. */
    public boolean join(List<String> ends, String gauge) {
        End a = end(ends.get(0)), b = end(ends.get(1));
        double length = WireSpoolItem.cableLength(WireGeometry.anchor(level, a.pos, a.term), WireGeometry.anchor(level, b.pos, b.term));
        LevelGrid grid = LevelGrid.get(level);
        if (grid.device(a.pos) == null || grid.device(b.pos) == null || grid.findCable(a.pos, a.term, b.pos, b.term) != null) {
            return false;
        }
        grid.connect(a.pos, a.term, b.pos, b.term, Wire.Gauge.valueOf(gauge), length);
        return true;
    }

    private static <T extends Comparable<T>> BlockState with(BlockState state, String name, String value) {
        @SuppressWarnings("unchecked")
        Property<T> p = (Property<T>) state.getBlock().getStateDefinition().getProperty(name);
        Optional<T> v = p == null ? Optional.empty() : p.getValue(value);
        return v.isPresent() ? state.setValue(p, v.get()) : state;
    }

    // ---- reading it ------------------------------------------------------------------------------

    /** What a check looks at, NaN if the block isn't there any more. */
    public double read(RepairJob.Check c) {
        BlockPos pos = pos(c.part());
        Device device = LevelGrid.get(level).device(pos);
        return switch (c.read()) {
            // of a lamp, 1 at its rated voltage
            case "light" -> device instanceof LampDevice lamp ? lamp.isBurnt() ? 0 : lamp.brightness() : Double.NaN;
            case "rpm" -> device instanceof WoundDcMachineDevice m ? Math.abs(m.rpm())
                : level.getBlockEntity(pos) instanceof KineticBlockEntity k ? Math.abs(k.getSpeed()) : Double.NaN;
            case "amps" -> device instanceof TwoTerminalDevice<?> two ? Math.abs(two.current()) : Double.NaN;
            case "volts" -> device instanceof TwoTerminalDevice<?> two ? two.voltage() : Double.NaN;
            // into a battery
            case "charging" -> device instanceof BatteryDevice b ? -b.current() : Double.NaN;
            // what a part of a board shows: a buzzer's sound, an LED's light
            case "shows" -> level.getBlockEntity(pos) instanceof CircuitBoardBlockEntity b
                ? b.partFailed(c.index()) ? 0 : b.indicator(c.index(), 0) : Double.NaN;
            default -> Double.NaN;
        };
    }

    public boolean holds(RepairJob.Check c) {
        double v = read(c);
        return v >= c.min() && v <= c.max(); // (never for NaN)
    }
}
