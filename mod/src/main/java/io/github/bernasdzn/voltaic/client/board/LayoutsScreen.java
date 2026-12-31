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
package io.github.bernasdzn.voltaic.client.board;

import com.mojang.blaze3d.platform.Window;
import io.github.bernasdzn.voltaic.client.gui.Front;
import io.github.bernasdzn.voltaic.client.gui.Ink;
import io.github.bernasdzn.voltaic.client.gui.Key;
import io.github.bernasdzn.voltaic.client.gui.PanelScreen;
import io.github.bernasdzn.voltaic.client.gui.Scroll;
import io.github.bernasdzn.voltaic.client.gui.Spot;
import io.github.bernasdzn.voltaic.client.guide.GuideClient;
import io.github.bernasdzn.voltaic.content.board.CustomChipItem;
import io.github.bernasdzn.voltaic.guide.GuidePage;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.ChipDesign;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The drawer of saved layouts, the player's own and the ready-made ones: a small drawing of each,
 * and a large one of the one under the mouse. A click puts it on the table it was opened from.
 */
public class LayoutsScreen extends PanelScreen {
    private static final int SHEET = BoardDesign.WIDTH * 12;
    private static final String OWN = "own";
    /** The group last looked at, kept while the game runs. */
    private static String group = OWN;

    /** One line of the drawer: a heading, or a row of layouts. */
    private record Row(@Nullable Component heading, List<LayoutLibrary.Entry> entries) {}

    private final Screen parent;
    private final Consumer<BoardDesign> onPick;
    private final List<LayoutLibrary.Entry> readyMade = LayoutLibrary.readyMade();
    private List<LayoutLibrary.Entry> own = List.of();
    private long ownRead;
    private int ticks;
    private String search = "";
    private final Scroll scroll = new Scroll();
    /** The one shown large. */
    @Nullable
    private LayoutLibrary.Entry shown;

    /** {@code chip}: whether it is a chip's sheet that is being drawn, and chips that are looked for. */
    static void open(PanelScreen parent, Front front, boolean chip, Consumer<BoardDesign> onPick) {
        Minecraft.getInstance().setScreen(new LayoutsScreen(parent, front, chip, onPick));
    }

    private LayoutsScreen(Screen parent, Front front, boolean chip, Consumer<BoardDesign> onPick) {
        super(Component.translatable("voltaic.layouts.title"), front);
        this.parent = parent;
        this.onPick = onPick;
        readOwn();
        if (!group.equals(OWN) && chip != group.equals(LayoutLibrary.CHIPS)) {
            group = chip ? LayoutLibrary.CHIPS : OWN; // the player's own are of both sorts
        }
        if (own.isEmpty() && group.equals(OWN) && !readyMade.isEmpty()) {
            group = chip ? LayoutLibrary.CHIPS : readyMade.get(0).group();
        }
    }

    @Override
    public String guidePage() {
        return "boards/drafting_table";
    }

    @Override
    protected boolean lowScrews() {
        return false;
    }

