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

import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour.TransportedResult;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.VoltaicRecipeTypes;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.ElectromagnetDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.FaceMagnetDevice;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;

/**
 * What a magnet block does in the world, each tick, from the field its device reports. Shared by
 * the {@link ElectromagnetBlockEntity} and the {@link LiftingMagnetBlockEntity}; the device
 * specific readings sit behind {@link FaceMagnetDevice}.
 * <ul>
 *   <li>It watches the block at its face, which sets the iron load of the magnetic circuit (the
 *   gap to it and how much of it is iron), and tells a falling block it holds not to fall.</li>
 *   <li>Loose things in front of the face are pulled in with the force a small body of soft iron
 *   would feel in the fringing field ({@link ElectromagnetDevice#liftRatio}); items that reach
 *   the face stick to it, in nine slots a funnel or arm can empty.</li>
 *   <li>Items riding a belt or lying on a depot at the face are lifted off it, or, if they are a
 *   weakly magnetic ore, have their magnetic mineral separated out
 *   ({@link #processTransported}).</li>
 *   <li>What it carries is let go when the field is too weak to hold it.</li>
 * </ul>
 *
 * @param <D> the magnet's solver device
 */
public abstract class AbstractMagnetBlockEntity<D extends Device & FaceMagnetDevice> extends SmartBlockEntity
    implements MagnetFace {
    private final ReadingNews news = new ReadingNews(this, 10);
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

    private final Class<D> deviceClass;
    private boolean heldDirty;
    private boolean keepWires;
    private double loadGap = Double.NaN;
    private double loadFill = Double.NaN;
    protected boolean holds;
    private int loadAge = SETTLE_TICKS;

    // what the goggles show (server figures, sent to the client)
    protected float temperature = (float) 20;
    protected float faceField;
    protected float pull;
    protected boolean hasLoad;
    protected boolean burnt;

    protected AbstractMagnetBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, Class<D> deviceClass) {
        super(type, pos, state);
        this.deviceClass = deviceClass;
    }

    /** At its pole face, tesla. */
    public double field() {
        return faceField;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        ensureDevice();
    }

    /** Makes sure the magnet has its grid device (server only); a subclass may restore state into a new one. */
    protected void ensureDevice() {
        GridBlockEntityHelper.ensureDevice(this);
    }

    @Override
    public Direction facing() {
        return getBlockState().getValue(BlockStateProperties.FACING);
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

    /** How many items the magnet holds at its face. */
    protected int heldCount() {
        int count = 0;
        for (int i = 0; i < SLOTS; i++) {
            count += held.getStackInSlot(i).getCount();
        }
        return count;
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
        Device raw = GridBlockEntityHelper.device(this);
        if (!deviceClass.isInstance(raw)) {
            return;
        }
        D magnet = deviceClass.cast(raw);
        temperature = (float) magnet.temperature();
        faceField = (float) magnet.faceField();
        pull = (float) magnet.loadForce();
        burnt = magnet.isBurnt();
        readDevice(magnet);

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
        if (heldDirty || news.due()) {
            heldDirty = false;
            sendData();
        }
    }

    /**
     * Called each tick on the server, after the common readings, with the solved device: copy the
     * device-specific figures and bring the block state (burnt, magnetised) up to date.
     */
    protected abstract void readDevice(D device);

    /** Sets the iron load of the magnetic circuit from the block at the face, and whether it is held. */
    private void updateLoad(D magnet) {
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
     * face: iron that the field lifts at that distance is taken into the held slots; anything
     * else that is a weakly magnetic ore has its magnetic mineral separated out
     * ({@link #separate}).
     */
    protected TransportedResult processTransported(TransportedItemStack t, double z) {
        double fraction = Ferrous.fraction(t.stack);
        double field = faceField;
        if (fraction <= 0) {
            return separate(t, z);
        }
        if (z < 0 || ElectromagnetDevice.liftRatio(field, z, fraction) < holdRatio(facing())) {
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

    /**
     * Magnetic separation of an ore stack {@code z} metres in front of the face. For each output
     * of the matching {@code voltaic:magnetic_separation} recipe the pull on that mineral over its
     * weight ({@link ElectromagnetDevice#weakLiftRatio}) gives a capture share that rises from 0 at
     * half the weight to 1 at one and a half times it; each item of the stack then yields the
     * output with probability chance &times; capture, straight into the held slots. The stack stays
     * on the belt, marked {@code voltaic:magnetically_separated} so it is only passed once. With
     * no room in the held slots nothing is rolled and the stack waits.
     */
    private TransportedResult separate(TransportedItemStack t, double z) {
        if (z < 0 || faceField <= MIN_FIELD || t.stack.isEmpty()
            || t.stack.has(VoltaicDataComponents.MAGNETICALLY_SEPARATED.get())) {
            return TransportedResult.doNothing();
        }
        var recipe = level.getRecipeManager().getRecipeFor(
            VoltaicRecipeTypes.MAGNETIC_SEPARATION.<SingleRecipeInput, MagneticSeparationRecipe>getType(),
            new SingleRecipeInput(t.stack), level);
        if (recipe.isEmpty()) {
            return TransportedResult.doNothing();
        }
        var random = level.getRandom();
        int count = t.stack.getCount();
        for (MagneticSeparationRecipe.Output out : recipe.get().value().outputs()) {
            if (!ItemHandlerHelper.insertItem(held, out.item().copyWithCount(1), true).isEmpty()) {
                return TransportedResult.doNothing();
            }
        }
        boolean reached = false;
        for (MagneticSeparationRecipe.Output out : recipe.get().value().outputs()) {
            double ratio = ElectromagnetDevice.weakLiftRatio(faceField, z, out.susceptibility(), out.density());
            double p = out.chance() * Math.max(0, Math.min(1, ratio - 0.5));
            if (p <= 0) {
                continue;
            }
            reached = true;
            for (int i = 0; i < count; i++) {
                if (random.nextDouble() < p
                    && !ItemHandlerHelper.insertItem(held, out.item().copy(), false).isEmpty()) {
                    break;
                }
            }
        }
        if (!reached) {
            // too weak or too far to pull any of it out: the ore passes untouched and can be tried again
            return TransportedResult.doNothing();
        }
        TransportedItemStack marked = t.copy();
        marked.stack = t.stack.copy();
        marked.stack.set(VoltaicDataComponents.MAGNETICALLY_SEPARATED.get(), net.minecraft.util.Unit.INSTANCE);
        return TransportedResult.convertTo(marked);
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
            temperature = tag.getFloat("Temperature");
            faceField = tag.getFloat("Field");
            pull = tag.getFloat("Pull");
            holds = tag.getBoolean("Holds");
            hasLoad = tag.getBoolean("HasLoad");
            burnt = tag.getBoolean("Burnt");
        }
    }
}
