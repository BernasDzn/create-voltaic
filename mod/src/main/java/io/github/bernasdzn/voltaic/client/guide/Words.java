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
import io.github.bernasdzn.voltaic.client.board.DraftingTableScreen;
import io.github.bernasdzn.voltaic.client.gui.Canvas;
import io.github.bernasdzn.voltaic.guide.GuideBook;
import io.github.bernasdzn.voltaic.guide.GuidePage;
import io.github.bernasdzn.voltaic.guide.Inline;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Turns the pages' marked-up text into Minecraft's, with each link's target kept in its style. */
final class Words {
    private Words() {}

    /** The text of {@code md}; its links are found again with {@link #link}. */
    static MutableComponent of(String md) {
        MutableComponent out = Component.empty();
        for (Inline.Span s : Inline.parse(md)) {
            Style style = Style.EMPTY;
            if (s.bold()) {
                style = style.withBold(true).withColor(Look.BRIGHT & 0xFFFFFF);
            }
            if (s.italic()) {
                style = style.withItalic(true);
            }
            if (s.code()) {
                style = style.withColor(Look.CODE & 0xFFFFFF);
            }
            Component text = Component.literal(s.text());
            if (s.link() != null) {
                style = style.withInsertion(s.link());
                if (s.link().startsWith("term:")) {
                    style = style.withColor(Look.TERM & 0xFFFFFF).withUnderlined(true);
                } else if (s.link().startsWith("key:")) {
                    style = style.withColor(Look.BRASS & 0xFFFFFF);
                    text = Component.literal("[").append(keyName(s.link().substring(4))).append("]");
                } else {
                    style = style.withColor(Look.LINK & 0xFFFFFF);
                    if (s.text().isEmpty()) {
                        text = name(s.link());
                    }
                }
            }
            out.append(Component.empty().append(text).withStyle(style));
        }
        return out;
    }

    private static Component keyName(String mapping) {
        for (KeyMapping k : Minecraft.getInstance().options.keyMappings) {
            if (k.getName().equals(mapping)) {
                return k.getTranslatedKeyMessage();
            }
        }
        return Component.translatable(mapping);
    }

    /** What a link with no text of its own reads: its page's title or its item's name. */
    private static Component name(String link) {
        if (link.startsWith("item:")) {
            return item(link).getHoverName();
        }
        GuidePage p = link.startsWith("guide:") ? page(link) : null;
        return p == null ? Component.literal(link) : title(p);
    }

    static ItemStack item(String link) {
        ResourceLocation id = ResourceLocation.tryParse(link.substring(5));
        return id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(id));
    }

    @Nullable
    private static GuidePage page(String link) {
        return GuideClient.book().page(link.substring(6).split("#", 2)[0]);
    }

    /** What the mod calls a board part. */
    static Component part(BoardDesign.Kind k) {
        return Component.translatable(DraftingTableScreen.labelKeyOf(k));
    }

    /** A page's title: its own, or its item's or part's name. */
    static Component title(GuidePage p) {
        if (!p.title.isEmpty()) {
            return Component.literal(p.title);
        }
        ResourceLocation id = GuideBook.itemOf(p);
        if (p.part != null) {
            return part(p.part);
        }
        return id == null ? Component.literal(p.id) : BuiltInRegistries.ITEM.get(id).getDescription();
    }

    /** The item that stands for a page, or an empty stack. */
    static ItemStack icon(GuidePage p) {
        ResourceLocation id = p.icon.isEmpty() ? GuideBook.itemOf(p) : GuidePage.id(p.icon);
        Item item = id == null ? null : BuiltInRegistries.ITEM.get(id);
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    /** Whether the page is of a challenge that the player has done. */
    static boolean done(GuidePage p) {
        return p.section.equals("challenges") && ClientChallenges.isDone(p.id.substring(p.id.indexOf('/') + 1));
    }

    /** The link in this style, or null. */
    @Nullable
    static String link(@Nullable Style s) {
        return s == null ? null : s.getInsertion();
    }

    /** Shows what a link leads to while the mouse rests on it. */
    static void hover(Canvas c, String link) {
        if (link.startsWith("item:")) {
            c.tip(item(link));
        } else if (link.startsWith("term:")) {
            GuideBook.Term t = GuideClient.book().term(link.substring(5));
            if (t != null) {
                c.tip(tip(Component.literal(t.name()), t.definition()));
            }
        } else if (link.startsWith("guide:")) {
            GuidePage p = page(link);
            if (p != null) {
                c.tip(tip(title(p), p.summary));
            }
        } else if (link.startsWith("https:")) {
            c.tip(Component.literal(link).withStyle(ChatFormatting.GRAY));
        }
    }

    /** A tooltip: a title over text wrapped to a comfortable width. */
    static List<Component> tip(Component title, String md) {
        List<Component> out = new ArrayList<>();
        out.add(title.copy().withStyle(s -> s.withColor(Look.BRASS & 0xFFFFFF)));
        if (!md.isEmpty()) {
            out.addAll(lines(Component.literal(Inline.plain(md)).withStyle(ChatFormatting.GRAY), 210));
        }
        return out;
    }

    /** Wrapped into components of their own, as tooltips want them. */
    static List<Component> lines(Component text, int width) {
        List<Component> out = new ArrayList<>();
        for (FormattedText line : Minecraft.getInstance().font.getSplitter().splitLines(text, width, Style.EMPTY)) {
            MutableComponent m = Component.empty();
            line.visit((style, s) -> {
                m.append(Component.literal(s).withStyle(style));
                return java.util.Optional.empty();
            }, Style.EMPTY);
            out.add(m);
        }
        return out;
    }
}
