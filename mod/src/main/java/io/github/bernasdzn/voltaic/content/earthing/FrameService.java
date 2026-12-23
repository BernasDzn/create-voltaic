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
package io.github.bernasdzn.voltaic.content.earthing;

import io.github.bernasdzn.voltaic.content.multiblock.MultiblockController;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Earthing;
import io.github.bernasdzn.voltaic.solver.grid.Frame;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Ties machine frames to the world each tick: what they stand in (rain, flood water), what
 * they stand on (the soil under their feet, through which an unbonded frame is partly
 * earthed), and who is touching them. A body against a frame is a real path to earth in the
 * circuit (its impedance from IEC 60479, the voltage it is under, and its feet on the ground
 * it stands on: soil, water, or a dry wooden floor), so the current through it is solved,
 * not guessed: it depends on how the supply and the frame are earthed, and an earth-leakage
 * breaker upstream sees it and trips. What that current does to the body follows the
 * standard's effect zones: felt from half a milliamp, gripping past ten (on AC), and past
 * that harm that grows fast with the current.
 */
public final class FrameService {
    private FrameService() {}

    /** Forgets everyone, when the server stops: contacts hold their entities, and those their world. */
    public static void clear() {
        CONTACTS.clear();
        HURT.clear();
    }

    public static final ResourceKey<DamageType> SHOCK =
        ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath("voltaic", "electric_shock"));

    /** Radius of a foot as a disc on the ground, m. */
    static final double FOOT_RADIUS = 0.08;
    /** A machine's feet per block of footprint: four discs this wide, m. */
    static final double MACHINE_FOOT_RADIUS = 0.05;
    /** Fresh water, Ω·m. */
    static final double WATER_RESISTIVITY = 50;
    /** Frame voltage under which nothing is worth looking for, V. */
    static final double SAFE_VOLTS = 10;

    /** IEC 60479-1 body impedance, hand to hand, dry, 50th percentile: {volts, ohms}. */
    static final double[][] BODY = {
        {25, 3250}, {50, 2500}, {75, 2000}, {100, 1725}, {125, 1550}, {150, 1400}, {175, 1325},
        {200, 1275}, {225, 1225}, {400, 950}, {500, 850}, {700, 775}, {1000, 775}};

    /** Who touched which frame last tick, and through how many ohms. */
    private static final Map<ServerLevel, Map<Long, List<Contact>>> CONTACTS = new WeakHashMap<>();
    private static final Map<LivingEntity, double[]> HURT = new WeakHashMap<>();

    record Contact(LivingEntity entity, double ohms) {}

    /** Body impedance under {@code volts}, ohms; wet skin about 0.6 of dry. */
    public static double bodyOhms(double volts, boolean wet) {
        double r;
        if (volts <= BODY[0][0]) {
            r = BODY[0][1];
        } else if (volts >= BODY[BODY.length - 1][0]) {
            r = BODY[BODY.length - 1][1];
        } else {
            int i = 1;
            while (BODY[i][0] < volts) {
                i++;
            }
            double t = (volts - BODY[i - 1][0]) / (BODY[i][0] - BODY[i - 1][0]);
            r = BODY[i - 1][1] + t * (BODY[i][1] - BODY[i - 1][1]);
        }
        return wet ? 0.6 * r : r;
    }

    /** Called at the start of each server tick, while the grid is idle. */
    public static void service(ServerLevel level, LevelGrid lg) {
        long now = level.getGameTime();
        Map<Long, List<Contact>> contacts = CONTACTS.computeIfAbsent(level, k -> new HashMap<>());
        contacts.keySet().removeIf(id -> lg.grid().device(id) == null);
        for (Device d : new ArrayList<>(lg.grid().devices())) {
            Frame f = d.frame();
            if (f == null) {
                continue;
            }
            BlockPos pos = BlockPos.of(d.id());
            if (!level.shouldTickBlocksAt(ChunkPos.asLong(pos))) {
                continue; // a ticking chunk has its neighbours loaded, which the wet look needs
            }
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof ElectricalBlock)) {
                continue;
            }
            List<BlockPos> blocks = blocks(level, pos, state);
            if ((now + pos.hashCode()) % 20 == 0) {
                surroundings(level, f, blocks);
            }
            if (f.takeJustFailed()) {
                flashover(level, pos);
            }
            touch(level, contacts, d.id(), f, blocks);
        }
    }

    /** The machine's blocks: the controller and, for a multiblock, its frames. */
    static List<BlockPos> blocks(ServerLevel level, BlockPos pos, BlockState state) {
        List<BlockPos> out = new ArrayList<>();
        out.add(pos);
        if (state.getBlock() instanceof MultiblockController mc) {
            Direction facing = mc.facing(state);
            for (int[] o : mc.frameOffsets()) {
                out.add(MultiblockController.offset(pos, facing, o[0], o[1], o[2]));
            }
        }
        return out;
    }

    private static void surroundings(ServerLevel level, Frame f, List<BlockPos> blocks) {
        boolean flooded = false, rained = false;
        int bottom = Integer.MAX_VALUE;
        for (BlockPos p : blocks) {
            bottom = Math.min(bottom, p.getY());
            if (level.getFluidState(p).is(FluidTags.WATER)) {
                flooded = true;
            }
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                if (level.getFluidState(p.relative(dir)).is(FluidTags.WATER) && !blocks.contains(p.relative(dir))) {
                    flooded = true;
                }
            }
            if (level.isRainingAt(p.above())) {
                rained = true;
            }
        }
        f.setExposure(flooded ? Frame.Exposure.FLOODED : rained ? Frame.Exposure.RAIN : Frame.Exposure.DRY);
        // its feet: each block of its footprint stands on four small pads
        double g = 0;
        for (BlockPos p : blocks) {
            if (p.getY() != bottom) {
                continue;
            }
            double rho = Soil.resistivity(level, p.below());
            if (rained) {
                Soil.Kind k = Soil.kind(level.getBlockState(p.below()));
                rho = Math.min(rho, k.wet);
            }
            g += 4 / (rho / (4 * MACHINE_FOOT_RADIUS));
            if (flooded) {
                // standing in water, the whole frame is an electrode
                g += 1 / (WATER_RESISTIVITY / (4 * 0.5));
            }
        }
        f.setFooting(g > 0 ? 1 / g : Double.POSITIVE_INFINITY);
    }

    private static void flashover(ServerLevel level, BlockPos pos) {
        double x = pos.getX() + 0.5, y = pos.getY() + 0.5, z = pos.getZ() + 0.5;
        level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.6f, 1.6f);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 40, 0.4, 0.4, 0.4, 0.6);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 0.3, z, 12, 0.3, 0.2, 0.3, 0.02);
    }

    private static void touch(ServerLevel level, Map<Long, List<Contact>> contacts, long id, Frame f,
                              List<BlockPos> blocks) {
        // first, what the bodies on it last tick took (the solve included them)
        List<Contact> was = contacts.remove(id);
        double volts = f.frameVoltage();
        if (was != null) {
            for (Contact c : was) {
                shock(level, c.entity, volts / c.ohms, f.isAlternating());
            }
        }
        // then who touches it now: only worth looking if it can drive a current that matters
        boolean live = volts > SAFE_VOLTS && volts / Math.max(1, f.insulationOhms()) > 1e-4;
        if (!live && was == null) {
            f.setTouch(0);
            return;
        }
        AABB box = null;
        for (BlockPos p : blocks) {
            VoxelShape shape = level.getBlockState(p).getShape(level, p);
            AABB b = shape.isEmpty() ? new AABB(p) : shape.bounds().move(p);
            box = box == null ? b : box.minmax(b);
        }
        List<Contact> now = new ArrayList<>();
        double g = 0;
        if (live || was != null) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box.inflate(0.05))) {
                if (!e.isAlive() || e.isSpectator() || e instanceof Player p && p.isCreative()) {
                    continue;
                }
                boolean wet = e.isInWaterOrRain();
                double feetRho = e.isInWater() ? WATER_RESISTIVITY : Soil.resistivity(level, e.getOnPos());
                if (wet && !e.isInWater()) {
                    feetRho = Math.min(feetRho, Soil.kind(level.getBlockState(e.getOnPos())).wet);
                }
                double ohms = bodyOhms(Math.max(volts, 1), wet) + Earthing.feetResistance(feetRho, FOOT_RADIUS);
                now.add(new Contact(e, ohms));
                g += 1 / ohms;
            }
        }
        f.setTouch(g);
        if (!now.isEmpty()) {
            contacts.put(id, now);
        }
    }

    /** What {@code amps} (RMS) through a body does, per IEC 60479 effect zones. */
    private static void shock(ServerLevel level, LivingEntity e, double amps, boolean ac) {
        if (!e.isAlive()) {
            return;
        }
        // DC is felt and does harm at about two and a half times the AC current
        double eq = ac ? amps : amps / 2.5;
        if (eq < 0.0005) {
            return;
        }
        if (e instanceof Player p) {
            String key = eq < 0.01 ? "voltaic.shock.tingle" : ac ? "voltaic.shock.grip" : "voltaic.shock.jolt";
            p.displayClientMessage(Component.translatable(key, String.format(java.util.Locale.ROOT, "%.0f", amps * 1000))
                .withStyle(eq < 0.01 ? ChatFormatting.YELLOW : ChatFormatting.RED), true);
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ(),
            eq < 0.01 ? 1 : 4, 0.2, 0.3, 0.2, 0.2);
        if (eq < 0.01) {
            return;
        }
        if (ac) {
            // past the let-go current the muscles clamp on
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 4, false, false));
        }
        // harm grows fast with the current: a tenth of an amp for a second is deadly
        double perSecond = 20 * Math.pow(eq / 0.1, 1.5);
        double[] acc = HURT.computeIfAbsent(e, k -> new double[1]);
        acc[0] += perSecond * 0.05;
        if (acc[0] >= 1 || eq > 0.1) {
            DamageSource src = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(SHOCK));
            float amount = (float) acc[0];
            e.invulnerableTime = 0;
            if (e.hurt(src, amount)) {
                acc[0] = 0;
                level.playSound(null, e.blockPosition(), SoundEvents.BEE_STING, SoundSource.PLAYERS, 0.5f, 0.6f);
            }
        }
    }
}
