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
import io.github.bernasdzn.voltaic.solver.television.Standard;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.Tunable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** A television transmitter: what comes in on its picture socket goes out on one of five channels. A click switches it. */
public class TransmitterBlock extends TelevisionBlock<TransmitterBlockEntity> implements TelevisionPart, Tunable {
    public TransmitterBlock(Properties properties) {
        super(properties, new double[] {0, 0, 1, 16, 16, 14});
    }

    @Override
    public double watts() {
        return 60;
    }

    @Override
    public SignalDevice.Port[] sockets() {
        return new SignalDevice.Port[] {SignalDevice.Port.PICTURE_IN, SignalDevice.Port.CARRIER_OUT};
    }

    @Override
    public double[] post(int terminal) {
        return new double[] {terminal % 2 == 0 ? 11 : 5, new double[] {3, 8, 13}[terminal / 2], 16};
    }

    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        return getBlockEntityOptional(level, pos).map(be -> Dial.onRelease(Tunable.title("channel"), Standard.CHANNELS - 1, be.channel() - 1,
            TransmitterBlock::channelName)).orElse(null);
    }

    static Component channelName(int i) {
        return Component.translatable("voltaic.tuning.channel.of", i + 1, String.format(java.util.Locale.ROOT, "%.2f", Standard.carrier(i + 1) / 1e6));
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        withBlockEntityDo(level, pos, be -> be.setChannel(step + 1));
    }

    @Override
    public Class<TransmitterBlockEntity> getBlockEntityClass() {
        return TransmitterBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends TransmitterBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.TELEVISION_TRANSMITTER.get();
    }
}
