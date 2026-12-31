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
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.ARC_FURNACE.get(),
            (be, side) -> be.itemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.CNC_ROUTER.get(),
            (be, side) -> be.slots().automation());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.UV_EXPOSURE_UNIT.get(),
            (be, side) -> be.slots().automation());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.ASSEMBLY_BENCH.get(),
            (be, side) -> be.automation());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.TEST_FIXTURE.get(),
            (be, side) -> be.slots().automation());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.FUSE_BOX.get(),
            (be, side) -> new io.github.bernasdzn.voltaic.content.fuse.FuseBoxItemHandler(be));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, VoltaicBlockEntityTypes.BATTERY.get(),
            (be, side) -> be.cells());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.CARD_FRAME.get(),
            (be, side) -> new io.github.bernasdzn.voltaic.content.board.CardFrameItemHandler(be));
        // a magnet's held items can be taken out, never put in
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.ELECTROMAGNET.get(),
            (be, side) -> be.extractOnly());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.LIFTING_MAGNET.get(),
            (be, side) -> be.extractOnly());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, VoltaicBlockEntityTypes.REACTOR_PORT.get(), (be, side) -> be.handler(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VoltaicBlockEntityTypes.REACTOR_VESSEL.get(), (be, side) -> be.hopper());
        // any part of a machine passes items to its controller
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, be, side) -> {
            var c = MachineFrameBlock.resolve(level, pos);
            if (c.equals(pos)) {
                return null;
            }
            var controller = level.getBlockEntity(c);
            return controller instanceof ArcFurnaceBlockEntity furnace ? furnace.itemHandler()
                : controller instanceof io.github.bernasdzn.voltaic.content.nuclear.ReactorVesselBlockEntity vessel ? vessel.hopper() : null;
        }, VoltaicBlocks.MACHINE_FRAME.get(), VoltaicBlocks.REACTOR_SHELL.get());
    }
}
