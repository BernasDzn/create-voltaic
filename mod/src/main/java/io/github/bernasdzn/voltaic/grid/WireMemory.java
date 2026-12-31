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

import com.simibubi.create.api.contraption.transformable.MovedBlockTransformerRegistries;
import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.api.event.BlockEntityBehaviourEvent;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.api.schematic.nbt.SafeNbtWriterRegistry;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.magnet.MagnetFace;
import io.github.bernasdzn.voltaic.content.wire.WireSpoolItem;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * Lets the wires on a block travel with it in its block entity's data, so a Create
 * schematic (or a structure, or /clone) that copies the blocks copies the wiring too.
 *
 * <p>Wires live in the level's grid, not in the blocks, so normally a block's data says
 * nothing about them. This behaviour writes each wire on the block into its data, as the
 * terminal it leaves from and the offset and terminal of the block at its far end. When
 * the data is read into a block that is already in a level (a block placed with data:
 * a schematic printed, a structure placed, a clone), as opposed to one loaded with its
 * chunk, the grid strings those wires again once the blocks at both ends are there and
 * have their terminals. Both ends carry the wire; the second is a no-op.
 */
public final class WireMemory extends BlockEntityBehaviour {
    public static final BehaviourType<WireMemory> TYPE = new BehaviourType<>("voltaic_wires");
    static final String KEY = "VoltaicWires";
    static final String SETTINGS_KEY = "VoltaicSettings";
    /** Set beside the wires of a block that a structure brings into the world. */
    static final String FRESH_KEY = "VoltaicWiresNew";
    /** Ticks a fresh block goes on looking for the far ends of its wires, all of them loaded. */
    private static final int FRESH_TICKS = 200;

    /**
     * Wires read into a block outside a server level: a schematic's copy of the block,
     * which Create keeps in a level of its own to show and print it. They're written back
     * out as they came, so the printed block gets them.
     */
    private ListTag carried;
    /** A schematic's copy of the block's settings (see {@link DeviceSettings}). */
    private CompoundTag carriedSettings;
    /**
     * The carried wires are news to the grid: the block came with a structure that the world made, whose blocks are read
     * without a level as those of a saved chunk are (see {@link WiredProcessor}). They're strung once the block ticks.
     */
    private boolean fresh;
    private int waited;
    /** Copied settings for a block just printed, until its device is there to take them. */
    private CompoundTag settings;

    public WireMemory(SmartBlockEntity be) {
        super(be);
    }

    @Override
    public BehaviourType<?> getType() {
        return TYPE;
    }

