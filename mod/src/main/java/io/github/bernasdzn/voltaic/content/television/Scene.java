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
import io.github.bernasdzn.voltaic.solver.television.Standard;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What a camera's lens throws on its tube: the world in front of it, along one ray for each point of each line. Made on the
 * server's thread, which only notes where the chunks and the creatures are; the rays go through them on another, line by line
 * as the beam needs them, so what moves fast leans over as it did in front of real cameras.
 *
 * <p>Blocks are read while the game may be changing them. A block's state is one number read in one go, so the worst that
 * comes of it is a point of the picture a tick early.
 */
public final class Scene {
    /** How far it sees, blocks. */
    public static final int REACH = 96;
    private static final int AIR_Y = 192, CLOUD_REACH = 700;
    /** Light left by each kind of face, as the game shades them: down, up, north, south, west, east. */
    private static final float[] FACE = {0.5f, 1, 0.8f, 0.8f, 0.6f, 0.6f};
    /** Screen shades to light, and light levels to how bright the game draws them. */
    private static final float[] LINEAR = new float[1024], LEVEL = new float[16];

    static {
        for (int i = 0; i < LINEAR.length; i++) {
            LINEAR[i] = (float) Math.pow(i / 700.0, 2.2); // up to half as bright again as white: what gives light itself
        }
        for (int i = 0; i < 16; i++) {
            float v = i / 15f;
            LEVEL[i] = v / (4 - 3 * v);
        }
    }

    /** Something with a shape of its own, where it is in this tick. */
    private record Thing(EntityLook look, double x, double y, double z, float yaw, float headYaw, float pitch, float stride, double[] turn) {}

    /** A picture that gives light: the screen of a television set in view. */
    record Screen(Vec3 corner, Vec3 across, Vec3 down, int columns, int rows, float[] light) {}

    private final double ex, ey, ez;
    /** Forward, and the ends of half the picture to the right and up. */
    private final double fx, fy, fz, rx, ry, rz, ux, uy, uz;
    private final double tanAcross;
    private final BlockPos own;
    private final int chunkX, chunkZ, chunksX, chunksZ, lowest;
    private final LevelChunkSection[][] sections;
    private final LayerLightEventListener blockLight, skyLight;
    private final List<Thing> things = new ArrayList<>();
    private final List<Screen> screens;
    private final float day, starlight;
    private final float skyHigh, skyLow;
    private final double sunX, sunY;
    private final double drift;
    private final boolean hasSky, clouds;
    private final int bottom, top;

