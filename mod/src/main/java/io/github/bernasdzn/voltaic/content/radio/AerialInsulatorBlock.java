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
package io.github.bernasdzn.voltaic.content.radio;

import java.util.EnumMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The porcelain aerial insulator. Its pin goes into whatever it is mounted on and its wire eye
 * stands out from it: up from a mast top or a floor, out from a wall (the lead-in of a house
 * aerial), or down from a ceiling or the underside of a mast. {@code facing} is the way the
 * eye points; the model is authored pointing up and tipped like a lightning rod.
 */
public class AerialInsulatorBlock extends RadioJunctionBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** The wire eye's centre, this far out from the mounting face along the pin. */
    private static final double EYE = 13 / 16.0;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction d : Direction.values()) {
            SHAPES.put(d, box(d, 5, 0, 5, 11, 15, 11));
        }
    }

    AerialInsulatorBlock(Properties properties) {
        super(properties, Shapes.block(), new Vec3(0.5, EYE, 0.5), false);
        // pointing up: insulators from older saves stood on mast tops
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = wet(defaultBlockState().setValue(FACING, context.getClickedFace()), context);
        return canSurvive(state, context.getLevel(), context.getClickedPos()) ? state : null;
    }

    /**
     * Held by a sturdy face of the block it is on, or by a mast's top or underside (its pin goes
     * into the pole; a mast's side is too thin and too far in to take one).
     */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos support = pos.relative(facing.getOpposite());
        BlockState s = level.getBlockState(support);
        return facing.getAxis().isVertical() && s.getBlock() instanceof AerialMastBlock
            || s.isFaceSturdy(level, support, facing);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == state.getValue(FACING).getOpposite() && !canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        flow(state, level, pos);
        return state;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return point(state.getValue(FACING), 8, EYE * 16, 8);
    }

    /**
     * A point of the upright model, in pixels, in the block mounted pointing {@code facing}, as the
     * blockstate draws it: up as authored, down x=180, north x=90, then y=90 per quarter turn
     * clockwise for east, south and west (as a lightning rod).
     */
    static Vec3 point(Direction facing, double x, double y, double z) {
        double px = x / 16 - 0.5, py = y / 16 - 0.5, pz = z / 16 - 0.5;
        Vec3 p = switch (facing) {
            case UP -> new Vec3(px, py, pz);
            case DOWN -> new Vec3(px, -py, -pz);
            // x=90 tips the top to the north: (x, y, z) -> (x, z, -y), then turns about Y
            default -> {
                double nx = px, ny = pz, nz = -py;
                for (int i = 0; i < turns(facing); i++) { // y=90: north -> east
                    double t = nx;
                    nx = -nz;
                    nz = t;
                }
                yield new Vec3(nx, ny, nz);
            }
        };
        return p.add(0.5, 0.5, 0.5);
    }

    private static int turns(Direction facing) {
        return switch (facing) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
    }

    private static VoxelShape box(Direction facing, double x1, double y1, double z1, double x2, double y2, double z2) {
        Vec3 a = point(facing, x1, y1, z1);
        Vec3 b = point(facing, x2, y2, z2);
        return Shapes.box(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z),
            Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z));
    }
}
