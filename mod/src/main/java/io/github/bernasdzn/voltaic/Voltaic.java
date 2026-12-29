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
package io.github.bernasdzn.voltaic;

import com.mojang.logging.LogUtils;
import com.simibubi.create.foundation.data.CreateRegistrate;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.api.distmarker.Dist;
import org.slf4j.Logger;

@Mod(Voltaic.MOD_ID)
public final class Voltaic {
    public static final String MOD_ID = "voltaic";
    public static final String NAME = "Create: Voltaic";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final CreateRegistrate REGISTRATE = CreateRegistrate.create(MOD_ID)
        .defaultCreativeTab(VoltaicCreativeTabs.MAIN.getKey());

    public Voltaic(IEventBus modEventBus, ModContainer modContainer) {
        LOGGER.info("{} initializing", NAME);
        REGISTRATE.registerEventListeners(modEventBus);
        VoltaicCreativeTabs.register(modEventBus);
        VoltaicBlocks.register();
        VoltaicBlockEntityTypes.register();
        VoltaicItems.register();
        VoltaicFluids.register();
        VoltaicDataComponents.register(modEventBus);
        VoltaicRecipeTypes.register(modEventBus);
        VoltaicSounds.register(modEventBus);
        io.github.bernasdzn.voltaic.grid.WiredProcessor.register(modEventBus);
        io.github.bernasdzn.voltaic.compat.create.CreateCompat.register(modEventBus);
        modContainer.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER, VoltaicConfig.SPEC);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            io.github.bernasdzn.voltaic.client.VoltaicClient.onCtorClient(modEventBus);
        }
    }

    public static CreateRegistrate registrate() {
        return REGISTRATE;
    }

    public static ResourceLocation asResource(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
