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

import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.CarriageContraption;
import com.simibubi.create.content.trains.graph.DimensionPalette;
import com.simibubi.create.content.trains.graph.TrackGraph;
import io.github.bernasdzn.voltaic.content.railway.TrainEquipment;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A carriage remembers its pantographs and traction motors. */
@Mixin(Carriage.class)
public abstract class CarriageMixin implements TrainEquipment.Holder {
    @Unique private static final String VOLTAIC$KEY = "VoltaicEquipment";
    @Unique private TrainEquipment voltaic$equipment = TrainEquipment.NONE;

    @Override
    public TrainEquipment voltaic$equipment() {
        return voltaic$equipment;
    }

    @Override
    public void voltaic$setEquipment(TrainEquipment equipment) {
        voltaic$equipment = equipment;
    }

    @Inject(method = "setContraption", at = @At("HEAD"))
    private void voltaic$assembled(Level level, CarriageContraption contraption, CallbackInfo ci) {
        voltaic$equipment = TrainEquipment.of(contraption);
    }

    @Inject(method = "write", at = @At("RETURN"))
    private void voltaic$write(DimensionPalette dimensions, HolderLookup.Provider registries, CallbackInfoReturnable<CompoundTag> cir) {
        if (voltaic$equipment != TrainEquipment.NONE) {
            cir.getReturnValue().put(VOLTAIC$KEY, voltaic$equipment.write());
        }
    }

    @Inject(method = "read", at = @At("RETURN"))
    private static void voltaic$read(CompoundTag tag, HolderLookup.Provider registries, TrackGraph graph, DimensionPalette dimensions,
                                     CallbackInfoReturnable<Carriage> cir) {
        if (tag.contains(VOLTAIC$KEY)) {
            ((TrainEquipment.Holder) cir.getReturnValue()).voltaic$setEquipment(TrainEquipment.read(tag.getCompound(VOLTAIC$KEY)));
        }
    }
}
