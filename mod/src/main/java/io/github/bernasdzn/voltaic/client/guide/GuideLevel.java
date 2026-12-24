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
package io.github.bernasdzn.voltaic.client.guide;

import java.util.Iterator;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.createmod.ponder.api.VirtualBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The few blocks of one of the guide's 3D views, with their block entities, lit as in daylight.
 * It stands far from anywhere, so that what a block entity sounds like stays there.
 */
final class GuideLevel extends SchematicLevel {
    static final BlockPos ORIGIN = new BlockPos(20_000_000, 64, 20_000_000);

    GuideLevel(Level original) {
        super(ORIGIN, original);
        renderMode = true;
    }

    /** Puts a block at a position counted from {@link #ORIGIN}; one of the same kind keeps its entity. */
    void put(BlockPos at, BlockState state) {
        BlockPos pos = ORIGIN.offset(at);
        BlockState old = getBlockState(pos);
        if (old == state) {
            return;
        }
        BlockEntity be = blockEntities.get(pos);
        if (be != null && !be.getType().isValid(state)) {
            blockEntities.remove(pos);
            renderedBlockEntities.remove(be);
            be = null;
        }
        blocks.put(at.immutable(), state);
        bounds = net.createmod.catnip.math.BBHelper.encapsulate(bounds, at);
        if (be != null) {
            be.setBlockState(state);
        } else {
            getBlockEntity(pos);
        }
    }

    @Nullable
    BlockEntity entity(BlockPos at) {
        return getBlockEntity(ORIGIN.offset(at));
    }

    @SuppressWarnings("unchecked")
    void tickEntities() {
        for (Iterator<BlockEntity> it = renderedBlockEntities.iterator(); it.hasNext();) {
            BlockEntity be = it.next();
            BlockState state = be.getBlockState();
            if (state.getBlock() instanceof EntityBlock b) {
                BlockEntityTicker<BlockEntity> ticker =
                    (BlockEntityTicker<BlockEntity>) b.getTicker(this, state, be.getType());
                if (ticker != null) {
                    ticker.tick(this, be.getBlockPos(), state, be);
                }
            }
        }
    }

    @Override
    protected void onBEadded(BlockEntity blockEntity, BlockPos pos) {
        super.onBEadded(blockEntity, pos);
        if (blockEntity instanceof VirtualBlockEntity v) {
            v.markVirtual();
        }
    }

    @Override
    protected BlockState processBlockStateForPrinting(BlockState state) {
        return state;
    }

    @Override
    public float getShade(Direction face, boolean shade) {
        if (!shade) {
            return 1;
        }
        return switch (face) {
            case DOWN -> 0.5f;
            case UP -> 1;
            case NORTH, SOUTH -> 0.8f;
            default -> 0.6f;
        };
    }

    @Override
    public boolean hasChunkAt(BlockPos pos) {
        return true;
    }

    @Override
    public boolean hasChunk(int x, int z) {
        return true;
    }

    @Override
    public boolean isLoaded(BlockPos pos) {
        return true;
    }

    @Override
    public void addParticle(ParticleOptions data, double x, double y, double z, double mx, double my, double mz) {}

    @Override
    public void addAlwaysVisibleParticle(ParticleOptions data, double x, double y, double z, double mx, double my,
                                         double mz) {}
}
