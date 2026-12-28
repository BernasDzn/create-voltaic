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
package io.github.bernasdzn.voltaic.mixin.client;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.bernasdzn.voltaic.client.render.ShadowPass;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.RenderBuffers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Iris, if it is there: tells {@link ShadowPass} when a shader pack has the shadows of block entities drawn.
 * Nothing is lost but the shadows of wires should a later Iris do this elsewhere.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.shadows.ShadowRenderingState", remap = false)
abstract class IrisShadowsMixin {
    @Inject(method = "renderBlockEntities", at = @At("HEAD"), require = 0)
    private static void voltaic$begin(CallbackInfoReturnable<Integer> cir) {
        ShadowPass.begin();
    }

    @Inject(method = "renderBlockEntities", at = @At("RETURN"), require = 0)
    private static void voltaic$end(CallbackInfoReturnable<Integer> cir, @Local(argsOnly = true) RenderBuffers buffers,
                                    @Local(argsOnly = true) PoseStack pose, @Local(argsOnly = true) Camera camera,
                                    @Local(argsOnly = true, ordinal = 1) boolean lightsOnly) {
        ShadowPass.end(buffers.bufferSource(), pose, camera, lightsOnly);
    }
}
