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
package io.github.bernasdzn.voltaic.client.control;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import io.github.bernasdzn.voltaic.client.render.ShadowPass;
import io.github.bernasdzn.voltaic.content.control.BoardFit;
import io.github.bernasdzn.voltaic.content.control.ControlCabinetBlockEntity;
import io.github.bernasdzn.voltaic.content.control.ControlView;
import io.github.bernasdzn.voltaic.content.control.Entry;
import io.github.bernasdzn.voltaic.content.control.MimicBoardBlock;
import io.github.bernasdzn.voltaic.content.control.MimicBoardBlockEntity;
import io.github.bernasdzn.voltaic.util.Facing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

/** What a board shows: drawn over all its blocks from the one at its top left, and lit as by lamps behind it. */
public class MimicBoardRenderer extends SafeBlockEntityRenderer<MimicBoardBlockEntity> {
    private static final int FAR = 96, READ = 28;
    private static final float LAYER = 0.0009f;

    public MimicBoardRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(MimicBoardBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        ControlCabinetBlockEntity cabinet = be.cabinet();
        if (cabinet == null || ShadowPass.now()) {
            return;
        }
        ControlView view = cabinet.view();
        Direction facing = be.getBlockState().getValue(MimicBoardBlock.FACING);
        var eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        var middle = be.getBlockPos().getCenter();
        double before = (eye.x - middle.x) * facing.getStepX() + (eye.z - middle.z) * facing.getStepZ();
        // in the guide and in previews of schematics it stands in a world of its own, where the eye is somewhere else
        boolean preview = be.getLevel() != Minecraft.getInstance().level;
        if (before < 0 && !preview) {
            return;
        }
        boolean readable = preview || getRenderBoundingBox(be).distanceToSqr(eye) < READ * READ;
        ms.pushPose();
        ms.translate(0.5, 0, 0.5);
        ms.mulPose(Axis.YP.rotation(Facing.yRotRadians(facing)));
        // from the top left corner of its face, x to the right and y down, in pixels
        ms.translate(0.5, 1, MimicBoardBlock.FACE / 16 - 0.5 - (preview ? 0.02 : 0.002)); // (a page's depth is coarser than the world's)
        ms.scale(-1 / 16f, -1 / 16f, 1);
        int across = 16 * be.across(), down = 16 * be.down();
        Wall pixels = new Wall(ms, buffer, 1, 0, 0, readable);
        BoardFit fit = BoardFit.of(be.across(), be.down(), view.drawing());
        NetworkPainter.draw(view, new Wall(ms, buffer, fit.scale(), fit.x(), fit.y(), readable));
        if (view.isOn()) {
            strips(view, pixels, across, down);
        }
        ms.popPose();
    }

    /** The clock and the sums on top, the last alarm underneath. */
    private static void strips(ControlView view, Wall on, int across, int down) {
        double f = BoardFit.FRAME, w = across - 2 * f, k = 0.3;
        on.fill(f, f, f + w, f + BoardFit.HEAD, 0xFF141B1D);
        on.fill(f, down - f - BoardFit.FOOT, f + w, down - f, 0xFF141B1D);
        if (!on.readable()) {
            return;
        }
        on.layer();
        Font font = Minecraft.getInstance().font;
        double y = f + 0.75;
        Component made = Component.translatable("voltaic.control.generated", NetworkPainter.watts(view.generated()));
        on.text(made.getVisualOrderText(), f + 1, y, k, 0xFFFFD98C);
        var level = Minecraft.getInstance().level;
        Component clock = Component.literal(Entry.clock(level == null ? 0 : level.getDayTime()));
        on.text(clock.getVisualOrderText(), f + w - 1 - font.width(clock) * k, y, k, NetworkPainter.CREAM);
        if (!view.onMains()) {
            Component own = Component.translatable("voltaic.control.on_battery", Math.round(100 * view.reserve()));
            on.text(own.getVisualOrderText(), f + (w - font.width(own) * k) / 2, y, k, view.reserve() < 0.3 ? NetworkPainter.FAULT : NetworkPainter.WARN);
        }
        Entry last = null;
        for (Entry e : view.log()) {
            if (view.alarms() == 0 || e.what().alarm) {
                last = e;
                break;
            }
        }
        if (last != null) {
            Component text = Component.literal(last.clock() + "  ").append(last.text());
            double size = Math.min(k, (w - 2) / Math.max(1, font.width(text)));
            boolean loud = view.alarms() > 0;
            boolean lit = !loud || net.minecraft.Util.getMillis() % 1000 < 650;
            on.text(text.getVisualOrderText(), f + 1, down - f - BoardFit.FOOT / 2 - 4 * size, size, loud ? lit ? NetworkPainter.FAULT : 0xFF9A3A2A : NetworkPainter.DIM);
        }
    }

