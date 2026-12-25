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
package io.github.bernasdzn.voltaic.content.bus;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.BusBlock;
import io.github.bernasdzn.voltaic.grid.Buses;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.board.Keyboard;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Hands what a player types at the keyboard to the bus, and knows which screen is on the same one. */
public class KeyboardBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    /** How far from the keyboard a player may be and still type on it, blocks. */
    public static final double REACH = 8;
    private static final int LOOK_TICKS = 10;

    /** Whether the keyboard is on a bus, and the home of the largest screen there. Synced. */
    private boolean onBus;
    @Nullable
    private BlockPos screen;
    /** Who holds keys down. */
    @Nullable
    private UUID holder;
    private int held;

    public KeyboardBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    public boolean onBus() {
        return onBus;
    }

    /** The home of the screen on the same bus, or null. */
    @Nullable
    public BlockPos screen() {
        return screen;
    }

    /** Server: the keyboard of the bus, or null while this is on none. */
    @Nullable
    public Keyboard keys() {
        return level instanceof ServerLevel server && LevelGrid.get(server).buses().fitting(worldPosition) instanceof Keyboard k ? k : null;
    }

    @Override
    public void initialize() {
        super.initialize();
        if (level instanceof ServerLevel && keys() == null) {
            BusBlock.changed(level, worldPosition);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (held != 0 && !(server.getPlayerByUUID(holder) instanceof ServerPlayer p && near(p))) {
            hold(null, 0);
        }
        if (server.getGameTime() % LOOK_TICKS == 0) {
            Buses.Bus bus = LevelGrid.get(server).buses().at(worldPosition);
            BlockPos now = bus == null ? null : bus.screen();
            if (onBus != (bus != null) || !Objects.equals(now, screen)) {
                onBus = bus != null;
                screen = now;
                sendData();
            }
        }
    }

    public boolean near(ServerPlayer p) {
        return p.distanceToSqr(worldPosition.getCenter()) < REACH * REACH;
    }

    /**
     * What a player did at the keyboard: keys struck ({@code text}, a letter for each), or a text fed in from
     * their clipboard, and the keys they hold down now.
     */
    public void type(ServerPlayer player, String text, boolean pasted, int holding) {
        Keyboard k = keys();
        if (k == null || !near(player)) {
            return;
        }
        if (pasted) {
            k.feed(struck(text));
        } else {
            text.chars().forEach(k::strike);
        }
        if (!text.isEmpty()) {
            level.playSound(player, worldPosition, SoundEvents.WOODEN_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.12f, 1.8f + 0.2f * level.random.nextFloat());
        }
        hold(player, holding);
    }

    /** The keys to press for a text: a letter's key alone gives the capital, as on any home computer, and with SHIFT the small one. */
    private static String struck(String text) {
        StringBuilder keys = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            keys.append(c < 128 && Character.isLetter(c) ? (char) (c ^ 32) : c);
        }
        return keys.toString();
    }

    private void hold(@Nullable ServerPlayer player, int holding) {
        held = holding;
        holder = player == null ? null : player.getUUID();
        Keyboard k = keys();
        if (k != null) {
            k.hold(holding);
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putBoolean("OnBus", onBus);
            if (screen != null) {
                tag.putLong("Screen", screen.asLong());
            }
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            onBus = tag.getBoolean("OnBus");
            screen = tag.contains("Screen") ? BlockPos.of(tag.getLong("Screen")) : null;
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        if (onBus) {
            return false;
        }
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.no_bus").withStyle(ChatFormatting.GOLD)));
        return true;
    }
}
