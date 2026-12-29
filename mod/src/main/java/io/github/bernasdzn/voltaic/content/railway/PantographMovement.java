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
package io.github.bernasdzn.voltaic.content.railway;

import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.render.ContraptionMatrices;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;
import io.github.bernasdzn.voltaic.client.ClientOverhead;
import io.github.bernasdzn.voltaic.client.render.PantographRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** Raises a pantograph that rides on a train to the wire over it, for the eye. */
public class PantographMovement implements MovementBehaviour {
    /** Ticks it stays up after the wire has gone. */
    private static final int WAITS = 15;

    /** How high the pan is over the roof, blocks. */
    public static final class Reach {
        public double height = PantographRenderer.FOLDED, before = height;
        private int lost;

        void towards(double to, boolean wire) {
            before = height;
            if (wire) {
                lost = 0;
                // springs hold it to the wire; coming up from the roof takes about a second
                height = Math.abs(to - height) < 0.3 ? to : height + Math.signum(to - height) * 0.15;
            } else if (++lost > WAITS) {
                height = Math.max(PantographRenderer.FOLDED, height - 0.12);
            }
        }
    }

    @Override
    public boolean disableBlockEntityRendering() {
        return true;
    }

    @Override
    public void tick(MovementContext context) {
        if (!context.world.isClientSide || context.contraption.entity == null) {
            return;
        }
        if (!(context.temporaryData instanceof Reach)) {
            context.temporaryData = new Reach();
        }
        Vec3 foot = context.contraption.entity.toGlobalVector(Vec3.atBottomCenterOf(context.localPos), 1);
        OverheadLine.Touch<?> t = ClientOverhead.above(context.world, foot);
        ((Reach) context.temporaryData).towards(t == null ? 0 : t.height(), t != null);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void renderInContraption(MovementContext context, VirtualRenderWorld renderWorld, ContraptionMatrices matrices, MultiBufferSource buffer) {
        PantographRenderer.renderInContraption(context, renderWorld, matrices, buffer);
    }
}
