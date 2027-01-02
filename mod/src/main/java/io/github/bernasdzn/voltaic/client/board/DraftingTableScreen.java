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
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.client.gui.Figures;
import io.github.bernasdzn.voltaic.client.gui.Front;
import io.github.bernasdzn.voltaic.client.gui.Ink;
import io.github.bernasdzn.voltaic.client.gui.Key;
import io.github.bernasdzn.voltaic.client.gui.PanelScreen;
import io.github.bernasdzn.voltaic.client.gui.Scroll;
import io.github.bernasdzn.voltaic.client.gui.Spot;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.content.board.CustomChipItem;
import io.github.bernasdzn.voltaic.content.board.DraftingTableBlockEntity;
import io.github.bernasdzn.voltaic.content.creative.CreativeParam;
import io.github.bernasdzn.voltaic.network.DraftingTablePayload;
import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.board.ChipDesign;
import io.github.bernasdzn.voltaic.solver.board.Copper;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * The drafting table: the parts in their drawers on the left, the sheet with its tools in the
 * middle, and on the right the copper layers, the pins, what is picked, and what the board takes.
 *
 * <p>Parts go on the edges between grid points (drag from one point to the next), those with more
 * leads on a point (scroll or R to turn them), pins on points. The other mouse button removes. The
 * circuit runs live while it is drawn: nets are tinted by voltage (green above ground, red below)
 * and dots crawl along parts with their current.
 *
 * <p>A second sheet lies under the first, for what is etched on a chip of one's own. A chip that is drawn there is a part
 * for the board: it is among the drawers at once, and as an item once it is made.
 */
public class DraftingTableScreen extends PanelScreen {
    /** The sheet is drawn in pixels of its own, twelve to a square. */
    private static final int CELL = 12;
    private static final int RULE = 9;
    private static final int STRIP = 20;
    /** The drafting machine's hairlines, and the ring round the point they cross at. */
    private static final int HAIR = 0xFF33424E;
    private static final int CHALK = 0xFF9DB6CC;
    /** How far the mouse drags a knob from one end to the other. */
    private static final double KNOB_TRAVEL = 160;

    /** Headings folded away by a click, kept while the game runs. */
    private static final Set<String> FOLDED = new HashSet<>();

    /** A heading in the list of parts. */
    private record Heading(String category, int count) {}

    /** Lang key of a part kind's name: the drafting tool's, else the part's own. */
    public static String labelKeyOf(Kind k) {
        String name = k.name().toLowerCase(Locale.ROOT);
        String tool = "voltaic.drafting.tool." + name;
        return I18n.exists(tool) ? tool : "voltaic.part." + name;
    }

    /** Whether a kind is laid by clicking a point (then turned with scroll or R) rather than dragged. */
    static boolean placedByClick(Kind k) {
        if (k == Kind.POT || k == Kind.JUMPER) {
            return false;
        }
        return k.isTransistor() || k.isCell() || new Part(k, 8, 8, 0, k.defaultValue).terminals().length != 2;
    }

    private final BlockPos pos;
    private final boolean creative;
    private Drawing drawing;
    /** The sheet beneath: the chip's while a board is drawn, the board's while a chip is. */
    private Drawing beneath;
    /** What the table has on top, as it was last sent there. */
    private String savedText;
    /** The player's own chips there are to put down, by their text. */
    private Map<String, Tool> chips = Map.of();
    /** The chip on the sheet as {@link #chipText} has it, for its size and its leads. */
    @Nullable
    private ChipDesign chip;
    private String chipText = "";
    private Tool tool = Tool.WIRE;
    private int rotation;
    /** Show only the active layer's copper, not the others dimmed beneath it. */
    private boolean solo;
    private String search = "";
    private final Scroll drawers = new Scroll();
    private final Scroll pinScroll = new Scroll();

    /** What is picked, to be changed on the right. */
    @Nullable
    private Part selected;
    @Nullable
    private Pin selectedPin;
    /** The pin whose row the mouse is on. */
    @Nullable
    private Pin pointedPin;

    // where the sheet is this frame, and how many menu pixels each of its own takes
    private int bx;
    private int by;
    private double k = 1;
    /** The mouse on the sheet, in the sheet's pixels. */
    private double px;
    private double py;

    /** Where a drag to lay something began, or -1. */
    private int dragX = -1;
    private int dragY = -1;
    /** The part or pin picked up by the Move tool, and the point it was picked up at. */
    @Nullable
    private Part movingPart;
    @Nullable
    private Pin movingPin;
    private int moveFromX = -1;
    private int moveFromY = -1;
    /** The knob in hand, where it stood when taken, and how far the mouse went since. */
    @Nullable
    private Part turning;
    private double turnedFrom;
    private double turnedBy;

    @Nullable
    private Component noteText;
    private boolean noteBad;
    private double noteUntil;

    /** @param otherText the sheet beneath */
    public static void open(BlockPos pos, String designText, String otherText, boolean creative) {
        Minecraft.getInstance().setScreen(new DraftingTableScreen(pos, designText, otherText, creative));
    }

    protected DraftingTableScreen(BlockPos pos, String designText, String otherText, boolean creative) {
        super(Component.translatable(creative ? "block.voltaic.creative_pcb_table" : "block.voltaic.drafting_table"),
            creative ? Front.VIOLET : Front.WOOD);
        this.pos = pos;
        this.creative = creative;
        BoardDesign d = read(designText, null);
        savedText = designText;
        drawing = new Drawing(d, text -> note(text, true));
        beneath = new Drawing(read(otherText, !d.isDie()), text -> note(text, true));
        lookForChips();
    }

    private static BoardDesign read(String text, @Nullable Boolean die) {
        try {
            BoardDesign d = BoardDesign.decode(text);
            if (die == null || d.isDie() == die) {
                return d;
            }
        } catch (IllegalArgumentException e) {
            // an empty sheet, then
        }
        return die != null && die ? BoardDesign.forChip() : new BoardDesign();
    }

    /** Fills the drawer of the player's own chips: the one on the sheet beneath, those in their pockets, and those they saved. */
    private void lookForChips() {
        Map<String, Tool> found = new LinkedHashMap<>();
        java.util.function.Consumer<BoardDesign> add = d -> {
            if (d != null && d.isDie() && !d.parts().isEmpty()) {
                String text = ChipDesign.pack(d);
                ChipDesign c = ChipDesign.of(text);
                if (c != null && c.isSound()) {
                    found.computeIfAbsent(text, t -> new Tool(c, t));
                }
            }
        };
        if (!design().isDie()) {
            add.accept(beneath.design());
        }
        Player player = Minecraft.getInstance().player;
        if (player != null) {
            for (ItemStack stack : player.getInventory().items) {
                String text = CustomChipItem.text(stack);
                if (text != null) {
                    found.computeIfAbsent(text, t -> new Tool(ChipDesign.of(t), t));
                }
            }
        }
        LayoutLibrary.chips().forEach(add);
        chips = found;
    }

    /** Turns to the other sheet: from the board to the chip, or back. */
    private void turnSheet() {
        stopTyping(true);
        String top = design().encode();
        if (!top.equals(savedText)) {
            send(false);
        }
        Drawing on = drawing;
        drawing = beneath;
        beneath = on;
        send(false); // so that the table shows this one from now on
        dragX = dragY = moveFromX = moveFromY = -1;
        movingPart = null;
        movingPin = null;
        turning = null;
        pick(null);
        drawers.top();
        pinScroll.top();
        lookForChips();
    }

    /** Turns to the sheet of chips, or of boards. */
    private void turnTo(boolean die) {
        if (design().isDie() != die) {
            turnSheet();
        }
    }

    /** The chip on the sheet, as far as it is drawn. */
    private ChipDesign chip() {
        String now = design().encode();
        if (chip == null || !now.equals(chipText)) {
            chip = ChipDesign.sheet(design());
            chipText = now;
        }
        return chip;
    }

    /** The sheet's width in pixels of its own. */
    private int wide() {
        return design().size() * CELL;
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
        // the sheet needs its room: a small window gets small letters rather than less of the table
        return Math.max(1, Math.min(w.getWidth() / 630, w.getHeight() / 333));
    }

    private BoardDesign design() {
        return drawing.design();
    }

    private void note(Component text, boolean bad) {
        noteText = text;
        noteBad = bad;
        noteUntil = drawing == null ? 3 : drawing.time() + 3;
    }

    // ---- the table's own business ----------------------------------------------------------

    private void send(boolean print) {
        String text = design().encode();
        PacketDistributor.sendToServer(new DraftingTablePayload(pos, text, print));
        savedText = text;
    }

    @Override
    public void removed() {
        stopTyping(true);
        if (!design().encode().equals(savedText)) {
            send(false);
        }
    }

    @Override
    public void tick() {
        drawing.tick();
        if (dragX < 0 && moveFromX < 0) {
            drawing.remember("search".equals(typingField()) ? null : typingField());
        }
    }

