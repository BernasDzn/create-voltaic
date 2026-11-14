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
package io.github.bernasdzn.voltaic;

import io.github.bernasdzn.voltaic.content.arcfurnace.ArcFurnaceBlockEntity;
import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import io.github.bernasdzn.voltaic.content.refinery.RefineryBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** Item handlers for funnels, chutes and hoppers. */
@EventBusSubscriber(modid = Voltaic.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class VoltaicCapabilities {
    private VoltaicCapabilities() {}

    @SubscribeEvent
    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.REFINERY.get(),
            (be, side) -> be.itemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.ARC_FURNACE.get(),
            (be, side) -> be.itemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.CNC_ROUTER.get(),
            (be, side) -> be.slots().automation());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.LAMINATOR.get(),
            (be, side) -> be.slots().automation());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.UV_EXPOSURE_UNIT.get(),
            (be, side) -> be.slots().automation());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.PROCESS_TANK.get(),
            (be, side) -> be.slots().automation());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, VoltaicBlockEntityTypes.PROCESS_TANK.get(),
            (be, side) -> be.tank());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.SCREEN_PRINTER.get(),
            (be, side) -> be.slots().automation());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.ASSEMBLY_BENCH.get(),
            (be, side) -> be.automation());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.TEST_FIXTURE.get(),
            (be, side) -> be.slots().automation());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.FUSE_BOX.get(),
            (be, side) -> new io.github.bernasdzn.voltaic.content.fuse.FuseBoxItemHandler(be));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.CARD_FRAME.get(),
            (be, side) -> new io.github.bernasdzn.voltaic.content.board.CardFrameItemHandler(be));
        // any part of a machine passes items to its controller
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, be, side) -> {
            var c = MachineFrameBlock.resolve(level, pos);
            if (c.equals(pos)) {
                return null;
            }
            var controller = level.getBlockEntity(c);
            if (controller instanceof RefineryBlockEntity refinery) {
                return refinery.itemHandler();
            }
            return controller instanceof ArcFurnaceBlockEntity furnace ? furnace.itemHandler() : null;
        }, VoltaicBlocks.MACHINE_FRAME.get());
    }
}
