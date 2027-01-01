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

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.content.multiblock.MultiblockController;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.network.ReactorOrderPayload;
import io.github.bernasdzn.voltaic.solver.reactor.Core;
import io.github.bernasdzn.voltaic.solver.reactor.Fuel;
import io.github.bernasdzn.voltaic.solver.reactor.Steam;
import io.github.bernasdzn.voltaic.solver.reactor.Vessel;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/** Runs the reactor: hands it the water of its pipes and where its rods are, and does to the world what comes of it. */
public class ReactorVesselBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private static final double TICK = 0.05;
    private static final int IDLE_TICKS = 10;
    /** The places of the core from the middle outwards: that is where fuel does the most. */
    private static final int[] INWARDS = IntStream.range(0, Core.PLACES).boxed().sorted(Comparator.comparingInt((Integer p) -> {
        int x = Core.column(p) - Core.ACROSS / 2, y = Core.row(p) - Core.ACROSS / 2;
        return x * x + y * y;
    })).mapToInt(p -> p).toArray();
    /** Hydrogen under a roof burns off with a bang from this on, kg. */
    private static final double BANG = 8;
    private static final double AIR = 20;

    private Vessel vessel = new Vessel();
    private final PrimaryLoop loop = new PrimaryLoop();
    private final double[] drawn = new double[4], poured = new double[4];
    /** What a pipe was promised a moment ago, kg. */
    private int promised;
    private double flow, taken;
    private boolean held, signal;
    /** Under the roof over it, kg. */
    private double gas;
    private boolean gone;
    private final ReadingNews news = new ReadingNews(this, 5);
    private boolean near;

    /** What the players' side knows of it; the server keeps it too, for gauges. */
    private View view = new View();

    /** What there is to read on a reactor. */
    public static final class View {
        public float watts, neutrons, glow, hot = 20, cold = 20, bars = 1, full, fuelTop, tube = 20, pellet = 20, damage, decades, dollars, xenon, flow,
            hydrogen;
        public final float[] rods = new float[Core.BANKS];
        /** Which banks have a drive on the lid. */
        public int drives;
        public boolean held, open, closed, filling;
        public int loaded, exchangers;
        /** Of each place: 0 for none; else 1 + power (8 bits, 1/40), tube (8 bits, 8 &deg;C), what is left (7 bits), broken (4 bits). */
        public int[] places = new int[Core.PLACES];

        /** Full, and more is pumped in. */
        public boolean spills() {
            return filling && full > 0.98f;
        }

        public static boolean has(int p) {
            return p != 0;
        }

        public static float power(int p) {
            return (p >> 1 & 255) / 40f;
        }

        public static int tube(int p) {
            return (p >> 9 & 255) * 8;
        }

        public static float left(int p) {
            return (p >> 17 & 127) / 127f;
        }

        public static float broken(int p) {
            return (p >> 24 & 15) / 15f;
        }
    }

    public ReactorVesselBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    public Vessel vessel() {
        return vessel;
    }

    public View view() {
        return view;
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return new AABB(worldPosition).inflate(2, 4, 2);
    }

    // ---- the pipes --------------------------------------------------------------------------------

    /** What a pipe could draw now, kg. */
    int offers() {
        return (int) vessel.gives();
    }

    int draw(int side, int most, boolean execute) {
        int kg = Math.min(most, offers());
        if (kg <= 0) {
            return 0;
        }
        if (!execute) {
            promised = kg;
            return kg;
        }
        promised = 0;
        kg = (int) Math.round(vessel.draw(kg));
        drawn[side] += kg;
        return kg;
    }

    /** In a full loop the water that goes in takes the place of what is about to come out. */
    int pour(int side, int most, boolean execute) {
        double had = 0;
        for (double p : poured) {
            had += p;
        }
        int kg = (int) Math.min(most, Math.max(0, vessel.takes() - had) + promised);
        if (kg <= 0) {
            return 0;
        }
        if (execute) {
            poured[side] += kg;
            promised = 0;
        }
        return kg;
    }

    // ---- by the tick ---------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server) || gone) {
            return;
        }
        long t = level.getGameTime() + worldPosition.asLong() % 997;
        if (t % 10 == 0) {
            signal = signal(server);
            near = server.getNearestPlayer(worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, 24, false) != null;
            rods();
            radiate(server);
        }
        if (t % 20 == 0) {
            loop.look(server, worldPosition);
        }
        water();
        Core core = vessel.core();
        boolean idle = core.watts() < 1e4 && vessel.hot() < 60 && vessel.hottestTube() < 80 && core.afterglow() < 1e5;
        if (idle && t % IDLE_TICKS == 0) {
            vessel.step(IDLE_TICKS * TICK);
        } else if (!idle) {
            vessel.step(TICK);
        }
        if (!idle || t % IDLE_TICKS == 0) {
            vent(server, t);
            setChanged();
        }
        if (vessel.isBreached()) {
            gone = true;
            Meltdown.happen(server, worldPosition, vessel, gas);
            return;
        }
        if (t % 5 == 0) {
            look();
        }
        if (news.due()) {
            sendData();
        }
    }

    private boolean signal(Level level) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (level.hasNeighborSignal(worldPosition.offset(x, ReactorVesselBlock.LID, z))) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The rods hang in their drives; where there is none its bank stays in. */
    private void rods() {
        for (int b = 0; b < Core.BANKS; b++) {
            BlockPos p = ReactorVesselBlock.drive(worldPosition, b);
            if (level.isLoaded(p)) {
                vessel.core().setOut(b, level.getBlockEntity(p) instanceof RodDriveBlockEntity d ? d.out() : 0);
            }
        }
    }

    private boolean moves() {
        for (int b = 0; b < Core.BANKS; b++) {
            if (level.getBlockEntity(ReactorVesselBlock.drive(worldPosition, b)) instanceof RodDriveBlockEntity d && Math.abs(d.out() - vessel.core().out(b)) > 1e-4) {
                return true;
            }
        }
        return false;
    }

    private void water() {
        double out = 0, in = 0;
        for (int s = 0; s < 4; s++) {
            out += drawn[s] /= TICK;
            in += poured[s] / TICK;
        }
        promised = 0;
        if (out > 0 || in > 0) {
            loop.run(drawn, Steam.heat(vessel.hot()));
            if (in > 0) {
                vessel.pour(in * TICK, Steam.celsius(loop.returns(in, Steam.heat(AIR))));
            }
        }
        flow += 0.1 * (in - flow);
        taken += 0.1 * (out - taken);
        if (flow < 0.01) {
            flow = 0;
        }
        Arrays.fill(drawn, 0);
        Arrays.fill(poured, 0);
        vessel.setFlow(flow);
        vessel.setValve(held || signal);
        if (moves()) {
            rods();
        }
    }

    /** What the relief valve lets go, from its pipe at the corner of the lid. */
    private void vent(ServerLevel server, long t) {
        double steam = vessel.lostSteam() + vessel.lostWater(), hydrogen = vessel.lostHydrogen();
        Vec3 at = Vec3.atCenterOf(MultiblockController.offset(worldPosition, getBlockState().getValue(ReactorVesselBlock.FACING), 1, ReactorVesselBlock.LID + 1, 1));
        if (steam > 0.5 && vessel.hot() < 95) {
            // pumped in when there is no room left
            server.sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, (int) Math.min(30, 4 + steam), 0.2, 0.1, 0.2, 0.1);
            server.sendParticles(ParticleTypes.FALLING_WATER, at.x, at.y + 0.2, at.z, 6, 0.3, 0.1, 0.3, 0);
            if (t % 12 == 0) {
                server.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_SPLASH, SoundSource.BLOCKS, 0.3f, 0.8f);
            }
        } else if (steam > 0.5) {
            int n = (int) Math.min(12, 1 + steam / 4);
            server.sendParticles(ParticleTypes.CLOUD, at.x, at.y - 0.1, at.z, n, 0.1, 0.1, 0.1, 0.12);
            if (t % 8 == 0) {
                server.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, (float) Math.min(1.5, 0.3 + steam / 30), 0.6f);
            }
        }
        gas += hydrogen;
        if (gas > 0) {
            boolean roof = !server.canSeeSky(BlockPos.containing(at));
            gas = roof ? gas * (1 - 0.002 * TICK) : 0;
            if (gas > BANG && server.random.nextInt(600) == 0) {
                double kg = gas;
                gas = 0;
                Meltdown.bang(server, at.add(0, 1.5, 0), (float) Math.min(10, 4 + kg / 8));
            }
        }
    }

    private void radiate(ServerLevel server) {
        Core core = vessel.core();
        double glow = core.afterglow() / 1e6;
        boolean bare = vessel.full() < vessel.fullAtCore();
        double rate = core.watts() / 1e6 + glow * (bare ? 0.6 : 0.02);
        if (vessel.lostSteam() > 0) {
            // the gas of the broken tubes goes out with the steam
            rate += 300 * vessel.damage();
        }
        Radiation.from(server, worldPosition, Vec3.atCenterOf(worldPosition).add(0, 0.5, 0), rate);
    }

    private void look() {
        Core core = vessel.core();
        View v = view;
        v.watts = (float) vessel.watts();
        v.neutrons = (float) core.watts();
        v.glow = (float) core.afterglow();
        v.hot = (float) vessel.hot();
        v.cold = (float) vessel.cold();
        v.bars = (float) (vessel.pressure() / 1e5);
        v.full = (float) vessel.full();
        v.fuelTop = (float) vessel.fullAtCore();
        v.tube = (float) vessel.hottestTube();
        v.pellet = (float) vessel.hottestPellet();
        v.damage = (float) vessel.damage();
        double doubling = core.doubling();
        v.decades = !Double.isFinite(doubling) || doubling == 0 ? 0 : (float) Math.max(-9, Math.min(9, 60 * Math.log10(2) / doubling));
        v.dollars = (float) core.dollars();
        v.xenon = (float) core.xenon();
        v.flow = (float) flow;
        v.hydrogen = (float) (vessel.hydrogen() + gas);
        v.held = held;
        v.open = vessel.valveOpen();
        v.closed = loop.closed();
        v.filling = flow > 1 && taken < 0.05 * flow;
        v.exchangers = loop.exchangers();
        v.loaded = core.loaded();
        v.drives = 0;
        for (int b = 0; b < Core.BANKS; b++) {
            v.rods[b] = (float) core.out(b);
            if (level.getBlockEntity(ReactorVesselBlock.drive(worldPosition, b)) instanceof RodDriveBlockEntity) {
                v.drives |= 1 << b;
            }
        }
        if (near) {
            for (int p = 0; p < Core.PLACES; p++) {
                Fuel f = core.fuel(p);
                v.places[p] = f == null ? 0 : 1 | (int) Math.min(255, core.relative(p) * 40) << 1 | (int) Math.min(255, vessel.tube(p) / 8) << 9
                    | (int) (Fuel.left(f.burnup()) * 127) << 17 | (int) Math.ceil(f.broken() * 15) << 24;
            }
        }
    }

    // ---- fuel ---------------------------------------------------------------------------------------------

    /** Why the lid can't come off now, or null. */
    @Nullable
    public Component why() {
        View v = view;
        if (level != null && !level.isClientSide ? vessel.canOpen() : v.hot < 95 && v.neutrons < 1e5) {
            return null;
        }
        return v.neutrons >= 1e5 ? Component.translatable("voltaic.reactor.running") : Component.translatable("voltaic.reactor.hot", Math.round(v.hot));
    }

    /** Puts an assembly into the free place nearest to the middle. */
    boolean insert(ItemStack stack, boolean simulate) {
        for (int p : INWARDS) {
            if (vessel.core().fuel(p) == null) {
                if (!simulate) {
                    put(p, Fuelled.of(stack, level));
                }
                return true;
            }
        }
        return false;
    }

    private void put(int place, @Nullable Fuel fuel) {
        vessel.setFuel(place, fuel);
        level.playSound(null, worldPosition.above(ReactorVesselBlock.LID), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.6f, fuel == null ? 0.7f : 0.9f);
        near = true;
        look();
        setChanged();
        sendData();
    }

    /** What a player did at its window. */
    public void act(ServerPlayer player, ReactorOrderPayload order) {
        if (order.what() == ReactorOrderPayload.What.VALVE) {
            held = order.value() != 0;
            look();
            setChanged();
            sendData();
            return;
        }
        if (order.what() == ReactorOrderPayload.What.FILL) {
            fill(player);
            return;
        }
        int place = order.value();
        if (place < 0 || place >= Core.PLACES || why() != null) {
            return;
        }
        Fuel in = vessel.core().fuel(place);
        if (in != null) {
            ItemStack out = Fuelled.stack(in, level);
            put(place, null);
            player.getInventory().placeItemBackInInventory(out);
            return;
        }
        Fuel next = next(player);
        if (next != null) {
            put(place, next);
        }
    }

    private void fill(ServerPlayer player) {
        for (int p : INWARDS) {
            if (why() != null || vessel.core().fuel(p) != null) {
                continue;
            }
            Fuel next = next(player);
            if (next == null) {
                return;
            }
            put(p, next);
        }
    }

    /** An assembly out of a player's hand or bag; in creative there is always one. */
    @Nullable
    private Fuel next(ServerPlayer player) {
        var bag = player.getInventory();
        for (int i = -1; i < bag.getContainerSize(); i++) {
            ItemStack stack = i < 0 ? player.getMainHandItem() : bag.getItem(i);
            if (stack.getItem() instanceof FuelAssemblyItem) {
                Fuel f = Fuelled.of(stack, level);
                if (!player.isCreative()) {
                    stack.shrink(1);
                }
                return f;
            }
        }
        return player.isCreative() ? Fuel.fresh() : null;
    }

    /** Funnels put fresh assemblies in and take used up ones out. */
    private final IItemHandler hopper = new IItemHandler() {
        @Override
        public int getSlots() {
            return Core.PLACES;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            Fuel f = vessel.core().fuel(slot);
            return f == null || level == null ? ItemStack.EMPTY : Fuelled.stack(f, level);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty() || !isItemValid(slot, stack) || !vessel.canOpen() || vessel.core().fuel(slot) != null || !insert(stack, simulate)) {
                return stack;
            }
            return stack.copyWithCount(stack.getCount() - 1);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            Fuel f = vessel.core().fuel(slot);
            if (amount < 1 || f == null || !vessel.canOpen() || !f.isSpent()) {
                return ItemStack.EMPTY;
            }
            ItemStack out = Fuelled.stack(f, level);
            if (!simulate) {
                put(slot, null);
            }
            return out;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.getItem() instanceof FuelAssemblyItem;
        }
    };

    public IItemHandler hopper() {
        return hopper;
    }

    /** Broken up: what was under pressure gets out, and the fuel lies about. */
    @Override
    public void destroy() {
        super.destroy();
        if (gone || !(level instanceof ServerLevel server)) {
            return;
        }
        gone = true;
        Core core = vessel.core();
        for (int p = 0; p < Core.PLACES; p++) {
            if (core.fuel(p) != null) {
                Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY(), worldPosition.getZ() + 0.5, Fuelled.stack(core.fuel(p), level));
            }
        }
        double bars = vessel.pressure() / 1e5;
        if (bars > 3) {
            Meltdown.bang(server, Vec3.atCenterOf(worldPosition), (float) Math.min(6, 1.5 + bars / 15));
        }
    }

    @Override
    public void remove() {
        super.remove();
        if (level != null) {
            Radiation.stop(level, worldPosition);
        }
    }

    // ---- saved ----------------------------------------------------------------------------------------------

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            View v = view;
            tag.putIntArray("View", floats(v.watts, v.neutrons, v.glow, v.hot, v.cold, v.bars, v.full, v.fuelTop, v.tube, v.pellet, v.damage, v.decades,
                v.dollars, v.xenon, v.flow, v.hydrogen));
            for (int b = 0; b < Core.BANKS; b++) {
                tag.putFloat("Rod" + b, v.rods[b]);
            }
            tag.putInt("Drives", v.drives);
            tag.putInt("Flags", (v.held ? 1 : 0) | (v.open ? 2 : 0) | (v.closed ? 4 : 0) | (v.filling ? 8 : 0));
            tag.putInt("Loaded", v.loaded);
            tag.putInt("Exchangers", v.exchangers);
            tag.putIntArray("Places", v.places);
            return;
        }
        double[] d = vessel.save();
        tag.putIntArray("State", ints(d));
        CompoundTag fuels = new CompoundTag();
        for (int p = 0; p < Core.PLACES; p++) {
            Fuel f = vessel.core().fuel(p);
            if (f != null) {
                fuels.putIntArray(Integer.toString(p), ints(f.save()));
            }
        }
        tag.put("Fuel", fuels);
        tag.putDouble("Flow", flow);
        tag.putDouble("Gas", gas);
        tag.putBoolean("Held", held);
    }

    private static int[] floats(float... v) {
        int[] out = new int[v.length];
        for (int i = 0; i < v.length; i++) {
            // three digits are enough to read, and leave the rest of a steady reactor's numbers alone
            out[i] = v[i] == 0 ? 0 : Float.floatToIntBits(v[i]) + (1 << 11) & ~((1 << 12) - 1);
        }
        return out;
    }

    private static int[] ints(double[] d) {
        int[] out = new int[d.length];
        for (int i = 0; i < d.length; i++) {
            out[i] = Float.floatToIntBits((float) d[i]);
        }
        return out;
    }

    private static double[] doubles(int[] v) {
        double[] out = new double[v.length];
        for (int i = 0; i < v.length; i++) {
            out[i] = Float.intBitsToFloat(v[i]);
        }
        return out;
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            double[] d = doubles(tag.getIntArray("View"));
            if (d.length < 16) {
                return;
            }
            View v = view;
            v.watts = (float) d[0];
            v.neutrons = (float) d[1];
            v.glow = (float) d[2];
            v.hot = (float) d[3];
            v.cold = (float) d[4];
            v.bars = (float) d[5];
            v.full = (float) d[6];
            v.fuelTop = (float) d[7];
            v.tube = (float) d[8];
            v.pellet = (float) d[9];
            v.damage = (float) d[10];
            v.decades = (float) d[11];
            v.dollars = (float) d[12];
            v.xenon = (float) d[13];
            v.flow = (float) d[14];
            v.hydrogen = (float) d[15];
            for (int b = 0; b < Core.BANKS; b++) {
                v.rods[b] = tag.getFloat("Rod" + b);
            }
            v.drives = tag.getInt("Drives");
            int flags = tag.getInt("Flags");
            v.held = (flags & 1) != 0;
            v.open = (flags & 2) != 0;
            v.closed = (flags & 4) != 0;
            v.filling = (flags & 8) != 0;
            v.loaded = tag.getInt("Loaded");
            v.exchangers = tag.getInt("Exchangers");
            int[] places = tag.getIntArray("Places");
            v.places = places.length == Core.PLACES ? places : new int[Core.PLACES];
            return;
        }
        vessel = new Vessel();
        CompoundTag fuels = tag.getCompound("Fuel");
        for (int p = 0; p < Core.PLACES; p++) {
            if (fuels.contains(Integer.toString(p))) {
                vessel.setFuel(p, Fuel.load(doubles(fuels.getIntArray(Integer.toString(p)))));
            }
        }
        if (tag.contains("State")) {
            vessel.load(doubles(tag.getIntArray("State")));
        }
        flow = tag.getDouble("Flow");
        gas = tag.getDouble("Gas");
        held = tag.getBoolean("Held");
        if (level != null) {
            look();
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        View v = view;
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        Lines.add(tooltip, "reactor.heat", v.watts > 1e6 ? ChatFormatting.AQUA : ChatFormatting.GRAY, Units.si(v.watts / Vessel.SCALE, "W"));
        Lines.add(tooltip, "reactor.water", v.hot > 300 ? ChatFormatting.RED : ChatFormatting.GRAY, Math.round(v.hot), Math.round(v.bars), Math.round(v.full * 100));
        if (v.loaded == 0) {
            Lines.add(tooltip, "reactor.no_fuel", ChatFormatting.GOLD);
        } else {
            Lines.add(tooltip, "reactor.fuel", v.tube > 800 ? ChatFormatting.RED : ChatFormatting.GRAY, v.loaded, Core.PLACES, Math.round(v.tube));
        }
        if (v.drives == 0) {
            Lines.add(tooltip, "reactor.no_drives", ChatFormatting.GOLD);
        }
        if (v.spills()) {
            Lines.add(tooltip, "reactor.spills", ChatFormatting.GOLD);
        } else if (v.filling) {
            Lines.add(tooltip, "reactor.filling", ChatFormatting.GRAY, Math.round(v.flow));
        } else if (v.flow > 1) {
            Lines.add(tooltip, v.closed ? "reactor.flow" : "reactor.flow_lost", v.closed ? ChatFormatting.GRAY : ChatFormatting.GOLD, Math.round(v.flow), v.exchangers);
        } else {
            Lines.add(tooltip, "reactor.no_flow", v.glow > 1e6 ? ChatFormatting.RED : ChatFormatting.DARK_GRAY);
        }
        if (v.full < v.fuelTop && v.loaded > 0) {
            Lines.add(tooltip, "reactor.bare", v.glow > 1e5 ? ChatFormatting.RED : ChatFormatting.GOLD);
        }
        if (v.open) {
            Lines.add(tooltip, "reactor.venting", ChatFormatting.GOLD);
        }
        if (v.damage > 0.001) {
            Lines.add(tooltip, "reactor.damage", ChatFormatting.RED, Math.max(1, Math.round(v.damage * 100)));
        }
        return true;
    }
}
