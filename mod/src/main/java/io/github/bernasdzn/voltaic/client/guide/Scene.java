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
package io.github.bernasdzn.voltaic.client.guide;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.client.gui.Canvas;
import io.github.bernasdzn.voltaic.content.multiblock.MultiblockController;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;

/**
 * Blocks drawn in a box on the page, as they look in the world: their models, their block
 * entities' moving parts, and whatever {@link #draw}'s caller adds. The reader turns it by
 * dragging. Positions are counted from {@link GuideLevel#ORIGIN}.
 */
final class Scene {
    /** Straight on to a block's north side, where blocks placed facing the player have their front. */
    private static final float NORTH = 180;

    final GuideLevel level = new GuideLevel(Minecraft.getInstance().level);
    private final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
    /** Blocks the view reaches up at least, for what a block entity draws above its block. */
    double height;
    float yaw = 32;
    float pitch = 26;
    float zoom = 1;
    private final float homeYaw;
    private final float homePitch;
    private final float homeZoom;
    private Vec3 centre = Vec3.ZERO;
    /** Everything in it. */
    private AABB all = new AABB(0, 0, 0, 1, 1, 1);
    private boolean walled;
    private boolean broken;

    /** The view last drawn: scene to guide pixels, and back. */
    private final Matrix4f view = new Matrix4f();
    private final Matrix4f unview = new Matrix4f();

    Scene(float yaw, float pitch, float zoom) {
        this.yaw = homeYaw = yaw;
        this.pitch = homePitch = pitch;
        this.zoom = homeZoom = zoom;
    }

    void home() {
        yaw = homeYaw;
        pitch = homePitch;
        zoom = homeZoom;
    }

    boolean atHome() {
        return yaw == homeYaw && pitch == homePitch && zoom == homeZoom;
    }

    void put(BlockPos at, BlockState state) {
        blocks.put(at.immutable(), state);
        level.put(at, state);
    }

    /** Aims at everything placed so far. */
    void frame() {
        AABB box = null;
        for (BlockPos p : blocks.keySet()) {
            AABB b = drawn(p, blocks.get(p));
            box = box == null ? b : box.minmax(b);
            for (BlockPos f : rest(p)) {
                box = box.minmax(new AABB(f));
            }
        }
        if (box != null) {
            box = box.setMaxY(Math.max(box.maxY, height > 1 ? box.minY + height : box.maxY));
            // even a small part gets a view the size of most of a block
            all = box.inflate(Math.max(0, 0.7 - box.getXsize()) / 2, Math.max(0, 0.5 - box.getYsize()) / 2,
                Math.max(0, 0.7 - box.getZsize()) / 2);
            centre = all.getCenter();
        }
    }

    /** Looks at what {@code other} does, from the same distance. */
    void frameAs(Scene other) {
        all = other.all;
        centre = other.centre;
    }

    /** Turns as {@code other} is turned now. */
    void turnAs(Scene other) {
        yaw = other.yaw;
        pitch = other.pitch;
        zoom = other.zoom;
    }

    /** Puts a wall of this behind everything placed, for what hangs on one. */
    void wall(BlockState block) {
        BlockPos[] corners = corners();
        for (BlockPos p : BlockPos.betweenClosed(corners[0].north(), corners[1]
            .north(corners[1].getZ() - corners[0].getZ() + 1))) {
            put(p, block);
        }
        walled = true;
        frame();
    }

    /** Lays a floor half a block thick, one block past what is placed but not behind a wall. */
    void floor(BlockState slab, BlockState other) {
        BlockPos[] corners = corners();
        BlockPos lo = corners[0].offset(-1, -1, walled ? 0 : -1), hi = corners[1].offset(1, 0, 1).atY(lo.getY());
        for (BlockPos p : BlockPos.betweenClosed(lo, hi)) {
            put(p, (p.getX() + p.getZ() & 1) == 0 ? slab : other);
        }
        frame();
    }

    private BlockPos[] corners() {
        BlockPos lo = null, hi = null;
        for (BlockPos p : blocks.keySet()) {
            lo = lo == null ? p : BlockPos.min(lo, p);
            hi = hi == null ? p : BlockPos.max(hi, p);
            for (BlockPos f : rest(p)) {
                lo = BlockPos.min(lo, f);
                hi = BlockPos.max(hi, f);
            }
        }
        return new BlockPos[] {lo, hi};
    }

    /** The other blocks a big machine fills: its model is drawn by the one it is placed as. */
    private List<BlockPos> rest(BlockPos at) {
        BlockState state = blocks.get(at);
        if (!(state.getBlock() instanceof MultiblockController machine)) {
            return List.of();
        }
        List<BlockPos> out = new ArrayList<>();
        for (int[] o : machine.frameOffsets()) {
            out.add(MultiblockController.offset(at, machine.facing(state), o[0], o[1], o[2]));
        }
        return out;
    }

    void turn(double dx, double dy) {
        yaw += (float) (dx * 0.6);
        pitch = (float) Math.max(-60, Math.min(89, pitch + dy * 0.6));
    }

