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

import io.github.bernasdzn.voltaic.client.gui.Canvas;
import io.github.bernasdzn.voltaic.client.guide.GuideClient;
import io.github.bernasdzn.voltaic.content.challenge.Challenge;
import io.github.bernasdzn.voltaic.network.ChallengeAskPayload;
import io.github.bernasdzn.voltaic.network.ChallengeNewsPayload;
import io.github.bernasdzn.voltaic.network.ChallengeStandingPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** What this player has done of the guide's challenges, and the one kept in the corner of the screen. */
public final class ClientChallenges {
    private static final int PANEL = 0xB0101010, BRASS = 0xE7B95B, TEXT = 0xDDDDDD, DIM = 0x9FA9AE, GOOD = 0x60D070;
    /** Width of the panel's text and of what stands behind it, and its lines. */
    private static final int WORDS = 142, READING = 58, LEADING = 10;
    /** Seconds the panel takes to come and go, and how long it stays once its challenge is done. */
    private static final float MOVES = 0.25f, STAYS = 8;

    private static final Set<String> DONE = new HashSet<>();
    private static final Map<String, ChallengeNewsPayload> NEWS = new HashMap<>();
    private static String followed = "";
    /** The one the panel shows, also while it leaves. */
    @Nullable
    private static Challenge panel;
    private static final Ease.Clock CLOCK = new Ease.Clock();
    private static float shown, stays;

    private ClientChallenges() {}

    public static void receive(ChallengeNewsPayload news) {
        NEWS.put(news.id(), news);
    }

    public static void receive(ChallengeStandingPayload standing) {
        boolean finished = !followed.isEmpty() && !DONE.contains(followed) && standing.done().contains(followed);
        DONE.clear();
        DONE.addAll(standing.done());
        followed = standing.followed();
        if (finished) {
            stays = STAYS;
        } else if (!followed.isEmpty()) {
            panel = Challenge.get(followed);
            stays = 0;
        }
    }

    static void clear() {
        DONE.clear();
        NEWS.clear();
        followed = "";
        panel = null;
        shown = stays = 0;
    }

    public static boolean isDone(String id) {
        return DONE.contains(id);
    }

    public static boolean isFollowed(String id) {
        return followed.equals(id);
    }

    /** The first that is still to do on the guide's way through the mod, or null. */
    @Nullable
    public static Challenge next() {
        return GuideClient.book().stages().stream().flatMap(s -> s.challenges().stream()).filter(c -> !isDone(c.id()))
            .findFirst().orElse(null);
    }

    /** What the server last saw of a challenge, or null. */
    @Nullable
    public static ChallengeNewsPayload news(String id) {
        return NEWS.get(id);
    }

    /** Its page is open: has the server look. */
    public static void read(String id) {
        PacketDistributor.sendToServer(new ChallengeAskPayload(id, false));
    }

    /** Keeps one on screen, or none for "". */
    public static void follow(String id) {
        PacketDistributor.sendToServer(new ChallengeAskPayload(id, true));
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        float dt = CLOCK.step();
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.screen != null || mc.getDebugOverlay().showDebugScreen()) {
            return;
        }
        stays = Math.max(0, stays - dt);
        shown = Ease.turn(shown, !followed.isEmpty() || stays > 0, MOVES, dt);
        if (shown == 0 || panel == null) {
            return;
        }
        Canvas c = new Canvas("guide/", g, 1, g.guiWidth(), g.guiHeight(), -1, -1, 0, 0);
        boolean done = isDone(panel.id());
        ChallengeNewsPayload news = NEWS.get(panel.id());
        List<List<FormattedCharSequence>> steps = new ArrayList<>();
        int high = 17;
        for (int i = 0; i < panel.steps().size(); i++) {
            steps.add(c.wrap(Component.translatable(panel.stepKey(i)), WORDS));
            high += steps.get(i).size() * LEADING + 3;
        }
        Challenge after = done ? next() : null;
        high += after == null ? 0 : 13;
        int wide = 18 + WORDS + READING;
        float on = Ease.smooth(shown);
        g.pose().pushPose();
        g.pose().translate((on - 1) * (wide + 8), 0, 0);
        int x = 5, y = 5;
        g.fill(x, y, x + wide, y + high, PANEL);
        g.fill(x + 1, y - 1, x + wide - 1, y, PANEL);
        g.fill(x + 1, y + high, x + wide - 1, y + high + 1, PANEL);
        c.text(c.fit(Component.translatable(panel.key()), wide - 60), x + 5, y + 4, 0xFF000000 | BRASS);
        if (done) {
            Component word = Component.translatable("voltaic.challenge.done");
            c.text(word, x + wide - 5 - c.font.width(word), y + 4, 0xFF000000 | GOOD);
        }
        int at = y + 16;
        for (int i = 0; i < steps.size(); i++) {
            boolean held = done || news != null && (news.held() >> i & 1) != 0;
            c.icon(held ? "check" : "todo", x + 3, at - 2, 0xFF000000 | (held ? GOOD : BRASS));
            for (FormattedCharSequence line : steps.get(i)) {
                c.text(line, x + 18, at, 0xFF000000 | (held ? DIM : TEXT));
                at += LEADING;
            }
            String reading = done || news == null || i >= news.readings().size() ? "" : news.readings().get(i);
            c.text(reading, x + wide - 5 - c.font.width(reading), at - steps.get(i).size() * LEADING, 0xFF000000 | (held ? GOOD : BRASS));
            at += 3;
        }
        if (after != null) {
            c.text(c.fit(Component.translatable("voltaic.challenge.then", Component.translatable(after.key())), wide - 10), x + 5, at + 1,
                0xFF000000 | TEXT);
        }
        g.pose().popPose();
    }
}
