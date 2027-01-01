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
package io.github.bernasdzn.voltaic.client.nuclear;

import com.mojang.blaze3d.platform.Window;
import io.github.bernasdzn.voltaic.client.gui.Front;
import io.github.bernasdzn.voltaic.client.gui.Ink;
import io.github.bernasdzn.voltaic.client.gui.Key;
import io.github.bernasdzn.voltaic.client.gui.PanelScreen;
import io.github.bernasdzn.voltaic.content.nuclear.ReactorVesselBlockEntity;
import io.github.bernasdzn.voltaic.content.nuclear.ReactorVesselBlockEntity.View;
import io.github.bernasdzn.voltaic.content.nuclear.Reading;
import io.github.bernasdzn.voltaic.network.ReactorOrderPayload;
import io.github.bernasdzn.voltaic.network.ReactorOrderPayload.What;
import io.github.bernasdzn.voltaic.solver.reactor.Core;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** The board of a reactor: its core from above, place by place, what is measured in it, where its rods are, and the key of its relief valve. */
public final class ReactorScreen extends PanelScreen {
    private static final int W = 408, H = 268, CELL = 25, SIDE = 172;
    /** What the core's picture shows by colour. */
    private enum Show {
        POWER, TUBES, LEFT
    }

    private static Show show = Show.POWER;
    private final BlockPos pos;
    /** The shown figures follow what comes in from the server, which is only told now and then. */
    private float level = -1;
    private final float[] rods = new float[Core.BANKS];

    private ReactorScreen(ReactorVesselBlockEntity be) {
        super(be.getBlockState().getBlock().getName(), Front.VIOLET);
        pos = be.getBlockPos();
    }

    public static void open(ReactorVesselBlockEntity be) {
        Minecraft.getInstance().setScreen(new ReactorScreen(be));
    }

    @Override
    public String guidePage() {
        return "nuclear/reactor_vessel";
    }

    @Override
    protected int scaleFor(Window w) {
        return whole(w, W, H);
    }

    @Nullable
    private ReactorVesselBlockEntity be() {
        return minecraft != null && minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof ReactorVesselBlockEntity be ? be : null;
    }

    @Override
    public void tick() {
        if (be() == null || minecraft.player == null || minecraft.player.distanceToSqr(pos.getCenter()) > 12 * 12) {
            onClose();
        }
    }

    private static net.minecraft.network.chat.MutableComponent words(String key, Object... args) {
        return Component.translatable("voltaic.reactor." + key, args);
    }

    @Override
    protected void draw() {
        ReactorVesselBlockEntity be = be();
        if (be == null) {
            return;
        }
        View v = be.view();
        float k = (float) Math.min(1, dt * 5);
        level = level < 0 ? v.full : level + k * (v.full - level);
        for (int b = 0; b < rods.length; b++) {
            rods[b] += k * (v.rods[b] - rods[b]);
        }
        int x = (wide - W) / 2, y = (high - H) / 2;
        front(x, y, W, H, title);
        int left = x + RAIL + 6, top = y + RAIL + HEAD + 2, right = x + W - RAIL - 6, bottom = y + H - RAIL - 6;
        core(be, v, left, top);
        under(be, v, left, top + 7 * CELL + 10, bottom);
        numbers(v, right - SIDE, top, bottom);
    }

    // ---- the core from above ---------------------------------------------------------------------

