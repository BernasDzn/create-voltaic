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

import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.network.RomEditPayload;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Creative: the program of a placed board's VT7416 PROM, laid out as its 16 words. Click a
 * bit to flip it, click a byte and type two hex digits (arrows move, scroll steps it), or
 * type or paste all 32 digits in the line below. Nothing reaches the board until Write: then
 * the card is rewritten and the board rebuilt from the new bytes, a transistor for every 1 bit.
 * A board with several PROMs gets a tab for each.
 */
public class RomEditorScreen extends Screen {
    private static final int W = 254;
    private static final int ROW = 12;
    private static final int COL_W = 122;
    private static final int HEX_DX = 24, HEX_W = 18, BITS_DX = 46, BIT = 9;
    private static final int TAB_W = 44, TAB_H = 12;

    // Create's palette, as on the creative instruments' panels
    private static final int WOOD = 0xFF3A2411;
    private static final int BRASS = 0xFFCEA05A;
    private static final int BRASS_LIGHT = 0xFFF7CB6C;
    private static final int BRASS_DARK = 0xFF724731;
    private static final int CREAM = 0xFFF3E9C6;
    private static final int ANDESITE = 0xFF828784;
    private static final int PANEL = 0xFF4A3220;
    private static final int CELL = 0xFF1B1209;
    private static final int CREATIVE = 0xFFC69ADF;
    private static final int BIT_ON = 0xFFE8B04A;
    private static final int BIT_OFF = 0xFF2A1D10;
    private static final int DIRTY = 0xFFF0A040;
    private static final int GOOD = 0xFF8FE07A;

    private final BlockPos pos;
    /** The PROMs' part indices in the board's design, as when the screen opened. */
    private final List<Integer> roms = new ArrayList<>();
    /** What the player is editing, a 16-word program per PROM. */
    private int[][] buffers = new int[0][];
    private int tab;
    private int selected = -1;
    /** Whether the next hex digit typed into the selected byte is its low one. */
    private boolean lowNibble;
    private int left;
    private int top;
    private int panelH;
    private int rowsY;
    @Nullable
    private EditBox allBytes;
    private boolean syncingBox;

    public static void open(BlockPos pos, int partIndex) {
        Minecraft.getInstance().setScreen(new RomEditorScreen(pos, partIndex));
    }

    private final int preferred;

    protected RomEditorScreen(BlockPos pos, int partIndex) {
        super(Component.translatable("voltaic.rom_editor.title"));
        this.pos = pos;
        this.preferred = partIndex;
    }

    @Nullable
    private CircuitBoardBlockEntity be() {
        return minecraft != null && minecraft.level != null
            && minecraft.level.getBlockEntity(pos) instanceof CircuitBoardBlockEntity be ? be : null;
    }

    /** What PROM {@code r} holds on the board now. */
    private int[] written(int r) {
        CircuitBoardBlockEntity be = be();
        BoardDesign d = be == null ? null : be.design();
        int i = roms.get(r);
        if (d == null || i >= d.parts().size() || d.parts().get(i).kind() != BoardDesign.Kind.PROM) {
            return new int[16];
        }
        return BoardDesign.promWords(d.parts().get(i).text());
    }

    private boolean dirty(int r) {
        return !Arrays.equals(buffers[r], written(r));
    }

