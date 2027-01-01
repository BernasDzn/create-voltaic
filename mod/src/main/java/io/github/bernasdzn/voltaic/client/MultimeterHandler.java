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
package io.github.bernasdzn.voltaic.client;

import io.github.bernasdzn.voltaic.client.HintPanel.Line;
import io.github.bernasdzn.voltaic.client.gui.Canvas;
import io.github.bernasdzn.voltaic.client.gui.Figures;
import io.github.bernasdzn.voltaic.client.gui.Ink;
import io.github.bernasdzn.voltaic.content.creative.CreativeParam;
import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import io.github.bernasdzn.voltaic.content.scope.ProbeTargets;
import io.github.bernasdzn.voltaic.content.tools.MultimeterItem;
import io.github.bernasdzn.voltaic.content.tools.MultimeterItem.Lead;
import io.github.bernasdzn.voltaic.content.tools.MultimeterItem.Leads;
import io.github.bernasdzn.voltaic.content.wire.WireSpoolItem;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.TerminalAim;
import io.github.bernasdzn.voltaic.grid.WireGeometry;
import io.github.bernasdzn.voltaic.network.MeterAskPayload;
import io.github.bernasdzn.voltaic.network.MeterReadingPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import static io.github.bernasdzn.voltaic.client.HintPanel.LABEL;

/**
 * The multimeter as its holder sees it: held up at the edge of the screen, its needle swinging to
 * what it reads, and its two leads hanging from the terminals they are clipped to.
 */
public final class MultimeterHandler {
    private MultimeterHandler() {}

    /** Ticks between two questions to the server, and between one and the next when something else is pointed at. */
    private static final int EVERY = 4, AT_LEAST = 1;
    private static final int W = HeldMeter.W, DIAL = HeldMeter.DIAL;
    private static final int BLACK = 0xFF26262C, RED = 0xFFC2362C;

    /** What the server last said, and what was asked about. */
    @Nullable private static MeterReadingPayload reading;
    private static BlockPos askedPos = BlockPos.ZERO;
    private static int askedTerm = MeterAskPayload.NOTHING;
    private static boolean askedExact;
    private static int sinceAsked;

    private static final HeldMeter METER = new HeldMeter(MultimeterItem.class);
    /** What the scale goes up to, in volts. */
    private static double range = 1;

    static void init() {
        NeoForge.EVENT_BUS.addListener(MultimeterHandler::onTick);
        METER.init();
    }

    public static void receive(MeterReadingPayload payload) {
        reading = payload;
    }

    // ---- asking ------------------------------------------------------------------------------

