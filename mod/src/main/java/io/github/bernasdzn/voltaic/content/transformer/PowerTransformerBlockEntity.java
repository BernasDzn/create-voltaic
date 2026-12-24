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
package io.github.bernasdzn.voltaic.content.transformer;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.grid.device.TransformerDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Tracks the transformer's oil temperature: it rises with the square of the load
 * and settles over a couple of minutes, so a short overload is fine and a
 * sustained one scorches the radiators.
 */
public class PowerTransformerBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private final ReadingNews news = new ReadingNews(this, 10);
    private static final double AMBIENT_C = 20;
    /** Top-oil temperature rise at rated load. */
    private static final double RATED_RISE_C = 55;
    private static final double THERMAL_SECONDS = 120;
    /** Above this, the paint scorches and the goggles warn. */
    public static final double HOT_C = 105;

    private double oilC = AMBIENT_C;
    private float hv;
    private float lv;
    private float hvCurrent;
    private float lvCurrent;
    private float power;
    private float load;
    private boolean fault;

    public PowerTransformerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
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
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!(GridBlockEntityHelper.device(this) instanceof TransformerDevice t)) {
            return;
        }
        Network n = t.network();
        // DC (or a gross overvoltage) drives the core past its knee: it saturates and draws heavily
        fault = n != null && t.saturation() > 1.5;
        hv = (float) t.primaryReading();
        lv = (float) t.secondaryReading();
        hvCurrent = (float) t.primaryCurrent();
        lvCurrent = (float) t.secondaryCurrent();
        power = (float) t.throughPower();
        load = (float) Math.max(t.loadFraction(),
            t.primaryCurrent() * t.primaryVoltage() / PowerTransformerBlock.RATED_VA);
        double steady = AMBIENT_C + RATED_RISE_C * load * load;
        oilC += (steady - oilC) * (1 - Math.exp(-0.05 / THERMAL_SECONDS));

        BlockState state = getBlockState();
        boolean hot = oilC > HOT_C;
        if (hot != state.getValue(PowerTransformerBlock.HOT)) {
            level.setBlock(worldPosition, state.setValue(PowerTransformerBlock.HOT, hot), Block.UPDATE_ALL);
        }
        if (hot && level.getGameTime() % 20 == 0) {
            Vec3 top = Vec3.atLowerCornerOf(worldPosition).add(1, 1.5, 1);
            serverLevel.sendParticles(ParticleTypes.SMOKE, top.x, top.y, top.z, 2, 0.6, 0.1, 0.6, 0.01);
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
        tag.putDouble("Oil", oilC);
        if (clientPacket) {
            tag.putFloat("Hv", hv);
            tag.putFloat("Lv", lv);
            tag.putFloat("HvI", hvCurrent);
            tag.putFloat("LvI", lvCurrent);
            tag.putFloat("Power", power);
            tag.putFloat("Load", load);
            tag.putBoolean("Fault", fault);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        oilC = tag.contains("Oil") ? tag.getDouble("Oil") : AMBIENT_C;
        if (clientPacket) {
            hv = tag.getFloat("Hv");
            lv = tag.getFloat("Lv");
            hvCurrent = tag.getFloat("HvI");
            lvCurrent = tag.getFloat("LvI");
            power = tag.getFloat("Power");
            load = tag.getFloat("Load");
            fault = tag.getBoolean("Fault");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.power_transformer")));
        if (fault) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.transformer_dc")
                .withStyle(ChatFormatting.RED)));
        }
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.transformer_hv",
            Units.si(hv, "V"), Units.si(hvCurrent, "A")).withStyle(ChatFormatting.AQUA)));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.transformer_lv",
            Units.si(lv, "V"), Units.si(lvCurrent, "A")).withStyle(ChatFormatting.AQUA)));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.transformer_load",
            Units.si(power, "W"), String.format(Locale.ROOT, "%.0f", load * 100),
            String.format(Locale.ROOT, "%.0f", oilC)).withStyle(oilC > HOT_C ? ChatFormatting.RED : ChatFormatting.GRAY)));
        if (oilC > HOT_C) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.transformer_hot")
                .withStyle(ChatFormatting.RED)));
        }
        return true;
    }
}
