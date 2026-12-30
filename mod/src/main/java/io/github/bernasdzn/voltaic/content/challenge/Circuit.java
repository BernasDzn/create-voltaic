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

import io.github.bernasdzn.voltaic.content.alternator.AlternatorBlock;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.content.dynamo.DynamoBlock;
import io.github.bernasdzn.voltaic.content.dynamo.StationDynamoBlock;
import io.github.bernasdzn.voltaic.content.switches.KnifeSwitchBlock;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.CurrentSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarPanelDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ThermopileDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ThreePhaseSourceDevice;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Everything that wires join: the blocks, whatever goes on between their terminals inside, and the wires. So the two
 * sides of a transformer or a relay are one circuit here, and one with its switch open still is.
 */
final class Circuit {
    /** A block of it. What stands there is looked up afresh each time: a bulb changes its lamp's device. */
    record Part(ServerLevel level, LevelGrid grid, BlockPos pos) {
        BlockState state() {
            return level.getBlockState(pos);
        }

        @Nullable
        Device device() {
            return grid.device(pos);
        }

        @Nullable
        BlockEntity entity() {
            return level.getBlockEntity(pos);
        }
    }

    /** Something that can be bright or dark: a lamp, or an LED or bulb on a board. */
    record Light(BlockPos pos, int part, double shine) {
        /** What it is known by. */
        List<Object> key() {
            return List.of(pos, part);
        }

        boolean on() {
            return shine >= 0.2;
        }

        boolean off() {
            return shine < 0.05;
        }
    }

    /** Lamps at 94 % of their voltage and more. */
    static final double BRIGHT = 0.8;

    final List<Part> parts = new ArrayList<>();
    final List<CableLink> wires = new ArrayList<>();
    /** The lowest position in it: what it is known by. */
    long key = Long.MAX_VALUE;
    /** How far the nearest of it is from the player, squared. */
    double distance = Double.MAX_VALUE;

    /** Its blocks that have a device of this kind. */
    List<Part> with(Class<? extends Device> type) {
        return parts.stream().filter(p -> type.isInstance(p.device())).toList();
    }

    List<Part> sources() {
        return parts.stream().filter(p -> isSource(p.state(), p.device())).toList();
    }

    static boolean isSource(BlockState state, @Nullable Device d) {
        return isGenerator(state) || d instanceof BatteryDevice || d instanceof ThermopileDevice || d instanceof SolarPanelDevice || d instanceof SignalSourceDevice
            || d instanceof ThreePhaseSourceDevice || d instanceof CurrentSourceDevice;
    }

    static boolean isGenerator(BlockState s) {
        return s.getBlock() instanceof DynamoBlock || s.getBlock() instanceof StationDynamoBlock || s.getBlock() instanceof AlternatorBlock;
    }

    /** Volts across a device's first port, however they come, never negative. */
    static double volts(@Nullable Device d) {
        Network n = d == null ? null : d.network();
        return n == null ? 0 : Math.abs(n.voltageBetween(d, d.positiveTerminal(0), d.negativeTerminal(0)));
    }

    /** The most any of its sources gives. */
    double sourceVolts() {
        return sources().stream().mapToDouble(p -> volts(p.device())).max().orElse(0);
    }

    static double shine(@Nullable Device d) {
        return d instanceof LampDevice lamp && !lamp.isBurnt() ? lamp.brightness() : 0;
    }

    static boolean lit(@Nullable Device d) {
        return shine(d) >= BRIGHT;
    }

    List<Part> lamps() {
        return with(LampDevice.class);
    }

    List<Part> switches() {
        return parts.stream().filter(p -> p.state().getBlock() instanceof KnifeSwitchBlock).toList();
    }

    static boolean isClosed(Part knifeSwitch) {
        BlockState s = knifeSwitch.state();
        return s.hasProperty(KnifeSwitchBlock.OPEN) && !s.getValue(KnifeSwitchBlock.OPEN);
    }

    List<CircuitBoardBlockEntity> boards() {
        List<CircuitBoardBlockEntity> out = new ArrayList<>();
        for (Part p : parts) {
            if (p.entity() instanceof CircuitBoardBlockEntity b && b.design() != null) {
                out.add(b);
            }
        }
        return out;
    }

    /** The lights on a board that work. */
    static List<Light> lights(CircuitBoardBlockEntity board) {
        List<Light> out = new ArrayList<>();
        List<BoardDesign.Part> on = board.design().parts();
        for (int i = 0; i < on.size(); i++) {
            Kind k = on.get(i).kind();
            if ((k == Kind.LED || k == Kind.BULB || k == Kind.NEON) && !board.partFailed(i)) {
                out.add(new Light(board.getBlockPos(), i, Math.max(board.indicator(i, 0), board.indicator(i, 1))));
            } else if (k == Kind.RGB_LED && !board.partFailed(i)) {
                out.add(new Light(board.getBlockPos(), i, board.packedIndicator(i) != 0 ? 1 : 0));
            }
        }
        return out;
    }

    /** The most lights looked at in one circuit: a computer has thousands. */
    private static final int MOST_LIGHTS = 200;

    List<Light> lights() {
        List<Light> out = new ArrayList<>();
        lamps().forEach(p -> out.add(new Light(p.pos, -1, shine(p.device()))));
        for (CircuitBoardBlockEntity b : boards()) {
            if (out.size() > MOST_LIGHTS) {
                break;
            }
            out.addAll(lights(b));
        }
        return out;
    }

    /** A number that changes when a hand (or redstone) works something in it: a switch, a knob, a button. */
    int hands() {
        int all = 1;
        for (Part p : parts) {
            BlockState s = p.state();
            if (s.getBlock() instanceof KnifeSwitchBlock) {
                all = 31 * all + (s.getValue(KnifeSwitchBlock.OPEN) ? 1 : 2);
            }
            if (p.entity() instanceof CircuitBoardBlockEntity b && b.design() != null) {
                for (int i = 0; i < b.design().parts().size(); i++) {
                    all = 31 * all + Double.hashCode(b.control(i));
                }
                all = 31 * all + (p.level.hasNeighborSignal(p.pos) ? 1 : 2);
            }
        }
        return all;
    }
}
