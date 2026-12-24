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

import io.github.bernasdzn.voltaic.guide.GuideBook;
import io.github.bernasdzn.voltaic.guide.GuidePage;
import io.github.bernasdzn.voltaic.guide.Inline;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Finds pages by what is on them, the likeliest first. */
final class Search {
    /** A page found: how well it fits, a line of it around the words, and the heading that line is under. */
    record Hit(GuidePage page, double score, Component line, String anchor) {}

    /** A piece of a page's text and the heading it is under. */
    private record Piece(String text, String lower, String anchor, double weight) {}

    private record Entry(GuidePage page, String title, String names, List<Piece> pieces) {}

    private final List<Entry> entries = new ArrayList<>();

    Search(GuideBook book) {
        for (GuidePage p : book.pages()) {
            List<Piece> pieces = new ArrayList<>();
            add(pieces, p.summary, "", 14);
            for (Map.Entry<String, String> e : p.terminals.entrySet()) {
                add(pieces, e.getKey() + ": " + e.getValue(), "", 4);
            }
            for (Map.Entry<String, String> e : p.leads.entrySet()) {
                add(pieces, e.getKey() + ": " + e.getValue(), "", 4);
            }
            String under = "";
            for (var node : p.body) {
                if (node instanceof io.github.bernasdzn.voltaic.guide.Markdown.Heading h) {
                    under = h.anchor();
                    add(pieces, h.text(), under, 18);
                } else {
                    for (String text : io.github.bernasdzn.voltaic.guide.Markdown.texts(List.of(node))) {
                        add(pieces, text, under, 4);
                    }
                }
            }
            StringBuilder names = new StringBuilder(String.join(" ", p.tags));
            for (ResourceLocation id : p.items) {
                names.append(' ').append(BuiltInRegistries.ITEM.get(id).getDescription().getString());
            }
            entries.add(new Entry(p, lower(Words.title(p).getString()), lower(names.toString()), pieces));
        }
    }

    private static void add(List<Piece> to, String md, String anchor, double weight) {
        String text = Inline.plain(md).replace('\n', ' ');
        if (!text.isBlank()) {
            to.add(new Piece(text, lower(text), anchor, weight));
        }
    }

    private static String lower(String s) {
        return s.toLowerCase(Locale.ROOT);
    }

    /** Whether the last {@link #find} met no page with every word, and gave those with the most of them. */
    boolean partly;

    /** The pages that hold every word of {@code query}, or as many of them as any page does; at most {@code most}. */
    List<Hit> find(String query, int most) {
        String[] words = lower(query).strip().split("\\s+");
        partly = false;
        if (words[0].isEmpty()) {
            return List.of();
        }
        List<Hit> out = matches(words, words.length);
        if (out.isEmpty()) {
            shorten(words);
            for (int need = words.length; need > 0 && out.isEmpty(); need--) {
                out = matches(words, need);
                partly = need < words.length;
            }
        }
        return out.size() > most ? out.subList(0, most) : out;
    }

    private List<Hit> matches(String[] words, int need) {
        List<Hit> out = new ArrayList<>();
        for (Entry e : entries) {
            Hit hit = match(e, words, need);
            if (hit != null) {
                out.add(hit);
            }
        }
        out.sort(Comparator.comparingDouble((Hit h) -> -h.score).thenComparing(h -> h.page.id));
        return out;
    }

    /**
     * Cuts the words nothing in the guide has to the longest beginning that something has, so that
     * "synchronising" finds what says "synchronous".
     */
    private void shorten(String[] words) {
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            while (w.length() > 4 && !known(w)) {
                w = w.substring(0, w.length() - 1);
            }
            words[i] = w;
        }
    }

    private boolean known(String w) {
        return entries.stream().anyMatch(e -> e.title.contains(w) || e.names.contains(w)
            || e.pieces.stream().anyMatch(p -> p.lower.contains(w)));
    }

    private static Hit match(Entry e, String[] words, int need) {
        // the page that is called what was typed comes first, then those that have it in their name
        String query = String.join(" ", words);
        double score = e.title.equals(query) ? 200 : 60 * words.length * at(e.title, query);
        boolean named = true;
        int held = 0;
        Piece best = null;
        double bestFit = 0;
        double[] fits = new double[e.pieces.size()];
        for (String w : words) {
            double word = 0;
            double t = at(e.title, w);
            word += 60 * t + 40 * at(e.names, w);
            named &= t > 0;
            double most = 0;
            for (int i = 0; i < fits.length; i++) {
                double fit = at(e.pieces.get(i).lower, w) * e.pieces.get(i).weight;
                fits[i] += fit;
                most = Math.max(most, fit);
            }
            word += most;
            held += word > 0 ? 1 : 0;
            score += word;
        }
        if (held < need) {
            return null;
        }
        for (int i = 0; i < fits.length; i++) {
            if (fits[i] > bestFit) {
                bestFit = fits[i];
                best = e.pieces.get(i);
            }
        }
        if (e.page.body.isEmpty()) {
            score *= 0.5;
        }
        // a page found by its name opens at its top, one found by what it says opens there
        return new Hit(e.page, score, best == null || named ? around(Inline.plain(e.page.summary), words) : around(best.text, words),
            best == null || named ? "" : best.anchor);
    }

    /** 1 where a word of {@code text} starts with {@code w}, less where it is only inside one, 0 where it isn't. */
    private static double at(String text, String w) {
        double found = 0;
        for (int i = text.indexOf(w); i >= 0; i = text.indexOf(w, i + 1)) {
            if (i == 0 || !Character.isLetterOrDigit(text.charAt(i - 1))) {
                boolean whole = i + w.length() == text.length() || !Character.isLetterOrDigit(text.charAt(i + w.length()));
                return whole ? 1 : 0.8;
            }
            found = 0.35;
        }
        return w.length() < 3 ? 0 : found;
    }

    /** Some of the text around the first word found, the words lit up. */
    private static Component around(String text, String[] words) {
        int first = text.length();
        for (String w : words) {
            int i = lower(text).indexOf(w);
            if (i >= 0) {
                first = Math.min(first, i);
            }
        }
        int from = first < 40 || first == text.length() ? 0 : text.indexOf(' ', first - 30) + 1;
        String cut = text.substring(from, Math.min(text.length(), from + 150));
        String low = lower(cut);
        var out = Component.literal(from > 0 ? "…" : "");
        int done = 0;
        while (done < cut.length()) {
            int next = cut.length();
            int len = 0;
            for (String w : words) {
                int i = low.indexOf(w, done);
                if (i >= 0 && (i < next || i == next && w.length() > len)) {
                    next = i;
                    len = w.length();
                }
            }
            out.append(cut.substring(done, next));
            if (len > 0) {
                out.append(Component.literal(cut.substring(next, next + len))
                    .withStyle(s -> s.withColor(Look.BRASS & 0xFFFFFF)));
            }
            done = next + len;
        }
        return out;
    }
}
