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
package io.github.bernasdzn.voltaic.gametest;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.content.repair.RepairJob;
import io.github.bernasdzn.voltaic.content.repair.RepairOrderBlock.Stage;
import io.github.bernasdzn.voltaic.content.repair.RepairOrderBlockEntity;
import io.github.bernasdzn.voltaic.content.repair.RepairOrders;
import io.github.bernasdzn.voltaic.content.repair.VillageJobs;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Where repair jobs are found, what lies ready for them, and what they pay. */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class JobWorldGameTests {
    private JobWorldGameTests() {}

    /** The parts that can fail on the boards of a job. */
    private static final Map<String, List<String>> BOARD_PARTS = Map.of("bell", List.of("voltaic:buzzer"), "beacon", List.of("voltaic:igbt"));
    /** Villages of each kind that are laid out. */
    private static final int VILLAGES = 40;

    @GameTest(template = "bench", timeoutTicks = 200)
    public static void villagesHaveRepairJobs(GameTestHelper h) {
        if (RadioGameTests.skip(h, "villagesHaveRepairJobs")) {
            return;
        }
        for (String village : VillageJobs.VILLAGES) {
            int with = 0, most = 0;
            Map<String, Integer> each = new TreeMap<>();
            for (int i = 0; i < VILLAGES; i++) {
                int here = 0;
                for (StructurePiece piece : start(h.getLevel(), "minecraft:village_" + village, i).getPieces()) {
                    String what = piece instanceof PoolElementStructurePiece p ? p.getElement().toString() : "";
                    int at = what.indexOf("voltaic:jobs/");
                    if (at >= 0) {
                        here++;
                        each.merge(what.substring(at + 13, what.indexOf('_', at)), 1, Integer::sum);
                    }
                }
                with += here > 0 ? 1 : 0;
                most = Math.max(most, here);
            }
            System.out.println("[job-test] " + village + ": " + with + " of " + VILLAGES + " villages have jobs, at most " + most + ", " + each);
            h.assertTrue(with >= VILLAGES / 3, village + ": only " + with + " of " + VILLAGES + " villages have a repair job");
            h.assertTrue(most <= 6, village + ": " + most + " repair jobs in one village");
            h.assertTrue(each.size() == VillageJobs.JOBS.size(), village + ": only " + each.keySet());
        }
        h.succeed();
    }

    @GameTest(template = "bench", timeoutTicks = 200)
    public static void ruinsAreLaidOut(GameTestHelper h) {
        if (RadioGameTests.skip(h, "ruinsAreLaidOut")) {
            return;
        }
        for (String ruin : List.of("line", "mill", "beacon")) {
            h.assertTrue(start(h.getLevel(), "voltaic:old_" + ruin, 1).getPieces().size() == 1, "no ruin " + ruin);
        }
        h.succeed();
    }

    private static StructureStart start(ServerLevel level, String id, int i) {
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(
            ResourceKey.create(Registries.STRUCTURE, ResourceLocation.parse(id)));
        var chunks = level.getChunkSource();
        return structure.generate(level.registryAccess(), chunks.getGenerator(), chunks.getGenerator().getBiomeSource(), chunks.randomState(),
            level.getStructureManager(), 4711L * i, new ChunkPos(20000 + 40 * i, 20000), 0, level, biome -> true);
    }

    /** What is left in the barrel mends every fault, and what is paid is worth having. */
    @GameTest(template = "bench", timeoutTicks = 200)
    public static void repairJobsSupplyAndPay(GameTestHelper h) {
        if (RadioGameTests.skip(h, "repairJobsSupplyAndPay")) {
            return;
        }
        String text;
        try (var in = Voltaic.class.getResourceAsStream("/assets/voltaic/lang/en_us.json")) {
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        for (Map.Entry<String, List<String>> e : JobGameTests.supplies().entrySet()) {
            ResourceLocation id = Voltaic.asResource(e.getKey());
            RepairJob job = RepairJob.get(id);
            String name = id.toLanguageKey("repair_job");
            List<String> keys = new ArrayList<>(List.of(name, name + ".letter"));
            job.checks().forEach(c -> keys.add(name + ".check." + c.id()));
            job.faults().forEach(f -> keys.add(name + ".fault." + f.id()));
            for (String key : keys) {
                h.assertTrue(text.contains("\"" + key + "\""), "no text for " + key);
            }
            for (int i = 0; i < 20; i++) {
                List<ItemStack> chest = roll(h, "chests/repair/" + e.getKey(), false);
                List<String> spares = new ArrayList<>(e.getValue());
                spares.addAll(BOARD_PARTS.getOrDefault(e.getKey(), List.of()));
                for (String item : spares) {
                    h.assertTrue(chest.stream().anyMatch(s -> s.getItemHolder().getRegisteredName().equals(item)), "no " + item + " in the barrel of " + id);
                }
            }
            List<ItemStack> pay = roll(h, job.pay().location().getPath(), true);
            h.assertTrue(pay.size() > 1 && pay.stream().anyMatch(s -> s.is(Items.EMERALD)), id + " pays " + pay);
        }
        h.succeed();
    }

    private static List<ItemStack> roll(GameTestHelper h, String table, boolean gift) {
        LootTable loot = h.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Voltaic.asResource(table)));
        LootParams.Builder with = new LootParams.Builder(h.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(h.absolutePos(BlockPos.ZERO)));
        return gift ? loot.getRandomItems(with.withParameter(LootContextParams.THIS_ENTITY, h.makeMockPlayer(GameType.SURVIVAL)).create(LootContextParamSets.GIFT))
            : loot.getRandomItems(with.create(LootContextParamSets.CHEST));
    }

    @GameTest(template = "machine_hall", timeoutTicks = 700)
    public static void repairJobsPayOnce(GameTestHelper h) {
        if (RadioGameTests.skip(h, "repairJobsPayOnce")) {
            return;
        }
        BlockPos at = RepairOrders.place(h.getLevel(), "lamps_plains", h.absolutePos(new BlockPos(3, 1, 3)), Rotation.NONE, RepairOrderBlockEntity.NOTHING);
        RepairOrderBlockEntity order = (RepairOrderBlockEntity) h.getLevel().getBlockEntity(at);
        ServerPlayer player = FakePlayerFactory.getMinecraft(h.getLevel());
        player.getInventory().clearContent();
        h.assertFalse(order.pay(player), "paid before the machine was looked at");
        h.succeedWhen(() -> {
            h.assertTrue(order.stage() == Stage.WORKS, "the lamps aren't seen to work");
            h.assertTrue(order.pay(player), "not paid");
            int emeralds = player.getInventory().countItem(Items.EMERALD);
            h.assertTrue(emeralds > 0 && !order.pay(player) && player.getInventory().countItem(Items.EMERALD) == emeralds, "paid twice");
            player.getInventory().clearContent();
        });
    }
}
