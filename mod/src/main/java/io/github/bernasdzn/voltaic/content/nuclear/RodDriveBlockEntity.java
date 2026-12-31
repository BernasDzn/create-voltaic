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

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import io.github.bernasdzn.voltaic.solver.grid.device.RodDriveDevice;
import io.github.bernasdzn.voltaic.solver.reactor.Core;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Shows what its device does. */
public class RodDriveBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    private final ReadingNews news = new ReadingNews(this, 5);
    private float rod, carriage, volts, amps, watts, shown, was;
    private boolean holds;
    private int running, analog;

    public RodDriveBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
    }

    /** How far its rods are out of the core, 0 to 1. */
    public double out() {
        return GridBlockEntityHelper.device(this) instanceof RodDriveDevice d ? d.rod() : rod;
    }

    /** For the picture: where the pointer is. */
    public float shown(float partial) {
        return Mth.lerp(partial, was, shown);
    }

    public boolean holds() {
        return holds;
    }

    public float carriage() {
        return carriage;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            was = shown;
            shown += Mth.clamp(rod - shown, -0.06f, 0.02f);
            return;
        }
        if (GridBlockEntityHelper.device(this) instanceof RodDriveDevice d) {
            boolean held = holds;
            holds = d.holds();
            rod = (float) d.rod();
            carriage = (float) d.carriage();
            volts = (float) d.magnetVolts();
            amps = (float) d.magnetAmps();
            watts = (float) d.power();
            running = d.running();
            if (held != holds) {
                level.playSound(null, worldPosition, holds ? SoundEvents.IRON_TRAPDOOR_CLOSE : SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, holds ? 0.3f : 0.8f,
                    holds ? 1.6f : 0.7f);
                sendData();
            }
            int now = Math.round(15 * rod);
            if (now != analog) {
                analog = now;
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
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

    /** Which bank it moves, or -1 where it stands on nothing. */
    private int bank() {
        for (int b = 0; b < Core.BANKS && level != null; b++) {
            BlockPos vessel = worldPosition.subtract(ReactorVesselBlock.drive(BlockPos.ZERO, b));
            if (level.getBlockEntity(vessel) instanceof ReactorVesselBlockEntity && level.getBlockState(worldPosition.below()).getBlock() instanceof MachineFrameBlock) {
                return b;
            }
        }
        return -1;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putFloat("Rod", rod);
        if (clientPacket) {
            tag.putFloat("Carriage", carriage);
            tag.putFloat("V", volts);
            tag.putFloat("I", amps);
            tag.putFloat("W", watts);
            tag.putBoolean("Holds", holds);
            tag.putInt("Runs", running);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        rod = tag.getFloat("Rod");
        if (clientPacket) {
            carriage = tag.getFloat("Carriage");
            volts = tag.getFloat("V");
            amps = tag.getFloat("I");
            watts = tag.getFloat("W");
            holds = tag.getBoolean("Holds");
            running = tag.getInt("Runs");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        int bank = bank();
        if (bank < 0) {
            Lines.add(tooltip, "rod_drive.nowhere", ChatFormatting.GOLD);
        } else {
            Lines.add(tooltip, "rod_drive.bank", ChatFormatting.GRAY, bank + 1);
        }
        Lines.add(tooltip, "rod_drive.out", ChatFormatting.AQUA, Math.round(rod * 100));
        if (!holds) {
            Lines.add(tooltip, Math.abs(amps) >= RodDriveDevice.CATCHES && carriage > 0.01f ? "rod_drive.fetch" : "rod_drive.dropped", ChatFormatting.GOLD,
                Math.round(carriage * 100));
        } else {
            Lines.add(tooltip, "rod_drive.holds", ChatFormatting.GRAY);
        }
        if (running != 0) {
            Lines.add(tooltip, running > 0 ? "rod_drive.up" : "rod_drive.down", ChatFormatting.GRAY);
        }
        return true;
    }

    @Override
    public float readoutVoltage() {
        return volts;
    }

    @Override
    public float readoutPower() {
        return watts;
    }
}
