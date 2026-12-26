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

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.Create;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import io.github.bernasdzn.voltaic.solver.board.LinkPort;
import io.github.bernasdzn.voltaic.util.Placement;
import java.util.ArrayList;
import java.util.List;
import net.createmod.catnip.data.Couple;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Sends and hears on sixteen of the frequencies of Create's Redstone Links: the first half of each is the item in its slot, the
 * second the dye of the channel, from white, the first, to black.
 */
public class LinkPortBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private final PortSocket<LinkPort> socket = new PortSocket<>(this, LinkPort.class);
    private final int[] in = new int[LinkPort.CHANNELS], out = new int[LinkPort.CHANNELS];
    private final List<End> ends = new ArrayList<>();
    private FilteringBehaviour family;
    private boolean news;
    /** Not in its first tick: when a world is loaded, some of those it hears have yet to join the network then. */
    private boolean awake;

    public LinkPortBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(family = new FilteringBehaviour(this, new Slot()).withCallback(s -> tuneIn()));
        family.setLabel(Component.translatable("voltaic.link_port.family"));
    }

    /** The dye that stands for channel {@code n} (from 0). */
    public static DyeColor dye(int n) {
        return DyeColor.byId(n);
    }

    /** One channel in one direction, as Create's links see it. */
    private final class End implements IRedstoneLinkable {
        private final int channel;
        private final boolean hears;
        private final Couple<Frequency> key;

        End(int channel, boolean hears) {
            this.channel = channel;
            this.hears = hears;
            key = Couple.create(Frequency.of(family.getFilter()), Frequency.of(new ItemStack(DyeItem.byColor(dye(channel)))));
        }

        @Override
        public int getTransmittedStrength() {
            return hears ? 0 : out[channel];
        }

        @Override
        public void setReceivedStrength(int strength) {
            if (in[channel] != strength) {
                in[channel] = strength;
                news = true;
            }
        }

        @Override
        public boolean isListening() {
            return hears;
        }

        @Override
        public boolean isAlive() {
            return ends.contains(this) && !isRemoved() && !isChunkUnloaded();
        }

        @Override
        public Couple<Frequency> getNetworkKey() {
            return key;
        }

        @Override
        public BlockPos getLocation() {
            return worldPosition;
        }
    }

    /** Leaves the frequencies it was on, and joins those of the item in its slot. */
    private void tuneIn() {
        if (level == null || level.isClientSide) {
            return;
        }
        leave();
        for (int n = 0; n < LinkPort.CHANNELS; n++) {
            End ear = new End(n, true), mouth = new End(n, false);
            ends.add(ear);
            ends.add(mouth);
            // (a network tells those that listen when somebody who sends joins)
            Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(level, ear);
            Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(level, mouth);
        }
    }

    /** Before anything in the chunks that are loaded with it has had its first tick: a link that listens finds what is sent there. */
    @Override
    public void onLoad() {
        super.onLoad();
        tuneIn();
    }

    private void leave() {
        List<End> old = List.copyOf(ends);
        ends.clear();
        old.forEach(e -> Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(level, e));
    }

    @Override
    public void initialize() {
        super.initialize();
        socket.initialize();
    }

    @Override
    public void invalidate() {
        if (level != null && !level.isClientSide) {
            if (isChunkUnloaded()) {
                ends.clear(); // (the lines stay as they are: the port only sleeps, and says the same when it is back)
            } else {
                leave();
            }
        }
        super.invalidate();
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide) {
            return;
        }
        LinkPort port = socket.port();
        for (int n = 0; n < LinkPort.CHANNELS; n++) {
            int now = port == null ? 0 : port.sent(n);
            if (now != out[n]) {
                out[n] = now;
                news = true;
                Create.REDSTONE_LINK_NETWORK_HANDLER.updateNetworkOf(level, ends.get(2 * n + 1));
            }
            if (port != null && awake) {
                port.hear(n, in[n]);
            }
        }
        awake = true;
        socket.tick(news);
        if (level.getGameTime() % 10 == 0) {
            news = false;
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putIntArray("Out", out.clone());
        if (clientPacket) {
            tag.putIntArray("In", in.clone());
            socket.write(tag);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        int[] sent = tag.getIntArray("Out");
        System.arraycopy(sent, 0, out, 0, Math.min(sent.length, out.length));
        if (clientPacket) {
            int[] heard = tag.getIntArray("In");
            System.arraycopy(heard, 0, in, 0, Math.min(heard.length, in.length));
            socket.read(tag);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        socket.addToTooltip(tooltip);
        boolean any = false;
        for (int n = 0; n < LinkPort.CHANNELS; n++) {
            if (in[n] == 0 && out[n] == 0) {
                continue;
            }
            any = true;
            PortSocket.line(tooltip, Component.literal(n + 1 + ": ").withStyle(ChatFormatting.GRAY)
                .append(Component.translatable("color.minecraft." + dye(n).getName()).withStyle(ChatFormatting.WHITE))
                .append(Component.translatable(out[n] > 0 ? "voltaic.goggles.link_port.sends" : "voltaic.goggles.link_port.hears",
                    Math.max(in[n], out[n])).withStyle(ChatFormatting.AQUA)));
        }
        if (!any) {
            PortSocket.line(tooltip, Component.translatable("voltaic.goggles.link_port.quiet").withStyle(ChatFormatting.GRAY));
        }
        return true;
    }

    /** The slot for the item, low on its front. */
    private static final class Slot extends ValueBoxTransform {
        @Override
        public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
            return VecHelper.rotateCentered(VecHelper.voxelSpace(8, 4, 15.75), angle(state), Direction.Axis.Y);
        }

        @Override
        public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
            TransformStack.of(ms).rotateYDegrees(angle(state) + 180);
        }

        private static float angle(BlockState state) {
            return AngleHelper.horizontalAngle(state.getValue(Placement.HORIZONTAL_FACING));
        }
    }
}
