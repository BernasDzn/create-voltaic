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
package io.github.bernasdzn.voltaic.content.television;

import net.minecraft.network.FriendlyByteBuf;

/**
 * What a creature or a thing looks like to a television camera, as a player's game draws it: rectangles with a few texels
 * each, standing at the origin and facing south. With them goes how far each is moved by a stride, and which of them turn with the head.
 */
public final class EntityLook {
    private static final int MOST = 3000, MOST_TEXELS = 1 << 17;
    /** Longest side of a rectangle, texels. */
    public static final int SIDE = 16;

    /** Numbers of a rectangle: a corner, the two sides from it, and what a stride adds to each of the three. */
    public static final int NUMBERS = 18;

    final int count;
    /** {@link #NUMBERS} for each. */
    final float[] shape;
    final boolean[] head;
    final byte[] across, down;
    /** Where the texels of each begin; 0 is clear, else 1 to 255 from black to white. */
    final int[] starts;
    final byte[] texels;
    /** The point the head turns about, over the feet. */
    final float neckY, neckZ;

    public EntityLook(int count, float[] shape, boolean[] head, byte[] across, byte[] down, byte[] texels, float neckY, float neckZ) {
        this.count = count;
        this.shape = shape;
        this.head = head;
        this.across = across;
        this.down = down;
        this.texels = texels;
        this.neckY = neckY;
        this.neckZ = neckZ;
        starts = new int[count + 1];
        for (int i = 0; i < count; i++) {
            starts[i + 1] = starts[i] + across[i] * down[i];
        }
        if (starts[count] != texels.length) {
            throw new IllegalArgumentException("texels");
        }
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(count);
        buf.writeFloat(neckY);
        buf.writeFloat(neckZ);
        for (int i = 0; i < count; i++) {
            buf.writeBoolean(head[i]);
            buf.writeByte(across[i]);
            buf.writeByte(down[i]);
            for (int k = 0; k < NUMBERS; k++) {
                buf.writeFloat(shape[i * NUMBERS + k]);
            }
        }
        buf.writeBytes(texels);
    }

    public static EntityLook read(FriendlyByteBuf buf) {
        int count = buf.readVarInt(), texels = 0;
        if (count < 0 || count > MOST) {
            throw new IllegalArgumentException("too much of it");
        }
        float neckY = buf.readFloat(), neckZ = buf.readFloat();
        float[] shape = new float[count * NUMBERS];
        boolean[] head = new boolean[count];
        byte[] across = new byte[count], down = new byte[count];
        for (int i = 0; i < count; i++) {
            head[i] = buf.readBoolean();
            across[i] = buf.readByte();
            down[i] = buf.readByte();
            if (across[i] < 1 || across[i] > SIDE || down[i] < 1 || down[i] > SIDE) {
                throw new IllegalArgumentException("a side of " + across[i] + " by " + down[i]);
            }
            texels += across[i] * down[i];
            for (int k = 0; k < NUMBERS; k++) {
                float v = buf.readFloat();
                shape[i * NUMBERS + k] = Float.isFinite(v) ? Math.max(-64, Math.min(64, v)) : 0;
            }
        }
        if (texels > MOST_TEXELS) {
            throw new IllegalArgumentException("too much of it");
        }
        byte[] all = new byte[texels];
        buf.readBytes(all);
        return new EntityLook(count, shape, head, across, down, all, neckY, neckZ);
    }
}