    private boolean anyDirty() {
        for (int r = 0; r < roms.size(); r++) {
            if (dirty(r)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void init() {
        CircuitBoardBlockEntity be = be();
        if (roms.isEmpty() && be != null) {
            roms.addAll(be.romParts());
            buffers = new int[roms.size()][];
            for (int r = 0; r < roms.size(); r++) {
                buffers[r] = written(r);
            }
            tab = Math.max(0, roms.indexOf(preferred));
        }
        rowsY = (roms.size() > 1 ? 18 + TAB_H + 4 : 18) + 11;
        panelH = rowsY + 8 * ROW + 70;
        left = (width - W) / 2;
        top = (height - panelH) / 2;
        String text = allBytes == null || roms.isEmpty() ? null : allBytes.getValue();
        allBytes = new EditBox(font, left + 8, top + rowsY + 8 * ROW + 18, W - 16, 12,
            Component.translatable("voltaic.rom_editor.all"));
        allBytes.setBordered(false);
        allBytes.setMaxLength(48);
        allBytes.setTextColor(BRASS_LIGHT);
        allBytes.setResponder(this::typedAll);
        addRenderableWidget(allBytes);
        if (text != null) {
            syncingBox = true;
            allBytes.setValue(text);
            syncingBox = false;
        } else {
            refreshBox();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        CircuitBoardBlockEntity be = be();
        if (be == null || roms.isEmpty() || !be.romParts().equals(roms) || minecraft.player == null
            || !minecraft.player.getAbilities().instabuild || minecraft.player.distanceToSqr(pos.getCenter()) > 10 * 10) {
            onClose();
        }
    }

    // ---- editing ---------------------------------------------------------------------------

    private int[] buffer() {
        return buffers[tab];
    }

    private void setWord(int address, int value) {
        buffer()[address] = value & 0xFF;
        refreshBox();
    }

    private void refreshBox() {
        if (allBytes == null || roms.isEmpty()) {
            return;
        }
        syncingBox = true;
        allBytes.setValue(spaced(buffer()));
        syncingBox = false;
    }

    /** 16 words as hex in groups of four bytes, easy to read and to paste back. */
    private static String spaced(int[] words) {
        String t = CircuitBoardBlockEntity.romText(words);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < t.length(); i += 8) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(t, i, i + 8);
        }
        return sb.toString();
    }

    private void typedAll(String text) {
        if (syncingBox || roms.isEmpty()) {
            return;
        }
        // as the chip reads its program: pairs of hex digits from address 0, the rest 0
        buffers[tab] = BoardDesign.promWords(text);
    }

    private void click(float pitch) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), pitch, 0.25f));
    }

    private void write() {
        Map<Integer, String> changed = new LinkedHashMap<>();
        for (int r = 0; r < roms.size(); r++) {
            if (dirty(r)) {
                changed.put(roms.get(r), CircuitBoardBlockEntity.romText(buffers[r]));
            }
        }
        if (!changed.isEmpty()) {
            PacketDistributor.sendToServer(RomEditPayload.of(pos, changed));
            click(1.8f);
        }
    }

    private void select(int address) {
        selected = Math.floorMod(address, 16);
        lowNibble = false;
        if (allBytes != null) {
            allBytes.setFocused(false);
        }
        setFocused(null);
    }

    // ---- input -----------------------------------------------------------------------------

    @Override
    public boolean charTyped(char c, int mods) {
        if (allBytes != null && allBytes.isFocused()) {
            return super.charTyped(c, mods);
        }
        int digit = Character.digit(c, 16);
        if (selected >= 0 && digit >= 0 && !roms.isEmpty()) {
            int w = buffer()[selected];
            if (!lowNibble) {
                setWord(selected, digit << 4 | w & 0x0F);
                lowNibble = true;
            } else {
                setWord(selected, w & 0xF0 | digit);
                select(selected + 1);
            }
            return true;
        }
        return super.charTyped(c, mods);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (allBytes != null && allBytes.isFocused()) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                allBytes.setFocused(false);
                setFocused(null);
                refreshBox();
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                return super.keyPressed(key, scan, mods);
            }
            return allBytes.keyPressed(key, scan, mods) || allBytes.canConsumeInput()
                || super.keyPressed(key, scan, mods);
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            write();
            return true;
        }
        if (selected >= 0 && !roms.isEmpty()) {
            switch (key) {
                case GLFW.GLFW_KEY_UP -> select(selected - 1);
                case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_TAB -> select(selected + 1);
                case GLFW.GLFW_KEY_LEFT -> select(selected - 8);
                case GLFW.GLFW_KEY_RIGHT -> select(selected + 8);
                case GLFW.GLFW_KEY_BACKSPACE, GLFW.GLFW_KEY_DELETE -> {
                    setWord(selected, 0);
                    lowNibble = false;
                }
                default -> {
                    return super.keyPressed(key, scan, mods);
                }
            }
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0 || roms.isEmpty()) {
            return super.mouseClicked(mx, my, button);
        }
        if (roms.size() > 1) {
            for (int r = 0; r < roms.size(); r++) {
                if (inside(mx, my, tabX(r), top + 17, TAB_W, TAB_H)) {
                    tab = r;
                    selected = -1;
                    refreshBox();
                    click(1.4f);
                    return true;
                }
            }
        }
        for (int a = 0; a < 16; a++) {
            int x = wordX(a), y = wordY(a);
            if (inside(mx, my, x + HEX_DX, y, HEX_W, ROW - 1)) {
                select(a);
                click(1.6f);
                return true;
            }
            for (int b = 7; b >= 0; b--) {
                if (inside(mx, my, bitX(a, b), y + 1, BIT - 1, ROW - 3)) {
                    setWord(a, buffer()[a] ^ 1 << b);
                    selected = -1;
                    click((buffer()[a] >> b & 1) != 0 ? 1.9f : 1.5f);
                    return true;
                }
            }
        }
        int by = top + panelH - 16;
        if (inside(mx, my, left + W - 58, by, 52, 12)) {
            write();
            return true;
        }
        if (inside(mx, my, left + W - 112, by, 50, 12)) {
            buffers[tab] = written(tab);
            refreshBox();
            click(1.2f);
            return true;
        }
        if (inside(mx, my, left + W - 166, by, 50, 12)) {
            buffers[tab] = new int[16];
            refreshBox();
            click(1.0f);
            return true;
        }
        boolean onBox = allBytes != null
            && inside(mx, my, allBytes.getX() - 2, allBytes.getY() - 2, allBytes.getWidth() + 4, allBytes.getHeight() + 2);
        if (!onBox) {
            selected = -1;
            if (allBytes != null && allBytes.isFocused()) {
                allBytes.setFocused(false);
                setFocused(null);
                refreshBox();
            }
        } else {
            selected = -1;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (sy == 0 || roms.isEmpty()) {
            return false;
        }
        for (int a = 0; a < 16; a++) {
            if (inside(mx, my, wordX(a) + HEX_DX, wordY(a), HEX_W, ROW - 1)) {
                int step = (sy > 0 ? 1 : -1) * (hasShiftDown() ? 16 : 1);
                setWord(a, buffer()[a] + step);
                click(1.6f);
                return true;
            }
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private int tabX(int r) {
        return left + 6 + r * (TAB_W + 3);
    }

    private int wordX(int a) {
        return left + 6 + (a / 8) * (COL_W + 2);
    }

    private int wordY(int a) {
        return top + rowsY + (a % 8) * ROW;
    }

    private int bitX(int a, int bit) {
        return wordX(a) + BITS_DX + (7 - bit) * BIT;
    }

    // ---- drawing ---------------------------------------------------------------------------

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        // creative casing violet rim on Create's brass and dark wood
        g.fill(left - 3, top - 3, left + W + 3, top + panelH + 3, 0xFF5B3A78);
        g.fill(left - 2, top - 2, left + W + 2, top + panelH + 2, BRASS_DARK);
        g.fill(left - 1, top - 1, left + W + 1, top + panelH + 1, BRASS);
        g.fill(left, top, left + W, top + panelH, WOOD);
        g.fill(left + 4, top + rowsY - 12, left + W - 4, top + rowsY + 8 * ROW + 2, PANEL);
        g.fill(left + 6, top + rowsY + 8 * ROW + 16, left + W - 6, top + rowsY + 8 * ROW + 29, BRASS_DARK);
        g.fill(left + 7, top + rowsY + 8 * ROW + 17, left + W - 7, top + rowsY + 8 * ROW + 28, CELL);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        CircuitBoardBlockEntity be = be();
        if (be == null || roms.isEmpty()) {
            return;
        }
        BoardDesign d = be.design();
        g.drawString(font, title, left + 6, top + 5, CREATIVE, false);
        if (d != null && !d.name().isBlank()) {
            String name = font.plainSubstrByWidth(d.name(), W - 20 - font.width(title));
            g.drawString(font, name, left + W - 6 - font.width(name), top + 5, CREAM, false);
        }
        Component tip = null;
        if (roms.size() > 1) {
            for (int r = 0; r < roms.size(); r++) {
                int x = tabX(r), y = top + 17;
                boolean hover = inside(mouseX, mouseY, x, y, TAB_W, TAB_H);
                g.fill(x, y, x + TAB_W, y + TAB_H, r == tab ? BRASS : hover ? 0xFF8E6038 : BRASS_DARK);
                String label = Component.translatable("voltaic.rom_editor.tab", r + 1).getString() + (dirty(r) ? "*" : "");
                g.drawCenteredString(font, label, x + TAB_W / 2, y + 2, r == tab ? WOOD : CREAM);
                if (hover && d != null && roms.get(r) < d.parts().size()) {
                    BoardDesign.Part p = d.parts().get(roms.get(r));
                    tip = Component.translatable("voltaic.rom_editor.tab_tip", p.x(), p.y());
                }
            }
        }
        // column heads
        for (int c = 0; c < 2; c++) {
            int x = wordX(8 * c), y = top + rowsY - 10;
            g.drawString(font, Component.translatable("voltaic.rom_editor.addr"), x + 1, y, ANDESITE, false);
            g.drawString(font, Component.translatable("voltaic.rom_editor.hex"), x + HEX_DX + 1, y, ANDESITE, false);
            for (int b = 7; b >= 0; b--) {
                g.drawCenteredString(font, Integer.toString(b), bitX(8 * c, b) + BIT / 2, y, ANDESITE);
            }
        }
        int[] words = buffer();
        int[] onBoard = written(tab);
        for (int a = 0; a < 16; a++) {
            int x = wordX(a), y = wordY(a);
            boolean changed = words[a] != onBoard[a];
            g.drawString(font, String.format(Locale.ROOT, "%X", a), x + 6, y + 2, changed ? DIRTY : CREAM, false);
            boolean sel = a == selected;
            boolean hoverHex = inside(mouseX, mouseY, x + HEX_DX, y, HEX_W, ROW - 1);
            g.fill(x + HEX_DX - 1, y, x + HEX_DX + HEX_W + 1, y + ROW - 1, sel ? BRASS_LIGHT : hoverHex ? BRASS : BRASS_DARK);
            g.fill(x + HEX_DX, y + 1, x + HEX_DX + HEX_W, y + ROW - 2, CELL);
            String hex = String.format(Locale.ROOT, "%02X", words[a]);
            g.drawString(font, hex, x + HEX_DX + 3, y + 2, changed ? DIRTY : BRASS_LIGHT, false);
            if (sel && (System.currentTimeMillis() / 400) % 2 == 0) {
                int cx = x + HEX_DX + 3 + (lowNibble ? font.width(hex.substring(0, 1)) : 0);
                g.fill(cx, y + ROW - 3, cx + font.width(hex.substring(0, 1)), y + ROW - 2, BRASS_LIGHT);
            }
            for (int b = 7; b >= 0; b--) {
                int bx = bitX(a, b);
                boolean on = (words[a] >> b & 1) != 0;
                boolean hover = inside(mouseX, mouseY, bx, y + 1, BIT - 1, ROW - 3);
                g.fill(bx, y + 1, bx + BIT - 1, y + ROW - 2, hover ? BRASS_LIGHT : BRASS_DARK);
                g.fill(bx + 1, y + 2, bx + BIT - 2, y + ROW - 3, on ? BIT_ON : BIT_OFF);
                if (hover) {
                    tip = Component.translatable("voltaic.rom_editor.bit_tip", b, String.format(Locale.ROOT, "%X", a),
                        on ? 1 : 0);
                }
            }
        }
        int boxLabelY = top + rowsY + 8 * ROW + 6;
        g.drawString(font, Component.translatable("voltaic.rom_editor.all"), left + 7, boxLabelY, ANDESITE, false);

        int by = top + panelH - 16;
        boolean dirty = dirty(tab);
        button(g, left + W - 58, by, 52, Component.translatable("voltaic.rom_editor.write"), mouseX, mouseY,
            anyDirty());
        button(g, left + W - 112, by, 50, Component.translatable("voltaic.rom_editor.revert"), mouseX, mouseY, dirty);
        button(g, left + W - 166, by, 50, Component.translatable("voltaic.rom_editor.clear"), mouseX, mouseY, true);
        Component state = Component.translatable(dirty ? "voltaic.rom_editor.unsaved" : "voltaic.rom_editor.saved");
        g.drawString(font, font.plainSubstrByWidth(state.getString(), W - 178), left + 7, by + 2,
            dirty ? DIRTY : GOOD, false);
        List<FormattedCharSequence> hint = font.split(Component.translatable("voltaic.rom_editor.hint"), W - 14);
        for (int i = 0; i < Math.min(2, hint.size()); i++) {
            g.drawString(font, hint.get(i), left + 7, by - 22 + i * 9, 0xFF8A7A62, false);
        }
        if (tip != null) {
            g.renderTooltip(font, font.split(tip, 200), mouseX, mouseY);
        }
    }

    private void button(GuiGraphics g, int x, int y, int w, Component label, int mx, int my, boolean active) {
        boolean hover = active && inside(mx, my, x, y, w, 12);
        g.fill(x, y, x + w, y + 12, hover ? BRASS : active ? BRASS_DARK : 0xFF4E3A2A);
        g.drawCenteredString(font, label, x + w / 2, y + 2, active ? CREAM : ANDESITE);
    }
}
