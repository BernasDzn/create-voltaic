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
package io.github.bernasdzn.voltaic.content.switches;

import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.solver.grid.device.SwitchDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class KnifeSwitchBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    private final ReadingNews news = new ReadingNews(this, 10);
    public static final float OPEN_ANGLE = 75;

    // client-side blade animation, in degrees
    float bladeAngle = -1;
    float prevBladeAngle;

    private float voltage;
    private float current;

    public KnifeSwitchBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        // a control room may have worked it while nobody was near: the blades are what counts
        if (GridBlockEntityHelper.ensureDevice(this) instanceof SwitchDevice sw && !level.isClientSide
            && sw.isClosed() == getBlockState().getValue(KnifeSwitchBlock.OPEN)) {
            level.setBlock(worldPosition, getBlockState().setValue(KnifeSwitchBlock.OPEN, !sw.isClosed()), net.minecraft.world.level.block.Block.UPDATE_ALL);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            float target = getBlockState().getValue(KnifeSwitchBlock.OPEN) ? OPEN_ANGLE : 0;
            if (bladeAngle < 0) {
                bladeAngle = target;
            }
            prevBladeAngle = bladeAngle;
            // a knife switch is thrown quickly by hand
            bladeAngle += Math.max(-25, Math.min(25, target - bladeAngle));
            return;
        }
        if (GridBlockEntityHelper.device(this) instanceof SwitchDevice sw) {
            // voltage across the switch: from the hinge stud to the jaw stud
            voltage = (float) sw.voltage();
            current = (float) sw.current();
        }
        if (news.due()) {
            sendData();
        }
    }

    public float bladeAngle(float partialTicks) {
        if (bladeAngle < 0) {
            return getBlockState().getValue(KnifeSwitchBlock.OPEN) ? OPEN_ANGLE : 0;
        }
        return prevBladeAngle + (bladeAngle - prevBladeAngle) * partialTicks;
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
            tag.putFloat("Voltage", voltage);
            tag.putFloat("Current", current);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean open = getBlockState().getValue(KnifeSwitchBlock.OPEN);
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.knife_switch")));
        tooltip.add(Component.literal("     ").append(Component.translatable(
            open ? "voltaic.goggles.switch_open" : "voltaic.goggles.switch_closed")
            .withStyle(open ? ChatFormatting.RED : ChatFormatting.GREEN)));
        Units.addElectricalLines(tooltip, voltage, current);
        return true;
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
