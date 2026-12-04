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
package io.github.bernasdzn.voltaic.content.earthing;

import io.github.bernasdzn.voltaic.solver.grid.device.EarthElectrodeDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the ground is made of, electrically: each block's resistivity, and how deep an earth
 * rod can be driven into it. The figures are the usual ranges for each kind of ground
 * (wet marsh and clay conduct well, loam fairly, dry sand and gravel badly, rock and ice
 * hardly at all), lower where the ground is wet: within four blocks of water, as farmland
 * reckons it.
 */
public final class Soil {
    private Soil() {}

    /** How deep a stake is driven at most, blocks (two 1.5 m rod sections). */
    public static final int MAX_DEPTH = 3;

    /** A kind of ground: its resistivity dry and wet (Ω·m), and whether a rod can be driven into it. */
    public enum Kind {
        MARSH(15, 10, true),
        CLAY(60, 20, true),
        LOAM(150, 50, true),
        TILLED(100, 30, true),
        SAND(1500, 200, true),
        GRAVEL(3000, 500, true),
        SOUL(800, 300, true),
        SNOW(50_000, 50_000, true),
        ROCK(3000, 1000, false),
        NETHER_ROCK(5000, 5000, false),
        END_STONE(10_000, 10_000, false),
        ICE(100_000, 100_000, false),
        /** Wood, wool, glass, metal casings: nothing a rod bites into, and nothing a body's feet get earthed through. */
        NOT_GROUND(1e7, 1e7, false);

        public final double dry, wet;
        public final boolean drivable;

        Kind(double dry, double wet, boolean drivable) {
            this.dry = dry;
            this.wet = wet;
            this.drivable = drivable;
        }

        public String translationKey() {
            return "voltaic.soil." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static Kind kind(BlockState s) {
        if (s.is(Blocks.MUD) || s.is(Blocks.MUDDY_MANGROVE_ROOTS)) {
            return Kind.MARSH;
        }
        if (s.is(Blocks.CLAY)) {
            return Kind.CLAY;
        }
        if (s.is(Blocks.FARMLAND)) {
            return Kind.TILLED;
        }
        if (s.is(BlockTags.DIRT) || s.is(Blocks.DIRT_PATH)) {
            return Kind.LOAM;
        }
        if (s.is(BlockTags.SAND)) {
            return Kind.SAND;
        }
        if (s.is(Blocks.GRAVEL) || s.is(Blocks.SUSPICIOUS_GRAVEL)) {
            return Kind.GRAVEL;
        }
        if (s.is(Blocks.SOUL_SAND) || s.is(Blocks.SOUL_SOIL)) {
            return Kind.SOUL;
        }
        if (s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW)) {
            return Kind.SNOW;
        }
        if (s.is(BlockTags.ICE)) {
            return Kind.ICE;
        }
        if (s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.STONE_ORE_REPLACEABLES)
            || s.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.BEDROCK)
            || s.is(BlockTags.TERRACOTTA) || s.is(Blocks.SANDSTONE) || s.is(Blocks.RED_SANDSTONE)) {
            return Kind.ROCK;
        }
        if (s.is(BlockTags.BASE_STONE_NETHER) || s.is(Blocks.NETHERRACK)) {
            return Kind.NETHER_ROCK;
        }
        if (s.is(Blocks.END_STONE)) {
            return Kind.END_STONE;
        }
        return Kind.NOT_GROUND;
    }

    /** Whether the ground at {@code pos} is wet: water within four blocks, level with it or one above. */
    public static boolean wet(LevelReader level, BlockPos pos, BlockState s) {
        if (s.is(Blocks.MUD) || s.is(Blocks.MUDDY_MANGROVE_ROOTS)) {
            return true;
        }
        if (s.is(Blocks.FARMLAND) && s.getValue(FarmBlock.MOISTURE) > 0) {
            return true;
        }
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-4, 0, -4), pos.offset(4, 1, 4))) {
            if (level.getFluidState(p).is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }

    /** Resistivity of the ground at {@code pos}, Ω·m. */
    public static double resistivity(LevelReader level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        Kind k = kind(s);
        return k.drivable || k == Kind.ROCK ? (wet(level, pos, s) ? k.wet : k.dry) : k.dry;
    }

    /**
     * What a stake standing at {@code stake} is driven into: its length (m), the effective
     * resistivity along it (Ω·m: its segments' conductances add, so it is the length over
     * the sum of each metre's length over its resistivity), and the top layer's kind and wetness.
     */
    public record Survey(double length, double resistivity, Kind top, boolean wet) {}

    public static Survey survey(LevelReader level, BlockPos stake) {
        double sumLOverRho = 0;
        int depth = 0;
        BlockPos first = stake.below();
        BlockState firstState = level.getBlockState(first);
        Kind top = kind(firstState);
        boolean topWet = wet(level, first, firstState);
        for (int k = 1; k <= MAX_DEPTH; k++) {
            BlockPos p = stake.below(k);
            BlockState s = level.getBlockState(p);
            Kind kind = kind(s);
            if (!kind.drivable) {
                break;
            }
            sumLOverRho += 1.0 / (wet(level, p, s) ? kind.wet : kind.dry);
            depth = k;
        }
        if (depth == 0) {
            // nothing to drive into: the stake only bears on the surface of what it stands on
            double rho = top.drivable || top == Kind.ROCK ? (topWet ? top.wet : top.dry) : top.dry;
            return new Survey(EarthElectrodeDevice.MIN_LENGTH, rho, top, topWet);
        }
        return new Survey(depth, depth / sumLOverRho, top, topWet);
    }
}
