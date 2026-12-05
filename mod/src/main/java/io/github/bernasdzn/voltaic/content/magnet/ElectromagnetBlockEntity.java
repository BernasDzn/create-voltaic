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
package io.github.bernasdzn.voltaic.content.magnet;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour.TransportedResult;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.Readout;
import io.github.bernasdzn.voltaic.solver.grid.device.ElectromagnetDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;

/**
 * What an {@link ElectromagnetBlock} does in the world, each tick, from the field its device
 * reports:
 * <ul>
 *   <li>It watches the block at its face, which sets the iron load of the magnetic circuit (the
 *   gap to it and how much of it is iron), and tells a falling block it holds not to fall.</li>
 *   <li>Loose things in front of the face are pulled in with the force a small body of soft iron
 *   would feel in the fringing field ({@link ElectromagnetDevice#liftRatio}); items that reach
 *   the face stick to it, in nine slots a funnel or arm can empty.</li>
 *   <li>Items riding a belt or lying on a depot at the face are lifted off it
 *   ({@link #processTransported}).</li>
 *   <li>What it carries is let go when the field is too weak to hold it.</li>
 * </ul>
 */
public class ElectromagnetBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout, MagnetFace {
    /** Held stacks, laid out 3 by 3 on the pole face. */
    public static final int SLOTS = 9;
    /** Field at the face below which the magnet does nothing at all, tesla. */
    private static final double MIN_FIELD = 1e-3;
    /** How far from the face, along its axis, a held item sits, metres. */
    private static final double HOLD_Z = 0.05;
    /** How far in front of the face things are pulled from, blocks. */
    private static final double REACH = 1.25;
    /** Half the height of an item lying on a surface, metres. */
    private static final double ITEM_HALF_HEIGHT = 0.0625;
    /** Fastest a pulled body is allowed to go, blocks per tick. */
    private static final double MAX_SPEED = 1.0;

    private static final EquipmentSlot[] CARRIED = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
        EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
    /** Ticks a new load at the face is given before the solved pull decides whether it is held. */
    private static final int SETTLE_TICKS = 3;

    private static final double PLAYER_MASS = 70;
    private static final double WATER_DENSITY = 1000;

