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
package io.github.bernasdzn.voltaic.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.Train;
import io.github.bernasdzn.voltaic.content.railway.TrainPower;
import java.util.List;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A train with pantographs and traction motors speeds up and brakes with what those give it (see {@link TrainPower}). */
@Mixin(Train.class)
public abstract class TrainMixin implements TrainPower.Holder {
    @Shadow public List<Carriage> carriages;

    @Unique @Nullable private TrainPower voltaic$power;
    @Unique private boolean voltaic$looked;
    /** Create's own answers are wanted, not those with the motors. */
    @Unique private boolean voltaic$plain;

    @Override
    @Nullable
    public TrainPower voltaic$power() {
        if (!voltaic$looked && !carriages.isEmpty()) {
            voltaic$looked = true;
            voltaic$power = TrainPower.of((Train) (Object) this);
        }
        return voltaic$power;
    }

    @Unique
    private float voltaic$ordinaryTop() {
        voltaic$plain = true;
        float top = ((Train) (Object) this).maxSpeed();
        voltaic$plain = false;
        return top;
    }

    @Unique
    private float voltaic$ordinaryAcceleration() {
        voltaic$plain = true;
        float a = ((Train) (Object) this).acceleration();
        voltaic$plain = false;
        return a;
    }

    @ModifyReturnValue(method = "maxSpeed", at = @At("RETURN"))
    private float voltaic$maxSpeed(float ordinary) {
        return voltaic$plain || voltaic$power() == null ? ordinary : voltaic$power.topSpeed(ordinary);
    }

    /** On a live line it takes bends like a fuelled train. */
    @ModifyReturnValue(method = "maxTurnSpeed", at = @At("RETURN"))
    private float voltaic$maxTurnSpeed(float ordinary) {
        return voltaic$power() == null || !voltaic$power.isLive() ? ordinary
            : Math.max(ordinary, com.simibubi.create.infrastructure.config.AllConfigs.server().trains.poweredTrainTurningTopSpeed.getF() / 20);
    }

    /** What it brakes with, by which Create also works out where to begin. */
    @ModifyReturnValue(method = "acceleration", at = @At("RETURN"))
    private float voltaic$acceleration(float ordinary) {
        return voltaic$plain || voltaic$power() == null ? ordinary : voltaic$power.braking(ordinary);
    }

    @Inject(method = "approachTargetSpeed", at = @At("HEAD"))
    private void voltaic$beforeApproach(float accelerationMod, CallbackInfo ci) {
        if (voltaic$power() != null) {
            voltaic$power.beforeApproach(voltaic$ordinaryTop());
        }
    }

    @ModifyExpressionValue(method = "approachTargetSpeed", at = @At(value = "INVOKE",
        target = "Lcom/simibubi/create/content/trains/entity/Train;acceleration()F"))
    private float voltaic$approach(float ordinary) {
        return voltaic$power() == null ? ordinary : (float) voltaic$power.approach(voltaic$ordinaryAcceleration(), voltaic$ordinaryTop());
    }

    /** On a live line it leaves its fuel alone. */
    @Inject(method = "burnFuel", at = @At("HEAD"), cancellable = true)
    private void voltaic$burnFuel(CallbackInfo ci) {
        if (voltaic$power() != null && voltaic$power.isLive()) {
            ci.cancel();
        }
    }
}
