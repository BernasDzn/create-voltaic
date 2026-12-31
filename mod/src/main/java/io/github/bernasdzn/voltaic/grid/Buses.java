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
package io.github.bernasdzn.voltaic.grid;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.board.BoardBus;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.board.NetworkPort;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.NetworkLineDevice;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The buses of a dimension: which boards, screens and keyboards are plugged into the same one by the backplanes and
 * ducts between them, each group as one circuit (see {@link BoardBus}).
 *
 * <p>Blocks that carry a bus or work on one say when they change ({@link #touch}); a few ticks later, once the building
 * pauses, what hangs together there is looked over and plugged together. A board that can't work on its bus stays a
 * board by itself, and says why.
 *
 * <p>Buses are saved by the boards and machines on them, so that they run on when no player is near.
 */
public final class Buses {
    /** Ticks without a change before a bus is plugged together: a schematic prints it a block at a time. */
    private static final int SETTLE_TICKS = 4;
    /** Ticks before what runs into land that isn't loaded is looked over again. */
    private static final int RETRY_TICKS = 40;
    /** The most backplanes and ducts of one bus. */
    private static final int MOST_CARRIERS = 4096;

    /** How a board stands to the bus at its back. */
    public enum Place {
        /** It is on no bus. */
        ALONE,
        PLUGGED,
        /** The others are made for other volts than it. */
        VOLTS,
        /** It has radio on it, which goes by a circuit of its own. */
        RADIO,
        /** The bus has as many boards as it can take. */
        FULL,
        /** It doesn't work by itself either. */
        BROKEN
    }

    /** One bus: what carries it, and what is on it. */
    public static final class Bus {
        private final LongOpenHashSet carriers;
        private final List<Long> boards;
        private final Map<Long, BusFitting> kinds;
        private final Map<Long, BoardBus.Fitting> fittings = new HashMap<>();
        private final BoardBus circuit;
        private final double volts;

        private Bus(ElectricalGrid grid, LongOpenHashSet carriers, double volts, List<Long> boards, List<BoardDesign> designs, Map<Long, BusFitting> kinds) {
            this.carriers = carriers;
            this.volts = volts;
            this.boards = boards;
            this.kinds = kinds;
            kinds.forEach((pos, kind) -> {
                BoardBus.Fitting f = kind.make();
                if (f instanceof NetworkPort port) {
                    port.attach(screws(grid, pos));
                }
                fittings.put(pos, f);
            });
            circuit = new BoardBus(volts, designs, kinds.keySet().stream().map(fittings::get).toList());
        }

        /** Where the cable of the network port at {@code pos} comes in. */
        @Nullable
        private static NetworkLineDevice screws(ElectricalGrid grid, long pos) {
            return grid.device(pos) instanceof NetworkLineDevice line ? line : null;
        }

        /** Whether its network ports have the screws that are there. */
        private boolean wired(ElectricalGrid grid) {
            return fittings.entrySet().stream().noneMatch(f -> f.getValue() instanceof NetworkPort port && port.line() != screws(grid, f.getKey()));
        }

        public BoardBus circuit() {
            return circuit;
        }

        public double volts() {
            return volts;
        }

        public int boards() {
            return boards.size();
        }

        public Collection<BoardBus.Fitting> fittings() {
            return fittings.values();
        }

        /** The home of its largest screen, or null. */
        @Nullable
        public BlockPos screen() {
            return kinds.entrySet().stream().filter(e -> e.getValue() instanceof BusFitting.Screen)
                .max(Comparator.comparingInt(e -> ((BusFitting.Screen) e.getValue()).across() * ((BusFitting.Screen) e.getValue()).down()))
                .map(e -> BlockPos.of(e.getKey())).orElse(null);
        }
    }

    private final ElectricalGrid grid;
    /** The bus each of its blocks belongs to: carriers, boards, and the homes of its machines. */
    private final Map<Long, Bus> byBlock = new HashMap<>();
    private final Set<Bus> buses = Collections.newSetFromMap(new IdentityHashMap<>());
    private final LongOpenHashSet touched = new LongOpenHashSet();
    /** Boards at the back of a bus that aren't on it, and why. */
    private final Map<Long, Place> left = new HashMap<>();
    private int quiet;

    Buses(ElectricalGrid grid) {
        this.grid = grid;
    }

    /** Something of a bus came, went or changed at {@code pos}. */
    public void touch(BlockPos pos) {
        touch(pos.asLong());
    }

    void touch(long pos) {
        touched.add(pos);
        quiet = SETTLE_TICKS;
    }

    /** The bus a block belongs to (one that carries it, a board or a machine's home), or null. */
    @Nullable
    public Bus at(BlockPos pos) {
        return byBlock.get(pos.asLong());
    }

    /** The machine of a bus whose home is {@code pos}, or null while it is on none. */
    @Nullable
    public BoardBus.Fitting fitting(BlockPos pos) {
        Bus b = at(pos);
        return b == null ? null : b.fittings.get(pos.asLong());
    }

    public Place place(BlockPos board) {
        Bus b = at(board);
        return b != null ? Place.PLUGGED : left.getOrDefault(board.asLong(), Place.ALONE);
    }

    /** Whether everything that was to be plugged together has been. */
    public boolean settled() {
        return touched.isEmpty();
    }

    /** Once a tick, before the networks start. Returns the boards whose devices are new. */
    List<Long> tick(Level level) {
        for (Bus b : buses) {
            for (int i = 0; i < b.boards.size(); i++) {
                BoardDevice d = b.circuit.devices().get(i);
                if (d.burnt() || grid.device(d.id()) != d) { // it burnt, or was mended, or has other copper now
                    if (!touched.contains(d.id())) { // (once: each touch puts the look at it off)
                        touch(d.id());
                    }
                    long carrier = b.carriers.isEmpty() ? d.id() : b.carriers.iterator().nextLong();
                    if (!touched.contains(carrier)) {
                        touch(carrier);
                    }
                    break;
                }
            }
        }
        if (touched.isEmpty() || --quiet > 0) {
            return List.of();
        }
        LongOpenHashSet work = new LongOpenHashSet(touched);
        touched.clear();
        return lookOver(level, work);
    }

    // ---- plugging together ------------------------------------------------------------

    /** What hangs together: carriers, and the blocks that work on them. */
    private record Tree(LongOpenHashSet carriers, List<Long> boards, TreeMap<Long, BusFitting> machines) {}

    private List<Long> lookOver(Level level, LongSet work) {
        List<Long> changed = new ArrayList<>();
        LongOpenHashSet done = new LongOpenHashSet();
        for (LongIterator it = work.iterator(); it.hasNext(); ) {
            long at = it.nextLong();
            if (!done.contains(at) && !lookOver(level, at, done, changed)) {
                touched.add(at);
                quiet = RETRY_TICKS;
            }
        }
        return changed;
    }

    /**
     * Plugs together what hangs together about {@code at}, with all that was on one bus with any of it. If some of that isn't
     * loaded it stays as it was, and this returns false. Adds the carriers it has seen to to {@code done}, and the boards
     * whose devices are new to {@code changed}.
     */
    private boolean lookOver(Level level, long at, LongSet done, List<Long> changed) {
        Set<Bus> old = Collections.newSetFromMap(new IdentityHashMap<>());
        List<Tree> trees = new ArrayList<>();
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue seeds = new LongArrayFIFOQueue();
        seeds.enqueue(at);
        for (Direction side : Direction.values()) {
            seeds.enqueue(BlockPos.offset(at, side));
        }
        while (!seeds.isEmpty()) {
            long seed = seeds.dequeueLong();
            Bus b = byBlock.get(seed);
            if (b != null && old.add(b)) {
                b.carriers.forEach(seeds::enqueue);
            }
            if (!seen.contains(seed)) {
                Tree t = explore(level, seed, seen);
                if (t == null) {
                    return false;
                }
                trees.add(t);
                t.carriers.forEach(seeds::enqueue);
            }
        }
        trees.forEach(t -> done.addAll(t.carriers));
        left.remove(at);
        Map<Tree, Bus> made = new IdentityHashMap<>();
        Map<Tree, Plan> plans = new IdentityHashMap<>();
        for (Tree t : trees) {
            Plan p = plan(t);
            plans.put(t, p);
            old.stream().filter(b -> p != null && !made.containsValue(b) && same(b, p)).findFirst().ifPresent(b -> made.put(t, b));
        }
        Set<Long> moving = new HashSet<>(); // (off one bus and on the next)
        plans.forEach((t, p) -> {
            if (p != null && !made.containsKey(t)) {
                moving.addAll(p.boards);
            }
        });
        for (Bus b : old) {
            b.carriers.forEach((long c) -> byBlock.remove(c, b));
            if (!made.containsValue(b)) {
                dissolve(b, moving, changed);
            }
        }
        for (Tree t : trees) {
            Plan p = plans.get(t);
            if (p == null) {
                continue;
            }
            Bus b = made.get(t);
            if (b == null) {
                try {
                    b = new Bus(grid, t.carriers, p.volts, p.boards, p.designs, t.machines);
                } catch (RuntimeException e) {
                    Voltaic.LOGGER.error("Boards at {} can't be put on one bus", BlockPos.of(p.boards.get(0)).toShortString(), e);
                    for (int i = 0; i < p.boards.size(); i++) {
                        left.put(p.boards.get(i), Place.BROKEN);
                        grid.replaceDevice(new BoardDevice(p.boards.get(i), p.designs.get(i), false));
                    }
                    changed.addAll(p.boards);
                    continue;
                }
                plugIn(b);
                changed.addAll(p.boards);
            } else {
                b.carriers.clear();
                b.carriers.addAll(t.carriers);
            }
            for (LongIterator c = b.carriers.iterator(); c.hasNext(); ) {
                byBlock.put(c.nextLong(), b);
            }
        }
        return true;
    }

    /** All that hangs together with the carrier at {@code seed}; empty if there is none, null if some of it isn't loaded. */
    @Nullable
    private static Tree explore(Level level, long seed, LongOpenHashSet seen) {
        Tree t = new Tree(new LongOpenHashSet(), new ArrayList<>(), new TreeMap<>());
        LongArrayFIFOQueue next = new LongArrayFIFOQueue();
        next.enqueue(seed);
        seen.add(seed);
        while (!next.isEmpty()) {
            BlockPos at = BlockPos.of(next.dequeueLong());
            if (!level.isLoaded(at)) {
                return null;
            }
            BlockState state = level.getBlockState(at);
            if (!(state.getBlock() instanceof BusBlock carrier) || !carrier.carriesBus() || t.carriers.size() >= MOST_CARRIERS) {
                continue;
            }
            t.carriers.add(at.asLong());
            for (Direction side : Direction.values()) {
                BlockPos beside = at.relative(side);
                if (!carrier.busAt(state, side)) {
                    continue;
                }
                if (!level.isLoaded(beside)) {
                    return null;
                }
                BlockState other = level.getBlockState(beside);
                if (!BusBlock.joined(state, side, other)) {
                    continue;
                }
                BusBlock block = (BusBlock) other.getBlock();
                if (block.carriesBus()) {
                    if (seen.add(beside.asLong())) {
                        next.enqueue(beside.asLong());
                    }
                    continue;
                }
                BusBlock.Fitted f = block.fitted(level, beside, other);
                if (f != null) {
                    t.machines.put(f.home().asLong(), f.kind());
                } else if (!t.boards.contains(beside.asLong())) {
                    t.boards.add(beside.asLong());
                }
            }
        }
        Collections.sort(t.boards);
        Set<BusFitting> ports = new HashSet<>();
        t.machines.values().removeIf(kind -> kind.alone() && !ports.add(kind));
        return t;
    }

    /** The boards that go on a bus, and its volts. */
    private record Plan(double volts, List<Long> boards, List<BoardDesign> designs, Map<Long, BusFitting> machines) {}

    /** What there is to plug together, or null if one circuit less would do. */
    @Nullable
    private Plan plan(Tree t) {
        Map<Long, Board> there = new TreeMap<>();
        for (long at : t.boards) {
            left.remove(at);
            if (!(grid.device(at) instanceof BoardDevice d) || d.design().parts().isEmpty() && d.design().pins().isEmpty()) {
                continue; // (its card hasn't been read yet: it says so when it is)
            }
            if (d.burnt() || !d.board().runnable()) {
                left.put(at, Place.BROKEN);
            } else if (Board.wantsCarrierBand(d.design())) {
                left.put(at, Place.RADIO);
            } else {
                there.put(at, d.board());
            }
        }
        double volts = BoardBus.volts(there.values().stream().map(Board::design).toList());
        List<Long> boards = new ArrayList<>();
        List<BoardDesign> designs = new ArrayList<>();
        there.forEach((at, board) -> {
            if (!BoardBus.fits(board, volts)) {
                left.put(at, Place.VOLTS);
            } else if (boards.size() >= BoardBus.MOST_BOARDS) {
                left.put(at, Place.FULL);
            } else {
                boards.add(at);
                designs.add(board.design());
            }
        });
        return boards.isEmpty() || boards.size() == 1 && t.machines.isEmpty() ? null : new Plan(volts, boards, designs, t.machines);
    }

    /** Whether bus {@code b} is what {@code p} asks for, and whole. */
    private boolean same(Bus b, Plan p) {
        if (b.volts != p.volts || !b.boards.equals(p.boards) || !b.kinds.equals(p.machines) || !b.wired(grid)) {
            return false;
        }
        for (int i = 0; i < p.boards.size(); i++) {
            BoardDevice d = b.circuit.devices().get(i);
            if (d.burnt() || grid.device(d.id()) != d) {
                return false;
            }
        }
        return true;
    }

    private void plugIn(Bus b) {
        for (int i = 0; i < b.boards.size(); i++) {
            grid.replaceDevice(b.circuit.device(b.boards.get(i), i));
            byBlock.put(b.boards.get(i), b);
        }
        b.circuit.joinRails(grid);
        b.kinds.keySet().forEach(at -> byBlock.put(at, b));
        buses.add(b);
    }

    /** Its boards are boards by themselves again, but for those that are {@code moving} to another at once. */
    private void dissolve(Bus b, Set<Long> moving, List<Long> changed) {
        b.circuit.leaveRails(grid);
        for (BoardDevice d : b.circuit.devices()) {
            byBlock.remove(d.id(), b);
            if (grid.device(d.id()) == d && !moving.contains(d.id())) {
                grid.replaceDevice(new BoardDevice(d.id(), d.design(), d.burnt()));
                changed.add(d.id());
            }
        }
        b.kinds.keySet().forEach(at -> byBlock.remove(at, b));
        buses.remove(b);
    }

    // ---- saving --------------------------------------------------------------------------

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        LongOpenHashSet open = new LongOpenHashSet(touched);
        for (Bus b : buses) {
            if (b.circuit.devices().stream().anyMatch(d -> grid.device(d.id()) != d)) {
                open.addAll(b.carriers); // (one of its boards has just been taken: it won't be this bus any more)
                continue;
            }
            CompoundTag t = new CompoundTag();
            t.putDouble("Volts", b.volts);
            t.putLongArray("Carriers", b.carriers.toLongArray());
            t.putLongArray("Boards", b.boards);
            ListTag machines = new ListTag();
            b.kinds.forEach((at, kind) -> {
                CompoundTag m = kind.save();
                m.putLong("At", at);
                machines.add(m);
            });
            t.put("Machines", machines);
            byte[] standing = b.circuit.standing();
            if (standing != null) {
                t.putByteArray("Standing", standing);
            }
            list.add(t);
        }
        tag.put("List", list);
        tag.putLongArray("Touched", open.toLongArray());
        return tag;
    }

    /** Plugs the saved buses together again, once the devices are in the grid. */
    void load(CompoundTag tag) {
        for (Tag each : tag.getList("List", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) each;
            LongOpenHashSet carriers = new LongOpenHashSet(t.getLongArray("Carriers"));
            try {
                List<Long> boards = new ArrayList<>();
                List<BoardDesign> designs = new ArrayList<>();
                for (long at : t.getLongArray("Boards")) {
                    boards.add(at);
                    designs.add(((BoardDevice) grid.device(at)).design());
                }
                Map<Long, BusFitting> machines = new TreeMap<>();
                for (Tag m : t.getList("Machines", Tag.TAG_COMPOUND)) {
                    machines.put(((CompoundTag) m).getLong("At"), BusFitting.load((CompoundTag) m));
                }
                Bus b = new Bus(grid, carriers, t.getDouble("Volts"), boards, designs, machines);
                if (t.contains("Standing") && !b.circuit.goOnFrom(t.getByteArray("Standing"))) {
                    Voltaic.LOGGER.warn("What is on the bus at {} isn't what it was: it starts afresh", BlockPos.of(boards.get(0)).toShortString());
                }
                plugIn(b);
                carriers.forEach((long c) -> byBlock.put(c, b));
            } catch (RuntimeException e) {
                Voltaic.LOGGER.error("A bus can't be put together as it was saved: {}", t, e);
                carriers.forEach((long c) -> touch(c));
            }
        }
        for (long at : tag.getLongArray("Touched")) {
            touch(at);
        }
    }
}
