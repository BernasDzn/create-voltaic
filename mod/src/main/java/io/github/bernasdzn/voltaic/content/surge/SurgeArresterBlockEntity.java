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
package io.github.bernasdzn.voltaic.content.surge;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.solver.grid.device.ArresterDevice;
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

/** What the counter on a surge arrester shows, and what it looks like once its discs have gone. */
public class SurgeArresterBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private final ReadingNews news = new ReadingNews(this, 10);
    private float rating = (float) SurgeArresterBlock.DEFAULT_RATING;
    private float wear;
    private float last, greatest;
    private float leakage;
    private float temperature;
    private int surges;
    private int comparator = 15;

    public SurgeArresterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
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
        if (!(level instanceof ServerLevel server) || !(GridBlockEntityHelper.device(this) instanceof ArresterDevice a)) {
            return;
        }
        read(a);
        BlockState state = getBlockState();
        if (a.isSpent() != state.getValue(SurgeArresterBlock.SPENT)) {
            level.setBlock(worldPosition, state.setValue(SurgeArresterBlock.SPENT, a.isSpent()), Block.UPDATE_ALL);
            if (a.isSpent()) {
                Vec3 c = Vec3.atCenterOf(worldPosition);
                server.playSound(null, worldPosition, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.5f, 1.7f);
                server.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 10, 0.2, 0.2, 0.2, 0.02);
            }
        }
        int left = a.isSpent() ? 0 : Math.max(1, (int) Math.ceil(15 * (1 - a.wear())));
        if (left != comparator) {
            comparator = left;
            level.updateNeighbourForOutputSignal(worldPosition, state.getBlock());
        }
        if (a.takeNews()) {
            sendData();
        } else if (news.due()) {
            sendData();
        }
    }

    private void read(ArresterDevice a) {
        rating = (float) a.rating();
        wear = (float) a.wear();
        surges = a.surges();
        last = (float) a.lastSurge();
        greatest = (float) a.greatestSurge();
        leakage = (float) Math.max(a.leakage(0), a.leakage(1));
        temperature = (float) a.temperature();
    }

    float rating() {
        return rating;
    }

    /** What its counter stands at. */
    public int surges() {
        return surges;
    }

    int comparatorLevel() {
        return comparator;
    }

    /** Re-reads the device right away, after it was set anew. */
    void refresh() {
        if (GridBlockEntityHelper.device(this) instanceof ArresterDevice a) {
            read(a);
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
            tag.putFloat("Rating", rating);
            tag.putFloat("Wear", wear);
            tag.putInt("Surges", surges);
            tag.putFloat("Last", last);
            tag.putFloat("Greatest", greatest);
            tag.putFloat("Leakage", leakage);
            tag.putFloat("Temperature", temperature);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            rating = tag.getFloat("Rating");
            wear = tag.getFloat("Wear");
            surges = tag.getInt("Surges");
            last = tag.getFloat("Last");
            greatest = tag.getFloat("Greatest");
            leakage = tag.getFloat("Leakage");
            temperature = tag.getFloat("Temperature");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.surge_arrester")));
        line(tooltip, Component.translatable("voltaic.goggles.arrester_rating", String.format(Locale.ROOT, "%.0f", rating)), ChatFormatting.GOLD);
        if (getBlockState().getValue(SurgeArresterBlock.SPENT)) {
            line(tooltip, Component.translatable("voltaic.goggles.arrester_spent"), ChatFormatting.RED);
        } else {
            line(tooltip, Component.translatable("voltaic.goggles.arrester_left", String.format(Locale.ROOT, "%.0f", 100 * (1 - wear))),
                wear > 0.7f ? ChatFormatting.RED : ChatFormatting.GREEN);
            if (leakage > 0.005f) {
                line(tooltip, Component.translatable("voltaic.goggles.arrester_leaks", Units.si(leakage, "A"),
                    String.format(Locale.ROOT, "%.0f", temperature)), ChatFormatting.RED);
            }
        }
        line(tooltip, Component.translatable("voltaic.goggles.arrester_surges", surges), ChatFormatting.AQUA);
        if (surges > 0) {
            line(tooltip, Component.translatable("voltaic.goggles.arrester_last", Units.si(last, "A"), Units.si(greatest, "A")), ChatFormatting.GRAY);
        }
        return true;
    }

    private static void line(List<Component> tooltip, net.minecraft.network.chat.MutableComponent text, ChatFormatting colour) {
        tooltip.add(Component.literal("     ").append(text.withStyle(colour)));
    }
}
