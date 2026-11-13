package io.github.bernasdzn.voltaic.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import io.github.bernasdzn.voltaic.client.VoltaicPartialModels;
import io.github.bernasdzn.voltaic.content.switchboard.CircuitBreakerBlock;
import io.github.bernasdzn.voltaic.content.switchboard.CircuitBreakerBlockEntity;
import io.github.bernasdzn.voltaic.util.Facing;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** Swings the breaker's operating lever about its pivot (art/renders/switchboard-NOTES.md). */
public class CircuitBreakerRenderer extends SafeBlockEntityRenderer<CircuitBreakerBlockEntity> {
    private static final float PIVOT_X = 0.5f;
    private static final float PIVOT_Y = 5f / 16;
    private static final float PIVOT_Z = 5.25f / 16;

    public CircuitBreakerRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(CircuitBreakerBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        BlockState state = be.getBlockState();
        Direction facing = state.getValue(CircuitBreakerBlock.FACING);
        CachedBuffers.partial(VoltaicPartialModels.CIRCUIT_BREAKER_LEVER, state)
            .rotateCentered(Facing.yRotRadians(facing), Direction.UP)
            .translate(PIVOT_X, PIVOT_Y, PIVOT_Z)
            .rotate((float) Math.toRadians(be.leverAngle(partialTicks)), Direction.EAST)
            .translate(-PIVOT_X, -PIVOT_Y, -PIVOT_Z)
            .light(light)
            .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
    }
}
