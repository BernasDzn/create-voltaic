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
package io.github.bernasdzn.voltaic.grid;

import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Finds the terminal a player points at: the post itself, not the block it is on. */
public final class TerminalAim {
    private TerminalAim() {}

    /** Terminal {@code term} of the block at {@code pos}. */
    public record Target(BlockPos pos, int term) {}

    /** How far beside a post one may point, in blocks: so much, and more of it the further away. */
    private static final double BESIDE = 2.5 / 16, SPREAD = 0.012;
    /**
     * How far a post may be behind the first point of its own block's outline, which is coarser than
     * the model: so far when it points away from the player, so far otherwise.
     */
    private static final double AWAY_WITHIN = 0.5, WITHIN = 1.5;

    @Nullable
    public static Target of(Level level, Player player, float partialTick) {
        return pick(level, player, player.getEyePosition(partialTick), player.getViewVector(partialTick), player.blockInteractionRange());
    }

    /** The terminal nearest the line of sight from {@code eye} along unit vector {@code dir}, or null. */
    @Nullable
    public static Target pick(Level level, Player player, Vec3 eye, Vec3 dir, double reach) {
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(dir.scale(reach)), ClipContext.Block.OUTLINE,
            ClipContext.Fluid.NONE, player));
        boolean blocked = hit.getType() == HitResult.Type.BLOCK;
        BlockPos front = blocked ? MachineFrameBlock.resolve(level, hit.getBlockPos()) : null;
        double wall = blocked ? hit.getLocation().distanceTo(eye) : reach;

        Target best = null;
        double bestMiss = Double.MAX_VALUE;
        for (BlockPos pos : near(level, eye, dir, Math.min(reach, wall + WITHIN))) {
            BlockState state = level.getBlockState(pos);
            ElectricalBlock block = (ElectricalBlock) state.getBlock();
            for (int t = 0; t < block.terminalCount(level, pos, state); t++) {
                if (!block.hasTerminal(level, pos, state, t)) {
                    continue;
                }
                double far = wall + 0.05;
                if (pos.equals(front)) {
                    Direction out = block.terminalDirection(level, pos, state, t);
                    boolean away = out != null && out.getStepX() * dir.x + out.getStepY() * dir.y + out.getStepZ() * dir.z > 0.3;
                    far = wall + (away ? AWAY_WITHIN : WITHIN);
                }
                AABB box = block.terminalBox(level, pos, state, t).move(pos);
                Vec3 middle = box.getCenter();
                double along = middle.subtract(eye).dot(dir);
                if (along <= 0 || along > reach + BESIDE || along - 0.1 > far) {
                    continue;
                }
                Vec3 at = eye.add(dir.scale(along));
                double beside = Math.sqrt(box.distanceToSqr(at));
                if (box.clip(eye, eye.add(dir.scale(reach + 1))).isPresent()) {
                    beside = 0;
                }
                if (beside > BESIDE + SPREAD * along) {
                    continue;
                }
                // of posts pointed at equally well, the one whose middle is nearest the line
                double miss = beside * 100 + at.distanceTo(middle) / along;
                if (miss < bestMiss) {
                    bestMiss = miss;
                    best = new Target(pos, t);
                }
            }
        }
        return best;
    }

    /** The electrical blocks along the line of sight and beside it: posts stand out of their blocks. */
    private static Set<BlockPos> near(Level level, Vec3 eye, Vec3 dir, double reach) {
        Set<BlockPos> seen = new HashSet<>(), found = new HashSet<>();
        for (double d = 0; d <= reach + 0.5; d += 0.5) {
            BlockPos at = BlockPos.containing(eye.add(dir.scale(d)));
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (!seen.contains(p)) {
                    BlockPos q = p.immutable();
                    seen.add(q);
                    BlockPos owner = MachineFrameBlock.resolve(level, q);
                    if (level.getBlockState(owner).getBlock() instanceof ElectricalBlock) {
                        found.add(owner.immutable());
                    }
                }
            }
        }
        return found;
    }
}
