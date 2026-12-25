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
package io.github.bernasdzn.voltaic.content.thermopile;

import com.simibubi.create.api.boiler.BoilerHeater;
import com.simibubi.create.content.kinetics.fan.AirCurrent;
import com.simibubi.create.content.kinetics.fan.IAirCurrentSource;
import com.simibubi.create.content.kinetics.fan.processing.AllFanProcessingTypes;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.LitBlazeBurnerBlock;
import io.github.bernasdzn.voltaic.content.board.BoardSurroundings;
import io.github.bernasdzn.voltaic.content.heater.ElectricHeaterBlock;
import io.github.bernasdzn.voltaic.content.heater.ElectricHeaterBlockEntity;
import io.github.bernasdzn.voltaic.content.resistor.ResistorBankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

/**
 * What a thermopile's plates touch. The hot plate is the bottom face; the top and the four sides
 * are fins. Every face has one reservoir: how much heat passes per kelvin and how hot it is there.
 * The faces of the fins share one cold plate, so together they are one reservoir with the sum of
 * their conductances and the mean of their temperatures.
 *
 * @param hotConductance  heat from what is underneath into the hot plate, W/K
 * @param hotTemperature  how hot that is, &deg;C
 * @param coldConductance heat from the fins to what is round them, W/K
 * @param coldTemperature how warm that is, &deg;C
 */
