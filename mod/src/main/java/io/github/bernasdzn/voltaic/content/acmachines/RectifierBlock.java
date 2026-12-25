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
package io.github.bernasdzn.voltaic.content.acmachines;

import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.RectifierLink;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A mercury-arc rectifier: turns 240 V AC into 120 V DC, up to 10 kW, so an AC
 * grid can feed the refinery and charge battery banks. The anodes on top take
 * the AC (port 0); the cathode bus at the back gives DC (port 1). The arc only
 * conducts one way, so a battery on the DC side can't drive it backwards. The
 * bulb glows violet while the arc is struck.
 */
public class RectifierBlock extends Block implements IBE<RectifierBlockEntity>, ElectricalBlock, PlacedBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final double AC_VOLTAGE = 240;
    public static final double DC_VOLTAGE = 120;
    public static final double RATED_WATTS = 10_000;

    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 16, 16);

    public RectifierBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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
        return SHAPE;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        throw new UnsupportedOperationException("the rectifier has two devices");
    }

    @Override
    public int auxPortStart(BlockState state) {
        return 1;
    }

    @Override
    public Device[] createDevices(long id, long auxId, BlockState state) {
        RectifierLink link = new RectifierLink(id, auxId, AC_VOLTAGE, DC_VOLTAGE, RATED_WATTS);
        return new Device[] {link.acSide(), link.dcSide()};
    }

    /** Port 0 (AC) at the anode terminals up top; port 1 (DC) at the cathode bus below. */

    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    /** AC goes in and DC comes out. */
    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return switch (terminal) {
            case 0 -> "voltaic.terminal.ac_a";
            case 1 -> "voltaic.terminal.ac_b";
            case 2 -> "voltaic.terminal.dc_pos";
            default -> "voltaic.terminal.dc_neg";
        };
    }

    @Override
    public double terminalWidth(BlockState state, int terminal) {
        return 2;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return placement().pixel(state, 8, 15, port == 0 ? 2 : 14);
    }

    /** Terminal posts on the four corner columns: AC on the front pair, DC on the back; + on the lower model X. */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        double x = terminal % 2 == 0 ? 2 : 14;
        double z = terminal < 2 ? 2 : 14;
        return placement().pixel(state, x, 15, z);
    }

    /** A metal frame round its windings: its earth terminal is on the side of the plinth, at the back. */
    @Override
    public double frameRating(BlockState state) {
        return AC_VOLTAGE;
    }

    @Override
    public Vec3 frameAnchor(BlockState state) {
        return placement().pixel(state, 0, 1.25, 13);
    }

    @Override
    public Class<RectifierBlockEntity> getBlockEntityClass() {
        return RectifierBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends RectifierBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.RECTIFIER.get();
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }
}
