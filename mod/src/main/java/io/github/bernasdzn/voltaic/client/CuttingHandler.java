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
package io.github.bernasdzn.voltaic.client;

import io.github.bernasdzn.voltaic.client.HintPanel.Line;
import io.github.bernasdzn.voltaic.client.render.CableRenderer;
import io.github.bernasdzn.voltaic.content.wire.WireCutterItem;
import io.github.bernasdzn.voltaic.content.wire.WireSpoolItem;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.TerminalAim;
import io.github.bernasdzn.voltaic.grid.WireGeometry;
import io.github.bernasdzn.voltaic.network.CableSyncPayload;
import io.github.bernasdzn.voltaic.network.TerminalUsePayload;
import io.github.bernasdzn.voltaic.network.WireCutPayload;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import static io.github.bernasdzn.voltaic.client.HintPanel.AMBER;
import static io.github.bernasdzn.voltaic.client.HintPanel.LABEL;

/**
 * What a player sees with wire cutters in hand. The wire they would cut lights up from where they
 * point out to both its ends, a bright band shows where the jaws are, the terminals it joins are
 * outlined and all is named above the hotbar. On a terminal, all its wires light up. A click cuts
 * exactly what is lit, and the light draws back from the cut to the ends.
 */
public final class CuttingHandler {
    private CuttingHandler() {}

    /** A lit stretch of a wire hanging from {@code a} to {@code b}: from where to where, 0 to 1, how much thicker than the wire, and 0xAARRGGBB. */
    public record Strip(Vec3 a, Vec3 b, int gauge, float from, float to, float thicker, int colour) {}

    /** What the cutters would cut: one wire, or all those on a terminal. */
    private record Aim(@Nullable WireGeometry.Hit wire, @Nullable TerminalAim.Target post) {}

    /** A wire that is lit, or on its way to or from it. */
    private static final class Mark {
        Vec3 a = Vec3.ZERO, b = Vec3.ZERO;
        /** Whether it is to be lit, and whether the jaws are on it. */
        boolean wanted, jaws;
        /** Where on it the light began, where the jaws are and where they are drawn. */
        double began, at, drawnAt;
        float on, spread, band;
    }

    /** What is left of the light of a wire that was cut. */
    private static final class Snip {
        Vec3 a, b;
        int gauge;
        double at;
        float gone;
    }

    private static final int LIT = 0xF0C265, JAWS = 0xFFF3D6;
    /** Seconds the light takes to come, to run to the ends, to go, and to draw back from a cut. */
    private static final float COMES = 0.1f, SPREADS = 0.24f, GOES = 0.2f, DRAWS_BACK = 0.32f;
    /** How quickly the band follows the crosshair along the wire, per second. */
    private static final float FOLLOW = 24;
    /** Half the length of the band, in blocks. */
    private static final double BAND = 0.05;
    /** How much of the wire the light covers up: its own covering still shows through. */
    private static final float SOLID = 0.78f;
    private static final float THICKER = 1.18f, BAND_THICKER = 1.7f;

    private static final Map<CableSyncPayload.Entry, Mark> MARKS = new LinkedHashMap<>();
    private static final List<Snip> SNIPS = new ArrayList<>();
    private static final Ease.Clock CLOCK = new Ease.Clock();
    /** The wires there were when last looked. */
    private static List<CableSyncPayload.Entry> wires = List.of();

    static void clear() {
        MARKS.clear();
        SNIPS.clear();
    }

    // ---- what they would cut -----------------------------------------------------------

    /** A wire in front goes before the terminal behind it, unless the player sneaks. */
    @Nullable
    private static Aim aim(ClientLevel level, LocalPlayer player) {
        WireGeometry.Hit wire = WireCutterItem.aim(level, player, ClientCables.spans(), 1);
        TerminalAim.Target post = wire == null || player.isShiftKeyDown() ? TerminalAim.of(level, player, 1) : null;
        return post != null ? new Aim(null, post) : wire != null ? new Aim(wire, null) : null;
    }

    /** Cuts what is lit; false when nothing is. */
    static boolean cut(ClientLevel level, LocalPlayer player, boolean offHand) {
        Aim aim = aim(level, player);
        if (aim == null) {
            return false;
        }
        PacketDistributor.sendToServer(aim.post() != null ? new TerminalUsePayload(aim.post().pos(), aim.post().term(), offHand)
            : new WireCutPayload(ClientCables.spans().get(aim.wire().index()), (float) aim.wire().along(), offHand));
        return true;
    }

