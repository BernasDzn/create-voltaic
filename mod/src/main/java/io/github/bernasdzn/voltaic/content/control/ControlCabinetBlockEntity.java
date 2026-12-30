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
package io.github.bernasdzn.voltaic.content.control;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.content.control.ControlView.Unit;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.guide.Numbers;
import io.github.bernasdzn.voltaic.network.ControlNewsPayload;
import io.github.bernasdzn.voltaic.network.ControlOrderPayload;
import io.github.bernasdzn.voltaic.solver.telecontrol.ControlRoomLink;
import io.github.bernasdzn.voltaic.solver.telecontrol.Order;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** The cabinet: the room's brains on the server, and on a client what they know. */
public class ControlCabinetBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private static final int NEWS = 10, BELL = 40;
    /** Ticks for which a board counts that hasn't said that it is there. */
    private static final int BOARDS = 60;

    private final ControlRoom room = new ControlRoom();
    /** The boards it lights, by their top left block: how many blocks, and when they last said so. */
    private final Map<BlockPos, long[]> boards = new HashMap<>();
    private int lit;
    private byte[] sent = new byte[0];
    private int comparator;
    /** The picture it was saved with, for a client that has no more of it than that: a schematic, or a page of the guide. */
    @Nullable
    private CompoundTag shown;

    public ControlCabinetBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    /** What the room knows; on a client, what it was told. */
    public ControlView view() {
        if (shown != null && level != null) {
            if (level.isClientSide) {
                room.view.load(shown, level.registryAccess());
            }
            shown = null;
        }
        return room.view;
    }

    ControlRoom room() {
        return room;
    }

    @Nullable
    ControlRoomLink link() {
        return GridBlockEntityHelper.device(this) instanceof ControlRoomLink.Line line ? line.link() : null;
    }

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    /** A board of so many blocks hangs on this cabinet. */
    void lights(BlockPos board, int blocks) {
        boards.put(board.immutable(), new long[] {blocks, level.getGameTime()});
    }

    public int boardBlocks() {
        return lit;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        long now = server.getGameTime(), turn = now + worldPosition.asLong();
        if (Math.floorMod(turn, ControlRoom.LOOK) != 0) {
            return;
        }
        ControlRoomLink link = link();
        if (link == null) {
            return;
        }
        boards.values().removeIf(b -> now - b[1] > BOARDS);
        int blocks = (int) boards.values().stream().mapToLong(b -> b[0]).sum();
        if (blocks != lit) {
            lit = blocks;
            room.changed = true;
        }
        link.supply().setBoards(blocks);
        int before = room.view.alarms;
        room.look(server, LevelGrid.get(server), link);
        if (room.view.alarms > before || room.view.alarms > 0 && Math.floorMod(turn, BELL) < ControlRoom.LOOK) {
            server.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.5f, 1.6f);
        }
        ControlCabinetBlock.Lamp lamp = room.view.alarms > 0 && room.view.isOn() ? ControlCabinetBlock.Lamp.ALARM : switch (room.view.status) {
            case OFF -> ControlCabinetBlock.Lamp.OFF;
            case SHORTED, ALONE -> ControlCabinetBlock.Lamp.LONELY;
            case RUNNING -> ControlCabinetBlock.Lamp.RUNNING;
        };
        if (getBlockState().getValue(ControlCabinetBlock.LAMP) != lamp) {
            level.setBlock(worldPosition, getBlockState().setValue(ControlCabinetBlock.LAMP, lamp), Block.UPDATE_CLIENTS);
        }
        int says = Math.min(15, room.view.alarms);
        if (says != comparator) {
            comparator = says;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        if (room.changed) {
            room.changed = false;
            sent = room.view.news();
            setChanged();
            sendData();
        } else if (Math.floorMod(turn, NEWS) == 0) {
            byte[] news = room.view.news();
            if (!Arrays.equals(news, sent)) {
                tell(news);
            }
        }
    }

    /** Lets the players see at once what a hand has just done. */
    void tell(byte[] news) {
        sent = news;
        PacketDistributor.sendToPlayersTrackingChunk((ServerLevel) level, new ChunkPos(worldPosition), new ControlNewsPayload(worldPosition, news));
    }

    /** Client. */
    public void receive(byte[] news) {
        room.view.read(news);
    }

    // ---- what a hand does ------------------------------------------------------------------------

    boolean touch(int station) {
        ControlRoomLink link = link();
        if (link == null || !room.touch(link, station, level.getGameTime())) {
            return false;
        }
        level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.2f, 1.4f);
        tell(room.view.news());
        return true;
    }

    /** Turns the knob that works a station's machine. */
    void turn(int station, int to) {
        ControlRoomLink link = link();
        Unit u = room.view.turned(room.view.unit(station));
        if (link != null && u != null && to >= 0 && to <= u.reading.dialLast()) {
            room.order(link, u, new Order(Order.What.TURN, to), level.getGameTime());
        }
    }

    /** Something done at the window. */
    public void act(ControlOrderPayload p) {
        ControlRoomLink link = link();
        if (link == null) {
            return;
        }
        long now = level.getGameTime();
        Unit u = room.view.unit(p.station());
        Outpost post = room.post(p.station());
        switch (p.what()) {
            case SELECT -> {
                room.view.selected = u == null ? 0 : u.number;
                room.view.armed = 0;
            }
            case OPEN, CLOSE -> {
                if (u != null) {
                    room.order(link, u, new Order(p.what() == ControlOrderPayload.What.OPEN ? Order.What.OPEN : Order.What.CLOSE, 0), now);
                }
            }
            case TURN -> turn(p.station(), p.value());
            case NAME -> {
                if (post != null) {
                    post.setName(net.minecraft.util.StringUtil.filterText(p.text()).strip());
                }
            }
            case SHARES -> {
                if (post != null) {
                    post.setShares(p.value() != 0);
                }
            }
            case GIVES -> {
                if (post != null) {
                    post.setGives(p.value());
                }
            }
            case HAND -> room.setHand(p.station(), p.value());
            case ACKNOWLEDGE -> room.acknowledge();
            case SHARING -> room.view.sharing = p.value() != 0;
            case SHEDDING -> room.view.shedding = p.value() != 0;
            case HOLD -> room.view.hold = Math.max(0, Math.min(5000, p.value() / 10f));
        }
        room.look((ServerLevel) level, LevelGrid.get((ServerLevel) level), link);
        setChanged();
        if (!room.changed) {
            tell(room.view.news());
        }
    }

    // ---- saving -------------------------------------------------------------------------------------

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            room.view.save(tag, registries);
            tag.putInt("Boards", lit);
            return;
        }
        room.view.saveLog(tag, registries);
        tag.putBoolean("Sharing", room.view.sharing);
        tag.putBoolean("Shedding", room.view.shedding);
        tag.putFloat("Hold", room.view.hold);
        tag.putFloat("Nominal", room.view.nominal);
        tag.putInt("Alarms", room.view.alarms);
        tag.putIntArray("Shed", room.shedNow());
        CompoundTag picture = new CompoundTag();
        room.view.save(picture, registries);
        picture.remove("Log");
        tag.put("Picture", picture);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            room.view.load(tag, registries);
            lit = tag.getInt("Boards");
            return;
        }
        room.view.loadLog(tag, registries);
        room.view.sharing = tag.getBoolean("Sharing");
        room.view.shedding = tag.getBoolean("Shedding");
        room.view.hold = tag.getFloat("Hold");
        room.view.nominal = tag.getFloat("Nominal");
        room.view.alarms = tag.getInt("Alarms");
        room.restoreShed(tag.getIntArray("Shed"));
        shown = tag.contains("Picture") ? tag.getCompound("Picture") : null;
    }

    // ---- goggles --------------------------------------------------------------------------------------

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        ControlView v = view();
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        switch (v.status()) {
            case OFF -> OutstationBlockEntity.line(tooltip, v.overVolts() ? "voltaic.goggles.control_cabinet.over_volts" : "voltaic.goggles.control_cabinet.off",
                v.overVolts() ? ChatFormatting.RED : ChatFormatting.DARK_GRAY, (int) ControlRoomLink.LEAST_SUPPLY, (int) ControlRoomLink.MOST_SUPPLY);
            case SHORTED -> OutstationBlockEntity.line(tooltip, "voltaic.goggles.control_cabinet.shorted", ChatFormatting.RED);
            case ALONE -> OutstationBlockEntity.line(tooltip, "voltaic.goggles.control_cabinet.alone", ChatFormatting.GOLD);
            case RUNNING -> OutstationBlockEntity.line(tooltip, "voltaic.goggles.control_cabinet.running", ChatFormatting.GREEN,
                v.units().stream().filter(Unit::heard).count(), v.units().size());
        }
        if (v.isOn()) {
            OutstationBlockEntity.line(tooltip, v.onMains() ? "voltaic.goggles.control_cabinet.fed" : "voltaic.goggles.control_cabinet.battery",
                v.onMains() ? ChatFormatting.AQUA : ChatFormatting.GOLD, Numbers.of(v.watts(), "W"), Math.round(100 * v.reserve()));
            if (v.alarms() > 0) {
                OutstationBlockEntity.line(tooltip, "voltaic.goggles.control_cabinet.alarms", ChatFormatting.RED, v.alarms());
            }
        }
        return true;
    }
}
