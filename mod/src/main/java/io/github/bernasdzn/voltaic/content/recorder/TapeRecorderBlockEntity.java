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
package io.github.bernasdzn.voltaic.content.recorder;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.element.MagneticTape;
import io.github.bernasdzn.voltaic.solver.grid.device.TapeHeadDevice;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** The tape recorder's works: the reel on it, which place of the tape is at the head, and which key is down. */
public class TapeRecorderBlockEntity extends KineticBlockEntity {
    public static final float STRESS = 1;
    /** The speed at which a reel lasts five minutes. */
    public static final double STANDARD_RPM = 64;
    /** Times the playing speed that it winds at. */
    private static final double WINDING = 10;
    /** What plays from a reel that was never recorded on. */
    private static final MagneticTape FRESH = new MagneticTape();

    public enum Key {
        STOP(0), RECORD(15), REWIND(5), PLAY(10), FORWARD(5);

        /** What a comparator reads while it is down. */
        final int signal;

        Key(int signal) {
            this.signal = signal;
        }

        private String translation() {
            return "voltaic.recorder." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private ItemStack reel = ItemStack.EMPTY;
    private Key key = Key.STOP;
    /** Rewinding, and to play once there. */
    private boolean cued;
    private boolean powered;
    private double place;
    /** The head has the tape and moves it. */
    private boolean threaded;
    @Nullable
    private TapeLibrary recording;
    // client: where the tape was a tick ago, for smooth drawing
    private double shown;

    public TapeRecorderBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this, TapeHeadDevice.class);
    }

    @Override
    public float calculateStressApplied() {
        lastStressApplied = STRESS;
        return STRESS;
    }

    /** Cells of tape a second at the shaft's speed. */
    private double speed() {
        return Math.abs(getSpeed()) / STANDARD_RPM * MagneticTape.CELLS_PER_SECOND;
    }

    @Override
    public void tick() {
        super.tick();
        shown = place;
        if (!(level instanceof ServerLevel serverLevel)) {
            place = clamp(place + switch (key) { // follows along between syncs
                case RECORD, PLAY -> 1;
                case FORWARD -> WINDING;
                case REWIND -> -WINDING;
                case STOP -> 0;
            } * speed() / 20);
            return;
        }
        if (!(LevelGrid.get(serverLevel).device(worldPosition) instanceof TapeHeadDevice head)) {
            return;
        }
        if (threaded) {
            place = head.place();
            if (key == Key.RECORD) {
                recording(serverLevel).setDirty();
            } else {
                label(); // (the wires may still have been at work when the key came up)
            }
        }
        if (key == Key.REWIND || key == Key.FORWARD) {
            place = clamp(place + (key == Key.FORWARD ? 1 : -1) * WINDING * speed() / 20);
            if (key == Key.REWIND && place == 0) {
                set(cued ? Key.PLAY : Key.STOP);
            }
        }
        // it stops by itself: at the tape's end, and playing, a second past the last that was ever recorded
        if (place == MagneticTape.LENGTH && key != Key.REWIND
            || key == Key.PLAY && !reel.isEmpty() && tape(serverLevel).used() > 0 && place > tape(serverLevel).used() + MagneticTape.CELLS_PER_SECOND) {
            set(Key.STOP);
        }
        threaded = !reel.isEmpty() && (key == Key.PLAY || key == Key.RECORD);
        head.run(threaded ? tape(serverLevel) : null, place, speed(), key == Key.RECORD);
        if (key != Key.STOP && level.getGameTime() % 20 == 0) {
            sendData();
        }
    }

    private static double clamp(double place) {
        return Math.max(0, Math.min(MagneticTape.LENGTH, place));
    }

    private MagneticTape tape(ServerLevel level) {
        boolean blank = key == Key.PLAY && !reel.has(VoltaicDataComponents.TAPE_RECORDING.get());
        return blank ? FRESH : recording(level).tape();
    }

    /** What is recorded on the reel; a fresh one gets its number here. */
    private TapeLibrary recording(ServerLevel level) {
        if (recording == null) {
            TapeRecording label = reel.get(VoltaicDataComponents.TAPE_RECORDING.get());
            if (label == null) {
                label = new TapeRecording(UUID.randomUUID(), 0);
                reel.set(VoltaicDataComponents.TAPE_RECORDING.get(), label);
            }
            recording = TapeLibrary.open(level.getServer(), label.id());
        }
        return recording;
    }

    /** Presses a key: the one that was down comes up. */
    public void press(Key pressed, @Nullable Player player) {
        click(pressed == Key.STOP ? 0.8f : 1.1f);
        if (reel.isEmpty() && pressed != Key.STOP) {
            if (player != null) {
                player.displayClientMessage(Component.translatable("voltaic.recorder.no_reel"), true);
            }
            return;
        }
        cued = false;
        set(pressed);
    }

