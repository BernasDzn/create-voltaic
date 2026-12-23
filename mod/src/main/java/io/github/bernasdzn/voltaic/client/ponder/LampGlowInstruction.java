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

import io.github.bernasdzn.voltaic.content.lamp.LampBlock;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.instruction.TickingInstruction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The light of a floor lamp's bulb, for as long as its block in the scene is lit. Ponder draws
 * a model's unshaded faces at two fifths of their brightness, so a lit bulb came out a dull
 * brown there; the lines it lays over a scene are drawn at their own colour.
 */
public class LampGlowInstruction extends TickingInstruction {
    private static final int LIT = 0xFFF0C4;
    private static final int DIM = 0xD9782E;

    private final BlockPos pos;

    public LampGlowInstruction(BlockPos pos, int ticks) {
        super(false, ticks);
        this.pos = pos;
    }

    @Override
    public void tick(PonderScene scene) {
        super.tick(scene);
        BlockState state = scene.getWorld().getBlockState(pos);
        if (!(state.getBlock() instanceof LampBlock) || state.getValue(LampBlock.LIGHT) == 0) {
            return;
        }
        // just outside the glass of the standard bulb, which hangs upside down in the model
        Vec3 centre = Vec3.atBottomCenterOf(pos);
        scene.getOutliner().showLine(new Slot(pos), centre.add(0, 8.4 / 16, 0), centre.add(0, 10.1 / 16, 0))
            .lineWidth(4.2f / 16f).colored(state.getValue(LampBlock.LIGHT) > 6 ? LIT : DIM);
    }

    private record Slot(BlockPos lamp) {}
}
