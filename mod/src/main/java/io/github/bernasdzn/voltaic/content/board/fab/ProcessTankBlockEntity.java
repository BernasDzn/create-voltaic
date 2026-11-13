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
import io.github.bernasdzn.voltaic.VoltaicFluids;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

public class ProcessTankBlockEntity extends KineticBlockEntity implements FabMachine {
    public static final int CAPACITY = 1000;
    /** Below this the board isn't covered. */
    public static final int MIN_LEVEL = 250;
    public static final float STRESS_PER_RPM = 2;
    /** Developer and stripper dragged out on each board, mB. */
    public static final int DRAG_OUT = 25;
    /** Etchant strength one board's copper uses up, per 1000 mB of bath. */
    public static final double COPPER_LOAD = 0.1;
    /** Below this strength the etch goes patchy and leaves copper between traces. */
    public static final double PATCHY = 0.3;
    /** At this strength the bath is spent. */
    public static final double SPENT = 0.05;
    /** Rate doubles every this many degrees. */
    public static final double DOUBLING = 10;

    /** The wet steps: which bath does what, how warm it likes to be, and how long it takes there. */
    public enum Process {
        DEVELOP(VoltaicFluids.DEVELOPER::getSource, VoltaicItems.EXPOSED_BOARD::get, VoltaicItems.DEVELOPED_BOARD::get,
            30, 200),
        ETCH(VoltaicFluids.ETCHANT::getSource, VoltaicItems.DEVELOPED_BOARD::get, VoltaicItems.ETCHED_BOARD::get, 45, 400),
        STRIP(VoltaicFluids.STRIPPER::getSource, VoltaicItems.ETCHED_BOARD::get, VoltaicItems.BARE_BOARD::get, 50, 200);

        final Supplier<? extends Fluid> fluid;
        final Supplier<? extends Item> input;
        final Supplier<? extends Item> output;
        /** Working temperature, °C. */
        final double temperature;
        /** Ticks at the working temperature with the stirrer at 64 RPM. */
        final int ticks;

        Process(Supplier<? extends Fluid> fluid, Supplier<? extends Item> input, Supplier<? extends Item> output,
                double temperature, int ticks) {
            this.fluid = fluid;
            this.input = input;
            this.output = output;
            this.temperature = temperature;
            this.ticks = ticks;
        }

        @Nullable
        static Process of(FluidStack f) {
            for (Process p : values()) {
                if (!f.isEmpty() && f.getFluid().isSame(p.fluid.get())) {
                    return p;
                }
            }
            return null;
        }

        static boolean accepts(ItemStack s) {
            for (Process p : values()) {
                if (s.is(p.input.get())) {
                    return true;
                }
            }
            return false;
        }
    }

    static Heater newHeater() {
        // a 1.5 kW immersion heater in a lagged tank; a full bath warms 25 degrees in about 90 s
        return new Heater(120, 1500, 1000 + 4.2 * CAPACITY, 150, 20);
    }

    private final Heater heater = newHeater();
    private final Bath tank = new Bath();
    private final BoardSlots slots = new BoardSlots(Process::accepts, s -> false, this::changed);
    /** What's left of the etchant's power, 0..1. */
    private double strength = 1;
    private float progress;

    public ProcessTankBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public BoardSlots slots() {
        return slots;
    }