public record HeatContacts(double hotConductance, double hotTemperature, double coldConductance,
                           double coldTemperature) {
    /** One face in still, open air, W/K. */
    static final double STILL_AIR = 1.2;
    /** A face against a wall: a pocket of air that hardly moves. */
    static final double POCKET = 0.15;
    /** A face with something beside it that lets air by. */
    static final double HINDERED = 0.6;
    /** The hot plate standing on a floor. */
    static final double FLOOR = 0.3;
    static final double WATER = 60;
    static final double RUNNING_WATER = 120;
    static final double ICE = 8;
    static final double SNOW = 3;
    /** Rain on a face, times what still air takes. */
    static final double RAIN = 2;
    /** How far a fan is looked for, blocks: Create's fans reach no further. */
    private static final int FAN_REACH = 20;

    private record Contact(double conductance, double temperature) {}

    /** The wind of a fan: how many times what still air takes away, and how warm it is. */
    private record Wind(double factor, double temperature) {}

    /** What the thermopile at {@code pos} touches now. */
    public static HeatContacts of(ServerLevel level, BlockPos pos) {
        double air = BoardSurroundings.ambientAir(level, pos);
        Contact hot = contact(level, pos, Direction.DOWN, air, null, false);
        Wind wind = wind(level, pos, air);
        boolean rain = level.isRainingAt(pos.above());
        double conductance = 0, flow = 0;
        for (Direction side : Direction.values()) {
            if (side == Direction.DOWN) {
                continue;
            }
            Contact c = contact(level, pos, side, air, wind, rain);
            conductance += c.conductance;
            flow += c.conductance * c.temperature;
        }
        return new HeatContacts(hot.conductance, hot.temperature, conductance, flow / conductance);
    }

    private static Contact contact(ServerLevel level, BlockPos pos, Direction side, double air, @Nullable Wind wind,
                                   boolean rain) {
        BlockPos at = pos.relative(side);
        if (!level.isLoaded(at)) {
            return new Contact(side == Direction.DOWN ? FLOOR : STILL_AIR, air);
        }
        BlockState state = level.getBlockState(at);
        Contact source = source(level, at, state);
        if (source != null) {
            return source;
        }
        FluidState fluid = state.getFluidState();
        if (fluid.is(FluidTags.WATER)) {
            // ground water is a little cooler than the air, and never ice
            return new Contact(fluid.isSource() ? WATER : RUNNING_WATER, Math.max(2, Math.min(30, air - 5)));
        }
        Block b = state.getBlock();
        if (b == Blocks.ICE || b == Blocks.FROSTED_ICE) {
            return new Contact(ICE, -5);
        }
        if (b == Blocks.PACKED_ICE) {
            return new Contact(ICE, -10);
        }
        if (b == Blocks.BLUE_ICE) {
            return new Contact(ICE, -20);
        }
        if (b == Blocks.SNOW_BLOCK || b == Blocks.POWDER_SNOW) {
            return new Contact(SNOW, -2);
        }
        boolean shut = state.isFaceSturdy(level, at, side.getOpposite());
        if (side == Direction.DOWN) {
            return new Contact(shut ? FLOOR : STILL_AIR, air);
        }
        if (shut) {
            return new Contact(POCKET, air);
        }
        double open = state.getCollisionShape(level, at).isEmpty() ? STILL_AIR : HINDERED;
        if (rain) {
            open *= RAIN;
        }
        return wind == null ? new Contact(open, air) : new Contact(open * wind.factor, wind.temperature);
    }

    /** A block that gives off heat, as a metal plate held against it feels it, or null. */
    @Nullable
    private static Contact source(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir()) {
            return null;
        }
        Block b = state.getBlock();
        if (state.getFluidState().is(FluidTags.LAVA) || b == Blocks.LAVA_CAULDRON) {
            return new Contact(3, 1100);
        }
        if (b instanceof CampfireBlock) {
            return !state.getValue(CampfireBlock.LIT) ? null : new Contact(1, b == Blocks.SOUL_CAMPFIRE ? 600 : 650);
        }
        if (b == Blocks.FIRE) {
            return new Contact(0.9, 700);
        }
        if (b == Blocks.SOUL_FIRE) {
            return new Contact(0.9, 640);
        }
        if (b == Blocks.MAGMA_BLOCK) {
            return new Contact(0.8, 480);
        }
        if (b instanceof AbstractFurnaceBlock) {
            return state.getValue(AbstractFurnaceBlock.LIT) ? new Contact(0.8, 320) : null;
        }
        if (b instanceof LitBlazeBurnerBlock) {
            return new Contact(1, 650);
        }
        if (b instanceof BlazeBurnerBlock) {
            return switch (state.getValue(BlazeBurnerBlock.HEAT_LEVEL)) {
                case NONE -> null;
                case SMOULDERING -> new Contact(1.1, 300);
                case FADING -> new Contact(1.1, 480);
                case KINDLED -> new Contact(1.15, 620);
                case SEETHING -> new Contact(1.15, 1100);
            };
        }
        if (b instanceof ElectricHeaterBlock) {
            if (!(level.getBlockEntity(pos) instanceof ElectricHeaterBlockEntity heater) || heater.warmth() < 0.01) {
                return null;
            }
            double rise = state.getValue(ElectricHeaterBlock.SUPERHEAT) ? 1000 : 600;
            // what a glowing coil gives off grows with the fourth power of how hot it is
            return new Contact(1.1, 20 + rise * Math.pow(heater.warmth(), 0.25));
        }
        if (state.hasBlockEntity() && level.getBlockEntity(pos) instanceof ResistorBankBlockEntity bank) {
            return bank.temperatureC() < 25 ? null : new Contact(0.8, bank.temperatureC());
        }
        // whatever else Create heats boilers with, from other mods too
        float heat = BoilerHeater.findHeat(level, pos, state);
        return heat < 0 ? null : new Contact(1, heat >= 2 ? 1100 : heat >= 1 ? 620 : 400);
    }

    /** The strongest wind an Encased Fan (or anything like it) blows or draws over the fins, or null. */
    @Nullable
    private static Wind wind(ServerLevel level, BlockPos pos, double air) {
        Wind best = null;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (Direction side : Direction.values()) {
            if (side == Direction.DOWN) {
                continue;
            }
            for (int i = 1; i <= FAN_REACH; i++) {
                at.setWithOffset(pos, side.getStepX() * i, side.getStepY() * i, side.getStepZ() * i);
                if (!level.isLoaded(at)) {
                    break;
                }
                BlockState state = level.getBlockState(at);
                if (state.isAir()) {
                    continue;
                }
                if (state.hasBlockEntity() && level.getBlockEntity(at) instanceof IAirCurrentSource fan) {
                    AirCurrent current = fan.getAirCurrent();
                    if (fan.getAirflowOriginSide() == side.getOpposite() && current != null && fan.getSpeed() != 0
                        && !fan.isSourceRemoved() && (i == 1 || current.maxDistance > i - 1.5)) {
                        Wind w = wind(Math.abs(fan.getSpeed()), i == 1 ? null : current.getTypeAt(i - 1.5f), air);
                        if (best == null || w.factor > best.factor) {
                            best = w;
                        }
                    }
                    break;
                }
                if (state.isCollisionShapeFullBlock(level, at)) {
                    break;
                }
            }
        }
        return best;
    }

    private static Wind wind(double rpm, @Nullable FanProcessingType type, double air) {
        double factor = 1 + 4 * Math.pow(Math.min(rpm, 256) / 256, 0.6);
        if (type == AllFanProcessingTypes.BLASTING) {
            return new Wind(factor, 300);
        }
        if (type == AllFanProcessingTypes.SMOKING) {
            return new Wind(factor, 150);
        }
        if (type == AllFanProcessingTypes.HAUNTING) {
            return new Wind(factor, 120);
        }
        if (type == AllFanProcessingTypes.SPLASHING) {
            return new Wind(factor * RAIN, Math.max(2, air - 5)); // spray
        }
        return new Wind(factor, air);
    }
}
