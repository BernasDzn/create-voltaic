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
package io.github.bernasdzn.voltaic.gametest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.Create;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.trains.bogey.StandardBogeyBlock;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.graph.EdgePointType;
import com.simibubi.create.content.trains.station.GlobalStation;
import com.simibubi.create.content.trains.station.StationBlockEntity;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackShape;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.creative.CreativeSourceBlockEntity;
import io.github.bernasdzn.voltaic.content.railway.CatenaryBracketBlock;
import io.github.bernasdzn.voltaic.content.railway.GuidewayConnectorBlock;
import io.github.bernasdzn.voltaic.content.railway.GuidewayStationBlock;
import io.github.bernasdzn.voltaic.content.railway.PantographBlock;
import io.github.bernasdzn.voltaic.content.railway.RailBondBlock;
import io.github.bernasdzn.voltaic.content.railway.TractionMotorBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * A straight electric railway along x with a station at each end: the train stands at the eastern one, its
 * nose at it, and sets off west. {@code origin} is the track's western end. With {@code maglev} it is a guideway.
 */
public record RailwayYard(ServerLevel level, BlockPos origin, int length, boolean maglev) {
    public RailwayYard(ServerLevel level, BlockPos origin, int length) {
        this(level, origin, length, false);
    }

    /** From the track up to the contact wire's brackets. */
    static final int WIRE = 8;

    public BlockPos west() {
        return origin.offset(5, 0, 4);
    }

    /** The eastern station; a train of {@code room} blocks fits behind it. */
    public BlockPos east(int room) {
        return origin.offset(length - room - 3, 0, 4);
    }

    BlockPos bond() {
        return origin.offset(length - 2, 0, 1);
    }

    BlockPos source() {
        return origin.offset(length - 2, 0, 5);
    }

    BlockPos bracket(int i) {
        return origin.offset(1 + i, WIRE, 1);
    }

    public void track() {
        BlockState rail = (maglev ? VoltaicBlocks.MAGLEV_TRACK : AllBlocks.TRACK).getDefaultState().setValue(TrackBlock.SHAPE, TrackShape.XO);
        for (int x = 0; x < length; x++) {
            for (int z = -1; z <= 5; z++) {
                level.setBlockAndUpdate(origin.offset(x, -1, z), Blocks.STONE.defaultBlockState());
            }
            level.setBlockAndUpdate(origin.offset(x, 0, 0), rail);
        }
    }

    /** Hangs contact wire over the track from {@code from} to {@code to} blocks from its western end, on a bracket every {@code every} blocks. */
    public void wire(int from, int to, int every) {
        LevelGrid grid = LevelGrid.get(level);
        BlockPos last = null;
        for (int x = from; x <= to; x += every) {
            BlockPos at = origin.offset(x, WIRE, 1);
            for (int y = 0; y <= WIRE; y++) {
                level.setBlockAndUpdate(origin.offset(x, y, 2), Blocks.STONE_BRICKS.defaultBlockState());
            }
            level.setBlockAndUpdate(at, VoltaicBlocks.CATENARY_BRACKET.getDefaultState().setValue(CatenaryBracketBlock.FACING, Direction.NORTH));
            grid.ensureDevice(at, level.getBlockState(at));
            if (last != null) {
                grid.connect(last, 0, at, 0, Wire.Gauge.CONTACT, every);
            }
            last = at;
        }
    }