    /** Saves the design to this computer's layout folder, under its name. */
    private void saveLayout() {
        try {
            boolean replaced = LayoutLibrary.save(design());
            String file = LayoutLibrary.fileName(design().name());
            note(Component.translatable(replaced ? "voltaic.drafting.updated" : "voltaic.drafting.saved",
                file.substring(0, file.length() - LayoutLibrary.EXTENSION.length())), false);
            lookForChips();
        } catch (IOException | RuntimeException e) {
            note(Component.translatable("voltaic.drafting.save_failed"), true);
        }
    }

    /** Puts a saved layout on the table, in place of what's drawn (the table keeps it once closed). */
    private void loadLayout(BoardDesign loaded) {
        if (loaded.encode().length() > DraftingTableBlockEntity.MAX_DESIGN_LENGTH) {
            note(Component.translatable("voltaic.drafting.load_too_big"), true);
            return;
        }
        turnTo(loaded.isDie());
        drawing.load(loaded);
        pick(null);
        note(Component.translatable("voltaic.drafting.loaded"), false);
    }

    private void pick(@Nullable Part p) {
        selected = p;
        selectedPin = null;
    }

    private void change(Part from, Part to) {
        if (!to.equals(from)) {
            drawing.replace(from, to);
            selected = to;
        }
    }

    // ---- layout ----------------------------------------------------------------------------

    @Override
    protected void draw() {
        int w = Math.min(wide - 6, 780), h = Math.min(high - 4, 460);
        int x = (wide - w) / 2, y = (high - h) / 2;
        int left = x + RAIL + 6, right = x + w - RAIL - 6, top = y + RAIL + HEAD, bottom = y + h - RAIL - 6;
        front(x, y, w, h, title);

        // the sheet takes as many whole window pixels to each of its own as there is room for
        double most = Math.min((bottom - top - RULE - 5 - STRIP) / (double) wide(), (right - left - 160 - 34 - RULE - 140) / (double) wide());
        k = Math.max(design().isDie() ? 1.0 / scale : 1, Math.floor(most * scale + 0.001) / scale);
        int size = (int) Math.round(wide() * k);
        int spare = right - left - 34 - RULE - size;
        int listWide = Math.min(190, spare * 52 / 100), sideX = left + listWide + 34 + RULE + size;
        bx = left + listWide + 28 + RULE;
        by = top + RULE;
        px = (c.mx - bx) / k;
        py = (c.my - by) / k;
        if (!offered(tool)) {
            tool = Tool.WIRE;
        }

        int hx = bx - RULE;
        Component supply = Component.translatable("voltaic.drafting.supply");
        // the supply stands before the two keys over the side, however small the sheet
        int nameWide = Math.min(150, sideX - 6 - 52 - 15 - c.font.width(supply) - hx);
        field("name", hx, y + RAIL + 3, nameWide, 16, design().name(), Component.translatable("voltaic.drafting.name"), true,
            s -> design().setName(s.length() > 32 ? s.substring(0, 32) : s));
        write(supply, hx + nameWide + 10, y + RAIL + 7);
        int sx = hx + nameWide + 15 + c.font.width(supply);
        double volts = design().supplyVoltage();
        number("supply", sx, y + RAIL + 3, 52, 16, engineering(volts, "V"), false, Ink.VOLTS, true, BoardDesign.formatValue(volts),
            s -> setSupply(typed(s)), n -> setSupply(CreativeParam.ladder(volts, n)));
        tip(sx, y + RAIL + 3, 52, 16, supply, Component.translatable("voltaic.drafting.supply.tip"));

        for (int i = 0; i < 2; i++) {
            boolean die = i == 1;
            String what = die ? "chip" : "board";
            new Key(this, "sheet_" + what, sideX + i * 47, y + RAIL + 2, 46, 17).label(Component.translatable("voltaic.drafting.sheet." + what))
                .on(design().isDie() == die).tip(Component.translatable("voltaic.drafting.sheet." + what),
                    Component.translatable("voltaic.drafting.sheet." + what + ".tip")).press(() -> turnTo(die));
        }
        palette(left, top, listWide, bottom - top);
        tools(left + listWide + 5, top);
        sheet(size);
        status(bx - RULE, by + size + 5, size + RULE, bottom - by - size - 5);
        side(sideX, top, right - sideX, bottom - top);
    }

    private void setSupply(double v) {
        if (v >= 1 && v <= 1000 && v != design().supplyVoltage()) {
            design().setSupplyVoltage(v);
            drawing.rebuild();
        }
    }

    /** What was typed as a number: "4.7k", "4k7" or "4,7k". */
    private static double typed(String s) {
        return BoardDesign.parseValue(s.replace(',', '.'));
    }

    /** "4.7 kΩ", "100 nF". */
    private static String engineering(double v, String unit) {
        String[] s = Figures.split(BoardDesign.formatValue(v));
        return s[0] + " " + s[1].replace('u', 'µ') + unit;
    }

    /** A voltage without the last crumbs of the arithmetic: a net at ground is at 0 V, not at 80 nV. */
    private static double settled(double v) {
        return Math.abs(v) < 1e-6 ? 0 : v;
    }

    // ---- the drawers of parts --------------------------------------------------------------

    /** Whether the table offers a tool for this design: vias need two layers, plane ties a plane. */
    private boolean offered(Tool t) {
        if (t.pin == PinKind.AERIAL || t.pin == PinKind.EARTH) {
            return !design().isDie();
        }
        return (t.kind == null || design().takes(t.kind)) && (t == Tool.VIA ? design().layers() > 1 : t != Tool.TIE || design().planeMask() != 0);
    }

    private List<Object> rows() {
        String q = search.trim().toLowerCase(Locale.ROOT);
        List<Object> rows = new ArrayList<>();
        List<String> order = new ArrayList<>(Tool.CATEGORIES);
        List<Tool> all = new ArrayList<>(Tool.ALL);
        all.addAll(chips.values());
        all.removeIf(t -> !offered(t));
        for (Tool t : all) {
            if (!order.contains(t.category) && !t.category.equals("tools")) {
                order.add(order.size() - 1, t.category);
            }
        }
        for (String cat : order) {
            List<Tool> in = all.stream().filter(t -> t.category.equals(cat) && t.matches(q)).toList();
            if (!in.isEmpty()) {
                rows.add(new Heading(cat, in.size()));
                if (!q.isEmpty() || !FOLDED.contains(cat)) {
                    rows.addAll(in);
                }
            }
        }
        return rows;
    }

    private void palette(int x, int y, int w, int h) {
        field("search", x, y, w, 16, search, Component.translatable("voltaic.drafting.search"), true, s -> {
            search = s;
            drawers.top();
        });
        if (search.isEmpty()) {
            c.icon("search", x + w - 16, y + 2, Ink.FAINT);
        } else {
            new Key(this, "unsearch", x + w - 16, y + 1, 15, 14).icon("close").press(() -> {
                stopTyping(false);
                search = "";
            });
        }
        int ly = y + 19, lh = h - 19;
        well(x, ly, w, lh);
        List<Object> rows = rows();
        int length = 2;
        for (Object row : rows) {
            length += row instanceof Heading ? 14 : 21;
        }
        spot("drawers", x, ly, w, lh).wheel(n -> drawers.by(-n * 42));
        drawers.bar(this, "drawers|", x + w - 8, ly + 2, lh - 4, length, dt);
        int rw = w - 11;
        c.clip(x + 2, ly + 2, w - 4, lh - 4);
        int at = ly + 3 - drawers.at();
        for (Object row : rows) {
            int rh = row instanceof Heading ? 14 : 21;
            if (c.visible(at, rh)) {
                if (row instanceof Heading heading) {
                    heading(heading, x + 2, at, rw);
                } else {
                    drawer((Tool) row, x + 2, at, rw);
                }
            }
            at += rh;
        }
        if (rows.isEmpty()) {
            c.text(Component.translatable("voltaic.drafting.no_match"), x + 7, ly + 8, Ink.DIM);
        }
        c.unclip();
    }

    private void heading(Heading heading, int x, int y, int w) {
        boolean folded = search.isBlank() && FOLDED.contains(heading.category);
        Spot s = spot("fold" + heading.category, x, y, w, 14).wheel(n -> drawers.by(-n * 42)).press(() -> {
            if (!FOLDED.remove(heading.category)) {
                FOLDED.add(heading.category);
            }
        });
        c.fill(x, y, w, 13, s.hot ? 0x30FFE8B0 : 0x18FFE8B0);
        c.icon(folded ? "right" : "down", x + 1, y, Ink.DIM);
        c.text(Tool.categoryName(heading.category), x + 15, y + 3, Ink.VOLTS);
        String n = String.valueOf(heading.count);
        c.text(n, x + w - 4 - c.font.width(n), y + 3, Ink.FAINT);
    }

