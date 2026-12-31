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
package io.github.bernasdzn.voltaic.client.tesla;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.tesla.DischargeTubeBlock;
import io.github.bernasdzn.voltaic.content.tesla.Fields;
import io.github.bernasdzn.voltaic.solver.tesla.GasTube;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** The colour of gas tubes, and how those that someone holds glow. */
public final class TubeColours {
    private TubeColours() {}

    public static void init(IEventBus bus) {
        bus.addListener((RegisterColorHandlersEvent.Block e) -> e.register((state, level, pos, index) -> index < 0 ? -1
            : 0xFF000000 | DischargeTubeBlock.tint(state.getValue(DischargeTubeBlock.COLOUR), state.getValue(DischargeTubeBlock.GLOW)),
            VoltaicBlocks.DISCHARGE_TUBE.get()));
        // an item's model tells by the number of its tint how brightly it glows
        bus.addListener((RegisterColorHandlersEvent.Item e) -> e.register((stack, index) -> index < 0 ? -1
            : 0xFF000000 | DischargeTubeBlock.tint(colour(stack), index), VoltaicBlocks.DISCHARGE_TUBE.get()));
        bus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> ItemProperties.register(VoltaicBlocks.DISCHARGE_TUBE.asItem(),
            Voltaic.asResource("glow"), (stack, level, holder, seed) -> {
                Entity by = holder != null ? holder : stack.getEntityRepresentation();
                return by == null ? 0 : GasTube.light(Fields.tubeAmps(by.level(), by.position().add(0, by.getBbHeight() * 0.7, 0))) / 14f;
            })));
    }

    private static DyeColor colour(ItemStack stack) {
        BlockItemStateProperties p = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
        DyeColor c = p.get(DischargeTubeBlock.COLOUR);
        return c == null ? DyeColor.WHITE : c;
    }
}
