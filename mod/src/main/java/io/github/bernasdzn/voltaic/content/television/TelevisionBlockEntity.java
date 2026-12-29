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
package io.github.bernasdzn.voltaic.content.television;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.solver.television.SetSupplyDevice;
import io.github.bernasdzn.voltaic.solver.television.SignalDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * What a camera, a transmitter, a set and an aerial have in common: signal sockets, all but the aerial a supply beside them,
 * and a place in the level's {@link Televisions}, which runs them.
 */
public abstract class TelevisionBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    /** How warm it is and what its mains bring, for whoever wears goggles. */
    protected float heat, volts, watts;
    protected boolean on = true, blown;
    protected final ReadingNews news = new ReadingNews(this, 10);

    protected TelevisionBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
        SetSupplyDevice s = supply();
        if (s != null) {
            s.setOn(on);
        }
    }

    /** Its supply (server only), or null. */
    @Nullable
    protected SetSupplyDevice supply() {
        return GridBlockEntityHelper.device(this) instanceof SetSupplyDevice s ? s : null;
    }

    /** Its signal sockets (server only), or null. */
    @Nullable
    protected SignalDevice signals() {
        return level instanceof ServerLevel server && LevelGrid.get(server).auxDevice(worldPosition) instanceof SignalDevice s ? s : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        Televisions.of(server).here(this);
        SetSupplyDevice s = supply();
        if (s != null) {
            heat = (float) s.heat();
            volts = (float) s.mainsVolts();
            watts = (float) s.power();
            blown = s.isBlown();
        }
        if (news.due()) {
            sendData();
        }
    }

    /** Switches it on or off. */
    public void setOn(boolean on) {
        this.on = on;
        SetSupplyDevice s = supply();
        if (s != null) {
            s.setOn(on);
        }
        notifyUpdate();
    }

    public boolean isOn() {
        return on;
    }

    // ---- its work, for Televisions ------------------------------------------------------

    /** Hands out what its last work came to. On the server's thread, with the grid at rest. */
    void publish(ServerLevel level) {}

    /** Whether it gives {@code port}'s signal now. */
    boolean gives(int port) {
        return false;
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putBoolean("On", on);
        if (clientPacket) {
            tag.putFloat("Heat", heat);
            tag.putFloat("Volts", volts);
            tag.putFloat("Watts", watts);
            tag.putBoolean("Blown", blown);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        on = !tag.contains("On") || tag.getBoolean("On");
        if (clientPacket) {
            heat = tag.getFloat("Heat");
            volts = tag.getFloat("Volts");
            watts = tag.getFloat("Watts");
            blown = tag.getBoolean("Blown");
        }
    }

    /** How brightly its valves glow, 0 to 1. */
    public float heat() {
        return heat;
    }

    /** The first lines of its goggles: what it is, and how it is fed. */
    protected void supplyTooltip(List<Component> tooltip) {
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        String how = blown ? "blown" : !on ? "off" : volts < 0.5 * TelevisionPart.VOLTS ? "no_supply" : heat < 0.8 && volts > 0.8 * TelevisionPart.VOLTS ? "warming"
            : volts < 0.8 * TelevisionPart.VOLTS ? "low" : "on";
        line(tooltip, Component.translatable("voltaic.television." + how),
            how.equals("on") ? ChatFormatting.GREEN : how.equals("warming") || how.equals("off") ? ChatFormatting.GOLD : ChatFormatting.RED);
        line(tooltip, Component.translatable("voltaic.television.draws", Units.si(volts, "V"), Units.si(watts, "W")), ChatFormatting.GRAY);
    }

    protected static void line(List<Component> tooltip, MutableComponent text, ChatFormatting colour) {
        tooltip.add(Component.literal("     ").append(text.withStyle(colour)));
    }
}
