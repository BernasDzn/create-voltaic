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
package io.github.bernasdzn.voltaic.client.gui;

import com.mojang.blaze3d.platform.Window;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.client.guide.GuideClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.font.TextFieldHelper;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * A menu that looks like the front of its machine. It works in pixels of its own, a whole number
 * of the window's whatever the player's GUI scale, so that it always has the room it was laid out
 * for and its letters stay sharp.
 *
 * <p>A menu is drawn afresh each frame by {@link #draw}, and its controls are calls made while
 * drawing: a {@link Key}, a {@link #knob}, a {@link #number} to read, turn or type. Each puts down
 * the {@link Spot} that feels the mouse.
 */
public abstract class PanelScreen extends Screen {
    /** The case's rail on each side of the front plate. */
    protected static final int RAIL = 7;
    /** The height of the strip with the title, "?" and the cross. */
    protected static final int HEAD = 20;
    private static final long TIP_AFTER_NANOS = 350_000_000L;
    private static final ResourceLocation KNOB = Voltaic.asResource("textures/gui/panel/knob.png");
    private static final ResourceLocation KNOB_HOT = Voltaic.asResource("textures/gui/panel/knob_hot.png");
    private static final ResourceLocation SMALL = Voltaic.asResource("textures/gui/panel/knob_small.png");
    private static final ResourceLocation SMALL_HOT = Voltaic.asResource("textures/gui/panel/knob_small_hot.png");
    /** How many ways the knob sheets show a knob pointing, all the way round. */
    private static final int TURNS = 40;

    /** What this frame is drawn on. */
    protected Canvas c;
    protected Front front;
    /** Window pixels to one of the menu's, and the room there is. */
    protected int scale = 1;
    protected int wide;
    protected int high;
    /** Seconds since the last frame. */
    protected double dt;

    private final List<Spot> spots = new ArrayList<>();
    private List<Spot> laid = List.of();
    @Nullable
    private Spot held;
    private double heldX;
    private double heldY;
    /** Where the mouse was when it last did something, for what a {@link Spot} is told to do. */
    protected double atX;
    protected double atY;
    private double notches;
    private final Map<Object, Double> pointing = new HashMap<>();
    private final Map<Object, Double> pulled = new HashMap<>();
    private long lastFrame;

    @Nullable
    private Object typingIn;
    private String typed = "";
    @Nullable
    private TextFieldHelper typing;
    @Nullable
    private Consumer<String> whenTyped;
    private boolean asTyped;

    /** The note to show, what it is about, and since when the mouse has been there. */
    private int @Nullable [] tipBox;
    private Component tipTitle = Component.empty();
    @Nullable
    private Component tipText;
    private ItemStack tipStack = ItemStack.EMPTY;
    private String tipFor = "";
    private long tipSince;

    protected PanelScreen(Component title, Front front) {
        super(title);
        this.front = front;
    }

    /** Draws the menu and lays out its controls. */
    protected abstract void draw();

    /** How big this menu's pixels are in this window; see {@link #whole} and {@link #filling}. */
    protected abstract int scaleFor(Window w);

    /** The guide's page about this menu, for its "?" and the guide's key. */
    @Nullable
    public String guidePage() {
        return null;
    }

    // ---- size -----------------------------------------------------------------------------

    /** For a menu of one size: as big as the player's GUI scale has it, or as fits. */
    protected static int whole(Window w, int width, int height) {
        int most = Math.min(w.getWidth() / width, w.getHeight() / height);
        return Math.max(1, Math.min(most, Math.max(2, (int) w.getGuiScale())));
    }

    /** For a menu that uses the whole window: room for about 600 by 330 where letters stay readable, never less than 420 by 236. */
    protected static int filling(Window w) {
        int most = Math.max(1, Math.min(w.getWidth() / 420, w.getHeight() / 236));
        return Math.max(Math.min(2, most), Math.min(most, Math.min(w.getWidth() / 600, w.getHeight() / 330)));
    }

    private void measure() {
        Window w = Minecraft.getInstance().getWindow();
        scale = scaleFor(w);
        wide = w.getWidth() / scale;
        high = w.getHeight() / scale;
    }

    private double ratio() {
        return Minecraft.getInstance().getWindow().getGuiScale() / scale;
    }

    @Override
    protected void init() {
        measure();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- a frame --------------------------------------------------------------------------

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        measure();
        long now = Util.getNanos();
        dt = lastFrame == 0 ? 0 : Math.min(0.1, (now - lastFrame) / 1e9);
        lastFrame = now;
        Window w = minecraft.getWindow();
        double mx = minecraft.mouseHandler.xpos() * w.getWidth() / w.getScreenWidth() / scale;
        double my = minecraft.mouseHandler.ypos() * w.getHeight() / w.getScreenHeight() / scale;
        c = new Canvas("panel/", g, scale, wide, high, mx, my, partialTick, now / 1e9);
        float k = (float) (scale / w.getGuiScale());
        spots.clear();
        tipBox = null;
        g.pose().pushPose();
        g.pose().scale(k, k, 1);
        g.flush();
        // shader packs can leave the blending they drew the world with
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        draw();
        g.flush();
        laid = List.copyOf(spots);
        note(now);
        g.pose().popPose();
        if (!c.tipItem().isEmpty()) {
            List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, c.tipItem()));
            lines.addAll(c.tipLines());
            g.renderComponentTooltip(font, lines, mouseX, mouseY, c.tipItem());
        }
    }

    /** Whatever is drawn in {@code what} lies over the rest of the menu, items included. */
    protected void above(Runnable what) {
        c.g.flush();
        c.g.pose().pushPose();
        c.g.pose().translate(0, 0, 300);
        what.run();
        c.g.flush();
        c.g.pose().popPose();
    }

    // ---- spots ----------------------------------------------------------------------------

    /** Puts down a place that feels the mouse. */
    public Spot spot(Object id, int x, int y, int w, int h) {
        int[] box = c.shown(x, y, w, h);
        Spot s = new Spot(id, box == null ? new int[4] : box, c.over(x, y, w, h) && (held == null || held.id.equals(id)));
        if (box != null) {
            spots.add(s);
        }
        return s;
    }

    /** Whether the mouse button went down on this one and is still down. */
    protected boolean held(Object id) {
        return held != null && held.id.equals(id);
    }

    @Nullable
    private Spot at(double mx, double my) {
        for (int i = laid.size() - 1; i >= 0; i--) {
            if (laid.get(i).has(mx, my)) {
                return laid.get(i);
            }
        }
        return null;
    }

    public static void click(float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), pitch, volume));
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        double mx = x * ratio(), my = y * ratio();
        atX = mx;
        atY = my;
        Spot s = at(mx, my);
        if (typingIn != null && (s == null || !s.id.equals(typingIn))) {
            stopTyping(true);
        }
        if (s == null) {
            return false;
        }
        if (button == 0 && (s.press != null || s.drag != null)) {
            held = s;
            heldX = mx;
            heldY = my;
            if (s.press != null) {
                if (!s.quiet) {
                    click(1.1f, 0.25f);
                }
                s.press.run();
            }
            return true;
        }
        if (button == 1 && s.second != null) {
            if (!s.quiet) {
                click(0.8f, 0.25f);
            }
            s.second.run();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        follow(x * ratio(), y * ratio());
        return held != null;
    }

    @Override
    public void mouseMoved(double x, double y) {
        follow(x * ratio(), y * ratio());
    }

    private void follow(double mx, double my) {
        if (held != null && held.drag != null && (mx != heldX || my != heldY)) {
            double dx = mx - heldX, dy = my - heldY;
            heldX = atX = mx;
            heldY = atY = my;
            held.drag.move(dx, dy, mx, my);
        }
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (button != 0) {
            return false;
        }
        atX = x * ratio();
        atY = y * ratio();
        Spot was = held;
        held = null;
        pulled.clear();
        if (was != null && was.release != null) {
            was.release.run();
        }
        return was != null;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        double mx = x * ratio(), my = y * ratio();
        for (int i = laid.size() - 1; i >= 0; i--) {
            Spot s = laid.get(i);
            if (s.wheel != null && s.has(mx, my)) {
                notches += dy;
                int whole = (int) notches;
                notches -= whole;
                for (int k = 0; k < Math.abs(whole); k++) {
                    s.wheel.accept(Integer.signum(whole));
                }
                return true;
            }
        }
        return false;
    }

    // ---- typing ---------------------------------------------------------------------------

    /**
     * Starts typing in the field {@code id}, over all of {@code text}. {@code done} gets what was
     * typed when Enter is pressed or something else is clicked, or after each letter if {@code live}.
     */
    protected void type(Object id, String text, boolean live, Consumer<String> done) {
        stopTyping(true);
        typingIn = id;
        typed = text;
        whenTyped = done;
        asTyped = live;
        typing = new TextFieldHelper(() -> typed, t -> {
            typed = t;
            if (asTyped && whenTyped != null) {
                whenTyped.accept(t);
            }
        }, TextFieldHelper.createClipboardGetter(minecraft), TextFieldHelper.createClipboardSetter(minecraft), t -> t.length() <= 80);
        typing.selectAll();
    }

    protected boolean typing(Object id) {
        return id.equals(typingIn);
    }

    protected boolean typing() {
        return typingIn != null;
    }

    /** The field being typed in, or null. */
    @Nullable
    protected Object typingField() {
        return typingIn;
    }

    protected void stopTyping(boolean keep) {
        Consumer<String> done = whenTyped;
        String text = typed;
        boolean live = asTyped;
        typingIn = null;
        typing = null;
        whenTyped = null;
        if (keep && !live && done != null) {
            done.accept(text);
        }
    }

    /** What is being typed, with its selection and caret, kept to {@code w} pixels. */
    protected void typedText(int x, int y, int w, int color) {
        if (typing == null) {
            return;
        }
        int caret = Mth.clamp(typing.getCursorPos(), 0, typed.length());
        int from = 0;
        while (from < caret && c.font.width(typed.substring(from, caret)) > w - 3) {
            from++;
        }
        String shown = c.font.plainSubstrByWidth(typed.substring(from), w);
        if (typing.isSelecting()) {
            int a = Mth.clamp(Math.min(typing.getCursorPos(), typing.getSelectionPos()) - from, 0, shown.length());
            int b = Mth.clamp(Math.max(typing.getCursorPos(), typing.getSelectionPos()) - from, 0, shown.length());
            int x0 = x + c.font.width(shown.substring(0, a));
            c.fill(x0 - 1, y - 1, c.font.width(shown.substring(a, b)) + 1, 10, 0x805C86B8);
        }
        c.text(shown, x, y, color);
        if ((int) (c.time * 2.5) % 2 == 0) {
            c.fill(x + c.font.width(shown.substring(0, Math.min(caret - from, shown.length()))), y - 1, 1, 10, Ink.CREAM);
        }
    }

    @Override
    public boolean charTyped(char ch, int modifiers) {
        return typing != null && typing.charTyped(ch);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (typing != null) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_TAB) {
                stopTyping(true);
            } else if (key == GLFW.GLFW_KEY_ESCAPE) {
                stopTyping(false);
            } else {
                typing.keyPressed(key);
            }
            return true;
        }
        if (key(key, scan)) {
            return true;
        }
        if (minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    /** A key of the keyboard, while nothing is being typed. */
    protected boolean key(int key, int scan) {
        return false;
    }

    // ---- notes about things ---------------------------------------------------------------

    /** Shows a note about the box under the mouse, beside it and not over it. */
    protected void tip(int x, int y, int w, int h, Component title, @Nullable Component text) {
        if (c.over(x, y, w, h)) {
            tipBox = new int[] {x, y, w, h};
            tipTitle = title;
            tipText = text;
            tipStack = ItemStack.EMPTY;
        }
    }

    /** Shows an item's own tooltip, once the mouse has rested on the box for a moment. */
    protected void tip(int x, int y, int w, int h, ItemStack item) {
        tip(x, y, w, h, item.getHoverName(), null);
        if (c.over(x, y, w, h)) {
            tipStack = item;
        }
    }

    /** Lines about what the mouse points at, beside it and inside the box given. */
    protected void beside(List<Component> lines, List<Integer> colours, int x, int y, int w, int h) {
        int bw = 0, bh = 5 + lines.size() * 10, mx = (int) c.mx, my = (int) c.my;
        for (Component line : lines) {
            bw = Math.max(bw, c.font.width(line));
        }
        bw += 9;
        int bx = mx + 9 + bw > x + w - 2 ? Math.max(x + 2, mx - 8 - bw) : mx + 9;
        int by = my + 9 + bh > y + h - 2 ? my - 8 - bh : my + 9, wide = bw;
        above(() -> {
            c.fill(bx, by, wide, bh, 0xE4081210);
            c.outline(bx, by, wide, bh, 0x9040907A);
            for (int i = 0; i < lines.size(); i++) {
                c.text(lines.get(i), bx + 5, by + 3 + i * 10, colours.get(i));
            }
        });
    }

    private void note(long now) {
        if (tipBox == null || held != null) {
            tipFor = "";
            return;
        }
        String about = tipBox[0] + "," + tipBox[1] + tipTitle.getString();
        if (!about.equals(tipFor)) {
            tipFor = about;
            tipSince = now;
        }
        if (now - tipSince < TIP_AFTER_NANOS) {
            return;
        }
        if (!tipStack.isEmpty()) {
            c.tip(tipStack);
            return;
        }
        List<FormattedCharSequence> title = c.wrap(tipTitle, 190);
        List<FormattedCharSequence> text = tipText == null ? List.of() : c.wrap(tipText, 190);
        int w = 0;
        for (FormattedCharSequence s : title) {
            w = Math.max(w, c.font.width(s));
        }
        for (FormattedCharSequence s : text) {
            w = Math.max(w, c.font.width(s));
        }
        w += 14;
        int h = 11 + title.size() * 10 + text.size() * 10 + (text.isEmpty() ? 0 : 3);
        int x = Mth.clamp(tipBox[0] + tipBox[2] / 2 - w / 2, 3, Math.max(3, wide - w - 3));
        int y = tipBox[1] + tipBox[3] + 4;
        if (y + h > high - 3) {
            y = Math.max(3, tipBox[1] - h - 4);
        }
        int top = y, wd = w;
        above(() -> {
            c.sprite("shadow", x - 3, top - 2, wd + 6, h + 6);
            c.sprite("note", x, top, wd, h);
            int ty = top + 6;
            for (FormattedCharSequence s : title) {
                c.text(s, x + 7, ty, text.isEmpty() ? Ink.CREAM : Ink.VOLTS);
                ty += 10;
            }
            ty += 3;
            for (FormattedCharSequence s : text) {
                c.text(s, x + 7, ty, Ink.CREAM);
                ty += 10;
            }
        });
    }

    // ---- the front ------------------------------------------------------------------------

    /** The case with its front plate, the title, and the keys that open the guide and close the menu. */
    protected void front(int x, int y, int w, int h, Component title) {
        c.sprite("shadow", x - 5, y - 3, w + 10, h + 10);
        c.sprite(front.box, x, y, w, h);
        c.sprite(front.plate, x + RAIL, y + RAIL, w - 2 * RAIL, h - 2 * RAIL);
        c.sprite("screw_brass_0", x + RAIL + 4, y + RAIL + 4, 6, 6);
        if (lowScrews()) {
            c.sprite("screw_brass_1", x + RAIL + 4, y + h - RAIL - 9, 6, 6);
            c.sprite("screw_brass_2", x + w - RAIL - 10, y + h - RAIL - 9, 6, 6);
        }
        write(title, x + RAIL + 15, y + RAIL + 6);
        int kx = x + w - RAIL - 21;
        new Key(this, "close", kx, y + RAIL + 3, 17, 15).icon("close").tip(Component.translatable("voltaic.menu.close"), null)
            .press(this::onClose);
        if (guidePage() != null) {
            new Key(this, "guide", kx - 19, y + RAIL + 3, 17, 15).icon("guide")
                .tip(Component.translatable("voltaic.guide.help", GuideClient.KEY.getTranslatedKeyMessage()), null)
                .press(() -> GuideClient.open(guidePage(), null));
        }
    }

    /** An item and how many of it, as in a slot. */
    protected void count(ItemStack stack, int x, int y, int n) {
        c.item(stack, x, y);
        if (n != 1) {
            above(() -> {
                String s = String.valueOf(n);
                int nx = x + 18 - c.font.width(s);
                c.text(s, nx + 1, y + 10, 0xFF1A120C);
                c.text(s, nx, y + 9, Ink.CREAM);
            });
        }
    }

    /** Whether the plate shows its lower screws: not where the controls go right into the corners. */
    protected boolean lowScrews() {
        return true;
    }

    /** A tray in the plate that holds the controls of one thing. */
    protected void group(int x, int y, int w, int h) {
        c.sprite(front.group, x, y, w, h);
    }

    protected void well(int x, int y, int w, int h) {
        c.sprite(front.well, x, y, w, h);
    }

    /** Lettering cut into the plate, or enamelled on it. */
    protected void write(Component s, int x, int y) {
        write(s.getVisualOrderText(), x, y, front.ink);
    }

    protected void write(FormattedCharSequence s, int x, int y, int color) {
        c.text(s, x, y + 1, front.under);
        c.text(s, x, y, color);
    }

    protected void writeCentred(Component s, int middle, int y, int color) {
        write(s.getVisualOrderText(), middle - c.font.width(s) / 2, y, color);
    }

    /** A picture tube {@code w} by {@code h} across its glass, in a hood 7 pixels wide; {@code picture} is clipped to it. */
    protected void tube(int x, int y, int w, int h, Runnable picture) {
        c.fill(x, y, w, h, 0xFF0B1714);
        c.clip(x, y, w, h);
        picture.run();
        c.unclip();
        c.g.flush();
        c.sprite("glass", x, y, w, h);
        c.sprite("gleam", x, y, 40, 24);
        c.sprite("hood", x - 7, y - 7, w + 14, h + 14);
    }

    protected void lamp(int x, int y, String colour, boolean on) {
        c.sprite(on ? "lamp_" + colour : "lamp_off", x, y, 9, 9);
        if (on) {
            c.sprite("glow", x - 8, y - 8, 25, 25, switch (colour) {
                case "red" -> 0xC0FF5A40;
                case "green" -> 0xC070FF80;
                case "blue" -> 0xC070A0FF;
                case "violet" -> 0xC0C090FF;
                default -> 0xC0FFB040;
            });
        }
    }

    // ---- figures --------------------------------------------------------------------------

    /** Lit figures of seven bars; see {@link Figures}. */
    protected void figures(String number, int x, int y, boolean big, int color) {
        Figures.draw(c, number, x, y, big, color);
    }

    /** A value in a window, its figures against the right edge and its unit after them. */
    protected void reading(int x, int y, int w, int h, String value, boolean big, int color) {
        c.sprite(front.window, x, y, w, h);
        Figures.value(c, x, y, w, h, value, big, color);
    }

    /**
     * A value that can be set: scroll over it to step it, click it to type another.
     *
     * @param edit what the field holds when typing begins
     */
    protected void number(Object id, int x, int y, int w, int h, String value, boolean big, int color, boolean on, String edit,
                          Consumer<String> typedIn, IntConsumer step) {
        Spot s = spot(id, x, y, w, h).wheel(step).quiet();
        if (typing(id)) {
            c.sprite("window_edit", x, y, w, h);
            typedText(x + 5, y + (h - 8) / 2, w - 9, Ink.VOLTS);
            return;
        }
        s.press(() -> type(id, edit, false, typedIn));
        c.sprite(s.hot ? front.window + "_hot" : front.window, x, y, w, h);
        Figures.value(c, x, y, w, h, value, big, on ? color : Ink.alpha(color, 0.35));
    }

    /** A line to type in; {@code hint} shows while it is empty. */
    protected Spot field(Object id, int x, int y, int w, int h, String text, Component hint, boolean live, Consumer<String> typedIn) {
        Spot s = spot(id, x, y, w, h).quiet();
        boolean edited = typing(id);
        c.sprite(edited ? "window_edit" : s.hot ? front.window + "_hot" : front.window, x, y, w, h);
        if (edited) {
            typedText(x + 5, y + (h - 8) / 2, w - 9, Ink.CREAM);
            if (typed.isEmpty()) {
                c.text(c.fit(hint, w - 12), x + 7, y + (h - 8) / 2, Ink.FAINT);
            }
        } else {
            s.press(() -> type(id, text, live, typedIn));
            c.text(text.isEmpty() ? c.fit(hint, w - 9) : c.fit(Component.literal(text), w - 9), x + 5, y + (h - 8) / 2,
                text.isEmpty() ? Ink.FAINT : Ink.CREAM);
        }
        return s;
    }

    // ---- knobs ----------------------------------------------------------------------------

    /**
     * A turning knob, 26 pixels across (18 if small), round {@code (mx, my)}. Drag it up or right to
     * turn it up, or scroll; the other button puts it back.
     *
     * @param turn    where it stands, 0 to 1 over three quarters of a turn, or in whole turns if it goes round and round
     * @param step    called with +1 or -1 for each step
     */
    protected Spot knob(Object id, int mx, int my, boolean small, double turn, boolean round, boolean on, IntConsumer step, Runnable reset) {
        int size = small ? 18 : 26, r = size / 2;
        double to = round ? turn : (Mth.clamp(turn, 0, 1) - 0.5) * 0.75;
        double at = pointing.getOrDefault(id, to);
        at += (to - at) * (1 - Math.exp(-28 * dt));
        pointing.put(id, at);
        int marks = round ? 12 : 11;
        int ink = Ink.alpha(front.ink, on ? 0.9 : 0.4);
        for (int i = 0; i < marks; i++) {
            double a = round ? 2 * Math.PI * i / marks : (i / 10.0 - 0.5) * 1.5 * Math.PI;
            boolean major = !round && i % 5 == 0;
            for (double d = r + 1.5; d < r + (major ? 4 : 2.4); d++) {
                c.fill((int) Math.floor(mx + Math.sin(a) * d), (int) Math.floor(my - Math.cos(a) * d), 1, 1, ink);
            }
        }
        Spot s = spot(id, mx - r - 2, my - r - 2, size + 4, size + 4).quiet();
        boolean hot = s.hot || held(id);
        int frame = Math.floorMod((int) Math.round(at * TURNS), TURNS);
        ResourceLocation sheet = small ? hot ? SMALL_HOT : SMALL : hot ? KNOB_HOT : KNOB;
        c.cell(sheet, frame % 8, frame / 8, size, size, 8, 5, mx - r, my - r, on ? 0xFFFFFFFF : 0xFFB0B0B0);
        IntConsumer detent = n -> {
            click(1.9f, 0.08f);
            step.accept(n);
        };
        return s.wheel(detent).second(reset).drag((dx, dy, x, y) -> {
            double pull = pulled.getOrDefault(id, 0.0) + dx - dy;
            int steps = (int) (pull / 4);
            pulled.put(id, pull - steps * 4);
            for (int i = 0; i < Math.abs(steps); i++) {
                detent.accept(Integer.signum(steps));
            }
        });
    }
}
