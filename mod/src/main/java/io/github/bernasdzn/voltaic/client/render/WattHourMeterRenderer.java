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
package io.github.bernasdzn.voltaic.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import io.github.bernasdzn.voltaic.client.VoltaicPartialModels;
import io.github.bernasdzn.voltaic.content.meter.WattHourMeterBlockEntity;
import io.github.bernasdzn.voltaic.util.Placement;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Turns the meter's disc and armature on their spindle, sets the five register pointers, and
 * draws the glass over them (art/tools/create_style/gen_watt_hour_meter.py has the geometry).
 */
public class WattHourMeterRenderer extends SafeBlockEntityRenderer<WattHourMeterBlockEntity> {
    private static final float SPINDLE_X = 8 / 16f;
    private static final float SPINDLE_Z = 12 / 16f;
    /** Dial centres, model pixels, left to right from the front: 1000, 100, 10, 1 and 0.1 kWh per division. */
    private static final float[] DIAL_X = {12.4f, 10.2f, 8.0f, 5.8f, 3.6f};
    private static final double[] KWH_PER_DIVISION = {1000, 100, 10, 1, 0.1};
    private static final float DIAL_Y = 12.125f;
    private static final float DIAL_Z = 11.9f;

    public WattHourMeterRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(WattHourMeterBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        BlockState state = be.getBlockState();
        float yRot = Placement.UPRIGHT.yRotRadians(state);
        var cutout = buffer.getBuffer(RenderType.cutout());

        // forwards, the front of the disc runs from left to right as you face the meter
        double turns = be.discTurns(partialTicks);
        float disc = (float) ((turns - Math.floor(turns)) * Math.PI * 2);
        SuperByteBuffer rotor = CachedBuffers.partial(VoltaicPartialModels.WATT_HOUR_METER_ROTOR, state);
        rotor.rotateCentered(yRot, Direction.UP)
            .translate(SPINDLE_X, 0, SPINDLE_Z)
            .rotate(disc, Direction.UP)
            .translate(-SPINDLE_X, 0, -SPINDLE_Z)
            .light(light)
            .renderInto(ms, cutout);

        // a gear train: each dial turns a tenth as fast as the one to its right; neighbours turn
        // opposite ways, the tenths dial clockwise
        double kwh = be.dialKwh(partialTicks);
        for (int i = 0; i < DIAL_X.length; i++) {
            double divisions = kwh / KWH_PER_DIVISION[i];
            double turn = divisions / 10 - Math.floor(divisions / 10);
            boolean clockwise = (DIAL_X.length - 1 - i) % 2 == 0;
            float angle = (float) (turn * Math.PI * 2 * (clockwise ? 1 : -1));
            float dx = (DIAL_X[i] - 8) / 16f;
            CachedBuffers.partial(VoltaicPartialModels.WATT_HOUR_METER_POINTER, state)
                .rotateCentered(yRot, Direction.UP)
                .translate(DIAL_X[i] / 16f, DIAL_Y / 16f, DIAL_Z / 16f)
                .rotate(angle, Direction.SOUTH)
                .translate(-DIAL_X[i] / 16f + dx, -DIAL_Y / 16f, -DIAL_Z / 16f)
                .light(light)
                .renderInto(ms, cutout);
        }

        CachedBuffers.partial(VoltaicPartialModels.WATT_HOUR_METER_GLASS, state)
            .rotateCentered(yRot, Direction.UP)
            .light(light)
            .renderInto(ms, buffer.getBuffer(RenderType.translucent()));
    }
}
