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
package io.github.bernasdzn.voltaic.client.handbook;

import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

/** The inline Markdown the guide uses: **bold**, *italic*, `code` and [links](#anchor). */
final class Inline {
    static final int TEXT = 0xE6DCCB;
    static final int STRONG = 0xF4EBDD;
    static final int CODE = 0xB9D9A6;
    static final int LINK = 0x7FC8E8;

    private Inline() {}

    static MutableComponent parse(String md) {
        return parse(md, Style.EMPTY.withColor(TEXT));
    }

    static MutableComponent parse(String md, Style base) {
        MutableComponent out = Component.empty();
        StringBuilder run = new StringBuilder();
        boolean bold = false;
        boolean italic = false;
        int i = 0;
        while (i < md.length()) {
            char c = md.charAt(i);
            if (c == '\\' && i + 1 < md.length()) {
                run.append(md.charAt(i + 1));
                i += 2;
                continue;
            }
            if (md.startsWith("**", i)) {
                emit(out, run, base, bold, italic);
                bold = !bold;
                i += 2;
                continue;
            }
            if (c == '*' && i + 1 < md.length() && md.charAt(i + 1) != ' ' && (italic || md.indexOf('*', i + 1) > 0)) {
                emit(out, run, base, bold, italic);
                italic = !italic;
                i++;
                continue;
            }
            if (c == '`') {
                int end = md.indexOf('`', i + 1);
                if (end > 0) {
                    emit(out, run, base, bold, italic);
                    out.append(Component.literal(md.substring(i + 1, end))
                        .withStyle(base.withColor(CODE).withBold(bold)));
                    i = end + 1;
                    continue;
                }
            }
            if (c == '[') {
                int close = md.indexOf("](", i);
                int end = close < 0 ? -1 : md.indexOf(')', close);
                if (close > 0 && end > 0) {
                    emit(out, run, base, bold, italic);
                    String label = md.substring(i + 1, close);
                    String target = md.substring(close + 2, end);
                    Style link = base.withColor(TextColor.fromRgb(LINK)).withUnderlined(true).withBold(bold);
                    if (target.startsWith("#")) {
                        link = link.withClickEvent(new ClickEvent(ClickEvent.Action.CHANGE_PAGE, target.substring(1)));
                    }
                    out.append(parse(label, link));
                    i = end + 1;
                    continue;
                }
            }
            run.append(c);
            i++;
        }
        emit(out, run, base, bold, italic);
        return out;
    }

    private static void emit(MutableComponent out, StringBuilder run, Style base, boolean bold, boolean italic) {
        if (run.isEmpty()) {
            return;
        }
        Style s = base.withBold(bold || base.isBold()).withItalic(italic);
        if (bold && base.getColor() != null && base.getColor().getValue() == TEXT) {
            s = s.withColor(STRONG);
        }
        out.append(Component.literal(run.toString()).withStyle(s));
        run.setLength(0);
    }
}
