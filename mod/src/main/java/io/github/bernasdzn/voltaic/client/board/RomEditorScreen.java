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
import io.github.bernasdzn.voltaic.client.gui.Spot;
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
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Creative: the programmer for the PROMs of a placed board. Each of a PROM's 16 words has its byte
 * in lit figures and a button for each bit; Write burns the changes into the board.
 */
public class RomEditorScreen extends PanelScreen {
    private static final int W = 330;
    private static final int ROW = 16;
    private static final int COLUMN = 150;

    private final BlockPos pos;
    private final int preferred;
    /** The PROMs' part indices in the board's design, as when the menu opened. */
    private final List<Integer> roms = new ArrayList<>();
    /** What the player is editing, a 16-word program per PROM. */
    private int[][] buffers = new int[0][];
    private int tab;
    private int selected = -1;
    /** Whether the next hex digit typed into the selected byte is its low one. */
    private boolean lowNibble;
    /** What a drag across the bits sets them to. */
    private boolean painting;
    private int rowsX;
    private int rowsY;

    public static void open(BlockPos pos, int partIndex) {
        Minecraft.getInstance().setScreen(new RomEditorScreen(pos, partIndex));
    }

    protected RomEditorScreen(BlockPos pos, int partIndex) {
        super(Component.translatable("voltaic.rom_editor.title"), Front.VIOLET);
        this.pos = pos;
        this.preferred = partIndex;
    }

    @Override
    public String guidePage() {
        return "parts/prom";
    }

    private int panelHeight() {
        return (roms.size() > 1 ? 263 : 241);
    }

    @Override
    protected boolean lowScrews() {
        return false;
    }

    @Override
    protected int scaleFor(Window w) {
        return whole(w, W + 6, panelHeight() + 6);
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
        super.init();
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

    private int[] words() {
        return buffers[tab];
    }

    private void set(int address, int value) {
        words()[address] = value & 0xFF;
    }

    /** 16 words as hex in groups of four bytes, easy to read and to paste back. */
    private static String spaced(int[] words) {
        return CircuitBoardBlockEntity.romText(words).replaceAll("(.{8})(?=.)", "$1 ");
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
            click(1.8f, 0.25f);
        }
    }

    private void select(int address) {
        selected = Math.floorMod(address, 16);
        lowNibble = false;
    }

    @Override
    public boolean charTyped(char ch, int mods) {
        int digit = Character.digit(ch, 16);
        if (!typing() && selected >= 0 && digit >= 0 && !roms.isEmpty()) {
            int w = words()[selected];
            if (lowNibble) {
                set(selected, w & 0xF0 | digit);
                select(selected + 1);
            } else {
                set(selected, digit << 4 | w & 0x0F);
                lowNibble = true;
            }
            return true;
        }
        return super.charTyped(ch, mods);
    }

