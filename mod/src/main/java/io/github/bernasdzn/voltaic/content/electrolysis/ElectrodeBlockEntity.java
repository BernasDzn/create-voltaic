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
package io.github.bernasdzn.voltaic.content.electrolysis;

import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import io.github.bernasdzn.voltaic.content.magnet.AbstractMagnetBlockEntity;
import net.minecraft.core.Direction;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.VoltaicRecipeTypes;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Runs the basin below as an electrolytic cell: finds the electrolysis recipe its contents
 * match, counts the charge the grid drives through the plates, and applies the recipe to
 * the basin once enough has passed.
 */
public class ElectrodeBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    private final ReadingNews news = new ReadingNews(this, 10);
    /** How often the basin's contents are matched against the recipes again, ticks. */
    private static final int RECHECK = 10;

    @Nullable
    private RecipeHolder<ElectrolysisRecipe> recipe;
    /** Coulombs passed towards the current batch. */
    private double charge;
    /** The recipe the saved charge belongs to, until the basin is looked at again. */
    @Nullable
    private ResourceLocation savedRecipe;
    private int recheck;
    // synced to the client
    private boolean working;
    private float voltage;
    private float current;
    private boolean alternating;
    private ItemStack product = ItemStack.EMPTY;
    private float needed;

    public ElectrodeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
    }

    @Nullable
    private BasinBlockEntity basin() {
        return level != null && level.getBlockEntity(worldPosition.below()) instanceof BasinBlockEntity b ? b : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            if (working && level.random.nextInt(2) == 0) {
                // gas and fizz rising off the plates at the bath surface
                double x = worldPosition.getX() + 0.2 + level.random.nextDouble() * 0.6;
                double z = worldPosition.getZ() + 0.2 + level.random.nextDouble() * 0.6;
                level.addParticle(ParticleTypes.BUBBLE_POP, x, worldPosition.getY() - 0.3, z, 0, 0.02, 0);
            }
            return;
        }
        if (!(GridBlockEntityHelper.device(this) instanceof ResistorDevice cell)) {
            return;
        }
        BasinBlockEntity basin = basin();
        if (--recheck <= 0 || (recipe != null && basin == null)) {
            recheck = RECHECK;
            RecipeHolder<ElectrolysisRecipe> found = basin == null ? null : find(basin);
            ResourceLocation was = recipe != null ? recipe.id() : savedRecipe;
            if (found == null || !found.id().equals(was)) {
                charge = 0;
            }
            savedRecipe = null;
            recipe = found;
        }
        double target = recipe != null ? ElectrodeBlock.workingResistance() : ElectrodeBlock.IDLE_RESISTANCE;
        if (Math.abs(cell.resistance() - target) > 1e-9) {
            cell.setResistance(target);
        }
        voltage = (float) cell.voltage();
        current = (float) cell.current();
        // only the direct part of the current plates: what alternates undoes itself every cycle
        double direct = Math.abs(cell.meanCurrent());
        alternating = cell.isAlternating() && direct < 0.1 * Math.abs(current);
        boolean nowWorking = recipe != null && direct > 0.5;
        if (recipe != null && basin != null) {
            charge += direct * LevelGrid.TICK_SECONDS;
            if (charge >= recipe.value().charge()) {
                if (BasinRecipe.match(basin, recipe.value()) && BasinRecipe.apply(basin, recipe.value())) {
                    basin.notifyChangeOfContents();
                    level.playSound(null, worldPosition, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS,
                        0.6f, 1.2f);
                    charge = 0;
                }
                recheck = 0;
                charge = Math.min(charge, recipe.value().charge());
            }
        }
        ItemStack nowProduct = recipe == null || recipe.value().getRollableResults().isEmpty() ? ItemStack.EMPTY
            : recipe.value().getRollableResults().get(0).getStack();
        float nowNeeded = recipe == null ? 0 : (float) recipe.value().charge();
        if (nowWorking != working || nowNeeded != needed || !ItemStack.matches(nowProduct, product)) {
            working = nowWorking;
            product = nowProduct;
            needed = nowNeeded;
            sendData();
        } else if (news.due()) {
            sendData();
        }
    }

    @Nullable
    private RecipeHolder<ElectrolysisRecipe> find(BasinBlockEntity basin) {
        double field = field(basin.getBlockPos());
        for (RecipeHolder<ElectrolysisRecipe> r : level.getRecipeManager()
                .getAllRecipesFor(VoltaicRecipeTypes.ELECTROLYSIS.<net.minecraft.world.item.crafting.RecipeInput, ElectrolysisRecipe>getType())) {
            if (r.value().field() <= field && BasinRecipe.match(basin, r.value())) {
                return r;
            }
        }
        return null;
    }

    /** Of the strongest magnet whose pole looks into the basin, tesla. */
    private double field(BlockPos basin) {
        double most = 0;
        for (Direction d : Direction.values()) {
            if (level.getBlockEntity(basin.relative(d)) instanceof AbstractMagnetBlockEntity<?> m
                && m.getBlockState().getOptionalValue(BlockStateProperties.FACING).orElse(d) == d.getOpposite()) {
                most = Math.max(most, m.field());
            }
        }
        return most;
    }

    /** Fraction of the current batch done, 0..1. */
    public float progress() {
        return needed <= 0 ? 0 : (float) Math.min(1, charge / needed);
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putDouble("Charge", charge);
        if (recipe != null && !clientPacket) {
            tag.putString("Recipe", recipe.id().toString());
        }
        if (clientPacket) {
            tag.putBoolean("Working", working);
            tag.putFloat("Voltage", voltage);
            tag.putFloat("Current", current);
            tag.putBoolean("Alternating", alternating);
            tag.putFloat("Needed", needed);
            if (!product.isEmpty()) {
                tag.put("Product", product.save(registries));
            }
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        charge = tag.getDouble("Charge");
        if (clientPacket) {
            working = tag.getBoolean("Working");
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
            alternating = tag.getBoolean("Alternating");
            needed = tag.getFloat("Needed");
            product = tag.contains("Product") ? ItemStack.parseOptional(registries, tag.getCompound("Product"))
                : ItemStack.EMPTY;
        } else if (tag.contains("Recipe")) {
            // matched again on the first tick; keeping the id only stops the charge resetting
            ResourceLocation id = ResourceLocation.tryParse(tag.getString("Recipe"));
            if (id != null) {
                savedRecipe = id;
            }
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.electrodes")));
        Units.addElectricalLines(tooltip, voltage, current, alternating);
        if (alternating && !product.isEmpty() && Math.abs(current) > 0.5) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.electrodes.needs_dc")
                .withStyle(ChatFormatting.RED)));
        }
        if (product.isEmpty()) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.electrodes.idle")
                .withStyle(ChatFormatting.DARK_GRAY)));
        } else {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.electrodes.working",
                product.getHoverName(), String.format(Locale.ROOT, "%.0f", 100 * progress()),
                String.format(Locale.ROOT, "%.0f", needed)).withStyle(ChatFormatting.GOLD)));
        }
        return true;
    }

    @Override
    public float readoutVoltage() {
        return voltage;
    }

    @Override
    public float readoutCurrent() {
        return current;
    }
}
