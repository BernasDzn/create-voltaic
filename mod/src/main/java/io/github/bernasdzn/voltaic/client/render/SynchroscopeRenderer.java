package io.github.bernasdzn.voltaic.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import io.github.bernasdzn.voltaic.client.VoltaicPartialModels;
import io.github.bernasdzn.voltaic.content.switchboard.SynchroscopeBlock;
import io.github.bernasdzn.voltaic.content.switchboard.SynchroscopeBlockEntity;
import io.github.bernasdzn.voltaic.util.Facing;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** Spins the synchroscope needle: 0 degrees at twelve o'clock, clockwise when the incoming machine is fast. */
public class SynchroscopeRenderer extends SafeBlockEntityRenderer<SynchroscopeBlockEntity> {
    private static final float PIVOT_X = 0.5f;
    private static final float PIVOT_Y = 0.5f;
    private static final float PIVOT_Z = 12.5f / 16;

    public SynchroscopeRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(SynchroscopeBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        BlockState state = be.getBlockState();
        Direction facing = state.getValue(SynchroscopeBlock.FACING);
        CachedBuffers.partial(VoltaicPartialModels.SYNCHROSCOPE_NEEDLE, state)
            .rotateCentered(Facing.yRotRadians(facing), Direction.UP)
            .translate(PIVOT_X, PIVOT_Y, PIVOT_Z)
            .rotate((float) Math.toRadians(be.needle(partialTicks)), Direction.SOUTH)
            .translate(-PIVOT_X, -PIVOT_Y, -PIVOT_Z)
            .light(light)
            .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
    }
}