    @Override
    protected int scaleFor(Window w) {
        return Math.max(1, Math.min(w.getWidth() / 630, w.getHeight() / 333));
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    /** Looks at the folder again if something was put in it or taken out. */
    private void readOwn() {
        long changed = 0;
        try {
            changed = Files.getLastModifiedTime(LayoutLibrary.folder()).toMillis();
        } catch (IOException e) {
            // no folder yet: nothing was ever saved
        }
        if (changed != ownRead) {
            ownRead = changed;
            own = LayoutLibrary.list();
        }
    }

    @Override
    public void tick() {
        if (++ticks % 20 == 0) {
            readOwn();
        }
    }

    private void openFolder() {
        try {
            Files.createDirectories(LayoutLibrary.folder());
        } catch (IOException ignored) {
            // the platform's file browser says so if it isn't there
        }
        Util.getPlatform().openFile(LayoutLibrary.folder().toFile());
    }

    private void pick(LayoutLibrary.Entry e) {
        if (e.design() != null) {
            minecraft.setScreen(parent);
            onPick.accept(e.design().copy());
        }
    }

    // ---- what there is -------------------------------------------------------------------------

    private static String groupOf(LayoutLibrary.Entry e) {
        return e.group() == null ? OWN : e.group();
    }

    private Set<String> groups() {
        Set<String> out = new LinkedHashSet<>(List.of(OWN));
        readyMade.forEach(e -> out.add(e.group()));
        return out;
    }

    private List<LayoutLibrary.Entry> in(String of) {
        return of.equals(OWN) ? own : readyMade.stream().filter(e -> of.equals(e.group())).toList();
    }

    private static Component groupName(String of) {
        String plain = of.substring(0, 1).toUpperCase(Locale.ROOT) + of.substring(1);
        return Component.translatableWithFallback("voltaic.layouts.group." + of, plain);
    }

    /** A machine by the title of its page in the guide. */
    private static Component machineName(String machine) {
        GuidePage page = GuideClient.book().page("ready/" + machine);
        return Component.literal(page == null ? machine : page.title);
    }

    private static String nameOf(LayoutLibrary.Entry e) {
        return e.design() == null || e.design().name().isEmpty() ? e.name() : e.design().name();
    }

    /** The group picked, or what the search finds in all of them. */
    private List<Row> rows(int across) {
        List<Row> rows = new ArrayList<>();
        String q = search.trim().toLowerCase(Locale.ROOT);
        for (String of : q.isEmpty() ? Set.of(group) : groups()) {
            List<LayoutLibrary.Entry> found = in(of).stream()
                .filter(e -> nameOf(e).toLowerCase(Locale.ROOT).contains(q) || e.name().toLowerCase(Locale.ROOT).contains(q)
                    || e.machine() != null && machineName(e.machine()).getString().toLowerCase(Locale.ROOT).contains(q)).toList();
            if (!q.isEmpty() && !found.isEmpty() && !of.equals(LayoutLibrary.MACHINES)) {
                rows.add(new Row(groupName(of), List.of()));
            }
            Map<String, List<LayoutLibrary.Entry>> parts = new LinkedHashMap<>();
            found.forEach(e -> parts.computeIfAbsent(e.machine() == null ? "" : e.machine(), m -> new ArrayList<>()).add(e));
            parts.forEach((machine, boards) -> {
                if (!machine.isEmpty()) {
                    rows.add(new Row(machineName(machine), List.of()));
                }
                for (int i = 0; i < boards.size(); i += across) {
                    rows.add(new Row(null, boards.subList(i, Math.min(boards.size(), i + across))));
                }
            });
        }
        return rows;
    }

    // ---- drawing -----------------------------------------------------------------------------

    @Override
    protected void draw() {
        int w = Math.min(wide - 6, 780), h = Math.min(high - 4, 460);
        int x = (wide - w) / 2, y = (high - h) / 2;
        int left = x + RAIL + 6, right = x + w - RAIL - 6, top = y + RAIL + HEAD, bottom = y + h - RAIL - 6;
        front(x, y, w, h, title);
        int listWide = 122, paper = SHEET + 2;
        groups(left, top, listWide, bottom - top);
        drawer(left + listWide + 6, top, right - left - listWide - paper - 14, bottom - top);
        large(right - paper, top, paper, bottom - top);
    }

    private void groups(int x, int y, int w, int h) {
        field("search", x, y, w, 16, search, Component.translatable("voltaic.layouts.search"), true, s -> {
            search = s;
            shown = null;
            scroll.top();
        });
        if (search.isEmpty()) {
            c.icon("search", x + w - 16, y + 2, Ink.FAINT);
        } else {
            new Key(this, "unsearch", x + w - 16, y + 1, 15, 14).icon("close").press(() -> {
                stopTyping(false);
                search = "";
                shown = null;
            });
        }
        int at = y + 22;
        for (String of : groups()) {
            int count = in(of).size();
            boolean on = search.isBlank() && of.equals(group);
            new Key(this, "group" + of, x, at, w, 19).label("").on(on).press(() -> {
                group = of;
                shown = null;
                stopTyping(false);
                search = "";
                scroll.top();
            });
            int down = on ? 1 : 0;
            c.icon(of.equals(OWN) ? "save" : "folder", x + 6, at + 3 + down, on ? Ink.LIT : Ink.DIM);
            c.text(c.fit(groupName(of), w - 48), x + 23, at + 5 + down, on ? Ink.LIT : Ink.CREAM);
            String n = String.valueOf(count);
            c.text(n, x + w - 7 - c.font.width(n), at + 5 + down, on ? Ink.LIT : Ink.FAINT);
            at += of.equals(OWN) ? 26 : 20;
        }
        new Key(this, "folder", x, y + h - 20, w, 20).icon("load").label(Component.translatable("voltaic.layouts.open_folder"))
            .tip(Component.translatable("voltaic.layouts.open_folder"), Component.translatable("voltaic.layouts.open_folder.tip"))
            .press(this::openFolder);
    }

    private void drawer(int x, int y, int w, int h) {
        well(x, y, w, h);
        // each small drawing has a whole number of window pixels to each of its own, or one to two
        int size = Math.max(1, Math.round(64f * scale / SHEET)) * SHEET / scale;
        if (size > 100) {
            size /= 2;
        }
        int room = w - 13, across = Math.max(1, room / (size + 8)), cw = room / across, ch = size + 29;
        List<Row> rows = rows(across);
        int length = 4;
        for (Row row : rows) {
            length += row.heading != null ? 16 : ch + 3;
        }
        spot("drawer", x, y, w, h).wheel(n -> scroll.by(-n * 60));
        scroll.bar(this, "drawer|", x + w - 8, y + 2, h - 4, length, dt);
        c.clip(x + 2, y + 2, w - 4, h - 4);
        int at = y + 4 - scroll.at();
        for (Row row : rows) {
            int rh = row.heading != null ? 16 : ch + 3;
            if (c.visible(at, rh)) {
                if (row.heading != null) {
                    c.fill(x + 3, at, room, 13, 0x18FFE8B0);
                    c.text(row.heading, x + 9, at + 3, Ink.VOLTS);
                }
                for (int i = 0; i < row.entries.size(); i++) {
                    card(row.entries.get(i), x + 4 + i * cw, at, cw - 3, ch, size);
                }
            }
            at += rh;
        }
        if (rows.isEmpty()) {
            Component none = Component.translatable(search.isBlank() ? "voltaic.layouts.empty" : "voltaic.layouts.no_match");
            List<FormattedCharSequence> lines = c.wrap(none, w - 40);
            for (int i = 0; i < lines.size(); i++) {
                c.text(lines.get(i), x + 20, y + 20 + i * 11, Ink.DIM);
            }
        }
        c.unclip();
        if (shown == null && !rows.isEmpty()) {
            shown = rows.get(rows.get(0).heading == null ? 0 : 1).entries.get(0);
        }
    }

    private void card(LayoutLibrary.Entry e, int x, int y, int w, int h, int size) {
        Spot s = spot("card" + groupOf(e) + "/" + e.name(), x, y, w, h).wheel(n -> scroll.by(-n * 60)).press(() -> pick(e));
        if (s.hot) {
            shown = e;
        }
        c.sprite(s.hot ? "drawer_hot" : "drawer", x, y, w, h);
        int sx = x + (w - size) / 2, sy = y + 4;
        c.fill(sx - 1, sy - 1, size + 2, size + 2, s.hot ? 0xFFF4D078 : 0xFF0C0806);
        sheet(e, sx, sy, size);
        List<FormattedCharSequence> name = c.wrap(Component.literal(nameOf(e)), w - 6);
        int lines = Math.min(2, name.size());
        for (int i = 0; i < lines; i++) {
            c.text(name.get(i), x + (w - c.font.width(name.get(i)) + 1) / 2, sy + size + (lines == 1 ? 8 : 4) + i * 9,
                e.design() == null ? Ink.BAD : s.hot ? 0xFFFFF0C0 : Ink.CREAM);
        }
    }

    /** The drawing itself, {@code size} pixels across. */
    private void sheet(LayoutLibrary.Entry e, int x, int y, int size) {
        BoardDesign d = e.design();
        c.fill(x, y, size, size, BoardPainter.paper(d));
        if (d == null) {
            c.icon("close", x + size / 2 - 6, y + size / 2 - 6, Ink.BAD);
            return;
        }
        c.clip(x, y, size, size);
        c.g.pose().pushPose();
        c.g.pose().translate(x, y, 0);
        float each = size / (float) (d.size() * 12);
        c.g.pose().scale(each, each, 1);
        BoardPainter painter = new BoardPainter(c.g, d, null, 0, 0, 12, 0, c.time, p -> false);
        if (each < (d.isDie() ? 0.5f : 1)) {
            painter.plain();
        }
        c.g.drawManaged(() -> {
            painter.copper(false, -1);
            painter.parts();
            painter.pins();
        });
        c.g.pose().popPose();
        c.unclip();
    }

    private void large(int x, int y, int w, int h) {
        LayoutLibrary.Entry e = shown;
        c.sprite("shadow", x - 4, y - 3, w + 8, w + 9);
        c.fill(x, y, w, w, 0xFF0C0806);
        if (e == null) {
            c.fill(x + 1, y + 1, SHEET, SHEET, BoardPainter.PAPER);
            return;
        }
        sheet(e, x + 1, y + 1, SHEET);
        int ty = y + w + 7;
        for (FormattedCharSequence line : c.wrap(Component.literal(nameOf(e)), w - 4)) {
            write(line, x + 2, ty, front.ink);
            ty += 10;
        }
        BoardDesign d = e.design();
        if (d == null) {
            write(Component.translatable("voltaic.layouts.unreadable").getVisualOrderText(), x + 2, ty + 2, front.faint);
            return;
        }
        int count = 0;
        List<CustomChipItem.Need> bom = CustomChipItem.needs(d);
        for (CustomChipItem.Need part : bom) {
            count += part.count();
        }
        Component info = d.isDie() ? Component.translatable("voltaic.layouts.info_chip", ChipDesign.sheet(d).transistors(), d.pins().size(),
            BoardDesign.formatValue(d.supplyVoltage())) : Component.translatable(d.layers() > 1 ? "voltaic.layouts.info_layers" : "voltaic.layouts.info", count, d.pins().size(),
            BoardDesign.formatValue(d.supplyVoltage()), d.layers());
        c.text(info, x + 2, ty + 2, front.faint);
        ty += 12;
        if (e.group() == null && e.modified() > 0) {
            c.text(Component.translatable("voltaic.layouts.saved", DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                .format(Instant.ofEpochMilli(e.modified()).atZone(ZoneId.systemDefault()))), x + 2, ty + 2, front.faint);
            ty += 12;
        }
        ty += 4;
        int across = w / 21, rows = Math.max(0, (y + h - 14 - ty) / 21), room = across * rows;
        for (int i = 0; i < Math.min(bom.size(), room); i++) {
            int ix = x + i % across * 21, iy = ty + i / across * 21;
            c.sprite("drawer", ix, iy, 20, 20);
            if (i == room - 1 && bom.size() > room) {
                String more = "+" + (bom.size() - room + 1);
                c.text(more, ix + 10 - c.font.width(more) / 2, iy + 6, Ink.CREAM);
                continue;
            }
            ItemStack icon = bom.get(i).stack();
            count(icon, ix + 2, iy + 2, bom.get(i).count());
            tip(ix, iy, 20, 20, icon);
        }
        c.text(Component.translatable("voltaic.layouts.hint"), x + 2, y + h - 9, front.faint);
    }

}
