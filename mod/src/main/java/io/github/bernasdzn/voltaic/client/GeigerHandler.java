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
import io.github.bernasdzn.voltaic.client.gui.Figures;
import io.github.bernasdzn.voltaic.client.gui.Ink;
import io.github.bernasdzn.voltaic.content.nuclear.GeigerCounterItem;
import io.github.bernasdzn.voltaic.content.nuclear.Radiation;
import io.github.bernasdzn.voltaic.network.GeigerPayload;
import java.util.Locale;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import org.jetbrains.annotations.Nullable;

/**
 * The Geiger counter as its holder sees it: a needle over a scale that goes from what the ground gives off to what
 * kills at once, a lamp that blinks with each click, how strong it is here, and how much its holder has had.
 */
public final class GeigerHandler {
    private GeigerHandler() {}

    private static final HeldMeter METER = new HeldMeter(GeigerCounterItem.class);
    /** The scale goes from 0.1 uSv/h up by {@link #DECADES} tens: no range to switch. */
    private static final double LEAST = -7, DECADES = 10;
    private static final int GREEN = 0xFF4F8A55, YELLOW = 0xFFDD9A2E, RED = 0xFFBC3A2E;
    /** How long the lamp stays on after a click, in milliseconds, and how much one shakes the needle. */
    private static final long BLINK = 70;
    private static final double SHAKE = 0.3;

    @Nullable private static GeigerPayload reading;
    private static long clicked;

    static void init() {
        METER.init();
    }

    public static void receive(GeigerPayload payload) {
        reading = payload;
        if (payload.click()) {
            clicked = Util.getMillis();
            METER.speed += SHAKE;
        }
    }

    private static double along(double rate) {
        return (Math.log10(Math.max(rate, 1e-9)) - LEAST) / DECADES;
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        InteractionHand hand = METER.hand(mc.player);
        if (!METER.step(hand)) {
            reading = null;
            return;
        }
        if (mc.options.hideGui || mc.level == null) {
            return;
        }
        GeigerPayload now = reading;
        METER.swing(now == null ? 0 : along(now.rate()));

        int w = HeldMeter.W;
        Canvas c = METER.canvas(g, delta);
        HeldMeter.Place place = METER.open(c, hand, "geiger", 6 + HeldMeter.DIAL + 3 + 19 + 2 + 15 + 7);
        int x = place.x(), y = place.y() + 6;
        dial(c, x + 7, y, w - 14);
        y += HeldMeter.DIAL + 3;
        c.sprite(Util.getMillis() - clicked < BLINK ? "lamp_red" : "lamp_off", x + 9, y + 5, 9, 9);
        c.sprite("window", x + 22, y, w - 29, 19);
        double rate = now == null ? Double.NaN : now.rate(), dose = now == null ? 0 : now.dose();
        int colour = !(rate >= Radiation.NOTICE) ? Ink.GOOD : rate < Radiation.DANGER ? Ink.WARN : Ink.BAD;
        Figures.value(c, x + 22, y, w - 29, 19, now == null ? "----" : Radiation.text(rate), true, colour);
        y += 21;
        c.sprite("trefoil", x + 8, y + 2, 11, 11);
        c.sprite("window", x + 22, y, w - 29, 15);
        c.text(Component.translatable("voltaic.geiger.dose"), x + 26, y + 4, Ink.DIM);
        String had = dose < 1 ? String.format(Locale.ROOT, "%.0f mSv", dose * 1000) : String.format(Locale.ROOT, "%.1f Sv", dose);
        Figures.value(c, x + 22, y, w - 29, 15, had, false, dose < Radiation.SICK ? Ink.OTHER : Ink.BAD);
        METER.close(c);
    }

    private static void dial(Canvas c, int x, int y, int w) {
        c.sprite("paper", x, y, w, HeldMeter.DIAL);
        double notice = along(Radiation.NOTICE), danger = along(Radiation.DANGER);
        HeldMeter.band(c, x, y, w, 0, notice, 3, GREEN);
        HeldMeter.band(c, x, y, w, notice, danger, 3, YELLOW);
        HeldMeter.band(c, x, y, w, danger, 1, 3, RED);
        HeldMeter.arc(c, x, y, w);
        for (int i = 0; i <= DECADES; i++) {
            HeldMeter.tick(c, x, y, w, i / DECADES, i % 3 == 1 ? 7 : 4);
        }
        String[] marks = {"\u00b5", "m", "1", "k"};
        for (int i = 0; i < marks.length; i++) {
            int[] at = HeldMeter.point(x, y, w, (1 + 3 * i) / DECADES, 14);
            c.text(marks[i], at[0] - c.font.width(marks[i]) / 2, at[1] - 3, HeldMeter.PRINT);
        }
        String unit = "Sv/h";
        c.text(unit, x + (w - c.font.width(unit)) / 2, y + 34, 0xFF8A7458);
        METER.needle(c, x, y, w, "geiger_brow");
    }
}
