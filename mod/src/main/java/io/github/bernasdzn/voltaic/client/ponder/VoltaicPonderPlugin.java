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

import io.github.bernasdzn.voltaic.Voltaic;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

public class VoltaicPonderPlugin implements PonderPlugin {
    @Override
    public String getModId() {
        return Voltaic.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(Voltaic.asResource("dynamo"), Voltaic.asResource("knife_switch"),
                Voltaic.asResource("incandescent_lamp"), Voltaic.asResource("copper_wire_light"),
                Voltaic.asResource("copper_wire_medium"), Voltaic.asResource("copper_wire_heavy"))
            .addStoryBoard("dynamo/circuit", VoltaicPonderScenes::dynamoCircuit);
        helper.forComponents(Voltaic.asResource("alternator"), Voltaic.asResource("power_transformer"),
                Voltaic.asResource("induction_motor"))
            .addStoryBoard("alternator/ac_power", VoltaicPonderScenes::acPower);
    }
}
