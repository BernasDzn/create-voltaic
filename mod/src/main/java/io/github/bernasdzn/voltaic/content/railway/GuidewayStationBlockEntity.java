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
package io.github.bernasdzn.voltaic.content.railway;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import io.github.bernasdzn.voltaic.solver.grid.device.GuidewayStationDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Shows whoever wears goggles what the station takes, whether it is ready, and how far its train is. */
public class GuidewayStationBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    private final ReadingNews news = new ReadingNews(this, 10);
    /** The most that it takes from the line. */
    private double lineAmps = GuidewayStationDevice.USUAL_LINE_AMPS;
    /** Whether a cable goes to a connector, and whether one of them is at a track. */
    private boolean cabled, beside;
    private float volts, amps, link, hertz, burning;
    /** Blocks to the train, below 0 for none. */
    private float train = -1;

    public GuidewayStationBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
        apply(); // a printed station's new device doesn't know its setting
        look();
    }

    double lineAmps() {
        return lineAmps;
    }

    void setLineAmps(double most) {
        lineAmps = most;
        apply();
        setChanged();
        sendData();
    }

    private void apply() {
        if (GridBlockEntityHelper.device(this) instanceof GuidewayStationDevice d) {
            d.setLineAmps(lineAmps);
        }
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
        look();
    }

    private void look() {
        if (level instanceof ServerLevel server) {
            LevelGrid.get(server).guideways().look();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server) || !(GridBlockEntityHelper.device(this) instanceof GuidewayStationDevice d)) {
            return;
        }
        Guideways guideways = LevelGrid.get(server).guideways();
        cabled = guideways.hasCable(worldPosition);
        beside = guideways.hasTrack(worldPosition);
        volts = (float) Math.abs(d.volts());
        amps = (float) d.amps();
        link = (float) d.linkShare();
        hertz = (float) d.hertz();
        burning = (float) d.burning();
        double way = guideways.trainOf(worldPosition);
        train = Double.isNaN(way) ? -1 : (float) way;
        boolean lit = beside && d.isLive();
        if (lit != getBlockState().getValue(GuidewayStationBlock.LIT)) {
            level.setBlock(worldPosition, getBlockState().setValue(GuidewayStationBlock.LIT, lit), Block.UPDATE_ALL);
            level.playSound(null, worldPosition, lit ? SoundEvents.BEACON_POWER_SELECT : SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.3f, 1.5f);
        }
        if (news.due()) {
            sendData();
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putDouble("LineAmps", lineAmps);
        if (clientPacket) {
            tag.putBoolean("Cabled", cabled);
            tag.putBoolean("Beside", beside);
            tag.putFloat("V", volts);
            tag.putFloat("I", amps);
            tag.putFloat("Link", link);
            tag.putFloat("Hz", hertz);
            tag.putFloat("Burning", burning);
            tag.putFloat("Train", train);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (tag.contains("LineAmps")) {
            lineAmps = tag.getDouble("LineAmps");
        }
        if (clientPacket) {
            cabled = tag.getBoolean("Cabled");
            beside = tag.getBoolean("Beside");
            volts = tag.getFloat("V");
            amps = tag.getFloat("I");
            link = tag.getFloat("Link");
            hertz = tag.getFloat("Hz");
            burning = tag.getFloat("Burning");
            train = tag.getFloat("Train");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.maglev_power_station")));
        if (!beside) {
            line(tooltip, cabled ? "voltaic.goggles.guideway_none" : "voltaic.goggles.guideway_no_cable", ChatFormatting.GOLD);
        }
        if (volts > GuidewayStationDevice.MOST_VOLTS) {
            line(tooltip, "voltaic.goggles.guideway_over", ChatFormatting.RED, Units.si(volts, "V"), (int) GuidewayStationDevice.MOST_VOLTS);
            return true;
        }
        if (volts < 0.8 * GuidewayStationDevice.LEAST_VOLTS) {
            line(tooltip, "voltaic.goggles.guideway_dead", ChatFormatting.GOLD, Units.si(volts, "V"), (int) GuidewayStationDevice.LEAST_VOLTS);
            return true;
        }
        line(tooltip, amps < -1 ? "voltaic.goggles.guideway_gives" : "voltaic.goggles.guideway_takes", amps < -1 ? ChatFormatting.GREEN : ChatFormatting.AQUA,
            Units.si(volts, "V"), Units.si(Math.abs(amps), "A"), Units.si(Math.abs(volts * amps), "W"));
        if (link < 0.8) {
            line(tooltip, "voltaic.goggles.guideway_fills", ChatFormatting.GOLD, String.format(Locale.ROOT, "%.0f", 100 * link));
        } else if (train < 0) {
            line(tooltip, "voltaic.goggles.guideway_waits", ChatFormatting.GRAY);
        } else if (hertz > 0) {
            line(tooltip, "voltaic.goggles.guideway_drives", ChatFormatting.GRAY, String.format(Locale.ROOT, "%.0f", train), Units.si(hertz, "Hz"));
        } else {
            line(tooltip, "voltaic.goggles.guideway_has", ChatFormatting.GRAY, String.format(Locale.ROOT, "%.0f", train));
        }
        if (burning > 500) {
            line(tooltip, "voltaic.goggles.guideway_burns", ChatFormatting.GOLD, Units.si(burning, "W"));
        }
        return true;
    }

    private static void line(List<Component> tooltip, String key, ChatFormatting colour, Object... args) {
        tooltip.add(Component.literal("     ").append(Component.translatable(key, args).withStyle(colour)));
    }

    @Override
    public float readoutVoltage() {
        return volts;
    }

    @Override
    public float readoutCurrent() {
        return Math.abs(amps);
    }

    @Override
    public float readoutFrequency() {
        return hertz;
    }
}