    /**
     * @param eye   where the lens is
     * @param own   the camera's own block, which it looks through
     * @param angle how wide it sees, degrees
     * @param strides how far each creature's legs are, kept between fields
     */
    Scene(ServerLevel level, Vec3 eye, BlockPos own, float yaw, float pitch, float angle, Strides strides, List<Screen> screens) {
        ex = eye.x;
        ey = eye.y;
        ez = eye.z;
        this.own = own;
        this.screens = screens;
        double cy = Math.cos(Math.toRadians(yaw)), sy = Math.sin(Math.toRadians(yaw));
        double cp = Math.cos(Math.toRadians(pitch)), sp = Math.sin(Math.toRadians(pitch));
        fx = -sy * cp;
        fy = -sp;
        fz = cy * cp;
        tanAcross = Math.tan(Math.toRadians(angle / 2));
        double t = tanAcross, d = tanAcross * 0.75;
        rx = -cy * t;
        ry = 0;
        rz = -sy * t;
        ux = -sy * sp * d;
        uy = cp * d;
        uz = cy * sp * d;

        chunkX = Mth.floor(ex - REACH) >> 4;
        chunkZ = Mth.floor(ez - REACH) >> 4;
        chunksX = (Mth.floor(ex + REACH) >> 4) - chunkX + 1;
        chunksZ = (Mth.floor(ez + REACH) >> 4) - chunkZ + 1;
        sections = new LevelChunkSection[chunksX * chunksZ][];
        lowest = level.getMinSection();
        bottom = level.getMinBuildHeight();
        top = level.getMaxBuildHeight();
        for (int z = 0; z < chunksZ; z++) {
            for (int x = 0; x < chunksX; x++) {
                // a chunk behind the lens can't be seen
                double mx = (chunkX + x) * 16 + 8 - ex, mz = (chunkZ + z) * 16 + 8 - ez;
                if (Math.abs(pitch) < 60 && mx * -sy + mz * cy < -12) {
                    continue;
                }
                LevelChunk c = level.getChunkSource().getChunkNow(chunkX + x, chunkZ + z);
                sections[z * chunksX + x] = c == null ? null : c.getSections();
            }
        }
        blockLight = level.getLightEngine().getLayerListener(LightLayer.BLOCK);
        skyLight = level.getLightEngine().getLayerListener(LightLayer.SKY);

        hasSky = level.dimensionType().hasSkyLight();
        clouds = level.dimensionType().natural();
        float turn = level.getTimeOfDay(1);
        double angleOfSun = turn * 2 * Math.PI; // 0 at noon
        float rain = level.getRainLevel(1), thunder = level.getThunderLevel(1);
        float bright = Mth.clamp((float) Math.cos(angleOfSun) * 2 + 0.2f, 0, 1);
        day = bright * (1 - rain * 0.3f) * (1 - thunder * 0.3f);
        starlight = 1 - bright;
        skyHigh = !hasSky ? 0.02f : 0.006f + 0.30f * day;
        skyLow = !hasSky ? 0.04f : 0.015f + 0.55f * day;
        sunX = -Math.sin(angleOfSun);
        sunY = Math.cos(angleOfSun);
        drift = level.getGameTime() * 0.03;

        Vec3 f = new Vec3(fx, fy, fz);
        double spread = REACH * Math.hypot(tanAcross, tanAcross * 0.75);
        AABB box = new AABB(eye, eye.add(f.scale(REACH))).inflate(Math.min(spread, REACH));
        for (Entity e : level.getEntities((Entity) null, box, e -> !e.isInvisible() && !e.isSpectator())) {
            double far = e.position().add(0, e.getBbHeight() / 2, 0).subtract(eye).dot(f);
            if (e instanceof AbstractContraptionEntity c) {
                EntityLook built = ContraptionLook.of(c, level.getGameTime());
                if (built != null) {
                    Vec3 from = c.toGlobalVector(Vec3.ZERO, 1).subtract(eye);
                    things.add(new Thing(built, from.x, from.y, from.z, 0, 0, 0, 0, ContraptionLook.turn(c)));
                }
                continue;
            }
            // a creature smaller than a point of the picture needn't be drawn
            if (far < -e.getBbWidth() || Math.max(e.getBbHeight(), e.getBbWidth()) * Standard.COLUMNS < far * tanAcross * 2) {
                continue;
            }
            EntityLook look = Looks.of(e, level.getGameTime());
            if (look != null) {
                boolean alive = e instanceof LivingEntity;
                float body = alive ? ((LivingEntity) e).yBodyRot : e.getYRot(), head = e.getYHeadRot();
                things.add(new Thing(look, e.getX() - ex, e.getY() - ey, e.getZ() - ez, body, alive ? Mth.wrapDegrees(head - body) : 0,
                    alive ? e.getXRot() : 0, strides.of(e, level.getGameTime()), null));
            }
        }
    }

    // ---- the rays -------------------------------------------------------------------

    private final float[] depth = new float[Standard.ROWS * Standard.COLUMNS];
    // what the last ray came to
    private float seen, at;
    private long litCell = Long.MIN_VALUE;
    private float litLevel;

    /** The rows of one field into {@code light}: 1 is a white wall in the sun. */
    public void scan(boolean second, float[] light) {
        int seed = (int) (drift * 977);
        for (int row = 0; row < Standard.ROWS; row++) {
            double v = 1 - 2 * (2 * row + (second ? 1.5 : 0.5)) / (2.0 * Standard.ROWS);
            for (int c = 0; c < Standard.COLUMNS; c++) {
                // a point sees a little spot: each time another part of it, which the tube's lag makes a mean of
                seed = seed * 1664525 + 1013904223;
                double u = 2 * (c + 0.5 + ((seed >>> 16 & 255) - 127.5) / 420) / Standard.COLUMNS - 1;
                ray(fx + rx * u + ux * v, fy + uy * v, fz + rz * u + uz * v);
                light[row * Standard.COLUMNS + c] = seen;
                depth[row * Standard.COLUMNS + c] = at;
            }
        }
        for (Screen s : screens) {
            draw(s, second, light);
        }
        for (Thing t : things) {
            draw(t, second, light);
        }
    }

