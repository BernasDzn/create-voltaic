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

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.client.gui.Canvas;
import io.github.bernasdzn.voltaic.guide.Curve;
import io.github.bernasdzn.voltaic.guide.Markdown;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.network.chat.Component;

/** A curve measured on the mod's own simulator as the page opens. */
final class CurvePlot extends Prose.Linked {
    private static final int PLOT = 168;
    private final Curve curve;
    private final CompletableFuture<List<Curve.Line>> lines;
    private Flow caption;

    CurvePlot(PageMaker maker, String key, Markdown.Widget w) {
        super(maker::follow);
        curve = new Curve(w, GuideClient.book().layouts());
        lines = GuideClient.measured(key, curve);
        above = 9;
    }

    @Override
    protected int layout(int width) {
        caption = curve.caption.isEmpty() ? null : new Flow(Words.of(curve.caption), width - 12);
        return PLOT + (caption == null ? 0 : caption.height() + 4);
    }

    @Override
    void draw(Canvas c) {
        c.sprite("well", x, y, w, PLOT);
        if (caption != null) {
            caption.draw(c, x + 6, y + PLOT + 4, Look.DIM);
        }
        if (!lines.isDone()) {
            c.centred(Component.translatable("voltaic.guide.measuring"), x + w / 2, y + PLOT / 2 - 4, Look.DIM);
            return;
        }
        List<Curve.Line> got;
        try {
            got = lines.join();
        } catch (RuntimeException e) {
            c.g.drawWordWrap(c.font, Component.literal(String.valueOf(e.getMessage())), x + 8, y + 8, w - 16, Look.BAD);
            return;
        }
        Chart chart = new Chart();
        chart.xLabel = curve.xLabel;
        chart.xUnit = curve.xUnit;
        chart.yLabel = curve.yLabel;
        chart.yUnit = curve.yUnit;
        chart.xLog = curve.xLog;
        chart.yLog = curve.yLog;
        chart.xFrom = curve.from;
        chart.xTo = curve.to;
        chart.low = curve.low;
        chart.high = curve.high;
        chart.draw(c, x + 2, y + 3, w - 6, PLOT - 5,
            got.stream().map(l -> new Chart.Series(l.label(), l.x(), l.y())).toList());
    }

    @Override
    String linkAt(double mx, double my) {
        return caption == null ? null : caption.linkAt(mx, my);
    }

    static void failed(String key, Throwable e) {
        Voltaic.LOGGER.error("guide {}", key, e);
    }
}
