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
package io.github.bernasdzn.voltaic.bench;

import com.google.gson.JsonObject;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.gametest.MachineScript;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.guide.Bench;
import io.github.bernasdzn.voltaic.guide.GuideBook;
import io.github.bernasdzn.voltaic.guide.GuidePage;
import io.github.bernasdzn.voltaic.guide.LiveSpec;
import io.github.bernasdzn.voltaic.guide.Markdown;
import io.github.bernasdzn.voltaic.guide.RigBench;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Benchmarks the mod in a real server at the game's own pace: builds a scene, lets it settle,
 * measures it for a while, clears it, and goes on to the next. Runs only when asked to, with
 * {@code ./gradlew :mod:runBenchServer -Pvoltaic.bench='empty, machine:quiz!, all*2!'}, and writes a
 * line of JSON for each scene (see {@link Meter}) to {@code -Pvoltaic.bench.out}.
 *
 * <p>A scene is made of parts joined by {@code +}; {@code *N} says how many of it, and
 * {@code !} that it is at work rather than only switched on ({@code ?}: not even that):
 * <pre>
 *   empty
 *   machine:NAME      a shipped machine
 *   all               the 20 small ones of them
 *   later             the computers, the factory, the control room, telephones, television, voices
 *   computer:NAME     a schematic of docs/layouts/computer, counting
 *   boards:REGEX      each .pcb of docs/layouts with supplies of its own
 *   rigs:REGEX        the guide's rigs, on pages whose name matches, built for real
 *   lamps:N           N little DC circuits of a supply, a switch and a lamp; aclamps:N on 50 Hz
 *   town:N            one DC network of N lamps; actown:N on 50 Hz. At work a switch is thrown every tick
 *   trains:N          N railways of 80 blocks with a train under way on each; maglevs:N guideways
 *   strings:N         a lamp wired up and taken off again every tick, beside what else is there
 *   guide:REGEX       every live circuit of the guide, on the solver alone
 * </pre>
 */
@EventBusSubscriber(modid = Voltaic.MOD_ID)
public final class WorldBench {
    private WorldBench() {}

    private static final String SCENES = System.getProperty("voltaic.bench", "");
    private static final int SETTLE = Integer.getInteger("voltaic.bench.settle", 120);
    private static final int MEASURE = Integer.getInteger("voltaic.bench.ticks", 160);
    /** A scene the server can't keep up with ends sooner, seconds. */
    private static final double LONGEST = 25;
    /** Keeps the first scene up and shows a player who joins round it: see {@link ViewBench}. */
    private static final boolean SHOW = Boolean.getBoolean("voltaic.bench.show");
    /** Ticks between two scenes, for collections and stragglers. */
    private static final int REST = 20;
    /** Ticks a scene waits, once settled, for the server to have made up what building it took. */
    private static final int LONGEST_CATCHING_UP = 400;
    /** Ticks it waits at most for its machines to be brought up, a cold reactor being the slowest. */
    private static final int LONGEST_WARMING_UP = 16_000;

    private static final List<String> MACHINES = List.of("voltaic16", "crossing", "quiz", "vault", "stopwatch", "slots", "alarm",
        "weather", "beats", "supply", "packing", "link", "departures", "theatre", "hoist", "lighthouse", "organ", "intercom",
        "radiobell", "taperadio");
    /** What came later, and the largest of them: by themselves, for together they fill the site. */
    private static final List<String> LATER = List.of("voltaic65", "factory", "network", "outpost", "control_room", "exchange",
        "studio", "television", "recorder", "voiceradio");

