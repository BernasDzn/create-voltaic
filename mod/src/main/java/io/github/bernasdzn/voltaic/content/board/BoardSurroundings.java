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
package io.github.bernasdzn.voltaic.content.board;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import io.github.bernasdzn.voltaic.content.arcfurnace.ArcFurnaceBlockEntity;
import io.github.bernasdzn.voltaic.content.heater.ElectricHeaterBlock;
import io.github.bernasdzn.voltaic.content.heater.ElectricHeaterBlockEntity;
import io.github.bernasdzn.voltaic.content.magnet.Ferrous;
import io.github.bernasdzn.voltaic.content.resistor.ResistorBankBlockEntity;
import io.github.bernasdzn.voltaic.solver.board.Surroundings;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the world around a placed board does to its sensors (see {@link Surroundings}): the air
 * temperature from the biome, the time of day and nearby heat sources, the light from the sky
 * and from lamps, and the iron (or copper) beside a search coil.
 */
public final class BoardSurroundings {
    private BoardSurroundings() {}

    /** Reach of the heat scan, blocks each way. */
    private static final int HEAT_REACH = 2;
    /** Reach of the iron scan, blocks each way. */
    private static final int IRON_REACH = 3;

    private static final Set<Block> CONDUCTORS = Set.of(Blocks.COPPER_BLOCK, Blocks.EXPOSED_COPPER,
        Blocks.WEATHERED_COPPER, Blocks.OXIDIZED_COPPER, Blocks.CUT_COPPER, Blocks.EXPOSED_CUT_COPPER,
        Blocks.WEATHERED_CUT_COPPER, Blocks.OXIDIZED_CUT_COPPER, Blocks.WAXED_COPPER_BLOCK,
        Blocks.WAXED_EXPOSED_COPPER, Blocks.WAXED_WEATHERED_COPPER, Blocks.WAXED_OXIDIZED_COPPER,
        Blocks.WAXED_CUT_COPPER, Blocks.WAXED_EXPOSED_CUT_COPPER, Blocks.WAXED_WEATHERED_CUT_COPPER,
        Blocks.WAXED_OXIDIZED_CUT_COPPER, Blocks.GOLD_BLOCK, Blocks.RAW_COPPER_BLOCK, Blocks.RAW_GOLD_BLOCK);
    private static final Set<Block> CONDUCTOR_ORES = Set.of(Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE,
        Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE, Blocks.NETHER_GOLD_ORE);

    /** The surroundings of the board at {@code pos}: all three readings. */
    public static Surroundings of(ServerLevel level, BlockPos pos) {
        return of(level, pos, true, true, true);
    }

    /** As {@link #of(ServerLevel, BlockPos)}, scanning only what is wanted (the rest are the defaults). */
    public static Surroundings of(ServerLevel level, BlockPos pos, boolean heat, boolean light, boolean iron) {
        double ambient = heat ? temperature(level, pos) : Surroundings.DEFAULT.ambientCelsius();
        double lux = light ? lux(level, pos) : Surroundings.DEFAULT.lux();
        double ferrous = iron ? ferrous(level, pos) : 0;
        return new Surroundings(ambient, lux, ferrous);
    }

    // ---- sun ----------------------------------------------------------------------------

    /** Height of the sun: 1 at noon, 0 at dusk and dawn, -1 at midnight. */
    static double sunHeight(ServerLevel level) {
        return Math.cos(level.getSunAngle(1f));
    }

    // ---- temperature --------------------------------------------------------------------

