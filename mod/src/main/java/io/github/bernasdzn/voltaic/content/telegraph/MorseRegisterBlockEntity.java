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

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.solver.grid.device.RelayLink;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.Containers;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The register's armature, clockwork and paper. The clockwork draws a tick's worth of
 * paper past the inking wheel each tick it runs, so a mark's length on the paper is its
 * length in time; it starts with a mark and runs down {@link #RUN_DOWN} ticks after the last.
 */
public class MorseRegisterBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    /** Ticks the clockwork runs on after the last mark. */
    public static final int RUN_DOWN = 60;
    /** Ticks of the inked strip sent to watching clients, for the renderer. */
    public static final int SHOWN = 64;

    private final StringBuilder ink = new StringBuilder();
    private int paperLeft;
    private int idle = RUN_DOWN;
    private boolean armature;
    private float coilCurrent, coilVoltage, ratedCurrent;
    // client
    private String shownInk = "";
    private boolean shownRunning;

    public MorseRegisterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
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
        if (!(level instanceof ServerLevel)) {
            if (shownRunning && level != null) {
                shownInk = (shownInk + (armature ? '1' : '0'));
                if (shownInk.length() > SHOWN) {
                    shownInk = shownInk.substring(shownInk.length() - SHOWN);
                }
            }
            return;
        }
        boolean picked = false;
        if (GridBlockEntityHelper.device(this) instanceof RelayLink.Coil coil) {
            picked = coil.link().isPickedUp();
            coilCurrent = (float) coil.current();
            coilVoltage = (float) coil.voltage();
            ratedCurrent = (float) coil.link().ratedCoilCurrent();
        }
        boolean down = picked || level.hasNeighborSignal(worldPosition);
        boolean changed = down != armature;
        if (changed) {
            armature = down;
            level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.2f,
                down ? 1.9f : 1.6f);
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        boolean wasRunning = running();
        if (down && paperLeft > 0) {
            idle = 0;
        }
        if (running()) {
            ink.append(down ? '1' : '0');
            paperLeft--;
            if (!down) {
                idle++;
            }
            if (paperLeft <= 0) {
                idle = RUN_DOWN;
            }
            setChanged();
        }
        if (changed || wasRunning != running() || running() && level.getGameTime() % 10 == 0) {
            sendData();
        }
    }

    /** The clockwork is drawing paper. */
    public boolean running() {
        return paperLeft > 0 && idle < RUN_DOWN;
    }

    public boolean armatureDown() {
        return armature;
    }

    void loadPaper(Player player, ItemStack stack) {
        if (paperLeft > MorseTape.ROLL_TICKS / 10) {
            player.displayClientMessage(Component.translatable("voltaic.tape.register_has_paper")
                .withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        paperLeft = MorseTape.ROLL_TICKS;
        level.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.7f, 1.0f);
        notifyUpdate();
    }

    /** Tears off what has been inked, as an inked tape, trimmed of the clean paper at its end. */
    void tearOff(Player player) {
        ItemStack tape = inkedTape();
        if (tape.isEmpty()) {
            player.displayClientMessage(Component.translatable(paperLeft > 0 ? "voltaic.tape.register_blank"
                : "voltaic.tape.register_no_paper").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        idle = RUN_DOWN;
        if (!player.getInventory().add(tape)) {
            player.drop(tape, false);
        }
        level.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8f, 1.5f);
        notifyUpdate();
    }

    /** Cuts off what has been written, with a little clean tape at each end; empty if there is nothing. */
    private ItemStack inkedTape() {
        int end = ink.lastIndexOf("1");
        if (end < 0) {
            return ItemStack.EMPTY;
        }
        int start = Math.max(0, ink.indexOf("1") - 10);
        ItemStack tape = new ItemStack(VoltaicItems.INKED_TAPE.get());
        tape.set(VoltaicDataComponents.TAPE_INK.get(), ink.substring(start, Math.min(ink.length(), end + 11)));
        ink.setLength(0);
        return tape;
    }

    /** Broken: the message it took down is kept, and a roll it hasn't started. */
    @Override
    public void destroy() {
        super.destroy();
        if (level == null) {
            return;
        }
        Vec3 c = Vec3.atCenterOf(worldPosition);
        Containers.dropItemStack(level, c.x, c.y, c.z, inkedTape());
        if (paperLeft == MorseTape.ROLL_TICKS) {
            Containers.dropItemStack(level, c.x, c.y, c.z, new ItemStack(VoltaicItems.PAPER_TAPE.get()));
        }
        paperLeft = 0;
    }

    /** On the server: all of the strip that hasn't been torn off, a tick a letter ('1' inked). */
    public CharSequence ink() {
        return ink;
    }

    // ---- for the renderer ----
    /** The last {@link #SHOWN} ticks of paper, the newest last ('1' inked). */
    public String recentInk() {
        return shownInk;
    }

    public boolean hasPaper() {
        return paperLeft > 0;
    }

    public boolean shownRunning() {
        return shownRunning;
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Paper", paperLeft);
        tag.putBoolean("Armature", armature);
        tag.putBoolean("Running", running());
        if (clientPacket) {
            tag.putString("Ink", ink.substring(Math.max(0, ink.length() - SHOWN)));
            tag.putFloat("CoilI", coilCurrent);
            tag.putFloat("CoilV", coilVoltage);
            tag.putFloat("CoilRated", ratedCurrent);
        } else {
            tag.putString("Ink", ink.toString());
            tag.putInt("Idle", idle);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        paperLeft = tag.getInt("Paper");
        armature = tag.getBoolean("Armature");
        if (clientPacket) {
            shownInk = tag.getString("Ink");
            shownRunning = tag.getBoolean("Running");
            coilCurrent = tag.getFloat("CoilI");
            coilVoltage = tag.getFloat("CoilV");
            ratedCurrent = tag.getFloat("CoilRated");
        } else {
            ink.setLength(0);
            ink.append(tag.getString("Ink"));
            idle = tag.contains("Idle") ? tag.getInt("Idle") : RUN_DOWN;
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        tooltip.add(Component.literal("     ").append(Component.translatable(
            armature ? "voltaic.goggles.register_down" : "voltaic.goggles.register_up")
            .withStyle(armature ? ChatFormatting.GREEN : ChatFormatting.GRAY)));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.relay_coil",
            Units.si(coilVoltage, "V"), Units.si(coilCurrent, "A"), Units.si(ratedCurrent, "A"))
            .withStyle(ChatFormatting.AQUA)));
        tooltip.add(Component.literal("     ").append(paperLeft > 0
            ? Component.translatable("voltaic.goggles.register_paper",
                String.format(Locale.ROOT, "%.0f", paperLeft / 20.0)).withStyle(ChatFormatting.GRAY)
            : Component.translatable("voltaic.goggles.register_no_paper").withStyle(ChatFormatting.GOLD)));
        return true;
    }
}
