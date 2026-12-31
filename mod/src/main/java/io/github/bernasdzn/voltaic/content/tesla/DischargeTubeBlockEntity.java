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
package io.github.bernasdzn.voltaic.content.tesla;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.solver.tesla.GasTube;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Feels the coils round about, a few times a second, and glows as they make it. */
public class DischargeTubeBlockEntity extends SmartBlockEntity {
    private static final int EVERY = 4;
    private double amps;

    public DischargeTubeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void tick() {
        super.tick();
        // (on a page of the guide nobody else does it)
        if (level == null || !isVirtual() && (level.isClientSide || (level.getGameTime() + worldPosition.hashCode()) % EVERY != 0)) {
            return;
        }
        // (over a second or so: the sparks aren't all alike)
        double now = Fields.tubeAmps(level, Vec3.atCenterOf(worldPosition));
        amps = now == 0 ? 0 : amps == 0 ? now : amps + 0.25 * (now - amps);
        double exact = GasTube.light(amps) / 2.0;
        int glow = getBlockState().getValue(DischargeTubeBlock.GLOW), to = (int) Math.min(7, Math.ceil(exact));
        if (to != glow && (to == 0 || glow == 0 || Math.abs(exact - glow) > 0.6)) {
            level.setBlock(worldPosition, getBlockState().setValue(DischargeTubeBlock.GLOW, to), Block.UPDATE_ALL);
        }
    }
}
