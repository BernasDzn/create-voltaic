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
package io.github.bernasdzn.voltaic.content.solar;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.content.board.BoardSurroundings;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarPanelDevice;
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
import net.minecraft.world.phys.Vec3;

/**
 * Looks once a second where the shadows fall on a solar panel, straps it to the next ones of its row, and turns the axle of a
 * tracker.
 */
public class SolarPanelBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    private static final int LOOK_ROUND = 20;
    /** A tracker's photocells look this far to either side; it moves when they differ by this much, and so far in a second. */
    private static final double SPREAD = Math.toRadians(30), UNEVEN = 0.012, STEP = Math.toRadians(3);
    /** W/m&sup2; below which its motor has nothing to live on. */
    private static final double ASLEEP = 8;

    private final ReadingNews news = new ReadingNews(this, 10);

    // the saved state: what a new device starts from
    private double temperature = Double.NaN;
    private double angle;
    private int comparator;

    private boolean stale = true;
    // readouts synced to the client
    private float volts, amps, light, clear, peak;
    // the client's: how a tracker turns from where it was to where it is
    private double shownFrom = Double.NaN;
    private long shownSince;

    public SolarPanelBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    private SolarBlock block() {
        return (SolarBlock) getBlockState().getBlock();
    }

    private boolean tracks() {
        return getBlockState().getBlock() instanceof SunTrackerBlock;
    }

    @Override
    public void initialize() {
        super.initialize();
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        boolean fresh = LevelGrid.get(server).device(worldPosition) == null, burnt = getBlockState().getValue(SolarBlock.BURNT);
        // (a neighbour's strap may have made the device before this)
        if (GridBlockEntityHelper.ensureDevice(this) instanceof SolarPanelDevice panel && (fresh || burnt && !panel.isBurnt())) {
            double air = BoardSurroundings.ambientAir(server, worldPosition);
            panel.setAir(air);
            panel.restore(Double.isNaN(temperature) ? air : temperature, burnt);
            panel.setSky(Daylight.sky(server));
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        stale = true; // tilted, turned or joined
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server) || !(GridBlockEntityHelper.device(this) instanceof SolarPanelDevice panel)) {
            return;
        }
        if (stale || ReadingNews.turn(server.getGameTime(), worldPosition.asLong(), LOOK_ROUND)) {
            stale = false;
            strap(server);
            if (tracks()) {
                angle = follow(panel, getBlockState(), angle, STEP);
            }
            SolarPlane plane = block().plane(getBlockState(), angle);
            Vec3 n = plane.normal(getBlockState().getValue(SolarBlock.FACING));
            panel.setAspect(n.x, n.y, n.z);
            Daylight.look(server, worldPosition, getBlockState(), plane, panel);
            peak = (float) panel.peakPower();
        }
        volts = (float) panel.voltage();
        amps = (float) -panel.current();
        light = (float) panel.light();
        clear = (float) panel.unshadedLight();
        temperature = panel.temperature();

        BlockState state = getBlockState();
        if (state.getValue(SolarBlock.BURNT) != panel.isBurnt()) {
            level.setBlock(worldPosition, state.setValue(SolarBlock.BURNT, panel.isBurnt()), Block.UPDATE_ALL);
            if (panel.isBurnt()) {
                level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6f, 1.3f);
            }
        }
        if (news.due()) {
            int signal = (int) Math.round(Math.max(0, Math.min(15, 15 * light / 1000)));
            if (signal != comparator) {
                comparator = signal;
                level.updateNeighbourForOutputSignal(worldPosition, state.getBlock());
            }
            sendData();
        }
    }

    /** Has the straps that the block shows, and no others: each is put on by either of its panels. */
    private void strap(ServerLevel server) {
        LevelGrid grid = LevelGrid.get(server);
        BlockState state = getBlockState();
        BlockPos[] next = new BlockPos[2];
        for (int t = 0; t < 2; t++) {
            boolean minus = t == 1;
            BlockPos other = worldPosition.relative(SolarBlock.side(state, minus));
            if (!state.getValue(SolarBlock.flag(minus))) {
                continue;
            }
            if (!server.isLoaded(other)) {
                next[t] = other; // as it was
            } else if (SolarBlock.joined(server, worldPosition, state, minus)) {
                next[t] = other;
                grid.ensureDevice(other, server.getBlockState(other));
                grid.strap(worldPosition, t, other, 1 - t);
            }
        }
        for (CableLink c : grid.cablesAt(worldPosition)) {
            if (!c.busbar()) {
                continue;
            }
            boolean mine = c.posA().equals(worldPosition);
            int here = mine ? c.termA() : c.termB(), there = mine ? c.termB() : c.termA();
            if (here > 1 || there != 1 - here || !(mine ? c.posB() : c.posA()).equals(next[here])) {
                grid.disconnect(c);
            }
        }
    }

    /** Where a tracker's motor brings it from {@code angle}, a little towards the brighter side and {@code most} at once, radians. */
    public static double follow(SolarPanelDevice panel, BlockState state, double angle, double most) {
        double front = Daylight.brightness(panel, state, angle + SPREAD), back = Daylight.brightness(panel, state, angle - SPREAD),
            all = front + back;
        if (all < ASLEEP || panel.isBurnt() || Math.abs(front - back) < UNEVEN * all) {
            return angle;
        }
        double by = Math.max(-most, Math.min(most, 1.7 * (front - back) / all));
        return Math.max(-SunTrackerBlock.MOST, Math.min(SunTrackerBlock.MOST, angle + by));
    }

    void mend() {
        if (GridBlockEntityHelper.device(this) instanceof SolarPanelDevice panel) {
            panel.repair();
        }
        level.setBlock(worldPosition, getBlockState().setValue(SolarBlock.BURNT, false), Block.UPDATE_ALL);
        notifyUpdate();
    }

    int comparatorLevel() {
        return comparator;
    }

    /** How far a tracker is turned towards its front, radians. */
    public double angle() {
        return angle;
    }

    /** The same as its picture moves there, over a second. */
    public double shownAngle() {
        double part = (System.nanoTime() - shownSince) / 1e9;
        return Double.isNaN(shownFrom) || part >= 1 ? angle : shownFrom + (angle - shownFrom) * part;
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    /** What a client is told. */
    public static void readings(SolarPanelDevice panel, double angle, CompoundTag tag) {
        tag.putDouble("Angle", angle);
        tag.putDouble("TempC", panel.temperature());
        tag.putFloat("V", (float) panel.voltage());
        tag.putFloat("I", (float) -panel.current());
        tag.putFloat("Light", (float) panel.light());
        tag.putFloat("Clear", (float) panel.unshadedLight());
        tag.putFloat("Peak", (float) panel.peakPower());
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (!Double.isNaN(temperature)) {
            tag.putDouble("TempC", temperature);
        }
        tag.putDouble("Angle", angle);
        tag.putInt("Signal", comparator);
        if (clientPacket) {
            tag.putFloat("V", volts);
            tag.putFloat("I", amps);
            tag.putFloat("Light", light);
            tag.putFloat("Clear", clear);
            tag.putFloat("Peak", peak);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        temperature = tag.contains("TempC") ? tag.getDouble("TempC") : Double.NaN;
        comparator = tag.getInt("Signal");
        double to = tag.getDouble("Angle");
        if (clientPacket) {
            if (to != angle || shownSince == 0) {
                shownFrom = shownSince == 0 ? to : shownAngle();
                shownSince = System.nanoTime();
            }
            volts = tag.getFloat("V");
            amps = tag.getFloat("I");
            light = tag.getFloat("Light");
            clear = tag.getFloat("Clear");
            peak = tag.getFloat("Peak");
        }
        angle = to;
    }

    // ---- goggles ------------------------------------------------------------------------

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        BlockState state = getBlockState();
        tooltip.add(Component.literal("    ").append(state.getBlock().getName()));
        if (state.getValue(SolarBlock.BURNT)) {
            tooltip.add(line(ChatFormatting.RED, "burnt"));
            return true;
        }
        float amps = Math.abs(this.amps) < 1e-3 ? 0 : this.amps;
        Units.addElectricalLines(tooltip, volts, amps);
        if (light < 1) {
            tooltip.add(line(ChatFormatting.DARK_GRAY, "dark"));
        } else {
            tooltip.add(line(ChatFormatting.YELLOW, "light", figure(light)));
            double shaded = 1 - light / Math.max(1, clear);
            if (shaded > 0.05) {
                tooltip.add(line(ChatFormatting.GOLD, "shaded", figure(100 * shaded)));
            }
            if (volts * amps < 0.93 * peak) {
                tooltip.add(line(ChatFormatting.GRAY, "could", Units.si(peak, "W")));
            }
            tooltip.add(line(ChatFormatting.GRAY, "cells", figure(temperature)));
        }
        if (tracks()) {
            if (!SunTrackerBlock.aligned(state)) {
                tooltip.add(line(ChatFormatting.RED, "wrong_way"));
            } else if (clear >= ASLEEP / 2) {
                tooltip.add(line(ChatFormatting.GRAY, "turned", figure(Math.toDegrees(Math.abs(angle)))));
            }
        }
        List<BlockPos> row = level == null ? List.of() : SolarBlock.row(level, worldPosition);
        if (row.size() > 1) {
            double all = 0;
            for (BlockPos p : row) {
                all += level.getBlockEntity(p) instanceof SolarPanelBlockEntity be ? be.volts : 0;
            }
            tooltip.add(line(ChatFormatting.AQUA, "row", row.size(), Units.si(all, "V"), Units.si(Math.abs(all * amps), "W")));
        }
        return true;
    }

    private static String figure(double v) {
        return String.format(Locale.ROOT, "%.0f", v);
    }

    private static Component line(ChatFormatting colour, String key, Object... args) {
        return Component.literal("     ").append(Component.translatable("voltaic.goggles.solar." + key, args).withStyle(colour));
    }

    @Override
    public float readoutVoltage() {
        return volts;
    }

    @Override
    public float readoutCurrent() {
        return amps;
    }
}
