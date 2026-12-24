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
package io.github.bernasdzn.voltaic.content.fieldcontrol;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.solver.grid.device.FieldControllerDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class FieldControllerBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private final ReadingNews news = new ReadingNews(this, 10);
    /** Where the operator left the handle, -NOTCHES (full reverse) to NOTCHES (full forward). */
    private int notch;
    private int signal;
    // readouts synced to the client
    private float position;
    private float output;
    private float outputAmps;
    private float supply;

    public FieldControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
        apply();
    }

    /** The handle's setting with the redstone signal taken off: -1 to 1. */
    double command() {
        return (double) notch / FieldControllerBlock.NOTCHES * (15 - signal) / 15.0;
    }

    private void apply() {
        if (GridBlockEntityHelper.device(this) instanceof FieldControllerDevice controller) {
            controller.setTarget(command());
        }
    }

    void notch(Player player, int delta) {
        int next = Math.max(-FieldControllerBlock.NOTCHES, Math.min(FieldControllerBlock.NOTCHES, notch + delta));
        if (next == notch) {
            return;
        }
        notch = next;
        apply();
        setChanged();
        BlockState state = getBlockState();
        int handle = FieldControllerBlock.handleState(notch);
        if (state.getValue(FieldControllerBlock.HANDLE) != handle) {
            level.setBlock(worldPosition, state.setValue(FieldControllerBlock.HANDLE, handle), 3);
        }
        level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4f,
            notch == 0 ? 0.8f : 1.1f);
        String key = notch == 0 ? "voltaic.field_controller.off"
            : notch > 0 ? "voltaic.field_controller.forward" : "voltaic.field_controller.reverse";
        player.displayClientMessage(Component.translatable(key, Math.abs(notch * 100 / FieldControllerBlock.NOTCHES))
            .withStyle(ChatFormatting.GOLD), true);
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) {
            return;
        }
        signal = level.getBestNeighborSignal(worldPosition);
        if (!(GridBlockEntityHelper.device(this) instanceof FieldControllerDevice controller)) {
            return;
        }
        controller.setTarget(command());
        position = (float) controller.position();
        output = (float) controller.outputVoltage();
        outputAmps = (float) controller.outputCurrent();
        supply = (float) controller.supplyVoltage();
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
        tag.putInt("Notch", notch);
        tag.putInt("Signal", signal);
        if (clientPacket) {
            tag.putFloat("Position", position);
            tag.putFloat("Output", output);
            tag.putFloat("OutputAmps", outputAmps);
            tag.putFloat("Supply", supply);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        notch = tag.getInt("Notch");
        signal = tag.getInt("Signal");
        if (clientPacket) {
            position = tag.getFloat("Position");
            output = tag.getFloat("Output");
            outputAmps = tag.getFloat("OutputAmps");
            supply = tag.getFloat("Supply");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.field_controller")));
        int pct = Math.round(position * 100);
        String key = pct == 0 ? "voltaic.goggles.field_controller_off"
            : pct > 0 ? "voltaic.goggles.field_controller_forward" : "voltaic.goggles.field_controller_reverse";
        tooltip.add(Component.literal("     ").append(Component.translatable(key, Math.abs(pct))
            .withStyle(ChatFormatting.AQUA)));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.field_controller_volts",
            Units.si(output, "V"), Units.si(Math.abs(outputAmps), "A"), Units.si(supply, "V"))
            .withStyle(ChatFormatting.GRAY)));
        if (signal > 0) {
            tooltip.add(Component.literal("     ").append(Component.translatable(
                "voltaic.goggles.field_controller_redstone", signal).withStyle(ChatFormatting.RED)));
        }
        return true;
    }
}