    @Override
    public void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        if (clientPacket) {
            return;
        }
        if (!(getWorld() instanceof ServerLevel level)) {
            if (carried != null && !carried.isEmpty()) {
                tag.put(KEY, carried.copy());
            }
            if (carriedSettings != null) {
                tag.put(SETTINGS_KEY, carriedSettings.copy());
            }
            if (fresh) {
                tag.putBoolean(FRESH_KEY, true);
            }
            return;
        }
        if (fresh) {
            // saved before all its wires were up: the rest go up next time
            tag.putBoolean(FRESH_KEY, true);
            if (carried != null) {
                tag.put(KEY, carried.copy());
            }
            if (settings != null || carriedSettings != null) {
                tag.put(SETTINGS_KEY, (settings != null ? settings : carriedSettings).copy());
            }
            return;
        }
        BlockPos pos = getPos();
        ListTag list = new ListTag();
        List<CableLink> wires = new ArrayList<>(LevelGrid.get(level).cablesAt(pos));
        int up = wires.size();
        LevelGrid.get(level).pendingAt(pos, wires::add);
        if (wires.size() > up) {
            // saved while some wait for the far block to wake up: they go up when this one is loaded again
            tag.putBoolean(FRESH_KEY, true);
        }
        for (CableLink c : wires) {
            boolean here = c.a() == pos.asLong(); // a wire between two terminals of this block: from end A
            BlockPos far = here ? c.posB() : c.posA();
            CompoundTag w = new CompoundTag();
            w.putInt("Term", here ? c.termA() : c.termB());
            w.putInt("DX", far.getX() - pos.getX());
            w.putInt("DY", far.getY() - pos.getY());
            w.putInt("DZ", far.getZ() - pos.getZ());
            // where the far end really is: a block carried off by a contraption follows it there
            w.putInt("FX", far.getX());
            w.putInt("FY", far.getY());
            w.putInt("FZ", far.getZ());
            w.putInt("FarTerm", here ? c.termB() : c.termA());
            w.putString("Gauge", c.gauge().name());
            w.putDouble("Length", c.length());
            w.putBoolean("Busbar", c.busbar());
            list.add(w);
        }
        if (!list.isEmpty()) {
            tag.put(KEY, list);
        }
        CompoundTag set = settings != null ? settings : DeviceSettings.save(LevelGrid.get(level).device(pos));
        if (set != null) {
            tag.put(SETTINGS_KEY, set);
        }
    }

    @Override
    public void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        // a block loaded with its chunk has no level yet: its wires are in the grid already
        if (clientPacket) {
            return;
        }
        if (tag.contains(SETTINGS_KEY)) {
            CompoundTag set = tag.getCompound(SETTINGS_KEY).copy();
            if (getWorld() instanceof ServerLevel) {
                settings = set;
            } else {
                carriedSettings = set; // like the wires below: with its chunk, the grid knows better
            }
        }
        fresh = tag.getBoolean(FRESH_KEY) && !(getWorld() instanceof ServerLevel);
        if (!tag.contains(KEY)) {
            return;
        }
        if (!(getWorld() instanceof ServerLevel level)) {
            // a schematic's copy (or a block loaded with its chunk, whose wires are already
            // in the grid and which never writes these back: it's in a server level by then)
            carried = tag.getList(KEY, Tag.TAG_COMPOUND).copy();
            return;
        }
        BlockPos pos = getPos();
        LevelGrid grid = LevelGrid.get(level);
        for (Tag t : tag.getList(KEY, Tag.TAG_COMPOUND)) {
            CompoundTag w = (CompoundTag) t;
            try {
                BlockPos far = pos.offset(w.getInt("DX"), w.getInt("DY"), w.getInt("DZ"));
                int farTerm = w.getInt("FarTerm");
                Wire.Gauge gauge = Wire.Gauge.valueOf(w.getString("Gauge"));
                double length = w.getDouble("Length");
                if (blockEntity instanceof MagnetFace && w.contains("FX") && !hasTerminal(level, far, farTerm)) {
                    // a magnet put down by a contraption: its wires stay on the blocks they went to
                    BlockPos fixed = new BlockPos(w.getInt("FX"), w.getInt("FY"), w.getInt("FZ"));
                    double span = span(level, pos, w.getInt("Term"), fixed, farTerm);
                    if (hasTerminal(level, fixed, farTerm) && span <= WireSpoolItem.MAX_SPAN) {
                        far = fixed;
                        length = span;
                    } else {
                        // out of reach, or the far end is gone: the copper comes back at the magnet
                        Block.popResource(level, pos, new ItemStack(VoltaicItems.spool(gauge),
                            VoltaicItems.spoolsFor(length)));
                        continue;
                    }
                }
                grid.restoreWire(pos, w.getInt("Term"), far, farTerm, gauge, length, w.getBoolean("Busbar"));
            } catch (IllegalArgumentException e) {
                Voltaic.LOGGER.warn("Ignoring a copied wire that can't be read: {}", w);
            }
        }
    }

    private static boolean hasTerminal(ServerLevel level, BlockPos at, int terminal) {
        BlockState state = level.getBlockState(at);
        return state.getBlock() instanceof ElectricalBlock eb && terminal >= 0
            && terminal < eb.terminalCount(level, at, state) && eb.hasTerminal(level, at, state, terminal);
    }

    /** Length of wire between a terminal of the block at {@code a} and one of the block at {@code b}. */
    private static double span(ServerLevel level, BlockPos a, int termA, BlockPos b, int termB) {
        BlockState sa = level.getBlockState(a), sb = level.getBlockState(b);
        Vec3 pa = Vec3.atLowerCornerOf(a).add(((ElectricalBlock) sa.getBlock()).terminalAnchor(level, a, sa, termA));
        Vec3 pb = Vec3.atLowerCornerOf(b).add(((ElectricalBlock) sb.getBlock()).terminalAnchor(level, b, sb, termB));
        return WireSpoolItem.cableLength(pa, pb);
    }

    /** Puts copied settings on the device once it is there. */
    @Override
    public void tick() {
        super.tick();
        if (!(getWorld() instanceof ServerLevel level)) {
            return;
        }
        if (fresh) {
            moveIn(level);
        }
        if (settings == null) {
            return;
        }
        if (LevelGrid.get(level).device(getPos()) != null) {
            CompoundTag set = settings;
            settings = null;
            DeviceSettings.apply(LevelGrid.get(level), getPos(), set);
        }
    }

    /** Whether wires that came with the block still have to go up. */
    public boolean isMovingIn() {
        return fresh;
    }

    /** Strings the wires of a block that the world has just made, whenever the blocks at their far ends are loaded. */
    private void moveIn(ServerLevel level) {
        if (carriedSettings != null) {
            settings = carriedSettings;
            carriedSettings = null;
        }
        if (waited++ % 10 != 0) {
            return;
        }
        LevelGrid grid = LevelGrid.get(level);
        BlockPos pos = getPos();
        boolean all = true, near = true;
        for (Tag t : carried == null ? new ListTag() : carried) {
            CompoundTag w = (CompoundTag) t;
            BlockPos far = pos.offset(w.getInt("DX"), w.getInt("DY"), w.getInt("DZ"));
            if (!level.isLoaded(far)) {
                all = near = false;
            } else if (grid.findCable(pos, w.getInt("Term"), far, w.getInt("FarTerm")) == null) {
                all = false;
                try {
                    grid.restoreWire(pos, w.getInt("Term"), far, w.getInt("FarTerm"), Wire.Gauge.valueOf(w.getString("Gauge")),
                        w.getDouble("Length"), w.getBoolean("Busbar"));
                } catch (IllegalArgumentException e) {
                    Voltaic.LOGGER.warn("Ignoring a structure's wire that can't be read: {}", w);
                }
            }
        }
        if (!near) {
            waited = 1; // the others are for later
        }
        if (all || waited > FRESH_TICKS) {
            fresh = false;
            carried = null;
            blockEntity.setChanged();
        }
    }

    /**
     * Turns and mirrors the carried wires' offsets with their block, when a schematic is
     * placed rotated or mirrored (or a contraption turns about the vertical).
     */
    void transform(StructureTransform t) {
        if (carried == null || t.rotationAxis != null && t.rotationAxis != net.minecraft.core.Direction.Axis.Y) {
            return;
        }
        Mirror mirror = t.mirror == null ? Mirror.NONE : t.mirror;
        Rotation rotation = t.rotation == null ? Rotation.NONE : t.rotation;
        turn(carried, mirror, rotation);
    }

    /** Turns a list of copied wires with the blocks they are on. */
    static void turn(ListTag wires, Mirror mirror, Rotation rotation) {
        for (Tag tag : wires) {
            CompoundTag w = (CompoundTag) tag;
            BlockPos d = StructureTemplate.transform(new BlockPos(w.getInt("DX"), w.getInt("DY"), w.getInt("DZ")),
                mirror, rotation, BlockPos.ZERO);
            w.putInt("DX", d.getX());
            w.putInt("DY", d.getY());
            w.putInt("DZ", d.getZ());
        }
    }

    /** Wires are safe to copy: a schematicannon prints them even in survival. */
    @Override
    public boolean isSafeNBT() {
        return true;
    }

    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        write(tag, registries, false);
    }

    // ---- attaching ---------------------------------------------------------------------

    private static List<BlockEntityType<?>> types;

    /** Every Voltaic block entity type, read once from {@link VoltaicBlockEntityTypes}. */
    private static List<BlockEntityType<?>> types() {
        if (types == null) {
            List<BlockEntityType<?>> list = new ArrayList<>();
            for (Field f : VoltaicBlockEntityTypes.class.getFields()) {
                if (Modifier.isStatic(f.getModifiers()) && BlockEntityEntry.class.isAssignableFrom(f.getType())) {
                    try {
                        list.add(((BlockEntityEntry<?>) f.get(null)).get());
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException(e);
                    }
                }
            }
            types = list;
        }
        return types;
    }

    // ---- schematics -----------------------------------------------------------------------

    /**
     * Block entities whose data a schematicannon (or the creative print) must not copy:
     * those holding items or stored energy, which would be duplicated. They still get their
     * wires, which {@link #writeSafe} hands over. Every other Voltaic block is copied whole,
     * with its settings (a creative supply's voltage, a switch's position, a board's card).
     */
    private static boolean holdsGoods(BlockEntityType<?> type) {
        return type == VoltaicBlockEntityTypes.BATTERY.get() || type == VoltaicBlockEntityTypes.CAPACITOR_BANK.get()
            || type == VoltaicBlockEntityTypes.CARD_FRAME.get() || type == VoltaicBlockEntityTypes.DRAFTING_TABLE.get()
            || type == VoltaicBlockEntityTypes.ARC_FURNACE.get()
            || type == VoltaicBlockEntityTypes.TAPE_TRANSMITTER.get() || type == VoltaicBlockEntityTypes.MORSE_REGISTER.get()
            || type == VoltaicBlockEntityTypes.TAPE_RECORDER.get()
            || type == VoltaicBlockEntityTypes.CNC_ROUTER.get() || type == VoltaicBlockEntityTypes.UV_EXPOSURE_UNIT.get()
            || type == VoltaicBlockEntityTypes.ASSEMBLY_BENCH.get()
            || type == VoltaicBlockEntityTypes.TEST_FIXTURE.get();
    }

    @EventBusSubscriber(modid = Voltaic.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Schematics {
        private Schematics() {}

        /** Create prints a block entity's data only through a safe writer: register ours. */
        @SubscribeEvent
        public static void onSetup(FMLCommonSetupEvent event) {
            event.enqueueWork(() -> {
                for (BlockEntityType<?> type : types()) {
                    MovedBlockTransformerRegistries.BLOCK_ENTITY_TRANSFORMERS.register(type, (be, transform) -> {
                        if (be instanceof SmartBlockEntity sbe && sbe.getBehaviour(TYPE) instanceof WireMemory m) {
                            m.transform(transform);
                        }
                        if (be instanceof TransformableBlockEntity t) {
                            t.transform(be, transform);
                        }
                    });
                    if (!holdsGoods(type)) {
                        SafeNbtWriterRegistry.REGISTRY.register(type,
                            (be, tag, registries) -> {
                                tag.merge(be.saveWithoutMetadata(registries));
                                tag.remove("Held"); // what a magnet has picked up stays with it
                            });
                    }
                }
            });
        }
    }

    @EventBusSubscriber(modid = Voltaic.MOD_ID)
    public static final class Attach {
        private Attach() {}

        /** Gives every Voltaic electrical block entity a wire memory. */
        @SubscribeEvent
        public static void onBehaviours(BlockEntityBehaviourEvent event) {
            for (BlockEntityType<?> type : types()) {
                attach(event, type);
            }
        }

        @SuppressWarnings("unchecked")
        private static <T extends SmartBlockEntity> void attach(BlockEntityBehaviourEvent event, BlockEntityType<?> type) {
            event.forType((BlockEntityType<T>) type, be -> {
                if (be.getBlockState().getBlock() instanceof ElectricalBlock && be.getBehaviour(TYPE) == null) {
                    event.attach(new WireMemory(be));
                }
            });
        }
    }
}
