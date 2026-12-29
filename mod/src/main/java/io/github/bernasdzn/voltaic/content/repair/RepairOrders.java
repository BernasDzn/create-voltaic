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

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.grid.WiredProcessor;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.JigsawReplacementProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.Nullable;

/** Sets down the machines with repair orders by hand, as the world does by itself. */
public final class RepairOrders {
    private RepairOrders() {}

    private static final String FOLDER = "jobs/";

    /** The structures there are, without their folder. */
    public static List<String> structures(ServerLevel level) {
        return level.getStructureManager().listTemplates()
            .filter(id -> id.getNamespace().equals(Voltaic.MOD_ID) && id.getPath().startsWith(FOLDER))
            .map(id -> id.getPath().substring(FOLDER.length())).sorted().toList();
    }

    /** What can be the matter with the machine in a structure. */
    public static List<String> faults(String structure) {
        int cut = structure.indexOf('_');
        RepairJob job = RepairJob.get(Voltaic.asResource(cut < 0 ? structure : structure.substring(0, cut)));
        return job == null ? List.of() : java.util.stream.Stream.concat(job.faults().stream().map(RepairJob.Fault::id),
            java.util.stream.Stream.of(RepairOrderBlockEntity.NOTHING)).toList();
    }

    /**
     * Sets down a structure with its lowest corner at {@code at}.
     *
     * @param fault what goes wrong, empty for chance
     * @return where its order hangs, or null if there is none of that name
     */
    @Nullable
    public static BlockPos place(ServerLevel level, String structure, BlockPos at, Rotation turned, String fault) {
        Optional<StructureTemplate> found = level.getStructureManager().get(Voltaic.asResource(FOLDER + structure));
        if (found.isEmpty()) {
            return null;
        }
        StructureTemplate template = found.get();
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(turned)
            .addProcessor(WiredProcessor.INSTANCE).addProcessor(JigsawReplacementProcessor.INSTANCE);
        BlockPos corner = template.getZeroPositionWithTransform(at, net.minecraft.world.level.block.Mirror.NONE, turned);
        template.placeInWorld(level, corner, corner, settings, level.random, Block.UPDATE_ALL);
        BlockPos order = null;
        for (StructureTemplate.StructureBlockInfo b : template.filterBlocks(corner, settings, VoltaicBlocks.REPAIR_ORDER.get())) {
            if (level.getBlockEntity(b.pos()) instanceof RepairOrderBlockEntity be && be.job() != null) {
                be.set(be.job(), fault);
                order = b.pos();
            }
        }
        return order;
    }
}
