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

import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.Tunable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A panel that stands still, tilted as a hand sets it: from flat to upright, with its whole row. */
public class SolarPanelBlock extends SolarBlock implements Tunable {
    /** In steps of 22.5 degrees towards the front. */
    public static final IntegerProperty TILT = IntegerProperty.create("tilt", 0, 4);
    private static final int UPRIGHT = 4;

    /** As the models have it (art/tools/kit/solar.py). */
    private static final SolarPlane[] PLANES = {
        SolarPlane.px(0, 5.5, 8, 8), SolarPlane.px(22.5, 7.5, 8, 8), SolarPlane.px(45, 9, 8, 8), SolarPlane.px(67.5, 8, 8, 8),
        SolarPlane.px(90, 9.5, 14, 6.5)
    };
    private static final Placement.ShapeCache[] SHAPES = {
        shape(new double[] {0, 0, 2, 16, 5, 14}, new double[] {0, 5, 0, 16, 6, 16}),
        shape(new double[] {0, 0, 2, 16, 3, 14}, new double[] {0, 4, 0.5, 16, 6, 4.5}, new double[] {0, 5.5, 4.5, 16, 8, 8},
            new double[] {0, 7, 8, 16, 9.5, 11.5}, new double[] {0, 8.5, 11.5, 16, 11, 15.5}),
        shape(new double[] {0, 0, 2, 16, 3, 14}, new double[] {0, 3, 2, 16, 7, 5}, new double[] {0, 5.5, 5, 16, 9.5, 8},
            new double[] {0, 8.5, 8, 16, 12.5, 11}, new double[] {0, 11.5, 11, 16, 15, 14}),
        shape(new double[] {0, 0, 2, 16, 3, 14}, new double[] {0, 0.5, 4.5, 16, 8, 8}, new double[] {0, 8, 8, 16, 15.5, 11.5}),
        shape(new double[] {0, 0, 13, 16, 16, 16})
    };

    public SolarPanelBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(TILT, 0));
    }

    private static Placement.ShapeCache shape(double[]... boxes) {
        return new Placement.ShapeCache(Placement.HORIZONTAL, boxes);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TILT);
    }

    @Override
    public SolarPlane plane(BlockState state, double angle) {
        return PLANES[state.getValue(TILT)];
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(TILT)].get(state);
    }

    @Override
    protected boolean alike(BlockState a, BlockState b) {
        return super.alike(a, b) && a.getValue(TILT).equals(b.getValue(TILT));
    }

    /** Flat on the ground, its terminals towards the player; upright against a wall. */
    @Override
    protected BlockState fresh(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return face.getAxis().isHorizontal() ? defaultBlockState().setValue(FACING, face).setValue(TILT, UPRIGHT)
            : defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return state.getValue(TILT) == UPRIGHT ? placement().pixel(state, terminal == 0 ? 3 : 13, 1.5, 11) : super.terminalAnchor(state, terminal);
    }

    // ---- the tilt -------------------------------------------------------------------

    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        return Dial.live(Tunable.title("solar_panel"), UPRIGHT, state.getValue(TILT), i -> Component.translatable("voltaic.tuning.solar_panel." + i));
    }

    /** The row tilts as one, and stays joined. */
    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        for (BlockPos at : row(level, pos)) {
            level.setBlock(at, level.getBlockState(at).setValue(TILT, step), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        level.playSound(null, pos, SoundEvents.ITEM_FRAME_ROTATE_ITEM, SoundSource.BLOCKS, 0.7f, 0.8f + 0.1f * step);
    }
}