    // ---- what is shown -----------------------------------------------------------------

    /** Every tick, before {@link #show}: nothing is to be lit. */
    static void begin() {
        for (Mark m : MARKS.values()) {
            m.wanted = m.jaws = false;
        }
    }

    /** Lights up what a click would cut, and says what that is. */
    static List<Line> show(ClientLevel level, LocalPlayer player, TerminalOutlines outlines) {
        Aim aim = aim(level, player);
        if (aim == null) {
            return List.of();
        }
        return aim.post() != null ? post(level, aim.post(), outlines) : wire(level, aim.wire(), outlines);
    }

    private static List<Line> wire(ClientLevel level, WireGeometry.Hit hit, TerminalOutlines outlines) {
        CableSyncPayload.Entry c = ClientCables.get().get(hit.index());
        Mark m = mark(level, c, hit.along());
        m.jaws = true;
        m.at = hit.along();
        if (m.band == 0) {
            m.drawnAt = m.at;
        }
        TerminalAim.Target a = new TerminalAim.Target(BlockPos.of(c.a()), c.termA()), b = new TerminalAim.Target(BlockPos.of(c.b()), c.termB());
        end(level, a, outlines);
        end(level, b, outlines);
        List<Line> say = new ArrayList<>();
        say.add(new Line(name(level, a), tint(level, a), a));
        say.add(new Line(Component.translatable("voltaic.wire_cutter.hint.to", name(level, b)), tint(level, b), b));
        say.add(new Line(Component.translatable("voltaic.wire_cutter.hint.cut", Component.keybind("key.use"),
            String.format(Locale.ROOT, "%.1f", WireSpoolItem.cableLength(m.a, m.b, CableRenderer.gauge(c.gauge())))), AMBER));
        return say;
    }

    private static List<Line> post(ClientLevel level, TerminalAim.Target post, TerminalOutlines outlines) {
        BlockState state = level.getBlockState(post.pos());
        ElectricalBlock block = (ElectricalBlock) state.getBlock();
        outlines.aim(ConnectingHandler.box(level, post.pos(), post.term()), block.terminalTint(level, post.pos(), state, post.term()),
            ConnectingHandler.lineWidth(block, state, post.term(), 1 / 48f));
        long pos = post.pos().asLong();
        int n = 0;
        for (CableSyncPayload.Entry c : ClientCables.get()) {
            boolean first = c.a() == pos && c.termA() == post.term();
            if (first || c.b() == pos && c.termB() == post.term()) {
                mark(level, c, first ? 0 : 1);
                end(level, first ? new TerminalAim.Target(BlockPos.of(c.b()), c.termB()) : new TerminalAim.Target(BlockPos.of(c.a()), c.termA()), outlines);
                n++;
            }
        }
        return List.of(new Line(name(level, post), tint(level, post), post),
            n > 0 ? new Line(Component.translatable("voltaic.wire.hint.cut", Component.keybind("key.use"), n), AMBER)
                : new Line(Component.translatable("voltaic.wire.hint.none"), LABEL));
    }

    /** This wire is to be lit, from {@code from} of its length outwards if it isn't yet. */
    private static Mark mark(ClientLevel level, CableSyncPayload.Entry c, double from) {
        Mark m = MARKS.computeIfAbsent(c, k -> new Mark());
        if (m.on == 0) {
            m.began = from;
            m.spread = 0;
        }
        m.wanted = true;
        m.a = WireGeometry.anchor(level, BlockPos.of(c.a()), c.termA());
        m.b = WireGeometry.anchor(level, BlockPos.of(c.b()), c.termB());
        return m;
    }

    /** Outlines the terminal at an end of a wire. */
    private static void end(ClientLevel level, TerminalAim.Target t, TerminalOutlines outlines) {
        BlockState state = level.getBlockState(t.pos());
        if (there(level, t, state)) {
            ElectricalBlock block = (ElectricalBlock) state.getBlock();
            outlines.terminal(t.pos(), t.term(), ConnectingHandler.box(level, t.pos(), t.term()),
                block.terminalTint(level, t.pos(), state, t.term()), ConnectingHandler.lineWidth(block, state, t.term(), 1 / 64f));
        }
    }

