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
package io.github.bernasdzn.voltaic.content.nuclear;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.solver.reactor.Fuel;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * What comes out of reactors, spent fuel and what a meltdown leaves. It thins with the square of the distance, and what stands in
 * its way takes a share of it for each metre: heavy things the most. Everything alive gathers what it is given; its body gets
 * over it in a day or two of the game, if it wasn't too much.
 *
 * <p>Doses are in sievert, and rates in sievert an hour of real time. The body counts them 72 times over, as it lives by the days
 * of the game.
 */
@EventBusSubscriber(modid = Voltaic.MOD_ID)
public final class Radiation {
    /** Blocks that stop it as concrete does, and as heavy metal does. */
    public static final TagKey<Block> SHIELDS = tag("shields_radiation"), SHIELDS_WELL = tag("shields_radiation_well");
    public static final ResourceKey<DamageType> SICKNESS = ResourceKey.create(Registries.DAMAGE_TYPE, Voltaic.asResource("radiation"));
    private static final TagKey<Block> URANIUM_ORES = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "ores/uranium"));
    private static final int ORE_REACH = 8;
    private static final int EVERY = 10;
    /** What a body forgets, of its dose, in a second. */
    private static final double HEALS = Math.log(2) / 900;
    private static final double HASTE = 72;
    /** Where a player's dose is kept. */
    private static final String DOSE = "VoltaicDose", CARRIED = "VoltaicCarried";
    /** From where on a place is worth a second look, and from where on it is no place to stay, Sv/h; the dose that makes ill, Sv. */
    public static final double NOTICE = 1e-4, DANGER = 0.05, SICK = 0.5;
    /** Weaker sources aren't looked at, Sv/h. */
    private static final double FAINT = 2e-6;

    /** @param rate at a metre from it, with nothing in between, Sv/h */
    private record Source(Vec3 at, double rate, long until) {}

    private static final Map<Level, Long2ObjectOpenHashMap<Source>> SOURCES = new WeakHashMap<>();
    private static final Map<LivingEntity, Double> MOBS = new WeakHashMap<>();

    private Radiation() {}

    private static TagKey<Block> tag(String name) {
        return TagKey.create(Registries.BLOCK, Voltaic.asResource(name));
    }

    /** Something at {@code key} gives off {@code rate} for the next two seconds. */
    public static void from(ServerLevel level, BlockPos key, Vec3 at, double rate) {
        var all = SOURCES.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>());
        if (rate < FAINT) {
            all.remove(key.asLong());
        } else {
            all.put(key.asLong(), new Source(at, rate, level.getGameTime() + 40));
        }
    }

    public static void stop(Level level, BlockPos key) {
        var all = SOURCES.get(level);
        if (all != null) {
            all.remove(key.asLong());
        }
    }

    /** Of an assembly out of its reactor, at a metre, Sv/h. */
    public static double ofFuel(Fuel fuel) {
        return 40 * fuel.glow() / 1e6 + fuel.burnup() * 1e-5;
    }

    /** The rate at a point, Sv/h. */
    public static double at(ServerLevel level, Vec3 point) {
        var all = SOURCES.get(level);
        double sum = 0;
        if (all != null) {
            for (Source s : all.values()) {
                double far = Math.max(0.5, s.at.distanceTo(point));
                double open = s.rate / (far * far);
                if (open > FAINT) {
                    sum += open * through(level, s.at, point, open);
                }
            }
        }
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(point, point).inflate(12), e -> e.getItem().is(VoltaicItems.FUEL_ASSEMBLY.get()))) {
            double open = e.getItem().getCount() * ofFuel(Fuelled.of(e.getItem(), level)) / Math.max(0.25, e.position().distanceToSqr(point));
            if (open > FAINT) {
                sum += open * through(level, e.position().add(0, 0.2, 0), point, open);
            }
        }
        return sum;
    }

    /** What gets from one point to another. */
    private static double through(ServerLevel level, Vec3 from, Vec3 to, double open) {
        double length = from.distanceTo(to), step = 0.25;
        int n = (int) Math.ceil(length / step);
        double left = 0;
        BlockPos last = null;
        double pace = 0;
        for (int i = 0; i < n; i++) {
            Vec3 p = from.lerp(to, (i + 0.5) / n);
            BlockPos at = BlockPos.containing(p);
            if (!at.equals(last)) {
                last = at;
                pace = stops(level, at);
            }
            left += pace * length / n;
            if (open * Math.exp(-left) < FAINT) {
                return 0;
            }
        }
        return Math.exp(-left);
    }

    /** By which power of e a metre of a block thins it. */
    private static double stops(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return 0;
        }
        BlockState s = level.getBlockState(pos);
        if (s.isAir()) {
            return 0;
        }
        if (s.is(SHIELDS_WELL)) {
            return 14;
        }
        if (s.is(SHIELDS)) {
            return 7;
        }
        if (s.getFluidState().is(FluidTags.WATER)) {
            return 3.7;
        }
        if (s.getBlock() instanceof io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock || !s.isCollisionShapeFullBlock(level, pos)) {
            return 0.15;
        }
        if (s.is(BlockTags.LOGS) || s.is(BlockTags.PLANKS) || s.is(BlockTags.LEAVES) || s.is(BlockTags.WOOL)) {
            return 1.5;
        }
        return s.is(BlockTags.MINEABLE_WITH_PICKAXE) ? 5 : 3;
    }

    // ---- what it does ----------------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % EVERY != 0) {
            return;
        }
        var all = SOURCES.get(level);
        if (all != null) {
            all.values().removeIf(s -> s.until < level.getGameTime());
        }
        double seconds = EVERY / 20.0;
        for (ServerPlayer p : level.players()) {
            double carried = carried(p), rate = carried + at(level, p.getBoundingBox().getCenter());
            p.getPersistentData().putDouble(CARRIED, rate);
            double had = p.getPersistentData().getDouble(DOSE);
            if (p.isCreative() || p.isSpectator() || !p.isAlive()) {
                rate = 0;
            }
            double dose = (had + rate * HASTE / 3600 * seconds) * Math.exp(-HEALS * seconds);
            if (dose > 1e-6 || had > 0) {
                p.getPersistentData().putDouble(DOSE, dose < 1e-6 ? 0 : dose);
            }
            suffer(level, p, dose);
        }
        if (all == null || all.isEmpty() || level.getGameTime() % (4 * EVERY) != 0) {
            return;
        }
        for (Source s : all.values().toArray(new Source[0])) {
            double reach = Math.min(24, Math.sqrt(s.rate / 0.5));
            if (reach < 1.5) {
                continue;
            }
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(s.at, s.at).inflate(reach), e -> !(e instanceof Player) && e.isAlive())) {
                double dose = MOBS.getOrDefault(e, 0.0) + at(level, e.getBoundingBox().getCenter()) * HASTE / 3600 * 4 * seconds;
                MOBS.put(e, dose);
                suffer(level, e, dose);
            }
        }
    }

    /** What a player has on them. */
    private static double carried(Player p) {
        double sum = 0;
        var bag = p.getInventory();
        for (int i = 0; i < bag.getContainerSize(); i++) {
            ItemStack stack = bag.getItem(i);
            if (stack.is(VoltaicItems.FUEL_ASSEMBLY.get())) {
                sum += stack.getCount() * ofFuel(Fuelled.of(stack, p.level())) / 0.36;
            }
        }
        return sum;
    }

    private static void suffer(ServerLevel level, LivingEntity e, double dose) {
        if (dose < SICK) {
            return;
        }
        long t = level.getGameTime();
        if (dose > 0.7 && t % 200 == 0 && level.random.nextInt(3) == 0) {
            e.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160, 0, false, false));
        }
        if (t % 40 == 0) {
            e.addEffect(new MobEffectInstance(MobEffects.HUNGER, 100, 0, false, false));
            if (dose > 1) {
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, dose > 3 ? 1 : 0, false, false));
            }
            if (dose > 2) {
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, dose > 5 ? 1 : 0, false, false));
            }
        }
        int pause = dose > 10 ? 10 : dose > 6 ? 40 : dose > 4 ? 120 : 0;
        if (pause > 0 && t % pause == 0) {
            e.hurt(new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(SICKNESS)), dose > 10 ? 3 : 1);
        }
    }

    /** The gas that uranium gives off comes up through every crack of the rock round an ore, and tells of it a few blocks away; Sv/h. */
    static double radon(Level level, BlockPos at) {
        double sum = 0;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-ORE_REACH, -ORE_REACH, -ORE_REACH), at.offset(ORE_REACH, ORE_REACH, ORE_REACH))) {
            if (level.getBlockState(p).is(URANIUM_ORES)) {
                sum += 3e-4 / Math.max(1, p.distSqr(at));
            }
        }
        return sum;
    }

    /** What a player has gathered so far, Sv. */
    public static double dose(Player p) {
        return p.getPersistentData().getDouble(DOSE);
    }

    /** The rate where a player is, with what they carry, as of the last look, Sv/h. */
    public static double rate(Player p) {
        return p.getPersistentData().getDouble(CARRIED);
    }

    /** Dying ends it, but going through a portal doesn't. */
    @SubscribeEvent
    public static void cloned(PlayerEvent.Clone event) {
        CompoundTag was = event.getOriginal().getPersistentData();
        if (!event.isWasDeath() && was.contains(DOSE)) {
            event.getEntity().getPersistentData().putDouble(DOSE, was.getDouble(DOSE));
        }
    }

    /** A rate in words: "3.2 mSv/h". */
    public static String text(double rate) {
        double v = rate;
        String unit = " Sv/h";
        if (v < 1) {
            v *= 1000;
            unit = " mSv/h";
        }
        if (v < 1) {
            v *= 1000;
            unit = " \u00b5Sv/h";
        }
        return (v >= 100 ? String.format(Locale.ROOT, "%.0f", v) : v >= 10 ? String.format(Locale.ROOT, "%.1f", v) : String.format(Locale.ROOT, "%.2f", v)) + unit;
    }
}
