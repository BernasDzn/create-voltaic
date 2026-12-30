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

import io.github.bernasdzn.voltaic.content.board.BoardSurroundings;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarPanelDevice;
import io.github.bernasdzn.voltaic.solver.solar.Sky;
import io.github.bernasdzn.voltaic.solver.solar.SolarCells;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/** What of the game's sun reaches a panel. */
public final class Daylight {
    private static final int INTERVAL = 20;
    /** How far a shadow falls, blocks. */
    private static final int FAR = 64;
    /** Of the light, what a block of these lets through; and what grass and flowers do. */
    private static final double GLASS = 0.9, LEAVES = 0.3, WATER = 0.75, PLANT = 0.6;

    private Daylight() {}

    /** The sky over {@code level} as it is now. */
    public static Sky sky(ServerLevel level) {
        return level.dimensionType().hasSkyLight() ? Sky.of(level.getSunAngle(1), level.getRainLevel(1), level.getThunderLevel(1)) : Sky.NONE;
    }

    /** Once a second, while the grid stands still: moves the sun on for every panel, also those whose chunks are far away. */
    public static void service(ServerLevel level, ElectricalGrid grid) {
        if (level == null || level.getGameTime() % INTERVAL != 0) {
            return;
        }
        Sky sky = null;
        for (Device d : grid.devices()) {
            if (d instanceof SolarPanelDevice panel) {
                sky = sky == null ? sky(level) : sky;
                panel.setSky(sky);
            }
        }
    }

    /** Looks where the shadows of the things around fall on the panel at {@code pos}. */
    static void look(ServerLevel level, BlockPos pos, BlockState state, SolarPlane plane, SolarPanelDevice panel) {
        double open = level.getBrightness(LightLayer.SKY, pos) / 15.0;
        panel.setOpenSky(open * open);
        // 120 lm of daylight are a watt
        int lamps = level.getBrightness(LightLayer.BLOCK, pos);
        panel.setLamps(lamps == 0 ? 0 : 0.5 * Math.pow(2, lamps / 1.5) / 120);
        panel.setAir(BoardSurroundings.ambientAir(level, pos));

        Sky sky = panel.sky();
        Vec3 sun = new Vec3(sky.x(), sky.y(), 0), out = plane.normal(state.getValue(SolarBlock.FACING));
        boolean shines = sky.direct() > 0 && sky.y() > 0 && out.dot(sun) > 0.01;
        for (int k = 0; k < SolarCells.STRIPS; k++) {
            double least = 1;
            if (shines) {
                double t = (k + 0.5) * 2 / SolarCells.STRIPS - 1;
                for (double x = 0.25; x < 1 && least > 0; x += 0.5) { // cells in series: the darkest one counts
                    Vec3 at = ((SolarBlock) state.getBlock()).placement().toBlock(state, plane.at(x, t)).add(out.scale(0.01));
                    least = Math.min(least, through(level, pos, at.add(Vec3.atLowerCornerOf(pos)), sun));
                }
            }
            panel.setShade(k, least);
        }
    }

    /** How much of the sun's light comes all the way to {@code from}, 0 to 1; what stands at {@code own} doesn't count. */
    static double through(ServerLevel level, BlockPos own, Vec3 from, Vec3 sun) {
        double light = 1;
        int x = own.getX(), y = own.getY(), z = own.getZ();
        int stepX = sun.x > 0 ? 1 : -1;
        double perX = Math.abs(sun.x) < 1e-9 ? 1e9 : 1 / Math.abs(sun.x), perY = 1 / sun.y;
        double nextX = Math.abs(sun.x) < 1e-9 ? 1e9 : (sun.x > 0 ? x + 1 - from.x : from.x - x) * perX;
        double nextY = (y + 1 - from.y) * perY;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        LevelChunk chunk = null;
        int top = Integer.MAX_VALUE;
        for (double gone = 0; gone < FAR && light > 0.01; ) {
            // on into the next block: the sun stands due east or west, so never to the north or south
            if (nextX < nextY) {
                x += stepX;
                gone = nextX;
                nextX += perX;
                top = Integer.MAX_VALUE;
            } else {
                y++;
                gone = nextY;
                nextY += perY;
            }
            if (chunk == null || chunk.getPos().x != x >> 4) {
                chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
                if (chunk == null) {
                    return light; // what isn't there throws no shadow
                }
            }
            if (top == Integer.MAX_VALUE) {
                top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
            }
            if (y > top) {
                if (sun.x == 0 || y >= level.getMaxBuildHeight()) {
                    return light;
                }
                continue;
            }
            light *= passes(level, q.set(x, y, z), chunk.getBlockState(q), from, sun);
        }
        return light;
    }

    private static double passes(ServerLevel level, BlockPos pos, BlockState state, Vec3 from, Vec3 sun) {
        if (state.isAir() || state.getRenderShape() == RenderShape.INVISIBLE && state.getFluidState().isEmpty()) { // (a barrier)
            return 1;
        }
        double wet = state.getFluidState().is(FluidTags.WATER) ? WATER : 1;
        if (state.getBlock() instanceof SolarBlock block) {
            double angle = level.getBlockEntity(pos) instanceof SolarPanelBlockEntity be ? be.angle() : 0;
            Vec3 at = from.subtract(Vec3.atLowerCornerOf(pos)), a = block.placement().toModel(state, at),
                b = block.placement().toModel(state, at.add(sun));
            return block.plane(state, angle).stops(a, b.subtract(a)) ? 0 : wet;
        }
        if (state.is(BlockTags.LEAVES)) {
            return LEAVES;
        }
        double clear = state.is(Tags.Blocks.GLASS_BLOCKS_TINTED) ? 0
            : state.getBlock() instanceof HalfTransparentBlock || state.is(Tags.Blocks.GLASS_BLOCKS) || state.is(Tags.Blocks.GLASS_PANES) ? GLASS : 0;
        if (clear == 0 && state.isSolidRender(level, pos)) {
            return 0;
        }
        VoxelShape shape = state.getShape(level, pos);
        if (shape.isEmpty() || shape.clip(from, from.add(sun.scale(FAR + 2)), pos) == null) {
            return wet;
        }
        return wet * (clear > 0 ? clear : state.getCollisionShape(level, pos).isEmpty() ? PLANT : 0);
    }

    /** Light on the face of a panel at {@code angle} if nothing but what shades {@code panel} now stood in its way, W/m&sup2;. */
    static double brightness(SolarPanelDevice panel, BlockState state, double angle) {
        Vec3 n = ((SolarBlock) state.getBlock()).plane(state, angle).normal(state.getValue(SolarBlock.FACING));
        double sun = (panel.shade(0) + panel.shade(1) + panel.shade(2)) / 3;
        return panel.sky().on(n.x, n.y, n.z, sun, panel.openSky());
    }
}
