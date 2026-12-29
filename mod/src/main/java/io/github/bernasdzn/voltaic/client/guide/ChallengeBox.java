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
package io.github.bernasdzn.voltaic.client.guide;

import io.github.bernasdzn.voltaic.client.ClientChallenges;
import io.github.bernasdzn.voltaic.client.gui.Canvas;
import io.github.bernasdzn.voltaic.content.challenge.Challenge;
import io.github.bernasdzn.voltaic.content.challenge.Site;
import io.github.bernasdzn.voltaic.network.ChallengeNewsPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

/** A challenge's steps, ticked as the player's own circuits outside meet them. */
final class ChallengeBox extends Element {
    private static final int READING = 74, FOOT = 24, BELOW = 6;
    /** Ticks between two times that the server is asked to go on looking. */
    private static final int ASK = 30;

    private final PageMaker maker;
    private final Challenge challenge;
    private final List<List<FormattedCharSequence>> steps = new ArrayList<>();
    private int asked;

    ChallengeBox(PageMaker maker, Challenge challenge) {
        this.maker = maker;
        this.challenge = challenge;
        above = 10;
    }

    @Override
    protected int layout(int width) {
        steps.clear();
        int high = 22;
        for (int i = 0; i < challenge.steps().size(); i++) {
            steps.add(net.minecraft.client.Minecraft.getInstance().font.split(Component.translatable(challenge.stepKey(i)), width - 32 - READING));
            high += steps.get(i).size() * 10 + 5;
        }
        return high + FOOT + BELOW;
    }

    @Override
    void tick() {
        if (asked-- <= 0 && !ClientChallenges.isDone(challenge.id())) {
            asked = ASK;
            ClientChallenges.read(challenge.id());
        }
    }

    @Override
    void draw(Canvas c) {
        boolean done = ClientChallenges.isDone(challenge.id());
        ChallengeNewsPayload news = ClientChallenges.news(challenge.id());
        c.sprite("card", x, y, w, h - BELOW);
        c.text(Component.translatable(challenge.key() + ".goal"), x + 8, y + 7, Look.BRASS);
        int at = y + 22;
        for (int i = 0; i < steps.size(); i++) {
            boolean held = done || news != null && (news.held() >> i & 1) != 0;
            c.icon(held ? "check" : "todo", x + 7, at - 2, held ? Look.GOOD : Look.BRASS);
            String reading = done || news == null || i >= news.readings().size() ? "" : news.readings().get(i);
            c.text(reading, x + w - 9 - c.font.width(reading), at, held ? Look.GOOD : Look.INLINE);
            for (FormattedCharSequence line : steps.get(i)) {
                c.text(line, x + 24, at, held ? Look.DIM : Look.BRIGHT);
                at += 10;
            }
            at += 5;
        }
        Component act = act();
        if (act != null) {
            int wide = c.font.width(act) + 14;
            boolean over = c.over(x + w - wide - 6, at, wide, 16);
            c.sprite(over ? "button_hot" : "button", x + w - wide - 6, at, wide, 16);
            c.text(act, x + w - wide + 1, at + 4, over ? Look.BRIGHT : Look.TEXT);
        }
        int left = w - 24 - (act == null ? 0 : c.font.width(act) + 14);
        c.text(c.fit(done ? Component.translatable("voltaic.challenge.is_done")
            : Component.translatable("voltaic.challenge.where", Site.REACH), left), x + 8, at + 4, done ? Look.GOOD : Look.FAINT);
    }

    /** What the key at its foot says. */
    @Nullable
    private Component act() {
        if (ClientChallenges.isDone(challenge.id())) {
            Challenge next = ClientChallenges.next();
            return next == null ? null : Component.translatable("voltaic.challenge.next", Component.translatable(next.key()));
        }
        return Component.translatable(ClientChallenges.isFollowed(challenge.id()) ? "voltaic.challenge.drop" : "voltaic.challenge.keep");
    }

    @Override
    boolean click(double mx, double my, int button) {
        Component act = act();
        int wide = act == null ? 0 : net.minecraft.client.Minecraft.getInstance().font.width(act) + 14;
        if (act == null || mx < x + w - wide - 6 || mx >= x + w - 6 || my < y + h - BELOW - FOOT || my >= y + h - BELOW - FOOT + 16) {
            return false;
        }
        Live.press();
        if (!ClientChallenges.isDone(challenge.id())) {
            ClientChallenges.follow(ClientChallenges.isFollowed(challenge.id()) ? "" : challenge.id());
        } else {
            maker.follow("guide:challenges/" + ClientChallenges.next().id());
        }
        return true;
    }
}