    /** Lit paint, a hair before the board: put on in the order it is drawn, so that nothing flickers against what it lies on. */
    private static final class Paint extends RenderType {
        static final RenderType FLAT = create("voltaic_mimic_board", com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR,
            com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, 1 << 16, false, false, CompositeState.builder().setShaderState(POSITION_COLOR_SHADER)
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL).setLayeringState(VIEW_OFFSET_Z_LAYERING)
                .setWriteMaskState(COLOR_WRITE).createCompositeState(false));

        private Paint() {
            super("", com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR, com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {});
        }
    }

    /** The face of the board. */
    private static final class Wall implements Sheet {
        private final PoseStack ms;
        private final MultiBufferSource buffer;
        private final double scale, x, y;
        private final boolean readable;
        private final Matrix4f at;
        private float z;

        Wall(PoseStack ms, MultiBufferSource buffer, double scale, double x, double y, boolean readable) {
            this.ms = ms;
            this.buffer = buffer;
            this.scale = scale;
            this.x = x;
            this.y = y;
            this.readable = readable;
            at = new Matrix4f(ms.last().pose());
        }

        @Override
        public boolean readable() {
            return readable;
        }

        @Override
        public void layer() {
            z = Math.max(z - LAYER, -6 * LAYER);
        }

        private void corner(VertexConsumer vc, double px, double py, int argb) {
            vc.addVertex(at, (float) (x + scale * px), (float) (y + scale * py), z).setColor(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24);
        }

        @Override
        public void fill(double x0, double y0, double x1, double y1, int argb) {
            VertexConsumer vc = buffer.getBuffer(Paint.FLAT);
            corner(vc, x0, y0, argb);
            corner(vc, x0, y1, argb);
            corner(vc, x1, y1, argb);
            corner(vc, x1, y0, argb);
        }

        @Override
        public void bar(double px, double py, double length, double width, double angle, int argb) {
            VertexConsumer vc = buffer.getBuffer(Paint.FLAT);
            double ax = Math.sin(angle) * length / 2, ay = -Math.cos(angle) * length / 2, bx = Math.cos(angle) * width / 2, by = Math.sin(angle) * width / 2;
            corner(vc, px + ax - bx, py + ay - by, argb);
            corner(vc, px - ax - bx, py - ay - by, argb);
            corner(vc, px - ax + bx, py - ay + by, argb);
            corner(vc, px + ax + bx, py + ay + by, argb);
        }

        @Override
        public void text(FormattedCharSequence s, double px, double py, double size, int argb) {
            ms.pushPose();
            ms.translate(x + scale * px, y + scale * py, z);
            float k = (float) (scale * size);
            ms.scale(k, k, 1);
            Minecraft.getInstance().font.drawInBatch(s, 0, 0, argb, false, ms.last().pose(), buffer, Font.DisplayMode.POLYGON_OFFSET, 0,
                LightTexture.FULL_BRIGHT);
            ms.popPose();
        }
    }

    @Override
    public boolean shouldRenderOffScreen(MimicBoardBlockEntity be) {
        return be.across() > 1 || be.down() > 1;
    }

    @Override
    public AABB getRenderBoundingBox(MimicBoardBlockEntity be) {
        BlockPos home = be.getBlockPos();
        Direction right = be.getBlockState().getValue(MimicBoardBlock.FACING).getCounterClockWise();
        return AABB.encapsulatingFullBlocks(home, home.relative(right, Math.max(0, be.across() - 1)).below(Math.max(0, be.down() - 1)));
    }

    @Override
    public int getViewDistance() {
        return FAR;
    }
}
