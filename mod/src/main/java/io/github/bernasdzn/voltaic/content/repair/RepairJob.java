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

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.bernasdzn.voltaic.Voltaic;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.jetbrains.annotations.Nullable;

/**
 * A machine out in the world that somebody wants repaired: which blocks it is made of and what is wired to what, what
 * can be the matter with it, how one sees that it works again, and what is paid. The machine itself is a structure with
 * a {@link RepairOrderBlock} on a wall of it. Read from {@code data/<namespace>/repair_job/<name>.json}, so a datapack
 * can bring its own; {@code tools/machines/jobs.py} writes the mod's.
 *
 * @param grade how hard it is, 1 to 3
 * @param facing which way the order faces in the structure; places are counted from it
 */
public record RepairJob(int grade, Direction facing, ResourceKey<LootTable> pay, int xp, Map<String, Part> parts,
                        List<List<String>> wires, List<Check> checks, List<Fault> faults) {

    /** A block of the machine: where it is from the order, and the numbers of its terminals by name. */
    public record Part(BlockPos at, Map<String, Integer> ends) {
        static final Codec<Part> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.fieldOf("at").forGetter(Part::at),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("ends", Map.of()).forGetter(Part::ends)
        ).apply(i, Part::new));
    }

    /**
     * Something that has to be so before the job is done. read: what is looked at, see {@link RepairSite#read}.
     * seen: for how many ticks after it was so it still counts, 0 for what has to hold all the time.
     */
    public record Check(String id, String read, String part, int index, double min, double max, int seen) {
        static final Codec<Check> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(Check::id),
            Codec.STRING.fieldOf("read").forGetter(Check::read),
            Codec.STRING.fieldOf("part").forGetter(Check::part),
            Codec.INT.optionalFieldOf("index", 0).forGetter(Check::index),
            Codec.DOUBLE.optionalFieldOf("min", -1e9).forGetter(Check::min),
            Codec.DOUBLE.optionalFieldOf("max", 1e9).forGetter(Check::max),
            Codec.INT.optionalFieldOf("seen", 0).forGetter(Check::seen)
        ).apply(i, Check::new));
    }

    /** One thing that can be the matter, by all that was done to the machine. */
    public record Fault(String id, int weight, List<Act> acts) {
        static final Codec<Fault> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(Fault::id),
            Codec.INT.optionalFieldOf("weight", 1).forGetter(Fault::weight),
            Act.CODEC.listOf().fieldOf("acts").forGetter(Fault::acts)
        ).apply(i, Fault::new));
    }

    /** What breaks something: see {@link RepairSite#act}. on: a part, or the two ends of a wire. */
    public record Act(String what, List<String> on, double amount, Map<String, String> state) {
        static final Codec<Act> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("do").forGetter(Act::what),
            Codec.STRING.listOf().fieldOf("on").forGetter(Act::on),
            Codec.DOUBLE.optionalFieldOf("amount", 0.0).forGetter(Act::amount),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("state", Map.of()).forGetter(Act::state)
        ).apply(i, Act::new));
    }

    static final Codec<RepairJob> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.intRange(1, 3).fieldOf("grade").forGetter(RepairJob::grade),
        Direction.CODEC.fieldOf("facing").forGetter(RepairJob::facing),
        ResourceKey.codec(Registries.LOOT_TABLE).fieldOf("pay").forGetter(RepairJob::pay),
        Codec.INT.optionalFieldOf("xp", 0).forGetter(RepairJob::xp),
        Codec.unboundedMap(Codec.STRING, Part.CODEC).fieldOf("parts").forGetter(RepairJob::parts),
        Codec.STRING.listOf(2, 2).listOf().optionalFieldOf("wires", List.of()).forGetter(RepairJob::wires),
        Check.CODEC.listOf().fieldOf("checks").forGetter(RepairJob::checks),
        Fault.CODEC.listOf().fieldOf("faults").forGetter(RepairJob::faults)
    ).apply(i, RepairJob::new));

    /** Its fault of that name, or null. */
    @Nullable
    public Fault fault(String id) {
        return faults.stream().filter(f -> f.id.equals(id)).findFirst().orElse(null);
    }

    // ---- those there are -------------------------------------------------------------------------

    private static Map<ResourceLocation, RepairJob> all = Map.of();

    /** The job of that name, or null if no datapack has it. */
    @Nullable
    public static RepairJob get(ResourceLocation id) {
        return all.get(id);
    }

    public static Map<ResourceLocation, RepairJob> all() {
        return all;
    }

    @EventBusSubscriber(modid = Voltaic.MOD_ID)
    static final class Loader extends SimpleJsonResourceReloadListener {
        private Loader() {
            super(new com.google.gson.Gson(), "repair_job");
        }

        @SubscribeEvent
        static void onReload(AddReloadListenerEvent event) {
            event.addListener(new Loader());
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            Map<ResourceLocation, RepairJob> read = new LinkedHashMap<>();
            files.forEach((id, json) -> {
                JsonObject o = GsonHelper.convertToJsonObject(json, "repair job");
                Optional<RepairJob> job = CODEC.parse(JsonOps.INSTANCE, o)
                    .resultOrPartial(e -> Voltaic.LOGGER.error("Repair job {} can't be read: {}", id, e));
                job.ifPresent(j -> read.put(id, j));
            });
            all = Map.copyOf(read);
        }
    }
}
