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
package io.github.bernasdzn.voltaic.content.legacy;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.electrolysis.ElectrodeBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Turns a removed machine from an old world into its Create replacement: drops every item
 * the machine saved, pours a process tank's bath into the new basin, and swaps the block.
 */
public class LegacyMachineBlockEntity extends SmartBlockEntity {
    private CompoundTag saved = new CompoundTag();
    private boolean done;

    public LegacyMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void tick() {
        super.tick();
        if (done || level == null || level.isClientSide || !(getBlockState().getBlock() instanceof LegacyMachineBlock b)) {
            return;
        }
        done = true;
        BlockPos pos = worldPosition;
        Direction facing = getBlockState().getValue(LegacyMachineBlock.FACING);
        HolderLookup.Provider registries = level.registryAccess();
        List<ItemStack> items = new ArrayList<>();
        List<FluidStack> fluids = new ArrayList<>();
        collect(saved, registries, items, fluids);
        if (b.kind() == LegacyMachineBlock.Kind.ELECTROLYTIC_REFINERY) {
            b.removeFrames(level, pos, facing);
        }
        BlockState replacement = switch (b.kind()) {
            case PROCESS_TANK, ELECTROLYTIC_REFINERY -> AllBlocks.BASIN.getDefaultState();
            case LAMINATOR -> AllBlocks.MECHANICAL_PRESS.getDefaultState()
                .trySetValue(BlockStateProperties.HORIZONTAL_FACING, facing);
            case SCREEN_PRINTER -> AllBlocks.SPOUT.getDefaultState();
        };
        level.removeBlockEntity(pos);
        level.setBlock(pos, replacement, Block.UPDATE_ALL);
        if (b.kind() == LegacyMachineBlock.Kind.ELECTROLYTIC_REFINERY && level.getBlockState(pos.above()).canBeReplaced()) {
            level.setBlock(pos.above(), VoltaicBlocks.ELECTRODES.getDefaultState()
                .setValue(ElectrodeBlock.FACING, facing), Block.UPDATE_ALL);
        }
        IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
        for (FluidStack f : fluids) {
            if (tank != null) {
                tank.fill(f, IFluidHandler.FluidAction.EXECUTE);
            }
        }
        for (ItemStack s : items) {
            Block.popResource(level, pos.above(), s);
        }
        Voltaic.LOGGER.info("Replaced a removed {} at {} with {} ({} item stacks dropped)", b.kind(), pos,
            BuiltInRegistries.BLOCK.getKey(replacement.getBlock()), items.size());
    }

    /** Every item and fluid stack anywhere in a saved machine's data. */
    static void collect(Tag tag, HolderLookup.Provider registries, List<ItemStack> items, List<FluidStack> fluids) {
        if (tag instanceof CompoundTag c) {
            if (c.contains("id", Tag.TAG_STRING)) {
                ResourceLocation id = ResourceLocation.tryParse(c.getString("id"));
                if (id != null && c.contains("amount") && BuiltInRegistries.FLUID.containsKey(id)) {
                    FluidStack.parse(registries, c).ifPresent(f -> {
                        if (!f.isEmpty()) {
                            fluids.add(f);
                        }
                    });
                    return;
                }
                if (id != null && BuiltInRegistries.ITEM.containsKey(id)) {
                    ItemStack s = ItemStack.parseOptional(registries, c);
                    if (!s.isEmpty()) {
                        items.add(s);
                    }
                    return;
                }
            }
            for (String key : c.getAllKeys()) {
                collect(c.get(key), registries, items, fluids);
            }
        } else if (tag instanceof ListTag l) {
            for (Tag t : l) {
                collect(t, registries, items, fluids);
            }
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (!clientPacket) {
            tag.put("Legacy", saved);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (!clientPacket) {
            saved = tag.contains("Legacy") ? tag.getCompound("Legacy") : tag.copy();
        }
    }
}