    /** Joins a supply of {@code volts} to the bracket {@code x} blocks from the western end and to the rails. */
    public void feed(int x, double volts) {
        LevelGrid grid = LevelGrid.get(level);
        BlockPos src = source(), bond = bond(), at = origin.offset(x, WIRE, 1);
        level.setBlockAndUpdate(src, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
        level.setBlockAndUpdate(bond, VoltaicBlocks.RAIL_BOND.getDefaultState().setValue(RailBondBlock.FACING, Direction.NORTH));
        grid.ensureDevice(src, level.getBlockState(src));
        grid.ensureDevice(bond, level.getBlockState(bond));
        volts(volts);
        grid.connect(src, 0, at, 0, Wire.Gauge.HEAVY, 8);
        grid.connect(src, 1, bond, 0, Wire.Gauge.HEAVY, 4);
    }

    public void volts(double volts) {
        volts(source(), volts);
    }

    public void volts(BlockPos source, double volts) {
        CreativeSourceBlockEntity be = (CreativeSourceBlockEntity) level.getBlockEntity(source);
        CompoundTag s = be.settings();
        s.putDouble("voltage", volts);
        be.applySettings(s);
    }

    /** A power station {@code x} blocks from the guideway's western end, with a supply of {@code volts} behind it. */
    public BlockPos power(int x, double volts) {
        LevelGrid grid = LevelGrid.get(level);
        BlockPos shoe = origin.offset(x, 0, 2), at = origin.offset(x, 0, 4), src = origin.offset(x, 0, 5);
        level.setBlockAndUpdate(at, VoltaicBlocks.MAGLEV_POWER_STATION.getDefaultState().setValue(GuidewayStationBlock.FACING, Direction.SOUTH));
        level.setBlockAndUpdate(src, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
        level.setBlockAndUpdate(shoe, VoltaicBlocks.MAGLEV_TRACK_CONNECTOR.getDefaultState().setValue(GuidewayConnectorBlock.FACING, Direction.NORTH));
        grid.ensureDevice(shoe, level.getBlockState(shoe));
        grid.ensureDevice(at, level.getBlockState(at));
        grid.connect(at, GuidewayStationBlock.OUTPUT, shoe, 0, Wire.Gauge.GUIDEWAY, 2);
        grid.ensureDevice(src, level.getBlockState(src));
        volts(src, volts);
        grid.connect(src, 0, at, 0, Wire.Gauge.HEAVY, 2);
        grid.connect(src, 1, at, 1, Wire.Gauge.HEAVY, 2);
        return at;
    }

    public void station(BlockPos at, String name) {
        level.setBlockAndUpdate(at, AllBlocks.TRACK_STATION.getDefaultState());
        CompoundTag tag = level.getBlockEntity(at).saveWithoutMetadata(level.registryAccess());
        tag.put("TargetTrack", NbtUtils.writeBlockPos(new BlockPos(0, 0, -4)));
        tag.putBoolean("TargetDirection", true);
        tag.putUUID("Id", UUID.nameUUIDFromBytes((name + at).getBytes()));
        level.getBlockEntity(at).loadWithComponents(tag, level.registryAccess());
    }

    /**
     * Builds a train behind the station at {@code at}: {@code cars} carriages on two bogeys each, 8 blocks apart,
     * with {@code motors} motors in all and a pantograph on the first.
     */
    public void train(BlockPos at, int cars, int motors) {
        BlockPos rail = at.offset(0, 0, -4);
        for (int c = 0; c < cars; c++) {
            BlockPos nose = rail.offset(1 + c * 11, 1, 0);
            for (int x : new int[] {1, 6}) {
                level.setBlockAndUpdate(nose.offset(x == 1 ? 0 : 6, 0, 0),
                    (maglev ? VoltaicBlocks.MAGLEV_BOGEY : AllBlocks.SMALL_BOGEY).getDefaultState().setValue(StandardBogeyBlock.AXIS, Direction.Axis.X));
            }
            for (int x = -1; x <= 7; x++) {
                for (int z = -1; z <= 1; z++) {
                    level.setBlockAndUpdate(nose.offset(x, 1, z), AllBlocks.RAILWAY_CASING.getDefaultState());
                    boolean wall = z != 0 || x == 7 && c < cars - 1;
                    level.setBlockAndUpdate(nose.offset(x, 2, z), wall ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(nose.offset(x, 3, z), wall ? Blocks.GLASS.defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
                for (int z = -1; z <= 1; z++) {
                    level.setBlockAndUpdate(nose.offset(x, 4, z), Blocks.SMOOTH_STONE.defaultBlockState());
                }
            }
            if (c == 0) {
                cab(nose.offset(-1, 2, 0), Direction.EAST);
                level.setBlockAndUpdate(nose.offset(1, 2, 0), AllBlocks.SEATS.get(DyeColor.RED).getDefaultState());
                if (!maglev) {
                    level.setBlockAndUpdate(nose.offset(3, 5, 0), VoltaicBlocks.PANTOGRAPH.getDefaultState().setValue(PantographBlock.FACING, Direction.WEST));
                }
            }
            if (c == cars - 1) {
                cab(nose.offset(7, 2, 0), Direction.WEST);
            }
            for (int x = 2; x <= 5 && motors > 0; x++, motors--) {
                level.setBlockAndUpdate(nose.offset(x, 2, 0), VoltaicBlocks.TRACTION_MOTOR.getDefaultState()
                    .setValue(TractionMotorBlock.FACING, Direction.WEST));
            }
            level.addFreshEntity(new SuperGlueEntity(level, new AABB(nose.getX() - 1, nose.getY(), nose.getZ() - 1,
                nose.getX() + 8, nose.getY() + 5, nose.getZ() + 2)));
        }
    }

    /** Controls that face {@code back} into the train, and a blaze at them. */
    private void cab(BlockPos at, Direction back) {
        level.setBlockAndUpdate(at, AllBlocks.TRAIN_CONTROLS.getDefaultState().setValue(HorizontalDirectionalBlock.FACING, back));
        level.setBlockAndUpdate(at.relative(back), AllBlocks.BLAZE_BURNER.getDefaultState()
            .setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.SMOULDERING));
    }

    /** Null as long as the station hasn't found the track, or if the train won't hold together. */
    public Train assemble(BlockPos at) {
        StationBlockEntity station = (StationBlockEntity) level.getBlockEntity(at);
        if (station.getStation() == null) {
            return null;
        }
        if (station.getStation().getPresentTrain() == null) {
            station.assemble(new UUID(0, 0));
        }
        return station.getStation().getPresentTrain();
    }

    /** Sends it to the station at {@code to}, loaded or not. */
    public void send(Train train, BlockPos to) {
        for (GlobalStation s : train.graph.getPoints(EdgePointType.STATION)) {
            if (to.equals(s.getBlockEntityPos())) {
                train.navigation.startNavigation(train.navigation.findPathTo(s, Double.MAX_VALUE));
            }
        }
    }

    /** Takes the train and the railway away again. */
    public void clear(Train train) {
        if (train != null) {
            train.invalid = true;
            Create.RAILWAYS.removeTrain(train.id);
        }
        for (BlockPos p : BlockPos.betweenClosed(origin.offset(0, 0, -1), origin.offset(length - 1, WIRE + 1, 5))) {
            if (!level.getBlockState(p).isAir()) {
                level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
            }
        }
    }
}
