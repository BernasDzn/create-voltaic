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
package io.github.bernasdzn.voltaic.content.television;

import io.github.bernasdzn.voltaic.solver.television.Receiver;
import io.github.bernasdzn.voltaic.solver.television.SetSupplyDevice;
import io.github.bernasdzn.voltaic.solver.television.Standard;
import io.github.bernasdzn.voltaic.sound.SoundStreams;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A set's knobs, and what its receiver makes of the signal. */
public class SetBlockEntity extends TelevisionBlockEntity {
    private static final int[] AT_FIRST = {1, 14, 10, 10, 10, 10};
    /** As loud as noise and sound get from its small loudspeaker. */
    private static final double LOUDEST = 0.8;

    private final int[] knobs = AT_FIRST.clone();
    private Receiver receiver;
    private byte[] trace;
    private float[] sound;
    private boolean worked;
    private int shown;
    private double carrier, lineShare;
    private float[] glass;
    private int filmed;
    private int dark;
    private int signal;
    // for the goggles
    private float microvolts, steady;

    public SetBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public int knob(int which) {
        return knobs[which];
    }

    public void setKnob(int which, int step) {
        if (which >= 0 && which < knobs.length) {
            knobs[which] = Mth.clamp(step, 0, which == SetBlock.CHANNEL ? Standard.CHANNELS : SetBlock.KNOB_STEPS);
            notifyUpdate();
        }
    }

    /** 0 for the line socket, or a channel. */
    public int channel() {
        return knobs[SetBlock.CHANNEL];
    }

    /** Client: what the beam did since the last time this was asked, if it comes from a page of the guide; else null. */
    @Nullable
    public byte[] takeTrace() {
        byte[] t = trace;
        trace = null;
        return t;
    }

    int signal() {
        return signal;
    }

    /** How well its picture stands, 0 to 1, for tests. */
    public double steadiness() {
        return receiver == null ? 0 : receiver.steadiness();
    }

    /** What its beam drew last, for tests and other cameras. */
    @Nullable
    public Receiver receiver() {
        return receiver;
    }

    // ---- its work --------------------------------------------------------------------

    /** Whether there is anything for it to do: it is on and warm enough. */
    boolean awake() {
        SetSupplyDevice s = supply();
        return s != null && s.heat() > 0.5 && s.direct()[0] > 0.01;
    }

    /** What stands at its sockets: the strongest carrier on its channel, V, and how much of a line's signal. */
    void meets(double carrier, double lineShare) {
        this.carrier = carrier;
        this.lineShare = lineShare;
    }

