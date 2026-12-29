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
package io.github.bernasdzn.voltaic.content.surge;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicConfig;
import io.github.bernasdzn.voltaic.content.earthing.FrameService;
import io.github.bernasdzn.voltaic.content.earthing.Soil;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.grid.WireGeometry;
import io.github.bernasdzn.voltaic.mixin.LightningBoltAccessor;
import io.github.bernasdzn.voltaic.solver.grid.Connection;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.grid.Terminal;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthElectrodeDevice;
import io.github.bernasdzn.voltaic.solver.surge.Stroke;
import io.github.bernasdzn.voltaic.solver.surge.Surge;
import io.github.bernasdzn.voltaic.solver.surge.SurgeDamage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Lightning and the wires it finds. Every bolt that comes down in the world is a real stroke
 * (see {@link Stroke}): it goes into the wire, the rod or the ground it hits, and lifts every
 * wire in the open for two hundred blocks around. What that does is solved apart from the live
 * networks (see {@link Surge}) and put on them a tick or two later.
 */
@EventBusSubscriber(modid = Voltaic.MOD_ID)
public final class Lightning {
    private Lightning() {}

    /** How far off a stroke is still felt in a wire, blocks. */
    static final double FELT = 200;
    /** Less than this induced in a wire isn't worth solving, V. */
    private static final double FAINT = 500;
    /** How far to the side something tall draws a stroke at most, blocks. */
    private static final double DRAWS = 12;
    /** How far a spark is looked for from what was struck, blocks. */
    private static final double SPARKS = 5;
    private static final int MOST_SPARKS = 24;
    /** Ticks after which the game waits for a surge that still isn't solved. */
    private static final int PATIENCE = 40;

    private static final Map<ServerLevel, List<Flash>> FLASHES = new WeakHashMap<>();

    /** A bolt that came down and hasn't done its damage yet. */
    private static final class Flash {
        final Vec3 at;
        final Stroke stroke;
        List<CompletableFuture<Surge.Outcome>> going;
        int age;

        Flash(Vec3 at, Stroke stroke) {
            this.at = at;
            this.stroke = stroke;
        }
    }

    /** What a bolt comes down on: a wire or its end, and where. */
    private record Caught(CableLink cable, double along, Vec3 at) {}

