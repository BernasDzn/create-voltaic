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
package io.github.bernasdzn.voltaic.content.telephone;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.VoltaicSounds;
import io.github.bernasdzn.voltaic.grid.Exchanges;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.solver.telephone.LineSelectorDevice;
import io.github.bernasdzn.voltaic.solver.telephone.LineSelectorDevice.State;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Shows how a line selector's relays and shaft stand, and has them heard. */
public class LineSelectorBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private final ReadingNews news = new ReadingNews(this, 10);
    private int number = 11;
    private int relays, level10, place;
    private int calling = -1;
    private int lines = 1;
    private State state = State.IDLE;
    private float volts, amps;
    private Direction faced;
    // client: how it stood a tick ago, for smooth drawing
    private int relaysBefore;
    private float height, heightBefore, turn, turnBefore;

    public LineSelectorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        if (level instanceof ServerLevel server && GridBlockEntityHelper.ensureDevice(this) != null) {
            Exchanges.join(server, worldPosition);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)) {
            settle();
            return;
        }
        if (!(GridBlockEntityHelper.device(this) instanceof LineSelectorDevice s)) {
            return;
        }
        Direction facing = getBlockState().getValue(Placement.HORIZONTAL_FACING);
        if (faced != facing) {
            if (faced != null) { // a wrench turned it out of its row, or into one
                Exchanges.join(server, worldPosition);
            }
            faced = facing;
        }
        boolean moved = relays != s.relays() || level10 != s.level() || place != s.place() || number != s.number() || state != s.state();
        relays = s.relays();
        level10 = s.level();
        place = s.place();
        number = s.number();
        state = s.state();
        calling = s.calling();
        lines = s.exchange().selectors().size();
        volts = (float) s.volts();
        amps = (float) s.amps();
        if (moved || news.due()) {
            sendData();
        }
    }

    // ---- on the client --------------------------------------------------------------

    private void settle() {
        relaysBefore = relays;
        heightBefore = height;
        turnBefore = turn;
        height = Mth.approach(height, level10, 1); // (it may fall back several steps between two ticks)
        turn = Mth.approach(turn, place, 1);
        clicks = steps = 0;
    }

    private int clicks, steps;

    private void sound(SoundEvent sound, float volume) {
        level.playLocalSound(worldPosition, sound, SoundSource.BLOCKS, volume, 0.94f + level.random.nextFloat() * 0.12f, false);
    }

    /** How far relay {@code k} is pulled in, 0 to 1 (in the order of {@link LineSelectorDevice#relays}). */
    public float relay(int k, float partialTicks) {
        return Mth.lerp(partialTicks, relaysBefore >> k & 1, relays >> k & 1);
    }

    /** How far up the shaft is, in steps, and how far round. */
    public float height(float partialTicks) {
        return Mth.lerp(partialTicks, heightBefore, height);
    }

    public float turn(float partialTicks) {
        return Mth.lerp(partialTicks, turnBefore, turn);
    }

    public int number() {
        return number;
    }

    public State state() {
        return state;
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
            tag.putInt("Number", number);
            tag.putInt("Relays", relays);
            tag.putInt("Level", level10);
            tag.putInt("Place", place);
            tag.putInt("State", state.ordinal());
            tag.putInt("Calling", calling);
            tag.putInt("Lines", lines);
            tag.putFloat("Volts", volts);
            tag.putFloat("Amps", amps);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (!clientPacket) {
            return;
        }
        number = tag.getInt("Number");
        int now = tag.getInt("Relays"), up = tag.getInt("Level"), round = tag.getInt("Place");
        if (level != null && level.isClientSide) {
            if ((up != level10 || round != place) && steps++ == 0) {
                sound(VoltaicSounds.SHAFT_STEP.get(), 0.45f);
            } else if (now != relays && clicks++ == 0) {
                sound(VoltaicSounds.RELAY_CLICK.get(), 0.2f + 0.05f * Math.min(4, Integer.bitCount(now ^ relays)));
            }
        }
        relays = now;
        level10 = up;
        place = round;
        state = State.values()[Math.floorMod(tag.getInt("State"), State.values().length)];
        calling = tag.getInt("Calling");
        lines = tag.getInt("Lines");
        volts = tag.getFloat("Volts");
        amps = tag.getFloat("Amps");
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        TelephoneBlockEntity.line(tooltip, Component.translatable("voltaic.selector.number", LineSelectorBlock.figures(number), lines), ChatFormatting.GOLD);
        boolean weak = volts < 0.6 * LineSelectorDevice.VOLTS;
        TelephoneBlockEntity.line(tooltip, Component.translatable("voltaic.selector.state." + state.name().toLowerCase(Locale.ROOT),
            calling < 0 ? "" : LineSelectorBlock.figures(calling)), state == State.IDLE ? ChatFormatting.GRAY : ChatFormatting.AQUA);
        TelephoneBlockEntity.line(tooltip, Component.translatable("voltaic.selector.battery", Units.si(volts, "V"), Units.si(amps, "A")),
            weak ? ChatFormatting.RED : ChatFormatting.GRAY);
        return true;
    }
}
