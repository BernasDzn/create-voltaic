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
package io.github.bernasdzn.voltaic.content.tesla;

import static io.github.bernasdzn.voltaic.content.tesla.TeslaCoilBlockEntity.khz;
import static io.github.bernasdzn.voltaic.content.tesla.TeslaCoilBlockEntity.line;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import io.github.bernasdzn.voltaic.solver.grid.device.ReceivingCoilDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TeslaCoilDevice;
import io.github.bernasdzn.voltaic.solver.tesla.CoilShape;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Tells a receiving coil what stands on it; the Tesla coils round about find it by {@link Fields}. */
public class ReceivingCoilBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    private final ReadingNews news = new ReadingNews(this, 5);
    private int ratio = ReceivingCoilDevice.USUAL_RATIO;
    private Tower tower = Tower.NONE;
    private double earthOhms = TeslaCoilDevice.UNEARTHED_OHMS;
    // synced to the client
    private float volts, amps, watts, topVolts;

    public ReceivingCoilBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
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

    int ratio() {
        return ratio;
    }

    void setRatio(int to) {
        ratio = to;
        if (GridBlockEntityHelper.device(this) instanceof ReceivingCoilDevice d) {
            d.setRatio(ratio);
        }
        setChanged();
        sendData();
    }

    private void look() {
        tower = Tower.on(level, worldPosition);
        if (level instanceof ServerLevel server) {
            earthOhms = Earth.ohms(server, worldPosition, getBlockState());
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (level.getGameTime() % 10 == 0) {
            look();
        }
        if (GridBlockEntityHelper.device(this) instanceof ReceivingCoilDevice d) {
            Fields.receiver(level, worldPosition, tower.blocks() > 0);
            d.setTower(tower.blocks(), tower.toroid());
            d.setEarthOhms(earthOhms);
            d.setRatio(ratio);
            volts = (float) d.volts();
            amps = (float) d.amps();
            watts = (float) d.watts();
            topVolts = (float) d.topVolts();
            if (news.due()) {
                sendData();
            }
        }
    }

    @Override
    public void remove() {
        super.remove();
        Fields.receiver(level, worldPosition, false);
        GridBlockEntityHelper.removeDevice(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        Fields.receiver(level, worldPosition, false);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Ratio", ratio);
        if (clientPacket) {
            tag.putFloat("V", volts);
            tag.putFloat("I", amps);
            tag.putFloat("W", watts);
            tag.putFloat("Top", topVolts);
            tag.putDouble("Earth", earthOhms);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (tag.contains("Ratio")) {
            ratio = tag.getInt("Ratio");
        }
        if (clientPacket) {
            volts = tag.getFloat("V");
            amps = tag.getFloat("I");
            watts = tag.getFloat("W");
            topVolts = tag.getFloat("Top");
            earthOhms = tag.getDouble("Earth");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        if (tower.blocks() == 0) {
            line(tooltip, "no_winding", ChatFormatting.RED);
            return true;
        }
        line(tooltip, "rings", ChatFormatting.GRAY, khz(CoilShape.windingHertz(tower.blocks(), tower.toroid())), tower.blocks());
        if (topVolts < 1000) {
            line(tooltip, "nothing", ChatFormatting.GOLD);
        } else {
            line(tooltip, "caught", ChatFormatting.AQUA, Units.si(watts, "W"), Units.si(volts, "V"), Units.si(amps, "A"));
        }
        boolean earthed = earthOhms < 0.5 * TeslaCoilDevice.UNEARTHED_OHMS;
        line(tooltip, earthed ? "earth" : "no_earth", !earthed ? ChatFormatting.RED : earthOhms > 300 ? ChatFormatting.GOLD : ChatFormatting.GRAY,
            Units.si(earthOhms, "\u03a9"));
        return true;
    }

    @Override
    public float readoutVoltage() {
        return volts;
    }

    @Override
    public float readoutCurrent() {
        return amps;
    }

    @Override
    public float readoutPower() {
        return watts;
    }
}