    private void drawer(Tool t, int x, int y, int w) {
        Spot s = spot("part" + t.key, x, y, w, 21).wheel(n -> drawers.by(-n * 42)).press(() -> tool = t);
        if (t == tool) {
            c.fill(x, y, w, 20, 0x48E7B95B);
            c.fill(x, y, 2, 20, Ink.VOLTS);
        } else if (s.hot) {
            c.fill(x, y, w, 20, 0x20FFE8B0);
        }
        if (t.pin != null) {
            tag(t.pin, "", x + 6, y + 5);
        } else if (t.kind.isCell()) {
            PartSymbols.cellIcon(c.g, t.kind, x + 3, y + 1, 18);
        } else if (!t.icon.isEmpty()) {
            c.item(t.icon, x + 4, y + 2);
        } else {
            c.text("Aa", x + 6, y + 6, Ink.CREAM);
        }
        int colour = t == tool ? 0xFFFFF0C0 : Ink.CREAM;
        boolean chip = t.kind != null && t.kind.isIntegrated();
        c.text(c.fit(Component.literal(t.plainName()), w - 27), x + 25, y + (chip ? 2 : 6), colour);
        if (chip) {
            c.text(t.kind.isCustom() ? Component.translatable("voltaic.drafting.chip_leads", t.kind.leads()).getString() : t.kind.marking(), x + 25, y + 11, Ink.FAINT);
        }
        if (!t.icon.isEmpty()) {
            tip(x, y, w, 21, t.icon);
        }
    }

    /** A pin's tag as it is on the sheet. */
    private void tag(PinKind kind, String number, int x, int y) {
        int bg = padColour(kind);
        String letter = switch (kind) {
            case VCC -> "+";
            case GND -> "G";
            case IN -> "I";
            case OUT -> "O";
            case AERIAL -> "A";
            case EARTH -> "E";
        } + number;
        int w = Math.max(13, c.font.width(letter) + 5);
        c.fill(x, y, w, 11, 0xFF000000);
        c.fill(x + 1, y + 1, w - 2, 9, bg);
        c.fill(x + 1, y + 1, w - 2, 1, Ink.mix(bg, 0xFFFFFFFF, 0.3));
        c.text(letter, x + (w - c.font.width(letter) + 1) / 2, y + 2, 0xFFFFFFFF);
    }

    // ---- the tools ---------------------------------------------------------------------------

    private void tools(int x, int y) {
        int at = y;
        at = toolKey(Tool.INTERACT, "hand", x, at);
        at = toolKey(Tool.MOVE, "move", x, at);
        at = toolKey(Tool.ERASE, "erase", x, at) + 5;
        at = toolKey(Tool.WIRE, "trace", x, at);
        at = toolKey(Tool.JUMPER, "jumper", x, at);
        at = toolKey(Tool.VIA, "via", x, at);
        at = toolKey(Tool.TIE, "tie", x, at) + 5;
        at = act("undo", drawing.canUndo(), x, at, () -> stepped(drawing::undo));
        at = act("redo", drawing.canRedo(), x, at, () -> stepped(drawing::redo));
        at = act("clear", !design().parts().isEmpty() || !design().pins().isEmpty(), x, at, () -> stepped(drawing::clear)) + 5;
        at = act("load", true, x, at, () -> LayoutsScreen.open(this, front, design().isDie(), this::loadLayout));
        act("save", true, x, at, this::saveLayout);
    }

    private void stepped(Runnable act) {
        stopTyping(true);
        act.run();
        pick(null);
    }

    private int toolKey(Tool t, String icon, int x, int y) {
        new Key(this, "tool" + icon, x, y, 20, 19).icon(icon).on(tool == t).works(offered(t))
            .tip(t.name(), Component.translatable("voltaic.drafting.tip." + icon)).press(() -> tool = t);
        return y + 20;
    }

    private int act(String what, boolean works, int x, int y, Runnable act) {
        new Key(this, what, x, y, 20, 19).icon(what).works(works)
            .tip(Component.translatable("voltaic.drafting." + what), Component.translatable("voltaic.drafting.tip." + what)).press(act);
        return y + 20;
    }

    // ---- the sheet ---------------------------------------------------------------------------

    private void sheet(int size) {
        c.sprite("shadow", bx - RULE - 4, by - RULE - 3, size + RULE + 8, size + RULE + 9);
        boolean active = c.over(bx, by, size, size) || held("sheet");
        rulers(size, active);
        spot("sheet", bx, by, size, size).quiet().press(this::press).drag((dx, dy, mx, my) -> dragged(dx, dy))
            .release(this::letGo).second(this::erase).wheel(n -> rotation = rotation + (n > 0 ? 1 : 3) & 3);

        c.clip(bx, by, size, size);
        c.g.pose().pushPose();
        c.g.pose().translate(bx, by, 0);
        c.g.pose().scale((float) k, (float) k, 1);
        BoardDesign d = design();
        BoardPainter painter = painter(d, drawing.nets());
        c.g.drawManaged(() -> {
            painter.paper(0, 0, d.size() - 1, d.size() - 1);
            if (active) {
                int x = at(pointAt(px)), y = at(pointAt(py));
                Nib.line(c.g, 0, y, wide() - 1, y, 1, HAIR);
                Nib.line(c.g, x, 0, x, wide() - 1, 1, HAIR);
            }
            painter.copper(solo, active ? pointedNet() : -1);
            painter.parts();
            painter.pins();
        });
        if (selected != null) {
            brackets(bounds(selected), 0xFFFFD040);
        }
        Pin ringed = pointedPin != null ? pointedPin : selectedPin;
        if (ringed != null) {
            brackets(new int[] {at(ringed.x()) - 5, at(ringed.y()) - 4, at(ringed.x()) + 6, at(ringed.y()) + 5}, 0xFFFFD040);
        }
        if (active) {
            ghost(painter);
        }
        c.g.pose().popPose();
        c.unclip();
        if (d.parts().isEmpty() && d.pins().isEmpty() && !held("sheet")) {
            List<FormattedCharSequence> lines = c.wrap(Component.translatable(d.isDie() ? "voltaic.drafting.hint_chip" : "voltaic.drafting.hint"), size - 50);
            for (int i = 0; i < lines.size(); i++) {
                c.text(lines.get(i), bx + (size - c.font.width(lines.get(i))) / 2, by + size / 2 - lines.size() * 6 + i * 12, CHALK);
            }
        }
        if (c.over(bx, by, size, size) && dragX < 0 && moveFromX < 0 && turning == null) {
            readUnderMouse(size);
        }
        toast(size);
    }

    private void rulers(int size, boolean active) {
        c.sprite("ruler", bx, by - RULE, size, RULE);
        c.sprite("ruler_up", bx - RULE, by, RULE, size);
        c.fill(bx - RULE, by - RULE, RULE, RULE, 0xFFB07F4B);
        c.fill(bx - RULE, by - RULE, RULE, 1, 0xFFF4D078);
        c.sprite("screw_brass_0", bx - RULE + 2, by - RULE + 2, 6, 6);
        for (int i = 0; i < design().size(); i++) {
            int m = (int) Math.round((i + 0.5) * CELL * k), len = i % 4 == 0 ? 5 : 3;
            c.fill(bx + m, by - 1 - len, 1, len, 0xFF5E2C1C);
            c.fill(bx - 1 - len, by + m, len, 1, 0xFF5E2C1C);
        }
        if (active) {
            int half = (int) (CELL * k / 2);
            int mx = Mth.clamp((int) Math.round((pointAt(px) + 0.5) * CELL * k), half, size - half);
            int my = Mth.clamp((int) Math.round((pointAt(py) + 0.5) * CELL * k), half, size - half);
            c.fill(bx + mx - 2, by - RULE + 1, 5, 2, 0xFFB5362D);
            c.fill(bx + mx - 1, by - RULE + 3, 3, 1, 0xFFB5362D);
            c.fill(bx + mx, by - RULE + 4, 1, 1, 0xFFB5362D);
            c.fill(bx - RULE + 1, by + my - 2, 2, 5, 0xFFB5362D);
            c.fill(bx - RULE + 3, by + my - 1, 1, 3, 0xFFB5362D);
            c.fill(bx - RULE + 4, by + my, 1, 1, 0xFFB5362D);
        }
    }

    private BoardPainter painter(BoardDesign d, @Nullable Board nets) {
        return new BoardPainter(c.g, d, nets, 0, 0, CELL, drawing.layer(), drawing.time(), drawing::isHigh);
    }

    /** The middle of a point on the sheet, in its own pixels. */
    private static int at(int i) {
        return CELL / 2 + i * CELL;
    }

    /** The point a place on the sheet belongs to, the nearest on the board. */
    private int pointAt(double p) {
        return Mth.clamp((int) Math.floor(p / CELL), 0, design().size() - 1);
    }

