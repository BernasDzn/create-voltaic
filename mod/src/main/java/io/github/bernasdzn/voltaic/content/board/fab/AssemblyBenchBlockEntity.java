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

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.board.CustomChipItem;
import io.github.bernasdzn.voltaic.content.board.DesignItem;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import java.util.ArrayList;
import java.util.List;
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
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

public class AssemblyBenchBlockEntity extends SmartBlockEntity implements FabMachine, IHaveGoggleInformation {
    private final ReadingNews news = new ReadingNews(this, 10);
    /** Ticks to place and solder one part when the legend shows where it goes. */
    public static final int TICKS_PER_PART = 20;
    /** Solder (tin-lead) melts here. */
    public static final double MELT = 183;
    /** The pot must be this hot before work starts; joints made cooler than this come out dull. */
    public static final double READY = 230;
    /** Solder bridges on a board with no mask over the copper. */
    public static final float UNMASKED_BRIDGING = 0.25f;

    static Heater newHeater() {
        // a 300 W pot of 40 J/K: about 50 s to working heat; thermostat 250 °C
        return new Heater(120, 300, 40, 330, 250);
    }

    private final Heater heater = newHeater();
    private final BoardSlots slots = new BoardSlots(
        s -> (s.is(VoltaicItems.MASKED_BOARD.get()) || s.is(VoltaicItems.BARE_BOARD.get())) && DesignItem.design(s) != null,
        s -> false, this::changed);
    /** One tray slot per kind of part a board can carry (there were 8 before the hand controls). */
    private static final int TRAY_SLOTS = 12;
    private final ItemStackHandler tray = new ItemStackHandler(TRAY_SLOTS) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isComponent(stack);
        }

        @Override
        public void deserializeNBT(net.minecraft.core.HolderLookup.Provider registries, net.minecraft.nbt.CompoundTag nbt) {
            super.deserializeNBT(registries, nbt);
            if (stacks.size() < TRAY_SLOTS) { // an older, smaller tray: keep what was in it
                var old = new java.util.ArrayList<>(stacks);
                setSize(TRAY_SLOTS);
                for (int i = 0; i < old.size(); i++) {
                    stacks.set(i, old.get(i));
                }
            }
        }

        @Override
        protected void onContentsChanged(int slot) {
            changed();
        }
    };
    private final IItemHandler automation = new Automation();
    private final DesignCache made = new DesignCache();
    private float progress;
    private double coldest = Double.MAX_VALUE;

    public AssemblyBenchBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static boolean isComponent(ItemStack s) {
        for (BoardDesign.Kind k : BoardDesign.Kind.values()) {
            Item item = VoltaicItems.component(k);
            if (item != null && s.is(item)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public BoardSlots slots() {
        return slots;
    }

    @Override
    public List<IItemHandler> inventories() {
        return List.of(slots, tray);
    }

    public IItemHandler automation() {
        return automation;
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

    /** Puts what it can of {@code stack} into the tray; returns the rest. */
    public ItemStack addParts(ItemStack stack) {
        ItemStack rest = stack.copy();
        for (int i = 0; i < tray.getSlots() && !rest.isEmpty(); i++) {
            rest = tray.insertItem(i, rest, false);
        }
        return rest;
    }

    /** Takes the last stack out of the tray. */
    public ItemStack takeParts() {
        for (int i = tray.getSlots() - 1; i >= 0; i--) {
            if (!tray.getStackInSlot(i).isEmpty()) {
                return tray.extractItem(i, 64, false);
            }
        }
        return ItemStack.EMPTY;
    }

    private BoardDesign neededFor;
    private List<CustomChipItem.Need> needed = List.of();

    private List<CustomChipItem.Need> needs(BoardDesign d) {
        if (d != neededFor) {
            neededFor = d;
            needed = CustomChipItem.needs(d);
        }
        return needed;
    }

    @Nullable
    private BoardDesign design() {
        return made.of(slots.board());
    }

    private int count(CustomChipItem.Need need) {
        int n = 0;
        for (int i = 0; i < tray.getSlots(); i++) {
            if (need.isMetBy(tray.getStackInSlot(i))) {
                n += tray.getStackInSlot(i).getCount();
            }
        }
        return n;
    }

    /** Parts the board needs that the tray is short of, or empty. */
    private List<Component> missing() {
        List<Component> out = new ArrayList<>();
        BoardDesign d = design();
        if (d == null) {
            return out;
        }
        for (CustomChipItem.Need need : needs(d)) {
            int short_ = need.count() - count(need);
            if (short_ > 0) {
                out.add(Component.literal(short_ + "× ").append(need.description()));
            }
        }
        return out;
    }

    /** Whether the tray has every part of the board on the bench. */
    public boolean missingNothing() {
        return slots.hasInput() && missing().isEmpty();
    }

    private int partCount() {
        BoardDesign d = design();
        return d == null ? 0 : needs(d).stream().mapToInt(CustomChipItem.Need::count).sum();
    }

    @Override
    public float progress() {
        return progress;
    }

    @Override
    public boolean working() {
        return missingNothing() && (progress > 0 || heater.temperature() >= READY);
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide
            || !(GridBlockEntityHelper.device(this) instanceof ResistorDevice element)) {
            return;
        }
        heater.tick(element, slots.hasInput(), 0.05);
        if (!working()) {
            if (!slots.hasInput()) {
                progress = 0;
                coldest = Double.MAX_VALUE;
            }
        } else {
            coldest = Math.min(coldest, heater.temperature());
            int ticks = TICKS_PER_PART * (BoardData.hasLegend(slots.board()) ? 1 : 2);
            progress += 1f / (ticks * Math.max(1, partCount()));
            if (level.getGameTime() % ticks == 0) {
                level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.08f, 2f);
            }
            if (progress >= 1) {
                finish();
            }
        }
        if (news.due()) {
            sendData();
        }
    }

    private void finish() {
        BoardDesign d = design();
        for (CustomChipItem.Need part : needs(d)) {
            int need = part.count();
            for (int i = 0; i < tray.getSlots() && need > 0; i++) {
                if (part.isMetBy(tray.getStackInSlot(i))) {
                    need -= tray.extractItem(i, need, false).getCount();
                }
            }
        }
        boolean masked = slots.board().is(VoltaicItems.MASKED_BOARD.get());
        // plated-through holes wick the solder up the barrel: half the bad joints of a cold pot
        float plated = Layering.layers(slots.board()) > 1 ? Layering.PLATED_COLD_JOINTS : 1;
        BoardQuality q = slots.quality()
            .withColdJoints(plated * (float) ((READY - coldest) / (READY - MELT)))
            .withResidue(masked ? 0 : UNMASKED_BRIDGING);
        slots.advance(VoltaicItems.ASSEMBLED_CARD.get(), null);
        slots.setQuality(q);
        progress = 0;
        coldest = Double.MAX_VALUE;
        level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.6f, 1.2f);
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
        tag.put("Tray", tray.serializeNBT(registries));
        tag.putFloat("Progress", progress);
        tag.putDouble("Coldest", coldest);
        heater.write(tag);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        slots.read(registries, tag.getCompound("Slots"));
        tray.deserializeNBT(registries, tag.getCompound("Tray"));
        progress = tag.getFloat("Progress");
        coldest = tag.contains("Coldest") ? tag.getDouble("Coldest") : Double.MAX_VALUE;
        heater.read(tag);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.assembly_bench")));
        List<Component> missing = missing();
        FabTooltips.status(tooltip, slots, !missing.isEmpty() ? "voltaic.fab.missing_parts"
            : heater.temperature() < READY && progress == 0 ? "voltaic.fab.pot_heating" : null);
        if (slots.hasInput()) {
            for (Component m : missing) {
                tooltip.add(FabTooltips.line(Component.literal("  ").append(m).withStyle(ChatFormatting.RED)));
            }
            if (!slots.board().is(VoltaicItems.MASKED_BOARD.get())) {
                tooltip.add(FabTooltips.line(Component.translatable("voltaic.fab.no_mask")
                    .withStyle(ChatFormatting.GOLD)));
            }
            if (!BoardData.hasLegend(slots.board())) {
                tooltip.add(FabTooltips.line(Component.translatable("voltaic.fab.no_legend")
                    .withStyle(ChatFormatting.GRAY)));
            }
        }
        heater.addTooltip(tooltip);
        return true;
    }

    /** Funnels: boards in and finished cards out of the jig, parts only into the tray. */
    private final class Automation implements IItemHandler {
        private final IItemHandler jig = slots.automation();

        @Override
        public int getSlots() {
            return jig.getSlots() + tray.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot < jig.getSlots() ? jig.getStackInSlot(slot) : tray.getStackInSlot(slot - jig.getSlots());
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return slot < jig.getSlots() ? jig.insertItem(slot, stack, simulate)
                : tray.insertItem(slot - jig.getSlots(), stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot < jig.getSlots() ? jig.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot < jig.getSlots() ? jig.getSlotLimit(slot) : tray.getSlotLimit(slot - jig.getSlots());
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot < jig.getSlots() ? jig.isItemValid(slot, stack) : tray.isItemValid(slot - jig.getSlots(), stack);
        }
    }
}
