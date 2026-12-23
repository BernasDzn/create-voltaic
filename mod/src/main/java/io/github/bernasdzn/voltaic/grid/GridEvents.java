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

import io.github.bernasdzn.voltaic.Voltaic;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Drives the grids: each level's solves run in the background between the end
 * of one level tick and the start of the next.
 */
@EventBusSubscriber(modid = Voltaic.MOD_ID)
public final class GridEvents {
    private GridEvents() {}

    /**
     * A wire spool or multimeter used on any Voltaic block always acts as the tool (string a
     * cable, take a reading), never as the block's own hand action such as a meter's range
     * switch or a knife switch's blade, which take an empty hand.
     */
    @SubscribeEvent
    public static void onRightClickBlock(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (event.getItemStack().getItem() instanceof ElectricalTool
            && (event.getLevel().getBlockState(event.getPos()).getBlock() instanceof ElectricalBlock
                || event.getLevel().getBlockState(event.getPos()).getBlock()
                    instanceof io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock)) {
            event.setUseBlock(net.neoforged.neoforge.common.util.TriState.FALSE);
        }
        // wire cutters aimed at a wire in front of a block cut the wire instead of working the block
        if (event.getItemStack().getItem() instanceof io.github.bernasdzn.voltaic.content.wire.WireCutterItem
            && io.github.bernasdzn.voltaic.content.wire.WireCutterItem.aimingAtWire(event.getLevel(),
                event.getEntity())) {
            event.setUseBlock(net.neoforged.neoforge.common.util.TriState.FALSE);
        }
        // likewise a wrench turns (or picks up) a Voltaic block instead of throwing its switch
        if (event.getItemStack().getItem() instanceof com.simibubi.create.content.equipment.wrench.WrenchItem
            && isWrenchable(event.getLevel().getBlockState(event.getPos()).getBlock())) {
            event.setUseBlock(net.neoforged.neoforge.common.util.TriState.FALSE);
        }
    }

    /** Voltaic blocks the wrench works (turns, picks up) rather than using them. */
    private static boolean isWrenchable(net.minecraft.world.level.block.Block block) {
        return block instanceof io.github.bernasdzn.voltaic.util.PlacedBlock
            || block instanceof io.github.bernasdzn.voltaic.content.multiblock.MultiblockController
            || block instanceof io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
    }

    @SubscribeEvent
    public static void onLevelTickStart(LevelTickEvent.Pre event) {
        if (event.getLevel() instanceof ServerLevel level) {
            LevelGrid grid = LevelGrid.get(level);
            grid.beginTick();
            grid.serviceCables(level.getGameTime());
            io.github.bernasdzn.voltaic.content.earthing.FrameService.service(level, grid);
        }
    }

    @SubscribeEvent
    public static void onLevelTickEnd(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            LevelGrid grid = LevelGrid.get(level);
            grid.servicePending();
            grid.endTick(TickClock.spareNanos(level.getServer()));
        }
    }

    /** Before anything else in the tick, so that all of its work counts as spent. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onServerTickStart(ServerTickEvent.Pre event) {
        TickClock.tickStarted(event.getServer());
    }

    @SubscribeEvent
    public static void onServerStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        io.github.bernasdzn.voltaic.content.earthing.FrameService.clear();
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        sendCables(event.getEntity());
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        sendCables(event.getEntity());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        sendCables(event.getEntity());
    }

    private static void sendCables(net.minecraft.world.entity.player.Player player) {
        if (player instanceof ServerPlayer sp) {
            PacketDistributor.sendToPlayer(sp, LevelGrid.get(sp.serverLevel()).syncPayload());
        }
    }
}
