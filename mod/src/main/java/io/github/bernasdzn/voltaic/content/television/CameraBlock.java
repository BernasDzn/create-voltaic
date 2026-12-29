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
package io.github.bernasdzn.voltaic.content.television;

import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.solver.television.SignalDevice;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.Tunable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A television camera on its stand. A click points it the way the player looks; holding right-click on it and dragging turns
 * the lens from wide to narrow. Its viewfinder shows what goes out.
 */
public class CameraBlock extends TelevisionBlock<CameraBlockEntity> implements TelevisionPart, Tunable {
    /** Angles of the lens, degrees across the picture. */
    public static final int[] ANGLES = {90, 75, 60, 50, 40, 30, 22, 16, 11, 8};
    /** What the head turns about, pixels (art/tools/kit/television.py). */
    public static final double PIVOT_Y = 11;

    public CameraBlock(Properties properties) {
        super(properties, new double[] {3, 0, 3, 13, 3, 14}, new double[] {6, 3, 6, 10, 8, 10}, new double[] {3.5, 7, 3, 12.5, 15, 13});
    }

    @Override
    public double watts() {
        return 40;
    }

    @Override
    public SignalDevice.Port[] sockets() {
        return new SignalDevice.Port[] {SignalDevice.Port.PICTURE_OUT};
    }

    @Override
    public double[] post(int terminal) {
        return new double[] {new double[] {12, 9.5, 6.5, 4}[terminal], 1.5, 16};
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        // it looks where whoever puts it down does
        return super.getStateForPlacement(context).setValue(io.github.bernasdzn.voltaic.util.Placement.HORIZONTAL_FACING, context.getHorizontalDirection());
    }

    @Override
    protected void clicked(CameraBlockEntity be, Player player) {
        be.aim(player.getYHeadRot(), player.getXRot());
    }

    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        return getBlockEntityOptional(level, pos).map(be -> Dial.live(Tunable.title("lens"), ANGLES.length - 1, be.lens(),
            i -> Component.translatable("voltaic.tuning.lens.angle", ANGLES[i]))).orElse(null);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        withBlockEntityDo(level, pos, be -> be.setLens(step));
    }

    @Override
    public Class<CameraBlockEntity> getBlockEntityClass() {
        return CameraBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CameraBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.TELEVISION_CAMERA.get();
    }
}
