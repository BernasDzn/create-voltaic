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
package io.github.bernasdzn.voltaic.content.acmachines;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.solver.grid.device.RectifierLink;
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

public class RectifierBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private final ReadingNews news = new ReadingNews(this, 10);
    /** The arc strikes once the anodes see this much AC. */
    public static final double STRIKE_VOLTS = 20;

    private float acVoltage;
    private float acCurrent;
    private float dcVoltage;
    private float dcCurrent;
    private float load;

    public RectifierBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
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
        if (!(LevelGrid.get(serverLevel).device(worldPosition) instanceof RectifierLink.AcSide ac)) {
            return;
        }
        RectifierLink link = ac.link();
        acVoltage = (float) ac.voltage();
        acCurrent = (float) ac.current();
        dcVoltage = (float) link.dcSide().voltage();
        dcCurrent = (float) link.dcSide().current();
        load = (float) link.loadFraction();
        boolean lit = ac.network() != null && ac.network().isAc() && ac.network().frequency() > 0
            && acVoltage > STRIKE_VOLTS;
        BlockState state = getBlockState();
        if (lit != state.getValue(RectifierBlock.LIT)) {
            level.setBlock(worldPosition, state.setValue(RectifierBlock.LIT, lit), Block.UPDATE_ALL);
            if (lit) {
                level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.4f, 1.6f);
            }
        }
        if (lit && level.getGameTime() % 80 == 0) {
            level.playSound(null, worldPosition, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS,
                0.15f + 0.25f * Math.min(1, load), 1.4f);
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
        if (clientPacket) {
            tag.putFloat("AcV", acVoltage);
            tag.putFloat("AcI", acCurrent);
            tag.putFloat("DcV", dcVoltage);
            tag.putFloat("DcI", dcCurrent);
            tag.putFloat("Load", load);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            acVoltage = tag.getFloat("AcV");
            acCurrent = tag.getFloat("AcI");
            dcVoltage = tag.getFloat("DcV");
            dcCurrent = tag.getFloat("DcI");
            load = tag.getFloat("Load");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.rectifier")));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.rectifier_ac",
            Units.si(acVoltage, "V"), Units.si(acCurrent, "A")).withStyle(ChatFormatting.AQUA)));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.rectifier_dc",
            Units.si(dcVoltage, "V"), Units.si(dcCurrent, "A")).withStyle(ChatFormatting.AQUA)));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.load",
            String.format(Locale.ROOT, "%.0f", load * 100)).withStyle(load > 1 ? ChatFormatting.RED : ChatFormatting.GRAY)));
        return true;
    }
}