    void zoom(double by) {
        zoom = (float) Math.max(0.5, Math.min(4, zoom * Math.pow(1.15, by)));
    }

    /** Height the scene fills when it is as wide as this, turned as it first stands. */
    int heightFor(int w) {
        double[] half = extent();
        return (int) Math.ceil((w - 12) * half[1] / half[0]) + 12;
    }

    /** Pixels to a block at which the whole scene, turned as it first stands, just fits. */
    private double fit(int w, int h) {
        double[] half = extent();
        return Math.min(w / (2 * half[0]), h / (2 * half[1]));
    }

    /** Half the scene's width and height on the page, in blocks, turned as it first stands. */
    private double[] extent() {
        Matrix4f m = new Matrix4f().rotateX((float) Math.toRadians(homePitch))
            .rotateY((float) Math.toRadians(homeYaw + NORTH));
        double wide = 0.1, tall = 0.1;
        for (int i = 0; i < 8; i++) {
            Vector3f v = m.transformDirection(new Vector3f(
                (float) ((i & 1) == 0 ? all.minX : all.maxX) - (float) centre.x,
                (float) ((i & 2) == 0 ? all.minY : all.maxY) - (float) centre.y,
                (float) ((i & 4) == 0 ? all.minZ : all.maxZ) - (float) centre.z));
            wide = Math.max(wide, Math.abs(v.x));
            tall = Math.max(tall, Math.abs(v.y));
        }
        return new double[] {wide, tall};
    }

    /**
     * Draws the scene in this box, over whatever is there. {@code more} adds to it, in the
     * scene's own coordinates.
     */
    void draw(Canvas c, int x, int y, int w, int h, @Nullable BiConsumer<PoseStack, MultiBufferSource.BufferSource> more) {
        float s = (float) (fit(w - 12, h - 12) * zoom);
        c.clip(x, y, w, h);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);

        PoseStack ms = c.g.pose();
        ms.pushPose();
        Matrix4f outer = new Matrix4f(ms.last().pose());
        // depth grows as the picture does, so that normals keep their shape
        float k = outer.m00();
        ms.translate(x + w / 2f, y + h / 2f, 0);
        ms.scale(s, -s, s * k);
        ms.mulPose(Axis.XP.rotationDegrees(pitch));
        ms.mulPose(Axis.YP.rotationDegrees(yaw + NORTH));
        // the sun stands still while the scene turns
        Matrix4f turned = new Matrix4f().scale(1, -1, 1).rotateX((float) Math.toRadians(pitch))
            .rotateY((float) Math.toRadians(yaw + NORTH));
        ms.translate(-centre.x, -centre.y, -centre.z);
        view.set(outer).invert().mul(ms.last().pose());
        view.invert(unview);
        Vector3f sun = new Vector3f(0.2f, 1, -0.7f).normalize(), sky = new Vector3f(-0.2f, 1, 0.7f).normalize();