    private void core(ReactorVesselBlockEntity be, View v, int x, int y) {
        int size = 7 * CELL + 6;
        well(x, y, size, size);
        boolean open = be.why() == null;
        for (int p = 0; p < Core.PLACES; p++) {
            int cx = x + 3 + Core.column(p) * CELL, cy = y + 3 + Core.row(p) * CELL, place = v.places[p];
            boolean has = View.has(place), hot = c.over(cx, cy, CELL, CELL);
            c.fill(cx + 1, cy + 1, CELL - 2, CELL - 2, 0xFF1B1A22);
            if (has) {
                double t = switch (show) {
                    case POWER -> View.power(place) / 2.5;
                    case TUBES -> (View.tube(place) - 20) / 1180.0;
                    case LEFT -> View.left(place);
                };
                int colour = show == Show.LEFT ? Ink.mix(0xFF5A4A3E, 0xFF7FD06A, t) : heat(t);
                c.fill(cx + 2, cy + 2, CELL - 4, CELL - 4, Ink.mix(colour, 0xFF000000, 0.35));
                c.fill(cx + 3, cy + 3, CELL - 6, CELL - 6, colour);
                // its rods, end on
                for (int i = 0; i < 4; i++) {
                    for (int j = 0; j < 4; j++) {
                        c.fill(cx + 4 + 5 * i, cy + 4 + 5 * j, 2, 2, Ink.mix(colour, 0xFFFFFFFF, 0.35));
                    }
                }
                if (View.broken(place) > 0) {
                    c.outline(cx + 1, cy + 1, CELL - 2, CELL - 2, Ink.BAD);
                }
            } else {
                c.outline(cx + 2, cy + 2, CELL - 4, CELL - 4, 0xFF34313F);
            }
            int bank = Core.bank(p);
            if (bank >= 0) {
                // how much of its rod is in the core
                int in = Math.round((CELL - 10) * (1 - rods[bank]));
                c.fill(cx + CELL / 2 - 2, cy + 5, 5, CELL - 10, 0xC0101018);
                c.fill(cx + CELL / 2 - 1, cy + 5, 3, in, (v.drives >> bank & 1) != 0 ? 0xFFD8DCE4 : 0xFF8A5048);
            }
            if (hot) {
                c.outline(cx, cy, CELL, CELL, open ? Ink.LIT : Ink.DIM);
                c.tip(about(be, p, place, open));
            }
            final int at = p;
            var s = spot("place" + p, cx, cy, CELL, CELL).quiet();
            if (open) {
                s.press(() -> {
                    PacketDistributor.sendToServer(new ReactorOrderPayload(pos, hasShiftDown() && !has ? What.FILL : What.PLACE, at));
                    click(0.8f, 0.3f);
                });
            }
        }
    }

    private List<Component> about(ReactorVesselBlockEntity be, int p, int place, boolean open) {
        List<Component> lines = new ArrayList<>();
        if (View.has(place)) {
            lines.add(words("place.fuel"));
            lines.add(words("place.power", Math.round(100 * View.power(place))).withStyle(ChatFormatting.GRAY));
            lines.add(words("place.tube", View.tube(place)).withStyle(ChatFormatting.GRAY));
            lines.add(words("place.left", Math.round(100 * View.left(place))).withStyle(ChatFormatting.GRAY));
            if (View.broken(place) > 0) {
                lines.add(words("place.broken").withStyle(ChatFormatting.RED));
            }
        } else {
            lines.add(words("place.empty"));
        }
        int bank = Core.bank(p);
        if (bank >= 0) {
            lines.add(words("place.bank", bank + 1, Math.round(100 * rods[bank])).withStyle(ChatFormatting.GRAY));
        }
        lines.add(open ? words(View.has(place) ? "place.take" : "place.put").withStyle(ChatFormatting.GOLD) : be.why().copy().withStyle(ChatFormatting.DARK_GRAY));
        if (open && !View.has(place)) {
            lines.add(words("place.fill").withStyle(ChatFormatting.GOLD));
        }
        return lines;
    }

    /** From dark over red and orange to white, as hot metal. */
    private static int heat(double t) {
        t = Mth.clamp(t, 0, 1);
        int[] at = {0xFF33405E, 0xFF3E7F86, 0xFF9DAE4A, 0xFFF0A836, 0xFFE8512A, 0xFFFFE8D0};
        double s = t * (at.length - 1);
        int i = (int) Math.min(at.length - 2, s);
        return Ink.mix(at[i], at[i + 1], s - i);
    }

    private void under(ReactorVesselBlockEntity be, View v, int x, int y, int bottom) {
        int each = (7 * CELL + 6 - 4) / 3;
        for (Show s : Show.values()) {
            String key = "show." + s.name().toLowerCase(java.util.Locale.ROOT);
            new Key(this, s, x + s.ordinal() * (each + 2), y, each, 15).label(words(key)).on(show == s).tip(words(key), words(key + ".note")).press(() -> show = s);
        }
        int ty = y + 19;
        for (FormattedCharSequence line : c.wrap(state(be, v), 7 * CELL + 6)) {
            if (ty + 8 <= bottom) {
                write(line, x, ty, front.faint);
            }
            ty += 9;
        }
    }

