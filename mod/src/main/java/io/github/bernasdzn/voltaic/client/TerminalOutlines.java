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
package io.github.bernasdzn.voltaic.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllSpecialTextures;
import io.github.bernasdzn.voltaic.client.render.SeeThrough;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.createmod.catnip.outliner.AABBOutline;
import net.createmod.catnip.outliner.Outline;
import net.createmod.catnip.outliner.Outliner;
import net.createmod.catnip.render.SuperRenderTypeBuffer;
import net.createmod.catnip.theme.Color;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The outlines of terminals, in the look of Create's own, but easing: the one round the terminal
 * pointed at closes in on it and glides on to the next, and the thin ones of the terminals
 * beside it grow and shrink. Every tick says what should be there ({@link #begin}, then
 * {@link #terminal} and {@link #aim}, then {@link #end}); the frames in between move towards it.
 */
final class TerminalOutlines extends Outline {
    /** Seconds the thick outline takes to come and to go. */
    private static final float COME = 0.16f, GO = 0.2f;
    /** How quickly the thick outline glides, and the thin ones grow and shrink, per second. */
    private static final float GLIDE = 16, GROW = 14;
    /** How far outside its terminal the thick outline starts, in blocks. */
    private static final double FROM_OUTSIDE = 1.5 / 16;
    /** A line thinner than this isn't seen, in blocks. */
    private static final float NOTHING = 1 / 2048f;

    private record Key(BlockPos pos, int term) {}

    /** A thin outline. */
    private static final class Thin {
        final AABBOutline outline;
        final int rgb;
        float width, to;

        Thin(AABB box, int rgb) {
            outline = new AABBOutline(box);
            outline.getParams().disableLineNormals();
            this.rgb = rgb;
        }
    }

    private final Map<Key, Thin> thin = new HashMap<>();
    private final Ease.Clock clock = new Ease.Clock();

    private final AABBOutline thick = new AABBOutline(new AABB(BlockPos.ZERO));
    private final Ease.Colour thickColour = new Ease.Colour();
    /** Where the thick outline is going, or null when nothing is pointed at. */
    @Nullable private AABB aim;
    private int aimRgb;
    private float aimWidth, thickWidth, thickOn;

    TerminalOutlines() {
        thick.getParams().withFaceTexture(AllSpecialTextures.CUTOUT_CHECKERED).disableLineNormals();
    }

    void clear() {
        thin.clear();
        aim = null;
        thickOn = 0;
    }

    void begin() {
        thin.values().forEach(t -> t.to = 0);
        aim = null;
    }

    /** A thin outline round this terminal. */
    void terminal(BlockPos pos, int term, AABB box, int rgb, float width) {
        Thin t = thin.compute(new Key(pos, term), (k, was) -> was == null || was.rgb != rgb ? new Thin(box, rgb) : was);
        t.outline.setBounds(box);
        t.to = Math.max(t.to, width);
    }

    /** The thick outline goes to this box. */
    void aim(AABB box, int rgb, float width) {
        aim = box;
        aimRgb = rgb;
        aimWidth = width;
    }

    /** Hands what there is to Create's outliner, which draws it with its own. */
    void end() {
        if (aim != null || thickOn > 0 || !thin.isEmpty()) {
            Outliner.getInstance().showOutline(this, this);
        }
    }

    /** Drawn already, for a shader pack. */
    private boolean drawn;

    /**
     * Draws the outlines for a shader pack, with the wires. Create's own turn comes after the pack has lit what is
     * solid, and Photon for one never looks at anything solid that is drawn then.
     */
    void renderForPack(PoseStack ms, MultiBufferSource.BufferSource buffers, Vec3 camera, float partialTick) {
        renderAll(ms, new ForPack(buffers), camera, partialTick);
        drawn = true;
    }

    /** The lines are solid, the chequers are seen through. */
    private record ForPack(MultiBufferSource.BufferSource solid) implements SuperRenderTypeBuffer {
        private static final RenderType LINES = RenderType.entitySolid(ResourceLocation.withDefaultNamespace("textures/misc/white.png"));

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            return solid.getBuffer(LINES);
        }

        @Override
        public VertexConsumer getEarlyBuffer(RenderType type) {
            return solid.getBuffer(LINES);
        }

        @Override
        public VertexConsumer getLateBuffer(RenderType type) {
            return SeeThrough.checkered();
        }

        @Override
        public void draw() {}

        @Override
        public void draw(RenderType type) {}
    }

    @Override
    public void render(PoseStack ms, SuperRenderTypeBuffer buffer, Vec3 camera, float partialTick) {
        if (!drawn) {
            renderAll(ms, buffer, camera, partialTick);
        }
        drawn = false;
    }

    private void renderAll(PoseStack ms, SuperRenderTypeBuffer buffer, Vec3 camera, float partialTick) {
        float dt = clock.step();
        for (Iterator<Thin> i = thin.values().iterator(); i.hasNext(); ) {
            Thin t = i.next();
            t.width = Mth.lerp(Ease.part(GROW, dt), t.width, t.to);
            if (t.width >= NOTHING) {
                t.outline.getParams().colored(t.rgb).lineWidth(t.width);
                t.outline.render(ms, buffer, camera, partialTick);
            } else if (t.to == 0) {
                i.remove();
            }
        }
        if (aim != null) {
            if (thickOn == 0) {
                thick.setBounds(aim.inflate(FROM_OUTSIDE));
                thickColour.set(aimRgb);
                thickWidth = aimWidth;
            }
            float part = Ease.part(GLIDE, dt);
            thick.setBounds(between(thick.getBounds(), aim, part));
            thickColour.toward(aimRgb, part);
            thickWidth = Mth.lerp(part, thickWidth, aimWidth);
        }
        thickOn = Ease.turn(thickOn, aim != null, aim != null ? COME : GO, dt);
        float on = Ease.smooth(thickOn);
        if (thickWidth * on >= NOTHING) {
            thick.getParams().colored(new Color(thickColour.argb(on), true)).lineWidth(thickWidth * on);
            thick.render(ms, buffer, camera, partialTick);
        }
    }

    private static AABB between(AABB a, AABB b, float part) {
        return new AABB(Mth.lerp(part, a.minX, b.minX), Mth.lerp(part, a.minY, b.minY), Mth.lerp(part, a.minZ, b.minZ),
            Mth.lerp(part, a.maxX, b.maxX), Mth.lerp(part, a.maxY, b.maxY), Mth.lerp(part, a.maxZ, b.maxZ));
    }
}
