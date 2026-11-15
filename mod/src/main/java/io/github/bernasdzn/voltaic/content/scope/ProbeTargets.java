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
        int term = eb.terminalAt(level, state, pos, hit);
        if (term < 0 || term >= eb.terminalCount(level, pos, state) || !eb.hasTerminal(level, pos, state, term)) {
            return null;
        }
        return new Target(pos, term);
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
     * A terminal's name for labels, stored as "description id TAB name" (the name is a
     * translation key when it starts with "voltaic.") so each client shows it in its own
     * language: "Incandescent Lamp +", "Power Transformer 2 −", "Fuse Box line".
     */
    public static String label(Level level, BlockPos pos, int term) {
        BlockState state = level.getBlockState(pos);
        String name;
        String custom = state.getBlock() instanceof ElectricalBlock eb0 ? eb0.terminalLabel(level, pos, state, term) : null;
        if (custom != null) {
            name = custom;
        } else if (state.getBlock() instanceof ElectricalBlock eb && eb.inlineTerminal(level, pos, state, term)) {
            name = term / 2 == 0 ? "voltaic.wire.terminal.line" : "voltaic.wire.terminal.load";
        } else {
            int ports = state.getBlock() instanceof ElectricalBlock eb ? eb.portCount(level, pos, state) : 1;
            name = (ports > 1 ? (term / 2 + 1) + " " : "") + (term % 2 == 0 ? "+" : "\u2212");
        }
        return state.getBlock().getDescriptionId() + "\t" + name;
    }

    /** Turns a {@link #label} back into text. */
    public static MutableComponent text(String label) {
        int tab = label.indexOf('\t');
        if (tab < 0) {
            return Component.literal(label);
        }
        String name = label.substring(tab + 1);
        return Component.translatable(label.substring(0, tab)).append(" ")
            .append(name.startsWith("voltaic.") ? Component.translatable(name) : Component.literal(name));
    }
}
