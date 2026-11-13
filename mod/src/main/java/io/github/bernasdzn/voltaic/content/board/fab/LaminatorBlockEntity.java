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
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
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

public class LaminatorBlockEntity extends KineticBlockEntity implements FabMachine {
    /** Ticks to pass one board through at 64 RPM. */
    public static final float TICKS_PER_BOARD = 80;
    public static final float STRESS_PER_RPM = 2;
    /** Rollers at or above this bond the film everywhere. */
    public static final double GOOD_TEMP = 110;
    /** At or below this the film barely bonds at all. */
    public static final double COLD_TEMP = 60;

    static Heater newHeater() {
        // 800 W at 120 V; hollow steel rollers of 300 J/K reach working heat in about a minute
        // and would settle near 180 °C if left on; thermostat 120 °C
        return new Heater(120, 800, 300, 180, 120);
    }

    private final Heater heater = newHeater();
    private final BoardSlots slots = new BoardSlots(s -> s.is(VoltaicItems.DRILLED_BOARD.get()),
        s -> s.is(VoltaicItems.PHOTORESIST_ROLL.get()), this::changed);
    private float progress;
    /** Coldest the rollers got during this pass. */
    private double coldest = Double.MAX_VALUE;
    /** Rollers hot enough to start a pass; synced for the renderer. */
    private boolean ready;

    public LaminatorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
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
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
    }

    @Override
    public float calculateStressApplied() {
        lastStressApplied = STRESS_PER_RPM;
        return STRESS_PER_RPM;
    }

    public float progress() {
        return progress;
    }

    public boolean working() {
        return slots.hasInput() && getSpeed() != 0 && !slots.aux().isEmpty() && (progress > 0 || ready);
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide
            || !(GridBlockEntityHelper.device(this) instanceof ResistorDevice element)) {
            return;
        }
        // the rollers stay hot while there's work waiting, so a board doesn't go in cold
        heater.tick(element, slots.hasInput(), 0.05);
        // like a real laminator, it won't feed until the ready lamp is on; a pass already
        // under way carries on, so a sagging supply mid-pass is what lifts film
        ready = heater.temperature() >= GOOD_TEMP;
        if (!working()) {
            if (!slots.hasInput()) {
                progress = 0;
                coldest = Double.MAX_VALUE;
            }
        } else {
            coldest = Math.min(coldest, heater.temperature());
            progress += Math.abs(getSpeed()) / 64f / TICKS_PER_BOARD;
            if (progress >= 1) {
                float lift = (float) Math.max(0, Math.min(1, (GOOD_TEMP - coldest) / (GOOD_TEMP - COLD_TEMP)));
                slots.advance(VoltaicItems.LAMINATED_BOARD.get(), null);
                slots.setQuality(slots.quality().withFilmLift(lift));
                ItemStack roll = slots.aux();
                roll.setDamageValue(roll.getDamageValue() + 1);
                if (roll.getDamageValue() >= roll.getMaxDamage()) {
                    slots.setStackInSlot(BoardSlots.AUX, ItemStack.EMPTY);
                }
                progress = 0;
                coldest = Double.MAX_VALUE;
                level.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8f, 0.8f);
            }
        }
        if (level.getGameTime() % 10 == 0) {
            sendData();
        }
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("Slots", slots.write(registries));
        tag.putFloat("Progress", progress);
        tag.putDouble("Coldest", coldest);
        tag.putBoolean("Ready", ready);
        heater.write(tag);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        slots.read(registries, tag.getCompound("Slots"));
        progress = tag.getFloat("Progress");
        coldest = tag.contains("Coldest") ? tag.getDouble("Coldest") : Double.MAX_VALUE;
        ready = tag.getBoolean("Ready");
        heater.read(tag);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        FabTooltips.status(tooltip, slots, slots.aux().isEmpty() ? "voltaic.fab.need_film"
            : getSpeed() == 0 ? "voltaic.goggles.not_turning"
            : !working() ? "voltaic.fab.warming_up" : null);
        heater.addTooltip(tooltip);
        return true;
    }
}
