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
package io.github.bernasdzn.voltaic.content.repair;

import com.mojang.datafixers.util.Pair;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicConfig;
import io.github.bernasdzn.voltaic.mixin.StructureTemplatePoolAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

/** Puts the machines with a repair order among the houses that villages are built of. */
@EventBusSubscriber(modid = Voltaic.MOD_ID)
public final class VillageJobs {
    private VillageJobs() {}

    public static final List<String> VILLAGES = List.of("plains", "desert", "savanna", "snowy", "taiga");
    public static final List<String> JOBS = List.of("lamps", "pump", "bell");

    /** The bell fits where a house does not, so its weight is that much less for there to be as many of them. */
    private static final int BELL_SHARE = 3;

    /** The structure of a village's job. */
    public static String structure(String job, String village) {
        return "jobs/" + job + "_" + village;
    }

    @SubscribeEvent
    static void onStart(ServerAboutToStartEvent event) {
        int weight = VoltaicConfig.VILLAGE_REPAIR_JOBS.get();
        if (weight <= 0) {
            return;
        }
        Registry<StructureTemplatePool> pools = event.getServer().registryAccess().registryOrThrow(Registries.TEMPLATE_POOL);
        Holder<StructureProcessorList> wired = event.getServer().registryAccess().registryOrThrow(Registries.PROCESSOR_LIST)
            .getHolderOrThrow(ResourceKey.create(Registries.PROCESSOR_LIST, Voltaic.asResource("wired")));
        for (String village : VILLAGES) {
            StructureTemplatePool pool = pools.get(ResourceLocation.withDefaultNamespace("village/" + village + "/houses"));
            if (pool == null) {
                continue; // a datapack has done away with it
            }
            StructureTemplatePoolAccessor open = (StructureTemplatePoolAccessor) pool;
            List<Pair<StructurePoolElement, Integer>> raw = new ArrayList<>(open.voltaic$rawTemplates());
            for (String job : JOBS) {
                StructurePoolElement house = StructurePoolElement.single(Voltaic.MOD_ID + ":" + structure(job, village), wired)
                    .apply(StructureTemplatePool.Projection.RIGID);
                int times = job.equals("bell") ? Math.max(1, weight / BELL_SHARE) : weight;
                raw.add(Pair.of(house, times));
                for (int i = 0; i < times; i++) {
                    open.voltaic$templates().add(house);
                }
            }
            open.voltaic$setRawTemplates(raw);
        }
    }
}
