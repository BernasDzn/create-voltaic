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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;

/**
 * A television set. A click switches it; its six knobs are held and dragged, each by itself: channel, volume, contrast,
 * brightness, and the two holds, which one needs only when a picture rolls or leans. A comparator reads how strong the station is.
 */
public class SetBlock extends TelevisionBlock<SetBlockEntity> implements TelevisionPart, Tunable {
    /** Whether its tube gives light. */
    public static final BooleanProperty LIT = net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;
    /** The knobs from the reader's left, their middles on the front and half the distance between them, pixels (art/tools/kit/television.py). */
    public static final double KNOB_Y = 2.6, FIRST_KNOB = 13.5, KNOBS_APART = 2.2;
    public static final int CHANNEL = 0, VOLUME = 1, CONTRAST = 2, BRIGHTNESS = 3, LINE_HOLD = 4, FIELD_HOLD = 5, KNOBS = 6;
    private static final String[] NAMES = {"channel", "volume", "contrast", "brightness", "line_hold", "field_hold"};
    /** Positions of a knob but the first. */
    public static final int KNOB_STEPS = 20;

    public SetBlock(Properties properties) {
        super(properties, new double[] {0, 0, 3, 16, 15, 14});
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT);
    }

    /** Where a place on it given in pixels is in its block. */
    static net.minecraft.world.phys.Vec3 on(BlockState state, double x, double y, double z) {
        return io.github.bernasdzn.voltaic.util.Placement.HORIZONTAL.pixel(state, x, y, z);
    }

    @Override
    public double watts() {
        return 90;
    }

    @Override
    public SignalDevice.Port[] sockets() {
        return new SignalDevice.Port[] {SignalDevice.Port.PICTURE_IN, SignalDevice.Port.CARRIER_IN};
    }

    @Override
    public double[] post(int terminal) {
        return new double[] {terminal % 2 == 0 ? 11 : 5, new double[] {3, 7.5, 12}[terminal / 2], 16};
    }

    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        if (part < 0 || part >= KNOBS) {
            return null;
        }
        return getBlockEntityOptional(level, pos).map(be -> new Dial(part, Tunable.title(NAMES[part]), part == CHANNEL ? Standard.CHANNELS : KNOB_STEPS,
            be.knob(part), i -> part == CHANNEL ? i == 0 ? Component.translatable("voltaic.tuning.channel.line") : TransmitterBlock.channelName(i - 1)
                : Component.literal(5 * i + " %"), true, false)).orElse(null);
    }

    /** The knob under the hand; anywhere else on the front, the channel's. */
    @Override
    public Dial dialAt(BlockState state, Level level, BlockPos pos, Vec3 hit) {
        Vec3 p = placement().toModel(state, hit.subtract(Vec3.atLowerCornerOf(pos))).scale(16);
        int knob = p.z < 3.6 && p.y < 4.2 ? (int) Math.max(0, Math.min(KNOBS - 1, Math.round((FIRST_KNOB - p.x) / KNOBS_APART))) : CHANNEL;
        return dial(state, level, pos, knob);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        withBlockEntityDo(level, pos, be -> be.setKnob(part, step));
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(SetBlockEntity::signal).orElse(0);
    }

    @Override
    public Class<SetBlockEntity> getBlockEntityClass() {
        return SetBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends SetBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.TELEVISION_SET.get();
    }
}
