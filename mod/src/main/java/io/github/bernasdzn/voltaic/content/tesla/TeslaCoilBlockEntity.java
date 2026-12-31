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
package io.github.bernasdzn.voltaic.content.tesla;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import io.github.bernasdzn.voltaic.content.earthing.FrameService;
import io.github.bernasdzn.voltaic.content.earthing.Soil;
import io.github.bernasdzn.voltaic.content.multiblock.MultiblockController;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import io.github.bernasdzn.voltaic.solver.board.Audio;
import io.github.bernasdzn.voltaic.solver.grid.Earthing;
import io.github.bernasdzn.voltaic.solver.grid.device.ReceivingCoilDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TeslaCoilDevice;
import io.github.bernasdzn.voltaic.solver.tesla.Burst;
import io.github.bernasdzn.voltaic.solver.tesla.Catcher;
import io.github.bernasdzn.voltaic.solver.tesla.CoilShape;
import io.github.bernasdzn.voltaic.sound.SoundStreams;
import io.github.bernasdzn.voltaic.sound.SparkSound;
import io.github.bernasdzn.voltaic.sound.Voices;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;

/**
 * Tells the coil's circuit what stands on it, how fast its wheel turns and what is near, and does to that what the circuit
 * says its sparks did.
 */
public class TeslaCoilBlockEntity extends KineticBlockEntity implements Readout {
    /** Stress of the wheel's drag through the air for each RPM. */
    private static final float DRAG = 0.5f;
    /** Joules through a body that take a heart point off. */
    private static final double JOULES_PER_POINT = 15;
    /** How loud its cracks are a metre away, for microphones. */
    private static final double PASCALS = 6;
    private static final int MOST_CATCHERS = 4;
    /** What is over its rail, blocks: a spark to there goes home. */
    private static final double RAIL_RADIUS = 1.35;

    private final SparkSound noise = new SparkSound(Audio.RATE);
    private final ReadingNews news = new ReadingNews(this, 4);
    private double turns = Math.round(TeslaCoilDevice.matchingTurns(3, true) / TeslaCoilBlock.STEP) * TeslaCoilBlock.STEP;
    private Tower tower = Tower.NONE;
    private double earthOhms = TeslaCoilDevice.UNEARTHED_OHMS;
    private boolean stopped;
    private final List<BlockPos> rods = new ArrayList<>();

    /**
     * What its circuit does, as players see and hear it.
     *
     * @param bangs     sparks of the gap a second, or 0
     * @param topVolts  the most volts on its top
     * @param meanVolts mean of that over all the time
     * @param length    metres of the sparks into the air
     * @param earth     ohms to the ground under it
     */
    public record Seen(float volts, float amps, float watts, float saturation, float bangs, float topVolts, float meanVolts, float length, double earth) {
        public static final Seen NONE = new Seen(0, 0, 0, 0, 0, 0, 0, 0, TeslaCoilDevice.UNEARTHED_OHMS);

        /** After {@code last}: a slow wheel has ticks without a spark, in which what the last one did stays up. */
        public static Seen of(TeslaCoilDevice d, Seen last) {
            boolean fired = d.bangs() > 0, runs = fired || d.watts() > 100 && d.bangsPerSecond() > 0;
            double bangs = runs ? d.bangsPerSecond() : 0;
            boolean fresh = fired || !runs;
            return new Seen((float) d.volts(), (float) d.amps(), (float) d.watts(), (float) d.saturation(), (float) bangs,
                fresh ? (float) d.topVolts() : last.topVolts,
                fresh ? (float) (fired ? d.meanTopVolts() * bangs * 0.05 / d.bangs() : 0) : last.meanVolts,
                fresh ? (float) d.sparkLength() : last.length, d.earthOhms());
        }

        public void write(CompoundTag tag) {
            tag.putFloat("V", volts);
            tag.putFloat("I", amps);
            tag.putFloat("W", watts);
            tag.putFloat("Core", saturation);
            tag.putFloat("Bangs", bangs);
            tag.putFloat("Top", topVolts);
            tag.putFloat("Mean", meanVolts);
            tag.putFloat("Length", length);
            tag.putDouble("Earth", earth);
        }

