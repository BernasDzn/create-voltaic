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
import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.VoltaicItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class ScreenPrinterBlockEntity extends KineticBlockEntity implements FabMachine {
    /** Ticks per print at 64 RPM: screen down, one squeegee stroke, screen up. */
    public static final float TICKS_PER_PRINT = 60;
    public static final float STRESS_PER_RPM = 4;

    private final BoardSlots slots = new BoardSlots(ScreenPrinterBlockEntity::printable,
        s -> s.is(VoltaicItems.GREEN_MASK_INK.get()) || s.is(VoltaicItems.WHITE_LEGEND_INK.get()), this::changed)
        .pending(this::toDo);
    private float progress;

    public ScreenPrinterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** Bare boards take the mask; masked boards without a legend take the legend. */
    static boolean printable(ItemStack s) {
        return s.is(VoltaicItems.BARE_BOARD.get()) || s.is(VoltaicItems.MASKED_BOARD.get()) && !hasLegend(s);
    }

    public static boolean hasLegend(ItemStack s) {
        return Boolean.TRUE.equals(s.get(VoltaicDataComponents.LEGEND.get()));
    }

    /** Whether the ink loaded now has something to print on this board. */
    private boolean toDo(ItemStack s) {
        ItemStack ink = slots == null ? ItemStack.EMPTY : slots.aux();
        if (ink.is(VoltaicItems.WHITE_LEGEND_INK.get())) {
            return s.is(VoltaicItems.MASKED_BOARD.get()) && !hasLegend(s);
        }
        // with mask ink (or none yet) only a bare board is waiting
        return s.is(VoltaicItems.BARE_BOARD.get());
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

    @Override
    public float progress() {
        return progress;
    }

    @Override
    public boolean working() {
        return slots.hasInput() && !slots.aux().isEmpty() && getSpeed() != 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) {
            return;
        }
        if (!working()) {
            if (!slots.hasInput()) {
                progress = 0;
            }
            return;
        }
        progress += Math.abs(getSpeed()) / 64f / TICKS_PER_PRINT;
        if (progress >= 1) {
            progress = 0;
            ItemStack ink = slots.aux();
            if (ink.is(VoltaicItems.GREEN_MASK_INK.get())) {
                slots.advance(VoltaicItems.MASKED_BOARD.get(), null);
            } else {
                slots.board().set(VoltaicDataComponents.LEGEND.get(), true);
            }
            ink.setDamageValue(ink.getDamageValue() + 1);
            if (ink.getDamageValue() >= ink.getMaxDamage()) {
                slots.setStackInSlot(BoardSlots.AUX, ItemStack.EMPTY);
            }
            level.playSound(null, worldPosition, SoundEvents.SLIME_BLOCK_STEP, SoundSource.BLOCKS, 0.5f, 1.4f);
            changed();
        } else if (level.getGameTime() % 5 == 0) {
            sendData();
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("Slots", slots.write(registries));
        tag.putFloat("Progress", progress);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        slots.read(registries, tag.getCompound("Slots"));
        progress = tag.getFloat("Progress");
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        FabTooltips.status(tooltip, slots, slots.aux().isEmpty() ? "voltaic.fab.need_ink"
            : getSpeed() == 0 ? "voltaic.goggles.not_turning" : null);
        return true;
    }
}
