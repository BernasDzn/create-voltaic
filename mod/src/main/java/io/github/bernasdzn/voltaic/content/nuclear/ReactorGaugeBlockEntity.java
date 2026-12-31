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
import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.solver.grid.device.SlideWireDevice;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Reads the reactor it hangs on, and moves its contact with the needle. */
public class ReactorGaugeBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private final ReadingNews news = new ReadingNews(this, 4);
    private Reading reading = Reading.WATER;
    private float value, along;
    private boolean connected;
    private int analog;
    private float shown, was;

    public ReactorGaugeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
    }

    public Reading reading() {
        return reading;
    }

    void setReading(Reading to) {
        reading = to;
        setChanged();
        look();
        sendData();
    }

    public int analog() {
        return analog;
    }

    public float value() {
        return value;
    }

    public boolean connected() {
        return connected;
    }

    /** Where the needle is, for the picture. */
    public float shown(float partial) {
        return Mth.lerp(partial, was, shown);
    }

    @Nullable
    private ReactorVesselBlockEntity vessel() {
        BlockPos p = worldPosition.relative(ReactorGaugeBlock.behind(getBlockState()));
        return level != null && level.isLoaded(p) && level.getBlockEntity(MachineFrameBlock.resolve(level, p)) instanceof ReactorVesselBlockEntity be ? be : null;
    }

    private void look() {
        ReactorVesselBlockEntity be = vessel();
        connected = be != null;
        value = be == null ? 0 : (float) reading.value(be.view());
        along = be == null ? 0 : (float) reading.along(be.view());
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            was = shown;
            shown += 0.25f * (along - shown);
            return;
        }
        if (level.getGameTime() % 4 == 0) {
            look();
            int now = connected ? (int) Math.floor(15 * along + 0.001) : 0;
            if (now != analog) {
                analog = now;
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
            if (GridBlockEntityHelper.device(this) instanceof SlideWireDevice d) {
                d.setPlace(along);
            }
        }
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
        tag.putString("Reading", reading.name());
        tag.putFloat("Along", along);
        if (clientPacket) {
            tag.putFloat("Value", value);
            tag.putBoolean("On", connected);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        for (Reading r : Reading.values()) {
            if (r.name().equals(tag.getString("Reading"))) {
                reading = r;
            }
        }
        along = tag.getFloat("Along");
        if (clientPacket) {
            value = tag.getFloat("Value");
            connected = tag.getBoolean("On");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        if (connected) {
            Lines.add(tooltip, "gauge.reads", ChatFormatting.AQUA, Component.translatable(reading.key()), reading.text(value));
        } else {
            Lines.add(tooltip, "gauge.nowhere", ChatFormatting.GOLD);
        }
        return true;
    }
}