    private void ray(double dx, double dy, double dz) {
        double far = REACH / Math.sqrt(dx * dx + dy * dy + dz * dz);
        int x = Mth.floor(ex), y = Mth.floor(ey), z = Mth.floor(ez);
        int sx = dx > 0 ? 1 : -1, sy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
        double px = Math.abs(1 / dx), py = Math.abs(1 / dy), pz = Math.abs(1 / dz);
        double tx = (dx > 0 ? x + 1 - ex : ex - x) * px, ty = (dy > 0 ? y + 1 - ey : ey - y) * py, tz = (dz > 0 ? z + 1 - ez : ez - z) * pz;
        double t = 0;
        int side = dy > 0 ? 0 : 1;
        // what has been gathered on the way through water, and how much of the rest still comes through
        float gathered = 0, clear = 1;
        boolean wet = false;
        while (t < far) {
            int cx = (x >> 4) - chunkX, cz = (z >> 4) - chunkZ;
            if (cx < 0 || cz < 0 || cx >= chunksX || cz >= chunksZ || y < bottom && sy < 0 || y >= top && sy > 0) {
                break;
            }
            LevelChunkSection[] column = sections[cz * chunksX + cx];
            int section = (y >> 4) - lowest;
            LevelChunkSection s = column == null || section < 0 || section >= column.length ? null : column[section];
            if (s == null || s.hasOnlyAir()) {
                // to the far side of these 16 x 16 x 16 in one go
                int nx = sx > 0 ? 15 - (x & 15) : x & 15, ny = sy > 0 ? 15 - (y & 15) : y & 15, nz = sz > 0 ? 15 - (z & 15) : z & 15;
                double ax = tx + nx * px, ay = ty + ny * py, az = tz + nz * pz;
                double out = Math.min(ax, Math.min(ay, az));
                if (column == null && t > 0 && out > 0) {
                    // land that isn't there: haze
                    at = (float) (REACH * 2);
                    seen = gathered + clear * haze(dy);
                    return;
                }
                t = out;
                if (out == ax) {
                    side = sx > 0 ? 4 : 5;
                } else {
                    side = out == ay ? sy > 0 ? 0 : 1 : sz > 0 ? 2 : 3;
                }
                double hx = ex + dx * out, hy = ey + dy * out, hz = ez + dz * out;
                int bx = x, by = y, bz = z;
                x = out == ax ? x + sx * (nx + 1) : clamp(Mth.floor(hx), bx, sx, nx);
                y = out == ay && out != ax ? y + sy * (ny + 1) : clamp(Mth.floor(hy), by, sy, ny);
                z = out == az && out != ax && out != ay ? z + sz * (nz + 1) : clamp(Mth.floor(hz), bz, sz, nz);
                tx = (dx > 0 ? x + 1 - ex : ex - x) * px;
                ty = (dy > 0 ? y + 1 - ey : ey - y) * py;
                tz = (dz > 0 ? z + 1 - ez : ez - z) * pz;
                continue;
            }
            double next = Math.min(tx, Math.min(ty, tz));
            BlockState state = s.getBlockState(x & 15, y & 15, z & 15);
            if (!state.isAir() && !(x == own.getX() && y == own.getY() && z == own.getZ())) {
                FluidState fluid = state.getFluidState();
                if (!fluid.isEmpty()) {
                    // a surface a little under the block's top, unless there is more of it above
                    double level = above(x, y, z).getFluidState().isEmpty() ? 0.88 : 1, from = ey + dy * t - y, to = ey + dy * next - y;
                    if (!wet && Math.min(from, to) < level) {
                        double meets = from <= level ? t : (y + level - ey) / dy;
                        if (fluid.is(FluidTags.LAVA)) {
                            at = (float) meets;
                            seen = gathered + clear * 1.1f;
                            return;
                        }
                        wet = true;
                        float lit = light(x, y + 1, z);
                        // still water gives back some of the sky at a flat angle
                        double flat = 1 - Math.abs(dy) / Math.sqrt(dx * dx + dy * dy + dz * dz);
                        gathered += clear * lin(0.33f * lit) + clear * (float) (0.4 * flat * flat) * skyLow * lit;
                        clear *= 0.45f;
                    }
                } else {
                    wet = false;
                }
                BlockLook look = state.getBlock() instanceof LiquidBlock ? BlockLook.NONE : Looks.of(state);
                float shade = look.kind() == BlockLook.NOTHING ? -1 : look.kind() == BlockLook.CUBE
                    ? cube(look.shades(), ex + dx * t - x, ey + dy * t - y, ez + dz * t - z, side, t)
                    : voxels(look.shades(), x, y, z, dx, dy, dz, t, next, side);
                if (shade > 0) {
                    double hit = look.kind() == BlockLook.CUBE ? t : at;
                    float lit = light(side == 4 ? x - 1 : side == 5 ? x + 1 : x, side == 0 ? y - 1 : side == 1 ? y + 1 : y,
                        side == 2 ? z - 1 : side == 3 ? z + 1 : z);
                    if (look.kind() == BlockLook.VOXELS) {
                        lit = Math.max(lit, light(x, y, z));
                    }
                    int own = state.getLightEmission();
                    float value = own > 0 ? Math.max(shade * lit, shade * (0.55f + 0.75f * own / 15f)) : shade * lit;
                    float fog = (float) (hit / far);
                    fog = fog * fog * fog * fog;
                    seen = gathered + clear * (lin(value) * (1 - fog) + haze(dy) * fog);
                    at = (float) hit;
                    return;
                }
            }
            t = next;
            if (tx <= ty && tx <= tz) {
                x += sx;
                tx += px;
                side = sx > 0 ? 4 : 5;
            } else if (ty <= tz) {
                y += sy;
                ty += py;
                side = sy > 0 ? 0 : 1;
            } else {
                z += sz;
                tz += pz;
                side = sz > 0 ? 2 : 3;
            }
        }
        at = REACH * 2;
        seen = gathered + clear * sky(dx, dy, dz);
    }