    private void brackets(int[] b, int colour) {
        int x0 = b[0] - 2, y0 = b[1] - 2, x1 = b[2] + 2, y1 = b[3] + 2;
        for (int[] q : new int[][] {{x0, y0, 1, 1}, {x1, y0, -1, 1}, {x0, y1, 1, -1}, {x1, y1, -1, -1}}) {
            c.fill(q[2] > 0 ? q[0] : q[0] - 3, q[1] > y0 ? q[1] - 1 : q[1], 3, 1, colour);
            c.fill(q[2] > 0 ? q[0] : q[0] - 1, q[3] > 0 ? q[1] : q[1] - 3, 1, 3, colour);
        }
    }

    /** The box a part takes on the sheet: x0, y0, x1, y1. */
    private static int[] bounds(Part p) {
        int x0 = at(p.x()), y0 = at(p.y()), x1 = x0, y1 = y0;
        for (int[] t : p.terminals()) {
            x0 = Math.min(x0, at(t[0]));
            y0 = Math.min(y0, at(t[1]));
            x1 = Math.max(x1, at(t[0]));
            y1 = Math.max(y1, at(t[1]));
        }
        return new int[] {x0 - 2, y0 - 2, x1 + 3, y1 + 3};
    }

    /** What the tool would do here: the part it would lay, the trace it would draw, what it is moving. */
    private void ghost(BoardPainter painter) {
        int x = pointAt(px), y = pointAt(py);
        Nib.circle(c.g, at(x), at(y), 4, 2, 0xFFC8D2D8);
        if (moveFromX >= 0) {
            int dx = x - moveFromX, dy = y - moveFromY;
            c.g.pose().pushPose();
            c.g.pose().translate(dx * CELL, dy * CELL, 0);
            if (movingPart != null && shifted(movingPart, dx, dy) != null) {
                painter.part(movingPart, design().parts().indexOf(movingPart));
            } else if (movingPin != null) {
                painter.pin(movingPin);
            }
            c.g.pose().popPose();
            return;
        }
        Part laid = null;
        if (dragX >= 0) {
            int[] to = straight(x, y);
            if (to[0] == dragX && to[1] == dragY) {
                return;
            }
            if (tool == Tool.WIRE) {
                painter.trace(dragX, dragY, to[0], to[1], design().layers() > 1 ? BoardPainter.layerColor(design(), drawing.layer()) : 0xFFFFE9B0);
                return;
            }
            laid = dragged(to[0], to[1]);
        } else if (tool.kind != null && placedByClick(tool.kind) && !tool.kind.isHole()) {
            laid = tool.part(design(), x, y, rotation);
        }
        if (laid != null && design().holds(laid)) {
            c.g.flush();
            c.g.setColor(1, 1, 1, 0.6f);
            new BoardPainter(c.g, design(), null, 0, 0, CELL, 0, drawing.time(), p -> false).part(laid, 0);
            c.g.flush();
            c.g.setColor(1, 1, 1, 1);
        }
    }

    /** The end of a drag to (x, y), kept to the longer of its two legs. */
    private int[] straight(int x, int y) {
        return Math.abs(x - dragX) >= Math.abs(y - dragY) ? new int[] {x, dragY} : new int[] {dragX, y};
    }

    /** The part a drag from where it began to (x, y) would lay. */
    @Nullable
    private Part dragged(int x, int y) {
        int dir = Drawing.dirOf(x - dragX, y - dragY);
        if (dir < 0 || tool.kind == null) {
            return null;
        }
        double value = tool == Tool.JUMPER ? Mth.clamp(Math.abs(x - dragX) + Math.abs(y - dragY), 2, 5) : design().defaultValue(tool.kind);
        return new Part(tool.kind, dragX, dragY, dir, value);
    }

    /** The net under the mouse, which is shown up on the sheet, or -1. */
    private int pointedNet() {
        Board nets = drawing.nets();
        return nets == null || dragX >= 0 || moveFromX >= 0 || turning != null ? -1 : netUnder(nets, pointAt(px), pointAt(py));
    }

    /** The net at a point on the active layer (its plane, if it is one), else as shown. */
    private int netUnder(Board nets, int x, int y) {
        int net = nets.netAt(drawing.layer(), x, y);
        return net >= 0 ? net : BoardPainter.displayNet(design(), nets, drawing.layer(), x, y);
    }

    /** A box by the mouse with what is there: a part and its current, or the voltage of the copper. */
    private void readUnderMouse(int size) {
        int x = pointAt(px), y = pointAt(py);
        List<Component> lines = new ArrayList<>();
        List<Integer> colours = new ArrayList<>();
        Part p = partAt();
        if (p == null || p.kind() == Kind.WIRE) {
            Part owner = leadOwner(x, y);
            p = owner != null ? owner : p;
        }
        Board live = drawing.live();
        int index = p == null ? -1 : design().parts().indexOf(p);
        Pin pin = design().pinAt(x, y);
        if (pin != null) {
            lines.add(Component.translatable("voltaic.drafting.pin_name", pin.label()).append(pin.name().isEmpty() ? "" : "  " + pin.name()));
            colours.add(Ink.CREAM);
        }
        if (p != null && p.kind() != Kind.WIRE) {
            String lead = leadUnder(p, x, y);
            lines.add(Component.literal(PartSymbols.describe(p, index, null, labelKeyOf(p.kind())) + (lead == null ? "" : "  " + lead)));
            colours.add(Ink.CREAM);
            Component relay = aboutRelay(p, lead, live, index);
            if (relay != null) {
                lines.add(relay);
                colours.add(Ink.DIM);
            }
            if (live != null && index >= 0 && p.kind() != Kind.LABEL && (live.partFailed(index) || !p.kind().isCell() && !p.kind().isCustom())) {
                boolean failed = live.partFailed(index);
                lines.add(failed ? Component.translatable("voltaic.drafting.failed")
                    : Component.literal(CreativeParam.si(Math.abs(live.partCurrent(index)), "A")));
                colours.add(failed ? Ink.BAD : Ink.AMPS);
            }
        }
        if (live != null) {
            int net = netUnder(live, x, y);
            if (net >= 0) {
                lines.add(Component.literal(CreativeParam.si(settled(live.netVoltage(net)), "V")));
                colours.add(Ink.VOLTS);
                Copper copper = live.copper();
                if (p != null && p.kind() == Kind.WIRE && copper != null && !Double.isNaN(copper.partCurrent(index))) {
                    // the trace as metal: the current in it and how hot that makes it
                    lines.add(Component.literal(CreativeParam.si(Math.abs(copper.partCurrent(index)), "A")));
                    colours.add(Ink.AMPS);
                    if (copper.partTemperature(index) >= 40) {
                        lines.add(Component.literal(String.format(Locale.ROOT, "%.0f °C", copper.partTemperature(index))));
                        colours.add(Ink.WATTS);
                    }
                }
            }
        }
        if (!lines.isEmpty()) {
            beside(lines, colours, bx, by, size, size);
        }
    }

    /** What a relay's lead is for, or between its leads, how its contacts stand; null for any other part. */
    @Nullable
    private static Component aboutRelay(Part p, @Nullable String lead, @Nullable Board live, int index) {
        if (p.kind() != Kind.RELAY && p.kind() != Kind.RELAY_DPDT) {
            return null;
        }
        if (lead != null) {
            return Component.translatable("voltaic.drafting.relay." + switch (lead) {
                case "COM" -> "com";
                case "NO" -> "no";
                case "NC" -> "nc";
                default -> "coil";
            });
        }
        boolean shown = live != null && index >= 0 && !live.partFailed(index);
        return !shown ? null : Component.translatable(live.lastIndicator(index, 0) > 0.5 ? "voltaic.drafting.relay.pulled" : "voltaic.drafting.relay.rest");
    }

    /** The latest note, along the bottom of the sheet. */
    private void toast(int size) {
        if (noteText == null || drawing.time() >= noteUntil) {
            return;
        }
        List<FormattedCharSequence> lines = c.wrap(noteText, size - 46);
        int h = lines.size() * 10 + 12, y = by + size - h - 5;
        above(() -> {
            c.sprite("note", bx + 5, y, size - 10, h);
            c.icon(noteBad ? "close" : "check", bx + 12, y + h / 2 - 6, noteBad ? Ink.BAD : Ink.GOOD);
            for (int i = 0; i < lines.size(); i++) {
                c.text(lines.get(i), bx + 30, y + 6 + i * 10, Ink.CREAM);
            }
        });
    }

    // ---- how the circuit does ------------------------------------------------------------------

