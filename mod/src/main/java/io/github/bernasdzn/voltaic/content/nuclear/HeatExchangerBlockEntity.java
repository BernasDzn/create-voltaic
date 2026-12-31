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

import com.simibubi.create.api.boiler.BoilerHeater;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.solver.reactor.Steam;
import io.github.bernasdzn.voltaic.solver.reactor.Vessel;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Hands the heat of a reactor's water on to the boiler above it. What it could give depends on how hot that water is and how much of it
 * comes; what it gives is what the boiler's engines ask for. All that lie under one boiler work out together how high it gets.
 */
public class HeatExchangerBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    /** Its tubes hand on this much, W/K, to boiling water of this temperature; real units, as the reactor's. */
    public static final double HANDS_ON = 1.6e6, BOILS = 180;
    /**
     * Heat for a level of the boiler, which is what a Steam Engine turns into 16384 SU: a watt of shaft to a SU, of which the engine
     * makes 0.3 out of each watt of heat.
     */
    public static final double LEVEL = 16_384 / 0.3 * Vessel.SCALE;
    private static final int MOST = 18, EACH = 2;
    /** A boiler with any warmth under it turns an engine at an eighth. */
    private static final double PASSIVE = 0.125;

    private final ReadingNews news = new ReadingNews(this, 10);
    // what the loop brings in this tick
    private double kilograms, heatIn, heatOut, able;
    private boolean passed;
    /** What it may give, W. */
    private double asked;
    private int levels;
    private boolean warm;
    // of its last tick, and the client's
    private float hot, cool, watts;

    public HeatExchangerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(new Tubes(this));
    }

    private static class Tubes extends FluidTransportBehaviour {
        Tubes(SmartBlockEntity be) {
            super(be);
        }

        @Override
        public boolean canHaveFlowToward(BlockState state, Direction direction) {
            return state.hasProperty(HeatExchangerBlock.AXIS) && state.getValue(HeatExchangerBlock.AXIS) == direction.getAxis();
        }

        @Override
        public AttachmentTypes getRenderedRimAttachment(BlockAndTintGetter world, BlockPos pos, BlockState state, Direction direction) {
            return AttachmentTypes.NONE;
        }
    }

    /**
     * Water of a reactor's loop runs through it.
     *
     * @param kilograms a second
     * @param heat what each of them has in it, J
     * @return what each has left
     */
    double pass(double kilograms, double heat) {
        double t = Steam.celsius(heat), carries = kilograms * Steam.capacity(t);
        double most = carries <= 0 ? 0 : Math.max(0, carries * (t - BOILS) * (1 - Math.exp(-HANDS_ON / carries)));
        double gives = Math.min(most, asked);
        double left = kilograms <= 0 ? heat : heat - gives / kilograms;
        this.kilograms += kilograms;
        heatIn += kilograms * heat;
        heatOut += kilograms * left;
        able += most;
        passed = true;
        return left;
    }

    private double could;

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) {
            return;
        }
        could += 0.2 * (able - could);
        if (passed && kilograms > 0) {
            hot += (float) (0.2 * (Steam.celsius(heatIn / kilograms) - hot));
            cool += (float) (0.2 * (Steam.celsius(heatOut / kilograms) - cool));
            watts += (float) (0.2 * (heatIn - heatOut - watts));
        } else {
            watts *= 0.8f;
            hot += 0.002f * (20 - hot);
            cool = hot;
        }
        kilograms = heatIn = heatOut = able = 0;
        passed = false;
        if (level.getGameTime() % 5 == 0) {
            share();
        }
        if (news.due()) {
            sendData();
        }
    }

    @Nullable
    private static FluidTankBlockEntity boiler(Level level, BlockPos pos) {
        return level.getBlockEntity(pos.above()) instanceof FluidTankBlockEntity tank ? tank.getControllerBE() : null;
    }

    /** The first of those under a boiler settles for all of them how hot they make it and who gives what. */
    private void share() {
        FluidTankBlockEntity tank = boiler(level, worldPosition);
        if (tank == null) {
            asked = 0;
            set(0, false, null);
            return;
        }
        List<HeatExchangerBlockEntity> all = new ArrayList<>();
        BlockPos corner = tank.getBlockPos();
        if (corner.getY() != worldPosition.getY() + 1) {
            asked = 0;
            set(0, false, null);
            return;
        }
        for (int x = 0; x < tank.getWidth(); x++) {
            for (int z = 0; z < tank.getWidth(); z++) {
                if (level.getBlockEntity(corner.offset(x, -1, z)) instanceof HeatExchangerBlockEntity be) {
                    all.add(be);
                }
            }
        }
        if (all.isEmpty() || all.get(0) != this) {
            return;
        }
        double sum = 0;
        int had = 0;
        for (HeatExchangerBlockEntity be : all) {
            sum += be.could;
            had += be.levels;
        }
        double x = sum / LEVEL;
        int now = x < had - 0.05 ? (int) x : Math.max(had, (int) (x - 0.1));
        now = Math.min(now, Math.min(MOST, EACH * all.size()));
        boolean warms = now == 0 && x > PASSIVE;
        // what the boiler makes of it
        int full = Math.min(now, Math.min((int) (tank.boiler.waterSupply / 10), tank.getTotalTankSize() / 4));
        int engines = tank.boiler.attachedEngines;
        double used = engines > 0 ? now > 0 ? Math.min(full, engines) : warms && tank.boiler.waterSupply > 0 ? PASSIVE : 0
            // with no engine on it the steam blows off
            : Math.min(1, tank.boiler.waterSupply / 10) * Math.min(1, x);
        int n = all.size();
        for (int i = 0; i < n; i++) {
            HeatExchangerBlockEntity be = all.get(i);
            be.asked = sum <= 0 ? 0 : used * LEVEL * be.could / sum;
            be.set((i + 1) * now / n - i * now / n, warms, tank);
        }
    }

    private void set(int levels, boolean warm, @Nullable FluidTankBlockEntity tank) {
        if (levels != this.levels || warm != this.warm) {
            this.levels = levels;
            this.warm = warm;
            if (tank != null) {
                tank.updateBoilerTemperature();
            }
            setChanged();
        }
    }

    /** For Create's boilers. */
    public static float heat(Level level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(pos) instanceof HeatExchangerBlockEntity be && be.levels > 0 ? be.levels
            : level.getBlockEntity(pos) instanceof HeatExchangerBlockEntity be2 && be2.warm ? BoilerHeater.PASSIVE_HEAT : BoilerHeater.NO_HEAT;
    }

    /** Of the water in it, &deg;C. */
    public double celsius() {
        return hot;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Levels", levels);
        tag.putBoolean("Warm", warm);
        tag.putFloat("Hot", hot);
        tag.putFloat("Cool", cool);
        tag.putFloat("W", watts);
        if (!clientPacket) {
            tag.putDouble("Asked", asked);
            tag.putDouble("Could", could);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        levels = tag.getInt("Levels");
        warm = tag.getBoolean("Warm");
        hot = tag.getFloat("Hot");
        cool = tag.getFloat("Cool");
        watts = tag.getFloat("W");
        if (!clientPacket) {
            asked = tag.getDouble("Asked");
            could = tag.getDouble("Could");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        FluidTankBlockEntity tank = level == null ? null : boiler(level, worldPosition);
        if (tank == null) {
            Lines.add(tooltip, "exchanger.no_boiler", ChatFormatting.GOLD);
        }
        if (watts > 1000) {
            Lines.add(tooltip, "exchanger.gives", ChatFormatting.AQUA, Units.si(watts / Vessel.SCALE, "W"));
        }
        if (hot > 40) {
            Lines.add(tooltip, "exchanger.water", ChatFormatting.GRAY, Math.round(hot), Math.round(cool));
            if (hot < BOILS + 5) {
                Lines.add(tooltip, "exchanger.too_cold", ChatFormatting.GOLD, Math.round(BOILS));
            }
        } else {
            Lines.add(tooltip, "exchanger.idle", ChatFormatting.DARK_GRAY);
        }
        if (tank != null && levels > 0) {
            Lines.add(tooltip, "exchanger.level", ChatFormatting.GRAY, levels);
        }
        return true;
    }
}
