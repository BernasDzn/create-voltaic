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
package io.github.bernasdzn.voltaic.content.arcfurnace;

import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.grid.device.ArcFurnaceDevice;
import io.github.bernasdzn.voltaic.util.Facing;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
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

public class ArcFurnaceBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    private final ReadingNews news = new ReadingNews(this, 10);
    public static final int OUTPUT_SLOTS = 4;
    /** How far the electrodes travel down to strike the arcs, in pixels. */
    public static final float ELECTRODE_TRAVEL = 4;
    /** Electrode travel per tick, in pixels: a second to lower them all the way. */
    private static final float ELECTRODE_SPEED = 0.2f;
    /** Below this much real power the arcs have not struck (no supply, or a weak one). */
    private static final double STRUCK_WATTS = 1000;

    private final ItemStackHandler input = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return level != null && ArcFurnaceRecipes.find(level, stack) != null;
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
    private final IItemHandler automation = new InputOutputItemHandler(input, output);

    private double progress;
    /** The electrodes are down (server) or should be (client). */
    private boolean lowered;
    /** The arcs have struck and are drawing power. */
    private boolean arcing;
    private float electrodeDepth;
    private float prevElectrodeDepth;
    // readouts synced to the client
    private float voltage;
    private float current;
    private float power;
    private float powerFactor;
    private float needed;

    public ArcFurnaceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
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
        prevElectrodeDepth = electrodeDepth;
        float target = lowered ? ELECTRODE_TRAVEL : 0;
        electrodeDepth += Math.max(-ELECTRODE_SPEED, Math.min(ELECTRODE_SPEED, target - electrodeDepth));
        if (level.isClientSide) {
            if (arcing) {
                effects();
            }
            return;
        }
        if (!(GridBlockEntityHelper.device(this) instanceof ArcFurnaceDevice furnace)) {
            return;
        }
        Network network = furnace.network();
        boolean supplied = network != null && network.isAc() && network.frequency() > 0;
        ArcFurnaceRecipes.Melt melt = ArcFurnaceRecipes.find(level, input.getStackInSlot(0));
        boolean canWork = melt != null && supplied && hasRoomFor(melt);
        if (canWork != lowered) {
            lowered = canWork;
            sendData();
        }
        // the arcs strike once the electrodes are most of the way down
        boolean strike = lowered && electrodeDepth >= ELECTRODE_TRAVEL - 1;
        if (strike != furnace.isArcing()) {
            furnace.setArcing(strike);
        }
        voltage = (float) furnace.voltage();
        current = (float) furnace.current();
        power = (float) furnace.power();
        powerFactor = (float) furnace.powerFactor();
        needed = melt == null ? 0 : (float) melt.joules();
        boolean nowArcing = strike && Math.abs(furnace.power()) > STRUCK_WATTS;
        if (nowArcing) {
            progress += Math.abs(furnace.power()) * 0.05;
            if (progress >= melt.joules()) {
                progress = 0;
                input.extractItem(0, 1, false);
                for (ItemStack out : melt.outputs()) {
                    ItemStack rest = out.copy();
                    for (int i = 0; i < OUTPUT_SLOTS && !rest.isEmpty(); i++) {
                        rest = output.insertItem(i, rest, false);
                    }
                }
                level.playSound(null, worldPosition, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.6f, 0.8f);
            }
            if (level.getGameTime() % 20 == 0) {
                level.playSound(null, worldPosition, SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundSource.BLOCKS,
                    1.0f, 0.6f + 0.2f * level.random.nextFloat());
            }
        }
        if (nowArcing != arcing) {
            arcing = nowArcing;
            BlockState state = getBlockState();
            if (state.getValue(ArcFurnaceBlock.LIT) != arcing) {
                level.setBlock(worldPosition, state.setValue(ArcFurnaceBlock.LIT, arcing), Block.UPDATE_ALL);
            }
            if (arcing) {
                level.playSound(null, worldPosition, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 0.5f, 1.8f);
            }
            sendData();
        } else if (news.due()) {
            sendData();
        }
    }

    /** Every output of one melt fits into the output slots. */
    private boolean hasRoomFor(ArcFurnaceRecipes.Melt melt) {
        ItemStackHandler copy = new ItemStackHandler(OUTPUT_SLOTS);
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            copy.setStackInSlot(i, output.getStackInSlot(i).copy());
        }
        for (ItemStack out : melt.outputs()) {
            ItemStack rest = out.copy();
            for (int i = 0; i < OUTPUT_SLOTS && !rest.isEmpty(); i++) {
                rest = copy.insertItem(i, rest, false);
            }
            if (!rest.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private void effects() {
        Direction facing = getBlockState().getValue(ArcFurnaceBlock.FACING);
        // sparks round the electrode collars on the roof, and the odd ember from the slag-door slit
        double[][] electrodes = {{12, 17}, {6, 13.5}, {6, 20.5}};
        double[] e = electrodes[level.random.nextInt(3)];
        Vec3 p = Vec3.atLowerCornerOf(worldPosition).add(Facing.pixel(
            e[0] + level.random.nextGaussian(), 26, e[1] + level.random.nextGaussian(), facing));
        level.addParticle(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z,
            level.random.nextGaussian() * 0.05, 0.05, level.random.nextGaussian() * 0.05);
        if (level.random.nextInt(4) == 0) {
            Vec3 s = Vec3.atLowerCornerOf(worldPosition).add(Facing.pixel(8 + level.random.nextGaussian() * 3,
                30, 17 + level.random.nextGaussian() * 3, facing));
            level.addParticle(ParticleTypes.LARGE_SMOKE, s.x, s.y, s.z, 0, 0.04, 0);
        }
        if (level.random.nextInt(10) == 0) {
            Vec3 l = Vec3.atLowerCornerOf(worldPosition).add(Facing.pixel(-4, 14, 17, facing));
            level.addParticle(ParticleTypes.LAVA, l.x, l.y, l.z, 0, 0, 0);
        }
    }

    /** How far the electrodes are lowered, in pixels, for the renderer. */
    public float electrodeDepth(float partialTicks) {
        return prevElectrodeDepth + (electrodeDepth - prevElectrodeDepth) * partialTicks;
    }

    public boolean isArcing() {
        return arcing;
    }

    void insertFromPlayer(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        ItemStack rest = input.insertItem(0, held.copy(), false);
        if (rest.getCount() != held.getCount()) {
            player.setItemInHand(hand, rest);
            level.playSound(null, worldPosition, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, 0.6f, 0.7f);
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
        tag.putBoolean("Lowered", lowered);
        tag.putFloat("Depth", electrodeDepth);
        if (clientPacket) {
            tag.putBoolean("Arcing", arcing);
            tag.putFloat("Voltage", voltage);
            tag.putFloat("Current", current);
            tag.putFloat("Power", power);
            tag.putFloat("Pf", powerFactor);
            tag.putFloat("Needed", needed);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        input.deserializeNBT(registries, tag.getCompound("Input"));
        output.deserializeNBT(registries, tag.getCompound("Output"));
        progress = tag.getDouble("Progress");
        lowered = tag.getBoolean("Lowered");
        if (!clientPacket) {
            electrodeDepth = prevElectrodeDepth = tag.getFloat("Depth"); // the client animates its own
        }
        if (clientPacket) {
            arcing = tag.getBoolean("Arcing");
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
            power = tag.getFloat("Power");
            powerFactor = tag.getFloat("Pf");
            needed = tag.getFloat("Needed");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.arc_furnace")));
        Units.addElectricalLines(tooltip, voltage, current, true);
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.real_power",
            Units.si(Math.abs(power), "W"), String.format(Locale.ROOT, "%.2f", powerFactor))
            .withStyle(ChatFormatting.GRAY)));
        ItemStack in = input.getStackInSlot(0);
        if (in.isEmpty()) {
            tooltip.add(Component.literal("     ").append(
                Component.translatable("voltaic.arc_furnace.empty").withStyle(ChatFormatting.DARK_GRAY)));
        } else if (!lowered) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.arc_furnace.waiting",
                in.getCount(), in.getHoverName()).withStyle(ChatFormatting.DARK_GRAY)));
        } else {
            double pct = needed > 0 ? 100 * progress / needed : 0;
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.arc_furnace.melting",
                in.getCount(), in.getHoverName(), String.format(Locale.ROOT, "%.0f", pct))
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

    @Override
    public float readoutPower() {
        return Math.abs(power);
    }
}