    private void status(int x, int y, int w, int h) {
        int ty = y + (h - 8) / 2;
        Board live = drawing.live(), nets = drawing.nets();
        boolean empty = design().parts().isEmpty() && design().pins().isEmpty();
        Component text;
        String lamp;
        if (drawing.broken()) {
            text = Component.translatable("voltaic.drafting.sim_error");
            lamp = "red";
        } else if (empty) {
            text = Component.translatable("voltaic.drafting.blank");
            lamp = "off";
        } else if (nets != null && !nets.problems().isEmpty()) {
            text = Component.translatable("voltaic.board.problem." + nets.problems().get(0).name().toLowerCase(Locale.ROOT));
            lamp = "red";
        } else if (drawing.melted()) {
            text = Component.translatable("voltaic.drafting.melted_status");
            lamp = "red";
        } else if (live != null && live.chipFailed()) {
            text = Component.translatable("voltaic.drafting.chip_burnt");
            lamp = "red";
        } else {
            boolean slow = drawing.speed() < 0.95;
            text = Component.translatable(slow ? "voltaic.drafting.slow" : "voltaic.drafting.live");
            lamp = slow ? "amber" : "green";
        }
        lamp(x + 2, ty - 1, lamp, !lamp.equals("off"));
        int tx = x + 16;
        if (live == null || empty || drawing.melted()) {
            List<FormattedCharSequence> lines = c.wrap(text, w - 18);
            int ly = lines.size() > 1 ? y + h / 2 - 10 : ty;
            for (int i = 0; i < Math.min(2, lines.size()); i++) {
                write(lines.get(i), tx, ly + i * 10, front.ink);
            }
            return;
        }
        write(text, tx, ty);
        double amps = Math.abs(live.supplyCurrent()) < 1e-8 ? 0 : live.supplyCurrent();
        int ww = 64, at = x + w - 2 * ww - 3, wy = y + (h - 16) / 2;
        reading(at, wy, ww, 16, CreativeParam.si(amps, "A"), false, Ink.AMPS);
        tip(at, wy, ww, 16, Component.translatable("voltaic.drafting.supply_current"), null);
        reading(at + ww + 3, wy, ww, 16, CreativeParam.si(design().isDie() ? live.chipWatts() : amps * design().supplyVoltage(), "W"), false, Ink.WATTS);
        tip(at + ww + 3, wy, ww, 16, Component.translatable("voltaic.drafting.supply_power"), null);
        Copper.Segment hot = live.copper() == null ? null : live.copper().hottest();
        if (hot != null && hot.temperature() >= 40) {
            String t = String.format(Locale.ROOT, "%.0f °C", hot.temperature());
            reading(at - 51, wy, 48, 16, t, false, hot.temperature() >= Copper.SCORCHING ? Ink.BAD : Ink.WARN);
            tip(at - 51, wy, 48, 16, Component.translatable("voltaic.drafting.copper_temp"), null);
        }
    }

    // ---- the right-hand side ---------------------------------------------------------------------

    private void side(int x, int y, int w, int h) {
        int layersHigh = design().layers() > 1 ? 45 : 25;
        if (design().isDie()) {
            metals(x, y, w, layersHigh);
        } else {
            layers(x, y, w, layersHigh);
        }
        int plot = 22, costHigh = 62, pickedHigh = 72;
        pins(x, y + layersHigh + 4, w, h - layersHigh - costHigh - pickedHigh - plot - 16);
        picked(x, y + h - plot - costHigh - pickedHigh - 8, w, pickedHigh);
        if (design().isDie()) {
            leads(x, y + h - plot - costHigh - 4, w, costHigh);
        } else {
            takes(x, y + h - plot - costHigh - 4, w, costHigh);
        }
        plot(x, y + h - plot, w, plot);
    }

    private void layers(int x, int y, int w, int h) {
        group(x, y, w, h);
        Component name = Component.translatable("voltaic.drafting.layers");
        write(name, x + 6, y + 8);
        int at = x + w - 4 - 3 * 21;
        for (int n : new int[] {1, 2, 4}) {
            new Key(this, "stack" + n, at, y + 4, 20, 17).label(String.valueOf(n)).on(design().layers() == n)
                .tip(Component.translatable("voltaic.drafting.stack", n), Component.translatable("voltaic.drafting.stack.tip")).press(() -> {
                    if (drawing.layers(n)) {
                        pick(null);
                    }
                });
            at += 21;
        }
        int count = design().layers();
        if (count == 1) {
            return;
        }
        int ry = y + 24;
        at = x + 4;
        for (int l = 0; l < count; l++) {
            int layer = l;
            Component which = Component.translatable(l == 0 ? "voltaic.drafting.layer.top" : l == count - 1 ? "voltaic.drafting.layer.bottom"
                : "voltaic.drafting.layer.inner", l);
            new Key(this, "layer" + l, at, ry, 19, 17).label(l == 0 ? "T" : l == count - 1 ? "B" : String.valueOf(l))
                .cap(BoardPainter.layerColor(design(), l)).on(l == drawing.layer())
                .tip(which, Component.translatable("voltaic.drafting.layer.tip", l + 1)).press(() -> drawing.layer(layer));
            at += 20;
        }
        new Key(this, "solo", at + 2, ry, 19, 17).icon(solo ? "eye_off" : "eye").on(solo)
            .tip(Component.translatable("voltaic.drafting.solo"), Component.translatable("voltaic.drafting.solo.tip")).press(() -> solo = !solo);
        if (design().canBePlane(drawing.layer())) {
            Component plane = Component.translatable("voltaic.drafting.plane");
            new Key(this, "plane", at + 23, ry, x + w - 4 - at - 23, 17).label(plane).on(design().isPlane(drawing.layer()))
                .tip(plane, Component.translatable("voltaic.drafting.plane.tip")).press(drawing::togglePlane);
        }
    }

    /** A chip's two metals, how much is on it, and how many of it a wafer makes. */
    private void metals(int x, int y, int w, int h) {
        group(x, y, w, h);
        write(Component.translatable("voltaic.drafting.metals"), x + 6, y + 8);
        int at = x + w - 4 - 3 * 21;
        for (int l = 0; l < 2; l++) {
            int layer = l;
            new Key(this, "layer" + l, at, y + 4, 20, 17).label(String.valueOf(l + 1)).cap(BoardPainter.layerColor(design(), l)).on(l == drawing.layer())
                .tip(Component.translatable("voltaic.drafting.metal", l + 1), Component.translatable("voltaic.drafting.metal.tip", l + 1))
                .press(() -> drawing.layer(layer));
            at += 21;
        }
        new Key(this, "solo", at, y + 4, 20, 17).icon(solo ? "eye_off" : "eye").on(solo)
            .tip(Component.translatable("voltaic.drafting.solo"), Component.translatable("voltaic.drafting.solo.tip")).press(() -> solo = !solo);
        ChipDesign chip = chip();
        boolean big = chip.isTooBig();
        Component fets = Component.translatable("voltaic.drafting.transistors", String.format(Locale.ROOT, "%,d", chip.transistors()));
        Component dies = Component.translatable("voltaic.drafting.per_wafer", chip.diesPerWafer());
        c.text(fets, x + 6, y + 24, big ? Ink.BAD : front.faint);
        c.text(dies, x + 6, y + 34, front.faint);
        tip(x + 4, y + 23, w - 8, 20, fets, Component.translatable("voltaic.drafting.transistors.tip",
            String.format(Locale.ROOT, "%,d", ChipDesign.MOST_TRANSISTORS)));
    }

    /** The package the chip goes into, seen from above: which pad is on which lead. */
    private void leads(int x, int y, int w, int h) {
        group(x, y, w, h);
        ChipDesign chip = chip();
        List<Pin> pads = design().pins();
        int[] on = chip.padOfLead();
        String[] names = chip.leadNames();
        int half = on.length / 2, step = Math.min(14, (w - 12) / half), long0 = step * half;
        write(Component.translatable("voltaic.drafting.package", on.length), x + 6, y + 4);
        int left = x + (w - long0) / 2, top = y + 25, deep = 18;
        c.fill(left - 1, top, long0 + 2, deep, 0xFF0C0C10);
        c.fill(left, top + 1, long0, deep - 2, 0xFF26262E);
        c.fill(left, top + 1, long0, 1, 0xFF3A3A44);
        c.fill(left, top + deep / 2 - 2, 2, 4, 0xFF0C0C10); // the notch
        String name = design().name().isBlank() ? "" : design().name();
        FormattedCharSequence printed = c.fit(Component.literal(name), long0 - 8);
        c.text(printed, left + (long0 - c.font.width(printed)) / 2 + 1, top + 5, 0xFFB8B8C0);
        for (int i = 0; i < on.length; i++) {
            boolean low = i < half;
            int lx = left + (low ? i : on.length - 1 - i) * step + step / 2 - 2, ly = low ? top + deep : top - 7;
            Pin pad = on[i] < 0 || on[i] >= pads.size() ? null : pads.get(on[i]);
            boolean lit = pad != null && (pad.equals(selectedPin) || pad.equals(pointedPin));
            c.fill(lx, ly, 5, 7, pad == null ? 0xFF6A6E72 : lit ? 0xFFFFD040 : 0xFFD6DADF);
            if (pad != null) {
                c.fill(lx + 1, ly + (low ? 3 : 1), 3, 3, padColour(pad.kind()));
                Spot s = spot("lead" + i, lx - 2, ly - 1, step, 9).press(() -> {
                    pick(null);
                    selectedPin = pad;
                });
                if (s.hot) {
                    pointedPin = pad;
                }
            }
            tip(lx - 2, ly - 1, step, 9, Component.translatable("voltaic.drafting.lead", i + 1,
                pad == null ? Component.translatable("voltaic.drafting.lead_free") : Component.literal(names[i])), null);
        }
    }

