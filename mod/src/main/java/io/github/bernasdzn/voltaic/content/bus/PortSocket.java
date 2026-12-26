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

package io.github.bernasdzn.voltaic.content.bus;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import io.github.bernasdzn.voltaic.grid.BusBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.board.BusPort;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/** What the block entities of the ports have in common: the port on the bus that a block stands for, while there is one. */
final class PortSocket<P extends BusPort> {
    private static final int LOOK_TICKS = 10;

    private final SmartBlockEntity of;
    private final Class<P> kind;
    /** Whether the port is on a bus. Synced. */
    private boolean onBus;

    PortSocket(SmartBlockEntity of, Class<P> kind) {
        this.of = of;
        this.kind = kind;
    }

    /** Server: the port, or null while it is on no bus. */
    @Nullable
    P port() {
        return of.getLevel() instanceof ServerLevel server && LevelGrid.get(server).buses().fitting(of.getBlockPos()) instanceof BusPort p
            && kind.isInstance(p) ? kind.cast(p) : null;
    }

    void initialize() {
        if (of.getLevel() instanceof ServerLevel && port() == null) {
            BusBlock.changed(of.getLevel(), of.getBlockPos());
        }
    }

    /** Whether it is time for the players to hear how things stand; {@code news} if there is anything besides the bus. */
    void tick(boolean news) {
        if (of.getLevel() instanceof ServerLevel server && server.getGameTime() % LOOK_TICKS == 0) {
            boolean now = port() != null;
            if (now != onBus || news) {
                onBus = now;
                of.notifyUpdate(); // (saved with its chunk too: when the world is loaded again it says what it said)
            }
        }
    }

    void write(CompoundTag tag) {
        tag.putBoolean("OnBus", onBus);
    }

    void read(CompoundTag tag) {
        onBus = tag.getBoolean("OnBus");
    }

    /** The first lines under the goggles: its name, and whether it does anything. */
    boolean addToTooltip(List<Component> tooltip) {
        tooltip.add(Component.literal("    ").append(of.getBlockState().getBlock().getName()));
        if (!onBus) {
            line(tooltip, Component.translatable("voltaic.goggles.port_off").withStyle(ChatFormatting.GOLD));
        }
        return true;
    }

    static void line(List<Component> tooltip, MutableComponent text) {
        tooltip.add(Component.literal("     ").append(text));
    }
}
