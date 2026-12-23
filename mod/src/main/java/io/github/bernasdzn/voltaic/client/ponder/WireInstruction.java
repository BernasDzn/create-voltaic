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
package io.github.bernasdzn.voltaic.client.ponder;

import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.instruction.TickingInstruction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A wire in a Ponder scene: a sagging line between two block terminals. The ends are read
 * from the blocks' own terminal anchors every tick, so the wire lands on the right post
 * whatever the block's model or facing.
 */
public class WireInstruction extends TickingInstruction {
    public static final int PLUS = 0xD8473A;
    public static final int MINUS = 0x3F6FD8;
    public static final int LINE = 0xE0A040;
    public static final int AC = 0x9A6BD8;

    private static final int SEGMENTS = 10;

    private final BlockPos a;
    private final int ta;
    /** How far the first block's section has been moved from where the block stands in the scene. */
    private final Vec3 moved;
    private final BlockPos b;
    private final int tb;
    private final int color;
    private final Object slot = new Object();

    public WireInstruction(BlockPos a, int ta, BlockPos b, int tb, int color, int ticks) {
        this(a, ta, Vec3.ZERO, b, tb, color, ticks);
    }

    public WireInstruction(BlockPos a, int ta, Vec3 moved, BlockPos b, int tb, int color, int ticks) {
        super(false, ticks);
        this.a = a;
        this.ta = ta;
        this.moved = moved;
        this.b = b;
        this.tb = tb;
        this.color = color;
    }

    static Vec3 terminal(PonderScene scene, BlockPos pos, int t) {
        BlockState state = scene.getWorld().getBlockState(pos);
        if (state.getBlock() instanceof ElectricalBlock eb) {
            try {
                return Vec3.atLowerCornerOf(pos).add(eb.terminalAnchor(scene.getWorld(), pos, state, t));
            } catch (RuntimeException e) {
                // a block mid-change: fall through to the centre
            }
        }
        return Vec3.atCenterOf(pos);
    }

    @Override
    public void tick(PonderScene scene) {
        super.tick(scene);
        Vec3 from = terminal(scene, a, ta).add(moved);
        Vec3 to = terminal(scene, b, tb);
        double sag = Math.min(0.6, 0.06 * from.distanceTo(to) + 0.04);
        Vec3 prev = from;
        for (int i = 1; i <= SEGMENTS; i++) {
            double f = i / (double) SEGMENTS;
            Vec3 p = from.lerp(to, f).subtract(0, sag * 4 * f * (1 - f), 0);
            scene.getOutliner().showLine(new Seg(slot, i), prev, p).lineWidth(1 / 24f).colored(color);
            prev = p;
        }
    }

    private record Seg(Object wire, int i) {}
}