    private static int padColour(PinKind kind) {
        return switch (kind) {
            case VCC -> 0xFFB03020;
            case GND -> 0xFF303030;
            case IN -> 0xFF2060A0;
            case OUT -> 0xFFA07020;
            case AERIAL -> 0xFFA85A2A;
            case EARTH -> 0xFF2F7A3A;
        };
    }

    private void pins(int x, int y, int w, int h) {
        group(x, y, w, h);
        write(Component.translatable(design().isDie() ? "voltaic.drafting.pads" : "voltaic.drafting.pins"), x + 6, y + 4);
        List<Pin> pins = design().pins();
        pointedPin = null;
        if (pins.isEmpty()) {
            c.text(Component.translatable("voltaic.drafting.none"), x + 6, y + 18, front.faint);
            return;
        }
        int ly = y + 14, lh = h - 17, length = pins.size() * 15;
        spot("pins", x + 2, ly, w - 4, lh).wheel(n -> pinScroll.by(-n * 30));
        pinScroll.bar(this, "pins|", x + w - 9, ly, lh, length, dt);
        int rw = w - (length > lh ? 13 : 6);
        Board live = drawing.live();
        c.clip(x + 2, ly, w - 4, lh);
        for (int i = 0; i < pins.size(); i++) {
            Pin pin = pins.get(i);
            int ry = ly + i * 15 - pinScroll.at();
            if (!c.visible(ry, 15)) {
                continue;
            }
            Spot s = spot("pin" + i, x + 3, ry, rw, 14).wheel(n -> pinScroll.by(-n * 30)).press(() -> {
                pick(null);
                selectedPin = pin;
            });
            if (s.hot) {
                pointedPin = pin;
            }
            if (s.hot || pin.equals(selectedPin)) {
                c.fill(x + 3, ry, rw, 14, pin.equals(selectedPin) ? 0x38FFE8B0 : 0x20FFE8B0);
            }
            boolean numbered = pin.index() > 1 || pin.kind() == PinKind.IN || pin.kind() == PinKind.OUT;
            tag(pin.kind(), numbered ? String.valueOf(pin.index()) : "", x + 5, ry + 1);
            int right = x + 3 + rw;
            if (pin.kind() == PinKind.IN) {
                boolean on = drawing.isHigh(pin);
                new Key(this, "high" + i, right - 32, ry, 31, 14).label(Component.translatable(on ? "voltaic.drafting.high" : "voltaic.drafting.low"))
                    .on(on).works(live != null).press(() -> drawing.flip(pin)).wheel(n -> pinScroll.by(-n * 30));
                right -= 35;
            } else if (pin.kind() == PinKind.VCC || live != null && pin.kind() != PinKind.GND) {
                String v = CreativeParam.si(pin.kind() == PinKind.VCC ? design().supplyOf(pin) : settled(live.pinVoltage(i)), "V");
                c.text(v, right - 3 - c.font.width(v), ry + 3, pin.kind() == PinKind.VCC ? Ink.DIM : Ink.VOLTS);
                right -= c.font.width(v) + 6;
            }
            int nx = x + 26;
            c.text(c.fit(Component.literal(pin.name()), right - nx), nx, ry + 3, front == Front.VIOLET ? front.ink : Ink.CREAM);
        }
        c.unclip();
    }

    /** What is picked, and its value to change. */
    private void picked(int x, int y, int w, int h) {
        group(x, y, w, h);
        if (selectedPin != null && design().pinAt(selectedPin.x(), selectedPin.y()) == null) {
            selectedPin = null;
        }
        if (selected != null && !design().parts().contains(selected)) {
            selected = null;
        }
        if (selected != null) {
            pickedPart(selected, x, y, w, h);
        } else if (selectedPin != null) {
            pickedPin(design().pinAt(selectedPin.x(), selectedPin.y()), x, y, w);
        } else {
            List<FormattedCharSequence> lines = c.wrap(Component.translatable("voltaic.drafting.nothing_picked"), w - 14);
            for (int i = 0; i < lines.size(); i++) {
                c.text(lines.get(i), x + 7, y + (h - lines.size() * 10) / 2 + i * 10, front.faint);
            }
        }
    }

    private void pickedPart(Part p, int x, int y, int w, int h) {
        Tool t = Tool.of(p);
        c.sprite("drawer", x + 5, y + 5, 20, 20);
        if (!t.icon.isEmpty()) {
            c.item(t.icon, x + 7, y + 7);
            tip(x + 5, y + 5, 20, 20, t.icon);
        } else if (p.kind().isCell()) {
            PartSymbols.cellIcon(c.g, p.kind(), x + 6, y + 6, 18);
        }
        List<FormattedCharSequence> name = c.wrap(Component.literal(t.plainName()), w - 34);
        for (int i = 0; i < Math.min(2, name.size()); i++) {
            write(name.get(i), x + 30, y + (name.size() > 1 ? 6 : 11) + i * 10, front.ink);
        }
        int ry = y + 30;
        Kind kind = p.kind();
        if (kind == Kind.LED || kind == Kind.SEVEN_SEGMENT) {
            for (int i = 1; i <= 5; i++) {
                int colour = i;
                new Key(this, "colour" + i, x + 5 + (i - 1) * 21, ry, 20, 16).cap(PartSymbols.ledColour(i)).label(Math.round(p.value()) == i ? "●" : "")
                    .on(true).tip(Component.translatable("voltaic.drafting.led_colour." + i), null).press(() -> change(p, p.withValue(colour)));
            }
        } else if (kind == Kind.MICROCONTROLLER) {
            Component label = Component.translatable("voltaic.drafting.program");
            new Key(this, "program", x + 5, ry, w - 10, 17).icon("code").label(label).cream()
                .tip(label, Component.translatable("voltaic.drafting.program.tip")).press(() -> program(p));
        } else if (kind.isCustom()) {
            Component open = Component.translatable("voltaic.drafting.open_chip");
            new Key(this, "openchip", x + 5, ry, w - 32, 17).icon("trace").label(open).cream()
                .tip(open, Component.translatable("voltaic.drafting.open_chip.tip")).press(() -> openChip(p));
            String newer = newer(p);
            new Key(this, "renew", x + w - 24, ry, 20, 17).icon("redo").works(newer != null)
                .tip(Component.translatable("voltaic.drafting.renew_chip"), Component.translatable("voltaic.drafting.renew_chip.tip")).press(() -> {
                    if (!drawing.renew(p.text(), newer)) {
                        note(Component.translatable("voltaic.drafting.renew_no_room"), true);
                    }
                    pick(null);
                });
        } else if (kind.hasText()) {
            field("text", x + 5, ry, w - 10, 16, p.text(), PartSymbols.valueNote(p), true, s -> {
                if (selected != null && selected.kind().hasText()) {
                    change(selected, selected.withText(s.length() > Part.MAX_TEXT ? s.substring(0, Part.MAX_TEXT) : s));
                }
            });
        } else if (kind.hasValue()) {
            number("value", x + 5, ry, w - 10, 16, engineering(p.value(), kind.unit), false, Ink.OTHER, true, BoardDesign.formatValue(p.value()),
                s -> {
                    double v = typed(s);
                    if (selected != null && selected.kind().hasValue() && !Double.isNaN(v)) {
                        change(selected, selected.withValue(design().clampValue(selected.kind(), v)));
                    }
                }, n -> change(p, p.withValue(design().clampValue(kind, CreativeParam.ladder(p.value(), n)))));
            tip(x + 5, ry, w - 10, 16, Component.translatable("voltaic.drafting.value"), Component.translatable("voltaic.drafting.value.tip",
                engineering(design().clampValue(kind, kind.minValue), kind.unit), engineering(design().clampValue(kind, kind.maxValue), kind.unit)));
        } else if (kind.isIntegrated()) {
            c.text(kind.marking(), x + 7, ry + 4, front.faint);
        }
        int ky = y + h - 21;
        Board live = drawing.live();
        int index = design().parts().indexOf(p);
        if (live != null && index >= 0 && kind != Kind.LABEL && !kind.isTrace() && !kind.isHole() && !kind.isCell() && !kind.isCustom()) {
            String amps = CreativeParam.si(Math.abs(live.partCurrent(index)), "A");
            reading(x + 5, ky + 1, w - 52, 16, amps, false, Ink.AMPS);
            tip(x + 5, ky + 1, w - 52, 16, Component.translatable("voltaic.drafting.part_current"), null);
        }
        Part turned = p.turned();
        new Key(this, "turn", x + w - 45, ky, 20, 17).icon("reset").works(design().holds(turned) && !kind.isHole())
            .tip(Component.translatable("voltaic.drafting.turn"), null).press(() -> change(p, turned));
        new Key(this, "remove", x + w - 24, ky, 20, 17).icon("clear").tip(Component.translatable("voltaic.drafting.remove"), null).press(() -> {
            drawing.remove(p);
            pick(null);
        });
    }