    public FluidTank tank() {
        return tank;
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

    @Nullable
    public Process process() {
        return Process.of(tank.getFluid());
    }

    @Override
    public float progress() {
        return progress;
    }

    @Override
    public boolean working() {
        Process p = process();
        return p != null && slots.board().is(p.input.get()) && tank.getFluidAmount() >= MIN_LEVEL;
    }

    /** How fast the bath works relative to its working temperature and full stirring. */
    public double rate() {
        Process p = process();
        if (p == null) {
            return 0;
        }
        double stir = 0.3 + 0.7 * Math.min(1, Math.abs(getSpeed()) / 64);
        return Math.pow(2, (heater.temperature() - p.temperature) / DOUBLING) * stir;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide
            || !(GridBlockEntityHelper.device(this) instanceof ResistorDevice element)) {
            return;
        }
        Process p = process();
        heater.setCapacity(1000 + 4.2 * tank.getFluidAmount());
        heater.setSetpoint(p != null ? p.temperature : 20);
        // the bath is kept at heat while there's a working solution in it
        heater.tick(element, p != null && tank.getFluidAmount() >= MIN_LEVEL, 0.05);
        if (!working()) {
            if (!slots.hasInput()) {
                progress = 0;
            }
        } else {
            progress += (float) (rate() / p.ticks);
            if (progress >= 1) {
                progress = 0;
                finish(p);
            }
        }
        if (level.getGameTime() % 10 == 0) {
            sendData();
        }
    }

    private void finish(Process p) {
        if (p == Process.ETCH) {
            float residue = (float) ((PATCHY - strength) / PATCHY);
            slots.advance(p.output.get(), null);
            slots.setQuality(slots.quality().withResidue(residue));
            strength -= COPPER_LOAD * 1000.0 / tank.getFluidAmount();
            if (strength <= SPENT) {
                tank.setFluid(new FluidStack((Fluid) VoltaicFluids.SPENT_ETCHANT.getSource(), tank.getFluidAmount()));
                strength = 1;
            }
        } else {
            slots.advance(p.output.get(), null);
            tank.drain(DRAG_OUT, FluidTank.FluidAction.EXECUTE);
        }
        level.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.5f, 1.3f);
        changed();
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
        tag.put("Tank", tank.writeToNBT(registries, new CompoundTag()));
        tag.putDouble("Strength", strength);
        tag.putFloat("Progress", progress);
        heater.write(tag);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        slots.read(registries, tag.getCompound("Slots"));
        tank.readFromNBT(registries, tag.getCompound("Tank"));
        strength = tag.contains("Strength") ? tag.getDouble("Strength") : 1;
        progress = tag.getFloat("Progress");
        heater.read(tag);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        Process p = process();
        FluidStack f = tank.getFluid();
        if (f.isEmpty()) {
            tooltip.add(FabTooltips.line(Component.translatable("voltaic.fab.tank_empty")
                .withStyle(ChatFormatting.DARK_GRAY)));
        } else {
            Component name = f.getHoverName();
            tooltip.add(FabTooltips.line((p == Process.ETCH
                ? Component.translatable("voltaic.fab.bath_strength", name, f.getAmount(),
                    String.format(Locale.ROOT, "%.0f", 100 * strength))
                : Component.translatable("voltaic.fab.bath", name, f.getAmount()))
                .withStyle(ChatFormatting.AQUA)));
        }
        String blocker = p == null ? (f.isEmpty() ? "voltaic.fab.need_bath" : "voltaic.fab.bath_spent")
            : !slots.board().is(p.input.get()) ? "voltaic.fab.wrong_bath"
            : tank.getFluidAmount() < MIN_LEVEL ? "voltaic.fab.bath_low" : null;
        FabTooltips.status(tooltip, slots, blocker);
        if (working()) {
            tooltip.add(FabTooltips.line(Component.translatable("voltaic.fab.bath_rate",
                String.format(Locale.ROOT, "%.0f", 100 * progress),
                String.format(Locale.ROOT, "%.1f", rate())).withStyle(ChatFormatting.GRAY)));
        }
        heater.addTooltip(tooltip);
        return true;
    }

    /** The bath: process solutions only; topping up etchant mixes its strength in. */
    private final class Bath extends FluidTank {
        Bath() {
            super(CAPACITY, f -> Process.of(f) != null);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            int before = getFluidAmount();
            int filled = super.fill(resource, action);
            if (action.execute() && filled > 0 && Process.of(getFluid()) == Process.ETCH) {
                strength = (strength * before + filled) / (before + filled);
            }
            return filled;
        }

        @Override
        protected void onContentsChanged() {
            if (isEmpty()) {
                strength = 1;
            }
            changed();
        }
    }
}
