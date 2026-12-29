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
package io.github.bernasdzn.voltaic.client.television;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.solver.television.Receiver;
import io.github.bernasdzn.voltaic.solver.television.Standard;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** The glass of a picture tube: its beam lights the phosphor line by line, and that goes dark again by itself. */
public final class Tube extends AbstractTexture {
    private static final int WIDE = 320, HIGH = 240, MIPS = 3;
    /** What is left of the light after a tick. More than of a real phosphor: a tick is as long as the eye holds on to a picture. */
    private static final float STAYS = 0.62f;
    /** Half the width of a line of light, texels. */
    private static final double SPOT = 1.05;
    /** What a line comes to when it is drawn again every other tick, so that white is white. */
    private static final float GAIN = (float) (2 * (1 - STAYS) * (HIGH / (2.0 * Standard.ROWS)) / (SPOT * Math.sqrt(Math.PI)));
    /** Bright glass, by light; and how much light gets out of each place: the corners are round. */
    private static final int[] COLOUR = new int[1025];
    private static final float[] MASK = new float[WIDE * HIGH];
    private static int made;

    static {
        for (int i = 0; i < COLOUR.length; i++) {
            double v = Math.pow(i / 1024.0, 1 / 2.2);
            int r = (int) Math.round(13 + 227 * v), g = (int) Math.round(16 + 234 * v), b = (int) Math.round(17 + 238 * v);
            COLOUR[i] = 0xFF000000 | b << 16 | g << 8 | r;
        }
        for (int y = 0; y < HIGH; y++) {
            for (int x = 0; x < WIDE; x++) {
                double u = Math.abs((x + 0.5) / WIDE * 2 - 1), v = Math.abs((y + 0.5) / HIGH * 2 - 1);
                double cx = Math.max(0, u - 0.86) / 0.14 , cy = Math.max(0, v - 0.82) / 0.18;
                double edge = Math.max(0, Math.min(1, (1.02 - Math.hypot(cx, cy)) * 6));
                MASK[y * WIDE + x] = (float) (edge * (1 - 0.12 * (u * u + v * v)));
            }
        }
    }

    private final ResourceLocation location = Voltaic.asResource("dynamic/tube_" + made++);
    private final RenderType type;
    private final NativeImage[] levels = new NativeImage[MIPS + 1];
    private final float[] glow = new float[WIDE * HIGH];
    private boolean changed = true;
    private int idle;

    Tube() {
        for (int k = 0; k <= MIPS; k++) {
            levels[k] = new NativeImage(WIDE >> k, HIGH >> k, false);
        }
        TextureUtil.prepareImage(getId(), MIPS, WIDE, HIGH);
        Minecraft.getInstance().getTextureManager().register(location, this);
        type = Types.tube(location);
    }

    @Override
    public void load(ResourceManager resources) {}

    @Override
    public void close() {
        Minecraft.getInstance().getTextureManager().release(location);
        for (NativeImage level : levels) {
            level.close();
        }
    }

    /** Counts a tick; answers how many have gone by without a beam. */
    int idle() {
        if (++idle > 3) {
            fade();
        }
        return idle;
    }

    private void fade() {
        for (int i = 0; i < glow.length; i++) {
            glow[i] *= STAYS;
        }
        changed = true;
    }

    /** What the beam did in a tick. */
    void draw(Receiver.Line[] lines) {
        idle = 0;
        fade();
        for (Receiver.Line l : lines) {
            double at = l.y * HIGH;
            int from = Math.max(0, (int) Math.floor(l.left * WIDE)), to = Math.min(WIDE, (int) Math.ceil(l.right * WIDE));
            if (to <= from || at < -3 || at > HIGH + 3) {
                continue;
            }
            float step = Standard.COLUMNS / ((l.right - l.left) * WIDE), first = (from + 0.5f - l.left * WIDE) * step - 0.5f;
            for (int y = Math.max(0, (int) (at - 2.5)); y <= Math.min(HIGH - 1, (int) (at + 2.5)); y++) {
                double d = (y + 0.5 - at) / SPOT;
                float spot = (float) Math.exp(-d * d) * GAIN;
                float c = first;
                for (int x = from, i = y * WIDE + from; x < to; x++, i++, c += step) {
                    float p = Math.max(0, Math.min(Standard.COLUMNS - 1.001f, c));
                    int n = (int) p;
                    glow[i] += spot * (l.light[n] + (p - n) * (l.light[n + 1] - l.light[n]));
                }
            }
        }
    }

    private void paint() {
        changed = false;
        NativeImage im = levels[0];
        for (int y = 0, i = 0; y < HIGH; y++) {
            for (int x = 0; x < WIDE; x++, i++) {
                im.setPixelRGBA(x, y, COLOUR[(int) Math.min(1024, glow[i] * MASK[i] * 1024)]);
            }
        }
        for (int k = 1; k <= MIPS; k++) {
            NativeImage of = levels[k - 1], to = levels[k];
            for (int y = 0; y < HIGH >> k; y++) {
                for (int x = 0; x < WIDE >> k; x++) {
                    int a = of.getPixelRGBA(2 * x, 2 * y), b = of.getPixelRGBA(2 * x + 1, 2 * y), c = of.getPixelRGBA(2 * x, 2 * y + 1), d = of.getPixelRGBA(2 * x + 1, 2 * y + 1);
                    // two colours at a time: there is room between them for the sum of four
                    int rb = (a & 0xFF00FF) + (b & 0xFF00FF) + (c & 0xFF00FF) + (d & 0xFF00FF) >>> 2 & 0xFF00FF;
                    int g = (a & 0xFF00) + (b & 0xFF00) + (c & 0xFF00) + (d & 0xFF00) >>> 2 & 0xFF00;
                    to.setPixelRGBA(x, y, 0xFF000000 | rb | g);
                }
            }
        }
        bind();
        for (int k = 0; k <= MIPS; k++) {
            levels[k].upload(k, 0, 0, 0, 0, WIDE >> k, HIGH >> k, true, false);
        }
    }

    /** Draws it facing north (-z), its middle at {@code x}, {@code y}, seen from there with {@code wide} across. */
    public void render(PoseStack ms, MultiBufferSource buffer, float x, float y, float z, float wide) {
        if (changed) {
            paint();
        }
        float w = wide / 2, h = w * HIGH / WIDE;
        VertexConsumer vc = buffer.getBuffer(type);
        PoseStack.Pose pose = ms.last();
        corner(vc, pose, x + w, y + h, z, 0, 0);
        corner(vc, pose, x + w, y - h, z, 0, 1);
        corner(vc, pose, x - w, y - h, z, 1, 1);
        corner(vc, pose, x - w, y + h, z, 1, 0);
    }

    private static void corner(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v) {
        vc.addVertex(pose, x, y, z).setColor(0xFFFFFFFF).setUv(u, v).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    /** Mean light on the glass, 0 to 1, for tests. */
    public float mean() {
        double sum = 0;
        for (float g : glow) {
            sum += Math.min(1, g);
        }
        return (float) (sum / glow.length);
    }

    void clear() {
        Arrays.fill(glow, 0);
    }

    /** (The parts a render type is put together from are only to be had inside one.) */
    private static final class Types extends RenderType {
        private Types(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }

        static RenderType tube(ResourceLocation texture) {
            return create("voltaic_tube", DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS, 256, false, false,
                CompositeState.builder().setLightmapState(LIGHTMAP).setShaderState(RENDERTYPE_SOLID_SHADER)
                    .setTextureState(new RenderStateShard.TextureStateShard(texture, false, true)).createCompositeState(false));
        }
    }
}
