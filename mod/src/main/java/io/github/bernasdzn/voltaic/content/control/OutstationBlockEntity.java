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
package io.github.bernasdzn.voltaic.content.control;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.telecontrol.OutstationDevice;
import io.github.bernasdzn.voltaic.solver.telecontrol.Reading.Kind;
import io.github.bernasdzn.voltaic.solver.telecontrol.SenseDevice;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** An outstation's box: it keeps the grid's {@link Outpost} up to date with what it stands at, and tells the goggles. */
public class OutstationBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private static final int LOOKS = 5;

    /** The label as it was saved, until the grid has it. */
    @Nullable
    private CompoundTag label;

    // synced to the client
    private int number;
    private boolean awake, called, lead, wantsLead;
    private Kind kind = Kind.NOTHING;
    private String name = "";

    public OutstationBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
        look();
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    @Nullable
    private Outpost post() {
        return level instanceof ServerLevel server ? LevelGrid.get(server).telecontrol().at(worldPosition) : null;
    }

    private void look() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        BlockPos target = OutstationBlock.target(level, worldPosition, getBlockState());
        if (!level.isLoaded(target)) {
            return;
        }
        Outpost post = post();
        if (post == null) {
            post = Outpost.at(server, worldPosition, target);
            if (label != null) {
                post.loadLabel(label);
            }
            LevelGrid.get(server).telecontrol().put(post);
        } else {
            post.look(server, target);
        }
        label = null;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server) || (server.getGameTime() + worldPosition.asLong()) % LOOKS != 0) {
            return;
        }
        look();
        Outpost post = post();
        if (post == null || !(GridBlockEntityHelper.device(this) instanceof OutstationDevice station)) {
            return;
        }
        Kind k = station.observed().kind();
        boolean leadWired = LevelGrid.get(server).auxDevice(worldPosition) instanceof SenseDevice s && s.leadWired();
        boolean wants = k == Kind.SWITCH && Double.isNaN(station.observed().volts());
        if (station.number() != number || station.isAwake() != awake || station.isCalled() != called || k != kind || leadWired != lead
            || wants != wantsLead || !post.name().equals(name)) {
            number = station.number();
            awake = station.isAwake();
            called = station.isCalled();
            kind = k;
            lead = leadWired;
            wantsLead = wants;
            name = post.name();
            sendData();
            setChanged();
            if (getBlockState().getValue(OutstationBlock.LIT) != called) {
                level.setBlock(worldPosition, getBlockState().setValue(OutstationBlock.LIT, called), Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putInt("Number", number);
            tag.putBoolean("Awake", awake);
            tag.putBoolean("Called", called);
            tag.putBoolean("Lead", lead);
            tag.putBoolean("WantsLead", wantsLead);
            tag.putInt("Kind", kind.ordinal());
            tag.putString("Label", name);
            return;
        }
        Outpost post = post();
        CompoundTag l = new CompoundTag();
        if (post != null) {
            post.saveLabel(l);
        } else if (label != null) {
            l = label;
        }
        if (!l.isEmpty()) {
            tag.put("Label", l);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            number = tag.getInt("Number");
            awake = tag.getBoolean("Awake");
            called = tag.getBoolean("Called");
            lead = tag.getBoolean("Lead");
            wantsLead = tag.getBoolean("WantsLead");
            kind = Kind.values()[Math.floorMod(tag.getInt("Kind"), Kind.values().length)];
            name = tag.getString("Label");
        } else if (tag.contains("Label")) {
            label = tag.getCompound("Label");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        if (!awake) {
            line(tooltip, "voltaic.goggles.outstation.dead", ChatFormatting.DARK_GRAY);
        } else if (!called) {
            line(tooltip, "voltaic.goggles.outstation.waits", ChatFormatting.GOLD);
        } else {
            line(tooltip, "voltaic.goggles.outstation.number", ChatFormatting.GREEN, number);
        }
        if (kind == Kind.NOTHING && awake) {
            line(tooltip, "voltaic.goggles.outstation.nothing", ChatFormatting.RED);
        } else {
            BlockPos target = OutstationBlock.target(level, worldPosition, getBlockState());
            Component block = level.getBlockState(target).getBlock().getName();
            line(tooltip, "voltaic.goggles.outstation.at", ChatFormatting.AQUA, name.isEmpty() ? block : Component.literal(name));
        }
        if (wantsLead && !lead) {
            line(tooltip, "voltaic.goggles.outstation.lead", ChatFormatting.GRAY);
        }
        return true;
    }

    static void line(List<Component> tooltip, String key, ChatFormatting colour, Object... args) {
        tooltip.add(Component.literal("     ").append(Component.translatable(key, args).withStyle(colour)));
    }
}
