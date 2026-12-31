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

import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.board.DesignItem;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class UvExposureBlockEntity extends SmartBlockEntity implements FabMachine, IHaveGoggleInformation, Readout {
    private final ReadingNews news = new ReadingNews(this, 10);
    public static final double RATED_VOLTS = 120;
    public static final double RATED_WATTS = 400;
    /** Below this fraction of the rated voltage the arc doesn't strike. */
    public static final double STRIKE_FRACTION = 0.7;
    /** Lamp energy (J) the film needs: 8 s at full power. */
    public static final double DOSE = 3200;

    private final BoardSlots slots = new BoardSlots(s -> s.is(VoltaicItems.LAMINATED_BOARD.get())
            || s.is(VoltaicItems.LAMINATED_CORE.get()) || s.is(VoltaicItems.COATED_WAFER.get()),
        s -> s.is(VoltaicItems.PHOTOMASK.get()) && DesignItem.design(s) != null, this::changed);
    private final DesignCache boardDesign = new DesignCache();
    private final DesignCache maskDesign = new DesignCache();
    private double dose;
    private float voltage;
    private float power;

    public UvExposureBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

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

    /** Whether the mask in the slot is this board's artwork; null if there's nothing to compare. */
    @Nullable
    private Boolean maskMatches() {
        BoardDesign board = boardDesign.of(slots.board());
        BoardDesign mask = maskDesign.of(slots.aux());
        if (mask != null && slots.board().is(VoltaicItems.COATED_WAFER.get())) {
            return mask.isDie(); // the wafer takes its circuit from the mask, over and over across it
        }
        if (mask != null && slots.board().is(VoltaicItems.LAMINATED_CORE.get())) {
            // an inner core takes its inner layers from any 4-layer mask, and its design from it
            return !mask.isDie() && mask.layers() == BoardDesign.MAX_LAYERS;
        }
        if (board == null || mask == null) {
            return null;
        }
        return !mask.isDie() && board.layers() == mask.layers() && board.parts().equals(mask.parts())
            && board.pins().equals(mask.pins());
    }

    public boolean working() {
        return slots.hasInput() && Boolean.TRUE.equals(maskMatches());
    }

    public float progress() {
        return (float) Math.min(1, dose / DOSE);
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide
            || !(GridBlockEntityHelper.device(this) instanceof ResistorDevice lamp)) {
            return;
        }
        boolean working = working();
        voltage = (float) lamp.voltage();
        power = (float) Math.max(0, lamp.power());
        boolean struck = working && voltage >= STRIKE_FRACTION * RATED_VOLTS;
        if (struck) {
            dose += power * 0.05;
        }
        if (!slots.hasInput()) {
            dose = 0;
        }
        if (working && dose >= DOSE) {
            dose = 0;
            if (slots.board().is(VoltaicItems.LAMINATED_CORE.get())) {
                slots.advance(VoltaicItems.EXPOSED_CORE.get(), DesignItem.design(slots.aux()));
            } else if (slots.board().is(VoltaicItems.COATED_WAFER.get())) {
                slots.advance(VoltaicItems.EXPOSED_WAFER.get(), DesignItem.design(slots.aux()));
            } else {
                slots.advance(VoltaicItems.EXPOSED_BOARD.get(), null);
            }
            working = false;
            struck = false;
            level.playSound(null, worldPosition, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 0.6f, 1.2f);
        }
        double r = working ? RATED_VOLTS * RATED_VOLTS / RATED_WATTS : Heater.OFF;
        if (lamp.resistance() != r) {
            lamp.setResistance(r);
        }
        BlockState state = getBlockState();
        BlockState next = state.setValue(UvExposureBlock.OPEN, !working).setValue(UvExposureBlock.LIT, struck);
        if (next != state) {
            level.setBlock(worldPosition, next, Block.UPDATE_ALL);
        }
        if (news.due()) {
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
        tag.putDouble("Dose", dose);
        if (clientPacket) {
            tag.putFloat("Voltage", voltage);
            tag.putFloat("Power", power);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        slots.read(registries, tag.getCompound("Slots"));
        dose = tag.getDouble("Dose");
        if (clientPacket) {
            voltage = tag.getFloat("Voltage");
            power = tag.getFloat("Power");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.uv_exposure_unit")));
        Boolean match = maskMatches();
        FabTooltips.status(tooltip, slots, slots.aux().isEmpty() ? "voltaic.fab.need_mask"
            : Boolean.FALSE.equals(match) ? "voltaic.fab.mask_mismatch"
            : voltage < STRIKE_FRACTION * RATED_VOLTS ? "voltaic.fab.lamp_unstruck" : null);
        if (working()) {
            tooltip.add(FabTooltips.line(Component.translatable("voltaic.fab.exposing",
                String.format(Locale.ROOT, "%.0f", 100 * progress()), Units.si(power, "W"))
                .withStyle(ChatFormatting.LIGHT_PURPLE)));
        }
        return true;
    }

    @Override
    public float readoutVoltage() {
        return voltage;
    }

    @Override
    public float readoutPower() {
        return Math.abs(power);
    }
}
