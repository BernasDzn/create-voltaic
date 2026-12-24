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

import io.github.bernasdzn.voltaic.content.board.CircuitCardItem;
import io.github.bernasdzn.voltaic.network.DraftingTablePayload;
import io.github.bernasdzn.voltaic.solver.AdvanceResult;
import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.Copper;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import org.jetbrains.annotations.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The drafting table's drawing board. Parts go on the edges between grid points
 * (drag from one point to the next), transistors on a point with their three leads
 * on its neighbours (scroll or R to turn them), pins on points. Right-click removes.
 *
 * <p>The circuit runs live while you draw, on the same solver the card frame uses:
 * nets are tinted by voltage (green above ground, red below) and dots crawl along
 * parts in the direction and roughly the size of their current. The input pins can
 * be flipped between 0 V and the supply to try the circuit out.
 */
public class DraftingTableScreen extends Screen {
    private static final int W = 408;
    private static final int H = 238;
    private static final int CELL = 12;
    private static final int GRID_X = 96;
    private static final int GRID_Y = 20;
    private static final int GW = BoardDesign.WIDTH * CELL;
    private static final int GH = BoardDesign.HEIGHT * CELL;
    private static final int PANEL_X = GRID_X + GW + 6;
    private static final int PANEL_W = W - PANEL_X - 4;
    // the part list down the left: a search box, then category headings and parts
    private static final int LIST_X = 4;
    private static final int LIST_W = GRID_X - 8;
    private static final int LIST_TOP = GRID_Y + 15;
    private static final int ROW = 11;
    private static final int LIST_ROWS = (GRID_Y + GH - LIST_TOP) / ROW;

    private static final int FRAME = 0xFF3B2A1C;
    private static final int FRAME_EDGE = 0xFF6B4E33;
    private static final int PAPER = 0xFF1C2833;
    private static final int PAPER_LINE = 0xFF253645;
    private static final int DOT = 0xFF3D5366;
    private static final int TEXT = 0xFFE8DCC0;
    private static final int DIM = 0xFF9A8E78;
    private static final int GOOD = 0xFF60D070;
    private static final int BAD = 0xFFE06050;
    private static final int UNSOLVED = 0xFFB8C4D0;

    /**
     * What the left-hand list offers: every part kind of {@link BoardDesign.Kind} (so new
     * kinds appear with no screen changes), the four pin kinds, and the eraser.
     */
    static final class Tool {
        static final List<Tool> ALL = new ArrayList<>();
        final Kind kind;
        final PinKind pin;
        /** Lang key of its name. */
        final String key;
        /** Category heading it sits under (a lang key suffix of voltaic.drafting.category). */
        final String category;

        private Tool(Kind kind, PinKind pin, String key, String category) {
            this.kind = kind;
            this.pin = pin;
            this.key = key;
            this.category = category;
        }

        static {
            for (Kind k : Kind.values()) {
                ALL.add(new Tool(k, null, labelKeyOf(k), categoryOf(k)));
            }
            ALL.add(new Tool(null, PinKind.VCC, "voltaic.drafting.tool.vcc", "pins"));
            ALL.add(new Tool(null, PinKind.GND, "voltaic.drafting.tool.gnd", "pins"));
            ALL.add(new Tool(null, PinKind.IN, "voltaic.drafting.tool.input", "pins"));
            ALL.add(new Tool(null, PinKind.OUT, "voltaic.drafting.tool.output", "pins"));
            ALL.add(new Tool(null, PinKind.AERIAL, "voltaic.drafting.tool.aerial", "radio"));
            ALL.add(new Tool(null, PinKind.EARTH, "voltaic.drafting.tool.earth", "radio"));
            ALL.add(new Tool(null, null, "voltaic.drafting.tool.interact", "tools"));
            ALL.add(new Tool(null, null, "voltaic.drafting.tool.move", "tools"));
            ALL.add(new Tool(null, null, "voltaic.drafting.tool.erase", "tools"));
        }

        static final Tool WIRE = of(Kind.WIRE), JUMPER = of(Kind.JUMPER), POT = of(Kind.POT), VIA = of(Kind.VIA),
            TIE = of(Kind.TIE),
            INTERACT = ALL.get(ALL.size() - 3), MOVE = ALL.get(ALL.size() - 2), ERASE = ALL.get(ALL.size() - 1);

        static Tool of(Kind kind) {
            for (Tool t : ALL) {
                if (t.kind == kind) {
                    return t;
                }
            }
            throw new IllegalArgumentException(String.valueOf(kind));
        }

        Component name() {
            return Component.translatable(key);
        }

        /** Its name in the list, which is narrow: a chip's type number first, where it can be read. */
        String listed() {
            String name = name().getString();
            if (kind == null || !kind.isIntegrated()) {
                return name;
            }
            return kind.marking().replace("VT", "") + " " + name.replace(" (" + kind.marking() + ")", "");
        }
    }

    /** Category headings in list order; a category not named here goes last. */
    private static final List<String> CATEGORIES = List.of("tools", "traces", "passive", "semiconductor", "tubes",
        "control", "output", "protection", "radio", "sensors", "analog", "power", "logic", "decoders", "registers",
        "counters", "pins", "other");
    /** Categories folded away by a click on their heading, kept while the game runs. */
    private static final java.util.Set<String> FOLDED = new java.util.HashSet<>();

    /** A category heading as listed. */
    private record Heading(String category, String name, boolean folded) {}

    /** The category a part kind is listed under. */
    static String categoryOf(Kind k) {
        return k.category;
    }

    /** Lang key of a part kind's name: the drafting tool's, else the part's own. */
    static String labelKeyOf(Kind k) {
        String name = k.name().toLowerCase(Locale.ROOT);
        String tool = "voltaic.drafting.tool." + name;
        return net.minecraft.client.resources.language.I18n.exists(tool) ? tool : "voltaic.part." + name;
    }

    /** Whether a kind is laid by clicking a point (then turned with scroll or R) rather than dragged. */
    static boolean placedByClick(Kind k) {
        if (k == Kind.POT || k == Kind.JUMPER) {
            return false;
        }
        return k.isTransistor() || new Part(k, 8, 8, 0, k.defaultValue).terminals().length != 2;
    }

    private final BlockPos pos;
    private final boolean creative;
    private BoardDesign design;
    private String savedText;
    private Tool tool = Tool.WIRE;
    private int rotation;
    private int dragX = -1;
    private int dragY = -1;
    private Part selected;
    /** A VCC pin picked to give it a supply voltage of its own, or null. */
    private Pin selectedPin;
    private Board preview;
    /** Input pins switched high in the preview, by point (x << 16 | y); the rest are low. */
    private final java.util.Set<Long> inputsHigh = new java.util.HashSet<>();
    /** Push buttons held down in the preview: part index to the time they let go. */
    private final java.util.Map<Integer, Double> buttonsDown = new java.util.HashMap<>();
    private double animTime;
    private double realtime = 1;
    private String simError;
    private int left;
    private int top;
    private EditBox nameBox;
    private EditBox supplyBox;
    private EditBox valueBox;
    /** The selected pin's name ("CLK", "SEND"). */
    private EditBox pinNameBox;
    private EditBox searchBox;
    /** The list as shown: a {@link Heading} or a {@link Tool}, filtered by the search. */
    private final List<Object> listRows = new ArrayList<>();
    private int listScroll;
    private boolean draggingScrollbar;
    private boolean settingValue;
    /** The Move tool's grab: the part or pin picked up, and the point it was picked up at. */
    private Part movingPart;
    private Pin movingPin;
    private int moveFromX = -1;
    private int moveFromY = -1;
    /** The copper layer being drawn on: 0 is the top, {@code layers - 1} the bottom. */
    private int layer;
    /** Show only the active layer's copper, not the others dimmed beneath it. */
    private boolean solo;
    /** Points with a hole through the board (leads, pins, vias, ties), for planes' clearance rings. */
    private boolean[] holes = new boolean[BoardDesign.WIDTH * BoardDesign.HEIGHT];
    /** The preview stopped because a trace melted open; any change restarts it. */
    private boolean previewMelted;
    private int mouseX;
    private int mouseY;

    public static void open(BlockPos pos, String designText, boolean creative) {
        Minecraft.getInstance().setScreen(new DraftingTableScreen(pos, designText, creative));
    }

