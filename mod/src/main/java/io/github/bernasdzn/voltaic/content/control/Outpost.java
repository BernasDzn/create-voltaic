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

import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.telecontrol.Order;
import io.github.bernasdzn.voltaic.solver.telecontrol.OutstationDevice;
import io.github.bernasdzn.voltaic.solver.telecontrol.Reading;
import io.github.bernasdzn.voltaic.solver.telecontrol.SenseDevice;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

/**
 * An outstation with what it stands at, and the label a control room has put on it. It goes on while its chunk is asleep: the grid
 * keeps these, not the block.
 */
public final class Outpost {
    public static final int LONGEST_NAME = 24;
    /** Ticks between two looks at what it stands at. */
    private static final int LOOKS = 3;

    final BlockPos pos;
    private BlockPos target;
    private ResourceLocation block;
    @Nullable
    private Reading before;

    // ---- the label
    private String name = "";
    /** Whether it takes its part of the load with the other machines. */
    private boolean shares;
    /** Which feeder is given up first when there isn't enough for all: 1 first, 0 never. */
    private int gives;
    /** Where the outstation is, from this one, whose knob works this machine; null: whichever its wires say. */
    @Nullable
    private BlockPos hand;

    Outpost(BlockPos pos, BlockPos target, ResourceLocation block) {
        this.pos = pos.immutable();
        this.target = target.immutable();
        this.block = block;
    }

    static Outpost at(ServerLevel level, BlockPos pos, BlockPos target) {
        return new Outpost(pos, target, id(level, target));
    }

    private static ResourceLocation id(ServerLevel level, BlockPos pos) {
        return BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
    }

    /** The outstation's chunk is loaded, and so is what it stands at: what is that now? */
    void look(ServerLevel level, BlockPos now) {
        target = now.immutable();
        block = id(level, now);
    }

    public BlockPos pos() {
        return pos;
    }

    public BlockPos target() {
        return target;
    }

    /** What stands there. */
    public Block block() {
        return BuiltInRegistries.BLOCK.getOptional(block).orElse(Blocks.AIR);
    }

    public ResourceLocation blockId() {
        return block;
    }

    public String name() {
        return name;
    }

    public boolean shares() {
        return shares;
    }

    public int gives() {
        return gives;
    }

    @Nullable
    public BlockPos hand() {
        return hand == null ? null : pos.offset(hand);
    }

    void setName(String n) {
        name = n.length() > LONGEST_NAME ? n.substring(0, LONGEST_NAME) : n;
    }

    void setShares(boolean s) {
        shares = s;
    }

    void setGives(int g) {
        gives = Math.max(0, Math.min(9, g));
    }

    void setHand(@Nullable BlockPos at) {
        hand = at == null ? null : at.subtract(pos);
    }

    // ---- at work -----------------------------------------------------------------------

    void service(ServerLevel level, LevelGrid grid) {
        if (!(grid.device(pos) instanceof OutstationDevice station) || !(grid.auxDevice(pos) instanceof SenseDevice sense)) {
            return;
        }
        Device there = grid.device(target);
        if (sense.aim(Instruments.inline(grid, there))) {
            grid.grid().relink(List.of(sense));
        }
        Order order = station.takeOrder();
        if (order != null) {
            Instruments.obey(level, grid, target, order);
        }
        if (order != null || before == null || station.isAwake() && (level.getGameTime() + pos.asLong()) % LOOKS == 0) {
            before = Instruments.read(level, grid, target, block(), sense);
            station.observe(before);
        }
    }

    // ---- saving ------------------------------------------------------------------------

    /** The label alone: what a schematic takes along. */
    void saveLabel(CompoundTag t) {
        if (!name.isEmpty()) {
            t.putString("Name", name);
        }
        if (shares) {
            t.putBoolean("Shares", true);
        }
        if (gives > 0) {
            t.putInt("Gives", gives);
        }
        if (hand != null) {
            t.putLong("Hand", hand.asLong());
        }
    }

    void loadLabel(CompoundTag t) {
        setName(t.getString("Name"));
        shares = t.getBoolean("Shares");
        setGives(t.getInt("Gives"));
        hand = t.contains("Hand") ? BlockPos.of(t.getLong("Hand")) : null;
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putLong("Pos", pos.asLong());
        t.putLong("Target", target.asLong());
        t.putString("Block", block.toString());
        saveLabel(t);
        return t;
    }

    @Nullable
    static Outpost load(CompoundTag t) {
        ResourceLocation block = ResourceLocation.tryParse(t.getString("Block"));
        if (block == null) {
            return null;
        }
        Outpost o = new Outpost(BlockPos.of(t.getLong("Pos")), BlockPos.of(t.getLong("Target")), block);
        o.loadLabel(t);
        return o;
    }
}
