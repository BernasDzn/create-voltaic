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
package io.github.bernasdzn.voltaic.content.switchboard;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.solver.grid.device.SynchroscopeDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class SynchroscopeBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private final ReadingNews news = new ReadingNews(this, 2);
    // synced readouts
    private boolean live;
    private float angle; // degrees, incoming ahead of bus
    private float slipHz;
    private float busVoltage;
    private float incomingVoltage;
    private int comparator;
    // client needle, degrees, unwrapped
    private float needle;
    private float prevNeedle;

    public SynchroscopeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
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
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            prevNeedle = needle;
            if (live) {
                // turn at the slip frequency, and pull towards the last angle the server sent
                needle += slipHz * 360 * 0.05f;
                needle += Mth.wrapDegrees(angle - needle) * 0.3f;
            } else {
                needle += Mth.wrapDegrees(-needle) * 0.05f;
            }
            return;
        }
        if (!(GridBlockEntityHelper.device(this) instanceof SynchroscopeDevice sync)) {
            return;
        }
        live = sync.isLive();
        angle = (float) Math.toDegrees(sync.angle());
        slipHz = (float) sync.slipHz();
        busVoltage = (float) sync.busVoltage();
        incomingVoltage = (float) sync.incomingVoltage();
        int newComparator = live ? Math.round(15 * (1 - Math.abs(angle) / 180f)) : 0;
        if (newComparator != comparator) {
            comparator = newComparator;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        if (news.due()) {
            sendData();
        }
    }

    /** Needle angle for rendering, degrees clockwise from twelve o'clock. */
    public float needle(float partialTicks) {
        return prevNeedle + (needle - prevNeedle) * partialTicks;
    }

    int comparatorLevel() {
        return comparator;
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
            tag.putBoolean("Live", live);
            tag.putFloat("Angle", angle);
            tag.putFloat("Slip", slipHz);
            tag.putFloat("Bus", busVoltage);
            tag.putFloat("Incoming", incomingVoltage);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            live = tag.getBoolean("Live");
            angle = tag.getFloat("Angle");
            slipHz = tag.getFloat("Slip");
            busVoltage = tag.getFloat("Bus");
            incomingVoltage = tag.getFloat("Incoming");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.synchroscope")));
        if (!live) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.sync_dead")
                .withStyle(ChatFormatting.DARK_GRAY)));
            return true;
        }
        String key = Math.abs(slipHz) < 0.05 ? (Math.abs(angle) < 10 ? "voltaic.goggles.sync_in_phase"
            : "voltaic.goggles.sync_out_of_phase") : slipHz > 0 ? "voltaic.goggles.sync_fast" : "voltaic.goggles.sync_slow";
        ChatFormatting color = key.endsWith("in_phase") ? ChatFormatting.GREEN : ChatFormatting.GOLD;
        tooltip.add(Component.literal("     ").append(Component.translatable(key,
            String.format(Locale.ROOT, "%.2f", Math.abs(slipHz)), Math.round(angle)).withStyle(color)));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.sync_voltages",
            Units.si(busVoltage, "V"), Units.si(incomingVoltage, "V")).withStyle(ChatFormatting.AQUA)));
        return true;
    }
}
