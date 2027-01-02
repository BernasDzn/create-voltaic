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

import io.github.bernasdzn.voltaic.client.render.SeeThrough;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Iris, if it is there: tells {@link SeeThrough} how far a shader pack has got with the world. Should a later Iris
 * do this elsewhere, glass is drawn with everything else, and looks solid with some packs.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.pipeline.IrisRenderingPipeline", remap = false)
abstract class IrisSeeThroughMixin {
    @Inject(method = "beginLevelRendering", at = @At("HEAD"), require = 0)
    private void voltaic$begin(CallbackInfo ci) {
        SeeThrough.begin();
    }

    @Inject(method = "beginTranslucents", at = @At("RETURN"), require = 0)
    private void voltaic$end(CallbackInfo ci) {
        SeeThrough.end();
    }
}