    // ---- bolts -------------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onBolt(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof LightningBolt bolt)
            || event.loadedFromDisk() || ((LightningBoltAccessor) bolt).voltaic$visualOnly()
            || !VoltaicConfig.LIGHTNING_SURGES.get()) {
            return;
        }
        Vec3 at = bolt.position();
        Caught caught = rodUnder(level, at) != null ? null : catchBolt(level, LevelGrid.get(level), at);
        if (caught != null) {
            at = caught.at;
            bolt.setPos(at);
        }
        strike(level, at, Stroke.natural(level.random::nextDouble));
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        FLASHES.clear();
    }

    /** Has {@code stroke} come down at {@code at}, on whatever is there. */
    public static void strike(ServerLevel level, Vec3 at, Stroke stroke) {
        FLASHES.computeIfAbsent(level, k -> new ArrayList<>()).add(new Flash(at, stroke));
    }

    /** Whether a bolt's damage is still being worked out. */
    public static boolean pending(ServerLevel level) {
        return !FLASHES.getOrDefault(level, List.of()).isEmpty();
    }

    /** The lightning rod a bolt at {@code at} stands on, or null. */
    @Nullable
    private static BlockPos rodUnder(ServerLevel level, Vec3 at) {
        BlockPos pos = BlockPos.containing(at.x, at.y - 1e-6, at.z);
        return level.getBlockState(pos).getBlock() instanceof LightningRodBlock ? pos : null;
    }

    /**
     * What stands up into the way of a bolt to {@code at}. Things in the open draw a stroke from as
     * far to the side as they are taller than where it was going, the same cone of 45 degrees that a
     * lightning rod protects; the one that sticks out of it furthest gets it.
     */
    @Nullable
    private static Caught catchBolt(ServerLevel level, LevelGrid grid, Vec3 at) {
        Caught best = null;
        double most = 0.5;
        for (CableLink c : grid.cables()) {
            if (c.busbar() || !near(c, at, DRAWS + c.length()) || !loaded(level, c)) {
                continue;
            }
            Vec3 a = end(level, c.posA(), c.termA()), b = end(level, c.posB(), c.termB());
            double span = a.distanceTo(b), sag = WireGeometry.sag(span, WireGeometry.taut(c.gauge()));
            int n = WireGeometry.segments(span);
            for (int k = 0; k <= n; k++) {
                double along = (double) k / n;
                Vec3 p = WireGeometry.pointAt(a, b, along, sag);
                double side = Math.hypot(p.x - at.x, p.z - at.z), out = p.y - at.y - side;
                if (side <= DRAWS && out > most && open(level, p)) {
                    most = out;
                    best = new Caught(c, along, p);
                }
            }
        }
        return best;
    }

    /** Where a wire ends; on a lightning rod, that rod's tip. */
    private static Vec3 end(ServerLevel level, BlockPos pos, int term) {
        return level.getBlockState(pos).getBlock() instanceof LightningRodBlock ? new Vec3(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5)
            : WireGeometry.anchor(level, pos, term);
    }

    private static boolean near(CableLink c, Vec3 at, double within) {
        return Math.abs(BlockPos.getX(c.a()) - at.x) < within && Math.abs(BlockPos.getZ(c.a()) - at.z) < within;
    }

    private static boolean loaded(ServerLevel level, CableLink c) {
        return level.isLoaded(c.posA()) && level.isLoaded(c.posB());
    }

    /** Whether nothing is between {@code p} and the sky. */
    private static boolean open(ServerLevel level, Vec3 p) {
        BlockPos b = BlockPos.containing(p);
        return level.isLoaded(b) && level.getHeight(Heightmap.Types.MOTION_BLOCKING, b.getX(), b.getZ()) <= b.getY() + 1;
    }

    // ---- solving -----------------------------------------------------------------------------

    /** Every tick, while networks and boards stand still: sees to the bolts that came down. */
    public static void service(ServerLevel level, LevelGrid grid, Executor solver) {
        List<Flash> flashes = FLASHES.get(level);
        if (flashes == null || flashes.isEmpty()) {
            return;
        }
        List<Flash> now = new ArrayList<>(flashes);
        for (Flash f : now) {
            if (f.going == null) {
                f.going = new ArrayList<>();
                grid.crackle(f.stroke.peak(), f.stroke.strokes());
                for (Surge s : surges(level, grid, f)) {
                    f.going.add(CompletableFuture.supplyAsync(s::run, solver));
                }
            }
            for (Iterator<CompletableFuture<Surge.Outcome>> it = f.going.iterator(); it.hasNext();) {
                CompletableFuture<Surge.Outcome> c = it.next();
                if (!c.isDone() && f.age < PATIENCE) {
                    continue;
                }
                it.remove();
                try {
                    SurgeDamage.Report report = SurgeDamage.apply(grid.grid(), c.join());
                    grid.setDirty();
                    show(level, f, report);
                } catch (CompletionException e) {
                    Voltaic.LOGGER.error("A surge from the lightning at {} could not be solved", BlockPos.containing(f.at).toShortString(), e);
                }
            }
            f.age++;
            if (f.going.isEmpty()) {
                flashes.remove(f);
            }
        }
    }

    /** The circuits to solve: what the stroke hits with what is near enough for a spark, and each network that only feels it. */
    private static List<Surge> surges(ServerLevel level, LevelGrid grid, Flash f) {
        Map<Connection, CableLink> cables = new IdentityHashMap<>();
        for (CableLink c : grid.cables()) {
            cables.put(c.wire(), c);
        }
        List<Network> networks = new ArrayList<>(grid.grid().networks()); // (up to date from here on)
        Footings footings = new Footings(level);
        Surge hit = new Surge(f.stroke);
        Terminal struck = strikeWhatIsThere(level, grid, f, hit, footings);
        // sparks to what is near
        List<Terminal> from = new ArrayList<>();
        if (struck != null) {
            from.add(struck);
            Device d = grid.grid().device(struck.device());
            for (Connection c : d.network().connections()) {
                // down the wires on it too: a rod's wire is as live as the rod
                if (c.a().equals(struck) || c.b().equals(struck)) {
                    from.add(c.a().equals(struck) ? c.b() : c.a());
                }
            }
        }
        sparks(level, grid, f, hit, from, footings);
        List<Surge> out = new ArrayList<>();
        if (!hit.networks().isEmpty()) {
            out.add(hit);
        }
        for (Network n : networks) {
            Surge s = hit.has(n) ? hit : new Surge(f.stroke);
            boolean felt = false;
            for (Connection c : n.connections()) {
                CableLink link = cables.get(c);
                felt |= link != null && !link.busbar() && lift(level, s, link, f);
            }
            if (felt && s != hit) {
                s.add(n, footings::of);
                out.add(s);
            }
        }
        return out;
    }

    /** Lets the stroke's field lift the open part of a wire; false if it doesn't feel it. */
    private static boolean lift(ServerLevel level, Surge s, CableLink c, Flash f) {
        if (!near(c, f.at, FELT) || !loaded(level, c)) {
            return false;
        }
        Vec3 a = WireGeometry.anchor(level, c.posA(), c.termA()), b = WireGeometry.anchor(level, c.posB(), c.termB());
        double span = a.distanceTo(b), sag = WireGeometry.sag(span, WireGeometry.taut(c.gauge()));
        int n = Math.max(1, Math.min(6, (int) (span / 3)));
        int open = 0;
        double height = 0;
        for (int k = 0; k < n; k++) {
            Vec3 p = WireGeometry.pointAt(a, b, (k + 0.5) / n, sag);
            if (open(level, p)) {
                open++;
                height += Math.max(0.5, p.y - level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(p.x), (int) Math.floor(p.z)));
            }
        }
        if (open == 0) {
            return false;
        }
        height /= open;
        Vec3 mid = a.lerp(b, 0.5);
        double distance = Math.max(2, Math.hypot(mid.x - f.at.x, mid.z - f.at.z));
        if (f.stroke.inducedVolts(height, distance) < FAINT) {
            return false;
        }
        s.induce(c.wire(), height, span * open / n, distance);
        return true;
    }

    /** Puts the stroke where it hits. Returns the terminal, or null if it goes to earth past everything electrical. */
    @Nullable
    private static Terminal strikeWhatIsThere(ServerLevel level, LevelGrid grid, Flash f, Surge hit, Footings footings) {
        BlockPos pos = rodUnder(level, f.at);
        if (pos != null) {
            // rods and copper that touch are one piece of metal: a wire on any of them will do
            double wood = 0;
            BlockPos p = pos;
            for (; p.getY() > level.getMinBuildHeight(); p = p.below()) {
                Device d = grid.grid().device(p.asLong());
                if (d != null && !grid.cablesAt(p).isEmpty()) {
                    return strike(hit, d, 0, footings);
                }
                BlockState state = level.getBlockState(p);
                if (!isMetal(state)) {
                    break;
                }
            }
            for (; p.getY() > level.getMinBuildHeight() && Soil.kind(level.getBlockState(p)) == Soil.Kind.NOT_GROUND; p = p.below()) {
                wood++;
            }
            double rho = Soil.resistivity(level, p);
            hit.strikeEarth(ohms(rho), rho, wood);
            return null;
        }
        Caught c = catchAt(level, grid, f.at);
        if (c != null) {
            Device a = grid.grid().device(c.cable.wire().a().device());
            hit.add(a.network(), footings::of);
            hit.strike(c.cable.wire(), c.along);
            return c.along < 0.5 ? c.cable.wire().a() : c.cable.wire().b();
        }
        BlockPos under = BlockPos.containing(f.at.x, f.at.y - 1e-6, f.at.z);
        Device d = grid.grid().device(under.asLong());
        if (d != null && d.network() != null && !d.network().connections().isEmpty()) {
            return strike(hit, d, d.frame() != null ? d.frameTerminal() : 0, footings);
        }
        double rho = footings.resistivity(under);
        hit.strikeEarth(ohms(rho), rho, 0);
        return null;
    }

    private static Terminal strike(Surge hit, Device d, int terminal, Footings footings) {
        hit.add(d.network(), footings::of);
        hit.strike(d.terminal(terminal));
        return d.terminal(terminal);
    }

    /** The wire that goes through {@code at}. */
    @Nullable
    private static Caught catchAt(ServerLevel level, LevelGrid grid, Vec3 at) {
        Caught best = null;
        double least = 0.3;
        for (CableLink c : grid.cables()) {
            if (c.busbar() || !near(c, at, c.length() + 1) || !loaded(level, c)) {
                continue;
            }
            Vec3 a = end(level, c.posA(), c.termA()), b = end(level, c.posB(), c.termB());
            double span = a.distanceTo(b), sag = WireGeometry.sag(span, WireGeometry.taut(c.gauge()));
            int n = WireGeometry.segments(span);
            for (int k = 0; k <= n; k++) {
                Vec3 p = WireGeometry.pointAt(a, b, (double) k / n, sag);
                double off = p.distanceTo(at);
                if (off < least) {
                    least = off;
                    best = new Caught(c, (double) k / n, p);
                }
            }
        }
        return best;
    }

    /** What carries a stroke from a rod further down. */
    private static boolean isMetal(BlockState s) {
        return s.getBlock() instanceof LightningRodBlock || s.getBlock() instanceof WeatheringCopper || s.getBlock() instanceof ChainBlock
            || s.is(Blocks.WAXED_COPPER_BLOCK) || s.is(Blocks.WAXED_CUT_COPPER) || s.is(Blocks.IRON_BLOCK) || s.is(Blocks.IRON_BARS)
            || s.is(Blocks.GOLD_BLOCK) || s.is(BlockTags.ANVIL);
    }

    /** Earth resistance of what a stroke makes for itself in soil of {@code rho}: a hemisphere of half a metre. */
    private static double ohms(double rho) {
        return Math.min(5e3, rho / (2 * Math.PI * 0.5));
    }

    /** Air between what was struck (terminals {@code from}, or the ground at the bolt's foot) and everything near it. */
    private static void sparks(ServerLevel level, LevelGrid grid, Flash f, Surge hit, List<Terminal> from, Footings footings) {
        record Gap(@Nullable Terminal from, Terminal to, Device device, double metres) {}
        List<Gap> gaps = new ArrayList<>();
        Map<Terminal, Vec3> at = new HashMap<>();
        for (Terminal t : from) {
            at.put(t, where(level, grid, t));
        }
        for (Device d : grid.grid().devices()) {
            Vec3 c = Vec3.atCenterOf(BlockPos.of(d.id()));
            if (d.network() == null || d instanceof EarthElectrodeDevice || d.network().connections().isEmpty() || !level.isLoaded(BlockPos.of(d.id()))) {
                continue;
            }
            Gap best = null;
            Terminal to = d.terminal(d.frame() != null ? d.frameTerminal() : 0);
            if (from.isEmpty() && c.distanceTo(f.at) < SPARKS) {
                best = new Gap(null, to, d, Math.max(0.2, c.distanceTo(f.at) - 0.5));
            }
            for (Terminal t : from) {
                double metres = Math.max(0.2, c.distanceTo(at.get(t)) - 0.5);
                if (t.device() != d.id() && metres < SPARKS && (best == null || metres < best.metres)) {
                    best = new Gap(t, to, d, metres);
                }
            }
            if (best != null) {
                gaps.add(best);
            }
        }
        gaps.sort(Comparator.comparingDouble(Gap::metres));
        Set<Terminal> done = new HashSet<>();
        for (Gap g : gaps.subList(0, Math.min(MOST_SPARKS, gaps.size()))) {
            if (!done.add(g.to)) {
                continue;
            }
            if (!hit.has(g.device.network())) {
                hit.add(g.device.network(), footings::of);
            }
            if (g.from == null) {
                hit.airFromStroke(g.to, g.metres);
            } else {
                hit.air(g.from, g.to, g.metres);
            }
        }
    }

    // ---- what things stand on ------------------------------------------------------------------

    /** Earth resistance of the ground under each device, found once. */
    private static final class Footings {
        private final ServerLevel level;
        private final Map<Long, Double> found = new HashMap<>();

        Footings(ServerLevel level) {
            this.level = level;
        }

        double of(Device d) {
            return found.computeIfAbsent(d.id(), id -> ohms(resistivity(BlockPos.of(id).below())));
        }

        /** Of the first ground at or under {@code pos}. */
        double resistivity(BlockPos pos) {
            if (!level.isLoaded(pos)) {
                return 1000;
            }
            BlockPos p = pos;
            for (int k = 0; k < 24 && p.getY() > level.getMinBuildHeight(); k++, p = p.below()) {
                if (Soil.kind(level.getBlockState(p)) != Soil.Kind.NOT_GROUND) {
                    return Soil.resistivity(level, p);
                }
            }
            return 1000;
        }
    }

    // ---- what one sees ---------------------------------------------------------------------------

    private static final int MOST_SHOWN = 48;

    private static Vec3 where(ServerLevel level, LevelGrid grid, @Nullable Terminal t) {
        BlockPos pos = BlockPos.of(t.device());
        if (!level.isLoaded(pos)) {
            return Vec3.atCenterOf(pos);
        }
        BlockState state = level.getBlockState(pos);
        Device d = grid.grid().device(t.device());
        if (state.getBlock() instanceof ElectricalBlock eb && d != null) {
            for (int k = 0; k < eb.terminalCount(level, pos, state); k++) {
                boolean frame = eb.isFrameTerminal(state, k);
                if (frame ? d.frame() != null && t.index() == d.frameTerminal()
                    : k / 2 < d.portCount() && t.index() == (k % 2 == 0 ? d.positiveTerminal(k / 2) : d.negativeTerminal(k / 2))) {
                    return WireGeometry.anchor(level, pos, k);
                }
            }
        }
        return Vec3.atCenterOf(pos);
    }

    private static void show(ServerLevel level, Flash f, SurgeDamage.Report report) {
        LevelGrid grid = LevelGrid.get(level);
        int shown = 0;
        for (SurgeDamage.Mark m : report.marks()) {
            BlockPos pos = BlockPos.of(m.device());
            if (!level.isLoaded(pos) || shown++ >= MOST_SHOWN) {
                continue;
            }
            Vec3 p = m.terminal() < 0 ? Vec3.atCenterOf(pos) : where(level, grid, new Terminal(m.device(), m.terminal()));
            switch (m.effect()) {
                case FLASH -> spray(level, ParticleTypes.ELECTRIC_SPARK, p, 8, 0.1, 0.3);
                case SCAR -> {
                    spray(level, ParticleTypes.ELECTRIC_SPARK, p, 14, 0.2, 0.4);
                    spray(level, ParticleTypes.SMOKE, p, 5, 0.2, 0.01);
                }
                case BURNT -> {
                    spray(level, ParticleTypes.ELECTRIC_SPARK, p, 30, 0.3, 0.6);
                    spray(level, ParticleTypes.LARGE_SMOKE, p, 12, 0.25, 0.02);
                    level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.6f, 1.6f);
                }
                case BLOWN -> {
                    spray(level, ParticleTypes.ELECTRIC_SPARK, p, 12, 0.1, 0.3);
                    spray(level, ParticleTypes.SMOKE, p, 6, 0.1, 0.01);
                    level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6f, 1.8f);
                }
                case ARRESTED -> {
                    spray(level, ParticleTypes.ELECTRIC_SPARK, p, 20, 0.15, 0.2);
                    level.playSound(null, pos, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.BLOCKS, 0.4f, 2);
                }
            }
        }
        for (SurgeDamage.Jumped j : report.jumps()) {
            arc(level, j.from() == null ? f.at : where(level, grid, j.from()), where(level, grid, j.to()));
        }
        for (SurgeDamage.Ground g : report.grounds()) {
            if (g.amps() > 1000 && level.isLoaded(BlockPos.of(g.device())) && grid.grid().device(g.device()) instanceof EarthElectrodeDevice e) {
                stepOn(level, BlockPos.of(g.device()), g.amps(), e.resistivity());
            }
        }
    }

    private static void spray(ServerLevel level, ParticleOptions what, Vec3 at, int count, double wide, double speed) {
        level.sendParticles(what, at.x, at.y, at.z, count, wide, wide, wide, speed);
    }

    /** A spark through the air: a crooked row of small ones. */
    private static void arc(ServerLevel level, Vec3 a, Vec3 b) {
        int n = (int) Math.max(4, a.distanceTo(b) * 6);
        for (int k = 0; k <= n; k++) {
            Vec3 p = a.lerp(b, (double) k / n);
            double off = 0.15 * Math.sin(Math.PI * k / n);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x + off * level.random.nextGaussian(), p.y + off * level.random.nextGaussian(),
                p.z + off * level.random.nextGaussian(), 2, 0.02, 0.02, 0.02, 0.02);
        }
        level.playSound(null, BlockPos.containing(b), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 1, 1.7f);
    }

    /**
     * Lightning spreads through the soil from the stake it goes down: whoever stands there has one
     * foot at a higher voltage than the other, by the more the closer they are.
     */
    private static void stepOn(ServerLevel level, BlockPos stake, double amps, double resistivity) {
        Vec3 c = Vec3.atBottomCenterOf(stake);
        spray(level, ParticleTypes.ELECTRIC_SPARK, c.add(0, 0.2, 0), 25, 0.5, 0.3);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(stake).inflate(5, 2, 5))) {
            if (!e.isAlive() || !e.onGround() || e instanceof Player p && (p.isCreative() || p.isSpectator())) {
                continue;
            }
            double r = Math.max(0.5, Math.hypot(e.getX() - c.x, e.getZ() - c.z)), stride = Math.min(1, e.getBbWidth() + 0.2);
            double volts = resistivity * amps / (2 * Math.PI) * (1 / r - 1 / (r + stride));
            float hurt = (float) Math.min(10, volts / 15e3);
            if (hurt >= 1) {
                e.hurt(new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(FrameService.SHOCK)), hurt);
            }
        }
    }
}
