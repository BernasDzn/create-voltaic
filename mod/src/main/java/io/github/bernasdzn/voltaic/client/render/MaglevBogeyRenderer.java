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
package io.github.bernasdzn.voltaic.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.trains.bogey.BogeyRenderer;
import com.simibubi.create.content.trains.bogey.BogeyStyle;
import com.simibubi.create.content.trains.bogey.BogeyVisual;
import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import io.github.bernasdzn.voltaic.client.VoltaicPartialModels;
import java.util.function.Consumer;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;

/** The skids of a maglev bogey: one part that doesn't move, drawn by Flywheel or, with shaders, without. */
public final class MaglevBogeyRenderer implements BogeyRenderer {
    /** The model stands in the middle of its block. Just small enough not to lie in one plane with the casing above. */
    private static final float SCALE = 0.998f;

    public static BogeyStyle.SizeRenderer size() {
        return new BogeyStyle.SizeRenderer(new MaglevBogeyRenderer(), Visual::new);
    }

    @Override
    public void render(CompoundTag data, float wheelAngle, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                       boolean inContraption) {
        CachedBuffers.partial(VoltaicPartialModels.MAGLEV_SKIDS, Blocks.AIR.defaultBlockState())
            .scale(SCALE).translate(-0.5f, 0, -0.5f).light(light).overlay(overlay).renderInto(pose, buffers.getBuffer(RenderType.solid()));
    }

    private static final class Visual implements BogeyVisual {
        private final TransformedInstance skids;

        Visual(VisualizationContext context, float partialTick, boolean inContraption) {
            skids = context.instancerProvider()
                .instancer(InstanceTypes.TRANSFORMED, com.simibubi.create.foundation.render.SpecialModels.smoothLit(VoltaicPartialModels.MAGLEV_SKIDS))
                .createInstance();
        }

        @Override
        public void update(CompoundTag data, float wheelAngle, PoseStack pose) {
            skids.setTransform(pose).scale(SCALE).translate(-0.5f, 0, -0.5f).setChanged();
        }

        @Override
        public void hide() {
            skids.setZeroTransform().setChanged();
        }

        @Override
        public void updateLight(int light) {
            skids.light(light).setChanged();
        }

        @Override
        public void collectCrumblingInstances(Consumer<Instance> consumer) {
            consumer.accept(skids);
        }

        @Override
        public void delete() {
            skids.delete();
        }
    }
}
