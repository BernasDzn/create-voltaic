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
package io.github.bernasdzn.voltaic.content.railway;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import io.github.bernasdzn.voltaic.content.wire.WireConnectorBlockEntity;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Tells whoever wears goggles whether the bond has a rail, and what comes back through it. */
public class RailBondBlockEntity extends WireConnectorBlockEntity implements IHaveGoggleInformation {
    private static final int LOOK = 10;
    private boolean clamped;
    private float amps;

    public RailBondBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void initialize() {
        super.initialize();
        if (level instanceof ServerLevel server) {
            LevelGrid.get(server).rails().look();
        }
    }

    @Override
    public void remove() {
        super.remove();
        if (level instanceof ServerLevel server) {
            LevelGrid.get(server).rails().look();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server) || (server.getGameTime() + worldPosition.hashCode()) % LOOK != 0) {
            return;
        }
        LevelGrid grid = LevelGrid.get(server);
        double in = 0;
        for (var c : grid.cablesAt(worldPosition)) {
            in += c.a() == worldPosition.asLong() ? c.wire().current() : -c.wire().current();
        }
        boolean now = grid.rails().isClamped(worldPosition);
        if (now != clamped || Math.abs(in - amps) > Math.max(0.5, 0.05 * Math.abs(amps))) {
            clamped = now;
            amps = (float) in;
            sendData();
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putBoolean("Clamped", clamped);
            tag.putFloat("Amps", amps);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            clamped = tag.getBoolean("Clamped");
            amps = tag.getFloat("Amps");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable(clamped ? "voltaic.goggles.bond_on" : "voltaic.goggles.bond_off")
            .withStyle(clamped ? ChatFormatting.GRAY : ChatFormatting.GOLD)));
        if (clamped) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.bond_current",
                String.format(Locale.ROOT, "%.0f", Math.abs(amps))).withStyle(ChatFormatting.AQUA)));
        }
        return true;
    }
}
