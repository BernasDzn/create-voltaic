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
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.client.VoltaicPartialModels;
import io.github.bernasdzn.voltaic.content.battery.BatteryBlock;
import io.github.bernasdzn.voltaic.content.battery.BatteryBlockEntity;
import io.github.bernasdzn.voltaic.util.Facing;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** Lights the lamps of a battery's state-of-charge gauge and draws the busbar to the battery behind it. */
public class BatteryRenderer extends SafeBlockEntityRenderer<BatteryBlockEntity> {
    public BatteryRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(BatteryBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        BlockState state = be.getBlockState();
        Direction facing = state.getValue(BatteryBlock.FACING);
        VertexConsumer cutout = buffer.getBuffer(RenderType.cutout());

        VoltaicPartialModels.Battery models = state.is(VoltaicBlocks.NICKEL_IRON_BATTERY.get())
            ? VoltaicPartialModels.NICKEL_IRON_BATTERY : VoltaicPartialModels.LEAD_ACID_BATTERY;
        int lit = segments(be.charge());
        for (int i = 0; i < lit; i++) {
            render(models.segments()[i], state, facing, LightTexture.FULL_BRIGHT, ms, cutout);
        }

        // this block owns the strap to the battery behind it (the model's south)
        BlockState behind = be.getLevel() == null ? null
            : be.getLevel().getBlockState(be.getBlockPos().relative(facing.getOpposite()));
        if (behind != null && behind.is(state.getBlock()) && behind.getValue(BatteryBlock.FACING) == facing) {
            render(models.busbar(), state, facing, light, ms, cutout);
        }
    }

    /** Lit segments for a state of charge: red only when low, all three when nearly full. */
    static int segments(double charge) {
        if (charge > 0.8) {
            return 3;
        }
        if (charge > 0.4) {
            return 2;
        }
        return charge > 0.05 ? 1 : 0;
    }

    private static void render(PartialModel model, BlockState state, Direction facing, int light, PoseStack ms,
                               VertexConsumer consumer) {
        CachedBuffers.partial(model, state)
            .rotateCentered(Facing.yRotRadians(facing), Direction.UP)
            .light(light)
            .renderInto(ms, consumer);
    }
}