    private static List<String> scenes;
    private static Onlooker onlooker;
    private static Site site;
    private static Meter meter;
    private static JsonObject record;
    private static int next, clock;
    /** When this scene's machines are all running. */
    private static int settled;
    /** Whether anyone is measuring: how long the tick began, and what of it was the benchmark's own. */
    private static long tickStart, own;
    private static GuideBook book;

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent event) {
        if (SCENES.isBlank()) {
            return;
        }
        MinecraftServer server = event.getServer();
        GameRules rules = server.getGameRules();
        for (var r : List.of(GameRules.RULE_DAYLIGHT, GameRules.RULE_WEATHER_CYCLE, GameRules.RULE_DOMOBSPAWNING,
            GameRules.RULE_DOBLOCKDROPS, GameRules.RULE_DO_PATROL_SPAWNING, GameRules.RULE_DO_TRADER_SPAWNING, GameRules.RULE_DOINSOMNIA)) {
            rules.getRule(r).set(false, server);
        }
        server.overworld().setDayTime(6000);
        for (ServerLevel l : server.getAllLevels()) {
            l.noSave = true; // an autosave would land in some scenes and not in others; saving is measured by itself
        }
        onlooker = Onlooker.at(server.overworld(), 0.5, Site.FLOOR + 12, 0.5);
        scenes = List.of(SCENES.split("\\s*,\\s*"));
        clock = -100; // the world loads around the onlooker
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onTickStart(ServerTickEvent.Pre event) {
        tickStart = System.nanoTime();
        own = 0;
    }

    /** Called by the grid while its networks and boards both stand still. */
    private static void look() {
        long t0 = System.nanoTime();
        meter.solved();
        own += System.nanoTime() - t0;
    }

    /** After the grid's own handler: the networks are done and stand still. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLevelTickStart(LevelTickEvent.Pre event) {
        if (scenes == null || event.getLevel().dimension() != Level.OVERWORLD) {
            return;
        }
        long t0 = System.nanoTime();
        if (site != null) {
            long now = Math.max(0, clock);
            for (var e : site.scripts.values()) {
                for (MachineScript s : e) {
                    if (now >= 10) {
                        s.tick(now);
                    }
                }
            }
            for (var d : site.doings) {
                d.accept(now);
            }
        }
        own += System.nanoTime() - t0;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTickEnd(ServerTickEvent.Post event) {
        if (scenes == null) {
            return;
        }
        long nanos = System.nanoTime() - tickStart - own;
        ServerLevel level = event.getServer().overworld();
        try {
            advance(level, nanos);
        } catch (RuntimeException | IOException e) {
            Voltaic.LOGGER.error("bench: {} failed", next < scenes.size() ? scenes.get(next) : "?", e);
            Runtime.getRuntime().halt(1);
        }
    }

    private static void advance(ServerLevel level, long nanos) throws IOException {
        clock++;
        if (site == null) {
            if (clock >= 0) {
                build(level);
            }
            return;
        }
        if (SHOW) {
            show(level);
            return;
        }
        if (meter == null) {
            record.addProperty("settling_max_ms", Math.max(record.get("settling_max_ms").getAsDouble(), nanos / 1e6));
            if (clock == settled && !site.warm() && clock < LONGEST_WARMING_UP) {
                settled++;
            } else if (clock == settled) {
                record.addProperty("warm_ticks", clock);
                System.gc();
            } else if (clock > settled && (caughtUp(level.getServer()) || clock > settled + LONGEST_CATCHING_UP)) {
                level.getServer().execute(() -> {
                    meter = new Meter(LevelGrid.get(level), onlooker);
                    LevelGrid.get(level).setWhenIdle(WorldBench::look);
                });
            }
            return;
        }
        meter.ticked(nanos);
        if (meter.ticks() < MEASURE && meter.seconds() < LONGEST) {
            return;
        }
        LevelGrid.get(level).setWhenIdle(null);
        JsonObject out = meter.finish();
        record.entrySet().forEach(e -> out.add(e.getKey(), e.getValue()));
        meter = null;
        LevelGrid grid = LevelGrid.get(level);
        out.addProperty("devices", grid.grid().devices().size());
        out.addProperty("wires", grid.cables().size());
        out.addProperty("networks", grid.grid().networks().size());
        JsonObject played = new JsonObject();
        site.scripts.forEach((name, s) -> {
            JsonObject o = new JsonObject();
            o.addProperty("rounds", s.stream().mapToInt(MachineScript::rounds).sum());
            o.addProperty("wrong", s.stream().mapToInt(MachineScript::failures).sum()
                + s.stream().filter(x -> x.failure() != null).count());
            played.add(name, o);
        });
        out.add("played", played);
        if (site.trips > 0) {
            out.addProperty("trips", site.trips);
        }
        saving(level, grid, out);
        System.gc();
        System.gc();
        out.addProperty("heap_mb", (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1e6);
        long t0 = System.nanoTime();
        site.clear();
        out.addProperty("clear_ms", (System.nanoTime() - t0) / 1e6);
        site = null;
        String line = out.toString();
        Files.writeString(Path.of(System.getProperty("voltaic.bench.out", "bench.jsonl")), line + "\n", StandardOpenOption.CREATE,
            StandardOpenOption.APPEND);
        Voltaic.LOGGER.info("bench: {}", line);
        clock = -REST;
        if (++next >= scenes.size()) {
            Voltaic.LOGGER.info("bench: done");
            scenes = null;
            level.getServer().halt(false);
        }
    }

    /** Whether the server is on time: running ticks back to back, it gives the solves less time than a tick has. */
    private static boolean caughtUp(MinecraftServer server) {
        return Util.getNanos() < server.getNextTickTime();
    }

    /** What a shown scene is seen from: turned away from it, from above, from in front of it, from its middle. */
    static final List<String> VIEWS = List.of("away", "above", "street", "inside");
    /** How long the player stands at each. */
    static final int VIEW_SECONDS = Integer.getInteger("voltaic.bench.seconds", 14);
    private static int shown = -1;
    private static long since;

    /** Leads the player who watches from one view of the scene to the next. */
    private static void show(ServerLevel level) {
        ServerPlayer guest = level.players().stream().filter(p -> !onlooker.is(p)).findFirst().orElse(null);
        if (clock < SETTLE || guest == null) {
            return;
        }
        if (shown < 0) {
            guest.setGameMode(GameType.SPECTATOR);
        } else if (System.nanoTime() - since < VIEW_SECONDS * 1_000_000_000L) {
            return;
        }
        since = System.nanoTime();
        if (++shown >= VIEWS.size()) {
            level.getServer().halt(false);
            return;
        }
        AABB b = site.bounds();
        Vec3 m = b.getCenter();
        switch (VIEWS.get(shown)) {
            case "away" -> guest.teleportTo(level, m.x, Site.FLOOR + 24, b.minZ - 14, 180, 0);
            case "above" -> guest.teleportTo(level, m.x, Site.FLOOR + 24, b.minZ - 14, 0, 40);
            case "street" -> guest.teleportTo(level, m.x, Site.FLOOR + 2, b.minZ - 6, 0, 0);
            default -> guest.teleportTo(level, m.x, Site.FLOOR + 3, m.z, 0, 10);
        }
    }

    /** What the grid's save costs: made on the server thread at every autosave, and read as a world opens. */
    private static void saving(ServerLevel level, LevelGrid grid, JsonObject out) throws IOException {
        long t0 = System.nanoTime();
        CompoundTag tag = grid.save(new CompoundTag(), level.registryAccess());
        long t1 = System.nanoTime();
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        NbtIo.writeCompressed(tag, file);
        long t2 = System.nanoTime();
        LevelGrid.reloaded(grid, level.registryAccess()).grid().networks();
        long t3 = System.nanoTime();
        JsonObject o = new JsonObject();
        o.addProperty("make_ms", (t1 - t0) / 1e6);
        o.addProperty("write_ms", (t2 - t1) / 1e6);
        o.addProperty("kb", file.size() / 1e3);
        o.addProperty("load_ms", (t3 - t2) / 1e6 - (t1 - t0) / 1e6);
        out.add("save", o);
    }

    // ---- scenes ------------------------------------------------------------------------

    private static final Pattern PART = Pattern.compile("([a-z0-9_]+)(?::([^*!?]*))?(?:\\*(\\d+))?([!?]?)");

    private static void build(ServerLevel level) {
        String scene = scenes.get(next);
        Voltaic.LOGGER.info("bench: building {}", scene);
        record = new JsonObject();
        record.addProperty("scene", scene);
        record.addProperty("settling_max_ms", 0);
        Path layouts = Path.of(System.getProperty("voltaic.layouts", "docs/layouts/radio")).getParent();
        site = new Site(level, layouts);
        clock = 0;
        settled = SETTLE;
        long t0 = System.nanoTime();
        for (String part : scene.split("\\+")) {
            Matcher m = PART.matcher(part.strip());
            if (!m.matches()) {
                throw new IllegalArgumentException("no scene '" + part + "'");
            }
            String arg = m.group(2) == null ? "" : m.group(2);
            int copies = m.group(3) == null ? 1 : Integer.parseInt(m.group(3));
            for (int i = 0; i < copies; i++) {
                part(m.group(1), arg, m.group(4));
            }
        }
        record.addProperty("build_ms", (System.nanoTime() - t0) / 1e6);
        onlooker.lookAt(site.middle());
    }

    private static void part(String what, String arg, String how) {
        boolean on = !how.equals("?"), work = how.equals("!");
        switch (what) {
            case "empty" -> { }
            case "machine" -> site.machine(arg, on, work);
            case "all" -> MACHINES.forEach(name -> site.machine(name, on, work));
            case "later" -> LATER.forEach(name -> site.machine(name, on, work));
            case "trains", "maglevs" -> {
                for (int i = 0; i < Integer.parseInt(arg); i++) {
                    site.railway(what.equals("maglevs"));
                }
            }
            case "computer" -> site.computer(arg);
            case "boards" -> site.boards(arg);
            case "rigs" -> rigs(arg);
            case "lamps", "aclamps" -> site.lamps(Integer.parseInt(arg), what.startsWith("ac"));
            case "town", "actown" -> {
                List<BlockPos> switches = site.town(Integer.parseInt(arg), what.startsWith("ac"));
                if (work) {
                    site.doings.add(now -> {
                        if (now > 20) {
                            site.click(switches.get((int) (now / 2 % switches.size()))); // off, and on again the next tick
                        }
                    });
                }
            }
            case "strings" -> strings();
            case "guide" -> guide(arg);
            default -> throw new IllegalArgumentException("no scene '" + what + "'");
        }
    }

    /** A lamp whose wire is strung and taken off again, turn about. */
    private static void strings() {
        BlockPos at = site.plot(2, 2, 1);
        site.set(at, RigBench.state("creative_dc_source"));
        site.set(at.east(), RigBench.state("incandescent_lamp[facing=up,bulb=120v_60w]"));
        site.doings.add(now -> {
            var wire = site.grid.findCable(at, 0, at.east(), 0);
            if (wire == null) {
                site.wire(at, 0, at.east(), 0, Wire.Gauge.LIGHT);
            } else {
                site.grid.disconnect(wire);
            }
        });
    }

    private static GuideBook book() {
        if (book == null) {
            try {
                book = GuideBook.load(ModList.get().getModFileById(Voltaic.MOD_ID).getFile().findResource("assets", Voltaic.MOD_ID));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }
        return book;
    }

    private static void rigs(String only) {
        for (GuidePage p : book().pages()) {
            for (Markdown.Widget w : p.widgets()) {
                if (w.type().equals("rig") && p.id.matches(".*(" + only + ").*")) {
                    site.rig(RigBench.plan(w.fields()));
                }
            }
        }
    }

    /** Runs the guide's circuits one after another for two seconds of their time each, and says what each costs. */
    private static void guide(String only) {
        JsonObject costs = new JsonObject();
        for (int pass = 0; pass < 2; pass++) { // the first warms the code up
            for (GuidePage p : book().pages()) {
                int i = 0;
                for (Markdown.Widget w : p.widgets()) {
                    if (!List.of("demo", "rig").contains(w.type()) || !p.id.matches(".*(" + only + ").*")) {
                        continue;
                    }
                    LiveSpec spec = LiveSpec.of(w, book().layouts());
                    Bench bench = spec.build();
                    double left = spec.warm;
                    long until = System.nanoTime() + 3_000_000_000L;
                    while (left > 0 && System.nanoTime() < until) {
                        left = spec.warmUp(bench, left, until);
                    }
                    double from = bench.time();
                    long t0 = System.nanoTime();
                    for (int t = 0; t < 40 && System.nanoTime() - t0 < 2_000_000_000L; t++) {
                        bench.advance(LevelGrid.TICK_SECONDS, Long.MAX_VALUE);
                    }
                    double ms = (System.nanoTime() - t0) / 1e6;
                    double ran = bench.time() - from;
                    if (pass == 1) {
                        costs.addProperty(p.id + (i > 0 ? "#" + (i + 1) : ""), ran > 0 ? ms / ran * LevelGrid.TICK_SECONDS : -1);
                    }
                    i++;
                }
            }
        }
        record.add("guide_ms_per_tick", costs);
    }
}
