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

import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.content.contraptions.StructureTransform;
import io.github.bernasdzn.voltaic.solver.television.CameraTube;
import io.github.bernasdzn.voltaic.solver.television.Coder;
import io.github.bernasdzn.voltaic.solver.television.Receiver;
import io.github.bernasdzn.voltaic.solver.television.SetSupplyDevice;
import io.github.bernasdzn.voltaic.solver.television.Standard;
import io.github.bernasdzn.voltaic.sound.Microphone;
import io.github.bernasdzn.voltaic.sound.Microphones;
import io.github.bernasdzn.voltaic.util.Placement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Where a camera points, what it sees and hears, and the picture in its viewfinder. */
public class CameraBlockEntity extends TelevisionBlockEntity implements Microphone, TransformableBlockEntity {
    /** From the head's pivot to the lens, blocks. */
    private static final double LENS = 0.42;
    private static final float STEEPEST = 60;

    /** Which way it looks, as a player's angles; NaN until it has been placed for good. */
    private float yaw = Float.NaN, pitch;
    private int lens = 2;

    // the client's: eased
    private float shownYaw = Float.NaN, shownYawBefore, shownPitch, shownPitchBefore;

    // the server's work
    private CameraTube tube;
    private Coder coder;
    private final float[] light = new float[Standard.ROWS * Standard.COLUMNS];
    private float[][] fields;
    private int at;
    private boolean made;
    private float[] given;
    private final List<float[]> toHear = new ArrayList<>();
    private double loudest;
    private final Scene.Strides strides = new Scene.Strides();
    private Receiver finder;
    private byte[] trace;

    public CameraBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    // ---- by hand ---------------------------------------------------------------------

    public void aim(float yaw, float pitch) {
        this.yaw = Mth.wrapDegrees(yaw);
        this.pitch = Mth.clamp(pitch, -STEEPEST, STEEPEST);
        notifyUpdate();
    }

    public float yaw() {
        return Float.isNaN(yaw) ? getBlockState().getValue(Placement.HORIZONTAL_FACING).toYRot() : yaw;
    }

    public float pitch() {
        return pitch;
    }

    public int lens() {
        return lens;
    }

    public void setLens(int step) {
        lens = Mth.clamp(step, 0, CameraBlock.ANGLES.length - 1);
        notifyUpdate();
    }

    public Vec3 eye() {
        return Vec3.atLowerCornerOf(worldPosition).add(0.5, CameraBlock.PIVOT_Y / 16, 0.5).add(Vec3.directionFromRotation(pitch(), yaw()).scale(LENS));
    }

