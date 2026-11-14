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
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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
    private static final int W = 384;
    private static final int H = 228;
    private static final int CELL = 12;
    private static final int GRID_X = 72;
    private static final int GRID_Y = 20;
    private static final int GW = BoardDesign.WIDTH * CELL;
    private static final int GH = BoardDesign.HEIGHT * CELL;
    private static final int PANEL_X = GRID_X + GW + 6;
    private static final int PANEL_W = W - PANEL_X - 4;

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

    enum Tool {
        WIRE(Kind.WIRE, null), RESISTOR(Kind.RESISTOR, null), CAPACITOR(Kind.CAPACITOR, null),
        INDUCTOR(Kind.INDUCTOR, null), DIODE(Kind.DIODE, null), NMOS(Kind.NMOS, null), PMOS(Kind.PMOS, null),
        JUMPER(Kind.JUMPER, null), SWITCH(Kind.SWITCH, null), BUTTON(Kind.BUTTON, null), POT(Kind.POT, null),
        VCC(null, PinKind.VCC), GND(null, PinKind.GND), INPUT(null, PinKind.IN), OUTPUT(null, PinKind.OUT),
        ERASE(null, null);

        final Kind kind;
        final PinKind pin;

        Tool(Kind kind, PinKind pin) {
            this.kind = kind;
            this.pin = pin;
        }
    }

    private final BlockPos pos;
    private final boolean creative;
    private BoardDesign design;
    private String savedText;
    private Tool tool = Tool.WIRE;
    private int pinIndex = 1;
    private int rotation;
    private int dragX = -1;
    private int dragY = -1;
    private Part selected;
    private Board preview;
    private final boolean[] inputHigh = new boolean[BoardDesign.SIGNAL_PORTS + 1];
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
    private final List<Button> toolButtons = new ArrayList<>();
    private final Button[] inputButtons = new Button[BoardDesign.SIGNAL_PORTS + 1];
    private boolean settingValue;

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
        rebuild();
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        toolButtons.clear();

        // the name box starts right after the title (which differs in length between the
        // two tables) and shows "Name" as a hint instead of a label that the title overlapped
        int nameX = 4 + font.width(title) + 6;
        int nameEnd = GRID_X + 124;
        nameBox = new EditBox(font, left + nameX, top + 4, Math.max(40, nameEnd - nameX), 12,
            Component.translatable("voltaic.drafting.name"));
        nameBox.setHint(Component.translatable("voltaic.drafting.name").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        nameBox.setMaxLength(32);
        nameBox.setValue(design.name());
        nameBox.setResponder(s -> design.setName(s));
        addRenderableWidget(nameBox);

        supplyBox = new EditBox(font, left + GRID_X + 168, top + 4, 30, 12, Component.translatable("voltaic.drafting.supply"));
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

        Tool[] tools = Tool.values();
        for (int i = 0; i < tools.length; i++) {
            Tool t = tools[i];
            Button b = Button.builder(Component.empty(), btn -> pickTool(t))
                .bounds(left + 4, top + GRID_Y + i * 12, 64, 11).build();
            toolButtons.add(addRenderableWidget(b));
        }

        int py = top + GRID_Y + 52;
        for (int k = 1; k <= BoardDesign.SIGNAL_PORTS; k++) {
            int port = k;
            inputButtons[k] = addRenderableWidget(Button.builder(Component.empty(), btn -> {
                inputHigh[port] = !inputHigh[port];
                updateLabels();
            }).bounds(left + PANEL_X + PANEL_W - 34, py + (k - 1) * 12, 34, 11).build());
        }

        valueBox = new EditBox(font, left + PANEL_X, top + GRID_Y + 122, 56, 12, Component.translatable("voltaic.drafting.value"));
        valueBox.setMaxLength(10);
        valueBox.setResponder(this::applyValue);
        addRenderableWidget(valueBox);

        int by = top + H - 20;
        addRenderableWidget(Button.builder(Component.translatable(creative ? "voltaic.drafting.print" : "voltaic.drafting.plot"),
                b -> send(true))
            .bounds(left + GRID_X, by, 60, 16).build());
        addRenderableWidget(Button.builder(Component.translatable("voltaic.drafting.clear"), b -> clear())
            .bounds(left + GRID_X + 64, by, 60, 16).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
            .bounds(left + W - 64, by, 60, 16).build());
        select(selected);
        updateLabels();
    }

    // ---- editing --------------------------------------------------------------------

    private void pickTool(Tool t) {
        if (t == tool && t.pin != null && t.pin != PinKind.VCC && t.pin != PinKind.GND) {
            pinIndex = pinIndex % BoardDesign.SIGNAL_PORTS + 1;
        } else if (t != tool && (t == Tool.INPUT || t == Tool.OUTPUT) && design.portKind(pinIndex) != null) {
            // a fresh pick starts on the first unused signal pin, so a new pin never
            // silently replaces one already on the board; clicking again still cycles
            for (int k = 1; k <= BoardDesign.SIGNAL_PORTS; k++) {
                if (design.portKind(k) == null) {
                    pinIndex = k;
                    break;
                }
            }
        }
        tool = t;
        updateLabels();
    }

    private void updateLabels() {
        Tool[] tools = Tool.values();
        for (int i = 0; i < tools.length; i++) {
            Tool t = tools[i];
            Component name = Component.translatable("voltaic.drafting.tool." + t.name().toLowerCase(Locale.ROOT));
            if (t == Tool.INPUT || t == Tool.OUTPUT) {
                name = name.copy().append(" " + pinIndex);
            }
            toolButtons.get(i).setMessage(t == tool ? Component.literal("> ").append(name) : name);
        }
        for (int k = 1; k <= BoardDesign.SIGNAL_PORTS; k++) {
            boolean isIn = design.portKind(k) == PinKind.IN;
            inputButtons[k].visible = isIn;
            inputButtons[k].setMessage(Component.literal(inputHigh[k] ? "HIGH" : "LOW"));
        }
    }

    /** The design changed: rebuild the live circuit. */
    private void rebuild() {
        try {
            preview = new Board(design);
            simError = null;
        } catch (RuntimeException e) {
            preview = null;
            simError = e.getMessage();
        }
        if (inputButtons[1] != null) {
            updateLabels();
        }
    }

    private void select(Part p) {
        selected = p;
        if (valueBox == null) {
            return;
        }
        settingValue = true;
        valueBox.visible = p != null && p.kind().hasValue();
        if (valueBox.visible) {
            valueBox.setValue(BoardDesign.formatValue(p.value()));
        }
        settingValue = false;
    }

    private void applyValue(String text) {
        if (settingValue || selected == null || !selected.kind().hasValue()) {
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
        Part next = new Part(selected.kind(), selected.x(), selected.y(), selected.dir(), v);
        replacePart(selected, next);
        selected = next;
        rebuild();
    }

    private void replacePart(Part old, Part next) {
        List<Part> parts = new ArrayList<>(design.parts());
        int i = parts.indexOf(old);
        BoardDesign d = new BoardDesign();
        d.setName(design.name());
        d.setSupplyVoltage(design.supplyVoltage());
        for (int j = 0; j < parts.size(); j++) {
            d.addPart(j == i ? next : parts.get(j));
        }
        for (Pin p : design.pins()) {
            d.addPin(p);
        }
        design = d;
    }

    private void clear() {
        BoardDesign d = new BoardDesign();
        d.setName(design.name());
        d.setSupplyVoltage(design.supplyVoltage());
        design = d;
        select(null);
        rebuild();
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
        if (preview == null || !preview.runnable()) {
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
        for (int k = 1; k <= BoardDesign.SIGNAL_PORTS; k++) {
            preview.setInput(k, inputHigh[k] ? vcc : 0);
            preview.setOutside(k, 0, Board.OPEN);
        }
        try {
            AdvanceResult r = preview.circuit().advance(0.05, System.nanoTime() + 10_000_000L);
            realtime += (r.covered() / 0.05 - realtime) * 0.3;
        } catch (RuntimeException e) {
            simError = String.valueOf(e.getMessage());
            preview = null;
        }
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
            double cx, cy;
            if (p.kind().isTransistor()) {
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
            if (p.kind().isTransistor() && p.x() == x && p.y() == y) {
                return p;
            }
        }
        return null;
    }

    /** A two-terminal part already lying on the edge between two points, either way round. */
    private Part partOnEdge(int ax, int ay, int bx, int by) {
        for (Part p : design.parts()) {
            if (p.kind().isTransistor()) {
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
        if (tool.pin != null) {
            int index = tool.pin == PinKind.IN || tool.pin == PinKind.OUT ? pinIndex : 0;
            Pin there = design.pinAt(x, y);
            if (there != null && there.kind() == tool.pin && there.index() == index) {
                design.removePin(there);
            } else {
                design.addPin(new Pin(tool.pin, index, x, y));
            }
            rebuild();
            return true;
        }
        if (tool.kind.isTransistor()) {
            Part there = transistorAt(x, y);
            if (there != null) {
                Part turned = new Part(there.kind(), x, y, (there.dir() + 1) & 3, there.value());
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
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragX < 0 || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return super.mouseReleased(mx, my, button);
        }
        int x0 = dragX, y0 = dragY;
        dragX = dragY = -1;
        int x1 = Math.max(0, Math.min(BoardDesign.WIDTH - 1, pointX(mx)));
        int y1 = Math.max(0, Math.min(BoardDesign.HEIGHT - 1, pointY(my)));
        if (x1 == x0 && y1 == y0) {
            Part p = partAt(mx, my);
            if (p != null && p.kind().isControl() && live()) {
                work(p);
            }
            select(p);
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
        int steps = tool == Tool.WIRE ? Math.abs(x1 - x0) + Math.abs(y1 - y0) : 1;
        Part last = null;
        for (int s = 0; s < steps; s++) {
            int ax = x0 + BoardDesign.DX[dir] * s, ay = y0 + BoardDesign.DY[dir] * s;
            int bx = ax + BoardDesign.DX[dir], by = ay + BoardDesign.DY[dir];
            Part old = partOnEdge(ax, ay, bx, by);
            if (old != null && old.kind() == tool.kind && tool == Tool.WIRE) {
                continue;
            }
            if (old != null) {
                design.removePart(old);
            }
            last = new Part(tool.kind, ax, ay, dir, tool.kind.defaultValue);
            design.addPart(last);
        }
        if (last != null) {
            select(tool == Tool.WIRE ? null : last);
            rebuild();
        }
        return true;
    }

    /** Works a hand control in the live preview, as a hand would on the placed board. */
    private void work(Part p) {
        int index = design.parts().indexOf(p);
        double now = preview.control(index);
        switch (p.kind()) {
            case SWITCH -> preview.setControl(index, now >= 0.5 ? 0 : 1);
            case BUTTON -> {
                preview.setControl(index, 1);
                buttonsDown.put(index, animTime + 0.5);
            }
            case POT -> preview.setControl(index, now >= 0.95 ? 0 : Math.round((now + 0.1) * 10) / 10.0);
            default -> {}
        }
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
            if (key == GLFW.GLFW_KEY_R) {
                rotation = (rotation + 1) & 3;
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
        super.render(g, mouseX, mouseY, partialTick);
        g.drawString(font, Component.translatable("voltaic.drafting.supply"), left + GRID_X + 130, top + 6, DIM, false);
        g.drawString(font, "V", left + GRID_X + 201, top + 6, DIM, false);
        g.drawString(font, title, left + 4, top + 6, TEXT, false);

        // points
        for (int i = 0; i < BoardDesign.WIDTH; i++) {
            for (int j = 0; j < BoardDesign.HEIGHT; j++) {
                int net = preview == null ? -1 : preview.netAt(i, j);
                if (net >= 0) {
                    g.fill(sx(i) - 1, sy(j) - 1, sx(i) + 2, sy(j) + 2, netColor(net));
                } else {
                    g.fill(sx(i), sy(j), sx(i) + 1, sy(j) + 1, DOT);
                }
            }
        }
        List<Part> parts = design.parts();
        for (int i = 0; i < parts.size(); i++) {
            drawPart(g, parts.get(i), i);
        }
        for (Pin p : design.pins()) {
            drawPin(g, p);
        }
        if (selected != null) {
            int[] b = bounds(selected);
            g.renderOutline(b[0] - 1, b[1] - 1, b[2] - b[0] + 2, b[3] - b[1] + 2, 0xFFFFD040);
        }

        // hover and drag preview
        if (inGrid(mouseX, mouseY)) {
            int x = pointX(mouseX), y = pointY(mouseY);
            g.renderOutline(sx(x) - 3, sy(y) - 3, 7, 7, 0x80FFFFFF);
            if (dragX >= 0) {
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
                } else if (tool != Tool.WIRE && (x1 != dragX || y1 != dragY)) {
                    int d = dirOf(x1 - dragX, y1 - dragY);
                    x1 = dragX + BoardDesign.DX[d];
                    y1 = dragY + BoardDesign.DY[d];
                }
                line(g, sx(dragX), sy(dragY), sx(x1), sy(y1), 0x90FFFFFF, 1);
            } else if (tool.kind != null && tool.kind.isTransistor()) {
                Part ghost = new Part(tool.kind, x, y, rotation, 0);
                if (BoardDesign.fits(ghost)) {
                    for (int[] t : ghost.terminals()) {
                        line(g, sx(x), sy(y), sx(t[0]), sy(t[1]), 0x60FFFFFF, 1);
                    }
                }
            }
        }
        renderPanel(g, mouseX, mouseY);
    }

    private void renderPanel(GuiGraphics g, int mouseX, int mouseY) {
        int x = left + PANEL_X, y = top + GRID_Y + 2;
        // status
        if (simError != null) {
            g.drawString(font, Component.translatable("voltaic.drafting.sim_error"), x, y, BAD, false);
        } else if (preview != null && !preview.problems().isEmpty()) {
            // only the first problem fits above the pin list; the rest follow once it's fixed
            Board.Problem first = preview.problems().get(0);
            Component text = Component.translatable("voltaic.board.problem." + first.name().toLowerCase(Locale.ROOT));
            g.drawWordWrap(font, text, x, y, PANEL_W, BAD);
            int more = preview.problems().size() - 1;
            if (more > 0) {
                g.drawString(font, "+" + more + " more", x, y + font.split(text, PANEL_W).size() * 9, BAD, false);
            }
        } else if (design.parts().isEmpty()) {
            g.drawWordWrap(font, Component.translatable("voltaic.drafting.hint"), x, y, PANEL_W, DIM);
        } else {
            boolean slow = realtime < 0.95;
            g.drawString(font, slow ? Component.translatable("voltaic.drafting.slow",
                    String.format(Locale.ROOT, "%.0f", realtime * 100))
                : Component.translatable("voltaic.drafting.live"), x, y, slow ? 0xFFE0C040 : GOOD, false);
            double i = preview.supplyCurrent();
            g.drawString(font, Units.si(i, "A") + "  " + Units.si(i * design.supplyVoltage(), "W"), x, y + 12, TEXT, false);
        }

        // pins
        int py = top + GRID_Y + 52;
        g.drawString(font, Component.translatable("voltaic.drafting.pins"), x, py - 11, DIM, false);
        for (int k = 1; k <= BoardDesign.SIGNAL_PORTS; k++) {
            PinKind kind = design.portKind(k);
            String label = k + (kind == PinKind.IN ? " in" : kind == PinKind.OUT ? " out" : " -");
            int row = py + (k - 1) * 12 + 2;
            g.drawString(font, label, x, row, kind == null ? DIM : TEXT, false);
            if (kind == PinKind.OUT && live()) {
                g.drawString(font, Units.si(preview.outputVoltage(k), "V"), x + 30, row, 0xFFFFC060, false);
            }
        }

        // selected part
        int sy = top + GRID_Y + 110;
        if (selected != null) {
            g.drawString(font, Component.translatable("voltaic.drafting.tool." + selected.kind().name().toLowerCase(Locale.ROOT)),
                x, sy, TEXT, false);
            if (selected.kind().hasValue()) {
                g.drawString(font, selected.kind().unit, x + 60, top + GRID_Y + 124, DIM, false);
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
        g.drawString(font, Component.translatable(creative ? "voltaic.drafting.cost_creative" : "voltaic.drafting.cost"),
            left + GRID_X, top + GRID_Y + GH + 3, DIM, false);
        g.drawString(font, bom.isEmpty() ? "-" : bom.toString(), left + GRID_X, top + GRID_Y + GH + 13, DIM, false);

        // hover readout
        if (inGrid(mouseX, mouseY)) {
            String text = null;
            Part p = partAt(mouseX, mouseY);
            int index = p == null ? -1 : design.parts().indexOf(p);
            if (p != null && p.kind() != Kind.WIRE) {
                text = Component.translatable("voltaic.drafting.tool." + p.kind().name().toLowerCase(Locale.ROOT)).getString()
                    + " " + BoardDesign.formatValue(p.value()) + p.kind().unit
                    + (live() ? ", " + Units.si(Math.abs(preview.partCurrent(index)), "A") : "");
            } else if (live()) {
                double v = preview.probe(pointX(mouseX), pointY(mouseY));
                if (!Double.isNaN(v)) {
                    text = Units.si(v, "V");
                }
            }
            if (text != null) {
                g.renderTooltip(font, Component.literal(text), mouseX, mouseY);
            }
        }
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
        int net = preview == null ? -1 : preview.netAt(x, y);
        return net < 0 ? UNSOLVED : netColor(net);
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

    private void drawPart(GuiGraphics g, Part p, int index) {
        int[][] t = p.terminals();
        if (p.kind().isTransistor()) {
            drawTransistor(g, p, t, index);
            return;
        }
        if (p.kind() == Kind.VIA) {
            g.renderOutline(sx(p.x()) - 2, sy(p.y()) - 2, 5, 5, pointColor(p.x(), p.y()));
            return;
        }
        if (p.kind() == Kind.POT) {
            drawPot(g, p, t, index);
            return;
        }
        int ax = sx(t[0][0]), ay = sy(t[0][1]), bx = sx(t[1][0]), by = sy(t[1][1]);
        int ca = pointColor(t[0][0], t[0][1]), cb = pointColor(t[1][0], t[1][1]);
        int ux = Integer.signum(bx - ax), uy = Integer.signum(by - ay);
        int cx = (ax + bx) / 2, cy = (ay + by) / 2;
        switch (p.kind()) {
            case WIRE -> line(g, ax, ay, bx, by, ca, 2);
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
                label = "+";
                bg = 0xFFB03020;
            }
            case GND -> {
                label = "G";
                bg = 0xFF303030;
            }
            case IN -> {
                label = "I" + p.index();
                bg = 0xFF2060A0;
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
