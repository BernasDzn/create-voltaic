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
package io.github.bernasdzn.voltaic.content.earthing;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import io.github.bernasdzn.voltaic.content.wire.WireConnectorBlockEntity;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthElectrodeDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * An earth stake: surveys the ground it is driven into every few seconds (someone may dig
 * beside it, pour water or till the soil) and tells its electrode.
 */
public class EarthStakeBlockEntity extends WireConnectorBlockEntity implements IHaveGoggleInformation {
    /** Ticks between surveys of the ground. */
    static final int SURVEY_TICKS = 100;
    private final ReadingNews news = new ReadingNews(this, 10);
    @Nullable
    private Soil.Survey survey;
    // what the goggles show (synced)
    private float ohms, networkOhms, amps, rise, depth;
    private int soil = -1;
    private boolean wet;

    public EarthStakeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void initialize() {
        super.initialize();
        resurvey();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if ((level.getGameTime() + worldPosition.hashCode()) % SURVEY_TICKS == 0) {
            resurvey();
        }
        if (LevelGrid.get(server).device(worldPosition) instanceof EarthElectrodeDevice e) {
            ohms = (float) e.resistance();
            networkOhms = (float) e.networkResistance();
            amps = (float) e.earthCurrent();
            rise = (float) e.potentialRise();
            depth = (float) e.length();
            if (survey != null) {
                soil = survey.top().ordinal();
                wet = survey.wet();
            }
            if (news.due()) {
                sendData();
            }
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putFloat("Ohms", ohms);
            tag.putFloat("NetOhms", networkOhms);
            tag.putFloat("Amps", amps);
            tag.putFloat("Rise", rise);
            tag.putFloat("Depth", depth);
            tag.putInt("Soil", soil);
            tag.putBoolean("Wet", wet);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            ohms = tag.getFloat("Ohms");
            networkOhms = tag.getFloat("NetOhms");
            amps = tag.getFloat("Amps");
            rise = tag.getFloat("Rise");
            depth = tag.getFloat("Depth");
            soil = tag.getInt("Soil");
            wet = tag.getBoolean("Wet");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.earth_stake")));
        if (soil >= 0 && soil < Soil.Kind.values().length) {
            Component kind = Component.translatable(Soil.Kind.values()[soil].translationKey());
            tooltip.add(Component.literal("     ").append(Component.translatable(
                wet ? "voltaic.goggles.earth_soil_wet" : "voltaic.goggles.earth_soil", kind,
                String.format(Locale.ROOT, "%.2f", depth)).withStyle(ChatFormatting.GRAY)));
        }
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.earth_resistance",
            Units.si(ohms, "Ω")).withStyle(ChatFormatting.AQUA)));
        if (Math.abs(networkOhms - ohms) > 0.01 * ohms) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.earth_combined",
                Units.si(networkOhms, "Ω")).withStyle(ChatFormatting.AQUA)));
        }
        if (amps > 1e-3) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.earth_current",
                Units.si(amps, "A"), Units.si(rise, "V")).withStyle(rise > 50 ? ChatFormatting.RED : ChatFormatting.GOLD)));
        }
        return true;
    }

    /** Reads the ground again and passes it to the electrode (upgrading a stake saved as a plain junction). */
    public void resurvey() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        LevelGrid grid = LevelGrid.get(server);
        Device d = grid.device(worldPosition);
        if (d == null) {
            return;
        }
        if (!(d instanceof EarthElectrodeDevice)) {
            d = new EarthElectrodeDevice(worldPosition.asLong());
            grid.replaceDevice(d);
        }
        survey = Soil.survey(server, worldPosition);
        ((EarthElectrodeDevice) d).setSoil(worldPosition.getX() + 0.5, worldPosition.getY(),
            worldPosition.getZ() + 0.5, survey.length(), survey.resistivity());
    }

    @Nullable
    public Soil.Survey survey() {
        return survey;
    }
}
