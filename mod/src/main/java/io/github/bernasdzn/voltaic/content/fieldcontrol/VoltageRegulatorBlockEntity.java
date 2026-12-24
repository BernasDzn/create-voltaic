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
package io.github.bernasdzn.voltaic.content.fieldcontrol;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.solver.grid.device.VoltageRegulatorDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class VoltageRegulatorBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private final ReadingNews news = new ReadingNews(this, 10);
    // readouts synced to the client
    private float setpoint = (float) VoltageRegulatorBlock.DEFAULT_SETPOINT;
    private float sensed;
    private float pileOhms;
    private float pileAmps;
    private float travel;
    private boolean ac;

    public VoltageRegulatorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
    }

    void step(Player player, boolean up) {
        if (!(GridBlockEntityHelper.device(this) instanceof VoltageRegulatorDevice avr)) {
            return;
        }
        avr.setSetpoint(VoltageRegulatorBlock.nextSetpoint(avr.setpoint(), up));
        setpoint = (float) avr.setpoint();
        level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4f,
            up ? 1.3f : 1.0f);
        player.displayClientMessage(Component.translatable("voltaic.voltage_regulator.setpoint",
            Units.si(setpoint, "V")).withStyle(ChatFormatting.GOLD), true);
        sendData();
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) {
            return;
        }
        if (!(GridBlockEntityHelper.device(this) instanceof VoltageRegulatorDevice avr)) {
            return;
        }
        setpoint = (float) avr.setpoint();
        sensed = (float) avr.sensedVoltage();
        pileOhms = (float) avr.pileResistance();
        pileAmps = (float) avr.pileCurrent();
        travel = (float) avr.travel();
        ac = avr.acScale();
        if (news.due()) {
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
        if (clientPacket) {
            tag.putFloat("Setpoint", setpoint);
            tag.putFloat("Sensed", sensed);
            tag.putFloat("PileOhms", pileOhms);
            tag.putFloat("PileAmps", pileAmps);
            tag.putFloat("Travel", travel);
            tag.putBoolean("Ac", ac);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            setpoint = tag.getFloat("Setpoint");
            sensed = tag.getFloat("Sensed");
            pileOhms = tag.getFloat("PileOhms");
            pileAmps = tag.getFloat("PileAmps");
            travel = tag.getFloat("Travel");
            ac = tag.getBoolean("Ac");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.voltage_regulator")));
        tooltip.add(Component.literal("     ").append(Component.translatable(
            ac ? "voltaic.goggles.avr_holding_ac" : "voltaic.goggles.avr_holding",
            Units.si(setpoint, "V"), Units.si(sensed, "V")).withStyle(ChatFormatting.AQUA)));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.avr_pile",
            Units.si(pileOhms, "Ω"), String.format(Locale.ROOT, "%.2f A", Math.abs(pileAmps)),
            Math.round(travel * 100)).withStyle(ChatFormatting.GRAY)));
        if (Math.abs(pileAmps) < 1e-3) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.avr_no_field")
                .withStyle(ChatFormatting.DARK_GRAY)));
        }
        return true;
    }
}