    /** Puts the sheet of a chip that is on this one on the table for chips. */
    private void openChip(Part p) {
        ChipDesign chip = ChipDesign.of(p.text());
        if (chip != null) {
            loadLayout(chip.design());
            note(Component.translatable("voltaic.drafting.chip_opened"), false);
        }
    }

    /** The chip that has the name of {@code p} now, if it isn't the same any more: the one on the sheet beneath, or else a saved one. */
    @Nullable
    private String newer(Part p) {
        ChipDesign was = ChipDesign.of(p.text());
        if (was == null || was.name().isBlank()) {
            return null;
        }
        for (Tool t : chips.values()) { // (the sheet beneath is first)
            if (ChipDesign.of(t.text).name().equals(was.name())) {
                return t.text.equals(p.text()) ? null : t.text;
            }
        }
        return null;
    }

    /** Opens the program of a microcontroller on the sheet; it runs on there while one writes. */
    private void program(Part p) {
        int x = p.x(), y = p.y();
        Supplier<Part> now = () -> design().parts().stream().filter(q -> q.kind() == p.kind() && q.x() == x && q.y() == y).findFirst().orElse(null);
        ChipProgramScreen.open(this, pos.asLong() + "/" + x + "/" + y, () -> now.get() == null ? null : now.get().text(), t -> change(now.get(), now.get().withText(t)), () -> {
            Board live = drawing.live();
            return live == null || now.get() == null ? null : live.chipState(design().parts().indexOf(now.get()));
        }, this::tick, design().name());
    }

    private void pickedPin(Pin pin, int x, int y, int w) {
        tag(pin.kind(), pin.index() > 0 ? String.valueOf(pin.index()) : "", x + 6, y + 7);
        write(Component.translatable("voltaic.drafting.tool." + switch (pin.kind()) {
            case VCC -> "vcc";
            case GND -> "gnd";
            case IN -> "input";
            case OUT -> "output";
            case AERIAL -> "aerial";
            case EARTH -> "earth";
        }), x + 30, y + 9);
        field("pin", x + 5, y + 25, w - 10, 16, pin.name(), Component.translatable("voltaic.drafting.pin_name_hint"), true, s -> {
            Pin now = selectedPin == null ? null : design().pinAt(selectedPin.x(), selectedPin.y());
            String name = s.length() > Pin.MAX_NAME ? s.substring(0, Pin.MAX_NAME) : s;
            if (now != null && !now.name().equals(name.strip())) {
                selectedPin = design().renamePin(now, name);
            }
        });
        if (pin.kind() == PinKind.VCC) {
            double v = design().supplyOf(pin);
            number("pinvolts", x + 5, y + 45, w - 32, 16, engineering(v, "V"), false, Ink.VOLTS, true, BoardDesign.formatValue(v),
                s -> setPinVolts(typed(s)), n -> setPinVolts(CreativeParam.ladder(v, n)));
            tip(x + 5, y + 45, w - 32, 16, Component.translatable("voltaic.drafting.pin_supply"), Component.translatable("voltaic.drafting.pin_supply.tip"));
        }
        new Key(this, "remove", x + w - 24, y + 44, 20, 17).icon("clear").tip(Component.translatable("voltaic.drafting.remove"), null).press(() -> {
            drawing.remove(pin);
            pick(null);
        });
    }

    private void setPinVolts(double v) {
        Pin pin = selectedPin == null ? null : design().pinAt(selectedPin.x(), selectedPin.y());
        if (pin != null && pin.kind() == PinKind.VCC && v >= 0.1 && v <= 1000 && v != design().supplyOf(pin)) {
            design().setPinVolts(pin, v);
            selectedPin = design().pinAt(pin.x(), pin.y());
            drawing.rebuild();
        }
    }

    /** The parts the board takes, as they lie in the drawers. */
    private void takes(int x, int y, int w, int h) {
        group(x, y, w, h);
        write(Component.translatable("voltaic.drafting.parts"), x + 6, y + 4);
        BoardDesign d = design();
        int vias = d.partCount(Kind.VIA) + d.partCount(Kind.TIE);
        if (d.layers() > 1) {
            Component holes = Component.translatable("voltaic.drafting.holes", drawing.holeCount());
            int hw = c.font.width(holes);
            c.text(holes, x + w - 6 - hw, y + 4, front.faint);
            tip(x + w - 6 - hw, y + 3, hw, 10, Component.translatable("voltaic.drafting.fab", d.layers(), drawing.holeCount(), vias), null);
        }
        List<CustomChipItem.Need> bom = CustomChipItem.needs(d);
        int across = (w - 8) / 21, room = across * 2;
        for (int i = 0; i < Math.min(bom.size(), room); i++) {
            int ix = x + 4 + i % across * 21, iy = y + 15 + i / across * 22;
            c.sprite("drawer", ix, iy, 20, 20);
            if (i == room - 1 && bom.size() > room) {
                String more = "+" + (bom.size() - room + 1);
                c.text(more, ix + 10 - c.font.width(more) / 2, iy + 6, Ink.CREAM);
                continue;
            }
            ItemStack stack = bom.get(i).stack();
            count(stack, ix + 2, iy + 2, bom.get(i).count());
            tip(ix, iy, 20, 20, stack);
        }
    }

    private void plot(int x, int y, int w, int h) {
        int kx = x;
        if (!creative && minecraft.player != null) {
            // what the plotter wants, in red while the player hasn't got it
            ItemStack film = VoltaicItems.ACETATE_FILM.asStack(), ink = new ItemStack(Items.INK_SAC);
            int films = design().layers();
            boolean free = minecraft.player.isCreative();
            boolean hasFilm = free || minecraft.player.getInventory().countItem(film.getItem()) >= films;
            boolean hasInk = free || minecraft.player.getInventory().countItem(Items.INK_SAC) >= 1;
            c.sprite("drawer", x, y + 1, 20, 20);
            count(film, x + 2, y + 3, films);
            tip(x, y + 1, 20, 20, film.getHoverName(), hasFilm ? null : Component.translatable("voltaic.drafting.lacking"));
            c.sprite("drawer", x + 21, y + 1, 20, 20);
            c.item(ink, x + 23, y + 3);
            tip(x + 21, y + 1, 20, 20, ink.getHoverName(), hasInk ? null : Component.translatable("voltaic.drafting.lacking"));
            if (!hasFilm) {
                c.outline(x, y + 1, 20, 20, 0xFFB5362D);
            }
            if (!hasInk) {
                c.outline(x + 21, y + 1, 20, 20, 0xFFB5362D);
            }
            kx = x + 45;
        }
        Component name = Component.translatable(creative ? design().isDie() ? "voltaic.drafting.print_chip" : "voltaic.drafting.print" : "voltaic.drafting.plot");
        new Key(this, "print", kx, y, x + w - kx, h).icon("print").label(name).cream().works(!design().parts().isEmpty() || !design().pins().isEmpty())
            .tip(name, Component.translatable(creative ? design().isDie() ? "voltaic.drafting.print_chip.tip" : "voltaic.drafting.print.tip" : "voltaic.drafting.plot.tip")).press(() -> {
                stopTyping(true);
                send(true);
            });
    }

    // ---- the mouse on the sheet --------------------------------------------------------------

    /** Takes the mouse to where it was when it did something, which is later than the last frame. */
    private void aim() {
        px = (atX - bx) / k;
        py = (atY - by) / k;
    }

    private void press() {
        aim();
        int x = pointAt(px), y = pointAt(py);
        Part p = partAt();
        Board live = drawing.live();
        if (tool == Tool.ERASE) {
            erase();
        } else if (tool == Tool.INTERACT) {
            if (p != null && p.kind().isContinuousControl() && live != null) {
                pick(p);
                turning = p;
                turnedFrom = live.control(design().parts().indexOf(p));
                turnedBy = 0;
            } else {
                interact(p, x, y);
            }
        } else if (tool == Tool.MOVE) {
            // pick up the part under the mouse (or the pin, where there's no part)
            pick(p);
            movingPart = p;
            movingPin = p == null ? design().pinAt(x, y) : null;
            selectedPin = movingPin;
            moveFromX = x;
            moveFromY = y;
        } else if (tool.pin != null) {
            drawing.pin(tool.pin, x, y);
        } else if (tool.kind.isHole()) {
            drawing.hole(tool.kind, x, y);
        } else if (tool == Tool.WIRE && design().isPlane(drawing.layer())) {
            note(Component.translatable("voltaic.drafting.plane_no_traces"), true);
        } else if (placedByClick(tool.kind)) {
            Part there = bodyAt(x, y);
            if (there != null) {
                Part turned = there.turned();
                if (design().holds(turned)) {
                    change(there, turned);
                }
                return;
            }
            lay(tool.part(design(), x, y, rotation));
        } else {
            dragX = x;
            dragY = y;
        }
    }

