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
package io.github.bernasdzn.voltaic.content.scope;

import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Terminal;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Finds block terminals for the probe and maps them onto solver terminals. */
public final class ProbeTargets {
    private ProbeTargets() {}

    /** A clicked terminal: the block (resolved through multiblock frames) and its terminal number. */
    public record Target(BlockPos pos, int term) {}

    /** The terminal the player clicked on an electrical block, or null. */
    @Nullable
    public static Target targetAt(Level level, BlockPos clicked, Vec3 hit) {
        BlockPos pos = MachineFrameBlock.resolve(level, clicked);
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ElectricalBlock eb)) {
            return null;
        }
        // TODO(single-wire): use eb.terminalAt once per-terminal wiring lands
        int port = eb.portAt(state, pos, hit);
        Vec3 local = hit.subtract(Vec3.atLowerCornerOf(pos));
        Vec3 anchor = eb.portAnchor(state, port);
        // until each pole has its own post, the half of the block nearer the anchor is +
        boolean negative = local.y < anchor.y - 0.15;
        return new Target(pos, port * 2 + (negative ? 1 : 0));
    }

    /** The solver terminal behind a block terminal, or null if the block has no device. */
    @Nullable
    public static Terminal solverTerminal(ServerLevel level, LevelGrid grid, BlockPos pos, int term) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ElectricalBlock eb)) {
            return null;
        }
        int port = term / 2;
        Device device = grid.device(pos);
        int start = eb.auxPortStart(state);
        if (start >= 0 && port >= start) {
            device = grid.auxDevice(pos);
            port -= start;
        }
        if (device == null || port >= device.portCount()) {
            return null;
        }
        return new Terminal(device.id(), term % 2 == 0 ? device.positiveTerminal(port) : device.negativeTerminal(port));
    }

    /**
     * A terminal's name for labels, stored as "description id TAB suffix" so each client
     * shows it in its own language: "Incandescent Lamp +", "Power Transformer 2 −".
     */
    public static String label(Level level, BlockPos pos, int term) {
        BlockState state = level.getBlockState(pos);
        int ports = 1;
        if (state.getBlock() instanceof ElectricalBlock && level instanceof ServerLevel sl) {
            Device d = LevelGrid.get(sl).device(pos);
            ports = d == null ? 1 : d.portCount();
            Device aux = LevelGrid.get(sl).auxDevice(pos);
            if (aux != null) {
                ports += aux.portCount();
            }
        }
        String suffix = (ports > 1 ? " " + (term / 2 + 1) : "") + (term % 2 == 0 ? " +" : " \u2212");
        return state.getBlock().getDescriptionId() + "\t" + suffix;
    }

    /** Turns a {@link #label} back into text. */
    public static MutableComponent text(String label) {
        int tab = label.indexOf('\t');
        if (tab < 0) {
            return Component.literal(label);
        }
        return Component.translatable(label.substring(0, tab)).append(label.substring(tab + 1));
    }
}
