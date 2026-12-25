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
package io.github.bernasdzn.voltaic.content.thermopile;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.content.board.BoardSurroundings;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.grid.Readout;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.solver.grid.device.ThermopileDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Tells the thermopile's device what its plates touch, once a second, and shows what comes of it.
 * The temperatures and the wear live in the device; the copies here are what the item and a block
 * carried off by a contraption keep.
 */
public class ThermopileBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    /** From here the cells lose their zinc in hours, and faster the hotter they are, &deg;C. */
    public static final double TOO_HOT = 450;
    /** Wear from which new cells are worth their zinc. */
    public static final double WORTH_MENDING = 0.01;
    private static final int LOOK_ROUND = 20;

    private final ReadingNews news = new ReadingNews(this, 10);

    // the saved state: what a new device starts from
    private double hot = Double.NaN;
    private double cold = Double.NaN;
    private double wear;

    private boolean looked;
    private int comparator;
    // readouts synced to the client
    private float voltage;
    private float current;
    private float emf;
    private float ownResistance;
    private float heatIn;

    public ThermopileBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        boolean fresh = LevelGrid.get(server).device(worldPosition) == null;
        if (GridBlockEntityHelper.ensureDevice(this) instanceof ThermopileDevice pile) {
            pile.setSeries(getBlockState().getValue(ThermopileBlock.SERIES));
            if (fresh) {
                double air = BoardSurroundings.ambientAir(server, worldPosition);
                pile.restore(Double.isNaN(hot) ? air : hot, Double.isNaN(cold) ? air : cold, wear);
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)
            || !(GridBlockEntityHelper.device(this) instanceof ThermopileDevice pile)) {
            return;
        }
        if (!looked || ReadingNews.turn(server.getGameTime(), worldPosition.asLong(), LOOK_ROUND)) {
            looked = true;
            HeatContacts c = HeatContacts.of(server, worldPosition);
            pile.setSurroundings(c.hotConductance(), c.hotTemperature(), c.coldConductance(), c.coldTemperature());
        }
        copy(pile);
        voltage = (float) pile.voltage();
        current = (float) -pile.current();
        emf = (float) pile.emf();
        ownResistance = (float) pile.internalResistance();
        heatIn = (float) pile.heatIn();

        BlockState state = getBlockState();
        if (state.getValue(ThermopileBlock.BURNT) != pile.isBurnt()) {
            level.setBlock(worldPosition, state.setValue(ThermopileBlock.BURNT, pile.isBurnt()), Block.UPDATE_ALL);
            if (pile.isBurnt()) {
                level.playSound(null, worldPosition, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1, 0.8f);
            }
        }
        if (news.due()) {
            int signal = (int) Math.round(Math.max(0, Math.min(15, 15 * (hot - 20) / (TOO_HOT - 20))));
            if (signal != comparator) {
                comparator = signal;
                level.updateNeighbourForOutputSignal(worldPosition, state.getBlock());
            }
            sendData();
        }
    }

    private void copy(ThermopileDevice pile) {
        hot = pile.hotTemperature();
        cold = pile.coldTemperature();
        wear = pile.wear();
    }

    /** New cells. */
    void mend() {
        wear = 0;
        if (GridBlockEntityHelper.device(this) instanceof ThermopileDevice pile) {
            pile.repair();
        }
        level.setBlock(worldPosition, getBlockState().setValue(ThermopileBlock.BURNT, false), Block.UPDATE_ALL);
        notifyUpdate();
    }

    /** How much of the cells is gone, 0 to 1. */
    public double wear() {
        return wear;
    }

    public double hotTemperature() {
        return hot;
    }

    int comparatorLevel() {
        return comparator;
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    // ---- what goes with the item ------------------------------------------------------

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (wear >= WORTH_MENDING) { // less isn't worth a stack of its own
            components.set(VoltaicDataComponents.THERMOPILE_WEAR.get(), (float) wear);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        wear = input.getOrDefault(VoltaicDataComponents.THERMOPILE_WEAR.get(), 0f);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (!Double.isNaN(hot)) {
            tag.putDouble("Hot", hot);
            tag.putDouble("Cold", cold);
        }
        tag.putDouble("Wear", wear);
        tag.putInt("Signal", comparator);
        if (clientPacket) {
            tag.putFloat("Voltage", voltage);
            tag.putFloat("Current", current);
            tag.putFloat("Emf", emf);
            tag.putFloat("Own", ownResistance);
            tag.putFloat("Heat", heatIn);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        hot = tag.contains("Hot") ? tag.getDouble("Hot") : Double.NaN;
        cold = tag.contains("Cold") ? tag.getDouble("Cold") : Double.NaN;
        wear = tag.getDouble("Wear");
        comparator = tag.getInt("Signal");
        if (clientPacket) {
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
            emf = tag.getFloat("Emf");
            ownResistance = tag.getFloat("Own");
            heatIn = tag.getFloat("Heat");
        }
    }

    // ---- goggles ------------------------------------------------------------------------

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        BlockState state = getBlockState();
        tooltip.add(Component.literal("    ").append(state.getBlock().getName()));
        if (state.getValue(ThermopileBlock.BURNT)) {
            tooltip.add(line(ChatFormatting.RED, "molten", ThermopileBlock.REPAIR_ZINC));
            return true;
        }
        Units.addElectricalLines(tooltip, voltage, current);
        tooltip.add(line(ChatFormatting.GRAY, state.getValue(ThermopileBlock.SERIES) ? "series" : "parallel",
            Units.si(emf, "V"), Units.si(ownResistance, "Ω")));
        tooltip.add(Component.literal("    ").append(Component.translatable("voltaic.thermopile.heat")
            .withStyle(ChatFormatting.GRAY)));
        tooltip.add(line(hot >= TOO_HOT ? ChatFormatting.RED : ChatFormatting.GOLD, "hot", celsius(hot)));
        tooltip.add(line(ChatFormatting.AQUA, "cold", celsius(cold)));
        double watts = Math.abs(voltage * current);
        if (heatIn > 1) {
            double percent = 100 * watts / heatIn;
            tooltip.add(percent < 0.05 ? line(ChatFormatting.GRAY, "flow_idle", Units.si(heatIn, "W"))
                : line(ChatFormatting.GRAY, "flow", Units.si(heatIn, "W"), String.format(Locale.ROOT, "%.1f", percent)));
        }
        if (hot >= TOO_HOT) {
            tooltip.add(line(ChatFormatting.RED, "too_hot"));
        } else if (Math.abs(hot - cold) < 10) {
            tooltip.add(line(ChatFormatting.GRAY, "no_heat"));
        }
        if (wear >= WORTH_MENDING) {
            tooltip.add(line(ChatFormatting.RED, "worn", String.format(Locale.ROOT, "%.0f", 100 * wear)));
        }
        return true;
    }

    private static String celsius(double t) {
        return String.format(Locale.ROOT, "%.0f", t);
    }

    private static Component line(ChatFormatting colour, String key, Object... args) {
        return Component.literal("     ").append(Component.translatable("voltaic.thermopile." + key, args)
            .withStyle(colour));
    }

    @Override
    public float readoutVoltage() {
        return voltage;
    }

    @Override
    public float readoutCurrent() {
        return current;
    }
}