    /** The one thing that matters most now. */
    private Component state(ReactorVesselBlockEntity be, View v) {
        if (v.loaded > 0 && v.full < v.fuelTop && v.glow > 1e5) {
            return words("state.bare");
        }
        if (v.damage > 0.001) {
            return words("state.damage", Math.max(1, Math.round(100 * v.damage)));
        }
        if (v.glow > 1e6 && v.flow < 1) {
            return words("state.no_flow");
        }
        if (v.spills()) {
            return words("state.spills");
        }
        if (v.loaded == 0) {
            return words("state.no_fuel");
        }
        if (v.drives == 0) {
            return words("state.no_drives");
        }
        if (v.full < 0.8) {
            return words("state.low");
        }
        if (v.flow >= 1 && !v.closed && !v.filling) {
            return words("state.open_loop");
        }
        return be.why() == null ? words("state.can_open") : words("state.fine", v.exchangers);
    }

    // ---- what is measured ----------------------------------------------------------------------------

    private void numbers(View v, int x, int y, int bottom) {
        int ty = y;
        ty = value(v, Reading.HEAT, x, ty, true, Ink.WATTS);
        ty = value(v, Reading.NEUTRONS, x, ty, false, Ink.OTHER);
        ty = value(v, Reading.RATE, x, ty, false, v.decades > 1.5 ? Ink.BAD : Ink.OTHER);
        ty = value(v, Reading.WATER, x, ty, false, v.hot > 300 ? Ink.BAD : Ink.VOLTS);
        ty = value(v, Reading.PRESSURE, x, ty, false, v.bars > 74 ? Ink.BAD : Ink.VOLTS);
        ty = value(v, Reading.TUBES, x, ty, false, v.tube > 800 ? Ink.BAD : Ink.VOLTS);
        write(words("flow"), x, ty + 4);
        reading(x + SIDE - 88, ty, 88, 15, Math.round(v.flow) + " kg/s", false, Ink.AMPS);
        tip(x, ty, SIDE, 15, words("flow"), words("flow.note"));
        ty += 21;
        // the glass tube with the water, and the rods beside it
        int h = bottom - ty, gw = 26;
        well(x, ty, gw, h);
        int inner = h - 6, water = Math.round(inner * level), fuel = Math.round(inner * v.fuelTop);
        c.fill(x + 3, ty + 3, gw - 6, inner, 0xFF14181C);
        c.fill(x + 3, ty + 3 + inner - water, gw - 6, water, v.full < v.fuelTop ? 0xFFB8503C : 0xFF3F86C0);
        c.fill(x + 3, ty + 3 + inner - fuel, gw - 6, 1, Ink.LIT);
        tip(x, ty, gw, h, words("reading.level"), words("level.note", Math.round(100 * v.full), Math.round(100 * v.fuelTop)));
        int rx = x + gw + 6;
        for (int b = 0; b < Core.BANKS; b++) {
            int bx = rx + b * 15;
            well(bx, ty, 13, h);
            c.fill(bx + 3, ty + 3, 7, inner, 0xFF14181C);
            boolean has = (v.drives >> b & 1) != 0;
            c.fill(bx + 4, ty + 3, 5, Math.max(2, Math.round(inner * (1 - rods[b]))), has ? 0xFFC8CCD6 : 0xFF6A4440);
            tip(bx, ty, 13, h, words("rods", b + 1), has ? words("rods.note", Math.round(100 * rods[b])) : words("rods.none"));
        }
        int vx = rx + 5 * 15 + 4, vw = x + SIDE - vx;
        lamp(vx + 2, ty + 3, "amber", v.open);
        write(c.fit(words(v.open ? "valve.open" : "valve.shut"), vw - 14), vx + 14, ty + 4, front.faint);
        new Key(this, "valve", vx, ty + 16, vw, 18).label(words(v.held ? "valve.let" : "valve.hold")).on(v.held).tip(words("valve"), words("valve.note"))
            .press(() -> PacketDistributor.sendToServer(new ReactorOrderPayload(pos, What.VALVE, v.held ? 0 : 1)));
        if (v.hydrogen > 0.5) {
            lamp(vx + 2, ty + 40, "red", true);
            write(c.fit(words("hydrogen", Math.round(v.hydrogen)), vw - 14), vx + 14, ty + 41, front.faint);
            tip(vx, ty + 38, vw, 14, words("hydrogen", Math.round(v.hydrogen)), words("hydrogen.note"));
        }
    }

    private int value(View v, Reading r, int x, int y, boolean big, int colour) {
        int h = big ? 21 : 15;
        write(Component.translatable(r.key()), x, y + (h - 8) / 2);
        String text = r.text(r.value(v));
        reading(x + SIDE - 88, y, 88, h, text, big, colour);
        tip(x, y, SIDE, h, Component.translatable(r.key()), Component.translatable(r.key() + ".note"));
        return y + h + 3;
    }
}
