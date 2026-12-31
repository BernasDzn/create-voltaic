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
package io.github.bernasdzn.voltaic.content.board.fab;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.board.DesignItem;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class CncRouterBlockEntity extends KineticBlockEntity implements FabMachine {
    private final ReadingNews news = new ReadingNews(this, 5);
    /** Ticks per hole at 64 RPM. */
    public static final float TICKS_PER_HOLE = 5;
    public static final float STRESS_PER_RPM = 4;

    private final BoardSlots slots = new BoardSlots(s -> s.is(VoltaicItems.BLANK_CIRCUIT_CARD.get())
            || s.is(VoltaicItems.DOUBLE_SIDED_LAMINATE.get()) || s.is(VoltaicItems.MULTILAYER_BLANK.get()),
        s -> s.is(VoltaicItems.PHOTOMASK.get()) && DesignItem.design(s) != null,
        this::changed);
    /** Holes drilled into the board in the slot so far. */
    private final DesignCache mask = new DesignCache();
    private float drilled;
    private int holes;

    public CncRouterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public BoardSlots slots() {
        return slots;
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            sendData();
        }
    }

    @Override
    public float calculateStressApplied() {
        lastStressApplied = STRESS_PER_RPM;
        return STRESS_PER_RPM;
    }

    /** Fraction of the current board's holes drilled, for the renderer. */
    public float progress() {
        return holes == 0 ? 0 : Math.min(1, drilled / holes);
    }

    public boolean working() {
        BoardDesign d = program();
        return slots.hasInput() && getSpeed() != 0 && d != null && !d.isDie() && Layering.stockFor(slots.board(), d);
    }

    /** The mask's design, if it can be made at all. */
    private BoardDesign program() {
        return mask.soundOf(slots.aux());
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) {
            return;
        }
        if (!working()) {
            if (!slots.hasInput() && drilled != 0) {
                drilled = 0;
            }
            return;
        }
        BoardDesign design = program();
        holes = Math.max(1, BoardSlots.holes(design));
        int before = (int) drilled;
        drilled += Math.abs(getSpeed()) / 64f / TICKS_PER_HOLE;
        if ((int) drilled != before) {
            level.playSound(null, worldPosition, SoundEvents.UI_STONECUTTER_TAKE_RESULT, SoundSource.BLOCKS, 0.25f,
                1.6f + level.random.nextFloat() * 0.3f);
        }
        if (drilled >= holes) {
            drilled = 0;
            // a layered board's holes join nothing until they are plated through
            slots.advance(design.layers() > 1 ? VoltaicItems.DRILLED_PANEL.get() : VoltaicItems.DRILLED_BOARD.get(),
                design);
        } else if (news.due()) {
            sendData();
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("Slots", slots.write(registries));
        tag.putFloat("Drilled", drilled);
        tag.putInt("Holes", holes);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        slots.read(registries, tag.getCompound("Slots"));
        drilled = tag.getFloat("Drilled");
        holes = tag.getInt("Holes");
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        FabTooltips.status(tooltip, slots, slots.aux().isEmpty() ? "voltaic.fab.need_mask"
            : DesignItem.design(slots.aux()) != null && program() == null ? "voltaic.fab.mask_unsound"
            : !Layering.stockFor(slots.board(), program()) ? "voltaic.fab.wrong_stock"
            : getSpeed() == 0 ? "voltaic.goggles.not_turning" : null);
        if (working()) {
            tooltip.add(FabTooltips.line(Component.translatable("voltaic.fab.drilling",
                (int) drilled, holes).withStyle(ChatFormatting.GRAY)));
        }
        return true;
    }

}
