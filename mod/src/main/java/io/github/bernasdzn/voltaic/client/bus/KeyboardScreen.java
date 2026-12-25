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
package io.github.bernasdzn.voltaic.client.bus;

import com.mojang.blaze3d.platform.Window;
import io.github.bernasdzn.voltaic.client.gui.Front;
import io.github.bernasdzn.voltaic.client.gui.Ink;
import io.github.bernasdzn.voltaic.client.gui.Key;
import io.github.bernasdzn.voltaic.client.gui.PanelScreen;
import io.github.bernasdzn.voltaic.content.bus.KeyboardBlockEntity;
import io.github.bernasdzn.voltaic.content.bus.LedScreenBlockEntity;
import io.github.bernasdzn.voltaic.network.KeyboardPayload;
import io.github.bernasdzn.voltaic.solver.board.Keyboard;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Sitting at a keyboard: every key goes to the machine it is plugged into, but Esc, which gets one up again. The menu
 * shows the machine's screen, as large as fits; or it steps aside, for a player who sits before the screen itself.
 */
public class KeyboardScreen extends PanelScreen {
    /** The room round the glass: beside it, over it and under it. */
    private static final int BESIDE = RAIL + 11, OVER = RAIL + HEAD + 7, UNDER = RAIL + 27;
    /** The glass while there is no screen to show. */
    private static final int EMPTY_WIDE = 260, EMPTY_HIGH = 120;
    /** Whether the player looked past the menu when they last sat down. */
    private static boolean aside;

    private final BlockPos pos;
    private final Set<Integer> down = new HashSet<>();
    private int held;

    KeyboardScreen(BlockPos pos) {
        super(Component.translatable("block.voltaic.keyboard"), Front.BRASS);
        this.pos = pos;
    }

    @Override
    public String guidePage() {
        return "computers/keyboard";
    }

    @Nullable
    private KeyboardBlockEntity keyboard() {
        return minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof KeyboardBlockEntity k ? k : null;
    }

    @Nullable
    private LedScreenBlockEntity screen() {
        KeyboardBlockEntity k = keyboard();
        return k != null && k.screen() != null && minecraft.level.getBlockEntity(k.screen()) instanceof LedScreenBlockEntity s && s.across() > 0 ? s : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (keyboard() == null || minecraft.player == null || !minecraft.player.isAlive()
            || minecraft.player.distanceToSqr(pos.getCenter()) > KeyboardBlockEntity.REACH * KeyboardBlockEntity.REACH) {
            onClose();
        }
    }

    // ---- keys --------------------------------------------------------------------------------

    private void send(String text, boolean pasted) {
        PacketDistributor.sendToServer(new KeyboardPayload(pos, text, pasted, held));
    }

    private void strike(int code) {
        click(1.9f, 0.12f);
        send(String.valueOf((char) code), false);
    }

    private void stop() {
        strike(Keyboard.ESCAPE);
    }

    private void paste() {
        String text = minecraft.keyboardHandler.getClipboard().replace("\r\n", "\r").replace('\n', '\r').replace('\t', ' ');
        text = text.replaceAll("[^\\r -~]", "");
        if (!text.isEmpty()) {
            send(text.substring(0, Math.min(text.length(), KeyboardPayload.MOST)), true);
        }
    }

