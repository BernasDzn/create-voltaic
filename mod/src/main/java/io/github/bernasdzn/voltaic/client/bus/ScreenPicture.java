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
package io.github.bernasdzn.voltaic.client.bus;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.content.bus.LedScreenBlockEntity;
import io.github.bernasdzn.voltaic.solver.board.LedScreen;
import java.util.BitSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

/** What a LED screen shows, as a texture with a texel for each of its pixels. Render thread only. */
public final class ScreenPicture extends AbstractTexture {
    /** Pixels along a character. */
    private static final int SIDE = 8;
    /** Smaller copies for looking at it from further away: down to a texel a character. */
    private static final int MIPS = 3;
    /** The light of an LED at each of its currents, 0 to 255, and what a dark one looks like. */
    private static final int[] LIGHT = {0, 96, 178, 255};
    private static final int[] DARK = {9, 10, 12};
    private static int made;

    private final ResourceLocation location;
    private final RenderType type;
    private final int columns, rows;
    private final NativeImage[] levels = new NativeImage[MIPS + 1];

    private ScreenPicture(int columns, int rows) {
        this.columns = columns;
        this.rows = rows;
        location = Voltaic.asResource("dynamic/led_screen_" + made++);
        for (int k = 0; k <= MIPS; k++) {
            levels[k] = new NativeImage(columns * SIDE >> k, rows * SIDE >> k, false);
        }
        TextureUtil.prepareImage(getId(), MIPS, columns * SIDE, rows * SIDE);
        Minecraft.getInstance().getTextureManager().register(location, this);
        type = Types.screen(location);
    }

    /** The picture of the screen {@code home} stands for, as it is now; null while it stands for none. */
    @Nullable
    public static ScreenPicture of(LedScreenBlockEntity home) {
        if (home.across() == 0 || home.isRemoved()) {
            return null;
        }
        ScreenPicture p = home.drawing() instanceof Drawing d ? d.picture : null;
        BitSet places = home.takeUndrawn();
        if (p == null || p.columns != home.columns() || p.rows != home.rows()) {
            p = new ScreenPicture(home.columns(), home.rows());
            home.drawing(new Drawing(p));
            places.set(0, home.columns() * home.rows());
        }
        if (!places.isEmpty()) {
            p.paint(home.picture(), places);
        }
        return p;
    }

    /** What a screen's block closes when it goes. */
    private record Drawing(ScreenPicture picture) implements AutoCloseable {
        @Override
        public void close() {
            Minecraft mc = Minecraft.getInstance();
            mc.execute(() -> {
                mc.getTextureManager().release(picture.location);
                for (NativeImage level : picture.levels) {
                    level.close();
                }
            });
        }
    }

    public ResourceLocation location() {
        return location;
    }

    public RenderType type() {
        return type;
    }

    /** Pixels across and down. */
    public int width() {
        return columns * SIDE;
    }

    public int height() {
        return rows * SIDE;
    }

    @Override
    public void load(ResourceManager resources) {}

    private void paint(byte[] bytes, BitSet places) {
        int left = columns, right = -1, top = rows, bottom = -1;
        for (int at = places.nextSetBit(0); at >= 0 && at < columns * rows; at = places.nextSetBit(at + 1)) {
            int column = at % columns, row = at / columns;
            left = Math.min(left, column);
            right = Math.max(right, column);
            top = Math.min(top, row);
            bottom = Math.max(bottom, row);
            place(bytes, at * LedScreen.PLACE, column * SIDE, row * SIDE);
        }
        if (right < 0) {
            return;
        }
        bind();
        for (int k = 0; k <= MIPS; k++) {
            int side = SIDE >> k, x = left * side, y = top * side;
            levels[k].upload(k, x, y, x, y, (right - left + 1) * side, (bottom - top + 1) * side, true, false);
        }
    }

    private void place(byte[] bytes, int from, int x, int y) {
        int colours = bytes[from + SIDE];
        int light = colour(colours & 15), ground = colour(colours >> 4 & 15);
        for (int row = 0; row < SIDE; row++) {
            for (int column = 0; column < SIDE; column++) {
                levels[0].setPixelRGBA(x + column, y + row, (bytes[from + row] >> column & 1) != 0 ? light : ground);
            }
        }
        for (int k = 1; k <= MIPS; k++) {
            int side = SIDE >> k, x0 = x >> k, y0 = y >> k;
            for (int row = 0; row < side; row++) {
                for (int column = 0; column < side; column++) {
                    levels[k].setPixelRGBA(x0 + column, y0 + row, half(levels[k - 1], 2 * (x0 + column), 2 * (y0 + row)));
                }
            }
        }
    }

    /** The colour a pixel has with colour {@code c} of 16: blue, green and red LEDs, and all of them brighter. */
    private static int colour(int c) {
        int out = 0xFF000000;
        for (int rgb = 0; rgb < 3; rgb++) {
            int light = LIGHT[(c >> 2 - rgb & 1) * 2 + (c >> 3)];
            out |= Math.max(DARK[rgb], light) << 8 * rgb;
        }
        return out;
    }

    /** Four texels in one, as light adds up. */
    private static int half(NativeImage of, int x, int y) {
        int out = 0xFF000000;
        for (int shift = 0; shift < 24; shift += 8) {
            int sum = 0;
            for (int i = 0; i < 4; i++) {
                int v = of.getPixelRGBA(x + (i & 1), y + (i >> 1)) >> shift & 255;
                sum += v * v;
            }
            out |= (int) Math.sqrt(sum / 4.0) << shift;
        }
        return out;
    }

    /** (The parts a render type is put together from are only to be had inside one.) */
    private static final class Types extends RenderType {
        private Types(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }

        static RenderType screen(ResourceLocation texture) {
            return create("voltaic_led_screen", DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS, 256, false, false,
                CompositeState.builder().setLightmapState(LIGHTMAP).setShaderState(RENDERTYPE_SOLID_SHADER)
                    .setTextureState(new RenderStateShard.TextureStateShard(texture, false, true)).createCompositeState(false));
        }
    }
}