    /** Air temperature at the board, degrees Celsius: weather and heat sources included. */
    public static double temperature(ServerLevel level, BlockPos pos) {
        double ambient = ambientAir(level, pos);
        double best = 0, others = 0, cold = 0;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int dx = -HEAT_REACH; dx <= HEAT_REACH; dx++) {
            for (int dy = -HEAT_REACH; dy <= HEAT_REACH; dy++) {
                for (int dz = -HEAT_REACH; dz <= HEAT_REACH; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    q.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    BlockState state = level.getBlockState(q);
                    if (state.isAir()) {
                        continue;
                    }
                    double surface = surfaceTemperature(level, q, state);
                    if (Double.isNaN(surface)) {
                        continue;
                    }
                    double effect = (surface - ambient) / (dx * dx + dy * dy + dz * dz);
                    if (effect > 0) {
                        if (effect > best) {
                            others += best;
                            best = effect;
                        } else {
                            others += effect;
                        }
                    } else {
                        cold = Math.min(cold, effect);
                    }
                }
            }
        }
        return ambient + best + 0.25 * others + cold;
    }

    /** The air at the board with no heat source near: biome, day and night, rain. */
    public static double ambientAir(ServerLevel level, BlockPos pos) {
        double base = level.getBiome(pos).value().getBaseTemperature();
        double t = 20 + (base - 0.8) * 20;
        if (level.dimensionType().hasSkyLight() && level.canSeeSky(pos.above())) {
            t += 3 * sunHeight(level);
            if (level.isRaining()) {
                t -= 3;
            }
        }
        return t;
    }

    /** Surface temperature of a block that gives off heat or cold, or NaN for one that doesn't. */
    private static double surfaceTemperature(ServerLevel level, BlockPos pos, BlockState state) {
        Block b = state.getBlock();
        if (b == Blocks.LAVA) {
            return 250;
        }
        if (b == Blocks.FIRE) {
            return 300;
        }
        if (b == Blocks.SOUL_FIRE) {
            return 250;
        }
        if (b == Blocks.CAMPFIRE) {
            return state.getValue(CampfireBlock.LIT) ? 200 : Double.NaN;
        }
        if (b == Blocks.SOUL_CAMPFIRE) {
            return state.getValue(CampfireBlock.LIT) ? 180 : Double.NaN;
        }
        if (b == Blocks.MAGMA_BLOCK) {
            return 90;
        }
        if (b instanceof AbstractFurnaceBlock) {
            return state.getValue(AbstractFurnaceBlock.LIT) ? 70 : Double.NaN;
        }
        if (b instanceof ElectricHeaterBlock) {
            if (level.getBlockEntity(pos) instanceof ElectricHeaterBlockEntity heater) {
                double w = heater.warmth();
                if (w < 0.01) {
                    return Double.NaN; // a cold heater is just a block
                }
                double t = 20 + w * 140;
                if (state.getValue(ElectricHeaterBlock.SUPERHEAT)) {
                    t += w * 120;
                }
                return t;
            }
            return Double.NaN;
        }
        if (b instanceof BlazeBurnerBlock) {
            return switch (state.getValue(BlazeBurnerBlock.HEAT_LEVEL)) {
                case SMOULDERING -> 60;
                case FADING -> 90;
                case KINDLED -> 140;
                case SEETHING -> 260;
                default -> Double.NaN;
            };
        }
        if (b == Blocks.ICE) {
            return -5;
        }
        if (b == Blocks.PACKED_ICE) {
            return -10;
        }
        if (b == Blocks.BLUE_ICE) {
            return -20;
        }
        if (b == Blocks.SNOW_BLOCK) {
            return -2;
        }
        if (b == Blocks.POWDER_SNOW) {
            return -5;
        }
        if (state.hasBlockEntity()) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof ArcFurnaceBlockEntity furnace) {
                return furnace.isArcing() ? 20 + Math.min(400, furnace.readoutPower() / 200.0) : Double.NaN;
            }
            if (be instanceof ResistorBankBlockEntity bank) {
                return bank.temperatureC();
            }
        }
        return Double.NaN;
    }

    // ---- light --------------------------------------------------------------------------

    /** Illuminance at the board, lux. */
    public static double lux(ServerLevel level, BlockPos pos) {
        int lb = level.getBrightness(LightLayer.BLOCK, pos);
        double blockLux = lb <= 0 ? 0 : 0.5 * Math.pow(2, lb / 1.5);
        double skyLux = 0;
        if (level.dimensionType().hasSkyLight()) {
            int ls = level.getBrightness(LightLayer.SKY, pos);
            if (ls > 0) {
                double h = sunHeight(level);
                double daylight = Math.max(0, Math.min(1, h));
                double twilight = Math.max(0, Math.min(1, 1 - Math.abs(h) / 0.15));
                double weather = 1 - 0.7 * level.getRainLevel(1f) - 0.2 * level.getThunderLevel(1f);
                double f = ls / 15.0;
                skyLux = f * f * (0.2 + 400 * twilight + 30000 * daylight) * Math.max(0.1, weather);
            }
        }
        return skyLux + blockLux;
    }

    // ---- iron ---------------------------------------------------------------------------

    /** The fractional rise of a search coil's inductance at the board: iron raises it, copper and gold lower it. */
    public static double ferrous(ServerLevel level, BlockPos pos) {
        double sum = 0;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int dx = -IRON_REACH; dx <= IRON_REACH; dx++) {
            for (int dy = -IRON_REACH; dy <= IRON_REACH; dy++) {
                for (int dz = -IRON_REACH; dz <= IRON_REACH; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    q.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    BlockState state = level.getBlockState(q);
                    if (state.isAir()) {
                        continue;
                    }
                    double fraction = Ferrous.fraction(state);
                    if (fraction == 0) {
                        Block b = state.getBlock();
                        fraction = CONDUCTORS.contains(b) ? -0.4 : CONDUCTOR_ORES.contains(b) ? -0.1 : 0;
                    }
                    if (fraction != 0) {
                        double r2 = dx * dx + dy * dy + dz * dz;
                        sum += fraction * 0.05 / (1 + r2 * r2 * r2);
                    }
                }
            }
        }
        return Math.max(-0.5, sum);
    }
}