    private final ItemStackHandler held = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            heldDirty = true;
        }
    };
    private final IItemHandler extractOnly = new IItemHandler() {
        @Override
        public int getSlots() {
            return held.getSlots();
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return held.getStackInSlot(slot);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            return held.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return held.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return false;
        }
    };

    private boolean heldDirty;
    private boolean keepWires;
    private double loadGap = Double.NaN;
    private double loadFill = Double.NaN;
    private boolean holds;
    private int loadAge = SETTLE_TICKS;

    // what the goggles show (server figures, sent to the client)
    private float voltage;
    private float current;
    private float temperature = (float) ElectromagnetDevice.AMBIENT;
    private float faceField;
    private float pull;
    private boolean hasLoad;
    private boolean burnt;

    public ElectromagnetBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
    }

    @Override
    public Direction facing() {
        return getBlockState().getValue(ElectromagnetBlock.FACING);
    }

    @Override
    public boolean holdsBlockInFront() {
        return holds;
    }

    /** The held stacks, for the renderer. */
    public ItemStackHandler heldItems() {
        return held;
    }

    /** The held stacks as automation sees them: things can be taken out, never put in. */
    public IItemHandler extractOnly() {
        return extractOnly;
    }

    /** Keeps the wires on the grid when this block entity is removed: a contraption is carrying the block. */
    void keepWiresOnRemoval() {
        keepWires = true;
    }

    /** Drops everything the magnet holds at its face. */
    void dropHeld() {
        for (int i = 0; i < SLOTS; i++) {
            drop(i);
        }
    }

    // ---- the face ----------------------------------------------------------------------

    /** Centre of the pole face, in the world. */
    private Vec3 faceCentre() {
        return Vec3.atCenterOf(worldPosition).relative(facing(), 0.5);
    }

    /**
     * Pull over weight at which iron is held against the face: it must beat the weight of a
     * hanging load, twice that on a vertical face (the pull must also win over friction), and
     * anything at all on a face that points up.
     */
    public static double holdRatio(Direction facing) {
        return switch (facing) {
            case DOWN -> 1;
            case UP -> 0;
            default -> 2;
        };
    }

    /** Whether the field at the face holds iron with {@code fraction} of soft iron against the face. */
    private boolean canHold(double fraction, double field) {
        return fraction > 0 && field > MIN_FIELD
            && ElectromagnetDevice.liftRatio(field, HOLD_Z, fraction) >= holdRatio(facing());
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) {
            return;
        }
        if (!(GridBlockEntityHelper.device(this) instanceof ElectromagnetDevice magnet)) {
            return;
        }
        voltage = (float) magnet.voltage();
        current = (float) magnet.current();
        temperature = (float) magnet.temperature();
        faceField = (float) magnet.faceField();
        pull = (float) magnet.loadForce();
        burnt = magnet.isBurnt();
        BlockState state = getBlockState();
        if (state.getValue(ElectromagnetBlock.BURNT) != burnt) {
            level.setBlock(worldPosition, state.setValue(ElectromagnetBlock.BURNT, burnt), Block.UPDATE_ALL);
        }

        updateLoad(magnet);
        double field = magnet.faceField();
        if (field > MIN_FIELD) {
            pullEntities(field);
            pullFromBelt(field);
        }
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = held.getStackInSlot(i);
            if (!stack.isEmpty() && !canHold(Ferrous.fraction(stack), field)) {
                drop(i);
            }
        }
        if (heldDirty || level.getGameTime() % 10 == 0) {
            heldDirty = false;
            sendData();
        }
    }

    /** Sets the iron load of the magnetic circuit from the block at the face, and whether it is held. */
    private void updateLoad(ElectromagnetDevice magnet) {
        Direction facing = facing();
        BlockPos front = worldPosition.relative(facing);
        BlockState frontState = level.getBlockState(front);
        double fraction = Ferrous.fraction(frontState);
        double gap = 0;
        double mass = 0;
        if (fraction > 0) {
            VoxelShape shape = shapeAt(frontState, front);
            if (shape.isEmpty()) {
                fraction = 0;
            } else {
                gap = gapTo(shape);
                double[] volume = {0};
                shape.forAllBoxes((x1, y1, z1, x2, y2, z2) -> volume[0] += (x2 - x1) * (y2 - y1) * (z2 - z1));
                mass = ElectromagnetDevice.IRON_DENSITY * fraction * volume[0];
            }
        }
        double fill = fraction;
        if (gap != loadGap || fill != loadFill) {
            loadAge = 0;
            loadGap = gap;
            loadFill = fill;
            magnet.setLoad(gap, fill);
        }
        hasLoad = fill > 0;
        // a block that has only just come to the face has not been through a solver step yet:
        // while it settles the magnet is taken to hold it if it is energised (an anvil put under a
        // live magnet is caught before its fall begins)
        boolean now = hasLoad && (loadAge < SETTLE_TICKS ? magnet.faceField() > MIN_FIELD : magnet.holdsLoad(mass));
        loadAge = Math.min(loadAge + 1, SETTLE_TICKS);
        if (holds && !now) {
            // let go: a sand, gravel or anvil block there falls
            level.scheduleTick(front, frontState.getBlock(), 2);
        }
        holds = now;
    }

    /** The solid shape of the block at {@code at}: its collision box, or its outline for a rail, which has none. */
    private VoxelShape shapeAt(BlockState state, BlockPos at) {
        VoxelShape shape = state.getCollisionShape(level, at);
        return shape.isEmpty() ? state.getShape(level, at) : shape;
    }

    /** Distance, metres, from the pole face plane to the nearest point of {@code shape}, a shape in the block in front. */
    private double gapTo(VoxelShape shape) {
        Direction facing = facing();
        Direction.Axis axis = facing.getAxis();
        return facing.getAxisDirection() == Direction.AxisDirection.POSITIVE
            ? shape.min(axis) : 1 - shape.max(axis);
    }

    // ---- loose bodies in front of the face ---------------------------------------------

    private void pullEntities(double field) {
        Direction facing = facing();
        AABB zone = new AABB(worldPosition.relative(facing)).expandTowards(facing.getStepX() * (REACH - 1),
            facing.getStepY() * (REACH - 1), facing.getStepZ() * (REACH - 1));
        Vec3 centre = faceCentre();
        Vec3 axis = Vec3.atLowerCornerOf(facing.getNormal());
        for (Entity entity : level.getEntities((Entity) null, zone, e -> !e.isRemoved() && !e.isSpectator())) {
            double fraction = ironFraction(entity);
            if (fraction <= 0) {
                continue;
            }
            Vec3 rel = entity.getBoundingBox().getCenter().subtract(centre);
            double z = rel.dot(axis);
            double r = rel.subtract(axis.scale(z)).length();
            if (z < 0) {
                continue;
            }
            if (entity instanceof ItemEntity item && z <= 0.3 && r <= 0.35 && canHold(fraction, field)) {
                absorb(item);
                if (item.isRemoved()) {
                    continue;
                }
            }
            double g = entity.getGravity();
            Vec3 toFace = rel.scale(-1);
            if (g <= 0 || toFace.lengthSqr() < 1e-8) {
                continue;
            }
            double ratio = ElectromagnetDevice.liftRatio(field, Math.sqrt(z * z + r * r), fraction);
            Vec3 v = entity.getDeltaMovement().add(toFace.normalize().scale(ratio * g));
            if (v.length() > MAX_SPEED) {
                v = v.normalize().scale(MAX_SPEED);
            }
            entity.setDeltaMovement(v);
            if (entity instanceof Player) {
                entity.hurtMarked = true;
            }
        }
    }

    /** Takes as much of {@code item} into the held slots as fits. */
    private void absorb(ItemEntity item) {
        ItemStack rest = ItemHandlerHelper.insertItem(held, item.getItem(), false);
        if (rest.isEmpty()) {
            item.discard();
        } else {
            item.setItem(rest);
        }
    }

    /** Share of {@code entity}'s mass that is soft iron, 0 to 1. */
    static double ironFraction(Entity entity) {
        if (entity instanceof ItemEntity item) {
            return Ferrous.fraction(item.getItem());
        }
        EntityType<?> type = entity.getType();
        if (type.is(Ferrous.ENTITIES)) {
            return 1;
        }
        if (entity instanceof FallingBlockEntity falling) {
            return Math.min(1, Ferrous.fraction(falling.getBlockState()) / 0.5);
        }
        if (entity instanceof LivingEntity living) {
            double body = living instanceof Player ? PLAYER_MASS
                : living.getBoundingBox().getXsize() * living.getBoundingBox().getYsize()
                    * living.getBoundingBox().getZsize() * WATER_DENSITY;
            double plates = 0;
            double iron = 0;
            for (EquipmentSlot slot : CARRIED) {
                double mass = plateMass(slot);
                plates += mass;
                iron += mass * Ferrous.fraction(living.getItemBySlot(slot));
            }
            return iron / (body + plates);
        }
        return 0;
    }

    /** Mass of the armour piece or tool in an equipment slot, kg. */
    private static double plateMass(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD, FEET -> 2.5;
            case CHEST -> 8;
            case LEGS -> 6;
            default -> 1.5;
        };
    }

    // ---- belts and depots --------------------------------------------------------------

    private void pullFromBelt(double field) {
        Direction facing = facing();
        TransportedItemStackHandlerBehaviour behaviour = BlockEntityBehaviour.get(level,
            worldPosition.relative(facing), TransportedItemStackHandlerBehaviour.TYPE);
        if (behaviour == null) {
            return;
        }
        Vec3 centre = faceCentre();
        Vec3 axis = Vec3.atLowerCornerOf(facing.getNormal());
        behaviour.handleCenteredProcessingOnAllItems(0.5f, t -> {
            double z = behaviour.getWorldPositionOf(t).subtract(centre).dot(axis);
            // a depot or belt reports the middle of its block for the item, which lies on the
            // block's surface: the nearer of the two is the distance the field acts over
            BlockPos front = worldPosition.relative(facing);
            VoxelShape shape = shapeAt(level.getBlockState(front), front);
            if (!shape.isEmpty()) {
                z = Math.min(z, gapTo(shape) + ITEM_HALF_HEIGHT);
            }
            return processTransported(t, z);
        });
    }

    /**
     * Called for each stack on a belt or depot at the face, {@code z} metres in front of the pole
     * face: iron that the field lifts at that distance is taken into the held slots. A place to
     * hang magnetic separation on.
     */
    protected TransportedResult processTransported(TransportedItemStack t, double z) {
        double fraction = Ferrous.fraction(t.stack);
        double field = faceField;
        if (fraction <= 0 || z < 0
            || ElectromagnetDevice.liftRatio(field, z, fraction) < holdRatio(facing())) {
            return TransportedResult.doNothing();
        }
        ItemStack rest = ItemHandlerHelper.insertItem(held, t.stack, false);
        if (rest.isEmpty()) {
            return TransportedResult.removeItem();
        }
        if (rest.getCount() == t.stack.getCount()) {
            return TransportedResult.doNothing();
        }
        TransportedItemStack left = t.copy();
        left.stack = rest;
        return TransportedResult.convertTo(left);
    }

    // ---- letting go --------------------------------------------------------------------

    /** Drops slot {@code slot} at the face with no speed. */
    private void drop(int slot) {
        ItemStack stack = held.extractItem(slot, held.getStackInSlot(slot).getCount(), false);
        if (stack.isEmpty() || level == null) {
            return;
        }
        Vec3 at = faceCentre().relative(facing(), 0.15);
        ItemEntity entity = new ItemEntity(level, at.x, at.y - 0.125, at.z, stack, 0, 0, 0);
        entity.setDefaultPickUpDelay();
        level.addFreshEntity(entity);
    }

    // ---- lifecycle and sync -------------------------------------------------------------

    @Override
    public void remove() {
        super.remove();
        if (keepWires) {
            GridBlockEntityHelper.removeDeviceKeepingWires(this);
        } else {
            GridBlockEntityHelper.removeDevice(this);
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("Held", held.serializeNBT(registries));
        if (clientPacket) {
            tag.putFloat("Voltage", voltage);
            tag.putFloat("Current", current);
            tag.putFloat("Temperature", temperature);
            tag.putFloat("Field", faceField);
            tag.putFloat("Pull", pull);
            tag.putBoolean("Holds", holds);
            tag.putBoolean("HasLoad", hasLoad);
            tag.putBoolean("Burnt", burnt);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (tag.contains("Held")) {
            held.deserializeNBT(registries, tag.getCompound("Held"));
        }
        if (clientPacket) {
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
            temperature = tag.getFloat("Temperature");
            faceField = tag.getFloat("Field");
            pull = tag.getFloat("Pull");
            holds = tag.getBoolean("Holds");
            hasLoad = tag.getBoolean("HasLoad");
            burnt = tag.getBoolean("Burnt");
        }
    }

    // ---- goggles ------------------------------------------------------------------------

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.electromagnet")));
        Units.addElectricalLines(tooltip, voltage, current);
        if (burnt) {
            tooltip.add(line(Component.translatable("voltaic.goggles.magnet_burnt"), ChatFormatting.RED));
            return true;
        }
        tooltip.add(line(Component.translatable("voltaic.goggles.magnet_temperature",
            String.format(Locale.ROOT, "%.0f", temperature)),
            temperature > 150 ? ChatFormatting.RED : ChatFormatting.GRAY));
        tooltip.add(line(Component.translatable("voltaic.goggles.magnet_field",
            String.format(Locale.ROOT, "%.0f", faceField * 1000)), ChatFormatting.AQUA));
        if (hasLoad) {
            tooltip.add(line(Component.translatable(holds ? "voltaic.goggles.magnet_holds" : "voltaic.goggles.magnet_pulls",
                String.format(Locale.ROOT, "%.1f", pull / 1000)), holds ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        }
        int count = 0;
        for (int i = 0; i < SLOTS; i++) {
            count += held.getStackInSlot(i).getCount();
        }
        if (count > 0) {
            tooltip.add(line(Component.translatable("voltaic.goggles.magnet_items", count), ChatFormatting.GRAY));
        }
        return true;
    }

    private static Component line(Component text, ChatFormatting colour) {
        return Component.literal("     ").append(text.copy().withStyle(colour));
    }

    @Override
    public float readoutVoltage() {
        return voltage;
    }

    @Override
    public float readoutCurrent() {
        return current;
    }
}
