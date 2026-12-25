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
package io.github.bernasdzn.voltaic.client.render.board;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.client.board.look.BoardSurface;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.MipmapGenerator;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

/**
 * The painted faces of the boards being drawn, side by side in one texture: a picture for each
 * design, and one for each way a board has burnt.
 */
final class FaceAtlas extends AbstractTexture {
    static final ResourceLocation LOCATION = Voltaic.asResource("dynamic/board_faces");

    /** Down to a picture of 4 x 4 texels; smaller ones would run into their neighbours. */
    private static final int MIPS = 4;
    private static final int LARGEST = 4096;
    /** How long a picture nobody drew keeps its place, in milliseconds. */
    private static final long KEPT = 2000;

    @Nullable private static FaceAtlas atlas;

    /** A picture's place. */
    static final class Tile {
        private final String key;
        private final int column, row;
        private long used;
        private boolean gone;

        private Tile(String key, int column, int row) {
            this.key = key;
            this.column = column;
            this.row = row;
        }
    }

    private final Map<String, Tile> tiles = new HashMap<>();
    /** Texels along the texture's side, or 0 before there is one. */
    private int side;
    private int next;
    private boolean full;

    static FaceAtlas get() {
        if (atlas == null) {
            atlas = new FaceAtlas();
            Minecraft.getInstance().getTextureManager().register(LOCATION, atlas);
        }
        return atlas;
    }

    @Override
    public void load(ResourceManager resources) {}

    /**
     * Where the picture {@code key} is, painting it first if it isn't here.
     *
     * @param last what this gave for the same key before, or null
     * @return null for this frame if there is no room
     */
    @Nullable
    Tile tile(@Nullable Tile last, String key, Supplier<int[]> picture) {
        long now = Util.getMillis();
        Tile t = last != null && !last.gone ? last : tiles.get(key);
        if (t == null) {
            t = place(key, now);
            if (t == null) {
                return null;
            }
            tiles.put(key, t);
            paint(t, picture.get());
        }
        t.used = now;
        return t;
    }

    /** Texture coordinates of a point of a picture, 0 to 1 across and down it. */
    float u(Tile t, double f) {
        return (float) ((t.column + f) * BoardSurface.SIZE / side);
    }

    float v(Tile t, double f) {
        return (float) ((t.row + f) * BoardSurface.SIZE / side);
    }

    @Nullable
    private Tile place(String key, long now) {
        if (side == 0) {
            resize(1024);
        }
        int across = side / BoardSurface.SIZE;
        if (next < across * across) {
            Tile t = new Tile(key, next % across, next / across);
            next++;
            return t;
        }
        for (Iterator<Tile> it = tiles.values().iterator(); it.hasNext();) {
            Tile old = it.next();
            if (now - old.used > KEPT) {
                it.remove();
                old.gone = true;
                return new Tile(key, old.column, old.row);
            }
        }
        full = true;
        return null;
    }

    /** Makes room for more if there was too little, once nothing drawn waits to be shown any more. */
    static void afterFrame() {
        if (atlas != null && atlas.full) {
            atlas.full = false;
            if (atlas.side < LARGEST) {
                atlas.resize(atlas.side * 2);
            }
        }
    }

    private void resize(int to) {
        side = to;
        next = 0;
        tiles.values().forEach(t -> t.gone = true);
        tiles.clear();
        TextureUtil.prepareImage(getId(), MIPS, side, side);
        setFilter(false, true);
    }

    private void paint(Tile t, int[] picture) {
        int n = BoardSurface.SIZE;
        NativeImage image = new NativeImage(n, n, false);
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                int c = picture[y * n + x];
                image.setPixelRGBA(x, y, c & 0xFF00FF00 | c >> 16 & 0xFF | (c & 0xFF) << 16); // it wants ABGR
            }
        }
        NativeImage[] levels = MipmapGenerator.generateMipLevels(new NativeImage[] {image}, MIPS);
        bind();
        for (int i = 0; i <= MIPS; i++) {
            levels[i].upload(i, t.column * n >> i, t.row * n >> i, 0, 0, n >> i, n >> i, true, true);
        }
    }
}