    /** For the players only: a sound of the world's would be the first thing on every tape. */
    private void click(float pitch) {
        if (level instanceof ServerLevel server) {
            server.getServer().getPlayerList().broadcast(null, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                worldPosition.getZ() + 0.5, 16, server.dimension(), new ClientboundSoundPacket(
                    BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.LEVER_CLICK), SoundSource.BLOCKS, worldPosition.getX() + 0.5,
                    worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, 0.3f, pitch, server.random.nextLong()));
        }
    }

    private void set(Key next) {
        if (key == next) {
            return;
        }
        if (key == Key.RECORD) {
            label();
        }
        key = next;
        cued &= next == Key.REWIND;
        level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        notifyUpdate();
    }

    /** Writes on the reel how much of it is used. */
    private void label() {
        TapeRecording label = reel.get(VoltaicDataComponents.TAPE_RECORDING.get());
        if (label != null && recording != null && label.used() != recording.tape().used()) {
            reel.set(VoltaicDataComponents.TAPE_RECORDING.get(), new TapeRecording(label.id(), recording.tape().used()));
            recording.setDirty();
        }
    }

    /** A redstone signal has it play from the start of the tape; when that goes, it stops and winds back. */
    void setPowered(boolean now) {
        if (now == powered) {
            return;
        }
        powered = now;
        setChanged();
        if (reel.isEmpty()) {
            return;
        }
        if (place == 0 && key != Key.RECORD) {
            set(now ? Key.PLAY : Key.STOP);
        } else {
            set(Key.REWIND);
            cued = now;
        }
    }

    // ---- the reel -------------------------------------------------------------------

    /** Puts one reel of those in the player's hand on the deck, and gives back any that was there. */
    void load(Player player, InteractionHand hand) {
        ItemStack fresh = player.getItemInHand(hand).split(1);
        unload(player);
        setReel(fresh);
        level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.7f, 1.2f);
    }

    public void setReel(ItemStack fresh) {
        set(Key.STOP);
        reel = fresh;
        recording = null;
        threaded = false;
        place = 0;
        notifyUpdate();
    }

    void unload(Player player) {
        if (reel.isEmpty()) {
            return;
        }
        ItemStack old = takeReel();
        if (!player.getInventory().add(old)) {
            player.drop(old, false);
        }
        level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.7f, 1.2f);
    }

    public ItemStack takeReel() {
        set(Key.STOP);
        ItemStack old = reel;
        setReel(ItemStack.EMPTY);
        return old;
    }

    void dropReel() {
        if (level != null && !reel.isEmpty()) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                worldPosition.getZ() + 0.5, takeReel());
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        // unloaded: the grid goes on without the shaft that pulled the tape
        if (level instanceof ServerLevel serverLevel
            && LevelGrid.get(serverLevel).device(worldPosition) instanceof TapeHeadDevice head) {
            head.run(null, 0, 0, false);
        }
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    // ---- for the renderer and tests -------------------------------------------------

    public ItemStack reel() {
        return reel;
    }

    /** What is on the reel, which gets its number if it is fresh. */
    public MagneticTape recorded() {
        return recording((ServerLevel) level).tape();
    }

    public Key key() {
        return key;
    }

    public double place() {
        return place;
    }

    /** The place of the tape that is at the head, between the last tick and this one. */
    public double place(float partialTicks) {
        return shown + (place - shown) * partialTicks;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (!reel.isEmpty()) {
            tag.put("Reel", reel.save(registries));
        }
        tag.putString("Key", key.name());
        tag.putDouble("Place", place);
        tag.putBoolean("Cued", cued);
        tag.putBoolean("Powered", powered);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        reel = ItemStack.parseOptional(registries, tag.getCompound("Reel"));
        recording = null;
        threaded = false;
        key = Key.STOP;
        for (Key k : Key.values()) {
            if (k.name().equals(tag.getString("Key")) && !reel.isEmpty()) {
                key = k;
            }
        }
        place = clamp(tag.getDouble("Place"));
        cued = tag.getBoolean("Cued");
        powered = tag.getBoolean("Powered");
        if (!clientPacket) {
            shown = place;
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        if (reel.isEmpty()) {
            tooltip.add(line(Component.translatable("voltaic.recorder.no_reel"), ChatFormatting.GRAY));
            return true;
        }
        tooltip.add(line(reel.getHoverName(), ChatFormatting.GRAY));
        tooltip.add(line(Component.translatable(key.translation()), key == Key.RECORD ? ChatFormatting.RED : ChatFormatting.AQUA));
        TapeRecording label = reel.get(VoltaicDataComponents.TAPE_RECORDING.get());
        double used = Math.max(label == null ? 0 : label.used(), key == Key.RECORD ? place : 0);
        tooltip.add(line(Component.translatable("voltaic.recorder.place", TapeRecording.clock(place),
            TapeRecording.clock(used)), ChatFormatting.GRAY));
        return true;
    }

    private static Component line(net.minecraft.network.chat.MutableComponent text, ChatFormatting style) {
        return Component.literal("     ").append(text.withStyle(style));
    }

    private static Component line(Component text, ChatFormatting style) {
        return line(text.copy(), style);
    }
}
