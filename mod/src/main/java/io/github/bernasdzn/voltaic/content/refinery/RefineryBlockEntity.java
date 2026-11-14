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
package io.github.bernasdzn.voltaic.content.refinery;

import io.github.bernasdzn.voltaic.grid.Readout;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.util.Facing;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

public class RefineryBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    /** Electricity to refine one crushed ore: four seconds at the rated 5 kW. */
    public static final double JOULES_PER_ORE = 20_000;
    public static final int OUTPUT_SLOTS = 4;
    /** Ticks the cathode rack takes to lift out, hang, and lower back. */
    public static final int LIFT_TICKS = 40;

    private final ItemStackHandler input = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return RefineryRecipes.find(stack) != null;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final ItemStackHandler output = new ItemStackHandler(OUTPUT_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final IItemHandler automation = new RefineryItemHandler(input, output);

    private double progress;
    private boolean working;
    private int liftTicks;
    // readouts synced to the client
    private float voltage;
    private float current;

    public RefineryBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    public IItemHandler itemHandler() {
        return automation;
    }

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (liftTicks > 0) {
            liftTicks--;
        }
        if (level.isClientSide) {
            if (working && level.random.nextInt(3) == 0) {
                bubble();
            }
            return;
        }
        if (!(GridBlockEntityHelper.device(this) instanceof ResistorDevice cell)) {
            return;
        }
        RefineryRecipes.Recipe recipe = RefineryRecipes.find(input.getStackInSlot(0));
        boolean canWork = recipe != null && liftTicks == 0 && hasRoomForOutputs();
        double target = canWork ? RefineryBlock.workingResistance() : RefineryBlock.IDLE_RESISTANCE;
        if (Math.abs(cell.resistance() - target) > 1e-9) {
            cell.setResistance(target);
        }
        voltage = (float) cell.voltage();
        current = (float) cell.current();
        boolean nowWorking = canWork && Math.abs(cell.power()) > 100;
        if (canWork) {
            progress += Math.abs(cell.power()) * 0.05;
            if (progress >= JOULES_PER_ORE) {
                progress = 0;
                input.extractItem(0, 1, false);
                for (ItemStack out : RefineryRecipes.roll(recipe, level.random)) {
                    ItemStack rest = out;
                    for (int i = 0; i < OUTPUT_SLOTS && !rest.isEmpty(); i++) {
                        rest = output.insertItem(i, rest, false);
                    }
                }
                liftTicks = LIFT_TICKS;
                level.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.5f, 1.4f);
                sendData();
            }
        }
        if (nowWorking != working) {
            working = nowWorking;
            sendData();
        } else if (level.getGameTime() % 10 == 0) {
            sendData();
        }
    }

    /** Room for the largest possible batch: a full set of outputs into empty or matching slots. */
    private boolean hasRoomForOutputs() {
        int free = 0;
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            ItemStack s = output.getStackInSlot(i);
            if (s.isEmpty() || s.getCount() <= s.getMaxStackSize() - 4) {
                free++;
            }
        }
        return free >= 3;
    }

    private void bubble() {
        // bubbles rise along the cathodes, over the bath surface (y = 22 px) of the 3 x 2 tank
        double x = -14 + level.random.nextDouble() * 44;
        double z = 6 + level.random.nextDouble() * 20;
        Vec3 p = Vec3.atLowerCornerOf(worldPosition).add(Facing.pixel(x, 22.2, z,
            getBlockState().getValue(RefineryBlock.FACING)));
        level.addParticle(ParticleTypes.BUBBLE_POP, p.x, p.y, p.z, 0, 0.02, 0);
    }

    /** Lift of the cathode rack in pixels, for the renderer. */
    public float liftPixels(float partialTicks) {
        float t = LIFT_TICKS - (liftTicks - partialTicks);
        if (liftTicks <= 0) {
            return 0;
        }
        float rise = 15;
        float hold = 10;
        float lift;
        if (t < rise) {
            lift = t / rise;
        } else if (t < rise + hold) {
            lift = 1;
        } else {
            lift = Math.max(0, 1 - (t - rise - hold) / (LIFT_TICKS - rise - hold));
        }
        lift = lift * lift * (3 - 2 * lift); // ease in and out
        return lift * 22;
    }

    void insertFromPlayer(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        ItemStack rest = input.insertItem(0, held.copy(), false);
        if (rest.getCount() != held.getCount()) {
            player.setItemInHand(hand, rest);
            level.playSound(null, worldPosition, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.4f, 1.3f);
        }
    }

    void giveOutputs(Player player) {
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            ItemStack s = output.extractItem(i, 64, false);
            if (!s.isEmpty()) {
                ItemHandlerHelper.giveItemToPlayer(player, s);
            }
        }
    }

    void dropContents() {
        if (level == null) {
            return;
        }
        Block.popResource(level, worldPosition, input.getStackInSlot(0).copy());
        input.setStackInSlot(0, ItemStack.EMPTY);
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            Block.popResource(level, worldPosition, output.getStackInSlot(i).copy());
            output.setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("Input", input.serializeNBT(registries));
        tag.put("Output", output.serializeNBT(registries));
        tag.putDouble("Progress", progress);
        tag.putInt("Lift", liftTicks);
        tag.putBoolean("Working", working);
        if (clientPacket) {
            tag.putFloat("Voltage", voltage);
            tag.putFloat("Current", current);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        input.deserializeNBT(registries, tag.getCompound("Input"));
        output.deserializeNBT(registries, tag.getCompound("Output"));
        progress = tag.getDouble("Progress");
        int lift = tag.getInt("Lift");
        if (!clientPacket || lift > liftTicks + 2 || liftTicks == 0) {
            liftTicks = lift; // the client runs its own countdown between packets
        }
        working = tag.getBoolean("Working");
        if (clientPacket) {
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.electrolytic_refinery")));
        Units.addElectricalLines(tooltip, voltage, current);
        ItemStack in = input.getStackInSlot(0);
        if (in.isEmpty()) {
            tooltip.add(Component.literal("     ").append(
                Component.translatable("voltaic.refinery.empty").withStyle(ChatFormatting.DARK_GRAY)));
        } else {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.refinery.refining",
                in.getCount(), in.getHoverName(), String.format(Locale.ROOT, "%.0f", 100 * progress / JOULES_PER_ORE))
                .withStyle(ChatFormatting.GOLD)));
        }
        return true;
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
