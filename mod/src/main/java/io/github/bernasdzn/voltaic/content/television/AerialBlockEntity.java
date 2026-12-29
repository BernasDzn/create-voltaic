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
package io.github.bernasdzn.voltaic.content.television;

import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.solver.television.Propagation;
import io.github.bernasdzn.voltaic.solver.television.SignalDevice;
import io.github.bernasdzn.voltaic.util.Placement;
import java.util.Arrays;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Where an aerial stands: how high over the land around it, and what is over it. */
public class AerialBlockEntity extends TelevisionBlockEntity {
    /** How often it is looked over, ticks; and how far around it the land counts, blocks. */
    private static final int INTERVAL = 40, AROUND = 10;

    private int ground = Integer.MIN_VALUE, cover;

    public AerialBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    protected SignalDevice signals() {
        return GridBlockEntityHelper.device(this) instanceof SignalDevice s ? s : null;
    }

    @Override
    public void tick() {
        if (level instanceof ServerLevel server && (ground == Integer.MIN_VALUE || (server.getGameTime() + worldPosition.hashCode()) % INTERVAL == 0)) {
            look(server);
        }
        super.tick();
    }

    private void look(ServerLevel level) {
        int[] heights = new int[8];
        for (int k = 0; k < 8; k++) {
            double a = Math.PI * k / 4;
            BlockPos p = worldPosition.offset((int) Math.round(AROUND * Math.cos(a)), 0, (int) Math.round(AROUND * Math.sin(a)));
            heights[k] = level.isLoaded(p) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()) : worldPosition.getY();
        }
        Arrays.sort(heights);
        ground = heights[2]; // not the house it stands on, nor the pond beside
        cover = 0;
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, worldPosition.getX(), worldPosition.getZ());
        BlockPos.MutableBlockPos p = worldPosition.mutable();
        for (int y = worldPosition.getY() + 1; y < top && cover < 60; y++) {
            if (level.getBlockState(p.setY(y)).isSolid()) {
                cover++;
            }
        }
    }

    Propagation.Aerial aerial() {
        Direction d = getBlockState().getValue(Placement.HORIZONTAL_FACING);
        return new Propagation.Aerial(worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5,
            ground == Integer.MIN_VALUE ? worldPosition.getY() : ground, cover, d.getStepX(), d.getStepZ());
    }

    /** How high it stands over the land, blocks. */
    public int height() {
        return worldPosition.getY() + 1 - ground;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putInt("Ground", ground);
            tag.putInt("Cover", cover);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            ground = tag.getInt("Ground");
            cover = tag.getInt("Cover");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        line(tooltip, Component.translatable("voltaic.television.height", height()), height() < 6 ? ChatFormatting.GOLD : ChatFormatting.GREEN);
        line(tooltip, Component.translatable("voltaic.television.points", Component.translatable("voltaic.direction."
            + getBlockState().getValue(Placement.HORIZONTAL_FACING).getName())), ChatFormatting.GRAY);
        if (cover > 0) {
            line(tooltip, Component.translatable("voltaic.television.covered", cover), ChatFormatting.RED);
        }
        return true;
    }
}
