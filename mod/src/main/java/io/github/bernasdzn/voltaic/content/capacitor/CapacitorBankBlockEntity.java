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
package io.github.bernasdzn.voltaic.content.capacitor;

import io.github.bernasdzn.voltaic.grid.Readout;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.solver.grid.device.CapacitorBankDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class CapacitorBankBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    /**
     * Ticks a step stays locked out after it's switched out: switching a charged
     * capacitor back onto the bus out of phase would weld the contactor, so real banks
     * wait for the bleeders.
     */
    public static final int LOCKOUT_TICKS = 600;

    private int setting;
    private int signal;
    private final long[] outSince = new long[CapacitorBankBlock.MAX_STEPS];
    // readouts synced to the client
    private int steps;
    private float voltage;
    private float vars;
    private int locked;

    public CapacitorBankBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        java.util.Arrays.fill(outSince, Long.MIN_VALUE / 2);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
    }

    /** Steps wanted: from redstone if there's a signal, else the hand setting. */
    int wanted() {
        return signal > 0 ? (int) Math.ceil(signal * CapacitorBankBlock.MAX_STEPS / 15.0) : setting;
    }

    void cycleSetting(Player player) {
        setting = (setting + 1) % (CapacitorBankBlock.MAX_STEPS + 1);
        level.playSound(null, worldPosition, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 0.6f, 1.0f);
        player.displayClientMessage(Component.translatable("voltaic.capacitor.setting", setting,
            Units.si(setting * CapacitorBankBlock.STEP_VAR, "VAr")), true);
        setChanged();
        sendData();
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide
            || !(GridBlockEntityHelper.device(this) instanceof CapacitorBankDevice bank)) {
            return;
        }
        if (level.getGameTime() % 4 == 0) {
            signal = level.getBestNeighborSignal(worldPosition);
        }
        long now = level.getGameTime();
        int target = wanted();
        int current = bank.steps();
        int next = current;
        if (target < current) {
            next = target;
            for (int i = target; i < current; i++) {
                outSince[i] = now;
            }
        } else {
            // steps come in one at a time, and only once they've bled down
            while (next < target && now - outSince[next] >= LOCKOUT_TICKS) {
                next++;
            }
        }
        if (next != current) {
            bank.setSteps(next);
            level.playSound(null, worldPosition, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.4f, 1.6f);
        }
        steps = next;
        locked = target > next ? target - next : 0;
        voltage = (float) bank.voltage();
        vars = (float) -bank.reactivePower();
        BlockState state = getBlockState();
        if (state.getValue(CapacitorBankBlock.STEPS) != steps) {
            level.setBlock(worldPosition, state.setValue(CapacitorBankBlock.STEPS, steps), Block.UPDATE_ALL);
        }
        if (now % 10 == 0) {
            sendData();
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
        tag.putInt("Setting", setting);
        tag.putInt("Signal", signal);
        if (clientPacket) {
            tag.putInt("Steps", steps);
            tag.putFloat("Voltage", voltage);
            tag.putFloat("Vars", vars);
            tag.putInt("Locked", locked);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        setting = tag.getInt("Setting");
        signal = tag.getInt("Signal");
        if (clientPacket) {
            steps = tag.getInt("Steps");
            voltage = tag.getFloat("Voltage");
            vars = tag.getFloat("Vars");
            locked = tag.getInt("Locked");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.capacitor_bank")));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.capacitor.steps", steps,
            CapacitorBankBlock.MAX_STEPS).withStyle(ChatFormatting.GOLD)));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.capacitor.supplying",
            Units.si(vars, "VAr")).withStyle(ChatFormatting.AQUA)));
        tooltip.add(Component.literal("     ").append(Component.literal(Units.si(voltage, "V"))
            .withStyle(ChatFormatting.GRAY)));
        if (locked > 0) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.capacitor.bleeding", locked)
                .withStyle(ChatFormatting.DARK_GRAY)));
        }
        return true;
    }

    @Override
    public float readoutVoltage() {
        return voltage;
    }
}
