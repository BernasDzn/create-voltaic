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
package io.github.bernasdzn.voltaic.grid;

import com.mojang.serialization.MapCodec;
import io.github.bernasdzn.voltaic.Voltaic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Has a structure that the world makes come with its wires, however it is turned: put {@code voltaic:wired} in its
 * processor list. The game turns a structure's blocks but not what their data says of other places, and it reads that
 * data before the blocks are in a level, so {@link WireMemory} has to be told that these wires are new to the grid.
 */
public final class WiredProcessor extends StructureProcessor {
    public static final WiredProcessor INSTANCE = new WiredProcessor();
    private static final MapCodec<WiredProcessor> CODEC = MapCodec.unit(INSTANCE);
    private static final DeferredRegister<StructureProcessorType<?>> REGISTER =
        DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, Voltaic.MOD_ID);
    private static final DeferredHolder<StructureProcessorType<?>, StructureProcessorType<WiredProcessor>> TYPE =
        REGISTER.register("wired", () -> () -> CODEC);

    private WiredProcessor() {}

    public static void register(IEventBus modEventBus) {
        REGISTER.register(modEventBus);
    }

    @Override
    public StructureTemplate.StructureBlockInfo process(LevelReader level, BlockPos offset, BlockPos pos,
                                                        StructureTemplate.StructureBlockInfo original,
                                                        StructureTemplate.StructureBlockInfo info,
                                                        StructurePlaceSettings settings, StructureTemplate template) {
        CompoundTag nbt = info.nbt();
        if (nbt == null || !nbt.contains(WireMemory.KEY) && !nbt.contains(WireMemory.SETTINGS_KEY)) {
            return info;
        }
        nbt = nbt.copy();
        WireMemory.turn(nbt.getList(WireMemory.KEY, Tag.TAG_COMPOUND), settings.getMirror(), settings.getRotation());
        nbt.putBoolean(WireMemory.FRESH_KEY, true);
        return new StructureTemplate.StructureBlockInfo(info.pos(), info.state(), nbt);
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return TYPE.get();
    }
}
