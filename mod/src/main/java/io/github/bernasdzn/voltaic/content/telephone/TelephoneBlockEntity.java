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
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.solver.telephone.Dial;
import io.github.bernasdzn.voltaic.solver.telephone.TelephoneDevice;
import io.github.bernasdzn.voltaic.sound.Microphone;
import io.github.bernasdzn.voltaic.sound.Microphones;
import io.github.bernasdzn.voltaic.sound.SoundStreams;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Where a telephone's handset is, what it hears and says there, and how far round its dial has turned. */
public class TelephoneBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Microphone {
    /** How far the cord lets a player go, blocks. */
    public static final double CORD = 5;
    /** Ticks after the last stroke of its bell for which it still counts as ringing: the pause between two rings. */
    private static final int RINGS_ON = 50;
    /** Strokes in a row that are a ring: a dial that turns, or a line that is let go, makes the bell tinkle too. */
    private static final int A_RING = 5;

    /** Who has which telephone at their ear: one each. On the server's thread. */
    private static final Map<UUID, TelephoneBlockEntity> HELD = new HashMap<>();

    @Nullable
    private UUID holder;
    /** The handset is off its hook and lies beside the telephone. Saved. */
    private boolean laid;
    private int number = -1;
    private float volts, amps;
    private int rang, struck;
    private final ReadingNews news = new ReadingNews(this, 10);
    // the dial: the digit under way, and how long; the client goes on counting
    private int holes;
    private double clock;
    private double clockBefore;

