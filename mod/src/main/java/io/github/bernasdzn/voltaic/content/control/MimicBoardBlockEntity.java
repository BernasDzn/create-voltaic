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
package io.github.bernasdzn.voltaic.content.control;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.List;
import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** One block of a board. The one at the top left knows how large the whole is and which cabinet drives it, and is drawn for all. */
public class MimicBoardBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private static final int LOOKS = 10;

    /** Blocks across and down while this one stands for a board, else 0. */
    private int across, down;
    @Nullable
    private BlockPos cabinet;
    /** No server has told it, as in the guide: it has to look for itself. */
    private boolean untold = true;

    public MimicBoardBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    public int across() {
        look();
        return across;
    }

    public int down() {
        return down;
    }

    /** The cabinet that drives the board this block stands for, or null. */
    @Nullable
    public ControlCabinetBlockEntity cabinet() {
        look();
        return across > 0 && cabinet != null && level != null && level.isLoaded(cabinet)
            && level.getBlockEntity(cabinet) instanceof ControlCabinetBlockEntity be ? be : null;
    }

    private void look() {
        if (untold && level != null) {
            untold = false;
            if (level.isClientSide) {
                find();
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide || Math.floorMod(level.getGameTime() + worldPosition.asLong(), LOOKS) != 0) {
            return;
        }
        if (find()) {
            sendData();
        }
        if (cabinet() != null) {
            cabinet().lights(worldPosition, across * down);
        }
    }

    /** Looks what board it stands for, and what drives that; whether it is another one now. */
    private boolean find() {
        BlockState state = getBlockState();
        MimicBoardBlock.Whole w = state.getValue(MimicBoardBlock.TOP) && state.getValue(MimicBoardBlock.LEFT)
            ? MimicBoardBlock.whole(level, worldPosition, state) : null;
        if (w != null && !w.home().equals(worldPosition)) {
            w = null;
        }
        BlockPos found = w == null ? null : find(w);
        int a = w == null ? 0 : w.across(), d = w == null ? 0 : w.down();
        boolean other = a != across || d != down || !Objects.equals(found, cabinet);
        across = a;
        down = d;
        cabinet = found;
        return other;
    }

    @Nullable
    private BlockPos find(MimicBoardBlock.Whole w) {
        Direction right = MimicBoardBlock.left(getBlockState().getValue(MimicBoardBlock.FACING)).getOpposite();
        for (int y = w.down() - 1; y >= 0; y--) {
            for (int x = 0; x < w.across(); x++) {
                BlockPos at = w.home().relative(right, x).below(y);
                for (Direction side : Direction.values()) {
                    BlockPos beside = at.relative(side);
                    if (level.isLoaded(beside) && level.getBlockState(beside).getBlock() instanceof ControlCabinetBlock) {
                        return beside;
                    }
                }
            }
        }
        return null;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket && across > 0) {
            tag.putInt("Across", across);
            tag.putInt("Down", down);
            if (cabinet != null) {
                tag.putLong("Cabinet", cabinet.asLong());
            }
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        untold = !clientPacket;
        if (clientPacket) {
            across = tag.getInt("Across");
            down = tag.getInt("Down");
            cabinet = tag.contains("Cabinet") ? BlockPos.of(tag.getLong("Cabinet")) : null;
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        MimicBoardBlock.Whole w = MimicBoardBlock.whole(level, worldPosition, getBlockState());
        if (w == null) {
            OutstationBlockEntity.line(tooltip, "voltaic.goggles.mimic_board.shape", ChatFormatting.GOLD, MimicBoardBlock.MOST_ACROSS, MimicBoardBlock.MOST_DOWN);
        } else if (!(level.getBlockEntity(w.home()) instanceof MimicBoardBlockEntity home) || home.cabinet() == null) {
            OutstationBlockEntity.line(tooltip, "voltaic.goggles.mimic_board.alone", ChatFormatting.GOLD);
        } else {
            OutstationBlockEntity.line(tooltip, "voltaic.goggles.mimic_board.size", ChatFormatting.AQUA, w.across(), w.down());
        }
        return true;
    }
}
