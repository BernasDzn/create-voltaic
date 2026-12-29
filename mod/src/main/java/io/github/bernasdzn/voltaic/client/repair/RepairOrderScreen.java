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
package io.github.bernasdzn.voltaic.client.repair;

import com.mojang.blaze3d.platform.Window;
import com.mojang.math.Axis;
import io.github.bernasdzn.voltaic.client.guide.GuideClient;
import io.github.bernasdzn.voltaic.client.gui.Front;
import io.github.bernasdzn.voltaic.client.gui.Ink;
import io.github.bernasdzn.voltaic.client.gui.Key;
import io.github.bernasdzn.voltaic.client.gui.PanelScreen;
import io.github.bernasdzn.voltaic.content.repair.RepairOrderBlock.Stage;
import io.github.bernasdzn.voltaic.content.repair.RepairOrderBlockEntity;
import io.github.bernasdzn.voltaic.network.RepairPayPayload;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** The paper on a {@link RepairOrderBlockEntity}: what its owner writes, what is to be seen working, and the pay. */
public class RepairOrderScreen extends PanelScreen {
    private static final int W = 316, H = 232, PAPER = 171;
    private static final int PEN = 0xFF33281E, PALE = 0xFF85765C, RULE = 0x3885765C, TICK = 0xFF2F7A34, STAMP = 0xFFA83A2A;

    private final BlockPos pos;
    /** How far each tick is drawn, and the stamp's way down, 0 to 1. */
    private final double[] ticks = new double[16];
    private double stamped = -1;

    private RepairOrderScreen(BlockPos pos) {
        super(Component.translatable("block.voltaic.repair_order"), Front.WOOD);
        this.pos = pos;
    }

    public static void open(BlockPos pos) {
        Minecraft.getInstance().setScreen(new RepairOrderScreen(pos));
    }

    @Override
    public String guidePage() {
        return "fix/repair_jobs";
    }

    @Override
    protected int scaleFor(Window w) {
        return whole(w, W + 6, H + 6);
    }

    @Nullable
    private RepairOrderBlockEntity order() {
        return minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof RepairOrderBlockEntity be && be.job() != null
            && minecraft.player != null && minecraft.player.canInteractWithBlock(pos, 4) ? be : null;
    }

    @Override
    public void tick() {
        if (order() == null) {
            onClose();
        }
    }

    @Override
    protected void draw() {
        RepairOrderBlockEntity be = order();
        if (be == null) {
            return;
        }
        String name = be.job().toLanguageKey("repair_job");
        int x = (wide - W) / 2, y = (high - H) / 2;
        front(x, y, W, H, title);

        int px = x + RAIL + 5, py = y + RAIL + HEAD, pw = W - 2 * RAIL - 10;
        c.sprite("paper", px, py, pw, PAPER);
        c.text(Component.translatable(name), px + 10, py + 9, PEN);
        Component grade = Component.translatable("voltaic.repair.grade." + be.grade());
        c.text(grade, px + pw - 10 - c.font.width(grade), py + 9, PALE);
        c.fill(px + 10, py + 20, pw - 20, 1, 0x8085765C);

        int ty = py + 26;
        for (FormattedCharSequence line : c.wrap(Component.translatable(name + ".letter"), pw - 22)) {
            c.text(line, px + 11, ty, PEN);
            c.fill(px + 10, ty + 9, pw - 20, 1, RULE);
            ty += 10;
        }
        ty = Math.max(ty + 5, py + 78);

        Stage stage = be.stage();
        c.text(Component.translatable("voltaic.repair.when"), px + 11, ty, PALE);
        ty += 13;
        List<String> checks = be.checks();
        for (int i = 0; i < checks.size() && i < ticks.length; i++) {
            boolean held = stage != Stage.OPEN || be.held(i);
            ticks[i] = held ? Math.min(1, ticks[i] + dt * 5) : 0;
            c.fill(px + 12, ty - 1, 9, 9, 0xFFF6F1DE);
            c.outline(px + 12, ty - 1, 9, 9, PALE);
            tick(px + 13, ty - 1, ticks[i]);
            c.text(Component.translatable(name + ".check." + checks.get(i)), px + 27, ty, held ? TICK : PEN);
            ty += 12;
        }
        if (stage == Stage.PAID) {
            Component was = be.fault().equals(RepairOrderBlockEntity.NOTHING) ? Component.empty() : Component.translatable("voltaic.repair.was", Component.translatable(name + ".fault." + be.fault()));
            ty = py + PAPER - 26;
            for (FormattedCharSequence line : c.wrap(was, pw - 100)) {
                c.text(line, px + 11, ty, PEN);
                ty += 10;
            }
            stamp(px + pw - 45, py + PAPER - 24, Component.translatable("voltaic.repair.paid"));
        } else {
            stamped = 0;
        }

        int ky = y + H - RAIL - 26;
        new Key(this, "diagram", x + RAIL + 5, ky, 106, 20).icon("trace").label(Component.translatable("voltaic.repair.diagram"))
            .tip(Component.translatable("voltaic.repair.diagram"), Component.translatable("voltaic.repair.diagram.tip"))
            .press(() -> GuideClient.diagram("job_" + be.job().getPath()));
        Key pay = new Key(this, "pay", x + W - RAIL - 5 - 120, ky, 120, 20).works(stage == Stage.WORKS)
            .label(Component.translatable(stage == Stage.PAID ? "voltaic.repair.taken" : "voltaic.repair.pay"));
        if (stage == Stage.WORKS) {
            pay.cream();
        } else if (stage == Stage.OPEN) {
            pay.tip(Component.translatable("voltaic.repair.pay"), Component.translatable("voltaic.repair.pay.tip"));
        }
        pay.press(() -> {
            if (stage == Stage.WORKS) {
                PacketDistributor.sendToServer(new RepairPayPayload(pos));
            }
        });
    }

    /** A tick as a pen makes it, {@code t} of the way. */
    private void tick(int x, int y, double t) {
        if (t <= 0) {
            return;
        }
        double a = Math.min(1, t / 0.35), b = Math.max(0, (t - 0.35) / 0.65);
        c.line(x + 1, y + 4, x + 1 + 2.5 * a, y + 4 + 3 * a, 1.7, TICK);
        if (b > 0) {
            c.line(x + 3.5, y + 7, x + 3.5 + 5 * b, y + 7 - 8 * b, 1.7, TICK);
        }
    }

    /** A rubber stamp; it comes down when the pay is taken with the paper open. */
    private void stamp(int x, int y, Component text) {
        stamped = stamped < 0 ? 1 : Math.min(1, stamped + dt * 6);
        float k = (float) (1.35 + 1.2 * (1 - stamped) * (1 - stamped));
        int color = Ink.alpha(STAMP, stamped);
        c.g.pose().pushPose();
        c.g.pose().translate(x, y, 0);
        c.g.pose().mulPose(Axis.ZP.rotationDegrees(-9));
        c.g.pose().scale(k, k, 1);
        int w = c.font.width(text);
        c.outline(-w / 2 - 5, -8, w + 10, 16, color);
        c.outline(-w / 2 - 4, -7, w + 8, 14, Ink.alpha(STAMP, stamped * 0.4));
        c.text(text, -w / 2, -4, color);
        c.g.pose().popPose();
    }
}