        static Seen read(CompoundTag tag) {
            return new Seen(tag.getFloat("V"), tag.getFloat("I"), tag.getFloat("W"), tag.getFloat("Core"), tag.getFloat("Bangs"), tag.getFloat("Top"),
                tag.getFloat("Mean"), tag.getFloat("Length"), tag.getDouble("Earth"));
        }
    }

    /** Something its sparks may go for. */
    private record Mark(Vec3 at, double metres, double ohms, @Nullable LivingEntity body, @Nullable BlockPos rod) {}

    @Nullable
    private Mark mark;
    /** How far its sparks may get, blocks. */
    private double reach;
    private final List<ReceivingCoilDevice> receivers = new ArrayList<>();
    private Catcher[] catchers = new Catcher[0];
    private static final Map<LivingEntity, double[]> HURT = new WeakHashMap<>();

    // synced to the client
    private Seen seen = Seen.NONE;
    /** Where its sparks go to, or null while they end in the air. */
    @Nullable
    private Vec3 struckAt;
    /** Client: whatever draws and plays it keeps here. */
    @Nullable
    public Object show;

    public TeslaCoilBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
        look();
    }

    public double turns() {
        return turns;
    }

    void setTurns(double to) {
        turns = Math.max(CoilShape.LEAST_TURNS, Math.min(CoilShape.MOST_TURNS, to));
        if (GridBlockEntityHelper.device(this) instanceof TeslaCoilDevice d) {
            d.setTurns(turns);
        }
        setChanged();
        sendData();
    }

    public Tower tower() {
        return tower;
    }

    @Override
    public float calculateStressApplied() {
        lastStressApplied = DRAG;
        return DRAG;
    }

    /** What stands on it, what it is earthed with, what is about. */
    private void look() {
        if (level == null) {
            return;
        }
        tower = Tower.on(level, worldPosition);
        if (level instanceof ServerLevel server) {
            earthOhms = Earth.ohms(server, worldPosition, getBlockState());
            stopped = false;
            for (BlockPos p : blocks()) {
                stopped |= level.hasNeighborSignal(p);
            }
            if (seen.watts() > 50) {
                lookForRods();
            }
        }
    }

    private List<BlockPos> blocks() {
        List<BlockPos> out = new ArrayList<>(List.of(worldPosition));
        if (getBlockState().getBlock() instanceof TeslaCoilBlock b) {
            for (int[] o : b.frameOffsets()) {
                out.add(MultiblockController.offset(worldPosition, b.facing(getBlockState()), o[0], o[1], o[2]));
            }
        }
        return out;
    }

    private void lookForRods() {
        rods.clear();
        BlockPos top = tower.toroidPos(worldPosition);
        int r = (int) Math.ceil(seen.length() + 1);
        for (BlockPos p : BlockPos.betweenClosed(top.offset(-r, -r, -r), top.offset(r, r, r))) {
            if (level.isLoaded(p) && level.getBlockState(p).getBlock() instanceof LightningRodBlock) {
                rods.add(p.immutable());
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (level.getGameTime() % 10 == 0) {
            look();
        }
        if (level instanceof ServerLevel server && GridBlockEntityHelper.device(this) instanceof TeslaCoilDevice d) {
            seen = Seen.of(d, seen);
            strike(server, d);
            d.setRpm(getSpeed());
            d.setOn(!stopped);
            d.setTurns(turns);
            d.setTower(tower.blocks(), tower.toroid(), tower.point());
            d.setEarthOhms(earthOhms);
            aim(server, d);
            offer(server, d);
            glow();
            if (seen.bangs() > 0) {
                Voices.played(SoundStreams.key(worldPosition, 0), server, tower.top(worldPosition),
                    noise.next(Audio.RATE / 20, seen.bangs(), SparkSound.loudness(seen.watts(), seen.bangs(), seen.length())), PASCALS);
            }
            if (news.due()) {
                sendData();
            }
        }
        if (seen.bangs() > 0 && seen.topVolts() > 0) {
            Fields.send(level, worldPosition, new Fields.Sender(tower.top(worldPosition), tower.height(), CoilShape.topFarads(tower.blocks(), tower.toroid()),
                CoilShape.windingHertz(Math.max(1, tower.blocks()), tower.toroid()), seen.topVolts(), seen.meanVolts()));
        }
    }

    // ---- sparks ----------------------------------------------------------------------------------

    /** Does to what was aimed at what the last tick's sparks did. */
    private void strike(ServerLevel server, TeslaCoilDevice d) {
        Vec3 was = struckAt;
        struckAt = d.hits() > 0 && mark != null ? mark.at : null;
        if ((was == null) != (struckAt == null) || was != null && was.distanceToSqr(struckAt) > 0.3) {
            sendData();
        }
        if (struckAt == null) {
            return;
        }
        if (mark.rod != null) {
            BlockState s = level.getBlockState(mark.rod);
            if (s.getBlock() instanceof LightningRodBlock rod && !s.getValue(LightningRodBlock.POWERED)) {
                rod.onLightningStrike(s, level, mark.rod);
            }
        } else if (mark.body != null && mark.body.isAlive()) {
            shock(server, mark.body, d.struckJoules());
        }
    }

    private static void shock(ServerLevel level, LivingEntity e, double joules) {
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ(), 3, 0.2, 0.4, 0.2, 0.3);
        if (Faraday.protects(e)) {
            return;
        }
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, 2, false, false));
        double[] sum = HURT.computeIfAbsent(e, k -> new double[1]);
        sum[0] += joules / JOULES_PER_POINT;
        if (sum[0] >= 1) {
            e.invulnerableTime = 0;
            if (e.hurt(new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(FrameService.SHOCK)), (float) sum[0])) {
                sum[0] = 0;
            }
        }
    }

    /** Picks what the next tick's sparks go for: now one thing, now another, the nearest ones most often. */
    private void aim(ServerLevel server, TeslaCoilDevice d) {
        mark = null;
        if (d.bangs() == 0 || tower.blocks() == 0 || seen.topVolts() < CoilShape.breakoutVolts(tower.toroid(), tower.point())) {
            d.setTarget(null);
            return;
        }
        Vec3 tip = tower.tip(worldPosition);
        // what is hit cuts a spark short: how far they could go is remembered for a while
        reach = Math.max(Math.max(1.2, 1.15 * seen.length()), 0.985 * reach);
        List<Mark> marks = new ArrayList<>();
        // home, to the rail round the primary
        double around = level.random.nextDouble() * 2 * Math.PI;
        Vec3 rail = Vec3.atBottomCenterOf(worldPosition).add(RAIL_RADIUS * Math.cos(around), 1, RAIL_RADIUS * Math.sin(around));
        double down = tip.distanceTo(Tower.edge(tip, rail)) + Tower.edge(tip, rail).distanceTo(rail);
        if (down < reach) {
            marks.add(new Mark(rail, down, 1, null, null));
        }
        for (BlockPos p : rods) {
            Vec3 at = Vec3.atCenterOf(p);
            double metres = way(tip, at);
            if (metres < reach && level.getBlockState(p).getBlock() instanceof LightningRodBlock) {
                marks.add(new Mark(at, metres, 60, null, p));
            }
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(tip, tip).inflate(reach + 1))) {
            if (!e.isAlive() || e.isSpectator() || e instanceof Player p && p.isCreative()) {
                continue;
            }
            Vec3 at = e.position().add(0, e.getBbHeight() * 0.75, 0);
            double metres = Math.max(0.3, way(tip, at) - e.getBbWidth() / 2);
            if (metres < reach) {
                boolean wet = e.isInWaterOrRain();
                marks.add(new Mark(at, metres, FrameService.bodyOhms(1000, wet)
                    + Earthing.feetResistance(Soil.resistivity(level, e.getOnPos()), 0.08), e, null));
            }
        }
        double sum = 0;
        for (Mark m : marks) {
            sum += weight(m);
        }
        double pick = level.random.nextDouble() * sum;
        for (Mark m : marks) {
            pick -= weight(m);
            if (pick <= 0) {
                mark = m;
                break;
            }
        }
        // soil with no water in it holds a spark off less well than one might think: it spreads over the ground
        d.setTarget(mark == null ? null : new Burst.Target(mark.metres, Math.min(4000, mark.ohms)));
    }

    /** A spark finds what stands in its way sooner than what lies under its own coil. */
    private static double weight(Mark m) {
        return (m.body != null ? 4 : 1) / (m.metres * m.metres);
    }

    /** How far a spark has to go to {@code to}: straight, or out over the toroid's edge and then down; infinite if there is no way. */
    private double way(Vec3 tip, Vec3 to) {
        if (clear(tip, to)) {
            return tip.distanceTo(to);
        }
        Vec3 edge = Tower.edge(tip, to);
        return clear(edge, to) ? tip.distanceTo(edge) + edge.distanceTo(to) : Double.POSITIVE_INFINITY;
    }

    /** Whether nothing solid lies between; a rod's own block doesn't count. */
    private boolean clear(Vec3 from, Vec3 to) {
        BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(BlockPos.containing(to));
    }

    // ---- sending ---------------------------------------------------------------------------------

    /** Hands the coils that caught something their share, and tells the circuit who listens in the next tick. */
    private void offer(ServerLevel server, TeslaCoilDevice d) {
        for (int k = 0; k < receivers.size(); k++) {
            receivers.get(k).caught(catchers[k]);
        }
        receivers.clear();
        List<Catcher> found = new ArrayList<>();
        Burst.Coil coil = d.coil();
        if (coil != null && d.isLive()) {
            Vec3 top = tower.top(worldPosition);
            List<BlockPos> near = new ArrayList<>(Fields.receivers(level));
            near.removeIf(p -> p.distSqr(worldPosition) > Fields.FURTHEST * Fields.FURTHEST || !level.isLoaded(p));
            near.sort(Comparator.comparingDouble(p -> p.distSqr(worldPosition)));
            for (BlockPos p : near.subList(0, Math.min(MOST_CATCHERS, near.size()))) {
                if (LevelGrid.get(server).device(p) instanceof ReceivingCoilDevice r) {
                    Vec3 other = Vec3.atCenterOf(p.above(r.blocks() + 1));
                    double lift = p.getY() - worldPosition.getY();
                    Catcher c = r.catcher(coil.c2(), tower.height() + Math.max(0, -lift), CoilShape.topHeight(r.blocks()) + Math.max(0, lift),
                        Math.hypot(other.x - top.x, other.z - top.z));
                    if (c != null) {
                        found.add(c);
                        receivers.add(r);
                    }
                }
            }
        }
        catchers = found.toArray(new Catcher[0]);
        d.setCatchers(catchers);
    }

    /** Lights the toroid while sparks leave it. */
    private void glow() {
        BlockPos p = tower.toroidPos(worldPosition);
        BlockState s = level.getBlockState(p);
        if (s.getBlock() instanceof ToroidBlock) {
            boolean lit = seen.length() > 0.2 && seen.bangs() > 0;
            if (s.getValue(ToroidBlock.LIT) != lit) {
                level.setBlock(p, s.setValue(ToroidBlock.LIT, lit), Block.UPDATE_ALL);
            }
        }
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
        if (level != null) {
            Fields.stop(level, worldPosition);
            BlockPos p = tower.toroidPos(worldPosition);
            BlockState s = level.getBlockState(p);
            if (!level.isClientSide && s.getBlock() instanceof ToroidBlock && s.getValue(ToroidBlock.LIT)) {
                level.setBlock(p, s.setValue(ToroidBlock.LIT, false), Block.UPDATE_ALL);
            }
        }
    }

    // ---- what it shows -----------------------------------------------------------------------------

    /** Sparks a second, or 0. */
    public float bangs() {
        return seen.bangs();
    }

    /** Metres of its sparks, or 0 if none leave it. */
    public float sparkLength() {
        return seen.bangs() > 0 ? seen.length() : 0;
    }

    public float topVolts() {
        return seen.topVolts();
    }

    @Nullable
    public Vec3 struckAt() {
        return struckAt;
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return new AABB(worldPosition).inflate(7, 7, 7).expandTowards(0, 7, 0);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putDouble("Turns", turns);
        if (clientPacket) {
            seen.write(tag);
            tag.putBoolean("Stopped", stopped);
            if (struckAt != null) {
                tag.putDouble("Sx", struckAt.x);
                tag.putDouble("Sy", struckAt.y);
                tag.putDouble("Sz", struckAt.z);
            }
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (tag.contains("Turns")) {
            turns = tag.getDouble("Turns");
        }
        if (clientPacket) {
            seen = Seen.read(tag);
            stopped = tag.getBoolean("Stopped");
            struckAt = tag.contains("Sx") ? new Vec3(tag.getDouble("Sx"), tag.getDouble("Sy"), tag.getDouble("Sz")) : null;
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        if (stopped) {
            line(tooltip, "stopped", ChatFormatting.RED);
        } else if (getSpeed() == 0) {
            line(tooltip, "still", ChatFormatting.GOLD);
        } else if (seen.saturation() > 1.5) {
            line(tooltip, "dc", ChatFormatting.RED);
        } else if (seen.volts() < 20) {
            line(tooltip, "no_supply", ChatFormatting.GOLD);
        } else {
            line(tooltip, "takes", ChatFormatting.AQUA, Units.si(seen.watts(), "W"), Units.si(seen.volts(), "V"), Units.si(seen.amps(), "A"));
        }
        if (tower.blocks() == 0) {
            line(tooltip, "no_winding", ChatFormatting.RED);
            return true;
        }
        double own = CoilShape.windingHertz(tower.blocks(), tower.toroid()), tank = TeslaCoilDevice.tankHertz(turns);
        boolean near = tank < 1.02 * own && tank > 0.85 * own;
        line(tooltip, "tuning", near ? ChatFormatting.GREEN : ChatFormatting.RED, khz(tank), khz(own));
        if (!near) {
            line(tooltip, tank > own ? "more_turns" : "fewer_turns", ChatFormatting.GOLD);
        }
        if (seen.bangs() > 0) {
            line(tooltip, "top", ChatFormatting.AQUA, Units.si(seen.topVolts(), "V"), Math.round(seen.bangs()));
            if (seen.length() > 0.05) {
                line(tooltip, "sparks", ChatFormatting.LIGHT_PURPLE, String.format(Locale.ROOT, "%.1f", seen.length()));
            } else {
                line(tooltip, "silent", ChatFormatting.GRAY);
            }
        }
        boolean earthed = seen.earth() < 0.5 * TeslaCoilDevice.UNEARTHED_OHMS;
        line(tooltip, earthed ? "earth" : "no_earth", !earthed ? ChatFormatting.RED : seen.earth() > 300 ? ChatFormatting.GOLD : ChatFormatting.GRAY,
            Units.si(seen.earth(), "\u03a9"));
        return true;
    }

    static String khz(double hertz) {
        return String.format(Locale.ROOT, "%.1f", hertz / 1000);
    }

    static void line(List<Component> tooltip, String key, ChatFormatting colour, Object... args) {
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.tesla." + key, args).withStyle(colour)));
    }

    @Override
    public float readoutVoltage() {
        return seen.volts();
    }

    @Override
    public float readoutCurrent() {
        return seen.amps();
    }

    @Override
    public float readoutPower() {
        return Math.abs(seen.watts());
    }
}