    public TelephoneBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        if (GridBlockEntityHelper.ensureDevice(this) instanceof TelephoneDevice t) {
            t.setOffHook(laid); // whoever held it before a reload doesn't any more
        }
    }

    @Nullable
    private TelephoneDevice device() {
        return GridBlockEntityHelper.device(this) instanceof TelephoneDevice t ? t : null;
    }

    @Override
    public void tick() {
        super.tick();
        clockBefore = clock;
        if (!(level instanceof ServerLevel server)) {
            turnDial();
            return;
        }
        TelephoneDevice t = device();
        if (t == null) {
            return;
        }
        if (holder != null) {
            Player p = level.getPlayerByUUID(holder);
            if (p == null || !p.isAlive() || p.isSpectator() || p.distanceToSqr(Vec3.atCenterOf(worldPosition)) > CORD * CORD) {
                hangUp();
            }
        }
        Microphones.register(this, t.isOffHook());
        float[] said = t.takeAudio(), rung = t.takeBell();
        if (t.isOffHook()) {
            SoundStreams.send(server, SoundStreams.key(worldPosition, 0), SoundStreams.Kind.HANDSET, earpiece(), said);
        }
        SoundStreams.send(server, SoundStreams.key(worldPosition, 1), SoundStreams.Kind.BELL, Vec3.atCenterOf(worldPosition), rung);
        int before = signal();
        int strokes = t.takeStrikes();
        struck = strokes > 0 && !t.isOffHook() ? struck + strokes : 0;
        rang = t.isOffHook() ? 0 : struck >= A_RING ? RINGS_ON : Math.max(0, rang - 1);
        if (signal() != before) {
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        volts = (float) Math.abs(t.lineVolts());
        amps = (float) Math.abs(t.lineAmps());
        if (ReadingNews.turn(level.getGameTime(), worldPosition.asLong(), 20)) {
            number = Exchanges.numberOf(LevelGrid.get(server), worldPosition);
        }
        boolean begins = t.dialling() != holes || t.dialClock() < clock;
        holes = t.dialling();
        clock = t.dialClock();
        if (begins && holes > 0) {
            sendData();
        } else if (news.due()) {
            sendData();
        }
    }

    // ---- by hand --------------------------------------------------------------------

    /** A click on it; {@code digit} as in {@link TelephoneBlock#digitAt}. */
    void use(Player player, int digit) {
        TelephoneDevice t = device();
        if (t == null) {
            return;
        }
        if (!t.isOffHook()) {
            if (player.isShiftKeyDown()) {
                lay();
            } else {
                lift(player);
            }
        } else if (digit >= 0 && !player.isShiftKeyDown()) {
            t.dial(digit);
        } else if (digit == TelephoneBlock.NO_HOLE && !player.isShiftKeyDown()) {
            return; // beside a hole: that wasn't meant to end the call
        } else if (holder != null && !holder.equals(player.getUUID())) {
            Player other = level.getPlayerByUUID(holder);
            player.displayClientMessage(Component.translatable("voltaic.telephone.taken",
                other == null ? "?" : other.getDisplayName()).withStyle(ChatFormatting.GRAY), true);
        } else if (laid) {
            if (player.isShiftKeyDown()) {
                hangUp();
            } else {
                lift(player);
            }
        } else if (player.isShiftKeyDown()) {
            lay();
        } else {
            hangUp();
        }
    }

    /** Puts the handset to a player's ear. */
    public void lift(Player player) {
        TelephoneBlockEntity other = HELD.get(player.getUUID());
        if (other != null && other != this) {
            other.hangUp();
        }
        HELD.put(player.getUUID(), this);
        move(player.getUUID(), false);
    }

    /** Lays it down beside the telephone, off its hook. */
    public void lay() {
        move(null, true);
    }

    public void hangUp() {
        move(null, false);
    }

    private void move(@Nullable UUID to, boolean aside) {
        if (holder != null && !holder.equals(to)) {
            HELD.remove(holder, this);
        }
        TelephoneDevice t = device();
        boolean up = to != null || aside;
        if (t != null) {
            if (t.isOffHook() != up) {
                level.playSound(null, worldPosition, (up ? VoltaicSounds.HANDSET_UP : VoltaicSounds.HANDSET_DOWN).get(), SoundSource.BLOCKS,
                    0.6f, 0.95f + level.random.nextFloat() * 0.1f);
            }
            t.setOffHook(up);
        }
        holder = to;
        laid = aside;
        level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        notifyUpdate();
    }

    /** Dials a digit as a hand would; false if the handset is on its hook. */
    public boolean dial(int digit) {
        TelephoneDevice t = device();
        return t != null && t.isOffHook() && t.dial(digit);
    }

    int signal() {
        return rang > 0 ? 15 : holder != null || laid ? 7 : 0;
    }

    // ---- the handset ----------------------------------------------------------------

    @Nullable
    public UUID holder() {
        return holder;
    }

    public boolean isLaid() {
        return laid;
    }

    /** Where a handset is that nobody holds, as a point of the model in pixels: on its hook, before the telephone or hanging by its cord. */
    public static Vec3 rest(BlockState state, boolean laid) {
        return !laid ? new Vec3(8, 12, 9.5) : hangs(state) ? new Vec3(15, -9, 6) : new Vec3(8, 4, 1.8);
    }

    /** Whether a handset laid aside hangs by its cord, for want of a table. */
    public static boolean hangs(BlockState state) {
        return state.getValue(Placement.FACE) != AttachFace.FLOOR;
    }

    private Vec3 earpiece() {
        Player p = holder == null ? null : level.getPlayerByUUID(holder);
        Vec3 r = rest(getBlockState(), laid);
        return p != null ? p.getEyePosition()
            : Placement.UPRIGHT.pixel(getBlockState(), r.x, r.y, r.z).add(Vec3.atLowerCornerOf(worldPosition));
    }

    @Override
    public Vec3 diaphragm() {
        return earpiece();
    }

    @Override
    public void hearSound(float[] pascals) {
        TelephoneDevice t = device();
        if (t != null) {
            t.hear(pascals);
        }
    }

    @Override
    public void hearSound(double pascals, double hertz) {
        TelephoneDevice t = device();
        if (t != null) {
            t.hear(pascals, hertz);
        }
    }

    // ---- the dial, on the client ----------------------------------------------------

    private void turnDial() {
        if (holes == 0) {
            return;
        }
        clock += 0.05;
        double back = clock - Dial.winding(holes);
        if (clock >= Dial.seconds(holes)) {
            holes = 0;
            clock = clockBefore = 0;
        } else if (back > 0 && Math.floor(back / Dial.PULSE) != Math.floor((back - 0.05) / Dial.PULSE)) {
            level.playLocalSound(worldPosition, VoltaicSounds.DIAL_TICK.get(), SoundSource.BLOCKS, 0.25f, 0.97f + level.random.nextFloat() * 0.06f, false);
        }
    }

    /** How far round the finger wheel is, in holes. */
    public double dialPlace(float partialTicks) {
        return Dial.place(holes, clockBefore + (clock - clockBefore) * partialTicks);
    }

    /** The number of its line, 0 to 99, or -1 if it isn't on any. */
    public int number() {
        return number;
    }

    // ---- the rest -------------------------------------------------------------------

    @Override
    public void invalidate() {
        super.invalidate();
        if (level != null && !level.isClientSide) {
            Microphones.register(this, false);
            if (holder != null) { // its chunk goes, and with it what would notice the player leave
                HELD.remove(holder, this);
                holder = null;
                if (device() != null) {
                    device().setOffHook(false);
                }
            }
        }
    }

    @Override
    public void remove() {
        super.remove();
        if (holder != null) {
            HELD.remove(holder, this);
        }
        GridBlockEntityHelper.removeDevice(this);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putBoolean("Laid", laid);
        tag.putInt("Number", number);
        if (clientPacket) {
            if (holder != null) {
                tag.putUUID("Holder", holder);
            }
            tag.putInt("Holes", holes);
            tag.putDouble("Clock", clock);
            tag.putBoolean("Rings", rang > 0);
            tag.putFloat("Volts", volts);
            tag.putFloat("Amps", amps);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        laid = tag.getBoolean("Laid");
        number = tag.contains("Number") ? tag.getInt("Number") : -1;
        if (clientPacket) {
            holder = tag.hasUUID("Holder") ? tag.getUUID("Holder") : null;
            int now = tag.getInt("Holes");
            double at = tag.getDouble("Clock");
            if (now != holes || Math.abs(at - clock) > 0.3) {
                holes = now;
                clock = clockBefore = at;
            }
            rang = tag.getBoolean("Rings") ? 1 : 0;
            volts = tag.getFloat("Volts");
            amps = tag.getFloat("Amps");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        boolean dead = volts < 1;
        line(tooltip, number < 0 ? Component.translatable("voltaic.telephone.no_line")
            : Component.translatable("voltaic.telephone.number", LineSelectorBlock.figures(number)), number < 0 ? ChatFormatting.RED : ChatFormatting.GOLD);
        line(tooltip, Component.translatable("voltaic.telephone." + (rang > 0 ? "rings" : holder != null || laid ? "off_hook" : dead ? "dead" : "ready")),
            rang > 0 || holder != null || laid ? ChatFormatting.AQUA : dead ? ChatFormatting.RED : ChatFormatting.GREEN);
        line(tooltip, Component.translatable("voltaic.telephone.line", Units.si(volts, "V"), Units.si(amps, "A")), ChatFormatting.GRAY);
        return true;
    }

    static void line(List<Component> tooltip, MutableComponent text, ChatFormatting colour) {
        tooltip.add(Component.literal("     ").append(text.withStyle(colour)));
    }
}