    /** An end can be where the world isn't loaded. */
    private static boolean there(ClientLevel level, TerminalAim.Target t, BlockState state) {
        return WireSpoolItem.hasTerminal(level, t.pos(), state, t.term());
    }

    private static Component name(ClientLevel level, TerminalAim.Target t) {
        return there(level, t, level.getBlockState(t.pos())) ? ConnectingHandler.name(level, t.pos(), t.term())
            : Component.translatable("voltaic.wire_cutter.hint.far");
    }

    private static int tint(ClientLevel level, TerminalAim.Target t) {
        return there(level, t, level.getBlockState(t.pos())) ? ConnectingHandler.tint(level, t.pos(), t.term()) : LABEL;
    }

    // ---- the light on the wires --------------------------------------------------------

    /** What is lit this frame, to be drawn over the wires. */
    public static List<Strip> strips() {
        float dt = CLOCK.step();
        if (MARKS.isEmpty() && SNIPS.isEmpty()) {
            wires = List.of();
            return List.of();
        }
        cutOnes();
        List<Strip> out = new ArrayList<>();
        for (Iterator<Map.Entry<CableSyncPayload.Entry, Mark>> i = MARKS.entrySet().iterator(); i.hasNext(); ) {
            Map.Entry<CableSyncPayload.Entry, Mark> e = i.next();
            Mark m = e.getValue();
            m.on = Ease.turn(m.on, m.wanted, m.wanted ? COMES : GOES, dt);
            if (m.on == 0) {
                i.remove();
                continue;
            }
            m.spread = Ease.turn(m.spread, true, SPREADS, dt);
            m.band = Ease.turn(m.band, m.jaws, m.jaws ? COMES : GOES, dt);
            m.drawnAt = Mth.lerp(Ease.part(FOLLOW, dt), m.drawnAt, m.at);
            float on = Ease.smooth(m.on), far = settling(m.spread);
            int gauge = e.getKey().gauge();
            out.add(new Strip(m.a, m.b, gauge, (float) (m.began * (1 - far)), (float) Mth.lerp(far, m.began, 1),
                Mth.lerp(on, 1, THICKER), argb(LIT, on * SOLID)));
            if (m.band > 0) {
                float half = (float) (BAND / Math.max(BAND, m.a.distanceTo(m.b)));
                out.add(new Strip(m.a, m.b, gauge, (float) m.drawnAt - half, (float) m.drawnAt + half,
                    Mth.lerp(Ease.smooth(m.band), 1, BAND_THICKER), argb(JAWS, on * Ease.smooth(m.band))));
            }
        }
        for (Iterator<Snip> i = SNIPS.iterator(); i.hasNext(); ) {
            Snip s = i.next();
            s.gone = Ease.turn(s.gone, true, DRAWS_BACK, dt);
            if (s.gone == 1) {
                i.remove();
                continue;
            }
            float back = settling(s.gone);
            int colour = argb(LIT, SOLID * (1 - Ease.smooth(s.gone)));
            out.add(new Strip(s.a, s.b, s.gauge, 0, (float) (s.at * (1 - back)), THICKER, colour));
            out.add(new Strip(s.a, s.b, s.gauge, (float) Mth.lerp(back, s.at, 1), 1, THICKER, colour));
        }
        return out;
    }

    /** Lit wires that are no longer there were cut: their light draws back. */
    private static void cutOnes() {
        List<CableSyncPayload.Entry> now = ClientCables.get();
        if (now == wires) {
            return;
        }
        wires = now;
        Set<CableSyncPayload.Entry> there = new HashSet<>(now);
        for (Iterator<Map.Entry<CableSyncPayload.Entry, Mark>> i = MARKS.entrySet().iterator(); i.hasNext(); ) {
            Map.Entry<CableSyncPayload.Entry, Mark> e = i.next();
            if (!there.contains(e.getKey())) {
                Mark m = e.getValue();
                Snip s = new Snip();
                s.a = m.a;
                s.b = m.b;
                s.gauge = e.getKey().gauge();
                s.at = m.band > 0 ? m.at : m.began;
                SNIPS.add(s);
                i.remove();
            }
        }
    }

    /** Quick at first, then slower and slower. */
    private static float settling(float t) {
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    private static int argb(int rgb, float alpha) {
        return Math.round(alpha * 255) << 24 | rgb;
    }
}