    private void lay(@Nullable Part p) {
        if (p != null && design().holds(p)) {
            drawing.add(p);
            pick(p);
        }
    }

    private void dragged(double dx, double dy) {
        aim();
        if (turning != null) {
            Board live = drawing.live();
            int index = design().parts().indexOf(turning);
            turnedBy += dx - dy;
            if (index >= 0 && live != null) {
                live.setControl(index, Math.round(Mth.clamp(turnedFrom + turnedBy / KNOB_TRAVEL, 0, 1) * 1000) / 1000.0);
                note(Component.literal(CircuitBoardBlockEntity.knobText(turning, live.control(index))), false);
            }
        } else if (tool == Tool.ERASE) {
            erase();
        }
    }

    private void letGo() {
        aim();
        turning = null;
        int x = pointAt(px), y = pointAt(py);
        if (moveFromX >= 0) {
            drop(x - moveFromX, y - moveFromY);
            return;
        }
        if (dragX < 0) {
            return;
        }
        int[] to = straight(x, y);
        Part laid = dragged(to[0], to[1]);
        int fromX = dragX, fromY = dragY;
        dragX = dragY = -1;
        if (to[0] == fromX && to[1] == fromY) {
            interact(partAt(), fromX, fromY);
        } else if (tool == Tool.WIRE) {
            drawing.trace(fromX, fromY, to[0], to[1]);
            pick(null);
        } else if (laid != null) {
            int[][] t = laid.terminals();
            boolean step = t.length == 2 && Math.abs(t[1][0] - fromX) + Math.abs(t[1][1] - fromY) == 1;
            if (!step) {
                lay(laid); // a part that spans more than one step (a gauge, a bulb, a fuse holder)
            } else if (design().holds(laid)) {
                drawing.addOnEdge(laid);
                pick(laid);
            }
        }
    }

    /** The part moved by (dx, dy), or null if it would leave the board. */
    @Nullable
    private Part shifted(Part p, int dx, int dy) {
        Part q = new Part(p.kind(), p.x() + dx, p.y() + dy, p.dir(), p.value(), p.layer(), p.text());
        return design().holds(q) ? q : null;
    }

    private void drop(int dx, int dy) {
        Part part = movingPart;
        Pin pin = movingPin;
        movingPart = null;
        movingPin = null;
        moveFromX = moveFromY = -1;
        if (dx == 0 && dy == 0) {
            return;
        }
        if (part != null) {
            Part moved = shifted(part, dx, dy);
            if (moved != null) {
                change(part, moved);
            }
        } else if (pin != null && design().movePin(pin, pin.x() + dx, pin.y() + dy)) {
            selectedPin = design().pinAt(pin.x() + dx, pin.y() + dy);
            drawing.rebuild();
        }
    }

    /**
     * A click that doesn't draw: flips an input pin, works a switch or a button, pokes a part (a
     * redstone relay, a failed part), or else picks what is there to change it.
     */
    private void interact(@Nullable Part p, int x, int y) {
        Pin pin = design().pinAt(x, y);
        boolean live = drawing.live() != null;
        if (pin != null && pin.kind() == PinKind.IN && live) {
            drawing.flip(pin);
            pick(null);
            selectedPin = pin;
            return;
        }
        if (p == null && pin != null) {
            pick(null);
            selectedPin = pin;
            return;
        }
        if (p != null && p.kind().isControl() && live) {
            drawing.work(p);
        } else if (p != null && live && drawing.poke(p)) {
            return;
        }
        pick(p);
    }

    private void erase() {
        aim();
        Part p = partAt();
        Pin pin = design().pinAt(pointAt(px), pointAt(py));
        if (p != null) {
            drawing.remove(p);
        } else if (pin != null) {
            drawing.remove(pin);
        }
    }

    /** The part whose middle (or body, for one with many leads) is nearest the mouse, within half a square. */
    @Nullable
    private Part partAt() {
        Part best = null;
        double least = CELL * 0.6;
        for (Part p : design().parts()) {
            if (p.kind() == Kind.WIRE && p.layer() != drawing.layer()) {
                continue; // traces on other layers are picked from their own layer
            }
            double cx = at(p.x()), cy = at(p.y());
            if (!placedByClick(p.kind())) {
                int[][] t = p.terminals();
                cx = (at(t[0][0]) + at(t[t.length - 1][0])) / 2.0;
                cy = (at(t[0][1]) + at(t[t.length - 1][1])) / 2.0;
            }
            if (p.kind().isCell()) {
                continue; // (by its body, below)
            }
            double d = Math.hypot(px - cx, py - cy);
            if (d < least) {
                least = d;
                best = p;
            }
        }
        // (a chip has all of its body for it, over whatever copper runs below; the eraser gets at that first)
        return best == null || best.kind() == Kind.WIRE && tool != Tool.ERASE ? chipAt(best) : best;
    }

    /** The chip whose body the mouse is on, between its rows of leads, else {@code other}. */
    @Nullable
    private Part chipAt(@Nullable Part other) {
        for (Part p : design().parts()) {
            if (p.kind().leads() >= 6 || p.kind().isCell()) {
                double x0 = Double.MAX_VALUE, y0 = x0, x1 = -x0, y1 = -x0;
                for (int[] t : p.terminals()) {
                    x0 = Math.min(x0, at(t[0]));
                    y0 = Math.min(y0, at(t[1]));
                    x1 = Math.max(x1, at(t[0]));
                    y1 = Math.max(y1, at(t[1]));
                }
                double in = CELL * 0.3; // (past the leads themselves, where traces end)
                if (p.kind().isCell()) {
                    boolean flat = (p.dir() & 1) == 0;
                    if (px >= x0 + (flat ? in : -5) && px <= x1 - (flat ? in : -5) && py >= y0 + (flat ? -5 : in) && py <= y1 - (flat ? -5 : in)) {
                        return p;
                    }
                    continue;
                }
                if ((p.dir() & 1) == 0 ? px >= x0 - in && px <= x1 + in && py >= y0 + in && py <= y1 - in
                    : px >= x0 + in && px <= x1 - in && py >= y0 - in && py <= y1 + in) {
                    return p;
                }
            }
        }
        return other;
    }

    /** The part with many leads whose body is on this point. */
    @Nullable
    private Part bodyAt(int x, int y) {
        for (Part p : design().parts()) {
            if (placedByClick(p.kind()) && !p.kind().isHole() && p.x() == x && p.y() == y) {
                return p;
            }
        }
        return null;
    }

    /** A part with three or more leads that has one at grid point (x, y). */
    @Nullable
    private Part leadOwner(int x, int y) {
        for (Part p : design().parts()) {
            if (leadUnder(p, x, y) != null) {
                return p;
            }
        }
        return null;
    }

    /** The name of the lead of a three-or-more-lead part at grid point (x, y), if there is one. */
    @Nullable
    private static String leadUnder(Part p, int x, int y) {
        if (p.kind().leads() < 3 || p.kind() == Kind.POT) {
            return null;
        }
        String[] names = p.leadNames();
        int[][] t = p.terminals();
        for (int i = 0; i < t.length && i < names.length; i++) {
            if (t[i][0] == x && t[i][1] == y && names[i] != null) {
                return names[i];
            }
        }
        return null;
    }

    // ---- the keyboard --------------------------------------------------------------------------

    @Override
    protected boolean key(int key, int scan) {
        if (hasControlDown()) {
            switch (key) {
                case GLFW.GLFW_KEY_Z -> stepped(hasShiftDown() ? drawing::redo : drawing::undo);
                case GLFW.GLFW_KEY_Y -> stepped(drawing::redo);
                case GLFW.GLFW_KEY_S -> saveLayout();
                case GLFW.GLFW_KEY_F -> type("search", search, true, s -> {
                    search = s;
                    drawers.top();
                });
                default -> {
                    return false;
                }
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_R) {
            rotation = rotation + 1 & 3;
        } else if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_4 && key - GLFW.GLFW_KEY_1 < design().layers()) {
            drawing.layer(key - GLFW.GLFW_KEY_1);
        } else if (key == GLFW.GLFW_KEY_V && design().layers() > 1) {
            if (dragX >= 0 && tool == Tool.WIRE) {
                // lays the trace so far, drops a via where it stops, and carries on from there on the next layer
                int[] to = straight(pointAt(px), pointAt(py));
                if (drawing.traceDown(dragX, dragY, to[0], to[1])) {
                    dragX = to[0];
                    dragY = to[1];
                }
            } else {
                drawing.layer(drawing.nextSignalLayer());
            }
        } else if ((key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_BACKSPACE) && (selected != null || selectedPin != null)) {
            if (selected != null) {
                drawing.remove(selected);
            } else {
                drawing.remove(selectedPin);
            }
            pick(null);
        } else {
            return false;
        }
        return true;
    }
}