    private static int clamp(int v, int from, int step, int most) {
        return step > 0 ? Math.max(from, Math.min(from + most, v)) : Math.max(from - most, Math.min(from, v));
    }

    private BlockState above(int x, int y, int z) {
        LevelChunkSection[] column = sections[((z >> 4) - chunkZ) * chunksX + (x >> 4) - chunkX];
        int section = (y + 1 >> 4) - lowest;
        return column == null || section < 0 || section >= column.length ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()
            : column[section].getBlockState(x & 15, y + 1 & 15, z & 15);
    }

    /** The shade of the point of a cube where a ray comes in, or -1 where it is clear. */
    private static float cube(byte[] shades, double x, double y, double z, int side, double t) {
        if (t <= 0) {
            return -1; // from inside
        }
        int texel = shades[BlockLook.texel(side, sixteenth(x), sixteenth(y), sixteenth(z))] & 255;
        return texel == 0 ? -1 : texel / 255f * FACE[side];
    }

    private static int sixteenth(double x) {
        return Math.max(0, Math.min(15, (int) (x * 16)));
    }

    /** The same for a block with a shape: on through its sixteenths. */
    private float voxels(byte[] shades, int bx, int by, int bz, double dx, double dy, double dz, double from, double to, int side) {
        double lx = (ex - bx) * 16, ly = (ey - by) * 16, lz = (ez - bz) * 16;
        double vx = dx * 16, vy = dy * 16, vz = dz * 16;
        int x = Math.max(0, Math.min(15, Mth.floor(lx + vx * from))), y = Math.max(0, Math.min(15, Mth.floor(ly + vy * from))),
            z = Math.max(0, Math.min(15, Mth.floor(lz + vz * from)));
        int sx = dx > 0 ? 1 : -1, sy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
        double px = Math.abs(1 / vx), py = Math.abs(1 / vy), pz = Math.abs(1 / vz);
        double tx = (dx > 0 ? x + 1 - lx : lx - x) * px, ty = (dy > 0 ? y + 1 - ly : ly - y) * py, tz = (dz > 0 ? z + 1 - lz : lz - z) * pz;
        double t = from;
        while (true) {
            int shade = shades[BlockLook.voxel(x, y, z)] & 255;
            if (shade != 0) {
                at = (float) t;
                return shade / 255f * FACE[side];
            }
            if (tx <= ty && tx <= tz) {
                x += sx;
                t = tx;
                tx += px;
                side = sx > 0 ? 4 : 5;
            } else if (ty <= tz) {
                y += sy;
                t = ty;
                ty += py;
                side = sy > 0 ? 0 : 1;
            } else {
                z += sz;
                t = tz;
                tz += pz;
                side = sz > 0 ? 2 : 3;
            }
            if (((x | y | z) & ~15) != 0 || t > to + 1e-9) {
                return -1;
            }
        }
    }

