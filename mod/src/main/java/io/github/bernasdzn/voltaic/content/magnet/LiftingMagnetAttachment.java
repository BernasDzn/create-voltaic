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
package io.github.bernasdzn.voltaic.content.magnet;

import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.api.contraption.BlockMovementChecks.CheckResult;
import io.github.bernasdzn.voltaic.Voltaic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * Lets a Create contraption carry what a {@link LiftingMagnetBlock} holds. A magnetised lifting
 * magnet needs no power to keep its grip, so the block at its face goes with it; the plain
 * {@link ElectromagnetBlock} never attaches anything (its power is gone the moment the contraption
 * lifts it). Only the block touching the face counts.
 *
 * <p>Create asks {@code isBlockAttachedTowards(neighbour, level, neighbourPos, towardsCurrentBlock)}
 * for each neighbour of a block it has collected, and queues the neighbour if the answer is yes.
 * So a collected magnet pulls in the block it holds only through <i>that block's</i> answer, which is
 * the second branch below; the first branch (the magnet answering for its own face) makes the magnet
 * follow when the held block is collected first.
 */
@EventBusSubscriber(modid = Voltaic.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class LiftingMagnetAttachment {
    private LiftingMagnetAttachment() {}

    @SubscribeEvent
    public static void onSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> BlockMovementChecks.registerAttachedCheck(LiftingMagnetAttachment::check));
    }

    static CheckResult check(BlockState state, Level level, BlockPos pos, Direction direction) {
        if (state.getBlock() instanceof LiftingMagnetBlock) {
            // the magnet itself, towards the block it holds
            return direction == state.getValue(LiftingMagnetBlock.FACING)
                && level.getBlockEntity(pos) instanceof LiftingMagnetBlockEntity magnet && magnet.holdsBlockInFront()
                ? CheckResult.SUCCESS : CheckResult.PASS;
        }
        // any other block, towards a lifting magnet that holds it
        return level.getBlockEntity(pos.relative(direction)) instanceof LiftingMagnetBlockEntity magnet
            && magnet.facing() == direction.getOpposite() && magnet.holdsBlockInFront()
            ? CheckResult.SUCCESS : CheckResult.PASS;
    }
}