    private static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        InteractionHand hand = METER.hand(mc.player);
        if (hand == null || mc.level == null) {
            sinceAsked = EVERY;
            return;
        }
        BlockPos pos = BlockPos.ZERO;
        int term = MeterAskPayload.NOTHING;
        TerminalAim.Target at = TerminalAim.of(mc.level, mc.player, 1);
        if (at != null) {
            pos = at.pos();
            term = at.term();
        } else if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            pos = MachineFrameBlock.resolve(mc.level, hit.getBlockPos());
            term = nearest(mc.level, pos, hit.getLocation());
        }
        boolean same = pos.equals(askedPos) && term == askedTerm && at != null == askedExact;
        if (++sinceAsked >= (same ? EVERY : AT_LEAST)) {
            sinceAsked = 0;
            askedPos = pos.immutable();
            askedTerm = term;
            askedExact = at != null;
            PacketDistributor.sendToServer(new MeterAskPayload(askedPos, term, askedExact, hand == InteractionHand.OFF_HAND));
        }
    }

    /** The terminal of the block at {@code pos} nearest to a point on it, the frame's not counted. */
    private static int nearest(ClientLevel level, BlockPos pos, Vec3 to) {
        BlockState state = level.getBlockState(pos);
        int best = MeterAskPayload.NOTHING;
        if (state.getBlock() instanceof ElectricalBlock block) {
            double least = Double.MAX_VALUE;
            for (int t = 0; t < block.terminalCount(level, pos, state); t++) {
                if (block.hasTerminal(level, pos, state, t) && !block.isFrameTerminal(state, t)) {
                    double d = block.terminalBox(level, pos, state, t).getCenter().add(Vec3.atLowerCornerOf(pos)).distanceToSqr(to);
                    if (d < least) {
                        least = d;
                        best = t;
                    }
                }
            }
        }
        return best;
    }

    /** What a click with the meter would do, for the label above the hotbar. */
    static void hints(ClientLevel level, LocalPlayer player, ItemStack stack, @Nullable TerminalAim.Target at, List<Line> say) {
        Leads leads = MultimeterItem.leads(level, stack);
        Component key = Component.keybind("key.use");
        if (player.isShiftKeyDown()) {
            if (leads.any()) {
                say.add(new Line(Component.translatable("voltaic.multimeter.hint.off", key), LABEL));
            }
        } else if (at != null) {
            String what = on(leads.black(), at) || on(leads.red(), at) ? "take" : leads.black() == null ? "black" : leads.red() == null ? "red" : "move";
            say.add(new Line(Component.translatable("voltaic.multimeter.hint." + what, key), LABEL));
        }
    }

    private static boolean on(@Nullable Lead lead, TerminalAim.Target at) {
        return lead != null && lead.pos().equals(at.pos()) && lead.term() == at.term();
    }

    // ---- the leads in the world -----------------------------------------------------------------

    /** A lead as it hangs, from the terminal to the meter. */
    public record Strung(Vec3 from, Vec3 to, int colour) {}

    public static List<Strung> strung(float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        InteractionHand hand = METER.hand(mc.player);
        if (hand == null || mc.level == null) {
            return List.of();
        }
        Leads leads = MultimeterItem.leads(mc.level, mc.player.getItemInHand(hand));
        List<Strung> out = new ArrayList<>();
        Vec3 look = mc.player.getViewVector(partialTick), right = look.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = right.cross(look), eye = mc.player.getEyePosition(partialTick);
        boolean first = mc.options.getCameraType().isFirstPerson();
        // in one's own eyes the leads run to the meter at the edge of the screen, for others to the hand
        Vec3 meter = first ? eye.add(look.scale(0.62)).add(right.scale(0.56)).add(up.scale(-0.42))
            : eye.add(right.scale(0.35)).add(look.multiply(0.5, 0, 0.5)).add(0, -0.75, 0);
        for (Lead lead : new Lead[] {leads.black(), leads.red()}) {
            if (lead != null && WireSpoolItem.hasTerminal(mc.level, lead.pos(), mc.level.getBlockState(lead.pos()), lead.term())) {
                boolean red = lead == leads.red();
                out.add(new Strung(WireGeometry.anchor(mc.level, lead.pos(), lead.term()), meter.add(right.scale(red ? 0.03 : -0.03)),
                    red ? RED : BLACK));
            }
        }
        return out;
    }

    // ---- its face ----------------------------------------------------------------------------------

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        InteractionHand hand = METER.hand(mc.player);
        if (!METER.step(hand)) {
            reading = null;
            return;
        }
        if (mc.options.hideGui || mc.level == null) {
            return;
        }
        Leads leads = hand == null ? Leads.OFF : MultimeterItem.leads(mc.level, mc.player.getItemInHand(hand));
        MeterReadingPayload now = reading;
        double volts = now == null ? Double.NaN : now.volts();
        follow(volts);

        Canvas c = METER.canvas(g, delta);
        List<MeterReadingPayload.Row> rows = now == null ? List.of() : now.rows();
        boolean blank = now == null || now.title().getString().isEmpty();
        List<FormattedCharSequence> title = c.wrap(blank ? Component.translatable("voltaic.multimeter.nothing") : now.title(), W - 16);
        int names = leads.any() ? 2 : Math.min(2, title.size());
        int all = 6 + DIAL + 4 + names * 10 + 21 + (leads.any() ? 0 : 17) + rows.size() * 10 + (rows.isEmpty() ? 5 : 7);
        HeldMeter.Place place = METER.open(c, hand, "meter", all);
        int x = place.x(), y = place.y(), h = place.h();
        dial(c, x + 7, y + 6, W - 14, volts, now != null && now.hertz() > 0);
        int at = y + 6 + DIAL + 4;
        if (leads.any()) {
            lead(c, x + 8, at, BLACK, leads.black(), now);
            lead(c, x + 8, at + 10, RED, leads.red(), now);
        } else {
            for (int i = 0; i < names; i++) {
                c.text(title.get(i), x + 8, at + i * 10, blank ? Ink.DIM : Ink.CREAM);
            }
        }
        at += names * 10;
        c.sprite("window", x + 7, at, W - 14, 19);
        value(c, x + 7, at, W - 14, 19, volts, "V", true, Ink.VOLTS);
        if (now != null && now.hertz() > 0) {
            c.text(String.format(Locale.ROOT, now.hertz() < 99.5 ? "%.1f" : "%.0f", now.hertz()) + " Hz", x + 11, at + 8, Ink.DIM);
        }
        at += 21;
        if (!leads.any()) {
            int half = (W - 16) / 2;
            c.sprite("window", x + 7, at, half, 15);
            value(c, x + 7, at, half, 15, now == null ? Double.NaN : now.amps(), "A", false, Ink.AMPS);
            c.sprite("window", x + 9 + half, at, half, 15);
            value(c, x + 9 + half, at, half, 15, now == null ? Double.NaN : now.watts(), "W", false, Ink.WATTS);
            at += 17;
        }
        c.clip(x + 6, at, W - 12, Math.max(0, y + h - 5 - at));
        for (MeterReadingPayload.Row row : rows) {
            at++;
            int tone = row.tone() == MeterReadingPayload.BAD ? Ink.BAD : row.tone() == MeterReadingPayload.WARN ? Ink.WARN : Ink.CREAM;
            if (row.value().isEmpty()) {
                c.text(c.fit(row.label(), W - 16), x + 8, at, tone);
            } else {
                int vw = c.font.width(row.value());
                c.text(c.fit(row.label(), W - 20 - vw), x + 8, at, Ink.DIM);
                c.text(row.value(), x + W - 8 - vw, at, tone);
            }
            at += 9;
        }
        c.unclip();
        METER.close(c);
    }

    /** A plug in the colour of its lead, and what the lead is on. */
    private static void lead(Canvas c, int x, int y, int colour, @Nullable Lead lead, @Nullable MeterReadingPayload now) {
        c.fill(x, y, 7, 7, 0xFF0C0908);
        c.fill(x + 1, y + 1, 5, 5, colour);
        c.fill(x + 1, y + 1, 5, 1, Ink.mix(colour, 0xFFFFFFFF, 0.35));
        c.fill(x + 3, y + 3, 1, 1, 0xFFE5B963);
        ClientLevel level = Minecraft.getInstance().level;
        boolean held = lead == null && now != null && !Double.isNaN(now.volts()) && askedExact && level != null;
        int tone = lead == null ? Ink.DIM : Ink.CREAM;
        if (lead == null && !held) {
            c.text(Component.translatable("voltaic.multimeter.in_hand"), x + 11, y, tone);
            return;
        }
        // one still in the hand is held against the terminal pointed at
        String label = held ? ProbeTargets.label(level, askedPos, askedTerm) : lead.label();
        String terminal = ProbeTargets.terminal(label).getString();
        int room = c.font.width(terminal);
        c.text(c.fit(ProbeTargets.block(label), W - 31 - room), x + 11, y, tone);
        c.text(terminal, x + W - 16 - room, y, tone);
    }

    /** Four figures, as a meter has: "230.4 V", "1.250 A"; dashes where there is nothing to read. */
    private static void value(Canvas c, int x, int y, int w, int h, double v, String unit, boolean big, int colour) {
        Figures.value(c, x, y, w, h, Double.isNaN(v) ? "----" : figures(v, unit, big), big, Double.isNaN(v) ? Ink.alpha(colour, 0.4) : colour);
    }

    private static String figures(double v, String unit, boolean big) {
        double a = Math.abs(v);
        String prefix = "";
        if (a < 5e-5) {
            v = a = 0; // the last crumbs of the arithmetic are not a reading
        } else if (a >= 1e6) {
            v /= 1e6;
            prefix = "M";
        } else if (a >= 1e3) {
            v /= 1e3;
            prefix = "k";
        } else if (a < 1) {
            v *= 1e3;
            prefix = "m";
        }
        a = Math.abs(v);
        int digits = (big ? 3 : 2) - (a >= 99.95 ? 2 : a >= 9.995 ? 1 : 0);
        return String.format(Locale.ROOT, "%." + digits + "f ", v) + prefix + unit;
    }

    /** The needle follows what is read; the range follows by itself. */
    private static void follow(double volts) {
        double v = Double.isNaN(volts) || Math.abs(volts) < 5e-5 ? 0 : Math.abs(volts);
        if (v > range || v < range * 0.18) {
            double before = range;
            range = 0.01;
            for (double[] step = {2.5, 2, 2}; range < v; ) {
                // 1, 2.5, 5, 10
                double lead = range / Math.pow(10, Math.floor(Math.log10(range) + 1e-9));
                range *= lead < 1.5 ? step[0] : 2;
            }
            range = v == 0 ? before : range;
            METER.needle *= before / range;
            METER.speed *= before / range;
        }
        METER.swing(v / range);
    }

    private static void dial(Canvas c, int x, int y, int w, double volts, boolean ac) {
        c.sprite("paper", x, y, w, DIAL);
        HeldMeter.arc(c, x, y, w);
        for (int i = 0; i <= 10; i++) {
            HeldMeter.tick(c, x, y, w, i / 10.0, i % 5 == 0 ? 6 : 3);
        }
        String full = CreativeParam.si(range, "V");
        c.text("0", x + 7, y + 34, HeldMeter.PRINT);
        c.text(full, x + w - 6 - c.font.width(full), y + 34, HeldMeter.PRINT);
        c.text(ac ? "AC" : "DC", x + w / 2 - 5, y + 27, 0xFF8A7458);
        METER.needle(c, x, y, w, "meter_brow");
    }
}