    private boolean hold() {
        int now = 0;
        for (int key : down) {
            now |= switch (key) {
                case GLFW.GLFW_KEY_UP -> Keyboard.HELD_UP;
                case GLFW.GLFW_KEY_DOWN -> Keyboard.HELD_DOWN;
                case GLFW.GLFW_KEY_LEFT -> Keyboard.HELD_LEFT;
                case GLFW.GLFW_KEY_RIGHT -> Keyboard.HELD_RIGHT;
                case GLFW.GLFW_KEY_SPACE -> Keyboard.HELD_SPACE;
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> Keyboard.HELD_RETURN;
                case GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT -> Keyboard.HELD_SHIFT;
                default -> Keyboard.HELD_OTHER;
            };
        }
        boolean changed = now != held;
        held = now;
        return changed;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        if (hasControlDown()) {
            if (key == GLFW.GLFW_KEY_C) {
                stop();
            } else if (key == GLFW.GLFW_KEY_V) {
                paste();
            }
            return true;
        }
        down.add(key);
        boolean changed = hold();
        int code = switch (key) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> Keyboard.RETURN;
            case GLFW.GLFW_KEY_BACKSPACE -> Keyboard.BACKSPACE;
            case GLFW.GLFW_KEY_DELETE -> Keyboard.DELETE;
            case GLFW.GLFW_KEY_TAB -> Keyboard.TAB;
            case GLFW.GLFW_KEY_UP -> Keyboard.UP;
            case GLFW.GLFW_KEY_DOWN -> Keyboard.DOWN;
            case GLFW.GLFW_KEY_LEFT -> Keyboard.LEFT;
            case GLFW.GLFW_KEY_RIGHT -> Keyboard.RIGHT;
            default -> -1;
        };
        if (code >= 0) {
            strike(code);
        } else if (changed) {
            send("", false);
        }
        return true;
    }

    @Override
    public boolean keyReleased(int key, int scan, int modifiers) {
        if (down.remove(key) && hold()) {
            send("", false);
        }
        return true;
    }

    @Override
    public boolean charTyped(char ch, int modifiers) {
        if (ch >= ' ' && ch <= '~') {
            strike(ch);
        }
        return true;
    }

    @Override
    public void removed() {
        super.removed();
        if (held != 0) {
            held = 0;
            send("", false);
        }
    }

    // ---- drawing -------------------------------------------------------------------------------

    @Override
    protected int scaleFor(Window w) {
        return whole(w, EMPTY_WIDE + 2 * BESIDE, EMPTY_HIGH + OVER + UNDER);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (!aside) {
            super.renderBackground(g, mouseX, mouseY, partialTick);
        }
    }

    @Override
    protected void draw() {
        if (aside) {
            drawAside();
            return;
        }
        LedScreenBlockEntity s = screen();
        ScreenPicture picture = s == null ? null : ScreenPicture.of(s);
        int pw = EMPTY_WIDE * scale, ph = EMPTY_HIGH * scale; // (of the window)
        if (picture != null) {
            double fits = Math.min((double) (wide - 2 * BESIDE - 4) * scale / picture.width(), (double) (high - OVER - UNDER - 4) * scale / picture.height());
            double k = fits >= 1 ? Math.floor(fits) : fits;
            pw = (int) (picture.width() * k);
            ph = (int) (picture.height() * k);
        }
        int gw = Math.max(EMPTY_WIDE, (pw + scale - 1) / scale), gh = (ph + scale - 1) / scale;
        int w = gw + 2 * BESIDE, h = gh + OVER + UNDER, x = (wide - w) / 2, y = (high - h) / 2;
        front(x, y, w, h, title);
        int gx = x + BESIDE, gy = y + OVER;
        c.fill(gx, gy, gw, gh, 0xFF08090B);
        if (picture == null) {
            KeyboardBlockEntity k = keyboard();
            Component note = Component.translatable(k != null && k.onBus() ? "voltaic.keyboard.no_screen" : "voltaic.keyboard.no_bus");
            int line = gy + gh / 2 - 10;
            for (var part : c.wrap(note, gw - 40)) {
                c.text(part, gx + 20, line, Ink.DIM);
                line += 11;
            }
        } else if (s.brightness() > 0) {
            float light = Math.min(1, s.brightness());
            c.g.pose().pushPose();
            c.g.pose().scale(1f / scale, 1f / scale, 1);
            c.g.setColor(light, light, light, 1);
            c.g.blit(picture.location(), gx * scale + (gw * scale - pw) / 2, gy * scale, 0, 0, pw, ph, pw, ph);
            c.g.setColor(1, 1, 1, 1);
            c.g.pose().popPose();
        }
        c.g.flush();
        c.sprite("hood", gx - 7, gy - 7, gw + 14, gh + 14);
        keys(x + RAIL + 13, y + h - RAIL - 19, w - 2 * RAIL - 26); // (clear of the rivets)
    }

    /** STOP, what there is to know, and the key that has the menu step aside. */
    private void keys(int x, int y, int w) {
        new Key(this, "stop", x, y, 44, 15).label(Component.translatable("voltaic.keyboard.stop")).cream()
            .tip(Component.translatable("voltaic.keyboard.stop.tip"), Component.translatable("voltaic.keyboard.stop.more")).press(this::stop);
        new Key(this, "aside", x + w - 21, y, 21, 15).icon(aside ? "eye" : "eye_off")
            .tip(Component.translatable(aside ? "voltaic.keyboard.back" : "voltaic.keyboard.aside"), null).press(() -> aside = !aside);
        write(c.fit(Component.translatable("voltaic.keyboard.hint"), w - 44 - 21 - 16), x + 52, y + 4, front.faint);
    }

    private void drawAside() {
        int w = EMPTY_WIDE + 2 * BESIDE, h = 2 * RAIL + 23, x = (wide - w) / 2, y = high - h - 4;
        c.sprite("shadow", x - 5, y - 3, w + 10, h + 10);
        c.sprite("case_brass", x, y, w, h);
        c.sprite("plate_brass", x + RAIL, y + RAIL, w - 2 * RAIL, h - 2 * RAIL);
        keys(x + RAIL + 13, y + RAIL + 4, w - 2 * RAIL - 26);
    }
}
