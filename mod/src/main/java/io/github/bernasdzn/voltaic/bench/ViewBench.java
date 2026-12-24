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
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * What a scene costs the game that shows it. A bench server started with
 * {@code -Pvoltaic.bench.show} keeps its first scene up; {@code ./gradlew :mod:runBenchClient}
 * joins it, is led from one {@linkplain WorldBench#VIEWS view} to the next, and writes a line for each:
 * milliseconds a frame in all, and of the render thread's own time in the block entities' renderers (nearly all of them this mod's)
 * and in its wires.
 */
@EventBusSubscriber(modid = Voltaic.MOD_ID, value = Dist.CLIENT)
public final class ViewBench {
    private ViewBench() {}

    /** Of a view's time, how long chunks get to load and code to be compiled. */
    private static final int WARM = Math.min(6, WorldBench.VIEW_SECONDS / 2);
    private static final String OUT = System.getProperty("voltaic.view", "");

    private static int view = -1, frames;
    private static Vec3 at = Vec3.ZERO;
    private static float yaw;
    private static long arrived, start, cpu, mark, blockEntities, wires;

    @SubscribeEvent
    public static void onFrame(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (OUT.isEmpty() || mc.player == null || !mc.player.isSpectator()) {
            return;
        }
        long now = System.nanoTime();
        if (mc.player.position().distanceTo(at) > 1 || Math.abs(mc.player.getYRot() - yaw) > 1) {
            finish(now);
            at = mc.player.position();
            yaw = mc.player.getYRot();
            view++;
            arrived = now;
            mc.options.hideGui = true;
            mc.options.enableVsync().set(false);
            mc.options.framerateLimit().set(260);
        }
        if (start == 0 && now - arrived > WARM * 1_000_000_000L) {
            start = now;
            cpu = cpuTime();
            frames = 0;
            blockEntities = wires = 0;
            Screenshot.grab(mc.gameDirectory, "view-" + view + ".png", mc.getMainRenderTarget(), c -> {});
        }
        frames++;
    }

    @SubscribeEvent
    public static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        if (!OUT.isEmpty() && view >= 0) {
            finish(System.nanoTime());
            Minecraft.getInstance().stop();
        }
    }

    private static void finish(long now) {
        if (start == 0 || frames == 0) {
            return;
        }
        JsonObject o = new JsonObject();
        o.addProperty("view", WorldBench.VIEWS.get(Math.min(view, WorldBench.VIEWS.size() - 1)));
        o.addProperty("frames", frames);
        o.addProperty("fps", frames * 1e9 / (now - start));
        o.addProperty("frame_ms", (now - start) / 1e6 / frames);
        o.addProperty("cpu_ms", (cpuTime() - cpu) / 1e6 / frames);
        o.addProperty("block_entities_ms", blockEntities / 1e6 / frames);
        o.addProperty("wires_ms", wires / 1e6 / frames);
        start = 0;
        try {
            Files.writeString(Path.of(OUT), o + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            Voltaic.LOGGER.error("bench: {}", o, e);
        }
        Voltaic.LOGGER.info("bench: {}", o);
    }

    /** This thread's own time: a frame also waits, for the graphics card or what stands in for one. */
    private static long cpuTime() {
        return ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void beforeStage(RenderLevelStageEvent event) {
        if (start != 0 && event.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            long now = cpuTime();
            blockEntities += now - mark;
            mark = now;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void afterStage(RenderLevelStageEvent event) {
        if (start == 0) {
            return;
        }
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            wires += cpuTime() - mark;
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            mark = cpuTime();
        }
    }
}