        MultiBufferSource.BufferSource buffers = c.g.bufferSource();
        blocks(ms, buffers);
        // Create shades a moving part by where its faces look, so for those up must be up: the lights stand in the scene then
        buffers.endBatch();
        RenderSystem.setShaderLights(sun, sky);
        entities(ms, buffers, c.partialTick);
        buffers.endBatch();
        RenderSystem.setShaderLights(turned.transformDirection(new Vector3f(sun)), turned.transformDirection(new Vector3f(sky)));
        if (more != null) {
            more.accept(ms, buffers);
        }
        buffers.endBatch();
        ms.popPose();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        Lighting.setupFor3DItems();
        c.unclip();
    }

    private void blocks(PoseStack ms, MultiBufferSource.BufferSource buffers) {
        BlockRenderDispatcher models = Minecraft.getInstance().getBlockRenderer();
        RandomSource random = RandomSource.create();
        Map<BlockPos, BlockState> shown = new LinkedHashMap<>();
        blocks.keySet().forEach(p -> {
            BlockState state = level.getBlockState(GuideLevel.ORIGIN.offset(p));
            shown.put(p, state);
            // a machine too tall for one model has another of its blocks draw the rest
            if (state.getBlock() instanceof MultiblockController machine) {
                for (int[] o : machine.frameOffsets()) {
                    BlockState frame = machine.frame(machine.facing(state), o);
                    if (frame.getRenderShape() == RenderShape.MODEL) {
                        shown.put(MultiblockController.offset(p, machine.facing(state), o[0], o[1], o[2]), frame);
                    }
                }
            }
        });
        for (RenderType layer : RenderType.chunkBufferLayers()) {
            VertexConsumer vc = null;
            for (Map.Entry<BlockPos, BlockState> e : shown.entrySet()) {
                BlockState state = e.getValue();
                if (state.getRenderShape() != RenderShape.MODEL) {
                    continue;
                }
                BlockPos pos = GuideLevel.ORIGIN.offset(e.getKey());
                BakedModel model = models.getBlockModel(state);
                BlockEntity be = level.getBlockEntity(pos);
                ModelData data = model.getModelData(level, pos, state, be == null ? ModelData.EMPTY : be.getModelData());
                random.setSeed(state.getSeed(e.getKey()));
                if (!model.getRenderTypes(state, random, data).contains(layer)) {
                    continue;
                }
                if (vc == null) {
                    vc = buffers.getBuffer(layer);
                }
                ms.pushPose();
                ms.translate(e.getKey().getX(), e.getKey().getY(), e.getKey().getZ());
                random.setSeed(state.getSeed(e.getKey()));
                models.renderBatched(state, pos, level, ms, vc, true, random, data, layer);
                ms.popPose();
            }
            if (vc != null) {
                buffers.endBatch(layer);
            }
        }
    }

    private void entities(PoseStack ms, MultiBufferSource.BufferSource buffers, float partialTick) {
        if (broken) {
            return;
        }
        for (BlockEntity be : level.getRenderedBlockEntities()) {
            BlockEntityRenderer<BlockEntity> r =
                Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(be);
            if (r == null) {
                continue;
            }
            BlockPos at = be.getBlockPos().subtract(GuideLevel.ORIGIN);
            ms.pushPose();
            ms.translate(at.getX(), at.getY(), at.getZ());
            ms.last().normal().identity();
            try {
                r.render(be, partialTick, ms, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            } catch (RuntimeException e) {
                broken = true;
                Voltaic.LOGGER.error("the guide can't draw {}", be, e);
            }
            ms.popPose();
            if (broken) {
                return;
            }
        }
    }

    /** Outlines a block, as the one under the crosshair in the world. */
    void outline(PoseStack ms, MultiBufferSource buffers, BlockPos at, int color) {
        BlockState state = blocks.get(at);
        if (state == null) {
            return;
        }
        LevelRenderer.renderLineBox(ms, buffers.getBuffer(RenderType.lines()), bounds(at, state).inflate(0.004),
            (color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f);
    }

    /** The box around a block's shape, where it stands. */
    private AABB bounds(BlockPos at, BlockState state) {
        VoxelShape shape = state.getShape(level, GuideLevel.ORIGIN.offset(at));
        return (shape.isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : shape.bounds()).move(at);
    }

    /** The box around a block as it is drawn: some models reach far outside the block's shape. */
    private AABB drawn(BlockPos at, BlockState state) {
        AABB box = bounds(at, state);
        if (state.getRenderShape() != RenderShape.MODEL) {
            return box;
        }
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        List<BakedQuad> quads = new ArrayList<>();
        for (int i = -1; i < 6; i++) {
            quads.addAll(model.getQuads(state, i < 0 ? null : Direction.from3DDataValue(i), RandomSource.create(42),
                ModelData.EMPTY, null));
        }
        for (BakedQuad q : quads) {
            int[] v = q.getVertices();
            for (int i = 0; i < 4; i++) {
                int o = i * (v.length / 4);
                Vec3 c = new Vec3(Float.intBitsToFloat(v[o]), Float.intBitsToFloat(v[o + 1]), Float.intBitsToFloat(v[o + 2]))
                    .add(at.getX(), at.getY(), at.getZ());
                box = box.minmax(new AABB(c, c));
            }
        }
        return box;
    }

    /** Where a point of the scene last appeared on the page. */
    double[] project(Vec3 p) {
        Vector4f v = view.transform(new Vector4f((float) p.x, (float) p.y, (float) p.z, 1));
        return new double[] {v.x, v.y};
    }

    /** What is under this point of the page, or null; its block is counted from the origin. */
    @Nullable
    BlockHitResult pick(double mx, double my) {
        Vector4f near = unview.transform(new Vector4f((float) mx, (float) my, 4000, 1));
        Vector4f far = unview.transform(new Vector4f((float) mx, (float) my, -4000, 1));
        return clip(new Vec3(near.x, near.y, near.z), new Vec3(far.x, far.y, far.z));
    }

    /** Whether nothing of the scene stands between the reader and this point. */
    boolean seen(Vec3 p) {
        Vector4f toward = unview.transform(new Vector4f(0, 0, 1, 0));
        Vec3 up = new Vec3(toward.x, toward.y, toward.z).normalize();
        BlockHitResult hit = clip(p.add(up.scale(20)), p.add(up.scale(0.02)));
        return hit == null || hit.getLocation().distanceTo(p) < 0.14;
    }

    @Nullable
    private BlockHitResult clip(Vec3 from, Vec3 to) {
        // only the part of the line near the scene is worth walking
        AABB box = all.inflate(2);
        Vec3 a = box.contains(from) ? from : box.clip(from, to).orElse(null);
        if (a == null) {
            return null;
        }
        Vec3 o = Vec3.atLowerCornerOf(GuideLevel.ORIGIN);
        BlockHitResult hit = level.clip(new ClipContext(a.add(o), to.add(o), ClipContext.Block.OUTLINE,
            ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS ? null
            : new BlockHitResult(hit.getLocation().subtract(o), hit.getDirection(),
                hit.getBlockPos().subtract(GuideLevel.ORIGIN).immutable(), hit.isInside());
    }
}
