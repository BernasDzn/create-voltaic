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

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.wire.WireSpoolItem;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.grid.TerminalAim;
import io.github.bernasdzn.voltaic.grid.WireGeometry;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Terminals as a player sees them: where the models have their posts, and what pointing at them does. */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TerminalPostTests {
    private TerminalPostTests() {}

    /** How far the middle of a cap may be from the block's anchor, in pixels. */
    private static final double OFF = 0.3;

    /** One face of a part of a model; {@code name} is the part's own, terminal_ and its sign for a cap. */
    private record Cap(Vec3 middle, Direction out, String name) {}

    /**
     * In every state of every electrical block, each terminal's anchor is the middle of the outer
     * face of a cap of the model, on the side the block says the terminal points, and the cap has
     * the colour the terminal is marked with. (Boards draw their pins themselves; an earth terminal
     * on a frame may be a screw in its casing, and an old card frame has two terminals to a post.)
     */
    @GameTest(template = "bench", timeoutTicks = 100)
    public static void terminalsSitOnPosts(GameTestHelper h) throws IOException {
        if (RadioGameTests.skip(h, "terminalsSitOnPosts")) {
            return;
        }
        TreeSet<String> wrong = new TreeSet<>();
        int looked = 0;
        for (Block b : BuiltInRegistries.BLOCK) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(b);
            if (!id.getNamespace().equals(Voltaic.MOD_ID) || !(b instanceof ElectricalBlock eb) || b == VoltaicBlocks.CIRCUIT_BOARD.get()) {
                continue;
            }
            JsonObject variants = variants(json("blockstates/" + id.getPath()));
            for (BlockState state : b.getStateDefinition().getPossibleStates()) {
                List<Cap> caps = null;
                for (int t = 0; t < eb.terminalCount(state); t++) {
                    Direction out = eb.hasTerminal(state, t)
                        ? eb.terminalDirection(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, state, t) : null;
                    if (out == null || eb.isFrameTerminal(state, t) || b == VoltaicBlocks.CARD_FRAME.get()) {
                        continue;
                    }
                    caps = caps == null ? caps(variants, state) : caps;
                    looked++;
                    Vec3 at = eb.terminalAnchor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, state, t);
                    int tint = eb.terminalTint(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, state, t);
                    String sign = tint == ElectricalBlock.TINT_POSITIVE ? "+" : tint == ElectricalBlock.TINT_NEGATIVE ? "-"
                        : tint == ElectricalBlock.TINT_INLINE ? "0" : "";
                    String there = "";
                    boolean good = false;
                    for (Cap c : caps) {
                        if (c.middle().distanceTo(at) * 16 <= OFF) {
                            good |= c.out() == out && c.name().startsWith("terminal_" + sign);
                            there += " " + c.out() + (c.name().isEmpty() ? "" : " " + c.name());
                        }
                    }
                    if (!good) {
                        wrong.add(id.getPath() + " terminal " + t + (there.isEmpty() ? ": no part of the model ends at its anchor"
                            : ": points the wrong way or has another sign than its cap"));
                        Voltaic.LOGGER.info("post: {} terminal {} says {} {} at {}, model has{}", state, t, out, sign, at.scale(16), there);
                    }
                }
            }
        }
        h.assertTrue(looked > 500, "looked at " + looked + " terminals");
        h.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        h.succeed();
    }

    /**
     * tools/machines/terminals.json, which the schematics' wires go by, has every block's terminals where the game has them. A stale
     * one is written anew.
     */
    @GameTest(template = "bench", timeoutTicks = 100)
    public static void toolsKnowTheTerminals(GameTestHelper h) throws IOException {
        if (RadioGameTests.skip(h, "toolsKnowTheTerminals")) {
            return;
        }
        List<String> lines = new ArrayList<>();
        for (Block b : BuiltInRegistries.BLOCK) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(b);
            if (!id.getNamespace().equals(Voltaic.MOD_ID) || !(b instanceof ElectricalBlock eb) || b == VoltaicBlocks.CIRCUIT_BOARD.get()) {
                continue;
            }
            TreeSet<String> states = new TreeSet<>();
            for (BlockState state : b.getStateDefinition().getPossibleStates()) {
                if (state.getOptionalValue(Placement.TURN).orElse(0) + state.getOptionalValue(Placement.HALF_TURN).orElse(0) > 0) {
                    continue; // (the schematics have everything as it is first put down)
                }
                StringBuilder way = new StringBuilder(), at = new StringBuilder();
                for (var p : List.of("face", "facing", "axis")) {
                    for (var q : state.getProperties()) {
                        if (q.getName().equals(p)) {
                            way.append(way.isEmpty() ? "" : ",").append(state.getValue(q).toString().toLowerCase(java.util.Locale.ROOT));
                        }
                    }
                }
                for (int t = 0; t < eb.terminalCount(state); t++) {
                    if (eb.hasTerminal(state, t)) {
                        Vec3 v = eb.terminalAnchor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, state, t);
                        String label = eb.terminalLabel(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, state, t);
                        at.append(at.isEmpty() ? "" : ", ").append(String.format(java.util.Locale.ROOT, "[%d, \"%s\", %.4f, %.4f, %.4f]", t,
                            label == null ? "" : label.substring(label.lastIndexOf('.') + 1), v.x, v.y, v.z));
                    }
                }
                states.add("\"" + way + "\": [" + at + "]");
            }
            lines.add("\"" + id + "\": {\n  " + String.join(",\n  ", states) + "\n}");
        }
        String now = "{\n" + String.join(",\n", lines) + "\n}\n";
        Path file = Path.of(System.getProperty("voltaic.layouts", "docs/layouts/radio")).resolve("../../../tools/machines/terminals.json").normalize();
        boolean same = Files.exists(file) && Files.readString(file).equals(now);
        if (!same) {
            Files.writeString(file, now);
        }
        h.assertTrue(same, "terminals.json was out of date; it is written anew, build the machines again");
        h.succeed();
    }

    private static final Map<String, List<Cap>> MODELS = new HashMap<>();

    /** The middles of all faces of the model of {@code state}, turned as the state turns it, in blocks. */
    private static List<Cap> caps(JsonObject variants, BlockState state) throws IOException {
        List<Cap> out = new ArrayList<>();
        for (Map.Entry<String, JsonElement> v : variants.entrySet()) {
            if (!fits(v.getKey(), state)) {
                continue;
            }
            JsonObject variant = (v.getValue().isJsonArray() ? v.getValue().getAsJsonArray().get(0) : v.getValue()).getAsJsonObject();
            int x = variant.has("x") ? variant.get("x").getAsInt() : 0, y = variant.has("y") ? variant.get("y").getAsInt() : 0;
            Quaternionf turn = new Quaternionf().rotateYXZ((float) Math.toRadians(-y), (float) Math.toRadians(-x), 0);
            out.addAll(turned(model(variant.get("model").getAsString()), turn));
        }
        return out;
    }

    private static List<Cap> turned(List<Cap> caps, Quaternionf turn) {
        List<Cap> out = new ArrayList<>();
        for (Cap c : caps) {
            Vector3f p = turn.transform(c.middle().subtract(0.5, 0.5, 0.5).toVector3f());
            Vector3f n = turn.transform(new Vector3f(c.out().getStepX(), c.out().getStepY(), c.out().getStepZ()));
            out.add(new Cap(new Vec3(p.x + 0.5, p.y + 0.5, p.z + 0.5), Direction.getNearest(n.x, n.y, n.z), c.name()));
        }
        return out;
    }

    /** The variants of a blockstate file; the parts of a multipart one are named the same way. */
    private static JsonObject variants(JsonObject file) {
        if (!file.has("multipart")) {
            return file.getAsJsonObject("variants");
        }
        JsonObject out = new JsonObject();
        for (JsonElement e : file.getAsJsonArray("multipart")) {
            JsonObject part = e.getAsJsonObject();
            StringBuilder when = new StringBuilder();
            if (part.has("when")) {
                for (Map.Entry<String, JsonElement> w : part.getAsJsonObject("when").entrySet()) {
                    when.append(w.getKey()).append('=').append(w.getValue().getAsString()).append(',');
                }
            }
            while (out.has(when.toString())) {
                when.append(',');
            }
            out.add(when.toString(), part.get("apply"));
        }
        return out;
    }

    private static boolean fits(String variant, BlockState state) {
        for (String part : variant.split(",")) {
            if (part.isEmpty()) {
                continue;
            }
            String[] kv = part.split("=");
            Property<?> p = state.getBlock().getStateDefinition().getProperty(kv[0]);
            if (p == null || !kv[1].equals(value(state, p))) {
                return false;
            }
        }
        return true;
    }

    private static <T extends Comparable<T>> String value(BlockState state, Property<T> p) {
        return p.getName(state.getValue(p));
    }

    private static List<Cap> model(String name) throws IOException {
        List<Cap> known = MODELS.get(name);
        if (known != null) {
            return known;
        }
        List<Cap> out = new ArrayList<>();
        ResourceLocation id = ResourceLocation.parse(name);
        if (id.getNamespace().equals(Voltaic.MOD_ID)) {
            JsonObject m = json("models/" + id.getPath());
            if (m.has("elements")) {
                for (JsonElement e : m.getAsJsonArray("elements")) {
                    String called = e.getAsJsonObject().has("name") ? e.getAsJsonObject().get("name").getAsString() : "";
                    Vec3 a = vec(e.getAsJsonObject().getAsJsonArray("from")), b = vec(e.getAsJsonObject().getAsJsonArray("to"));
                    for (Direction d : Direction.values()) {
                        Vec3 half = b.subtract(a).scale(0.5);
                        out.add(new Cap(a.add(half).add(half.x * d.getStepX(), half.y * d.getStepY(), half.z * d.getStepZ()).scale(1 / 16.0), d, called));
                    }
                }
            } else if (m.has("children")) { // (a lamp's socket, filament and glass)
                for (Map.Entry<String, JsonElement> child : m.getAsJsonObject("children").entrySet()) {
                    out.addAll(model(child.getValue().getAsJsonObject().get("parent").getAsString()));
                }
            } else if (m.has("parent")) {
                out = model(m.get("parent").getAsString());
            }
            if (m.has("transform")) { // (turned on its wall: art/tools/kit/turns.py)
                JsonObject by = m.getAsJsonObject("transform").getAsJsonObject("rotation");
                String axis = by.keySet().iterator().next();
                float angle = (float) Math.toRadians(by.get(axis).getAsFloat());
                Quaternionf turn = new Quaternionf();
                out = turned(out, axis.equals("z") ? turn.rotationZ(angle) : turn.rotationY(angle));
            }
        }
        MODELS.put(name, out);
        return out;
    }

    private static Vec3 vec(JsonArray a) {
        return new Vec3(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble());
    }

    private static JsonObject json(String path) throws IOException {
        String file = "/assets/" + Voltaic.MOD_ID + "/" + path + ".json";
        try (InputStream in = Voltaic.class.getResourceAsStream(file)) {
            if (in == null) {
                throw new IOException("no " + file);
            }
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    /**
     * Pointing at a supply's posts finds each of them, pointing between or behind them doesn't, and
     * a spool used on one and then on a lamp's joins those two; used on the first again it is put away.
     */
    @GameTest(template = "bench", timeoutTicks = 100)
    public static void spoolJoinsTheTerminalsPointedAt(GameTestHelper h) {
        if (RadioGameTests.skip(h, "spoolJoinsTheTerminalsPointedAt")) {
            return;
        }
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(7, 5, 7))) {
            h.setBlock(at, Blocks.AIR.defaultBlockState());
        }
        h.setBlock(new BlockPos(2, 2, 3), VoltaicBlocks.LEAD_ACID_BATTERY.getDefaultState());
        h.setBlock(new BlockPos(5, 2, 3), VoltaicBlocks.LEAD_ACID_BATTERY.getDefaultState());
        BlockPos a = h.absolutePos(new BlockPos(2, 2, 3)), b = h.absolutePos(new BlockPos(5, 2, 3));
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        for (BlockPos pos : List.of(a, b)) {
            for (int t = 0; t < 2; t++) {
                Vec3 post = WireGeometry.anchor(h.getLevel(), pos, t);
                for (Vec3 from : List.of(post.add(0.3, 2, 0.2), post.add(1.5, 1.5, 1), post.add(-0.5, 1, -2))) {
                    TerminalAim.Target got = TerminalAim.pick(h.getLevel(), p, from, post.subtract(from).normalize(), 4.5);
                    h.assertTrue(new TerminalAim.Target(pos, t).equals(got), "pointing at " + pos + " " + t + " finds " + got);
                }
            }
        }
        Vec3 post = WireGeometry.anchor(h.getLevel(), a, 0), below = post.add(0, -1.5, 0);
        h.assertTrue(TerminalAim.pick(h.getLevel(), p, below, new Vec3(0, 1, 0), 4.5) == null, "not through the block it stands on");
        Vec3 side = Vec3.atCenterOf(a).add(0, -0.3, 2);
        h.assertTrue(TerminalAim.pick(h.getLevel(), p, side, new Vec3(0, 0, -1), 4.5) == null, "nor by the block's side");

        // a lamp's outline is a box round its cage: its post shows beside the cage and can be pointed at
        BlockPos l = h.absolutePos(new BlockPos(4, 2, 6));
        h.setBlock(new BlockPos(4, 2, 6), VoltaicBlocks.INCANDESCENT_LAMP.getDefaultState()
            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, Direction.NORTH));
        Vec3 lampPost = WireGeometry.anchor(h.getLevel(), l, 0), front = lampPost.add(-0.2, 0.2, -3.5);
        TerminalAim.Target lamp = TerminalAim.pick(h.getLevel(), p, front, lampPost.subtract(front).normalize(), 4.5);
        h.assertTrue(new TerminalAim.Target(l, 0).equals(lamp), "the lamp's post by the wall, found " + lamp);

        ItemStack spool = VoltaicItems.COPPER_WIRE_LIGHT.asStack(2);
        p.setItemInHand(InteractionHand.MAIN_HAND, spool);
        WireSpoolItem item = (WireSpoolItem) spool.getItem();
        LevelGrid grid = LevelGrid.get(h.getLevel());
        item.useOnTerminal(h.getLevel(), p, spool, a, 0);
        item.useOnTerminal(h.getLevel(), p, spool, a, 0);
        h.assertTrue(WireSpoolItem.selection(spool) == null, "the same terminal again puts the wire away");
        item.useOnTerminal(h.getLevel(), p, spool, a, 0);
        item.useOnTerminal(h.getLevel(), p, spool, b, 1);
        h.assertTrue(grid.findCable(a, 0, b, 1) != null, "the two are joined");
        h.assertTrue(spool.getCount() == 1 && WireSpoolItem.selection(spool) == null, "for one spool");
        item.useOnTerminal(h.getLevel(), p, spool, a, 0);
        item.useOnTerminal(h.getLevel(), p, spool, b, 1);
        h.assertTrue(spool.getCount() == 1 && WireSpoolItem.selection(spool) != null, "a wire that is there already isn't doubled, and the first end stays on");
        h.succeed();
    }
}
