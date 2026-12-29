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

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.content.repair.RepairJob;
import io.github.bernasdzn.voltaic.content.repair.RepairOrderBlock.Stage;
import io.github.bernasdzn.voltaic.content.repair.RepairOrderBlockEntity;
import io.github.bernasdzn.voltaic.content.repair.RepairOrders;
import io.github.bernasdzn.voltaic.content.repair.RepairSite;
import io.github.bernasdzn.voltaic.content.repair.VillageJobs;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.util.Placement;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;

/**
 * Every repair job with every fault it can have: the machine is set down as the world does it, goes wrong, and must be
 * seen not to do its work; then a player does what docs/layouts/jobs/JOB.json says, and it must be seen to work. Each is
 * also tried with nothing the matter. The tests go through the kinds of village and the four ways to stand.
 */
@GameTestHolder(Voltaic.MOD_ID)
public final class JobGameTests {
    private JobGameTests() {}

    /** Ticks from the fault to when it must show, and from the repair to when that must show. */
    private static final int BROKEN = 480, MENDED = 700;

    @GameTestGenerator
    public static Collection<TestFunction> repairJobsWork() {
        List<TestFunction> out = new ArrayList<>();
        Path dir = Path.of(System.getProperty("voltaic.layouts", "docs/layouts/radio")).resolveSibling("jobs");
        if (!Files.isDirectory(dir)) {
            return out;
        }
        try (Stream<Path> files = Files.list(dir)) {
            int n = 0;
            for (Path f : files.sorted().toList()) {
                String job = f.getFileName().toString().replace(".json", "");
                JsonObject o = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
                List<String> after = lines(o.get("after"));
                List<Map.Entry<String, JsonElement>> faults = new ArrayList<>(o.getAsJsonObject("fixes").entrySet());
                faults.add(Map.entry(RepairOrderBlockEntity.NOTHING, new com.google.gson.JsonArray()));
                for (Map.Entry<String, JsonElement> e : faults) {
                    String kind = VillageJobs.JOBS.contains(job) ? "_" + VillageJobs.VILLAGES.get(n % VillageJobs.VILLAGES.size()) : "";
                    Rotation turned = Rotation.values()[n++ % 4];
                    String test = "job_" + job + "_" + e.getKey(), structure = job + kind, fault = e.getKey();
                    List<String> fix = new ArrayList<>(lines(e.getValue()));
                    fix.addAll(after);
                    int waits = fix.stream().filter(l -> l.startsWith("wait ")).mapToInt(l -> Integer.parseInt(l.substring(5))).sum();
                    out.add(new TestFunction("jobs-" + job, test, Voltaic.MOD_ID + (job.equals("line") ? ":machine_yard" : ":machine_hall"), Rotation.NONE, BROKEN + MENDED + 200 + waits, 0, true, false,
                        1, 1, true, h -> run(h, test, structure, turned, fault, fix, after)));
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    /** By job, the things that its repairs take. */
    static Map<String, List<String>> supplies() {
        Map<String, List<String>> out = new java.util.TreeMap<>();
        Path dir = Path.of(System.getProperty("voltaic.layouts", "docs/layouts/radio")).resolveSibling("jobs");
        try (Stream<Path> files = Files.list(dir)) {
            for (Path f : files.sorted().toList()) {
                JsonObject fixes = JsonParser.parseString(Files.readString(f)).getAsJsonObject().getAsJsonObject("fixes");
                List<String> items = new ArrayList<>(List.of("voltaic:wire_cutter", "voltaic:copper_wire_light"));
                for (Map.Entry<String, JsonElement> e : fixes.entrySet()) {
                    lines(e.getValue()).stream().map(l -> l.split(" ")).filter(w -> w.length > 2 && w[2].contains(":")).forEach(w -> items.add(w[2]));
                }
                out.put(f.getFileName().toString().replace(".json", ""), items);
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    private static List<String> lines(JsonElement e) {
        List<String> out = new ArrayList<>();
        e.getAsJsonArray().forEach(l -> out.add(l.getAsString()));
        return out;
    }

    private static void run(GameTestHelper h, String test, String structure, Rotation turned, String fault, List<String> fix,
                            List<String> after) {
        if (RadioGameTests.skip(h, test)) {
            return;
        }
        BlockPos order = RepairOrders.place(h.getLevel(), structure, h.absolutePos(new BlockPos(3, 1, 3)), turned, fault);
        h.assertTrue(order != null, "no structure " + structure);
        RepairOrderBlockEntity be = (RepairOrderBlockEntity) h.getLevel().getBlockEntity(order);
        RepairSite site = be.site();
        h.assertTrue(site != null, "no job " + be.job());
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        boolean sound = fault.equals(RepairOrderBlockEntity.NOTHING);
        long[] at = new long[3]; // when it went wrong, when the next line is due, when the last one was done
        int[] line = {0}, tried = {0};
        long[] next = {0};
        h.onEachTick(() -> {
            long t = h.getTick();
            if (at[0] == 0) {
                if (!be.fault().isEmpty()) {
                    h.assertTrue(be.fault().equals(fault), be.fault());
                    h.assertTrue(site.isWhole() || !sound, "it isn't all there");
                    at[0] = t;
                    at[1] = t + (sound ? 120 : BROKEN);
                } else if (t > 100) {
                    System.out.println("[job-test] " + test + ": " + survey(site));
                    h.fail("its wires never came");
                }
                return;
            }
            if (!sound && line[0] == 0 && t < at[1]) {
                h.assertTrue(be.stage() == Stage.OPEN, "nothing shows of " + fault + ": " + readings(site, be));
                // a player tries it first: that mustn't be enough
                for (next[0] = Math.max(next[0], at[0] + 110); tried[0] < after.size() && t >= next[0]; ) {
                    String[] w = after.get(tried[0]++).split(" ");
                    if (w[0].equals("wait")) {
                        next[0] = t + Integer.parseInt(w[1]);
                    } else {
                        act(site, player, w);
                    }
                }
                return;
            }
            if (!sound && line[0] == 0 && t == at[1]) {
                System.out.println("[job-test] " + test + " broken: " + readings(site, be));
            }
            while (line[0] < fix.size() && t >= at[1]) {
                String[] w = fix.get(line[0]++).split(" ");
                if (w[0].equals("wait")) {
                    at[1] = t + Integer.parseInt(w[1]);
                } else if (w[0].equals("broken")) {
                    h.assertTrue(be.stage() == Stage.OPEN, "it is taken for mended half way: " + readings(site, be));
                } else {
                    String wrong = act(site, player, w);
                    System.out.println("[job-test] " + test + " " + String.join(" ", w) + ": " + readings(site, be));
                    if (wrong != null) {
                        h.fail(String.join(" ", w) + ": " + wrong);
                    }
                }
            }
            if (line[0] < fix.size()) {
                return;
            }
            if (at[2] == 0) {
                at[2] = t;
            }
            if (be.stage() == Stage.WORKS) {
                for (String part : site.job().parts().keySet()) {
                    h.assertTrue(!(site.level().getBlockEntity(site.pos(part)) instanceof CircuitBoardBlockEntity board) || !board.broken(),
                        "the board " + part + " is broken: " + failed(site, part));
                }
                System.out.println("[job-test] " + test + " works after " + (t - at[2]) + ": " + readings(site, be));
                h.succeed();
            } else if (t > at[2] + MENDED - 20) {
                System.out.println("[job-test] " + test + ": " + survey(site));
                h.fail("it isn't seen to work: " + readings(site, be));
            }
        });
    }

    private static String readings(RepairSite site, RepairOrderBlockEntity be) {
        StringBuilder b = new StringBuilder();
        List<RepairJob.Check> checks = site.job().checks();
        for (int i = 0; i < checks.size(); i++) {
            b.append(String.format(Locale.ROOT, "%s %.3f%s ", checks.get(i).id(), site.read(checks.get(i)), be.held(i) ? "+" : "-"));
        }
        for (String part : site.job().parts().keySet()) {
            String broken = failed(site, part);
            b.append(broken.isEmpty() ? "" : part + " has a broken " + broken);
        }
        return b.toString();
    }

    /** What isn't there or isn't strung, and the volts at every terminal: for a test that failed. */
    private static String survey(RepairSite site) {
        LevelGrid grid = LevelGrid.get(site.level());
        StringBuilder b = new StringBuilder();
        site.job().wires().stream().filter(w -> site.wire(w) == null).forEach(w -> b.append("no wire ").append(w).append("; "));
        site.job().parts().forEach((name, p) -> {
            var device = grid.device(site.pos(name));
            b.append(name).append(' ');
            if (device == null) {
                b.append(BuiltInRegistries.BLOCK.getKey(site.level().getBlockState(site.pos(name)).getBlock()).getPath()).append("; ");
                return;
            }
            p.ends().forEach((end, i) -> {
                if (i < device.terminalCount() && device.network() != null) {
                    b.append(end).append(String.format(Locale.ROOT, "%.1f", device.network().voltage(device, i))).append(' ');
                }
            });
            b.append("; ");
        });
        return b.toString();
    }

    private static String failed(RepairSite site, String part) {
        if (!(site.level().getBlockEntity(site.pos(part)) instanceof CircuitBoardBlockEntity board)) {
            return "";
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < board.design().parts().size(); i++) {
            if (board.partFailed(i)) {
                b.append(board.design().parts().get(i).kind()).append(' ');
            }
        }
        return b.toString();
    }

    /** What a player does. Null, or what went wrong. */
    private static String act(RepairSite site, Player player, String[] w) {
        LevelGrid grid = LevelGrid.get(site.level());
        List<String> ends = w.length > 2 ? List.of(w[1], w[2]) : List.of();
        switch (w[0]) {
            case "cut", "rewire" -> {
                if (site.wire(ends) == null) {
                    return "no such wire";
                }
                grid.disconnect(site.wire(ends));
                return w[0].equals("cut") || site.join(ends, "LIGHT") ? null : "it can't be strung";
            }
            case "wire" -> {
                return site.join(ends, "LIGHT") ? null : "it can't be strung";
            }
            default -> {}
        }
        BlockPos pos = site.pos(w[1]);
        BlockState state = site.level().getBlockState(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        switch (w[0]) {
            case "use", "sneak" -> {
                ItemStack stack = w.length > 2 ? item(w[2]) : ItemStack.EMPTY;
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                player.setShiftKeyDown(w[0].equals("sneak"));
                if (stack.isEmpty()) {
                    return state.useWithoutItem(site.level(), player, hit).consumesAction() ? null : "nothing happens";
                }
                if (state.useItemOn(stack, site.level(), player, InteractionHand.MAIN_HAND, hit).consumesAction()) {
                    return null;
                }
                return stack.useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction()
                    ? null : "nothing happens";
            }
            case "place" -> {
                try {
                    BlockState s = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(),
                        w[2] + (w.length > 3 ? "[" + w[3] + "]" : ""), false).blockState();
                    site.level().setBlock(pos, s.rotate(site.level(), pos, site.turned()), Block.UPDATE_ALL);
                    return null;
                } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                    return e.getMessage();
                }
            }
            case "mend", "press" -> {
                if (!(site.level().getBlockEntity(pos) instanceof CircuitBoardBlockEntity board)) {
                    return "no board";
                }
                int part = Integer.parseInt(w[2]);
                ItemStack spare = new ItemStack(io.github.bernasdzn.voltaic.VoltaicItems.component(board.design().parts().get(part).kind()));
                player.setShiftKeyDown(false);
                player.setItemInHand(InteractionHand.MAIN_HAND, w[0].equals("mend") ? spare : ItemStack.EMPTY);
                for (int x = 0; x < 16; x++) {
                    for (int y = 0; y < 16; y++) {
                        Vec3 on = Placement.SURFACE_FLAT.pixel(state, x + 0.5f, 2, y + 0.5f).add(Vec3.atLowerCornerOf(pos));
                        BlockHitResult there = new BlockHitResult(on, Direction.NORTH, pos, false);
                        if (w[0].equals("mend") ? board.partFailed(part)
                                && state.useItemOn(spare, site.level(), player, InteractionHand.MAIN_HAND, there).consumesAction() && !board.partFailed(part)
                            : state.useWithoutItem(site.level(), player, there) != InteractionResult.PASS) {
                            return null;
                        }
                    }
                }
                return "nothing happens";
            }
            default -> {
                return "what is that?";
            }
        }
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow(() -> new IllegalStateException("no item " + id)));
    }
}