    /** How bright the game would draw something white there. */
    private float light(int x, int y, int z) {
        long cell = BlockPos.asLong(x, y, z);
        if (cell != litCell) {
            litCell = cell;
            BlockPos p = BlockPos.of(cell);
            int block, sky;
            try {
                block = blockLight.getLightValue(p);
                sky = hasSky ? skyLight.getLightValue(p) : 0;
            } catch (RuntimeException e) { // the light is being worked out just there
                block = 0;
                sky = 8;
            }
            litLevel = Math.min(1, LEVEL[Mth.clamp(sky, 0, 15)] * (0.2f + 0.8f * day) + 1.25f * LEVEL[Mth.clamp(block, 0, 15)] + (hasSky ? 0.04f : 0.2f));
        }
        return litLevel;
    }

    private static float lin(float shade) {
        return LINEAR[Math.max(0, Math.min(LINEAR.length - 1, (int) (shade * 700)))];
    }

    private float haze(double dy) {
        return dy < 0 ? skyLow * 0.9f : skyLow;
    }

    private float sky(double dx, double dy, double dz) {
        double l = Math.sqrt(dx * dx + dy * dy + dz * dz), x = dx / l, y = dy / l, z = dz / l;
        if (!hasSky) {
            return skyHigh;
        }
        float up = (float) Math.min(1, Math.max(0, y) * 2.2);
        float light = skyLow + (skyHigh - skyLow) * up;
        if (y < 0) {
            return light;
        }
        // the sun and the moon go over from east to west, square as they are
        double along = x * sunX + y * sunY;
        double across = x * sunY - y * sunX;
        if (Math.abs(across) < 0.10 && Math.abs(z) < 0.10 && day + starlight > 0) {
            if (along > 0) {
                light = Math.max(light, 1.5f * Math.max(0.15f, day));
            } else if (Math.abs(across) < 0.07 && Math.abs(z) < 0.07) {
                light = Math.max(light, 0.35f);
            }
        } else if (starlight > 0.3f) {
            int h = (int) ((x + 1) * 90) * 73856093 ^ (int) ((z + 1) * 90) * 19349663 ^ (int) (y * 90) * 83492791;
            h ^= h >>> 13;
            if ((h * 0x5bd1e995 >>> 22) == 7) {
                light += 0.12f * starlight;
            }
        }
        if (clouds && y > 0.02 && ey < AIR_Y) {
            double t = (AIR_Y - ey) / y;
            if (t < CLOUD_REACH) {
                float cloud = cloud((ex + x * t + drift) / 12, (ez + z * t) / 12);
                float thin = (float) (1 - t / CLOUD_REACH);
                light += (0.02f + 0.75f * day - light) * cloud * 0.8f * thin;
            }
        }
        return light;
    }

    /** Whether there is cloud over a place, in cells of 12 blocks. */
    private static float cloud(double x, double z) {
        int cx = Mth.floor(x), cz = Mth.floor(z);
        // patches: cells that agree with the wider ones around them
        float wide = noise(cx >> 2, cz >> 2) * 0.6f + noise(cx >> 1, cz >> 1) * 0.3f + noise(cx, cz) * 0.2f;
        return wide > 0.62f ? 1 : 0;
    }