    // ---- its work --------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            shownYawBefore = Float.isNaN(shownYaw) ? yaw() : shownYaw;
            shownPitchBefore = shownPitch;
            shownYaw = shownYawBefore + 0.4f * Mth.wrapDegrees(yaw() - shownYawBefore);
            shownPitch += 0.4f * (pitch - shownPitch);
        } else {
            SetSupplyDevice s = supply();
            Microphones.register(this, s != null && s.vigour() > 0);
        }
    }

    @Override
    boolean gives(int port) {
        return given != null;
    }

    /** The field it put out last, as volts on a matched line; null for nothing. */
    @Nullable
    float[] given() {
        return given;
    }

    @Override
    void publish(ServerLevel level) {
        given = made ? fields[at] : null;
        if (signals() != null) {
            signals().give(given);
        }
        if (trace != null) {
            Televisions.send(level, this, trace);
            trace = null;
        }
    }

    /**
     * Makes ready the next field; the answer is what is left to do on another thread.
     *
     * @param seen whether anything comes of the picture, or only of its pulses
     */
    @Nullable
    Runnable work(ServerLevel level, boolean seen, boolean watched, List<Scene.Screen> screens) {
        SetSupplyDevice s = supply();
        double vigour = s == null ? 0 : s.vigour();
        if (vigour <= 0) {
            made = false;
            toHear.clear();
            return null;
        }
        if (tube == null) {
            tube = new CameraTube(worldPosition.asLong());
            coder = new Coder();
            fields = new float[3][Standard.FIELD];
        }
        Scene scene = seen || watched ? new Scene(level, eye(), worldPosition, yaw(), pitch, CameraBlock.ANGLES[lens], strides, screens) : null;
        float[] sound = toHear.isEmpty() ? null : toHear.removeFirst();
        int next = (at + 1) % fields.length;
        return () -> {
            boolean second = coder.second();
            if (scene != null) {
                scene.scan(second, light);
            }
            coder.code(tube.scan(light, second, vigour), sound == null ? null : level(sound), fields[next]);
            at = next;
            made = true;
            if (watched) {
                if (finder == null) {
                    finder = new Receiver(worldPosition.asLong());
                }
                finder.fromLine(fields[next], s.direct(), s.heat());
                trace = BeamTrace.pack(finder);
            }
        };
    }

    /**
     * The sound, brought to full by a valve that turns itself down as it gets louder. What is fainter than a voice nearby it
     * leaves faint: else a set a few blocks away would be heard here again, louder each time round.
     */
    private float[] level(float[] pascals) {
        float[] out = new float[pascals.length];
        for (int i = 0; i < out.length; i++) {
            double p = Math.abs(pascals[i]);
            loudest = Math.max(p, loudest * 0.9998);
            out[i] = (float) Math.tanh(0.8 * pascals[i] / Math.max(0.1, loudest));
        }
        return out;
    }

    // ---- what it hears ---------------------------------------------------------------

    @Override
    public Vec3 diaphragm() {
        return eye();
    }

    @Override
    public void hearSound(float[] pascals) {
        hear(0, pascals);
    }

    @Override
    public void hearSound(double pascals, double hertz) {
        float[] note = new float[2400];
        for (int i = 0; i < note.length; i++) {
            note[i] = (float) (pascals * Math.exp(-i / 700.0) * Math.sin(2 * Math.PI * hertz * i / 8000));
        }
        for (int k = 0; k < 6; k++) {
            hear(k, Arrays.copyOfRange(note, 400 * k, 400 * k + 400));
        }
    }

    /** Adds to what it hears {@code ticks} from the next: sounds of the same tick are heard at once. */
    private void hear(int ticks, float[] pascals) {
        while (toHear.size() <= ticks) {
            toHear.add(new float[400]);
        }
        float[] all = toHear.get(ticks);
        for (int i = 0; i < Math.min(all.length, pascals.length); i++) {
            all[i] += pascals[i];
        }
    }

    // ---- the rest --------------------------------------------------------------------

    /** Whether it gives a picture, as far as one can tell from outside: its lamp is lit. */
    public boolean live() {
        return on && !blown && heat > 0.5f;
    }

    public float shownYaw(float partialTicks) {
        return Float.isNaN(shownYaw) ? yaw() : shownYawBefore + partialTicks * Mth.wrapDegrees(shownYaw - shownYawBefore);
    }

    public float shownPitch(float partialTicks) {
        return Mth.lerp(partialTicks, shownPitchBefore, shownPitch);
    }

    @Override
    public void transform(BlockEntity be, StructureTransform t) {
        if (Float.isNaN(yaw) || t.rotationAxis != null && t.rotationAxis != Direction.Axis.Y) {
            return;
        }
        if (t.mirror == Mirror.LEFT_RIGHT) {
            yaw = 180 - yaw;
        } else if (t.mirror == Mirror.FRONT_BACK) {
            yaw = -yaw;
        }
        if (t.rotation != null) {
            yaw += 90 * t.rotation.ordinal();
        }
        yaw = Mth.wrapDegrees(yaw);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (level != null && !level.isClientSide) {
            Microphones.register(this, false);
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (!Float.isNaN(yaw)) {
            tag.putFloat("Yaw", yaw);
        }
        tag.putFloat("Pitch", pitch);
        tag.putInt("Lens", lens);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        yaw = tag.contains("Yaw") ? tag.getFloat("Yaw") : Float.NaN;
        pitch = tag.getFloat("Pitch");
        lens = tag.contains("Lens") ? Mth.clamp(tag.getInt("Lens"), 0, CameraBlock.ANGLES.length - 1) : 2;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        supplyTooltip(tooltip);
        line(tooltip, Component.translatable("voltaic.television.lens", CameraBlock.ANGLES[lens]), ChatFormatting.GRAY);
        return true;
    }
}
