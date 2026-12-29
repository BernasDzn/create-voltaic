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

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** What a train, a door or anything else that moves in one piece looks like: the outsides of its blocks, as rectangles. */
final class ContraptionLook {
    private static final int MOST = 8000;
    /** Rebuilt no more often than this while the looks of its blocks come in, ticks. */
    private static final int INTERVAL = 20;

    private record Built(EntityLook look, int version, long at) {}

    private static final Map<Contraption, Built> ALL = new WeakHashMap<>();

    private ContraptionLook() {}

    /** Server thread. */
    @Nullable
    static EntityLook of(AbstractContraptionEntity e, long now) {
        Contraption c = e.getContraption();
        if (c == null) {
            return null;
        }
        Built b = ALL.get(c);
        int version = Looks.version();
        if (b == null || b.version != version && now - b.at > INTERVAL) {
            b = new Built(build(c), version, now);
            ALL.put(c, b);
        }
        return b.look;
    }

    /** How it is turned: where its own three axes point, one after the other. */
    static double[] turn(AbstractContraptionEntity e) {
        double[] m = new double[9];
        for (int i = 0; i < 3; i++) {
            Vec3 v = e.applyRotation(new Vec3(i == 0 ? 1 : 0, i == 1 ? 1 : 0, i == 2 ? 1 : 0), 1);
            m[i * 3] = v.x;
            m[i * 3 + 1] = v.y;
            m[i * 3 + 2] = v.z;
        }
        return m;
    }

    private static EntityLook build(Contraption c) {
        Map<BlockPos, BlockLook> blocks = new HashMap<>();
        for (StructureBlockInfo info : c.getBlocks().values()) {
            BlockLook look = Looks.of(info.state());
            if (look.kind() != BlockLook.NOTHING) {
                blocks.put(info.pos(), look);
            }
        }
        List<float[]> shapes = new ArrayList<>();
        List<Byte> across = new ArrayList<>(), down = new ArrayList<>();
        ByteArrayOutputStream texels = new ByteArrayOutputStream();
        int[] depth = new int[256], shade = new int[256];
        for (var entry : blocks.entrySet()) {
            BlockPos p = entry.getKey();
            BlockLook look = entry.getValue();
            for (Direction d : Direction.values()) {
                BlockLook next = blocks.get(p.relative(d));
                if (next != null && next.kind() == BlockLook.CUBE || shapes.size() > MOST) {
                    continue;
                }
                // what one sees from that side: how deep it is in each of 16 x 16 places, and its shade
                int axis = d.getAxis().ordinal(), a = axis == 0 ? 2 : 0, b = axis == 1 ? 2 : 1;
                boolean far = d.getAxisDirection() == Direction.AxisDirection.POSITIVE;
                int[] at = new int[3];
                int layers = 0;
                for (int j = 0; j < 16; j++) {
                    for (int i = 0; i < 16; i++) {
                        at[a] = i;
                        at[b] = j;
                        int k = 0, s = 0;
                        if (look.kind() == BlockLook.CUBE) {
                            at[axis] = far ? 15 : 0;
                            s = look.shades()[BlockLook.texel(d.get3DDataValue(), at[0], at[1], at[2])] & 255;
                        } else {
                            for (; k < 16 && s == 0; k++) {
                                at[axis] = far ? 15 - k : k;
                                s = look.shades()[BlockLook.voxel(at[0], at[1], at[2])] & 255;
                            }
                            k--;
                        }
                        depth[j * 16 + i] = s == 0 ? -1 : k;
                        shade[j * 16 + i] = s;
                        layers |= s == 0 ? 0 : 1 << k;
                    }
                }
                for (int layer = 0; layer < 16; layer++) {
                    if ((layers >> layer & 1) == 0) {
                        continue;
                    }
                    int i0 = 16, i1 = -1, j0 = 16, j1 = -1;
                    for (int k = 0; k < 256; k++) {
                        if (depth[k] == layer) {
                            i0 = Math.min(i0, k & 15);
                            i1 = Math.max(i1, k & 15);
                            j0 = Math.min(j0, k >> 4);
                            j1 = Math.max(j1, k >> 4);
                        }
                    }
                    float[] s = new float[EntityLook.NUMBERS];
                    s[axis] = (far ? 16 - layer : layer) / 16f;
                    s[a] = i0 / 16f;
                    s[b] = j0 / 16f;
                    s[0] += p.getX();
                    s[1] += p.getY();
                    s[2] += p.getZ();
                    s[3 + a] = (i1 - i0 + 1) / 16f;
                    s[6 + b] = (j1 - j0 + 1) / 16f;
                    shapes.add(s);
                    across.add((byte) (i1 - i0 + 1));
                    down.add((byte) (j1 - j0 + 1));
                    for (int j = j0; j <= j1; j++) {
                        for (int i = i0; i <= i1; i++) {
                            texels.write(depth[j * 16 + i] == layer ? shade[j * 16 + i] : 0);
                        }
                    }
                }
            }
        }
        int n = shapes.size();
        float[] shape = new float[n * EntityLook.NUMBERS];
        byte[] wide = new byte[n], high = new byte[n];
        for (int i = 0; i < n; i++) {
            System.arraycopy(shapes.get(i), 0, shape, i * EntityLook.NUMBERS, EntityLook.NUMBERS);
            wide[i] = across.get(i);
            high[i] = down.get(i);
        }
        return new EntityLook(n, shape, new boolean[n], wide, high, texels.toByteArray(), 0, 0);
    }
}
