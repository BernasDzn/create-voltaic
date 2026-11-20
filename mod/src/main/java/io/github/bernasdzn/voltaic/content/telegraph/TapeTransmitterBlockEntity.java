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
package io.github.bernasdzn.voltaic.content.telegraph;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import io.github.bernasdzn.voltaic.VoltaicItems;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The tape transmitter's works: the tape in it, how far it has been fed (Morse units), and
 * whether its ends are glued into a loop that runs round and round (a beacon's call sign).
 */
public class TapeTransmitterBlockEntity extends KineticBlockEntity {
    public static final float STRESS = 1;

    private ItemStack tape = ItemStack.EMPTY;
    private boolean[] units = new boolean[0];
    private double position;
    private boolean loop;
    // client: where the tape was a tick ago, for smooth drawing
    private double shown;

    public TapeTransmitterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public float calculateStressApplied() {
        lastStressApplied = STRESS;
        return STRESS;
    }

    /** Morse units fed per tick at the shaft's speed. */
    private double feedPerTick() {
        return Math.abs(getSpeed()) / 60.0 * MorseTape.UNITS_PER_TURN / 20.0;
    }

    @Override
    public void tick() {
        super.tick();
        shown = position;
        if (level == null || level.isClientSide) {
            if (!tape.isEmpty()) {
                position = advance(position, feedPerTick()); // follow along between syncs
            }
            return;
        }
        boolean closed = false;
        if (!tape.isEmpty() && getSpeed() != 0 && (loop || position < units.length)) {
            double du = feedPerTick();
            closed = MorseTape.markIn(units, position, position + du, loop);
            position = advance(position, du);
            if (level.getGameTime() % 20 == 0) {
                sendData();
            }
            if (!loop && position >= units.length) {
                sendData(); // the end of the tape ran out of the reader
            }
        }
        BlockState state = getBlockState();
        if (state.getValue(TapeTransmitterBlock.POWERED) != closed) {
            level.setBlock(worldPosition, state.setValue(TapeTransmitterBlock.POWERED, closed), Block.UPDATE_ALL);
            if (closed) {
                level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.12f, 2.0f);
            }
        }
    }

    private double advance(double p, double du) {
        double n = p + du;
        if (loop && units.length > 0) {
            n %= units.length;
        } else {
            n = Math.min(n, units.length);
        }
        return n;
    }

    /** Puts the punched tape in the player's hand into the reader, taking out any there. */
    void load(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        ItemStack old = tape;
        tape = held.split(1);
        if (!old.isEmpty() && !player.getInventory().add(old)) {
            player.drop(old, false);
        }
        units = MorseTape.units(MorseTape.holes(tape));
        position = 0;
        level.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.7f, 1.3f);
        notifyUpdate();
    }

    /** An empty hand: sneaking, glue the tape's ends into a loop (or cut it); otherwise take the tape out. */
    void handle(Player player) {
        if (tape.isEmpty()) {
            return;
        }
        if (player.isShiftKeyDown()) {
            loop = !loop;
            player.displayClientMessage(Component.translatable(loop ? "voltaic.tape.looped" : "voltaic.tape.unlooped")
                .withStyle(ChatFormatting.GOLD), true);
            notifyUpdate();
            return;
        }
        if (!player.getInventory().add(tape)) {
            player.drop(tape, false);
        }
        tape = ItemStack.EMPTY;
        units = new boolean[0];
        position = 0;
        loop = false;
        notifyUpdate();
    }

    void dropTape() {
        if (level != null && !tape.isEmpty()) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                worldPosition.getZ() + 0.5, tape);
            tape = ItemStack.EMPTY;
        }
    }

    // ---- for the renderer ----
    public String holes() {
        return MorseTape.holes(tape);
    }

    public boolean hasTape() {
        return !tape.isEmpty();
    }

    /** Morse units fed, between the last tick and this one. */
    public double position(float partialTicks) {
        if (units.length == 0) {
            return 0;
        }
        double d = position - shown;
        if (loop && d < 0) {
            d += units.length;
        }
        return shown + d * partialTicks;
    }

    public boolean looped() {
        return loop;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (!tape.isEmpty()) {
            tag.put("Tape", tape.save(registries));
        }
        tag.putDouble("Position", position);
        tag.putBoolean("Loop", loop);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        tape = tag.contains("Tape") ? ItemStack.parseOptional(registries, tag.getCompound("Tape")) : ItemStack.EMPTY;
        if (!tape.is(VoltaicItems.PUNCHED_TAPE.get())) {
            tape = ItemStack.EMPTY;
        }
        units = MorseTape.units(MorseTape.holes(tape));
        position = tag.getDouble("Position");
        loop = tag.getBoolean("Loop");
        if (!clientPacket) {
            shown = position;
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        if (tape.isEmpty()) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.tape_none")
                .withStyle(ChatFormatting.GRAY)));
            return true;
        }
        int done = units.length == 0 ? 100 : (int) Math.round(100 * Math.min(1, position / units.length));
        tooltip.add(Component.literal("     ").append(Component.translatable(loop ? "voltaic.goggles.tape_loop"
            : "voltaic.goggles.tape_fed", done).withStyle(ChatFormatting.AQUA)));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.tape_speed",
            String.format(Locale.ROOT, "%.1f", MorseTape.wordsPerMinute(getSpeed()))).withStyle(ChatFormatting.GRAY)));
        return true;
    }
}
