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
package io.github.bernasdzn.voltaic.content.switchboard;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.solver.grid.device.RelayLink;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class RelayBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private final ReadingNews news = new ReadingNews(this, 10);
    private float coilVoltage;
    private float coilCurrent;
    private float ratedCoilCurrent;
    private float contactCurrent;
    private float contactRating;
    private float heat;
    private boolean contactClosed;
    private boolean welded;
    private int comparator;

    public RelayBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        if (GridBlockEntityHelper.ensureDevice(this) instanceof RelayLink.Coil coil) {
            boolean nc = getBlockState().getValue(RelayBlock.NORMALLY_CLOSED);
            if (coil.link().contact().isNormallyClosed() != nc) {
                coil.link().contact().setNormallyClosed(nc);
            }
            coil.link().contact().setCutOut(getBlockState().getValue(RelayBlock.CUT_OUT));
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel serverLevel)
            || !(GridBlockEntityHelper.device(this) instanceof RelayLink.Coil coil)) {
            return;
        }
        RelayLink link = coil.link();
        RelayLink.Contact contact = link.contact();
        boolean heavy = getBlockState().getBlock() instanceof RelayBlock rb && rb.kind().heavy();
        BlockState state = getBlockState();
        boolean picked = link.isPickedUp();
        if (picked != state.getValue(RelayBlock.POWERED)) {
            level.setBlock(worldPosition, state.setValue(RelayBlock.POWERED, picked), Block.UPDATE_ALL);
            if (heavy) {
                level.playSound(null, worldPosition, picked ? SoundEvents.IRON_TRAPDOOR_CLOSE
                    : SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.7f, picked ? 1.3f : 1.5f);
            } else {
                level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS,
                    0.25f, picked ? 2.0f : 1.7f);
            }
            if (Math.abs(contact.current()) > 0.5 * link.contactRating() && !contact.isClosed()) {
                arc(serverLevel); // breaking a heavy current draws an arc
            }
        }
        if (contact.isWelded() && !welded) {
            arc(serverLevel);
            level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6f, 1.6f);
        }
        coilVoltage = (float) coil.voltage();
        coilCurrent = (float) coil.current();
        ratedCoilCurrent = (float) link.ratedCoilCurrent();
        contactCurrent = (float) contact.current();
        contactRating = (float) link.contactRating();
        heat = (float) contact.heatFraction();
        contactClosed = contact.isClosed();
        welded = contact.isWelded();
        int newComparator = (int) Math.round(Math.min(1, Math.abs(coilCurrent) / ratedCoilCurrent) * 15);
        if (newComparator != comparator) {
            comparator = newComparator;
            level.updateNeighbourForOutputSignal(worldPosition, state.getBlock());
        }
        if (news.due()) {
            sendData();
        }
    }

    private void arc(ServerLevel level) {
        Vec3 c = Vec3.atCenterOf(worldPosition).add(0, 0.3, 0);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 8, 0.1, 0.05, 0.1, 0.4);
        level.sendParticles(ParticleTypes.SMOKE, c.x, c.y + 0.1, c.z, 2, 0.05, 0.02, 0.05, 0.01);
    }

    int comparatorLevel() {
        return comparator;
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    boolean welded() {
        return welded;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putFloat("CoilV", coilVoltage);
            tag.putFloat("CoilI", coilCurrent);
            tag.putFloat("CoilRated", ratedCoilCurrent);
            tag.putFloat("ContactI", contactCurrent);
            tag.putFloat("Rating", contactRating);
            tag.putFloat("Heat", heat);
            tag.putBoolean("Closed", contactClosed);
            tag.putBoolean("Welded", welded);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            coilVoltage = tag.getFloat("CoilV");
            coilCurrent = tag.getFloat("CoilI");
            ratedCoilCurrent = tag.getFloat("CoilRated");
            contactCurrent = tag.getFloat("ContactI");
            contactRating = tag.getFloat("Rating");
            heat = tag.getFloat("Heat");
            contactClosed = tag.getBoolean("Closed");
            welded = tag.getBoolean("Welded");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        BlockState state = getBlockState();
        boolean picked = state.getValue(RelayBlock.POWERED);
        boolean nc = state.getValue(RelayBlock.NORMALLY_CLOSED);
        tooltip.add(Component.literal("    ").append(state.getBlock().getName()));
        tooltip.add(Component.literal("     ").append(Component.translatable(
            picked ? "voltaic.goggles.relay_picked" : "voltaic.goggles.relay_released")
            .withStyle(picked ? ChatFormatting.GREEN : ChatFormatting.GRAY)));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.relay_coil",
            Units.si(coilVoltage, "V"), Units.si(coilCurrent, "A"), Units.si(ratedCoilCurrent, "A"))
            .withStyle(ChatFormatting.AQUA)));
        tooltip.add(Component.literal("     ").append(Component.translatable(
            welded ? "voltaic.goggles.relay_welded" : contactClosed ? "voltaic.goggles.switch_closed"
                : "voltaic.goggles.switch_open")
            .withStyle(welded ? ChatFormatting.RED : contactClosed ? ChatFormatting.GREEN : ChatFormatting.GRAY))
            .append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
            .append(Component.translatable(state.getValue(RelayBlock.CUT_OUT) ? "voltaic.goggles.relay_cut_out"
                : nc ? "voltaic.goggles.relay_nc" : "voltaic.goggles.relay_no")
                .withStyle(ChatFormatting.GRAY)));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.relay_contact",
            Units.si(Math.abs(contactCurrent), "A"), Units.si(contactRating, "A"),
            String.format(Locale.ROOT, "%.0f", heat * 100))
            .withStyle(heat > 0.5 ? ChatFormatting.RED : ChatFormatting.GRAY)));
        return true;
    }
}