    @Override
    protected boolean key(int key, int scan) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            write();
            return true;
        }
        if (selected < 0 || roms.isEmpty()) {
            return false;
        }
        switch (key) {
            case GLFW.GLFW_KEY_UP -> select(selected - 1);
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_TAB -> select(selected + 1);
            case GLFW.GLFW_KEY_LEFT -> select(selected - 8);
            case GLFW.GLFW_KEY_RIGHT -> select(selected + 8);
            case GLFW.GLFW_KEY_BACKSPACE, GLFW.GLFW_KEY_DELETE -> {
                set(selected, 0);
                lowNibble = false;
            }
            default -> {
                // a letter A to F goes into the byte, even where it would close the menu
                return key >= GLFW.GLFW_KEY_A && key <= GLFW.GLFW_KEY_F;
            }
        }
        return true;
    }

    // ---- drawing ---------------------------------------------------------------------------

    @Override
    protected void draw() {
        CircuitBoardBlockEntity be = be();
        if (be == null || roms.isEmpty()) {
            return;
        }
        BoardDesign d = be.design();
        int h = panelHeight(), x = (wide - W) / 2, y = (high - h) / 2, in = x + RAIL + 7, w = W - 2 * RAIL - 14;
        front(x, y, W, h, title);
        if (d != null && !d.name().isBlank()) {
            int from = x + RAIL + 25 + c.font.width(title);
            write(c.fit(Component.literal(d.name()), x + W - RAIL - 46 - from), from, y + RAIL + 6, front.faint);
        }
        int at = y + RAIL + HEAD;
        if (roms.size() > 1) {
            tabs(in, at, w, d);
            at += 22;
        }
        group(in, at, w, 8 * ROW + 17);
        rowsX = in + 5;
        rowsY = at + 14;
        for (int column = 0; column < 2; column++) {
            for (int b = 7; b >= 0; b--) {
                String n = String.valueOf(b);
                c.text(n, bitX(8 * column, b) + 4, at + 4, front.faint);
            }
        }
        int[] onBoard = written(tab);
        for (int a = 0; a < 16; a++) {
            word(a, words()[a], words()[a] != onBoard[a]);
        }
        at += 8 * ROW + 23;

        Component all = Component.translatable("voltaic.rom_editor.all");
        write(all, in + 1, at);
        field("all", in, at + 11, w, 16, spaced(words()), all, true, s -> buffers[tab] = BoardDesign.promWords(s))
            .press(() -> {
                selected = -1;
                type("all", spaced(words()), true, s -> buffers[tab] = BoardDesign.promWords(s));
            });
        at += 33;

        boolean dirty = dirty(tab), any = false;
        for (int r = 0; r < roms.size(); r++) {
            any |= dirty(r);
        }
        lamp(in + 2, at + 5, dirty ? "amber" : "green", true);
        write(c.fit(Component.translatable(dirty ? "voltaic.rom_editor.unsaved" : "voltaic.rom_editor.saved"), 94), in + 16, at + 6, front.ink);
        int right = in + w;
        new Key(this, "write", right - 66, at, 66, 20).icon("bolt").label(Component.translatable("voltaic.rom_editor.write")).cream().works(any)
            .tip(Component.translatable("voltaic.rom_editor.write"), Component.translatable("voltaic.rom_editor.write.tip")).press(this::write);
        new Key(this, "revert", right - 131, at, 62, 20).icon("undo").label(Component.translatable("voltaic.rom_editor.revert")).works(dirty)
            .tip(Component.translatable("voltaic.rom_editor.revert"), Component.translatable("voltaic.rom_editor.revert.tip"))
            .press(() -> buffers[tab] = written(tab));
        new Key(this, "clear", right - 190, at, 56, 20).icon("clear").label(Component.translatable("voltaic.rom_editor.clear"))
            .works(Arrays.stream(words()).anyMatch(v -> v != 0))
            .tip(Component.translatable("voltaic.rom_editor.clear"), Component.translatable("voltaic.rom_editor.clear.tip"))
            .press(() -> buffers[tab] = new int[16]);
    }

    private void tabs(int x, int y, int w, @Nullable BoardDesign d) {
        int each = Math.min(70, (w + 2) / roms.size() - 2);
        for (int r = 0; r < roms.size(); r++) {
            int rom = r;
            Component name = Component.translatable("voltaic.rom_editor.tab", r + 1);
            Key key = new Key(this, "tab" + r, x + r * (each + 2), y, each, 18).label(name).on(r == tab);
            if (d != null && roms.get(r) < d.parts().size()) {
                BoardDesign.Part p = d.parts().get(roms.get(r));
                key.tip(name, Component.translatable("voltaic.rom_editor.tab_tip", p.x() + 1, p.y() + 1));
            }
            key.press(() -> {
                stopTyping(true);
                tab = rom;
                selected = -1;
            });
            if (dirty(r)) {
                c.sprite("lamp_amber", x + r * (each + 2) + each - 12, y + 4, 9, 9);
            }
        }
    }

    private int wordX(int a) {
        return rowsX + a / 8 * (COLUMN + 1);
    }

    private int wordY(int a) {
        return rowsY + a % 8 * ROW;
    }

    private int bitX(int a, int bit) {
        return wordX(a) + 42 + (7 - bit) * 12 + (bit < 4 ? 3 : 0);
    }

    private void word(int a, int value, boolean changed) {
        int x = wordX(a), y = wordY(a), colour = changed ? 0xFFFFC04A : 0xFFFF7A50;
        String address = String.format(Locale.ROOT, "%X", a), hex = String.format(Locale.ROOT, "%02X", value);
        write(Component.literal(address), x + 2, y + 3);
        Spot s = spot("word" + a, x + 11, y, 26, 15).press(() -> select(a))
            .wheel(n -> set(a, words()[a] + n * (hasShiftDown() ? 16 : 1)));
        c.sprite(a == selected ? "window_edit" : s.hot ? front.window + "_hot" : front.window, x + 11, y, 26, 15);
        figures(hex, x + 18, y + 2, false, colour);
        if (a == selected && (int) (c.time * 2.5) % 2 == 0) {
            c.fill(x + 18 + (lowNibble ? 7 : 0), y + 13, 6, 1, Ink.CREAM);
        }
        for (int b = 7; b >= 0; b--) {
            int bit = b, bx = bitX(a, b);
            boolean on = (value >> b & 1) != 0;
            Spot key = spot("bit" + a + "." + b, bx, y + 1, 12, 13).press(() -> {
                selected = -1;
                painting = (words()[a] >> bit & 1) == 0;
                paint(a, bit);
            }).drag((dx, dy, mx, my) -> {
                for (int i = 0; i < 16; i++) {
                    for (int j = 0; j < 8; j++) {
                        if (mx >= bitX(i, j) && mx < bitX(i, j) + 12 && my >= wordY(i) && my < wordY(i) + ROW) {
                            paint(i, j);
                        }
                    }
                }
            });
            c.sprite("bit" + (on ? "_on" : "") + (key.hot ? "_hot" : ""), bx, y + 1, 12, 13);
            tip(bx, y + 1, 12, 13, Component.translatable("voltaic.rom_editor.bit_tip", b, address, on ? 1 : 0), null);
        }
    }

    private void paint(int address, int bit) {
        set(address, painting ? words()[address] | 1 << bit : words()[address] & ~(1 << bit));
    }
}
