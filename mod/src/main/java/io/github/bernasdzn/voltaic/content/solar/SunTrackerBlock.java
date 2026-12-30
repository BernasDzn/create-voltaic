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
package io.github.bernasdzn.voltaic.content.solar;

import io.github.bernasdzn.voltaic.util.Placement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A panel on an axle from north to south, which a small motor keeps turned to the sun: two photocells under the glass, one
 * looking a little to either side, tell it which way is brighter. It lives on the panel's own current.
 */
public class SunTrackerBlock extends SolarBlock {
    /** Height of the axle, how far the cells lie over it, and how far it turns either way (art/tools/kit/solar.py). */
    public static final double AXLE = 8.0 / 16, MOST = Math.toRadians(60);
    private static final double OVER = 1.5 / 16, HALF = 7.0 / 16;

    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.HORIZONTAL,
        new double[] {0, 0, 2, 16, 2, 14}, new double[] {1, 2, 6, 15, 9, 10}, new double[] {0, 9, 1, 16, 11, 15});

    public SunTrackerBlock(Properties properties) {
        super(properties);
    }

    @Override
    public SolarPlane plane(BlockState state, double angle) {
        return new SolarPlane(angle, AXLE + OVER * Math.cos(angle), 0.5 - OVER * Math.sin(angle), HALF);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state);
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return placement().pixel(state, terminal == 0 ? 3 : 13, 1.5, 0);
    }

    /** Its front to the east or the west, so that the axle is right. */
    @Override
    protected BlockState fresh(BlockPlaceContext context) {
        Direction look = context.getHorizontalDirection();
        double yaw = context.getRotation() * Math.PI / 180;
        return defaultBlockState().setValue(FACING, look.getAxis() == Direction.Axis.X ? look.getOpposite()
            : -Math.sin(yaw) > 0 ? Direction.WEST : Direction.EAST);
    }

    /** Whether its axle runs from north to south. */
    static boolean aligned(BlockState state) {
        return state.getValue(FACING).getAxis() == Direction.Axis.X;
    }
}