    @Override
    void publish(ServerLevel level) {
        if (trace != null) {
            Televisions.send(level, this, trace);
            trace = null;
        }
        if (sound != null) {
            SoundStreams.send(level, SoundStreams.key(worldPosition, 0), SoundStreams.Kind.TELEVISION, Vec3.atCenterOf(worldPosition), sound);
            sound = null;
        }
        boolean on = awake();
        dark = on ? 0 : dark + 1;
        steady = worked ? (float) receiver.steadiness() : 0;
        worked = false;
        microvolts = channel() == 0 ? 0 : (float) (carrier * 1e6);
        // S units: 6 dB a step from the faintest that shows anything
        int now = !on ? 0 : channel() == 0 ? (lineShare > 0.2 ? 15 : 0) : Mth.clamp((int) Math.floor(Math.log(Math.max(carrier, 1e-9) / 4e-6) / Math.log(2)) + 1, 0, 15);
        if (now != signal) {
            signal = now;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        boolean lit = getBlockState().getValue(SetBlock.LIT);
        if (lit != on && (on || dark > 20)) {
            level.setBlock(worldPosition, getBlockState().setValue(SetBlock.LIT, on), Block.UPDATE_ALL);
        }
    }

    /** Its glass as another camera sees it, or null while there is nothing on it. */
    @Nullable
    Scene.Screen screen() {
        if (!awake() || receiver == null) {
            return null;
        }
        if (glass == null) {
            glass = new float[2 * Standard.ROWS * Standard.COLUMNS];
        }
        filmed = 3;
        BlockState state = getBlockState();
        Vec3 pos = Vec3.atLowerCornerOf(worldPosition);
        Vec3 corner = SetBlock.on(state, 14.4, 14, 2.9), right = SetBlock.on(state, 1.6, 14, 2.9), below = SetBlock.on(state, 14.4, 4.4, 2.9);
        return new Scene.Screen(pos.add(corner), right.subtract(corner), below.subtract(corner), Standard.COLUMNS, 2 * Standard.ROWS, glass);
    }

    private void glow(Receiver r) {
        float[] g = glass;
        int high = 2 * Standard.ROWS, wide = Standard.COLUMNS;
        for (int i = 0; i < g.length; i++) {
            g[i] *= 0.6f;
        }
        for (int k = 0; k < r.lineCount(); k++) {
            Receiver.Line l = r.lines()[k];
            int row = (int) Math.floor(l.y * high);
            for (int c = Math.max(0, (int) Math.ceil(l.left * wide)); c < wide && c < l.right * wide; c++) {
                float light = 0.5f * l.light[Mth.clamp((int) ((c - l.left * wide) / (l.right - l.left)), 0, wide - 1)];
                for (int y = Math.max(0, row); y < Math.min(high, row + 2); y++) {
                    g[y * wide + c] += light;
                }
            }
        }
    }

    /** The next field: from its line if {@code carriers} is null. */
    Runnable work(@Nullable List<Receiver.Carrier> carriers, @Nullable float[] line, boolean watched) {
        if (receiver == null) {
            receiver = new Receiver(worldPosition.asLong());
        }
        SetSupplyDevice s = supply();
        float[] supply = s.direct();
        double heat = s.heat(), volume = Math.pow(knobs[SetBlock.VOLUME] / (double) SetBlock.KNOB_STEPS, 1.7) * LOUDEST;
        Receiver r = receiver;
        r.setKnobs(0.2 + 0.08 * knobs[SetBlock.CONTRAST], knobs[SetBlock.BRIGHTNESS] / 10.0 - 1, knobs[SetBlock.LINE_HOLD] / (double) SetBlock.KNOB_STEPS,
            knobs[SetBlock.FIELD_HOLD] / (double) SetBlock.KNOB_STEPS);
        return () -> {
            if (carriers == null) {
                r.fromLine(line, supply, heat);
            } else {
                r.fromAerial(carriers, supply, heat);
            }
            if (filmed > 0) {
                filmed--;
                glow(r);
            }
            if (watched) {
                trace = BeamTrace.pack(r);
            }
            float[] out = new float[r.sound().length];
            for (int i = 0; i < out.length; i++) {
                out[i] = (float) (volume * Math.tanh(r.sound()[i]));
            }
            sound = out;
            worked = true;
        };
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putIntArray("Knobs", knobs);
        if (clientPacket) {
            tag.putFloat("Microvolts", Math.round(microvolts));
            tag.putFloat("Steady", Math.round(steady * 10) / 10f);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        int[] k = tag.getIntArray("Knobs");
        for (int i = 0; i < knobs.length; i++) {
            knobs[i] = i < k.length ? Mth.clamp(k[i], 0, i == 0 ? Standard.CHANNELS : SetBlock.KNOB_STEPS) : AT_FIRST[i];
        }
        if (clientPacket) {
            microvolts = tag.getFloat("Microvolts");
            steady = tag.getFloat("Steady");
            if (tag.contains("Trace") && tag.getInt("TraceNumber") != shown) { // on a page of the guide, where it comes with the rest
                shown = tag.getInt("TraceNumber");
                trace = tag.getByteArray("Trace");
            }
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        supplyTooltip(tooltip);
        if (channel() == 0) {
            line(tooltip, Component.translatable("voltaic.television.from_line"), ChatFormatting.GOLD);
        } else {
            line(tooltip, TransmitterBlock.channelName(channel() - 1).copy(), ChatFormatting.GOLD);
            String how = microvolts < 4 ? "nothing" : microvolts < 25 ? "faint" : microvolts < 100 ? "snowy" : "good";
            line(tooltip, Component.translatable("voltaic.television.signal." + how, Units.si(microvolts * 1e-6, "V")),
                how.equals("good") ? ChatFormatting.GREEN : how.equals("snowy") ? ChatFormatting.GOLD : ChatFormatting.RED);
        }
        if (on && !blown && heat > 0.8 && steady < 0.7) {
            line(tooltip, Component.translatable("voltaic.television.unsteady"), ChatFormatting.GRAY);
        }
        return true;
    }
}