    private static float noise(int x, int z) {
        int h = x * 374761393 + z * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65536f;
    }

    // ---- creatures ------------------------------------------------------------------

    private void draw(Thing t, boolean second, float[] light) {
        EntityLook look = t.look;
        double cy = Math.cos(Math.toRadians(t.yaw)), sy = Math.sin(Math.toRadians(t.yaw));
        double hc = Math.cos(Math.toRadians(t.headYaw)), hs = Math.sin(Math.toRadians(t.headYaw));
        double pc = Math.cos(Math.toRadians(t.pitch)), ps = Math.sin(Math.toRadians(t.pitch));
        float lit = light(Mth.floor(t.x + ex), Mth.floor(t.y + ey + 0.6), Mth.floor(t.z + ez));
        double[] p = new double[9];
        for (int i = 0; i < look.count; i++) {
            for (int k = 0; k < 3; k++) {
                int n = i * EntityLook.NUMBERS + k * 3;
                double x = look.shape[n] + t.stride * look.shape[n + 9], y = look.shape[n + 1] + t.stride * look.shape[n + 10],
                    z = look.shape[n + 2] + t.stride * look.shape[n + 11];
                if (look.head[i]) {
                    double ny = k == 0 ? look.neckY : 0, nz = k == 0 ? look.neckZ : 0;
                    y -= ny;
                    z -= nz;
                    double y1 = y * pc - z * ps, z1 = y * ps + z * pc;
                    double x2 = x * hc - z1 * hs, z2 = x * hs + z1 * hc;
                    x = x2;
                    y = y1 + ny;
                    z = z2 + nz;
                }
                if (t.turn != null) {
                    double[] m = t.turn;
                    p[k * 3] = x * m[0] + y * m[3] + z * m[6] + (k == 0 ? t.x : 0);
                    p[k * 3 + 1] = x * m[1] + y * m[4] + z * m[7] + (k == 0 ? t.y : 0);
                    p[k * 3 + 2] = x * m[2] + y * m[5] + z * m[8] + (k == 0 ? t.z : 0);
                    continue;
                }
                p[k * 3] = x * cy - z * sy + (k == 0 ? t.x : 0);
                p[k * 3 + 1] = y + (k == 0 ? t.y : 0);
                p[k * 3 + 2] = x * sy + z * cy + (k == 0 ? t.z : 0);
            }
            double nx = p[4] * p[8] - p[5] * p[7], ny = p[5] * p[6] - p[3] * p[8], nz = p[3] * p[7] - p[4] * p[6];
            double n = Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (n < 1e-9) {
                continue;
            }
            // lit from above, and more from one side than from the other, as the game does it
            float shade = (float) (0.55 + 0.35 * Math.abs(ny) / n + 0.2 * Math.abs(0.8 * nz + 0.4 * nx) / n) * lit;
            rectangle(p, nx, ny, nz, look.across[i], look.down[i], second, light, look.texels, look.starts[i], shade, null);
        }
    }

    private void draw(Screen s, boolean second, float[] light) {
        double[] p = {s.corner.x - ex, s.corner.y - ey, s.corner.z - ez, s.across.x, s.across.y, s.across.z, s.down.x, s.down.y, s.down.z};
        Vec3 n = s.across.cross(s.down);
        rectangle(p, n.x, n.y, n.z, s.columns, s.rows, second, light, null, 0, 1, s.light);
    }

