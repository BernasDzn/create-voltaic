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
package io.github.bernasdzn.voltaic.client.guide;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import io.github.bernasdzn.voltaic.client.ClientCables;
import io.github.bernasdzn.voltaic.content.wire.WireSpoolItem;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.guide.RigPart;
import io.github.bernasdzn.voltaic.network.CableSyncPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The block the player opened the guide from, as it is now: what goggles read on it, and what
 * each of its terminals is wired to.
 */
final class ThisOne extends Element {
    private final BlockPos pos;
    private List<FormattedCharSequence> left = List.of();
    private List<FormattedCharSequence> right = List.of();
    private int half;

    ThisOne(PageMaker maker, BlockPos pos) {
        this.pos = pos;
        above = 10;
    }

    @Override
    protected int layout(int width) {
        half = (width - 26) / 2;
        read();
        return 24 + Math.max(left.size(), right.size()) * 10;
    }

    private void read() {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        List<FormattedCharSequence> readings = new ArrayList<>();
        List<FormattedCharSequence> wires = new ArrayList<>();
        BlockState state = level == null ? null : level.getBlockState(pos);
        if (state != null) {
            List<Component> lines = new ArrayList<>();
            if (level.getBlockEntity(pos) instanceof IHaveGoggleInformation g) {
                g.addToGoggleTooltip(lines, false);
            }
            for (Component line : lines) {
                readings.addAll(mc.font.split(line, half));
            }
            if (state.getBlock() instanceof ElectricalBlock block) {
                for (int t : RigPart.terminals(block, state)) {
                    wires.addAll(mc.font.split(wired(level, state, block, t), half));
                }
            }
        }
        left = readings;
        right = wires;
    }

    /** "Line: Dynamo +, 3.2 m" or "Line: nothing" for terminal {@code t}. */
    private Component wired(Level level, BlockState state, ElectricalBlock block, int t) {
        MutableComponent out = WireSpoolItem.terminalName(level, pos, state, block, t).copy()
            .withStyle(s -> s.withColor(Look.BRASS & 0xFFFFFF));
        for (CableSyncPayload.Entry c : ClientCables.get()) {
            boolean a = c.a() == pos.asLong() && c.termA() == t;
            if (!a && !(c.b() == pos.asLong() && c.termB() == t)) {
                continue;
            }
            BlockPos far = BlockPos.of(a ? c.b() : c.a());
            BlockState there = level.getBlockState(far);
            MutableComponent end = there.getBlock().getName();
            if (there.getBlock() instanceof ElectricalBlock b) {
                end.append(" ").append(WireSpoolItem.terminalName(level, far, there, b, a ? c.termB() : c.termA()));
            }
            return out.append(Component.literal("  ").append(end).withStyle(s -> s.withColor(Look.TEXT & 0xFFFFFF)));
        }
        return out.append(Component.literal("  ").append(Component.translatable("voltaic.guide.unwired"))
            .withStyle(s -> s.withColor(Look.FAINT & 0xFFFFFF)));
    }

    @Override
    void tick() {
        int was = Math.max(left.size(), right.size());
        read();
        stale |= Math.max(left.size(), right.size()) != was;
    }

    @Override
    void draw(Canvas c) {
        c.sprite("card", x, y, w, h);
        c.text(Component.translatable("voltaic.guide.this_one", pos.getX(), pos.getY(), pos.getZ()), x + 8, y + 6,
            Look.BRASS);
        for (int i = 0; i < left.size(); i++) {
            c.text(left.get(i), x + 8, y + 18 + 10 * i, Look.TEXT);
        }
        for (int i = 0; i < right.size(); i++) {
            c.text(right.get(i), x + 18 + half, y + 18 + 10 * i, Look.TEXT);
        }
    }
}