    protected DraftingTableScreen(BlockPos pos, String designText, boolean creative) {
        super(Component.translatable(creative ? "block.voltaic.creative_pcb_table" : "block.voltaic.drafting_table"));
        this.pos = pos;
        this.creative = creative;
        BoardDesign d;
        try {
            d = BoardDesign.decode(designText);
        } catch (IllegalArgumentException e) {
            d = new BoardDesign();
        }
        this.design = d;
        this.savedText = designText;
        this.drawn = d.encode();
        rebuild();
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;

        // the name box starts right after the title (which differs in length between the
        // two tables) and shows "Name" as a hint instead of a label that the title overlapped
        int nameX = 4 + font.width(title) + 6;
        int nameEnd = GRID_X + 112;
        nameBox = new EditBox(font, left + nameX, top + 4, Math.max(40, nameEnd - nameX), 12,
            Component.translatable("voltaic.drafting.name"));
        nameBox.setHint(Component.translatable("voltaic.drafting.name").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        nameBox.setMaxLength(32);
        nameBox.setValue(design.name());
        nameBox.setResponder(s -> design.setName(s));
        addRenderableWidget(nameBox);

        supplyBox = new EditBox(font, left + GRID_X + 156, top + 4, 30, 12, Component.translatable("voltaic.drafting.supply"));
        supplyBox.setMaxLength(8);
        supplyBox.setValue(BoardDesign.formatValue(design.supplyVoltage()));
        supplyBox.setResponder(s -> {
            double v = BoardDesign.parseValue(s);
            if (v >= 1 && v <= 1000 && v != design.supplyVoltage()) {
                design.setSupplyVoltage(v);
                rebuild();
            }
        });
        addRenderableWidget(supplyBox);

        String query = searchBox == null ? "" : searchBox.getValue();
        searchBox = new EditBox(font, left + LIST_X, top + GRID_Y, LIST_W, 12,
            Component.translatable("voltaic.drafting.search"));
        searchBox.setHint(Component.translatable("voltaic.drafting.search").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        searchBox.setMaxLength(24);
        searchBox.setValue(query);
        searchBox.setResponder(q -> {
            listScroll = 0;
            filterList();
        });
        addRenderableWidget(searchBox);
        filterList();

        valueBox = new EditBox(font, left + PANEL_X, top + GRID_Y + 122, 56, 12, Component.translatable("voltaic.drafting.value"));
        valueBox.setMaxLength(10);
        valueBox.setResponder(this::applyValue);
        addRenderableWidget(valueBox);

        pinNameBox = new EditBox(font, left + PANEL_X, top + GRID_Y + 122, 60, 12,
            Component.translatable("voltaic.drafting.pin_name_hint"));
        pinNameBox.setHint(Component.translatable("voltaic.drafting.pin_name_hint").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        pinNameBox.setMaxLength(Pin.MAX_NAME);
        pinNameBox.setResponder(this::applyPinName);
        pinNameBox.visible = false;
        addRenderableWidget(pinNameBox);

        int by = top + H - 20;
        addRenderableWidget(Button.builder(Component.translatable(creative ? "voltaic.drafting.print" : "voltaic.drafting.plot"),
                b -> send(true))
            .bounds(left + GRID_X, by, 60, 16).build());
        addRenderableWidget(Button.builder(Component.translatable("voltaic.drafting.clear"), b -> clear())
            .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("voltaic.drafting.clear.tip")))
            .bounds(left + GRID_X + 64, by, 60, 16).build());
        addRenderableWidget(Button.builder(Component.translatable("voltaic.drafting.save"), b -> saveLayout())
            .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("voltaic.drafting.save.tip")))
            .bounds(left + GRID_X + 128, by, 50, 16).build());
        addRenderableWidget(Button.builder(Component.translatable("voltaic.drafting.load"), b -> LayoutsScreen.open(this, this::loadLayout))
            .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("voltaic.drafting.load.tip")))
            .bounds(left + GRID_X + 182, by, 50, 16).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
            .bounds(left + W - 64, by, 60, 16).build());
        select(selected);
    }

    // ---- editing --------------------------------------------------------------------

    private void pickTool(Tool t) {
        tool = t;
    }

    /** Rebuilds the shown rows from the search: parts whose name or category matches, under their headings. */
    private void filterList() {
        String q = searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        listRows.clear();
        List<String> order = new ArrayList<>(CATEGORIES);
        for (Tool t : Tool.ALL) {
            if (!order.contains(t.category)) {
                order.add(order.size() - 1, t.category);
            }
        }
        for (String cat : order) {
            String heading = categoryName(cat);
            boolean headed = false;
            for (Tool t : Tool.ALL) {
                if (!t.category.equals(cat) || !offered(t)) {
                    continue;
                }
                String name = t.name().getString().toLowerCase(Locale.ROOT);
                if (!q.isEmpty() && !name.contains(q) && !heading.toLowerCase(Locale.ROOT).contains(q)) {
                    continue;
                }
                boolean folded = q.isEmpty() && FOLDED.contains(cat);
                if (!headed) {
                    listRows.add(new Heading(cat, heading, folded));
                    headed = true;
                }
                if (!folded) {
                    listRows.add(t);
                }
            }
        }
        listScroll = Math.max(0, Math.min(listScroll, listRows.size() - LIST_ROWS));
    }

    /** Whether the list offers a tool for this design: vias need two layers, plane ties a plane. */
    private boolean offered(Tool t) {
        if (t == Tool.VIA) {
            return design.layers() > 1;
        }
        if (t == Tool.TIE) {
            return design.planeMask() != 0;
        }
        return true;
    }

    private static String categoryName(String cat) {
        String key = "voltaic.drafting.category." + cat;
        return net.minecraft.client.resources.language.I18n.exists(key)
            ? net.minecraft.client.resources.language.I18n.get(key) : cat;
    }

    private boolean inList(double mx, double my) {
        return mx >= left + LIST_X && mx < left + LIST_X + LIST_W && my >= top + LIST_TOP
            && my < top + LIST_TOP + LIST_ROWS * ROW;
    }

    private int maxScroll() {
        return Math.max(0, listRows.size() - LIST_ROWS);
    }

    private void scrollTo(double my) {
        double f = (my - top - LIST_TOP) / (LIST_ROWS * ROW);
        listScroll = (int) Math.round(Math.max(0, Math.min(1, f)) * maxScroll());
    }

    private void renderList(GuiGraphics g, int mouseX, int mouseY) {
        int x = left + LIST_X, y0 = top + LIST_TOP;
        g.fill(x - 1, y0 - 1, x + LIST_W + 1, y0 + LIST_ROWS * ROW + 1, 0xFF2E2116);
        boolean bar = maxScroll() > 0;
        int textW = LIST_W - (bar ? 5 : 2);
        for (int r = 0; r < LIST_ROWS && listScroll + r < listRows.size(); r++) {
            Object row = listRows.get(listScroll + r);
            int y = y0 + r * ROW;
            boolean hover = mouseX >= x && mouseX < x + textW && mouseY >= y && mouseY < y + ROW;
            if (row instanceof Heading heading) {
                g.drawString(font, font.plainSubstrByWidth((heading.folded() ? "+ " : "- ") + heading.name().toUpperCase(Locale.ROOT),
                    textW), x + 1, y + 2, hover ? TEXT : DIM, false);
                continue;
            }
            Tool t = (Tool) row;
            if (t == tool) {
                g.fill(x, y, x + textW, y + ROW, 0xFF6B4E33);
            } else if (hover) {
                g.fill(x, y, x + textW, y + ROW, 0xFF45331F);
            }
            g.drawString(font, font.plainSubstrByWidth(t.listed(), textW - 6), x + 5, y + 2,
                t == tool ? 0xFFFFE8B0 : TEXT, false);
        }
        if (listRows.isEmpty()) {
            g.drawString(font, "-", x + 2, y0 + 2, DIM, false);
        }
        if (bar) {
            int trackH = LIST_ROWS * ROW;
            int thumbH = Math.max(10, trackH * LIST_ROWS / listRows.size());
            int thumbY = y0 + (trackH - thumbH) * listScroll / maxScroll();
            g.fill(x + LIST_W - 3, y0, x + LIST_W, y0 + trackH, 0xFF1C140C);
            g.fill(x + LIST_W - 3, thumbY, x + LIST_W, thumbY + thumbH, FRAME_EDGE);
        }
    }

    /** The design changed: rebuild the live circuit. */
    private void rebuild() {
        previewMelted = false;
        layer = Math.max(0, Math.min(design.layers() - 1, layer));
        holes = Board.holes(design);
        if (!offered(tool)) {
            tool = Tool.WIRE;
        }
        if (searchBox != null) {
            filterList();
        }
        try {
            preview = new Board(design);
            simError = null;
        } catch (RuntimeException e) {
            preview = null;
            simError = e.getMessage();
        }
    }

    /** An empty design with this one's name, supply, layers and planes. */
    private BoardDesign blankLike() {
        BoardDesign d = new BoardDesign();
        d.setName(design.name());
        d.setSupplyVoltage(design.supplyVoltage());
        d.setLayers(design.layers());
        for (int l = 0; l < design.layers(); l++) {
            if (design.isPlane(l)) {
                d.setPlane(l, true);
            }
        }
        return d;
    }

    private void select(Part p) {
        selected = p;
        selectedPin = null;
        if (valueBox == null) {
            return;
        }
        settingValue = true;
        pinNameBox.visible = false;
        valueBox.setX(left + PANEL_X);
        valueBox.setWidth(56);
        valueBox.visible = p != null && (p.kind().hasValue() || p.kind().hasText());
        if (valueBox.visible) {
            valueBox.setMaxLength(p.kind().hasText() ? Part.MAX_TEXT : 10);
            valueBox.setValue(p.kind().hasText() ? p.text() : BoardDesign.formatValue(p.value()));
        }
        settingValue = false;
    }

    /**
     * Picks pin {@code pin}: the name box then names it, and for a VCC pin the value box
     * sets the voltage it is fed at.
     */
    private void selectPin(Pin pin) {
        select(null);
        selectedPin = pin;
        if (valueBox == null || pin == null) {
            return;
        }
        settingValue = true;
        pinNameBox.visible = true;
        pinNameBox.setValue(pin.name());
        valueBox.visible = pin.kind() == PinKind.VCC;
        if (valueBox.visible) {
            valueBox.setX(left + PANEL_X + 64);
            valueBox.setWidth(34);
            valueBox.setMaxLength(10);
            valueBox.setValue(BoardDesign.formatValue(design.supplyOf(pin)));
        }
        settingValue = false;
    }

    private void applyPinName(String text) {
        if (settingValue || selectedPin == null) {
            return;
        }
        Pin pin = design.pinAt(selectedPin.x(), selectedPin.y());
        if (pin != null && !pin.name().equals(text.strip())) {
            selectedPin = design.renamePin(pin, text);
        }
    }

    private void applyValue(String text) {
        if (!settingValue && selectedPin != null) {
            double v = BoardDesign.parseValue(text);
            Pin pin = design.pinAt(selectedPin.x(), selectedPin.y());
            if (pin == null || pin.kind() != PinKind.VCC || !(v >= 0.1) || v > 1000 || v == design.supplyOf(pin)) {
                return;
            }
            design.setPinVolts(pin, v);
            selectedPin = design.pinAt(pin.x(), pin.y());
            rebuild();
            return;
        }
        if (settingValue || selected == null) {
            return;
        }
        if (selected.kind().hasText()) {
            Part next = selected.withText(text);
            if (!next.equals(selected)) {
                replacePart(selected, next);
                selected = next;
            }
            return;
        }
        if (!selected.kind().hasValue()) {
            return;
        }
        double v = BoardDesign.parseValue(text);
        if (Double.isNaN(v)) {
            return;
        }
        v = selected.kind().clampValue(v);
        if (v == selected.value()) {
            return;
        }
        Part next = selected.withValue(v);
        replacePart(selected, next);
        selected = next;
        rebuild();
    }

    private void replacePart(Part old, Part next) {
        List<Part> parts = new ArrayList<>(design.parts());
        int i = parts.indexOf(old);
        BoardDesign d = blankLike();
        for (int j = 0; j < parts.size(); j++) {
            d.addPart(j == i ? next : parts.get(j));
        }
        for (Pin p : design.pins()) {
            d.addPin(p);
        }
        design = d;
    }

    private void clear() {
        design = blankLike();
        select(null);
        rebuild();
    }

    // ---- copper layers ----------------------------------------------------------------

    private static final int[] LAYER_COLOURS = {0xFFD04838, 0xFFD8B838, 0xFF48B858, 0xFF4880E0};

    /** A layer's colour: the top red, the bottom blue, the inner layers yellow and green. */
    private int layerColor(int l) {
        return l == 0 ? LAYER_COLOURS[0] : l == design.layers() - 1 ? LAYER_COLOURS[3] : LAYER_COLOURS[l];
    }

    private static int faded(int color, int alpha) {
        return color & 0xFFFFFF | alpha << 24;
    }

    /** A layer's short name on its chip: T(op), B(ottom), or the inner layer's number. */
    private String layerLabel(int l) {
        return l == 0 ? "T" : l == design.layers() - 1 ? "B" : String.valueOf(l);
    }

    /** Picks the layer to draw on; picking it again shows only that layer (and again, all of them). */
    private void pickLayer(int l) {
        if (l == layer) {
            solo = !solo;
        } else {
            layer = l;
        }
    }

    /** The next layer traces can go on after the active one, round the stack (planes skipped). */
    private int nextSignalLayer() {
        for (int k = 1; k <= design.layers(); k++) {
            int l = (layer + k) % design.layers();
            if (!design.isPlane(l)) {
                return l;
            }
        }
        return layer;
    }

    /**
     * Makes the board {@code n} layers thick. The top and bottom stay the top and bottom,
     * inner layers come or go; refused (with a note) while copper is drawn on a layer it
     * would drop, or vias sit on a board going single-sided.
     */
    private void setStack(int n) {
        int from = design.layers();
        if (n == from) {
            return;
        }
        int[] map = new int[from];
        for (int l = 0; l < from; l++) {
            map[l] = l == 0 ? 0 : l == from - 1 ? (n > 1 ? n - 1 : -1) : l < n - 1 ? l : -1;
        }
        for (Part p : design.parts()) {
            if (p.kind().isLayered() && map[p.layer()] < 0 || n == 1 && p.kind().isHole()) {
                note(Component.translatable("voltaic.drafting.layers_refused"), BAD);
                return;
            }
        }
        BoardDesign d = new BoardDesign();
        d.setName(design.name());
        d.setSupplyVoltage(design.supplyVoltage());
        d.setLayers(n);
        for (Part p : design.parts()) {
            d.addPart(p.kind().isLayered() ? new Part(p.kind(), p.x(), p.y(), p.dir(), p.value(), map[p.layer()], p.text()) : p);
        }
        for (Pin pin : design.pins()) {
            d.addPin(pin);
        }
        layer = map[layer] < 0 ? 0 : map[layer];
        design = d;
        select(null);
        rebuild();
        note(Component.translatable("voltaic.drafting.layers_now", n), GOOD);
    }

    /** Pours the active inner layer as a copper plane, or makes it a signal layer again. */
    private void togglePlane() {
        if (!design.canBePlane(layer)) {
            return;
        }
        boolean plane = design.isPlane(layer);
        if (design.setPlane(layer, !plane)) {
            rebuild();
        } else {
            note(Component.translatable(plane ? "voltaic.drafting.plane_has_ties" : "voltaic.drafting.plane_has_traces"), BAD);
        }
    }

    /** The plane a tie goes to: the active layer if it's a plane, else the board's only plane, else -1. */
    private int tieLayer() {
        if (design.isPlane(layer)) {
            return layer;
        }
        int found = -1;
        for (int l = 0; l < design.layers(); l++) {
            if (design.isPlane(l)) {
                if (found >= 0) {
                    return -1;
                }
                found = l;
            }
        }
        return found;
    }

    /** Puts a via (or a plane tie) at a point, or takes away the one already there. */
    private void placeHole(int x, int y) {
        int tieTo = tool == Tool.TIE ? tieLayer() : 0;
        if (tieTo < 0) {
            note(Component.translatable("voltaic.drafting.tie_which_plane"), BAD);
            return;
        }
        Part there = null;
        Part via = null;
        for (Part p : design.parts()) {
            if (p.x() == x && p.y() == y && p.kind() == tool.kind && (tool == Tool.VIA || p.layer() == tieTo)) {
                there = p;
            } else if (p.x() == x && p.y() == y && p.kind() == Kind.VIA) {
                via = p;
            }
        }
        if (there != null) {
            design.removePart(there);
            if (there.equals(selected)) {
                select(null);
            }
        } else {
            if (via != null) {
                design.removePart(via); // a tie is a via that also joins the plane
            }
            design.addPart(new Part(tool.kind, x, y, 0, 0, tool == Tool.TIE ? tieTo : 0));
        }
        rebuild();
    }

    /** The chips at the top right: the stack, each layer, the plane switch, as {x, width, id} (id -1 the stack, 4 the plane). */
    private List<int[]> chips() {
        List<int[]> out = new ArrayList<>();
        int x = left + PANEL_X;
        out.add(new int[] {x, 18, -1});
        x += 20;
        if (design.layers() > 1) {
            for (int l = 0; l < design.layers(); l++) {
                out.add(new int[] {x, 12, l});
                x += 13;
            }
        }
        if (design.canBePlane(layer)) {
            out.add(new int[] {x + 1, font.width(Component.translatable("voltaic.drafting.plane")) + 6, 4});
        }
        return out;
    }

    @Nullable
    private int[] chipAt(double mx, double my) {
        if (my < top + 4 || my >= top + 16) {
            return null;
        }
        for (int[] c : chips()) {
            if (mx >= c[0] && mx < c[0] + c[1]) {
                return c;
            }
        }
        return null;
    }

    private void clickChip(int id, int button) {
        if (id == -1) {
            int n = design.layers();
            boolean down = button == GLFW.GLFW_MOUSE_BUTTON_RIGHT;
            setStack(down ? (n == 1 ? 4 : n == 2 ? 1 : 2) : (n == 1 ? 2 : n == 2 ? 4 : 1));
        } else if (id == 4) {
            togglePlane();
        } else {
            pickLayer(id);
        }
    }

    private void renderChips(GuiGraphics g, int mx, int my) {
        int y = top + 4;
        for (int[] c : chips()) {
            boolean hover = mx >= c[0] && mx < c[0] + c[1] && my >= y && my < y + 12;
            int id = c[2];
            String label;
            int bg;
            int fg;
            if (id == -1) {
                label = design.layers() + "L";
                bg = 0xFF45331F;
                fg = TEXT;
            } else if (id == 4) {
                boolean on = design.isPlane(layer);
                label = Component.translatable("voltaic.drafting.plane").getString();
                bg = on ? layerColor(layer) : 0xFF45331F;
                fg = on ? 0xFF000000 : DIM;
            } else {
                label = layerLabel(id);
                boolean active = id == layer;
                bg = active ? layerColor(id) : faded(layerColor(id), 0x50);
                fg = active ? 0xFF000000 : TEXT;
            }
            g.fill(c[0], y, c[0] + c[1], y + 12, bg);
            if (hover) {
                g.renderOutline(c[0], y, c[1], 12, 0xFFFFE8B0);
            }
            g.drawString(font, label, c[0] + (c[1] - font.width(label) + 1) / 2, y + 2, fg, false);
            if (id == layer && solo) {
                g.fill(c[0] + 2, y + 10, c[0] + c[1] - 2, y + 11, 0xFF000000);
            }
        }
    }

    private void chipTooltip(GuiGraphics g, int mx, int my) {
        int[] c = chipAt(mx, my);
        if (c == null) {
            return;
        }
        Component text = c[2] == -1 ? Component.translatable("voltaic.drafting.layers.tip", design.layers())
            : c[2] == 4 ? Component.translatable("voltaic.drafting.plane.tip")
            : Component.translatable("voltaic.drafting.layer.tip", Component.translatable(c[2] == 0 ? "voltaic.drafting.layer.top"
                : c[2] == design.layers() - 1 ? "voltaic.drafting.layer.bottom" : "voltaic.drafting.layer.inner", c[2]), c[2] + 1);
        g.renderTooltip(font, font.split(text, 180), mx, my);
    }

    /** Saves the design to this computer's layout folder, under its name. */
    private void saveLayout() {
        try {
            boolean replaced = LayoutLibrary.save(design);
            String file = LayoutLibrary.fileName(design.name());
            note(Component.translatable(replaced ? "voltaic.drafting.updated" : "voltaic.drafting.saved",
                file.substring(0, file.length() - LayoutLibrary.EXTENSION.length())), GOOD);
        } catch (java.io.IOException | RuntimeException e) {
            note(Component.translatable("voltaic.drafting.save_failed"), BAD);
        }
    }

    /** Puts a saved layout on the table, in place of what's drawn (the table keeps it once closed). */
    private void loadLayout(BoardDesign loaded) {
        if (loaded.encode().length() > io.github.bernasdzn.voltaic.content.board.DraftingTableBlockEntity.MAX_DESIGN_LENGTH) {
            note(Component.translatable("voltaic.drafting.load_too_big"), BAD);
            return;
        }
        inputsHigh.clear();
        show(loaded);
        note(Component.translatable("voltaic.drafting.loaded"), GOOD);
    }

    /** Puts another drawing on the table, in every box and the preview too. */
    private void show(BoardDesign d) {
        design = d;
        buttonsDown.clear();
        selected = null;
        rebuild();
        if (nameBox != null) {
            nameBox.setValue(design.name());
            supplyBox.setValue(BoardDesign.formatValue(design.supplyVoltage()));
            select(null);
        }
    }

    // ---- undo -----------------------------------------------------------------------

    private static final int UNDO_STEPS = 200;
    /** Earlier drawings (in the design's text form), the latest first, and those undone. */
    private final Deque<String> undo = new ArrayDeque<>();
    private final Deque<String> redo = new ArrayDeque<>();
    /** The drawing as of the last look: what the next change is undone to. */
    private String drawn;
    /** The box being typed in: all that is typed into it at one go is one step. */
    @Nullable
    private Object typingIn;

    /** Notes any change since the last look as a step that can be undone. */
    private void rememberChange() {
        String now = design.encode();
        Object box = getFocused() instanceof EditBox b && b != searchBox ? b : null;
        if (!now.equals(drawn)) {
            if (box == null || box != typingIn) {
                undo.push(drawn);
                if (undo.size() > UNDO_STEPS) {
                    undo.removeLast();
                }
            }
            typingIn = box;
            redo.clear();
            drawn = now;
        } else if (box != typingIn) {
            typingIn = null;
        }
    }

    private void step(Deque<String> from, Deque<String> to) {
        rememberChange();
        if (from.isEmpty()) {
            return;
        }
        to.push(drawn);
        drawn = from.pop();
        show(BoardDesign.decode(drawn));
    }

    private Component noteText;
    private int noteColor;
    private double noteUntil;

    /** The latest note, in a box along the bottom of the drawing board that grows upward to fit it. */
    private void renderNote(GuiGraphics g) {
        if (noteText == null || animTime >= noteUntil) {
            return;
        }
        List<net.minecraft.util.FormattedCharSequence> lines = font.split(noteText, GW - 12);
        int x0 = left + GRID_X + 2, x1 = left + GRID_X + GW - 2;
        int y1 = top + GRID_Y + GH - 2, y0 = y1 - lines.size() * 9 - 6;
        g.pose().pushPose();
        g.pose().translate(0, 0, 200); // above the parts and pins
        g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, noteColor);
        g.fill(x0, y0, x1, y1, 0xF0181410);
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(font, lines.get(i), x0 + 4, y0 + 4 + i * 9, noteColor, false);
        }
        g.pose().popPose();
    }

    private void note(Component text, int color) {
        noteText = text;
        noteColor = color;
        noteUntil = animTime + 3;
    }

    private void send(boolean print) {
        String text = design.encode();
        PacketDistributor.sendToServer(new DraftingTablePayload(pos, text, print));
        savedText = text;
    }

    @Override
    public void removed() {
        if (!design.encode().equals(savedText)) {
            send(false);
        }
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- simulation -----------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        animTime += 0.05;
        if (dragX < 0 && moveFromX < 0) {
            rememberChange();
        }
        if (preview == null || !preview.runnable() || previewMelted) {
            return;
        }
        double vcc = design.supplyVoltage();
        preview.setSupplyVoltage(vcc);
        buttonsDown.entrySet().removeIf(e -> {
            if (animTime < e.getValue()) {
                return false;
            }
            preview.setControl(e.getKey(), 0);
            return true;
        });
        for (int i = 0; i < design.pins().size(); i++) {
            Pin pin = design.pins().get(i);
            if (pin.kind() == PinKind.IN) {
                preview.setInput(i, inputHigh(pin) ? vcc : 0);
            } else if (pin.kind() == PinKind.OUT) {
                preview.setPinDrive(i, 0, Board.OPEN);
            }
        }
        try {
            AdvanceResult r = preview.circuit().advance(0.05, System.nanoTime() + 10_000_000L);
            realtime += (r.covered() / 0.05 - realtime) * 0.3;
            preview.takeIndicators(); // what LEDs, needles and relays show, for PartSymbols
            // the copper warms with the current it carried; a trace that melts stops the preview
            Copper copper = preview.copper();
            if (copper != null && r.covered() > 0 && copper.update(r.covered()).length > 0) {
                previewMelted = true;
                note(Component.translatable("voltaic.drafting.melted"), BAD);
            }
        } catch (RuntimeException e) {
            simError = String.valueOf(e.getMessage());
            preview = null;
        }
    }

    private boolean inputHigh(Pin pin) {
        return inputsHigh.contains((long) pin.x() << 16 | pin.y());
    }

    private boolean live() {
        return preview != null && preview.runnable();
    }

    // ---- geometry ---------------------------------------------------------------------

    private int sx(int i) {
        return left + GRID_X + CELL / 2 + i * CELL;
    }

    private int sy(int j) {
        return top + GRID_Y + CELL / 2 + j * CELL;
    }

    private boolean inGrid(double mx, double my) {
        return mx >= left + GRID_X && my >= top + GRID_Y && mx < left + GRID_X + GW && my < top + GRID_Y + GH;
    }

    private int pointX(double mx) {
        return (int) Math.floor((mx - left - GRID_X) / CELL);
    }

    private int pointY(double my) {
        return (int) Math.floor((my - top - GRID_Y) / CELL);
    }

    /** The part whose middle (or body, for a transistor) is nearest the mouse, within half a cell. */
    private Part partAt(double mx, double my) {
        Part best = null;
        double bestD = CELL * 0.6;
        for (Part p : design.parts()) {
            if (p.kind() == Kind.WIRE && p.layer() != layer) {
                continue; // traces on other layers are picked from their own layer
            }
            double cx, cy;
            if (placedByClick(p.kind())) {
                cx = sx(p.x());
                cy = sy(p.y());
            } else {
                int[][] t = p.terminals();
                cx = (sx(t[0][0]) + sx(t[t.length - 1][0])) / 2.0;
                cy = (sy(t[0][1]) + sy(t[t.length - 1][1])) / 2.0;
            }
            double d = Math.hypot(mx - cx, my - cy);
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    private Part transistorAt(int x, int y) {
        for (Part p : design.parts()) {
            if (placedByClick(p.kind()) && !p.kind().isHole() && p.x() == x && p.y() == y) {
                return p;
            }
        }
        return null;
    }

    /**
     * A two-terminal part already lying on the edge between two points, either way round:
     * a trace on {@code onLayer}, or (for layer 0, where parts sit) any other part.
     */
    private Part partOnEdge(int ax, int ay, int bx, int by, int onLayer) {
        for (Part p : design.parts()) {
            if (placedByClick(p.kind()) || (p.kind() == Kind.WIRE ? p.layer() != onLayer : onLayer != 0)) {
                continue;
            }
            int[][] t = p.terminals();
            if (t.length != 2 || p.kind() == Kind.JUMPER) {
                continue;
            }
            if (t[0][0] == ax && t[0][1] == ay && t[1][0] == bx && t[1][1] == by
                || t[0][0] == bx && t[0][1] == by && t[1][0] == ax && t[1][1] == ay) {
                return p;
            }
        }
        return null;
    }

    private static int dirOf(int dx, int dy) {
        for (int d = 0; d < 4; d++) {
            if (Integer.signum(dx) == BoardDesign.DX[d] && Integer.signum(dy) == BoardDesign.DY[d]) {
                return d;
            }
        }
        return -1;
    }

    // ---- input ------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) {
            return true;
        }
        int[] chip = chipAt(mx, my);
        if (chip != null) {
            setFocused(null);
            clickChip(chip[2], button);
            return true;
        }
        if (inList(mx, my) && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (maxScroll() > 0 && mx >= left + LIST_X + LIST_W - 4) {
                draggingScrollbar = true;
                scrollTo(my);
                return true;
            }
            int r = listScroll + (int) ((my - top - LIST_TOP) / ROW);
            if (r < listRows.size() && listRows.get(r) instanceof Tool t) {
                setFocused(null);
                pickTool(t);
            } else if (r < listRows.size() && listRows.get(r) instanceof Heading heading) {
                if (!FOLDED.remove(heading.category())) {
                    FOLDED.add(heading.category());
                }
                filterList();
            }
            return true;
        }
        if (!inGrid(mx, my)) {
            return false;
        }
        setFocused(null);
        int x = pointX(mx), y = pointY(my);
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT || tool == Tool.ERASE) {
            erase(mx, my, x, y);
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return false;
        }
        if (tool == Tool.INTERACT) {
            interact(mx, my, x, y);
            return true;
        }
        if (tool == Tool.MOVE) {
            // pick up the part under the mouse (or the pin, where there's no part)
            movingPart = partAt(mx, my);
            movingPin = movingPart == null ? design.pinAt(x, y) : null;
            moveFromX = x;
            moveFromY = y;
            if (movingPart == null && movingPin != null) {
                selectPin(movingPin);
            } else {
                select(movingPart);
            }
            return true;
        }
        if (tool.pin != null) {
            // as many pins of each kind as you like, each numbered as it's laid
            Pin there = design.pinAt(x, y);
            if (there != null && there.kind() == tool.pin) {
                design.removePin(there);
            } else {
                design.addPin(new Pin(tool.pin, 0, x, y));
            }
            rebuild();
            return true;
        }
        if (tool.kind.isHole()) {
            placeHole(x, y);
            return true;
        }
        if (tool == Tool.WIRE && design.isPlane(layer)) {
            note(Component.translatable("voltaic.drafting.plane_no_traces"), BAD);
            return true;
        }
        if (placedByClick(tool.kind)) {
            Part there = transistorAt(x, y);
            if (there != null) {
                Part turned = there.turned();
                if (BoardDesign.fits(turned)) {
                    replacePart(there, turned);
                    select(turned);
                    rebuild();
                }
                return true;
            }
            Part p = new Part(tool.kind, x, y, rotation, tool.kind.defaultValue);
            if (BoardDesign.fits(p)) {
                design.addPart(p);
                select(p);
                rebuild();
            }
            return true;
        }
        dragX = x;
        dragY = y;
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (draggingScrollbar) {
            scrollTo(my);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        draggingScrollbar = false;
        if (moveFromX >= 0 && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            drop(mx, my);
            return true;
        }
        if (dragX < 0 || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return super.mouseReleased(mx, my, button);
        }
        int x0 = dragX, y0 = dragY;
        dragX = dragY = -1;
        int x1 = Math.max(0, Math.min(BoardDesign.WIDTH - 1, pointX(mx)));
        int y1 = Math.max(0, Math.min(BoardDesign.HEIGHT - 1, pointY(my)));
        if (x1 == x0 && y1 == y0) {
            interact(mx, my, x0, y0);
            return true;
        }
        if (x1 != x0 && y1 != y0) {
            // diagonal drag: follow the longer leg
            if (Math.abs(x1 - x0) >= Math.abs(y1 - y0)) {
                y1 = y0;
            } else {
                x1 = x0;
            }
        }
        int dir = dirOf(x1 - x0, y1 - y0);
        if (tool == Tool.POT) {
            Part pot = new Part(Kind.POT, x0, y0, dir, Kind.POT.defaultValue);
            if (BoardDesign.fits(pot)) {
                design.addPart(pot);
                select(pot);
                rebuild();
            }
            return true;
        }
        if (tool == Tool.JUMPER) {
            int span = Math.max(2, Math.min(5, Math.abs(x1 - x0) + Math.abs(y1 - y0)));
            Part j = new Part(Kind.JUMPER, x0, y0, dir, span);
            if (BoardDesign.fits(j)) {
                design.addPart(j);
                select(j);
                rebuild();
            }
            return true;
        }
        if (tool == Tool.WIRE) {
            layTrace(x0, y0, x1, y1);
            return true;
        }
        Part laid = new Part(tool.kind, x0, y0, dir, tool.kind.defaultValue);
        int[] far = laid.terminals()[1];
        if (Math.abs(far[0] - x0) + Math.abs(far[1] - y0) > 1) {
            // a part that spans more than one step (a gauge, a bulb, a fuse holder)
            if (BoardDesign.fits(laid)) {
                design.addPart(laid);
                select(laid);
                rebuild();
            }
            return true;
        }
        Part old = partOnEdge(x0, y0, far[0], far[1], 0);
        if (old != null) {
            design.removePart(old);
        }
        design.addPart(laid);
        select(laid);
        rebuild();
        return true;
    }

    /** Lays trace on the active layer along a straight run of points, keeping what's already there. */
    private void layTrace(int x0, int y0, int x1, int y1) {
        int dir = dirOf(x1 - x0, y1 - y0);
        if (dir < 0 || design.isPlane(layer)) {
            return;
        }
        int steps = Math.abs(x1 - x0) + Math.abs(y1 - y0);
        boolean laid = false;
        for (int s = 0; s < steps; s++) {
            int ax = x0 + BoardDesign.DX[dir] * s, ay = y0 + BoardDesign.DY[dir] * s;
            int bx = ax + BoardDesign.DX[dir], by = ay + BoardDesign.DY[dir];
            Part old = partOnEdge(ax, ay, bx, by, layer);
            if (old != null && old.kind() == Kind.WIRE) {
                continue;
            }
            if (old != null) {
                design.removePart(old);
            }
            design.addPart(new Part(Kind.WIRE, ax, ay, dir, Kind.WIRE.defaultValue, layer));
            laid = true;
        }
        if (laid) {
            select(null);
            rebuild();
        }
    }

    /**
     * The via key while dragging a trace: lays the trace so far, drops a via where it
     * stops, and carries on from there on the next layer.
     */
    private void viaHere() {
        int x1 = Math.max(0, Math.min(BoardDesign.WIDTH - 1, pointX(mouseX)));
        int y1 = Math.max(0, Math.min(BoardDesign.HEIGHT - 1, pointY(mouseY)));
        if (Math.abs(x1 - dragX) >= Math.abs(y1 - dragY)) {
            y1 = dragY;
        } else {
            x1 = dragX;
        }
        int next = nextSignalLayer();
        if (next == layer) {
            return;
        }
        layTrace(dragX, dragY, x1, y1);
        if (!holes[y1 * BoardDesign.WIDTH + x1]) {
            design.addPart(new Part(Kind.VIA, x1, y1, 0, 0));
        }
        layer = next;
        dragX = x1;
        dragY = y1;
        rebuild();
    }

    /**
     * A click that doesn't draw: flips an input pin, works a switch, button or pot, pokes
     * a part (a redstone relay, a failed part), or else selects the part to edit its value.
     */
    private void interact(double mx, double my, int x, int y) {
        Pin pin = design.pinAt(x, y);
        if (pin != null && pin.kind() == PinKind.IN && live()) {
            // an input pin in the preview: switch it between low and the supply
            long key = (long) x << 16 | y;
            if (!inputsHigh.remove(key)) {
                inputsHigh.add(key);
            }
            return;
        }
        Part p = partAt(mx, my);
        if (p == null && pin != null) {
            selectPin(pin); // to name it, or give a VCC pin a supply voltage of its own
            return;
        }
        if (p != null && p.kind().isControl() && live()) {
            work(p);
        } else if (p != null && live() && poke(p)) {
            return;
        }
        select(p);
    }

    /** Where the Move tool would put what it holds, in points from where it was picked up. */
    private int[] moveDelta(double mx, double my) {
        int x = Math.max(0, Math.min(BoardDesign.WIDTH - 1, pointX(mx)));
        int y = Math.max(0, Math.min(BoardDesign.HEIGHT - 1, pointY(my)));
        return new int[] {x - moveFromX, y - moveFromY};
    }

    /** The part moved by (dx, dy), or null if it would leave the board. */
    private static Part shifted(Part p, int dx, int dy) {
        Part q = new Part(p.kind(), p.x() + dx, p.y() + dy, p.dir(), p.value(), p.layer(), p.text());
        return BoardDesign.fits(q) ? q : null;
    }

    /** The Move tool lets go: the part or pin lands where the mouse is, if it fits there. */
    private void drop(double mx, double my) {
        int[] d = moveDelta(mx, my);
        Part part = movingPart;
        Pin pin = movingPin;
        movingPart = null;
        movingPin = null;
        moveFromX = moveFromY = -1;
        if (d[0] == 0 && d[1] == 0) {
            return;
        }
        if (part != null) {
            Part moved = shifted(part, d[0], d[1]);
            if (moved != null) {
                replacePart(part, moved); // same place in the list: hand controls keep their state
                select(moved);
                rebuild();
            }
        } else if (pin != null && design.movePin(pin, pin.x() + d[0], pin.y() + d[1])) {
            rebuild();
        }
    }

    /** Works a hand control in the live preview, as a hand would on the placed board. */
    private void work(Part p) {
        int index = design.parts().indexOf(p);
        double now = preview.control(index);
        switch (p.kind()) {
            case SWITCH, SLIDE_SWITCH -> preview.setControl(index, now >= 0.5 ? 0 : 1);
            case BUTTON, KEY -> {
                preview.setControl(index, 1);
                buttonsDown.put(index, animTime + (p.kind() == Kind.KEY ? 0.25 : 0.5));
            }
            case POT, VARCAP, COIL, COUPLER ->
                preview.setControl(index, now >= 0.95 ? 0 : Math.round((now + 0.1) * 10) / 10.0);
            default -> {}
        }
    }

    /**
     * A click on a part in the live preview that isn't a hand control: a redstone relay
     * stands in for the placed board's redstone signal; a failed part is swapped for a new
     * one (the preview restarts). Returns whether it did anything.
     */
    private boolean poke(Part p) {
        int index = design.parts().indexOf(p);
        if (index < 0) {
            return false;
        }
        if (previewMelted) {
            rebuild(); // try again from cold
            return true;
        }
        if (preview.partFailed(index)) {
            rebuild();
            return true;
        }
        if (p.kind() == Kind.REDSTONE_RELAY) {
            preview.setRedstone(!preview.redstone());
            return true;
        }
        return false;
    }

    private void erase(double mx, double my, int x, int y) {
        Part p = partAt(mx, my);
        if (p != null) {
            design.removePart(p);
            if (p.equals(selected)) {
                select(null);
            }
            rebuild();
            return;
        }
        Pin pin = design.pinAt(x, y);
        if (pin != null) {
            design.removePin(pin);
            rebuild();
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (inList(mx, my) && scrollY != 0) {
            listScroll = Math.max(0, Math.min(maxScroll(), listScroll - (int) Math.signum(scrollY) * 2));
            return true;
        }
        if (inGrid(mx, my) && scrollY != 0) {
            rotation = (rotation + (scrollY > 0 ? 1 : 3)) & 3;
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        boolean typing = getFocused() instanceof EditBox box && box.isFocused();
        if (!typing) {
            if (hasControlDown() && (key == GLFW.GLFW_KEY_Z || key == GLFW.GLFW_KEY_Y)) {
                if (key == GLFW.GLFW_KEY_Y || hasShiftDown()) {
                    step(redo, undo);
                } else {
                    step(undo, redo);
                }
                return true;
            }
            if (key == GLFW.GLFW_KEY_R) {
                rotation = (rotation + 1) & 3;
                return true;
            }
            if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_4 && key - GLFW.GLFW_KEY_1 < design.layers()) {
                pickLayer(key - GLFW.GLFW_KEY_1);
                return true;
            }
            if (key == GLFW.GLFW_KEY_V && design.layers() > 1) {
                if (dragX >= 0 && tool == Tool.WIRE) {
                    viaHere();
                } else {
                    layer = nextSignalLayer();
                }
                return true;
            }
            if ((key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_BACKSPACE) && selected != null) {
                design.removePart(selected);
                select(null);
                rebuild();
                return true;
            }
        }
        if (typing && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            setFocused(null);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    // ---- drawing ----------------------------------------------------------------------

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, FRAME_EDGE);
        g.fill(left, top, left + W, top + H, FRAME);
        int gx = left + GRID_X, gy = top + GRID_Y;
        g.fill(gx - 1, gy - 1, gx + GW + 1, gy + GH + 1, FRAME_EDGE);
        g.fill(gx, gy, gx + GW, gy + GH, PAPER);
        for (int i = 0; i <= BoardDesign.WIDTH; i++) {
            g.fill(gx + i * CELL, gy, gx + i * CELL + 1, gy + GH, PAPER_LINE);
        }
        for (int j = 0; j <= BoardDesign.HEIGHT; j++) {
            g.fill(gx, gy + j * CELL, gx + GW, gy + j * CELL + 1, PAPER_LINE);
        }
        g.fill(left + PANEL_X - 2, gy - 1, left + W - 3, gy + GH + 1, 0xFF2E2116);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        super.render(g, mouseX, mouseY, partialTick);
        g.drawString(font, Component.translatable("voltaic.drafting.supply"), left + GRID_X + 118, top + 6, DIM, false);
        g.drawString(font, "V", left + GRID_X + 189, top + 6, DIM, false);
        g.drawString(font, title, left + 4, top + 6, TEXT, false);

        drawCopperBeneath(g);
        // points
        for (int i = 0; i < BoardDesign.WIDTH; i++) {
            for (int j = 0; j < BoardDesign.HEIGHT; j++) {
                int net = displayNet(i, j);
                if (net >= 0) {
                    g.fill(sx(i) - 1, sy(j) - 1, sx(i) + 2, sy(j) + 2, netColor(net));
                } else {
                    g.fill(sx(i), sy(j), sx(i) + 1, sy(j) + 1, DOT);
                }
            }
        }
        List<Part> parts = design.parts();
        for (int i = 0; i < parts.size(); i++) {
            Part p = parts.get(i);
            if (p.kind() != Kind.WIRE || p.layer() == layer) {
                drawPart(g, p, i);
            }
        }
        for (Pin p : design.pins()) {
            drawPin(g, p);
        }
        highlightNet(g, mouseX, mouseY);
        if (selected != null) {
            int[] b = bounds(selected);
            g.renderOutline(b[0] - 1, b[1] - 1, b[2] - b[0] + 2, b[3] - b[1] + 2, 0xFFFFD040);
        }

        // hover and drag preview
        if (inGrid(mouseX, mouseY)) {
            int x = pointX(mouseX), y = pointY(mouseY);
            g.renderOutline(sx(x) - 3, sy(y) - 3, 7, 7, 0x80FFFFFF);
            if (moveFromX >= 0 && (movingPart != null || movingPin != null)) {
                int[] d = moveDelta(mouseX, mouseY);
                Part moved = movingPart == null ? null : shifted(movingPart, d[0], d[1]);
                g.pose().pushPose();
                g.pose().translate(d[0] * CELL, d[1] * CELL, 0);
                if (moved != null) {
                    drawPart(g, movingPart, design.parts().indexOf(movingPart));
                } else if (movingPin != null) {
                    drawPin(g, movingPin);
                }
                g.pose().popPose();
            } else if (dragX >= 0) {
                int x1 = x, y1 = y;
                if (Math.abs(x1 - dragX) >= Math.abs(y1 - dragY)) {
                    y1 = dragY;
                } else {
                    x1 = dragX;
                }
                if (tool == Tool.JUMPER && (x1 != dragX || y1 != dragY)) {
                    int d = dirOf(x1 - dragX, y1 - dragY);
                    int span = Math.max(2, Math.min(5, Math.abs(x1 - dragX) + Math.abs(y1 - dragY)));
                    x1 = dragX + BoardDesign.DX[d] * span;
                    y1 = dragY + BoardDesign.DY[d] * span;
                } else if (tool != Tool.WIRE && tool.kind != null && (x1 != dragX || y1 != dragY)) {
                    int d = dirOf(x1 - dragX, y1 - dragY);
                    int[][] ends = new Part(tool.kind, dragX, dragY, d, tool.kind.defaultValue).terminals();
                    x1 = ends[ends.length - 1][0];
                    y1 = ends[ends.length - 1][1];
                }
                line(g, sx(dragX), sy(dragY), sx(x1), sy(y1), 0x90FFFFFF, 1);
            } else if (tool.kind != null && placedByClick(tool.kind)) {
                Part ghost = new Part(tool.kind, x, y, rotation, 0);
                if (BoardDesign.fits(ghost)) {
                    for (int[] t : ghost.terminals()) {
                        line(g, sx(x), sy(y), sx(t[0]), sy(t[1]), 0x60FFFFFF, 1);
                    }
                }
            }
        }
        renderNote(g);
        renderList(g, mouseX, mouseY);
        renderChips(g, mouseX, mouseY);
        renderPanel(g, mouseX, mouseY);
        chipTooltip(g, mouseX, mouseY);
    }

    /**
     * The copper not on the active layer, dimmed beneath it (bottom first), and the
     * active layer's plane if it is one: solid copper with a clearance ring round each
     * hole not tied to it.
     */
    private void drawCopperBeneath(GuiGraphics g) {
        if (design.layers() == 1) {
            return;
        }
        for (int l = design.layers() - 1; l >= 0; l--) {
            if (l == layer || solo || design.isPlane(l)) {
                continue;
            }
            int col = faded(layerColor(l), 0x70);
            for (Part p : design.parts()) {
                if (p.kind() == Kind.WIRE && p.layer() == l) {
                    int[][] t = p.terminals();
                    line(g, sx(t[0][0]), sy(t[0][1]), sx(t[1][0]), sy(t[1][1]), col, 2);
                }
            }
        }
        if (design.isPlane(layer)) {
            int gx = left + GRID_X, gy = top + GRID_Y;
            g.fill(gx, gy, gx + GW, gy + GH, faded(layerColor(layer), 0x48));
            boolean[] tied = new boolean[holes.length];
            for (Part p : design.parts()) {
                if (p.kind() == Kind.TIE && p.layer() == layer) {
                    tied[p.y() * BoardDesign.WIDTH + p.x()] = true;
                }
            }
            for (int k = 0; k < holes.length; k++) {
                if (holes[k] && !tied[k]) {
                    int x = sx(k % BoardDesign.WIDTH), y = sy(k / BoardDesign.WIDTH);
                    g.fill(x - 3, y - 3, x + 4, y + 4, PAPER);
                }
            }
        }
    }

    /** The net shown at a point: the active layer's, else the first signal layer's with copper there. */
    private int displayNet(int x, int y) {
        if (preview == null) {
            return -1;
        }
        if (!design.isPlane(layer)) {
            int net = preview.netAt(layer, x, y);
            if (net >= 0) {
                return net;
            }
        }
        for (int l = 0; l < design.layers(); l++) {
            int net = design.isPlane(l) ? -1 : preview.netAt(l, x, y);
            if (net >= 0) {
                return net;
            }
        }
        return -1;
    }

    /** The net under the mouse on the active layer (its plane, if it is one), else as shown. */
    private int hoverNet(int x, int y) {
        if (preview == null) {
            return -1;
        }
        int net = preview.netAt(layer, x, y);
        return net >= 0 ? net : displayNet(x, y);
    }

    /** On a layered board, rings every point on every layer that's joined to the one under the mouse. */
    private void highlightNet(GuiGraphics g, int mx, int my) {
        if (design.layers() == 1 || preview == null || !inGrid(mx, my) || dragX >= 0 || moveFromX >= 0) {
            return;
        }
        int net = hoverNet(pointX(mx), pointY(my));
        if (net < 0) {
            return;
        }
        for (int i = 0; i < BoardDesign.WIDTH; i++) {
            for (int j = 0; j < BoardDesign.HEIGHT; j++) {
                for (int l = 0; l < design.layers(); l++) {
                    if (!design.isPlane(l) && preview.netAt(l, i, j) == net) {
                        g.renderOutline(sx(i) - 3, sy(j) - 3, 7, 7, 0x70FFFFFF);
                        break;
                    }
                }
            }
        }
    }

    private void renderPanel(GuiGraphics g, int mouseX, int mouseY) {
        int x = left + PANEL_X, y = top + GRID_Y + 2;
        // status
        if (simError != null) {
            g.drawString(font, Component.translatable("voltaic.drafting.sim_error"), x, y, BAD, false);
        } else if (design.parts().isEmpty() && design.pins().isEmpty()) {
            g.drawWordWrap(font, Component.translatable("voltaic.drafting.hint"), x, y, PANEL_W, DIM);
        } else if (preview != null && !preview.problems().isEmpty()) {
            // only the first problem fits above the pin list; the rest follow once it's fixed
            Board.Problem first = preview.problems().get(0);
            Component text = Component.translatable("voltaic.board.problem." + first.name().toLowerCase(Locale.ROOT));
            g.drawWordWrap(font, text, x, y, PANEL_W, BAD);
            int more = preview.problems().size() - 1;
            if (more > 0) {
                g.drawString(font, Component.translatable("voltaic.drafting.more", more), x, y + font.split(text, PANEL_W).size() * 9, BAD, false);
            }
        } else if (previewMelted) {
            g.drawWordWrap(font, Component.translatable("voltaic.drafting.melted_status"), x, y, PANEL_W, BAD);
        } else {
            boolean slow = realtime < 0.95;
            g.drawString(font, slow ? Component.translatable("voltaic.drafting.slow",
                    String.format(Locale.ROOT, "%.0f", realtime * 100))
                : Component.translatable("voltaic.drafting.live"), x, y, slow ? 0xFFE0C040 : GOOD, false);
            double i = preview.supplyCurrent();
            g.drawString(font, Units.si(i, "A") + "  " + Units.si(i * design.supplyVoltage(), "W"), x, y + 12, TEXT, false);
            Copper.Segment hot = preview.copper() == null ? null : preview.copper().hottest();
            if (hot != null && hot.temperature() >= 40) {
                g.drawString(font, Component.translatable("voltaic.drafting.copper_temp",
                        String.format(Locale.ROOT, "%.0f", hot.temperature())), x, y + 24,
                    hot.temperature() >= Copper.SCORCHING ? BAD : 0xFFE0A040, false);
            }
        }

        // pins
        int py = top + GRID_Y + 52;
        g.drawString(font, Component.translatable("voltaic.drafting.pins"), x, py - 11, DIM, false);
        // the signal pins, as many as fit; click an input pin on the board to switch it
        int rows = 0, signals = 0;
        for (int i = 0; i < design.pins().size(); i++) {
            Pin pin = design.pins().get(i);
            if (pin.kind() != PinKind.IN && pin.kind() != PinKind.OUT) {
                continue;
            }
            signals++;
            if (rows == 4) {
                continue;
            }
            int row = py + rows++ * 12 + 2;
            g.drawString(font, font.plainSubstrByWidth(pin.name().isEmpty() ? pin.label() : pin.name(), 38), x, row, TEXT, false);
            if (pin.kind() == PinKind.IN) {
                g.drawString(font, inputHigh(pin) ? "HIGH" : "LOW", x + 40, row, inputHigh(pin) ? GOOD : DIM, false);
            } else if (live()) {
                g.drawString(font, Units.si(preview.pinVoltage(i), "V"), x + 40, row, 0xFFFFC060, false);
            }
        }
        if (signals > rows) {
            g.drawString(font, Component.translatable("voltaic.drafting.more", signals - rows), x, py + rows * 12 + 2, DIM, false);
        } else if (signals == 0) {
            g.drawString(font, "-", x, py + 2, DIM, false);
        }

        // selected part
        int sy = top + GRID_Y + 110;
        if (selectedPin != null && design.pinAt(selectedPin.x(), selectedPin.y()) != null) {
            Pin pin = design.pinAt(selectedPin.x(), selectedPin.y());
            g.drawString(font, Component.translatable("voltaic.drafting.pin_name", pin.label()), x, sy, TEXT, false);
            if (pin.kind() == PinKind.VCC) {
                g.drawString(font, "V", x + 100, top + GRID_Y + 124, DIM, false);
            }
        }
        if (selected != null) {
            g.drawString(font, Component.translatable(labelKeyOf(selected.kind())),
                x, sy, TEXT, false);
            if (selected.kind().hasValue()) {
                g.drawString(font, PartSymbols.valueNote(selected), x + 60, top + GRID_Y + 124, DIM, false);
            }
            int index = design.parts().indexOf(selected);
            if (live() && index >= 0) {
                g.drawString(font, Units.si(Math.abs(preview.partCurrent(index)), "A"), x, top + GRID_Y + 138, 0xFFFFE070, false);
            }
        }

        // cost
        StringBuilder bom = new StringBuilder();
        for (var e : CircuitCardItem.billOfMaterials(design).entrySet()) {
            bom.append(bom.isEmpty() ? "" : "  ").append(e.getValue()).append(' ').append(e.getKey().code);
        }
        int cy = top + GRID_Y + 156;
        if (design.layers() > 1) {
            // what the copper takes to make: layers, plated holes, vias
            int count = 0;
            for (boolean h : holes) {
                count += h ? 1 : 0;
            }
            Component fab = Component.translatable("voltaic.drafting.fab", design.layers(), count,
                design.partCount(Kind.VIA) + design.partCount(Kind.TIE));
            cy = top + GRID_Y + 150;
            g.drawWordWrap(font, fab, x, cy, PANEL_W, 0xFFB8C4D0);
            cy += font.split(fab, PANEL_W).size() * 9 + 1;
        }
        Component cost = creative ? Component.translatable("voltaic.drafting.cost_creative")
            : Component.translatable("voltaic.drafting.cost", design.layers());
        g.drawWordWrap(font, cost, x, cy, PANEL_W, DIM);
        cy += font.split(cost, PANEL_W).size() * 9;
        g.drawWordWrap(font, Component.literal(bom.isEmpty() ? "-" : bom.toString()), x, cy, PANEL_W, DIM);

        // hover readout
        if (inGrid(mouseX, mouseY)) {
            String text = null;
            Part p = partAt(mouseX, mouseY);
            if (p == null || p.kind() == Kind.WIRE) {
                Part owner = leadOwner(pointX(mouseX), pointY(mouseY));
                p = owner != null ? owner : p;
            }
            int index = p == null ? -1 : design.parts().indexOf(p);
            if (p != null && p.kind() != Kind.WIRE) {
                text = PartSymbols.describe(p, index, live() ? preview : null, labelKeyOf(p.kind()));
                String lead = leadUnder(p, pointX(mouseX), pointY(mouseY));
                if (lead != null) {
                    text += " [" + lead + "]";
                }
            } else if (live()) {
                int net = hoverNet(pointX(mouseX), pointY(mouseY));
                if (net >= 0) {
                    text = Units.si(preview.netVoltage(net), "V");
                    Copper c = preview.copper();
                    if (p != null && p.kind() == Kind.WIRE && c != null && !Double.isNaN(c.partCurrent(index))) {
                        // the trace as metal: the current in it and how hot that makes it
                        text += "  " + Units.si(c.partCurrent(index), "A")
                            + String.format(Locale.ROOT, "  %.0f \u00b0C", c.partTemperature(index));
                    }
                }
            }
            if (text != null) {
                g.renderTooltip(font, Component.literal(text), mouseX, mouseY);
            }
        }
    }

    /** A part with three or more leads that has one at grid point (x, y). */
    @Nullable
    private Part leadOwner(int x, int y) {
        for (Part p : design.parts()) {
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
        String[] names = p.kind().leadNames();
        int[][] t = p.terminals();
        for (int i = 0; i < t.length && i < names.length; i++) {
            if (t[i][0] == x && t[i][1] == y && names[i] != null) {
                return names[i];
            }
        }
        return null;
    }

    private int netColor(int net) {
        if (!live()) {
            return UNSOLVED;
        }
        double f = preview.netVoltage(net) / Math.max(1, design.supplyVoltage());
        f = Math.max(-1, Math.min(1, f));
        int gray = 0x8A;
        if (f >= 0) {
            return argb(lerp(gray, 0x30, f), lerp(gray, 0xF0, f), lerp(gray, 0x50, f));
        }
        return argb(lerp(gray, 0xF0, -f), lerp(gray, 0x40, -f), lerp(gray, 0x40, -f));
    }

    private int pointColor(int x, int y) {
        return pointColor(0, x, y);
    }

    private int pointColor(int l, int x, int y) {
        int net = preview == null ? -1 : preview.netAt(l, x, y);
        return net < 0 ? UNSOLVED : netColor(net);
    }

    /** Copper glows from dull orange when warm towards yellow-white near melting. */
    private static int heatColor(double t) {
        double f = Math.max(0, Math.min(1, (t - 60) / (Copper.MELTING - 60)));
        return 0xC0000000 | 0xFF << 16 | lerp(0x60, 0xF0, Math.sqrt(f)) << 8 | lerp(0x10, 0xC0, f * f);
    }

    /** A trace's heat in the live preview: a glow once it's warm, a charred gap once it melted. */
    private void drawCopperHeat(GuiGraphics g, int index, int ax, int ay, int bx, int by) {
        Copper c = live() ? preview.copper() : null;
        if (c == null) {
            return;
        }
        if (c.partBurnt(index)) {
            int cx = (ax + bx) / 2, cy = (ay + by) / 2;
            g.fill(cx - 2, cy - 2, cx + 3, cy + 3, 0xFF201810);
            g.fill(cx - 2, cy, cx + 3, cy + 1, BAD);
            g.fill(cx, cy - 2, cx + 1, cy + 3, BAD);
            return;
        }
        double t = c.partTemperature(index);
        if (t > 60) {
            line(g, ax, ay, bx, by, heatColor(t), 2);
        }
    }

    private static int lerp(int a, int b, double f) {
        return (int) Math.round(a + (b - a) * f);
    }

    private static int argb(int r, int g, int b) {
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** An axis-aligned line, {@code w} pixels thick. */
    private static void line(GuiGraphics g, int x0, int y0, int x1, int y1, int color, int w) {
        int lo = -(w - 1) / 2, hi = w / 2 + 1;
        if (y0 == y1) {
            g.fill(Math.min(x0, x1), y0 + lo, Math.max(x0, x1) + 1, y0 + hi, color);
        } else {
            g.fill(x0 + lo, Math.min(y0, y1), x0 + hi, Math.max(y0, y1) + 1, color);
        }
    }

    /** Screen bounds of a part: x0, y0, x1, y1. */
    private int[] bounds(Part p) {
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE;
        List<int[]> pts = new ArrayList<>(List.of(p.terminals()));
        pts.add(new int[] {p.x(), p.y()});
        for (int[] t : pts) {
            x0 = Math.min(x0, sx(t[0]));
            y0 = Math.min(y0, sy(t[1]));
            x1 = Math.max(x1, sx(t[0]));
            y1 = Math.max(y1, sy(t[1]));
        }
        return new int[] {x0, y0, x1, y1};
    }

    /** Kinds this screen draws itself; the rest are drawn by {@link PartSymbols}. */
    private static final java.util.Set<Kind> DRAWN_HERE = java.util.EnumSet.of(Kind.WIRE, Kind.JUMPER, Kind.RESISTOR,
        Kind.CAPACITOR, Kind.INDUCTOR, Kind.DIODE, Kind.NMOS, Kind.PMOS, Kind.VIA, Kind.SWITCH, Kind.BUTTON, Kind.POT);

    private void drawPart(GuiGraphics g, Part p, int index) {
        if (PartSymbols.draw(g, p, index, live() ? preview : null, left + GRID_X, top + GRID_Y, CELL,
            this::pointColor, animTime)) {
            return;
        }
        int[][] t = p.terminals();
        if (p.kind().isTransistor()) {
            drawTransistor(g, p, t, index);
            return;
        }
        if (p.kind() == Kind.VIA) {
            g.renderOutline(sx(p.x()) - 2, sy(p.y()) - 2, 5, 5, 0xFFC8CED6);
            return;
        }
        if (p.kind() == Kind.TIE) {
            // a plated hole with four spokes out to its plane (bright when the plane is shown)
            int x = sx(p.x()), y = sy(p.y());
            int col = p.layer() == layer ? layerColor(p.layer()) : faded(layerColor(p.layer()), 0x90);
            line(g, x - 5, y, x - 3, y, col, 1);
            line(g, x + 3, y, x + 5, y, col, 1);
            line(g, x, y - 5, x, y - 3, col, 1);
            line(g, x, y + 3, x, y + 5, col, 1);
            g.renderOutline(x - 2, y - 2, 5, 5, 0xFFC8CED6);
            return;
        }
        if (p.kind() == Kind.POT) {
            drawPot(g, p, t, index);
            return;
        }
        if (!DRAWN_HERE.contains(p.kind())) {
            PartSymbols.drawGeneric(g, p, left + GRID_X, top + GRID_Y, CELL);
            return;
        }
        int ax = sx(t[0][0]), ay = sy(t[0][1]), bx = sx(t[1][0]), by = sy(t[1][1]);
        int ca = pointColor(t[0][0], t[0][1]), cb = pointColor(t[1][0], t[1][1]);
        int ux = Integer.signum(bx - ax), uy = Integer.signum(by - ay);
        int cx = (ax + bx) / 2, cy = (ay + by) / 2;
        switch (p.kind()) {
            case WIRE -> {
                if (design.layers() > 1) {
                    // the layer's colour, with the net's voltage tint down the middle
                    line(g, ax, ay, bx, by, layerColor(p.layer()), 3);
                    line(g, ax, ay, bx, by, pointColor(p.layer(), t[0][0], t[0][1]), 1);
                } else {
                    line(g, ax, ay, bx, by, ca, 2);
                }
                drawCopperHeat(g, index, ax, ay, bx, by);
            }
            case JUMPER -> {
                // a wire link standing off the board: drawn beside the points it hops over
                int ox = uy != 0 ? 3 : 0, oy = ux != 0 ? -3 : 0;
                line(g, ax, ay, ax + ox, ay + oy, ca, 1);
                line(g, bx, by, bx + ox, by + oy, cb, 1);
                line(g, ax + ox, ay + oy, bx + ox, by + oy, 0xFFD8C8A0, 1);
                g.fill(ax - 1, ay - 1, ax + 2, ay + 2, ca);
                g.fill(bx - 1, by - 1, bx + 2, by + 2, cb);
            }
            case RESISTOR -> {
                line(g, ax, ay, cx - 3 * ux, cy - 3 * uy, ca, 1);
                line(g, cx + 3 * ux, cy + 3 * uy, bx, by, cb, 1);
                g.fill(Math.min(cx - 3 * ux - uy * 2, cx + 3 * ux + uy * 2), Math.min(cy - 3 * uy - ux * 2, cy + 3 * uy + ux * 2),
                    Math.max(cx - 3 * ux - uy * 2, cx + 3 * ux + uy * 2) + 1, Math.max(cy - 3 * uy - ux * 2, cy + 3 * uy + ux * 2) + 1,
                    0xFFC8A060);
            }
            case CAPACITOR -> {
                line(g, ax, ay, cx - ux, cy - uy, ca, 1);
                line(g, cx + ux, cy + uy, bx, by, cb, 1);
                plate(g, cx - ux, cy - uy, ux, uy, 4, 0xFFD0D8E0);
                plate(g, cx + ux, cy + uy, ux, uy, 4, 0xFFD0D8E0);
            }
            case INDUCTOR -> {
                line(g, ax, ay, cx - 4 * ux, cy - 4 * uy, ca, 1);
                line(g, cx + 4 * ux, cy + 4 * uy, bx, by, cb, 1);
                for (int k = -1; k <= 1; k++) {
                    int hx = cx + 3 * k * ux, hy = cy + 3 * k * uy;
                    g.fill(hx - 1, hy - 1, hx + 2, hy + 2, 0xFFE09040);
                }
            }
            case DIODE -> {
                line(g, ax, ay, cx - 3 * ux, cy - 3 * uy, ca, 1);
                line(g, cx + 3 * ux, cy + 3 * uy, bx, by, cb, 1);
                for (int k = 0; k < 4; k++) {
                    plate(g, cx + (k - 3) * ux, cy + (k - 3) * uy, ux, uy, 3 - k, 0xFFE8E8E8);
                }
                plate(g, cx + 2 * ux, cy + 2 * uy, ux, uy, 3, 0xFFE8E8E8);
            }
            case SWITCH, BUTTON -> {
                boolean closed = live() && preview.control(index) >= 0.5;
                line(g, ax, ay, cx - 3 * ux, cy - 3 * uy, ca, 1);
                line(g, cx + 3 * ux, cy + 3 * uy, bx, by, cb, 1);
                g.fill(cx - 3 * ux - 1, cy - 3 * uy - 1, cx - 3 * ux + 2, cy - 3 * uy + 2, ca);
                g.fill(cx + 3 * ux - 1, cy + 3 * uy - 1, cx + 3 * ux + 2, cy + 3 * uy + 2, cb);
                int blade = 0xFFE8E8E8;
                if (p.kind() == Kind.SWITCH) {
                    // the blade from the first contact, flat when closed, tipped up when open
                    int ex = cx + 3 * ux, ey = cy + 3 * uy;
                    if (!closed) {
                        if (ux != 0) {
                            ey -= 3;
                        } else {
                            ex += 3;
                        }
                    }
                    for (int k = 0; k <= 6; k++) {
                        int px = cx - 3 * ux + (ex - (cx - 3 * ux)) * k / 6, py = cy - 3 * uy + (ey - (cy - 3 * uy)) * k / 6;
                        g.fill(px, py, px + 1, py + 1, blade);
                    }
                } else {
                    // a push button: a bar above the gap on a plunger, pressed onto the contacts when held
                    int off = closed ? 1 : 3;
                    plate(g, cx - (ux != 0 ? 0 : off), cy - (uy != 0 ? 0 : off), uy, ux, 4, blade);
                    line(g, cx - (ux != 0 ? 0 : off), cy - (uy != 0 ? 0 : off), cx - (ux != 0 ? 0 : off + 3),
                        cy - (uy != 0 ? 0 : off + 3), blade, 1);
                }
            }
            default -> {}
        }
        if (p.kind().hasValue() || p.kind() == Kind.SWITCH || p.kind() == Kind.BUTTON) {
            dots(g, ax, ay, bx, by, index);
        }
    }

    /** A potentiometer: a resistor along its ends, with the wiper's arrow pointing in at the middle point. */
    private void drawPot(GuiGraphics g, Part p, int[][] t, int index) {
        int ax = sx(t[0][0]), ay = sy(t[0][1]), wx = sx(t[1][0]), wy = sy(t[1][1]), bx = sx(t[2][0]), by = sy(t[2][1]);
        int ux = Integer.signum(bx - ax), uy = Integer.signum(by - ay);
        line(g, ax, ay, wx - 5 * ux, wy - 5 * uy, pointColor(t[0][0], t[0][1]), 1);
        line(g, wx + 5 * ux, wy + 5 * uy, bx, by, pointColor(t[2][0], t[2][1]), 1);
        g.fill(Math.min(wx - 5 * ux - uy * 2, wx + 5 * ux + uy * 2), Math.min(wy - 5 * uy - ux * 2, wy + 5 * uy + ux * 2),
            Math.max(wx - 5 * ux - uy * 2, wx + 5 * ux + uy * 2) + 1, Math.max(wy - 5 * uy - ux * 2, wy + 5 * uy + ux * 2) + 1,
            0xFFC8A060);
        // the wiper: where it stands along the track, an arrow onto it from the side
        double f = live() ? preview.control(index) : 0.5;
        int px = (int) Math.round(wx + (f - 0.5) * 8 * ux), py = (int) Math.round(wy + (f - 0.5) * 8 * uy);
        int sx = uy != 0 ? 1 : 0, sy = ux != 0 ? -1 : 0;
        line(g, px + sx * 3, py + sy * 3, px + sx * 6, py + sy * 6, 0xFFE8E8E8, 1);
        g.fill(px + sx * 3 - 1, py + sy * 3 - 1, px + sx * 3 + 2, py + sy * 3 + 2, 0xFFE8E8E8);
        g.fill(wx - 1, wy - 1, wx + 2, wy + 2, pointColor(t[1][0], t[1][1]));
        dots(g, ax, ay, wx, wy, index);
    }

    /** A bar across the line direction (ux, uy), {@code half} pixels each side of (x, y). */
    private static void plate(GuiGraphics g, int x, int y, int ux, int uy, int half, int color) {
        if (ux != 0) {
            g.fill(x, y - half, x + 1, y + half + 1, color);
        } else {
            g.fill(x - half, y, x + half + 1, y + 1, color);
        }
    }

    private void drawTransistor(GuiGraphics g, Part p, int[][] t, int index) {
        int px = sx(p.x()), py = sy(p.y());
        int gx = sx(t[0][0]), gy = sy(t[0][1]);
        int ux = Integer.signum(gx - px), uy = Integer.signum(gy - py);
        // drain and source leads meet at the channel, a bar beside the body
        line(g, sx(t[1][0]), sy(t[1][1]), px, py, pointColor(t[1][0], t[1][1]), 1);
        line(g, sx(t[2][0]), sy(t[2][1]), px, py, pointColor(t[2][0], t[2][1]), 1);
        // gate lead stops short, then the gate plate
        int gc = pointColor(t[0][0], t[0][1]);
        line(g, gx, gy, px + 4 * ux, py + 4 * uy, gc, 1);
        plate(g, px + 3 * ux, py + 3 * uy, ux, uy, 4, gc);
        boolean n = p.kind() == Kind.NMOS;
        g.fill(px - 1, py - 1, px + 2, py + 2, n ? 0xFF60A0F0 : 0xFFF0A050);
        if (!n) {
            g.fill(px + 5 * ux - (uy != 0 ? 1 : 0), py + 5 * uy - (ux != 0 ? 1 : 0),
                px + 5 * ux + 1, py + 5 * uy + 1, 0xFFFFFFFF); // the bubble of a P-channel gate
        }
        dots(g, sx(t[1][0]), sy(t[1][1]), sx(t[2][0]), sy(t[2][1]), index, px, py);
    }

    private void dots(GuiGraphics g, int ax, int ay, int bx, int by, int index) {
        dots(g, ax, ay, bx, by, index, (ax + bx) / 2, (ay + by) / 2);
    }

    /**
     * Current dots crawling from (ax, ay) through (mx, my) to (bx, by): faster for more
     * current, backwards for negative current.
     */
    private void dots(GuiGraphics g, int ax, int ay, int bx, int by, int index, int mx, int my) {
        if (!live()) {
            return;
        }
        double i = preview.partCurrent(index);
        double a = Math.abs(i);
        if (!(a > 1e-6)) {
            return;
        }
        double speed = Math.max(0.15, Math.min(2.0, Math.log10(a / 1e-6) / 3)) * Math.signum(i);
        double l1 = Math.abs(mx - ax) + Math.abs(my - ay), l2 = Math.abs(bx - mx) + Math.abs(by - my);
        double total = l1 + l2;
        for (int k = 0; k < 2; k++) {
            double f = ((animTime * speed + k * 0.5) % 1 + 1) % 1;
            double d = f * total;
            int x, y;
            if (d <= l1) {
                double s = l1 == 0 ? 0 : d / l1;
                x = (int) Math.round(ax + (mx - ax) * s);
                y = (int) Math.round(ay + (my - ay) * s);
            } else {
                double s = (d - l1) / l2;
                x = (int) Math.round(mx + (bx - mx) * s);
                y = (int) Math.round(my + (by - my) * s);
            }
            g.fill(x - 1, y - 1, x + 1, y + 1, 0xFFFFE040);
        }
    }

    private void drawPin(GuiGraphics g, Pin p) {
        int x = sx(p.x()), y = sy(p.y());
        String label;
        int bg;
        switch (p.kind()) {
            case VCC -> {
                label = p.index() > 1 ? "+" + p.index() : "+";
                bg = 0xFFB03020;
            }
            case GND -> {
                label = p.index() > 1 ? "G" + p.index() : "G";
                bg = 0xFF303030;
            }
            case IN -> {
                label = "I" + p.index();
                bg = live() && inputHigh(p) ? 0xFF40A0F0 : 0xFF2060A0;
            }
            default -> {
                label = "O" + p.index();
                bg = 0xFFA07020;
            }
        }
        g.fill(x - 5, y - 4, x + 6, y + 5, 0xFF000000);
        g.fill(x - 4, y - 3, x + 5, y + 4, bg);
        g.pose().pushPose();
        g.pose().translate(x - font.width(label) * 0.25f + 0.5f, y - 1.5f, 0);
        g.pose().scale(0.5f, 0.5f, 1);
        g.drawString(font, label, 0, 0, 0xFFFFFFFF, false);
        g.pose().popPose();
    }
}