    /** Draws what of a rectangle is nearer than what is there: corner and sides in {@code p}, {@code n} square to it. */
    private void rectangle(double[] p, double nx, double ny, double nz, int across, int down, boolean second, float[] light,
                           byte[] texels, int start, float shade, float[] own) {
        // where its corners are in the picture
        double least = 1e9, most = -1e9, high = -1e9, low = 1e9;
        double rr = tanAcross * tanAcross, uu = rr * 0.5625;
        for (int k = 0; k < 4; k++) {
            double x = p[0] + (k & 1) * p[3] + (k >> 1) * p[6], y = p[1] + (k & 1) * p[4] + (k >> 1) * p[7], z = p[2] + (k & 1) * p[5] + (k >> 1) * p[8];
            double w = x * fx + y * fy + z * fz;
            if (w < 0.08) {
                return; // it reaches behind the lens
            }
            double u = (x * rx + y * ry + z * rz) / rr / w, v = (x * ux + y * uy + z * uz) / uu / w;
            least = Math.min(least, u);
            most = Math.max(most, u);
            high = Math.max(high, v);
            low = Math.min(low, v);
        }
        int c0 = Math.max(0, (int) Math.floor((least + 1) / 2 * Standard.COLUMNS - 0.5)), c1 = Math.min(Standard.COLUMNS - 1, (int) Math.ceil((most + 1) / 2 * Standard.COLUMNS));
        double half = second ? 0.75 : 0.25;
        int r0 = Math.max(0, (int) Math.floor((1 - high) / 2 * Standard.ROWS - half)), r1 = Math.min(Standard.ROWS - 1, (int) Math.ceil((1 - low) / 2 * Standard.ROWS));
        if (c0 > c1 || r0 > r1) {
            return;
        }
        double reach = nx * p[0] + ny * p[1] + nz * p[2];
        // the sides' duals: a point's place along each side
        double a = p[3] * p[3] + p[4] * p[4] + p[5] * p[5], b = p[3] * p[6] + p[4] * p[7] + p[5] * p[8], c = p[6] * p[6] + p[7] * p[7] + p[8] * p[8];
        double det = a * c - b * b;
        for (int row = r0; row <= r1; row++) {
            double v = 1 - 2 * (row + half) / Standard.ROWS;
            for (int column = c0; column <= c1; column++) {
                double u = 2 * (column + 0.5) / Standard.COLUMNS - 1;
                double dx = fx + rx * u + ux * v, dy = fy + uy * v, dz = fz + rz * u + uz * v;
                double facing = nx * dx + ny * dy + nz * dz;
                double t = reach / facing;
                int i = row * Standard.COLUMNS + column;
                if (!(t > 0.05) || t >= depth[i]) {
                    continue;
                }
                double x = dx * t - p[0], y = dy * t - p[1], z = dz * t - p[2];
                double e = x * p[3] + y * p[4] + z * p[5], f = x * p[6] + y * p[7] + z * p[8];
                double along = (e * c - f * b) / det, over = (f * a - e * b) / det;
                if (along < 0 || along >= 1 || over < 0 || over >= 1) {
                    continue;
                }
                int texel = (int) (over * down) * across + (int) (along * across);
                if (own != null) {
                    light[i] = own[texel];
                } else {
                    int value = texels[start + texel] & 255;
                    if (value == 0) {
                        continue;
                    }
                    light[i] = lin(value / 255f * shade);
                }
                depth[i] = (float) t;
            }
        }
    }

    /** How creatures move their legs: a game works it out for those it draws, a server for none. */
    static final class Strides {
        private static final class Walk {
            double x, z;
            float phase, speed;
            long at;
        }

        private final java.util.Map<Integer, Walk> walks = new java.util.HashMap<>();

        /** How far the legs of {@code e} are apart: -1 to 1 of what a look has for a stride. */
        float of(Entity e, long now) {
            Walk w = walks.get(e.getId());
            if (w == null) {
                if (walks.size() > 200) {
                    walks.values().removeIf(o -> now - o.at > 100);
                }
                w = new Walk();
                w.x = e.getX();
                w.z = e.getZ();
                walks.put(e.getId(), w);
            }
            float went = (float) Math.min(1, Math.hypot(e.getX() - w.x, e.getZ() - w.z) * 4 / Math.max(1, now - w.at));
            w.speed += (went - w.speed) * 0.4f;
            w.phase += w.speed * Math.max(1, Math.min(4, now - w.at));
            w.x = e.getX();
            w.z = e.getZ();
            w.at = now;
            return Mth.cos(w.phase * 0.6662f) * w.speed * 2; // looks are drawn at half speed
        }
    }
}
