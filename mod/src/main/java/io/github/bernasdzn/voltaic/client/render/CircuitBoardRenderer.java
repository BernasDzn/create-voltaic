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
package io.github.bernasdzn.voltaic.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.bernasdzn.voltaic.client.board.ClientBoards;
import io.github.bernasdzn.voltaic.content.board.BoardCover;
import io.github.bernasdzn.voltaic.content.board.BoardLayout;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlock;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.content.board.PanelLayout;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.util.Placement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Draws what is on a placed circuit board, from its design: traces under the solder mask,
 * tinned pads, every part in 3D, a terminal post on every pin of the design, and the hand
 * controls as they stand. The plate is the static model.
 *
 * <p>Works in model pixels of the floor-authored model (see {@link BoardLayout}), turned the
 * way the block's state turns its model. Every material is an 8x8 cell of
 * {@code textures/block/circuit_board/parts.png} (art/tools/circuit_board/gen_circuit_board.py).
 */
public class CircuitBoardRenderer extends SafeBlockEntityRenderer<CircuitBoardBlockEntity> {
    static final ResourceLocation PARTS = ResourceLocation.fromNamespaceAndPath("voltaic",
        "textures/block/circuit_board/parts.png");

    // cells of parts.png
    static final int MASK = 0, PAD = 1, RESISTOR = 2, BAND = 3, CAP = 4, CAP_TOP = 5, EPOXY = 6, SILVER = 7,
        WINDING = 8, FERRITE = 9, BRASS = 10, RED = 11, BLUE = 12, BAKELITE = 13, STEEL = 14, KNOB = 15,
        TRACE = 16, SILK = 17, CHAR = 18, LEAD_RED = 19, LEAD_BLACK = 20, LEAD_BLUE = 21, LEAD_YELLOW = 22,
        FR2 = 23, TRIMMER = 24, PMOS = 25, GLASS = 26, LED_RED = 27, NEON = 32, VIOLET = 33, DIAL = 34,
        NEEDLE = 35, RELAY_CASE = 36, ANODE = 37, HEATER = 38, MOV = 39, WARM = 40, EMBER = 41, REDSTONE = 42,
        WHEEL = 43, OCHRE = 44, WHITE_EPOXY = 45, TAPE = 46, SLEEVE = 47, SCHOTTKY_BODY = 48, SMOKE = 49, MILKY = 50,
        DARK_SEGMENT = 51;

    private static final float TOP = (float) BoardLayout.PLATE_TOP;

    public CircuitBoardRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public boolean shouldRender(CircuitBoardBlockEntity be, Vec3 eye) {
        // a board inside a machine is not worth a thing until someone takes the wall away
        if (!super.shouldRender(be, eye)) {
            return false;
        }
        if (be.getLevel() instanceof ClientLevel level && WalledIn.hides(level, be.getBlockPos(), BlockPos.containing(eye))) {
            sound(be, be.design()); // which goes through walls
            return false;
        }
        return true;
    }

    @Override
    protected void renderSafe(CircuitBoardBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        BoardDesign d = be.design();
        if (d == null) {
            return;
        }
        BlockState state = be.getBlockState();
        ms.pushPose();
        ms.translate(0.5, 0.5, 0.5);
        ms.mulPose(Axis.YP.rotation(Placement.SURFACE_FLAT.yRotRadians(state)));
        ms.mulPose(Axis.XP.rotation(Placement.SURFACE_FLAT.xRotRadians(state)));
        ms.translate(-0.5, -0.5, -0.5);
        ms.scale(1 / 16f, 1 / 16f, 1 / 16f);
        Draw g = new Draw(ms, buffer.getBuffer(RenderType.entityCutout(PARTS)), light);
        g.skipBottom = true; // nothing on a board is seen from below

        List<Glow> glows = new ArrayList<>();
        List<Text> texts = new ArrayList<>(), lettering = List.of();
        double away = be.isVirtual() ? 0
            : Math.sqrt(be.getBlockPos().distToCenterSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()));
        sound(be, d);
        if (CircuitBoardBlock.isCovered(state)) {
            covered(be, d, state.getValue(CircuitBoardBlock.COVER), g, glows, texts);
        } else {
            Fixed fixed = fixed(be, d);
            boolean copper = TRACE_WIDTH / 16 * pixelsPerBlock() / Math.max(1, away) > LEAST_PIXELS;
            fixed.replay(g, copper);
            glows.addAll(copper ? fixed.glows : fixed.glows.subList(fixed.copperGlows, fixed.glows.size()));
            lettering = fixed.texts;
            for (int i = 0; i < d.parts().size(); i++) {
                Part p = d.parts().get(i);
                if (isFixed(p.kind())) {
                    continue;
                }
                part(g, p, be.control(i));
                more(g, p, be.control(i), be.indicator(i, 0), be.indicator(i, 1), be.packedIndicator(i),
                    be.partFailed(i) || be.burnt(), glows, texts);
            }
        }
        if (away < TEXT_DISTANCE) {
            texts.addAll(lettering);
        } else {
            texts.clear();
        }
        // text next, then everything seen through or glowing: each pass takes its own
        // buffer only once the last is done with (never keep a buffer across another's fetch)
        Font font = Minecraft.getInstance().font;
        for (Text t : texts) {
            Matrix4f m = new Matrix4f(ms.last().pose()).mul(t.matrix);
            font.drawInBatch(t.text, -font.width(t.text) * (t.centred ? 0.5f : 0f), -4, t.color, false, m, buffer,
                Font.DisplayMode.POLYGON_OFFSET, 0, light);
        }
        if (!glows.isEmpty()) {
            Draw t = new Draw(ms, buffer.getBuffer(RenderType.entityTranslucent(PARTS)), light);
            t.skipBottom = true; // glows stand on the board: a face lying on it would z-fight
            for (Glow gl : glows) {
                t.alpha = (int) Math.round(255 * Math.max(0, Math.min(1, gl.alpha)));
                t.lightOverride = gl.emissive ? LightTexture.FULL_BRIGHT : -1;
                t.tint = gl.tint;
                t.box(gl.x0, gl.y0, gl.z0, gl.x1, gl.y1, gl.z1, gl.cell);
            }
        }
        ms.popPose();
    }

    private static void sound(CircuitBoardBlockEntity be, @Nullable BoardDesign d) {
        if (d != null && d.partCount(Kind.BUZZER) > 0) {
            ClientBoards.sound(be);
        }
    }

    /**
     * The front of a covered board: the parts that come through the casing, each grown to the
     * room it has (see {@link PanelLayout}), key caps and lettering.
     */
    private static void covered(CircuitBoardBlockEntity be, BoardDesign d, BoardCover cover, Draw g, List<Glow> glows,
                                List<Text> texts) {
        PanelLayout panel = PanelLayout.of(d);
        List<Glow> partGlows = new ArrayList<>();
        List<Text> partTexts = new ArrayList<>();
        for (PanelLayout.Item item : panel.items()) {
            int i = item.index();
            Part p = d.parts().get(i);
            if (p.kind() == Kind.BUTTON) {
                keyCap(g, item, p.dir(), be.control(i) >= 0.5, texts);
                continue;
            }
            float s = (float) item.scale(), h = 1 + (s - 1) * 0.5f;
            float x = (float) item.x(), z = (float) item.z();
            g.ms.pushPose();
            g.ms.translate(x, PanelLayout.TOP, z);
            g.ms.scale(s, h, s);
            g.ms.translate(-x, -TOP, -z);
            g.refresh();
            part(g, p, be.control(i));
            more(g, p, be.control(i), be.indicator(i, 0), be.indicator(i, 1), be.packedIndicator(i),
                be.partFailed(i) || be.burnt(), partGlows, partTexts);
            g.ms.popPose();
            g.refresh();
            for (Glow gl : partGlows) {
                glows.add(new Glow(x + (gl.x0 - x) * s, PanelLayout.TOP + (gl.y0 - TOP) * h, z + (gl.z0 - z) * s,
                    x + (gl.x1 - x) * s, PanelLayout.TOP + (gl.y1 - TOP) * h, z + (gl.z1 - z) * s, gl.cell, gl.alpha, gl.emissive,
                    gl.tint));
            }
            for (Text t : partTexts) {
                Matrix4f m = new Matrix4f().translate(x, (float) PanelLayout.TOP, z).scale(s, h, s).translate(-x, -TOP, -z).mul(t.matrix);
                texts.add(new Text(t.text, m, t.color, t.centred));
            }
            partGlows.clear();
            partTexts.clear();
        }
        int ink = cover == BoardCover.BRASS || cover == BoardCover.COPPER ? 0xFF3A2412 : 0xFFF0E6CC;
        for (Part label : panel.labels()) {
            texts.add(new Text(label.text(), flat(BoardLayout.x(label.x()), PanelLayout.TOP + 0.04, BoardLayout.z(label.y()), label.dir(),
                PanelLayout.size(label) / 7), ink, PanelLayout.centred(label)));
        }
    }

    /** A push button's cap on a covered board, its label on top: ivory for numbers, red for clear and stop, else dark. */
    private static void keyCap(Draw g, PanelLayout.Item item, int dir, boolean pressed, List<Text> texts) {
        double x = item.x(), z = item.z(), hx = item.halfX(), hz = item.halfZ();
        double y = PanelLayout.TOP, top = y + (pressed ? 0.45 : 1.1);
        String label = item.label();
        boolean number = !label.isEmpty() && label.chars().allMatch(Character::isDigit);
        boolean clear = label.equals("C") || label.equals("STOP") || label.equals("RESET") || label.equals("CLEAR") || label.equals("OFF");
        g.box(x - hx, y, z - hz, x + hx, y + 0.25, z + hz, STEEL); // the well it moves in
        int cell = clear ? RED : number ? MILKY : BAKELITE;
        g.box(x - hx + 0.25, y + 0.2, z - hz + 0.25, x + hx - 0.25, top - 0.25, z + hz - 0.25, cell);
        g.box(x - hx + 0.5, top - 0.25, z - hz + 0.5, x + hx - 0.5, top, z + hz - 0.5, cell); // its raised top
        if (!label.isEmpty()) {
            boolean along = dir % 2 == 0;
            double wide = 2 * (along ? hx : hz) - 1.4, high = 2 * (along ? hz : hx) - 1.6;
            double scale = Math.min(Math.min(high / 7, 0.5), wide / Math.max(1, Minecraft.getInstance().font.width(label)));
            texts.add(new Text(label, flat(x, top + 0.03, z, dir, scale), number ? 0xFF2A241C : 0xFFF4EBD2, true));
        }
    }

    /** How many pixels a block is high on the screen from one block away. */
    private static double pixelsPerBlock() {
        return RenderSystem.getProjectionMatrix().m11() * Minecraft.getInstance().getWindow().getHeight() / 2;
    }

    /** A board's traces, some hundreds of them, aren't drawn where each would be less than so many pixels wide. */
    private static final double LEAST_PIXELS = 0.7;
    private static final double TRACE_WIDTH = 0.44;

    /** How far off the lettering on a board is still drawn, in blocks: past this it can't be read. */
    private static final double TEXT_DISTANCE = 24;

    /** Whether a part always looks the same on a given board: nothing on it moves or lights. */
    private static boolean isFixed(Kind k) {
        return switch (k) {
            case WIRE, RESISTOR, CAPACITOR, INDUCTOR, DIODE, NMOS, PMOS, JUMPER, VIA, TIE, NPN, PNP, VFET, LABEL,
                ELECTROLYTIC, RESISTOR_NETWORK, FERRITE, TRANSFORMER, QUARTZ, SCHOTTKY, BRIDGE, JFET, DARLINGTON, IGBT,
                SCR, TRIAC, TVS, OPTOCOUPLER, PHOTOTRANSISTOR, COIN_CELL -> true;
            default -> k.isIntegrated();
        };
    }

    /** The fixed parts of the boards being drawn, worked out once for each board rather than every frame. */
    private final Map<CircuitBoardBlockEntity, Fixed> fixed = new WeakHashMap<>();

    private Fixed fixed(CircuitBoardBlockEntity be, BoardDesign d) {
        List<String> melted = be.meltedCopper();
        BitSet failed = new BitSet();
        for (int i = 0; i < d.parts().size(); i++) {
            if (be.partFailed(i) && isFixed(d.parts().get(i).kind())) {
                failed.set(i);
            }
        }
        Fixed f = fixed.get(be);
        if (f == null || f.design != d || f.partCount != d.parts().size() || f.burnt != be.burnt() || !f.melted.equals(melted)
            || !f.failed.equals(failed)) {
            f = new Fixed(d, be.burnt(), List.copyOf(melted), failed);
            fixed.put(be, f);
        }
        return f;
    }

    /**
     * What stays the same on a board from frame to frame, its copper, pads, plain parts, chips
     * and pins, as quads in model pixels ready to be put in the frame's buffer. A computer's
     * boards have some hundreds of traces each.
     */
    private static final class Fixed {
        /** Floats of each quad: texture cell, normal, then four corners. */
        private static final int QUAD = 1 + 3 + 12;

        final BoardDesign design;
        final int partCount;
        final boolean burnt;
        final List<String> melted;
        final BitSet failed;
        final List<Glow> glows = new ArrayList<>();
        final List<Text> texts = new ArrayList<>();
        private float[] quads = new float[QUAD * 256];
        private int size;
        /** Up to where {@link #quads} and {@link #glows} are traces and pads. */
        private final int copperQuads, copperGlows;

        Fixed(BoardDesign d, boolean burnt, List<String> melted, BitSet failed) {
            this.design = d;
            this.partCount = d.parts().size();
            this.burnt = burnt;
            this.melted = melted;
            this.failed = failed;
            Draw g = new Draw(this);
            g.skipBottom = true;
            Set<Long> pads = new HashSet<>();
            for (Part p : d.parts()) {
                boolean gone = !melted.isEmpty() && melted.contains(io.github.bernasdzn.voltaic.content.board.CircuitCardItem.copperKey(p));
                if (p.kind() == Kind.WIRE) {
                    trace(g, p, d.layers(), gone, glows);
                } else {
                    if (gone) {
                        burntCopper(g, p);
                    }
                    for (int[] t : p.terminals()) {
                        pads.add(key(t[0], t[1]));
                    }
                }
            }
            for (Pin pin : d.pins()) {
                pads.add(key(pin.x(), pin.y()));
            }
            for (long k : pads) {
                double x = BoardLayout.x((int) (k >> 16)), z = BoardLayout.z((int) (k & 0xFFFF));
                g.top(x - 0.38, z - 0.38, x + 0.38, z + 0.38, TOP + 0.07, PAD);
            }
            copperQuads = size;
            copperGlows = glows.size();
            for (int i = 0; i < partCount; i++) {
                Part p = d.parts().get(i);
                if (isFixed(p.kind())) {
                    part(g, p, 0);
                    more(g, p, 0, 0, 0, 0, failed.get(i) || burnt, glows, texts);
                }
            }
            for (Pin pin : d.pins()) {
                pinPost(g, pin);
            }
            if (burnt) {
                g.box(5, TOP + 0.02, 6, 9.5, TOP + 0.09, 10.5, CHAR);
                g.box(8, TOP + 0.02, 8, 11.5, TOP + 0.1, 12, CHAR);
                g.box(6.5, TOP + 0.02, 9.5, 8.5, TOP + 1.2, 11, CHAR);
            }
            quads = Arrays.copyOf(quads, size);
        }

        void add(int cell, float... rest) {
            if (size + QUAD > quads.length) {
                quads = Arrays.copyOf(quads, quads.length * 2);
            }
            quads[size] = cell;
            System.arraycopy(rest, 0, quads, size + 1, QUAD - 1);
            size += QUAD;
        }

        void replay(Draw g, boolean copper) {
            float[] q = quads;
            for (int i = copper ? 0 : copperQuads; i < q.length; i += QUAD) {
                g.quad((int) q[i], q[i + 1], q[i + 2], q[i + 3], q[i + 4], q[i + 5], q[i + 6], q[i + 7], q[i + 8], q[i + 9],
                    q[i + 10], q[i + 11], q[i + 12], q[i + 13], q[i + 14], q[i + 15]);
            }
        }
    }

    private static long key(int x, int y) {
        return (long) x << 16 | y;
    }

    /**
     * A copper trace: under the mask on top (layer 0); bare on the underside (the last
     * layer), where it also shows faintly through the laminate from above; inner layers
     * don't show. A trace that melted open is a scorched gap.
     */
    private static void trace(Draw g, Part p, int layers, boolean melted, List<Glow> glows) {
        int[][] t = p.terminals();
        double ax = BoardLayout.x(t[0][0]), az = BoardLayout.z(t[0][1]);
        double bx = BoardLayout.x(t[1][0]), bz = BoardLayout.z(t[1][1]);
        double w = TRACE_WIDTH / 2;
        double x0 = Math.min(ax, bx) - w, z0 = Math.min(az, bz) - w, x1 = Math.max(ax, bx) + w, z1 = Math.max(az, bz) + w;
        if (melted) {
            if (p.layer() == 0 || p.layer() == layers - 1) {
                burntCopper(g, p);
            }
            return;
        }
        if (p.layer() == 0) {
            g.top(x0, z0, x1, z1, TOP + 0.03, TRACE);
        } else if (p.layer() == layers - 1) {
            g.bottom(x0, z0, x1, z1, -0.03, PAD);
            glows.add(new Glow(x0, TOP + 0.005, z0, x1, TOP + 0.012, z1, PAD, 0.28, false));
        }
    }

    /** Copper that melted open: a scorched blister on the board in the middle of where it was. */
    private static void burntCopper(Draw g, Part p) {
        int[][] t = p.terminals();
        double cx = BoardLayout.x((t[0][0] + t[t.length - 1][0]) / 2.0), cz = BoardLayout.z((t[0][1] + t[t.length - 1][1]) / 2.0);
        g.box(cx - 0.35, TOP, cz - 0.35, cx + 0.35, TOP + 0.06, cz + 0.35, CHAR);
    }

    private static void part(Draw g, Part p, double control) {
        int[][] t = p.terminals();
        if (t.length == 0) {
            return; // a label: nothing on leads, drawn with the text
        }
        if (p.kind() == Kind.NMOS || p.kind() == Kind.PMOS) {
            double x = BoardLayout.x(p.x()), z = BoardLayout.z(p.y());
            int cell = p.kind() == Kind.NMOS ? EPOXY : PMOS;
            g.box(x - 0.42, TOP, z - 0.42, x + 0.42, TOP + 1.1, z + 0.42, cell);
            g.box(x - 0.2, TOP + 1.1, z - 0.2, x + 0.2, TOP + 1.14, z + 0.2, SILK); // the marking dot
            return;
        }
        double ax = BoardLayout.x(t[0][0]), az = BoardLayout.z(t[0][1]);
        double bx = BoardLayout.x(t[t.length - 1][0]), bz = BoardLayout.z(t[t.length - 1][1]);
        double cx = (ax + bx) / 2, cz = (az + bz) / 2;
        boolean alongX = Math.abs(bx - ax) > Math.abs(bz - az);
        double ux = alongX ? Math.signum(bx - ax) : 0, uz = alongX ? 0 : Math.signum(bz - az);
        switch (p.kind()) {
            case RESISTOR -> {
                g.along(cx, cz, alongX, 1.15, 0.5, TOP + 0.2, TOP + 0.7, RESISTOR);
                for (int k = -1; k <= 1; k++) {
                    g.along(cx + ux * k * 0.3, cz + uz * k * 0.3, alongX, 0.12, 0.54, TOP + 0.18, TOP + 0.72, BAND);
                }
            }
            case CAPACITOR -> {
                g.box(cx - 0.42, TOP, cz - 0.42, cx + 0.42, TOP + 1.2, cz + 0.42, CAP);
                g.box(cx - 0.36, TOP + 1.2, cz - 0.36, cx + 0.36, TOP + 1.24, cz + 0.36, CAP_TOP);
            }
            case INDUCTOR -> {
                g.along(cx, cz, alongX, 1.1, 0.75, TOP + 0.1, TOP + 0.85, WINDING);
                g.along(cx, cz, alongX, 1.3, 0.3, TOP + 0.33, TOP + 0.62, FERRITE);
            }
            case DIODE -> {
                g.along(cx, cz, alongX, 1.0, 0.4, TOP + 0.2, TOP + 0.6, EPOXY);
                // the band marks the cathode, the second point
                g.along(cx + ux * 0.32, cz + uz * 0.32, alongX, 0.14, 0.44, TOP + 0.18, TOP + 0.62, SILVER);
            }
            case JUMPER -> g.arc(new Vec3(ax, TOP + 0.1, az), new Vec3(bx, TOP + 0.1, bz), 0.9, 0.13, LEAD_YELLOW);
            case VIA, TIE -> g.box(ax - 0.3, TOP, az - 0.3, ax + 0.3, TOP + 0.09, az + 0.3, SILVER);
            case SWITCH -> {
                g.along(cx, cz, alongX, 1.1, 0.8, TOP, TOP + 0.65, BAKELITE);
                g.box(cx - 0.18, TOP + 0.65, cz - 0.18, cx + 0.18, TOP + 0.85, cz + 0.18, STEEL);
                // the bat leans towards the second point when closed
                double s = control >= 0.5 ? 1 : -1;
                g.prism(new Vec3(cx, TOP + 0.8, cz),
                    new Vec3(cx + ux * 0.45 * s, TOP + 1.75, cz + uz * 0.45 * s), 0.11, STEEL);
            }
            case BUTTON -> {
                g.box(cx - 0.48, TOP, cz - 0.48, cx + 0.48, TOP + 0.5, cz + 0.48, BAKELITE);
                double top = TOP + (control >= 0.5 ? 0.62 : 0.9);
                g.box(cx - 0.3, TOP + 0.5, cz - 0.3, cx + 0.3, top, cz + 0.3, RED);
            }
            case POT -> {
                double wx = BoardLayout.x(t[1][0]), wz = BoardLayout.z(t[1][1]);
                g.box(wx - 0.85, TOP, wz - 0.85, wx + 0.85, TOP + 0.6, wz + 0.85, TRIMMER);
                g.ms.pushPose();
                g.ms.translate(wx, 0, wz);
                // 270 degrees of travel, from the first end round to the other
                g.ms.mulPose(Axis.YP.rotationDegrees((float) (135 - 270 * control)));
                g.refresh();
                g.box(-0.5, TOP + 0.6, -0.5, 0.5, TOP + 1.3, 0.5, KNOB);
                g.box(-0.07, TOP + 1.3, 0, 0.07, TOP + 1.34, 0.5, EPOXY);
                g.ms.popPose();
                g.refresh();
            }
            default -> {}
        }
    }

    /** A box drawn see-through ({@code emissive} false: glass) or glowing at full brightness. */
    private record Glow(double x0, double y0, double z0, double x1, double y1, double z1, int cell, double alpha,
                        boolean emissive, int tint) {
        Glow(double x0, double y0, double z0, double x1, double y1, double z1, int cell, double alpha, boolean emissive) {
            this(x0, y0, z0, x1, y1, z1, cell, alpha, emissive, 0xFFFFFF);
        }
    }

    /** Text lying on the board (silkscreen, a digit in a window), placed by {@code matrix} in model pixels. */
    private record Text(String text, Matrix4f matrix, int color, boolean centred) {}

    /**
     * The newer parts, drawn from their footprint: (cx, cz) the body's middle, (ux, uz) the
     * model step along the part's direction and (vx, vz) across it. {@code a}, {@code b}
     * are what the part shows (see Board#takeIndicators), {@code packed} the same for one that
     * shows several LEDs, {@code control} where its hand control stands.
     */
    private static void more(Draw g, Part p, double control, float a, float b, int packed, boolean failed, List<Glow> glows,
                             List<Text> texts) {
        Kind k = p.kind();
        if (k.ordinal() < Kind.LED.ordinal()) {
            return;
        }
        double[] c = CircuitBoardBlockEntity.bodyCentre(p);
        double cx = c[0], cz = c[1];
        int[] o = p.point(0, 0), al = p.point(1, 0), ac = p.point(0, 1);
        double ux = BoardLayout.x(al[0]) - BoardLayout.x(o[0]), uz = BoardLayout.z(al[1]) - BoardLayout.z(o[1]);
        double vx = BoardLayout.x(ac[0]) - BoardLayout.x(o[0]), vz = BoardLayout.z(ac[1]) - BoardLayout.z(o[1]);
        boolean alongX = Math.abs(ux) > 0.5;
        switch (k) {
            case LED -> {
                int lens = LED_RED + (int) Math.max(0, Math.min(4, Math.round(p.value()) - 1));
                // off, the lens is dull, tinted plastic; lit, it shines whatever the daylight,
                // inside a see-through shell, both following how bright the LED is
                double lit = failed ? 0 : Math.max(0, Math.min(1, a));
                int shade = (int) Math.round(110 + 145 * lit);
                g.tint = shade << 16 | shade << 8 | shade;
                g.lightOverride = lit > 0.02 ? LightTexture.FULL_BRIGHT : -1;
                g.box(cx - 0.42, TOP, cz - 0.42, cx + 0.42, TOP + 0.15, cz + 0.42, lens);   // flange
                g.box(cx - 0.32, TOP + 0.15, cz - 0.32, cx + 0.32, TOP + 0.8, cz + 0.32, lens);
                g.box(cx - 0.2, TOP + 0.8, cz - 0.2, cx + 0.2, TOP + 0.95, cz + 0.2, lens);  // dome
                g.tint = 0xFFFFFF;
                g.lightOverride = -1;
                if (failed) {
                    g.box(cx - 0.1, TOP + 0.95, cz - 0.1, cx + 0.1, TOP + 0.97, cz + 0.1, CHAR);
                } else if (lit > 0.02) {
                    // a see-through shell just over the lens, as opaque as the LED is bright;
                    // open at the bottom so nothing lies flat on the board to fight it
                    glows.add(new Glow(cx - 0.48, TOP, cz - 0.48, cx + 0.48, TOP + 1.03, cz + 0.48,
                        lens, 0.6 * lit, true));
                }
            }
            case NPN, PNP -> {
                // TO-92: a half-round package, flat face toward the base lead
                g.box(cx - 0.4, TOP, cz - 0.4, cx + 0.4, TOP + 1.0, cz + 0.4, k == Kind.NPN ? EPOXY : PMOS);
                g.box(cx - 0.3 * Math.abs(vx) - 0.1, TOP + 1.0, cz - 0.3 * Math.abs(vz) - 0.1,
                    cx + 0.3 * Math.abs(vx) + 0.1, TOP + 1.03, cz + 0.3 * Math.abs(vz) + 0.1, SILK);
            }
            case VFET -> {
                // a TO-39 metal can with its tab
                g.box(cx - 0.42, TOP, cz - 0.42, cx + 0.42, TOP + 0.9, cz + 0.42, STEEL);
                g.box(cx - 0.32, TOP + 0.9, cz - 0.32, cx + 0.32, TOP + 0.95, cz + 0.32, SILVER);
                g.box(cx - ux * 0.5 - 0.08, TOP, cz - uz * 0.5 - 0.08, cx - ux * 0.5 + 0.08, TOP + 0.25,
                    cz - uz * 0.5 + 0.08, STEEL);
            }
            case TRIODE, PENTODE, THYRATRON -> {
                // a miniature tube standing on its base: plates inside a glass bulb, heater glowing at the foot
                double h = k == Kind.PENTODE ? 4.2 : 3.6;
                g.box(cx - 0.75, TOP, cz - 0.75, cx + 0.75, TOP + 0.35, cz + 0.75, BAKELITE);
                g.box(cx - 0.45 * Math.abs(vx) - 0.12, TOP + 0.6, cz - 0.45 * Math.abs(vz) - 0.12,
                    cx + 0.45 * Math.abs(vx) + 0.12, TOP + h - 0.7, cz + 0.45 * Math.abs(vz) + 0.12, ANODE);
                g.box(cx - 0.05, TOP + h - 0.7, cz - 0.05, cx + 0.05, TOP + h - 0.2, cz + 0.05, STEEL); // getter post
                if (k == Kind.THYRATRON) {
                    g.box(cx - 0.2, TOP + h - 0.3, cz - 0.2, cx + 0.2, TOP + h, cz + 0.2, SILVER); // mercury tip
                }
                glows.add(new Glow(cx - 0.68, TOP + 0.35, cz - 0.68, cx + 0.68, TOP + h, cz + 0.68, GLASS, 0.3, false));
                if (!failed && a > 0.02) {
                    glows.add(new Glow(cx - 0.12, TOP + 0.4, cz - 0.12, cx + 0.12, TOP + 0.9, cz + 0.12, HEATER,
                        Math.min(1, a), true));
                }
                if (!failed && b > 0.02) {
                    if (k == Kind.THYRATRON) {
                        glows.add(new Glow(cx - 0.6, TOP + 0.4, cz - 0.6, cx + 0.6, TOP + h - 0.1, cz + 0.6, VIOLET,
                            0.45 * Math.min(1, b), true));
                    } else {
                        glows.add(new Glow(cx - 0.45 * Math.abs(vx) - 0.14, TOP + 0.6, cz - 0.45 * Math.abs(vz) - 0.14,
                            cx + 0.45 * Math.abs(vx) + 0.14, TOP + h - 0.7, cz + 0.45 * Math.abs(vz) + 0.14, EMBER,
                            0.7 * Math.min(1, b), true));
                    }
                }
            }
            case NEON -> {
                // a little glass capsule lying along its leads, an electrode at each end
                g.along(cx - ux * 0.25, cz - uz * 0.25, alongX, 0.3, 0.12, TOP + 0.3, TOP + 0.45, STEEL);
                g.along(cx + ux * 0.25, cz + uz * 0.25, alongX, 0.3, 0.12, TOP + 0.3, TOP + 0.45, STEEL);
                double hx = (alongX ? 0.6 : 0.33), hz = (alongX ? 0.33 : 0.6);
                glows.add(new Glow(cx - hx, TOP + 0.05, cz - hz, cx + hx, TOP + 0.7, cz + hz, GLASS, 0.3, false));
                if (!failed) {
                    // the glow clings to whichever electrode is the cathode
                    if (a > 0.01) {
                        glow(glows, cx + ux * 0.25, cz + uz * 0.25, alongX, NEON, a);
                    }
                    if (b > 0.01) {
                        glow(glows, cx - ux * 0.25, cz - uz * 0.25, alongX, NEON, b);
                    }
                }
            }
            case REGULATOR -> {
                g.box(cx - 0.6, TOP, cz - 0.6, cx + 0.6, TOP + 0.3, cz + 0.6, BAKELITE);
                g.box(cx - 0.35, TOP + 0.4, cz - 0.35, cx + 0.35, TOP + 2.6, cz + 0.35, ANODE); // the cylinder cathode
                glows.add(new Glow(cx - 0.55, TOP + 0.3, cz - 0.55, cx + 0.55, TOP + 3.0, cz + 0.55, GLASS, 0.3, false));
                if (!failed && a > 0.01) {
                    glows.add(new Glow(cx - 0.42, TOP + 0.4, cz - 0.42, cx + 0.42, TOP + 0.4 + 2.2 * Math.min(1, a + 0.2),
                        cz + 0.42, VIOLET, 0.75, true));
                }
            }
            case BARRETTER, BULB -> {
                boolean bulb = k == Kind.BULB;
                g.box(cx - 0.45, TOP, cz - 0.45, cx + 0.45, TOP + 0.6, cz + 0.45, bulb ? BRASS : BAKELITE);
                g.box(cx - 0.04, TOP + 0.6, cz - 0.04, cx + 0.04, TOP + (bulb ? 1.3 : 2.2), cz + 0.04, STEEL);
                double top = bulb ? 1.9 : 2.8;
                glows.add(new Glow(cx - 0.65, TOP + 0.6, cz - 0.65, cx + 0.65, TOP + top, cz + 0.65, GLASS, 0.3, false));
                if (failed) {
                    g.box(cx - 0.1, TOP + 1.2, cz - 0.1, cx + 0.1, TOP + 1.3, cz + 0.1, CHAR);
                } else if (a > 0.02) {
                    double s = bulb ? 0.25 : 0.12;
                    glows.add(new Glow(cx - s, TOP + (bulb ? 1.1 : 0.9), cz - s, cx + s, TOP + (bulb ? 1.5 : 2.3), cz + s,
                        bulb ? WARM : EMBER, Math.min(1, a), true));
                    if (bulb) {
                        glows.add(new Glow(cx - 0.6, TOP + 0.65, cz - 0.6, cx + 0.6, TOP + top - 0.05, cz + 0.6, WARM,
                            0.35 * Math.min(1, a), true));
                    }
                }
            }
            case BUZZER -> {
                // a magnetic buzzer: a black round can (as a stepped box) with its sound hole on top
                g.box(cx - 1.1, TOP, cz - 0.8, cx + 1.1, TOP + 1.5, cz + 0.8, EPOXY);
                g.box(cx - 0.8, TOP, cz - 1.1, cx + 0.8, TOP + 1.5, cz + 1.1, EPOXY);
                g.box(cx - 0.25, TOP + 1.5, cz - 0.25, cx + 0.25, TOP + 1.53, cz + 0.25, CHAR); // the sound hole
                if (!failed && a > 0.02) {
                    // the diaphragm's buzz: the cap trembles
                    double j = 0.04 * Math.min(1, a) * ((System.currentTimeMillis() / 30) % 2 == 0 ? 1 : -1);
                    g.box(cx - 0.7 + j, TOP + 1.5, cz - 0.7, cx + 0.7 + j, TOP + 1.52, cz + 0.7, SILVER);
                }
            }
            case VARISTOR -> {
                // a disc standing on its edge across the leads
                g.box(cx - (alongX ? 0.15 : 0.5), TOP + 0.15, cz - (alongX ? 0.5 : 0.15), cx + (alongX ? 0.15 : 0.5),
                    TOP + 1.15, cz + (alongX ? 0.5 : 0.15), failed ? CHAR : MOV);
            }
            case FUSE -> {
                // a glass cartridge between two clips, its wire inside
                for (int e = -1; e <= 1; e += 2) {
                    g.along(cx + ux * 0.75 * e, cz + uz * 0.75 * e, alongX, 0.3, 0.5, TOP, TOP + 0.75, BRASS);
                }
                g.along(cx, cz, alongX, 1.2, 0.05, TOP + 0.43, TOP + 0.47, failed ? CHAR : STEEL);
                if (failed) {
                    g.along(cx, cz, alongX, 0.4, 0.3, TOP + 0.3, TOP + 0.6, CHAR);
                }
                double hx = alongX ? 0.7 : 0.25, hz = alongX ? 0.25 : 0.7;
                glows.add(new Glow(cx - hx, TOP + 0.2, cz - hz, cx + hx, TOP + 0.7, cz + hz, GLASS, 0.35, false));
            }
            case RELAY, RELAY_DPDT -> {
                double reach = k == Kind.RELAY ? 1.0 : 1.5; // the contacts' extra column
                double mx = cx + (k == Kind.RELAY ? 0 : ux * 0.5), mz = cz + (k == Kind.RELAY ? 0 : uz * 0.5);
                double hx = Math.abs(ux) * (reach + 0.4) + Math.abs(vx) * 1.4;
                double hz = Math.abs(uz) * (reach + 0.4) + Math.abs(vz) * 1.4;
                g.box(mx - hx, TOP, mz - hz, mx + hx, TOP + 0.3, mz + hz, BAKELITE);
                // the coil on its core, and the armature that rocks onto it
                double kx = cx - ux * 0.5, kz = cz - uz * 0.5;
                g.box(kx - 0.45, TOP + 0.3, kz - 0.45, kx + 0.45, TOP + 1.6, kz + 0.45, WINDING);
                double lift = a > 0.5 ? 0 : 0.3;
                g.box(kx - 0.5, TOP + 1.65 + lift, kz - 0.5, kx + 0.5 + Math.abs(ux) * (reach + 0.4),
                    TOP + 1.8 + lift, kz + 0.5 + Math.abs(uz) * (reach + 0.4), STEEL);
                for (int pole = 0; pole < (k == Kind.RELAY ? 1 : 2); pole++) {
                    double sx = cx + ux * (0.6 + pole), sz = cz + uz * (0.6 + pole);
                    g.box(sx - 0.15, TOP + 0.3, sz - 0.15, sx + 0.15, TOP + 1.4, sz + 0.15, BRASS);
                }
                glows.add(new Glow(mx - hx + 0.05, TOP + 0.3, mz - hz + 0.05, mx + hx - 0.05, TOP + 2.2,
                    mz + hz - 0.05, RELAY_CASE, 0.35, false));
                if (failed) {
                    g.box(kx - 0.2, TOP + 1.6, kz - 0.2, kx + 0.2, TOP + 1.64, kz + 0.2, CHAR);
                }
            }
            case REDSTONE_RELAY -> {
                g.along(cx, cz, alongX, 0.9, 0.3, TOP + 0.2, TOP + 0.5, STEEL);       // the reeds
                g.along(cx, cz, alongX, 0.25, 0.55, TOP + 0.1, TOP + 0.6, REDSTONE);  // the coil band
                double hx = alongX ? 0.55 : 0.2, hz = alongX ? 0.2 : 0.55;
                glows.add(new Glow(cx - hx, TOP + 0.15, cz - hz, cx + hx, TOP + 0.55, cz + hz, GLASS, 0.35, false));
                if (a > 0.5) {
                    glows.add(new Glow(cx - 0.1, TOP + 0.6, cz - 0.1, cx + 0.1, TOP + 0.65, cz + 0.1, REDSTONE, 0.9, true));
                }
            }
            case VOLTMETER, AMMETER -> {
                // a round-faced panel meter lying face up, its scale toward the first lead
                g.box(cx - 1.1, TOP, cz - 1.1, cx + 1.1, TOP + 1.2, cz + 1.1, BAKELITE);
                g.box(cx - 0.95, TOP + 1.2, cz - 0.95, cx + 0.95, TOP + 1.24, cz + 0.95, DIAL);
                g.box(cx - 0.15 - 0.6 * ux, TOP + 1.24, cz - 0.15 - 0.6 * uz, cx + 0.15 - 0.6 * ux, TOP + 1.27,
                    cz + 0.15 - 0.6 * uz, k == Kind.VOLTMETER ? RED : BLUE);
                // the needle swings from the pivot by the second lead, 100 degrees end to end
                double angle = Math.toRadians(-50 + 100 * Math.max(-0.05, Math.min(1.08, a)));
                double px = cx + 0.7 * ux, pz = cz + 0.7 * uz;
                double dirX = -ux * Math.cos(angle) + vx * Math.sin(angle);
                double dirZ = -uz * Math.cos(angle) + vz * Math.sin(angle);
                g.prism(new Vec3(px, TOP + 1.3, pz), new Vec3(px + dirX * 1.25, TOP + 1.3, pz + dirZ * 1.25), 0.04, NEEDLE);
                g.box(px - 0.12, TOP + 1.24, pz - 0.12, px + 0.12, TOP + 1.36, pz + 0.12, STEEL);
                if (failed) {
                    g.box(cx - 0.3, TOP + 1.24, cz - 0.3, cx + 0.1, TOP + 1.26, cz + 0.1, CHAR);
                }
                glows.add(new Glow(cx - 0.98, TOP + 1.24, cz - 0.98, cx + 0.98, TOP + 1.5, cz + 0.98, GLASS, 0.2, false));
            }
            case DISPLAY -> {
                // a stepping wheel in a case: the digit shows through a window on top
                double mx = cx + ux * 0.4, mz = cz + uz * 0.4;
                double hx = Math.abs(ux) * 1.0 + Math.abs(vx) * 1.2, hz = Math.abs(uz) * 1.0 + Math.abs(vz) * 1.2;
                g.box(mx - hx, TOP, mz - hz, mx + hx, TOP + 1.6, mz + hz, BAKELITE);
                g.box(mx - 0.6, TOP + 1.6, mz - 0.6, mx + 0.6, TOP + 1.63, mz + 0.6, failed ? CHAR : WHEEL);
                texts.add(new Text(String.valueOf(Math.floorMod(Math.round(a), 10)), flat(mx, TOP + 1.64, mz, p.dir(),
                    0.13), 0xFF1A1612, true));
            }
            case VARCAP -> {
                // an air-spaced variable capacitor: a brass frame, fixed half-moon vanes, and the
                // rotor vanes swinging into them on the spindle (meshed at the top of the knob's travel)
                double hx = Math.abs(ux) * 1.25 + Math.abs(vx) * 0.85, hz = Math.abs(uz) * 1.25 + Math.abs(vz) * 0.85;
                g.box(cx - hx, TOP, cz - hz, cx + hx, TOP + 0.25, cz + hz, BAKELITE);
                for (int e = -1; e <= 1; e += 2) {
                    double px = cx + ux * 1.05 * e, pz = cz + uz * 1.05 * e;
                    g.box(px - 0.12 - Math.abs(vx) * 0.6, TOP + 0.25, pz - 0.12 - Math.abs(vz) * 0.6,
                        px + 0.12 + Math.abs(vx) * 0.6, TOP + 1.9, pz + 0.12 + Math.abs(vz) * 0.6, BRASS);
                }
                for (int q = 0; q < 4; q++) { // the stator, filling the half across from the rotor at rest
                    double y = TOP + 0.45 + q * 0.34;
                    double ex = cx - vx * 0.75, ez = cz - vz * 0.75;
                    g.box(Math.min(cx, ex) - Math.abs(ux) * 0.9, y, Math.min(cz, ez) - Math.abs(uz) * 0.9,
                        Math.max(cx, ex) + Math.abs(ux) * 0.9, y + 0.06, Math.max(cz, ez) + Math.abs(uz) * 0.9, BRASS);
                }
                g.ms.pushPose();
                g.ms.translate(cx, 0, cz);
                g.ms.mulPose(Axis.YP.rotationDegrees((float) (180 * control)));
                g.refresh();
                g.box(-0.08, TOP + 0.25, -0.08, 0.08, TOP + 2.2, 0.08, STEEL); // the spindle
                for (int q = 0; q < 3; q++) {
                    double y = TOP + 0.62 + q * 0.34;
                    g.box(-0.7, y, 0, 0.7, y + 0.06, 0.7, BRASS);
                }
                g.box(-0.45, TOP + 2.0, -0.45, 0.45, TOP + 2.55, 0.45, BAKELITE); // the knob
                g.box(-0.06, TOP + 2.55, 0, 0.06, TOP + 2.58, 0.45, SILK);
                g.ms.popPose();
                g.refresh();
            }
            case COIL -> {
                // a single-layer coil on a card former between bakelite cheeks; the brass slider
                // rides a bar along the top, standing where the tapping is
                g.along(cx, cz, alongX, 2.0, 1.25, TOP + 0.3, TOP + 1.55, WINDING);
                for (int e = -1; e <= 1; e += 2) {
                    g.along(cx + ux * 1.1 * e, cz + uz * 1.1 * e, alongX, 0.2, 1.5, TOP, TOP + 2.0, BAKELITE);
                }
                g.along(cx, cz, alongX, 2.4, 0.16, TOP + 1.95, TOP + 2.1, BRASS);
                double s = -0.85 + 1.7 * Math.max(0, Math.min(1, control));
                double sx = cx + ux * s, sz = cz + uz * s;
                g.box(sx - 0.18, TOP + 1.5, sz - 0.18, sx + 0.18, TOP + 2.2, sz + 0.18, BRASS);
                g.box(sx - 0.12, TOP + 2.2, sz - 0.12, sx + 0.12, TOP + 2.5, sz + 0.12, KNOB);
            }
            case COUPLER -> {
                // a variometer: the fixed outer coil, and the inner one turning inside it on its spindle
                double hx = Math.abs(ux) * 1.2 + Math.abs(vx) * 1.0, hz = Math.abs(uz) * 1.2 + Math.abs(vz) * 1.0;
                g.box(cx - hx, TOP, cz - hz, cx + hx, TOP + 0.25, cz + hz, BAKELITE);
                g.along(cx - ux * 0.8, cz - uz * 0.8, alongX, 0.35, 1.7, TOP + 0.25, TOP + 2.0, WINDING);
                g.along(cx + ux * 0.8, cz + uz * 0.8, alongX, 0.35, 1.7, TOP + 0.25, TOP + 2.0, WINDING);
                g.ms.pushPose();
                g.ms.translate(cx, 0, cz);
                g.ms.mulPose(Axis.YP.rotationDegrees((float) (180 * control)));
                g.refresh();
                g.box(-0.6, TOP + 0.6, -0.22, 0.6, TOP + 1.65, 0.22, WINDING);
                g.box(-0.07, TOP + 0.25, -0.07, 0.07, TOP + 2.3, 0.07, STEEL);
                g.box(-0.35, TOP + 2.3, -0.35, 0.35, TOP + 2.7, 0.35, KNOB);
                g.box(-0.05, TOP + 2.7, 0, 0.05, TOP + 2.73, 0.4, SILK); // the pointer
                g.ms.popPose();
                g.refresh();
            }
            case CRYSTAL -> {
                // a cat's whisker: galena in a brass cup at the cathode end, the whisker's arm from the anode
                g.along(cx, cz, alongX, 2.3, 0.9, TOP, TOP + 0.25, BAKELITE);
                double kx = cx + ux * 0.6, kz = cz + uz * 0.6;
                g.box(kx - 0.35, TOP + 0.25, kz - 0.35, kx + 0.35, TOP + 0.75, kz + 0.35, BRASS);
                g.box(kx - 0.22, TOP + 0.75, kz - 0.22, kx + 0.22, TOP + 0.95, kz + 0.22, failed ? CHAR : STEEL);
                double px = cx - ux * 0.8, pz = cz - uz * 0.8;
                g.box(px - 0.12, TOP + 0.25, pz - 0.12, px + 0.12, TOP + 1.4, pz + 0.12, BRASS);
                g.prism(new Vec3(px, TOP + 1.35, pz), new Vec3(kx - ux * 0.2, TOP + 1.5, kz - uz * 0.2), 0.06, STEEL);
                g.prism(new Vec3(kx - ux * 0.2, TOP + 1.5, kz - uz * 0.2), new Vec3(kx, TOP + 0.97, kz), 0.025, SILVER);
                g.box(px - 0.05 - ux * 0.3, TOP + 1.3, pz - 0.05 - uz * 0.3, px + 0.05 - ux * 0.3, TOP + 1.9,
                    pz + 0.05 - uz * 0.3, KNOB); // the adjusting handle
            }
            case HEADPHONES -> {
                // a pair of telephone receivers lying on the board, their steel band arched between
                for (int e = -1; e <= 1; e += 2) {
                    double rx = cx + ux * 0.95 * e, rz = cz + uz * 0.95 * e;
                    g.box(rx - 0.55, TOP, rz - 0.55, rx + 0.55, TOP + 0.6, rz + 0.55, EPOXY);
                    g.box(rx - 0.4, TOP + 0.6, rz - 0.4, rx + 0.4, TOP + 0.66, rz + 0.4, BAKELITE);
                }
                g.arc(new Vec3(cx - ux * 0.95, TOP + 0.6, cz - uz * 0.95), new Vec3(cx + ux * 0.95, TOP + 0.6,
                    cz + uz * 0.95), 1.0, 0.07, STEEL);
                if (failed) {
                    g.box(cx + ux * 0.95 - 0.15, TOP + 0.66, cz + uz * 0.95 - 0.15, cx + ux * 0.95 + 0.15, TOP + 0.68,
                        cz + uz * 0.95 + 0.15, CHAR);
                }
            }
            case SPEAKER -> {
                // a paper cone in a pressed steel frame, facing up; the cone moves with what it plays
                double hx = Math.abs(ux) * 1.3 + Math.abs(vx) * 1.3, hz = Math.abs(uz) * 1.3 + Math.abs(vz) * 1.3;
                g.box(cx - hx, TOP, cz - hz, cx + hx, TOP + 0.25, cz + hz, STEEL);
                g.box(cx - 0.55, TOP + 0.25, cz - 0.55, cx + 0.55, TOP + 0.75, cz + 0.55, EPOXY); // the magnet
                for (int e = -1; e <= 1; e += 2) {
                    for (int f = -1; f <= 1; f += 2) {
                        g.box(cx + 1.1 * e - 0.1, TOP + 0.25, cz + 1.1 * f - 0.1, cx + 1.1 * e + 0.1, TOP + 1.3,
                            cz + 1.1 * f + 0.1, STEEL);
                    }
                }
                double j = failed || a < 0.02 ? 0
                    : 0.06 * Math.min(1, a) * ((System.currentTimeMillis() / 25) % 2 == 0 ? 1 : -1);
                g.box(cx - 1.25, TOP + 1.3, cz - 1.25, cx + 1.25, TOP + 1.4, cz + 1.25, STEEL); // the rim
                g.box(cx - 1.05, TOP + 1.0 + j, cz - 1.05, cx + 1.05, TOP + 1.32 + j, cz + 1.05, failed ? CHAR : DIAL);
                g.box(cx - 0.6, TOP + 0.8 + j, cz - 0.6, cx + 0.6, TOP + 1.36 + j, cz + 0.6, DIAL);
                g.box(cx - 0.25, TOP + 1.36 + j, cz - 0.25, cx + 0.25, TOP + 1.45 + j, cz + 0.25, EPOXY);
            }
            case RF_AMMETER -> {
                // a thermocouple meter: black bezel, cream dial marked in red; square-law scale
                g.box(cx - 1.1, TOP, cz - 1.1, cx + 1.1, TOP + 1.2, cz + 1.1, EPOXY);
                g.box(cx - 0.95, TOP + 1.2, cz - 0.95, cx + 0.95, TOP + 1.24, cz + 0.95, DIAL);
                g.box(cx - 0.25 - 0.55 * ux, TOP + 1.24, cz - 0.1 - 0.55 * uz, cx + 0.25 - 0.55 * ux, TOP + 1.27,
                    cz + 0.1 - 0.55 * uz, RED);
                double angle = Math.toRadians(-50 + 100 * Math.max(0, Math.min(1.08, a)));
                double px = cx + 0.7 * ux, pz = cz + 0.7 * uz;
                double dirX = -ux * Math.cos(angle) + vx * Math.sin(angle);
                double dirZ = -uz * Math.cos(angle) + vz * Math.sin(angle);
                g.prism(new Vec3(px, TOP + 1.3, pz), new Vec3(px + dirX * 1.25, TOP + 1.3, pz + dirZ * 1.25), 0.04, NEEDLE);
                g.box(px - 0.12, TOP + 1.24, pz - 0.12, px + 0.12, TOP + 1.36, pz + 0.12, STEEL);
                if (failed) {
                    g.box(cx - 0.3, TOP + 1.24, cz - 0.3, cx + 0.1, TOP + 1.26, cz + 0.1, CHAR);
                }
                glows.add(new Glow(cx - 0.98, TOP + 1.24, cz - 0.98, cx + 0.98, TOP + 1.5, cz + 0.98, GLASS, 0.2, false));
            }
            case KEY -> {
                // a Morse key: a brass lever on its pivot over a base, the knob at the operator's end;
                // pressed, the lever tips down onto the contact under it
                g.along(cx, cz, alongX, 2.8, 1.3, TOP, TOP + 0.35, FR2);
                double px = cx - ux * 0.9, pz = cz - uz * 0.9;          // the pivot, over the first lead
                double kx = cx + ux * 1.25, kz = cz + uz * 1.25;        // the knob, past the second
                double tx = cx + ux * 0.5, tz = cz + uz * 0.5;          // the contact
                for (int e = -1; e <= 1; e += 2) {
                    g.box(px + vx * 0.4 * e - 0.1, TOP + 0.35, pz + vz * 0.4 * e - 0.1, px + vx * 0.4 * e + 0.1,
                        TOP + 1.2, pz + vz * 0.4 * e + 0.1, BRASS);
                }
                g.box(tx - 0.15, TOP + 0.35, tz - 0.15, tx + 0.15, TOP + 0.6, tz + 0.15, SILVER);
                double down = control >= 0.5 ? 0.85 : 1.2;
                g.prism(new Vec3(px, TOP + 1.1, pz), new Vec3(kx, TOP + down + 0.2, kz), 0.11, BRASS);
                g.box(kx - 0.35, TOP + down + 0.2, kz - 0.35, kx + 0.35, TOP + down + 0.6, kz + 0.35, EPOXY);
            }
            case SPARK_GAP -> {
                // two brass balls on porcelain pillars facing each other across the gap
                g.along(cx, cz, alongX, 2.6, 0.9, TOP, TOP + 0.25, BAKELITE);
                for (int e = -1; e <= 1; e += 2) {
                    double px = cx + ux * 0.85 * e, pz = cz + uz * 0.85 * e;
                    g.box(px - 0.22, TOP + 0.25, pz - 0.22, px + 0.22, TOP + 1.4, pz + 0.22, SILK);
                    g.prism(new Vec3(px, TOP + 1.6, pz), new Vec3(cx + ux * 0.4 * e, TOP + 1.6, cz + uz * 0.4 * e),
                        0.06, BRASS);
                    double bx = cx + ux * 0.3 * e, bz = cz + uz * 0.3 * e;
                    g.box(bx - 0.2, TOP + 1.4, bz - 0.2, bx + 0.2, TOP + 1.8, bz + 0.2, BRASS);
                }
                if (!failed && a > 0.02) {
                    glows.add(new Glow(cx - 0.12, TOP + 1.45, cz - 0.12, cx + 0.12, TOP + 1.75, cz + 0.12, VIOLET,
                        Math.min(1, 0.5 + a), true));
                }
            }
            case COHERER -> {
                // a glass tube of filings between silver plugs on the first two leads, and the
                // tapper beside it on the other two: a little coil with a hammer over the tube
                double tx = cx - vx * 0.5, tz = cz - vz * 0.5;
                for (int e = -1; e <= 1; e += 2) {
                    g.along(tx + ux * 0.65 * e, tz + uz * 0.65 * e, alongX, 0.6, 0.28, TOP + 0.35, TOP + 0.6, SILVER);
                }
                g.along(tx, tz, alongX, 0.7, 0.2, TOP + 0.38, TOP + 0.5, STEEL); // the filings
                double hx = alongX ? 1.1 : 0.22, hz = alongX ? 0.22 : 1.1;
                glows.add(new Glow(tx - hx, TOP + 0.25, tz - hz, tx + hx, TOP + 0.7, tz + hz, GLASS, 0.3, false));
                double mx = cx + vx * 0.5, mz = cz + vz * 0.5;
                g.box(mx - 0.35, TOP, mz - 0.35, mx + 0.35, TOP + 0.9, mz + 0.35, WINDING);
                double lift = a > 0 ? 0 : 0.2; // down in any tick it struck (it strikes for milliseconds)
                g.prism(new Vec3(mx, TOP + 1.0, mz), new Vec3(tx, TOP + 0.9 + lift, tz), 0.06, STEEL);
                g.box(tx - 0.12, TOP + 0.75 + lift, tz - 0.12, tx + 0.12, TOP + 0.95 + lift, tz + 0.12, STEEL);
            }
            case THERMISTOR -> {
                // a tiny glass bead on two legs, a dark dab of oxide inside
                for (int e = -1; e <= 1; e += 2) {
                    g.along(cx + ux * 0.38 * e, cz + uz * 0.38 * e, alongX, 0.3, 0.1, TOP + 0.3, TOP + 0.6, SILVER);
                }
                g.box(cx - 0.3, TOP + 0.5, cz - 0.3, cx + 0.3, TOP + 1.1, cz + 0.3, failed ? CHAR : GLASS);
                g.box(cx - 0.15, TOP + 0.65, cz - 0.15, cx + 0.15, TOP + 0.95, cz + 0.15, EPOXY);
            }
            case PHOTOCELL -> {
                // a flat round disc on short legs, its face a red-brown serpentine track
                g.box(cx - 0.4, TOP + 0.3, cz - 0.4, cx + 0.4, TOP + 0.35, cz + 0.4, FR2);
                g.box(cx - 0.8, TOP + 0.35, cz - 0.4, cx + 0.8, TOP + 0.55, cz + 0.4, failed ? CHAR : BAKELITE);
                g.box(cx - 0.4, TOP + 0.35, cz - 0.8, cx + 0.4, TOP + 0.55, cz + 0.8, failed ? CHAR : BAKELITE);
                for (int s = -2; s <= 2; s++) {
                    g.along(cx + vx * 0.25 * s, cz + vz * 0.25 * s, alongX, 1.2, 0.1, TOP + 0.55, TOP + 0.6, LEAD_RED);
                }
                g.box(cx - 0.8 * ux - 0.1, TOP, cz - 0.8 * uz - 0.1, cx - 0.8 * ux + 0.1, TOP + 0.4, cz - 0.8 * uz + 0.1, SILVER);
                g.box(cx + 0.8 * ux - 0.1, TOP, cz + 0.8 * uz - 0.1, cx + 0.8 * ux + 0.1, TOP + 0.4, cz + 0.8 * uz + 0.1, SILVER);
            }
            case PHOTODIODE -> {
                // a small dark square package with a lighter window, the cathode end marked
                g.box(cx - 0.55, TOP + 0.15, cz - 0.55, cx + 0.55, TOP + 0.7, cz + 0.55, EPOXY);
                g.box(cx - 0.3, TOP + 0.7, cz - 0.3, cx + 0.3, TOP + 0.74, cz + 0.3, failed ? CHAR : BLUE);
                g.along(cx + ux * 0.48, cz + uz * 0.48, alongX, 0.07, 0.56, TOP + 0.68, TOP + 0.72, SILVER);
                for (int e = -1; e <= 1; e += 2) {
                    g.box(cx + ux * 0.9 * e - 0.1, TOP, cz + uz * 0.9 * e - 0.1, cx + ux * 0.9 * e + 0.1, TOP + 0.35,
                        cz + uz * 0.9 * e + 0.1, SILVER);
                }
            }
            case MICROPHONE -> {
                // a round black capsule (as a stepped box) with a silver grille ring on its face
                g.box(cx - 1.1, TOP, cz - 0.8, cx + 1.1, TOP + 1.2, cz + 0.8, failed ? CHAR : BAKELITE);
                g.box(cx - 0.8, TOP, cz - 1.1, cx + 0.8, TOP + 1.2, cz + 1.1, failed ? CHAR : BAKELITE);
                g.box(cx - 0.85, TOP + 1.2, cz - 0.55, cx + 0.85, TOP + 1.26, cz + 0.55, SILVER);
                g.box(cx - 0.55, TOP + 1.2, cz - 0.85, cx + 0.55, TOP + 1.26, cz + 0.85, SILVER);
                g.box(cx - 0.5, TOP + 1.26, cz - 0.5, cx + 0.5, TOP + 1.3, cz + 0.5, EPOXY); // the grille's dark centre
                if (!failed && a > 0.01) {
                    // the diaphragm trembles with the sound
                    double j = 0.05 * Math.min(1, a * 10) * ((System.currentTimeMillis() / 30) % 2 == 0 ? 1 : -1);
                    g.box(cx - 0.3 + j, TOP + 1.3, cz - 0.3, cx + 0.3 + j, TOP + 1.33, cz + 0.3, SILVER);
                }
            }
            case SEARCH_COIL -> {
                // a flat ring of copper winding round the span: four bars and four corners, a hole in the middle
                double r = 1.15, w = 0.3;
                g.box(cx - r, TOP + 0.1, cz - r, cx + r, TOP + 0.45, cz - r + w, WINDING);
                g.box(cx - r, TOP + 0.1, cz + r - w, cx + r, TOP + 0.45, cz + r, WINDING);
                g.box(cx - r, TOP + 0.1, cz - r + w, cx - r + w, TOP + 0.45, cz + r - w, WINDING);
                g.box(cx + r - w, TOP + 0.1, cz - r + w, cx + r, TOP + 0.45, cz + r - w, WINDING);
                g.box(cx - r + w, TOP + 0.1, cz - r + w, cx - r + w + 0.05, TOP + 0.45, cz + r - w, BRASS);
                for (int e = -1; e <= 1; e += 2) {
                    g.box(cx + ux * 1.0 * e - 0.1, TOP, cz + uz * 1.0 * e - 0.1, cx + ux * 1.0 * e + 0.1, TOP + 0.2,
                        cz + uz * 1.0 * e + 0.1, SILVER);
                }
            }
            case ELECTROLYTIC -> {
                // a radial can in its sleeve, aluminium at the top, the stripe down the negative side
                g.box(cx - 0.52, TOP, cz - 0.36, cx + 0.52, TOP + 1.9, cz + 0.36, failed ? CHAR : SLEEVE);
                g.box(cx - 0.36, TOP, cz - 0.52, cx + 0.36, TOP + 1.9, cz + 0.52, failed ? CHAR : SLEEVE);
                g.box(cx - 0.34, TOP + 1.9, cz - 0.34, cx + 0.34, TOP + 1.94, cz + 0.34, failed ? CHAR : CAP_TOP);
                double sx = cx + ux * 0.5, sz = cz + uz * 0.5;
                g.along(sx, sz, alongX, 0.07, 0.4, TOP + 0.1, TOP + 1.8, SILK);
                if (failed) { // the vent has opened
                    g.box(cx - 0.25, TOP + 1.94, cz - 0.05, cx + 0.25, TOP + 2.15, cz + 0.05, CAP_TOP);
                }
            }
            case RESISTOR_NETWORK -> {
                g.along(cx, cz, alongX, 8.7, 0.55, TOP + 0.25, TOP + 1.5, failed ? CHAR : OCHRE);
                double sx = cx - ux * 4, sz = cz - uz * 4; // the dot over COM
                g.box(sx - 0.15, TOP + 1.5, sz - 0.15, sx + 0.15, TOP + 1.53, sz + 0.15, SILK);
                pins(g, p, TOP + 0.3);
            }
            case FERRITE -> {
                g.along(cx, cz, alongX, 1.0, 0.1, TOP + 0.3, TOP + 0.4, SILVER);
                g.along(cx, cz, alongX, 0.75, 0.6, TOP + 0.05, TOP + 0.65, failed ? CHAR : FERRITE);
            }
            case TRANSFORMER -> {
                // laminated iron round a taped bobbin, a bobbin cheek each side
                double hx = Math.abs(ux) * 1.35 + Math.abs(vx) * 1.4, hz = Math.abs(uz) * 1.35 + Math.abs(vz) * 1.4;
                g.box(cx - hx, TOP, cz - hz, cx + hx, TOP + 0.3, cz + hz, BAKELITE);
                g.box(cx - hx + 0.1, TOP + 0.3, cz - hz + 0.1, cx + hx - 0.1, TOP + 0.75, cz + hz - 0.1, FERRITE);
                g.box(cx - hx + 0.1, TOP + 1.75, cz - hz + 0.1, cx + hx - 0.1, TOP + 2.2, cz + hz - 0.1, FERRITE);
                for (int e = -1; e <= 1; e += 2) {
                    g.along(cx + ux * 1.05 * e, cz + uz * 1.05 * e, alongX, 0.4, 2.6, TOP + 0.75, TOP + 1.75, FERRITE);
                }
                g.along(cx, cz, alongX, 1.7, 2.75, TOP + 0.75, TOP + 1.75, failed ? CHAR : TAPE);
                pins(g, p, TOP + 0.25);
            }
            case QUARTZ -> {
                // a low steel can on its two leads
                g.along(cx, cz, alongX, 2.1, 0.85, TOP, TOP + 0.12, SILVER);
                g.along(cx, cz, alongX, 1.9, 0.65, TOP + 0.12, TOP + 0.95, failed ? CHAR : STEEL);
                pins(g, p, TOP + 0.1);
            }
            case SCHOTTKY, TVS -> {
                g.along(cx, cz, alongX, 1.0, 0.1, TOP + 0.33, TOP + 0.43, SILVER);
                g.along(cx, cz, alongX, 0.8, 0.5, TOP + 0.13, TOP + 0.63, failed ? CHAR : SCHOTTKY_BODY);
                // a Schottky's band marks its cathode; a two-way suppressor's is in the middle
                double off = k == Kind.SCHOTTKY ? 0.25 : 0;
                g.along(cx + ux * off, cz + uz * off, alongX, 0.13, 0.54, TOP + 0.11, TOP + 0.65,
                    k == Kind.SCHOTTKY ? SILVER : BLUE);
            }
            case BRIDGE -> {
                g.box(cx - 1.25, TOP + 0.25, cz - 1.25, cx + 1.25, TOP + 1.3, cz + 1.25, failed ? CHAR : EPOXY);
                double sx = cx - ux * 0.8 - vx * 0.8, sz = cz - uz * 0.8 - vz * 0.8; // + at the first lead
                g.box(sx - 0.25, TOP + 1.3, sz - 0.07, sx + 0.25, TOP + 1.33, sz + 0.07, SILK);
                g.box(sx - 0.07, TOP + 1.3, sz - 0.25, sx + 0.07, TOP + 1.33, sz + 0.25, SILK);
                sx = cx + ux * 0.8 + vx * 0.8;
                sz = cz + uz * 0.8 + vz * 0.8;
                g.box(sx - 0.25, TOP + 1.3, sz - 0.07, sx + 0.25, TOP + 1.33, sz + 0.07, SILK);
                pins(g, p, TOP + 0.3);
            }
            case JFET -> {
                g.box(cx - 0.4, TOP, cz - 0.4, cx + 0.4, TOP + 1.0, cz + 0.4, failed ? CHAR : EPOXY);
                g.box(cx - 0.12, TOP + 1.0, cz - 0.12, cx + 0.12, TOP + 1.03, cz + 0.12, LEAD_BLUE);
            }
            case DARLINGTON, SCR, TRIAC, IGBT -> {
                // a power package standing on its leads, its metal tab at the back (away from the gate)
                power(g, cx, cz, ux, uz, k == Kind.IGBT ? 1.3 : 1.0, k != Kind.IGBT, failed);
                for (int[] pt : p.terminals()) {
                    double lx = BoardLayout.x(pt[0]), lz = BoardLayout.z(pt[1]);
                    g.box(Math.min(lx, cx) - 0.07, TOP + 0.05, Math.min(lz, cz) - 0.07, Math.max(lx, cx) + 0.07,
                        TOP + 0.17, Math.max(lz, cz) + 0.07, SILVER);
                }
            }
            case POLYFUSE -> {
                // a dipped disc on edge; tripped, it is hot enough to glow a little
                double hx = alongX ? 0.55 : 0.17, hz = alongX ? 0.17 : 0.55;
                g.box(cx - hx, TOP + 0.2, cz - hz, cx + hx, TOP + 1.3, cz + hz, failed ? CHAR : OCHRE);
                if (!failed && a > 0.5) {
                    glows.add(new Glow(cx - hx - 0.04, TOP + 0.2, cz - hz - 0.04, cx + hx + 0.04, TOP + 1.34, cz + hz + 0.04,
                        EMBER, 0.25, true));
                }
            }
            case PHOTOTRANSISTOR -> {
                g.box(cx - 0.42, TOP, cz - 0.42, cx + 0.42, TOP + 0.15, cz + 0.42, failed ? CHAR : SMOKE);
                g.box(cx - 0.32, TOP + 0.15, cz - 0.32, cx + 0.32, TOP + 0.85, cz + 0.32, failed ? CHAR : SMOKE);
                g.box(cx - 0.2, TOP + 0.85, cz - 0.2, cx + 0.2, TOP + 1.0, cz + 0.2, failed ? CHAR : SMOKE);
            }
            case RGB_LED -> {
                // one milky lens for three LEDs: it takes the colour their light adds up to
                int r = bits(packed, 0, 8), gr = bits(packed, 8, 8), bl = bits(packed, 16, 8);
                int top = failed ? 0 : Math.max(r, Math.max(gr, bl));
                double lit = top / 255.0;
                if (top > 0) {
                    g.tint = mix(r * 255 / top, lit) << 16 | mix(gr * 255 / top, lit) << 8 | mix(bl * 255 / top, lit);
                    g.lightOverride = LightTexture.FULL_BRIGHT;
                }
                int lens = failed ? CHAR : MILKY;
                g.box(cx - 0.75, TOP + 0.1, cz - 0.55, cx + 0.75, TOP + 0.3, cz + 0.55, lens);
                g.box(cx - 0.55, TOP + 0.1, cz - 0.75, cx + 0.55, TOP + 0.3, cz + 0.75, lens);
                g.box(cx - 0.5, TOP + 0.3, cz - 0.5, cx + 0.5, TOP + 1.3, cz + 0.5, lens);
                g.box(cx - 0.32, TOP + 1.3, cz - 0.32, cx + 0.32, TOP + 1.5, cz + 0.32, lens);
                int tint = g.tint;
                g.tint = 0xFFFFFF;
                g.lightOverride = -1;
                if (lit > 0.02) {
                    glows.add(new Glow(cx - 0.62, TOP + 0.05, cz - 0.62, cx + 0.62, TOP + 1.6, cz + 0.62, MILKY,
                        0.45 * lit, true, tint));
                }
                pins(g, p, TOP + 0.15);
            }
            case SEVEN_SEGMENT -> {
                // a black block, a digit of seven bars and a point on its face; u runs along the
                // digit's width, v from its head to its foot
                double hu = 2.4, hv = 2.95;
                double hx = Math.abs(ux) * hu + Math.abs(vx) * hv, hz = Math.abs(uz) * hu + Math.abs(vz) * hv;
                g.box(cx - hx, TOP + 0.2, cz - hz, cx + hx, TOP + 1.6, cz + hz, failed ? CHAR : EPOXY);
                int lens = LED_RED + (int) Math.max(0, Math.min(4, Math.round(p.value()) - 1));
                for (int s = 0; s < 8; s++) {
                    double[] seg = SEGMENTS[s];
                    double sx = cx + ux * seg[0] + vx * seg[1], sz = cz + uz * seg[0] + vz * seg[1];
                    double qx = Math.abs(ux) * seg[2] + Math.abs(vx) * seg[3], qz = Math.abs(uz) * seg[2] + Math.abs(vz) * seg[3];
                    double lit = failed ? 0 : bits(packed, 3 * s, 3) / 7.0;
                    int shade = (int) Math.round(120 + 135 * lit);
                    g.tint = lit > 0 ? shade << 16 | shade << 8 | shade : 0xFFFFFF;
                    g.lightOverride = lit > 0 ? LightTexture.FULL_BRIGHT : -1;
                    g.top(sx - qx, sz - qz, sx + qx, sz + qz, TOP + 1.63, lit > 0 ? lens : DARK_SEGMENT);
                }
                g.tint = 0xFFFFFF;
                g.lightOverride = -1;
                pins(g, p, TOP + 0.25);
            }
            case SLIDE_SWITCH -> {
                g.along(cx, cz, alongX, 2.7, 1.0, TOP + 0.05, TOP + 0.75, STEEL);
                g.along(cx, cz, alongX, 1.6, 0.5, TOP + 0.75, TOP + 0.78, CHAR); // the slot
                double s = control >= 0.5 ? 0.4 : -0.4;
                g.along(cx + ux * s, cz + uz * s, alongX, 0.7, 0.44, TOP + 0.7, TOP + 1.35, EPOXY);
                pins(g, p, TOP + 0.1);
            }
            case COIN_CELL -> {
                // the cell in its holder, + up, a sprung strap over it
                g.box(cx - 1.75, TOP, cz - 1.45, cx + 1.75, TOP + 0.35, cz + 1.45, EPOXY);
                g.box(cx - 1.45, TOP, cz - 1.75, cx + 1.45, TOP + 0.35, cz + 1.75, EPOXY);
                g.box(cx - 1.5, TOP + 0.35, cz - 1.05, cx + 1.5, TOP + 0.75, cz + 1.05, SILVER);
                g.box(cx - 1.05, TOP + 0.35, cz - 1.5, cx + 1.05, TOP + 0.75, cz + 1.5, SILVER);
                g.along(cx - ux * 0.9, cz - uz * 0.9, alongX, 1.7, 0.45, TOP + 0.75, TOP + 0.85, BRASS);
                double sx = cx + ux * 0.55, sz = cz + uz * 0.55;
                g.box(sx - 0.35, TOP + 0.75, sz - 0.08, sx + 0.35, TOP + 0.77, sz + 0.08, NEEDLE);
                g.box(sx - 0.08, TOP + 0.75, sz - 0.35, sx + 0.08, TOP + 0.77, sz + 0.35, NEEDLE);
            }
            case REGULATOR_5V, REGULATOR_12V, REGULATOR_NEG5V, REGULATOR_ADJ, REGULATOR_3V3 -> {
                // a three-lead power package standing behind its row of leads
                power(g, cx, cz, -vx, -vz, 1.25, true, failed);
                pins(g, p, TOP + 0.35);
                texts.add(new Text(k.marking().substring(2), flat(cx + vx * 0.12, TOP + 1.94, cz + vz * 0.12, p.dir(), 0.05),
                    0xFFC8C8C0, true));
            }
            case TEMP_SENSOR, SHUNT_REFERENCE -> {
                // a small-signal package over the middle lead, the outer two leads bent out to theirs
                g.along(cx, cz, alongX, 2.1, 0.1, TOP + 0.2, TOP + 0.3, SILVER);
                g.along(cx, cz, alongX, 1.0, 0.7, TOP + 0.25, TOP + 1.25, failed ? CHAR : EPOXY);
                pins(g, p, TOP + 0.3);
                texts.add(new Text(k.marking().substring(2), flat(cx, TOP + 1.27, cz, p.dir(), 0.05), 0xFFC8C8C0, true));
            }
            case LABEL -> {
                if (!p.text().isEmpty()) {
                    texts.add(new Text(p.text(), flat(BoardLayout.x(p.x()), TOP + 0.05, BoardLayout.z(p.y()), p.dir(),
                        0.1), 0xFFECECE4, false));
                }
            }
            default -> {
                if (k.isIntegrated() || k == Kind.OPTOCOUPLER) {
                    dualInLine(g, p, ux, uz, vx, vz, failed, texts);
                }
            }
        }
    }

    /**
     * A dual in-line package: an epoxy block between the rows, gull-wing legs down to each
     * hole, a dot at the first column, and its type. (ux, uz) runs along the rows, (vx, vz)
     * across them.
     */
    private static void dualInLine(Draw g, Part p, double ux, double uz, double vx, double vz, boolean failed, List<Text> texts) {
        int[][] t = p.terminals();
        int half = t.length / 2;
        int[] c0 = p.point(0, 0), c1 = p.point(half - 1, 3);
        double ax = BoardLayout.x(c0[0]), az = BoardLayout.z(c0[1]);
        double bx = BoardLayout.x(c1[0]), bz = BoardLayout.z(c1[1]);
        double x0 = Math.min(ax, bx), x1 = Math.max(ax, bx), z0 = Math.min(az, bz), z1 = Math.max(az, bz);
        // inset across the rows (vx, vz), padded past the end leads along them (ux, uz)
        double inset = 0.45, pad = 0.4;
        double ix = Math.abs(vx) > 0.01 ? inset : 0;
        double iz = Math.abs(vz) > 0.01 ? inset : 0;
        double px = Math.abs(ux) > 0.01 ? pad : 0, pz = Math.abs(uz) > 0.01 ? pad : 0;
        double bx0 = x0 + ix - px, bx1 = x1 - ix + px, bz0 = z0 + iz - pz, bz1 = z1 - iz + pz;
        g.box(bx0, TOP + 0.25, bz0, bx1, TOP + 1.05, bz1, failed ? CHAR : p.kind() == Kind.OPTOCOUPLER ? WHITE_EPOXY : EPOXY);
        for (int[] pt : t) {
            double lx = BoardLayout.x(pt[0]), lz = BoardLayout.z(pt[1]);
            // from the hole up and in to the body's side
            double sx = Math.max(bx0, Math.min(bx1, lx)), sz = Math.max(bz0, Math.min(bz1, lz));
            g.box(Math.min(lx, sx) - 0.12, TOP, Math.min(lz, sz) - 0.12, Math.max(lx, sx) + 0.12, TOP + 0.5,
                Math.max(lz, sz) + 0.12, SILVER);
        }
        double nx = (ax + BoardLayout.x(p.point(0, 3)[0])) / 2, nz = (az + BoardLayout.z(p.point(0, 3)[1])) / 2;
        nx += ux * 0.15;
        nz += uz * 0.15;
        g.box(nx - 0.2, TOP + 1.05, nz - 0.2, nx + 0.2, TOP + 1.08, nz + 0.2,
            p.kind() == Kind.OPTOCOUPLER ? EPOXY : SILK); // the notch's dot
        double cxm = (bx0 + bx1) / 2, czm = (bz0 + bz1) / 2;
        if (p.kind().isIntegrated()) { // an 8-lead one has just room for its number
            texts.add(new Text(p.kind().marking(), flat(cxm, TOP + 1.07, czm, p.dir(), 0.06), 0xFFC8C8C0, true));
        }
    }

    /** The bars of a seven-segment digit, a to g then the point: middle and half size along (u) and across (v) it. */
    private static final double[][] SEGMENTS = {
        {0, -1.95, 0.85, 0.2}, {1.1, -1.0, 0.2, 0.75}, {1.1, 1.0, 0.2, 0.75}, {0, 1.95, 0.85, 0.2},
        {-1.1, 1.0, 0.2, 0.75}, {-1.1, -1.0, 0.2, 0.75}, {0, 0, 0.85, 0.2}, {1.85, 2.05, 0.22, 0.22}};

    /** {@code bits} bits of a packed indicator (see Kind#showsPacked). */
    private static int bits(int packed, int from, int bits) {
        return packed >> from & (1 << bits) - 1;
    }

    /** A colour channel of a lens lit {@code lit} (0..1) of the way from its own milky white to {@code to}. */
    private static int mix(int to, double lit) {
        double w = Math.min(1, 0.35 + lit);
        return (int) Math.round(255 + (Math.max(30, to) - 255) * w);
    }

    /** A leg up from every lead's hole to {@code top}. */
    private static void pins(Draw g, Part p, double top) {
        for (int[] pt : p.terminals()) {
            double lx = BoardLayout.x(pt[0]), lz = BoardLayout.z(pt[1]);
            g.box(lx - 0.12, TOP, lz - 0.12, lx + 0.12, top, lz + 0.12, SILVER);
        }
    }

    /**
     * A power package standing up: a block of epoxy {@code half} pixels each way, facing
     * against (bx, bz), with its cooling tab behind it, higher than the block when it
     * {@code tab}s out over the top.
     */
    private static void power(Draw g, double cx, double cz, double bx, double bz, double half, boolean tab, boolean failed) {
        double wx = Math.abs(bz) * half + Math.abs(bx) * 0.32, wz = Math.abs(bx) * half + Math.abs(bz) * 0.32;
        g.box(cx - wx, TOP + 0.35, cz - wz, cx + wx, TOP + 1.9, cz + wz, failed ? CHAR : EPOXY);
        if (tab) {
            double tx = cx + bx * 0.38, tz = cz + bz * 0.38;
            double hx = Math.abs(bz) * half + Math.abs(bx) * 0.09, hz = Math.abs(bx) * half + Math.abs(bz) * 0.09;
            g.box(tx - hx, TOP + 0.35, tz - hz, tx + hx, TOP + 2.8, tz + hz, STEEL);
            double ox = tx - bx * 0.1, oz = tz - bz * 0.1; // the screw hole, seen from the front
            g.box(ox - 0.2 * Math.abs(bz) - 0.01, TOP + 2.2, oz - 0.2 * Math.abs(bx) - 0.01,
                ox + 0.2 * Math.abs(bz) + 0.01, TOP + 2.55, oz + 0.2 * Math.abs(bx) + 0.01, CHAR);
        }
    }

    /** A glow around a neon electrode. */
    private static void glow(List<Glow> glows, double x, double z, boolean alongX, int cell, double a) {
        double hx = alongX ? 0.2 : 0.22, hz = alongX ? 0.22 : 0.2;
        glows.add(new Glow(x - hx, TOP + 0.2, z - hz, x + hx, TOP + 0.55, z + hz, cell, Math.min(1, 0.4 + 0.6 * a), true));
    }

    /**
     * Places text flat on the board at (x, y, z), reading along the part's direction
     * {@code dir}, glyphs {@code scale} model pixels per font pixel, facing up.
     */
    private static Matrix4f flat(double x, double y, double z, int dir, double scale) {
        int r = (dir + 1) & 3;
        float s = (float) scale;
        // text +u runs along the direction, text +v (down the glyphs) a quarter turn clockwise
        // from it; both mapped through BoardLayout's mirrored axes; the face's normal points up
        return new Matrix4f(
            -BoardDesign.DX[dir] * s, 0, -BoardDesign.DY[dir] * s, 0,
            -BoardDesign.DX[r] * s, 0, -BoardDesign.DY[r] * s, 0,
            0, -s, 0, 0,
            (float) x, (float) y, (float) z, 1);
    }

    /**
     * A pin: a brass terminal post standing on its pad, capped in its kind's colour (VCC
     * red, GND black, IN blue, OUT yellow, aerial brass, earth steel). Wires land on the cap.
     */
    private static void pinPost(Draw g, Pin pin) {
        int cap = switch (pin.kind()) {
            case VCC -> RED;
            case GND -> LEAD_BLACK;
            case IN -> LEAD_BLUE;
            case OUT -> LEAD_YELLOW;
            case AERIAL -> BRASS;
            case EARTH -> STEEL;
        };
        double x = BoardLayout.x(pin.x()), z = BoardLayout.z(pin.y());
        double top = BoardLayout.PIN_TOP;
        g.box(x - 0.3, TOP, z - 0.3, x + 0.3, top - 0.55, z + 0.3, BRASS);
        g.box(x - 0.5, top - 0.55, z - 0.5, x + 0.5, top, z + 0.5, cap);
    }

    /** Boxes and tubes into one vertex buffer, in model pixels. */
    private static final class Draw {
        final PoseStack ms;
        final VertexConsumer vc;
        final int light;
        PoseStack.Pose pose;
        int alpha = 255;
        /** Leave out the bottom face of the boxes drawn next. */
        boolean skipBottom;
        /** Colour the texture is multiplied by for the boxes drawn next (0xRRGGBB). */
        int tint = 0xFFFFFF;
        /** Light for the boxes drawn next, or -1 for the block's. */
        int lightOverride = -1;

        /** Takes the quads instead of a buffer, untransformed, or null. */
        private final Fixed record;

        Draw(PoseStack ms, VertexConsumer vc, int light) {
            this.ms = ms;
            this.vc = vc;
            this.light = light;
            this.record = null;
            refresh();
        }

        Draw(Fixed record) {
            this.ms = new PoseStack();
            this.vc = null;
            this.light = 0;
            this.record = record;
        }

        /** The top face alone of something too thin for its sides to show, facing up at {@code y}. */
        void top(double x0, double z0, double x1, double z1, double y, int cell) {
            float a = (float) x0, c = (float) z0, d = (float) x1, f = (float) z1, e = (float) y;
            quad(cell, 0, 1, 0, a, e, c, a, e, f, d, e, f, d, e, c);
        }

        /** The same, facing down. */
        void bottom(double x0, double z0, double x1, double z1, double y, int cell) {
            float a = (float) x0, c = (float) z0, d = (float) x1, f = (float) z1, b = (float) y;
            quad(cell, 0, -1, 0, a, b, c, d, b, c, d, b, f, a, b, f);
        }

        void refresh() {
            pose = ms.last();
        }

        /** A box {@code len} long on the axis, {@code wide} across, centred on (cx, cz). */
        void along(double cx, double cz, boolean alongX, double len, double wide, double y0, double y1, int cell) {
            double hx = (alongX ? len : wide) / 2, hz = (alongX ? wide : len) / 2;
            box(cx - hx, y0, cz - hz, cx + hx, y1, cz + hz, cell);
        }

        void box(double x0, double y0, double z0, double x1, double y1, double z1, int cell) {
            float a = (float) x0, b = (float) y0, c = (float) z0, d = (float) x1, e = (float) y1, f = (float) z1;
            quad(cell, 0, 1, 0, a, e, c, a, e, f, d, e, f, d, e, c);
            if (!skipBottom) {
                quad(cell, 0, -1, 0, a, b, c, d, b, c, d, b, f, a, b, f);
            }
            quad(cell, 0, 0, -1, a, b, c, a, e, c, d, e, c, d, b, c);
            quad(cell, 0, 0, 1, a, b, f, d, b, f, d, e, f, a, e, f);
            quad(cell, -1, 0, 0, a, b, c, a, b, f, a, e, f, a, e, c);
            quad(cell, 1, 0, 0, d, b, c, d, e, c, d, e, f, d, b, f);
        }

        /** A square tube of half-width {@code r} from a to b. */
        void prism(Vec3 a, Vec3 b, double r, int cell) {
            Vec3 axis = b.subtract(a);
            if (axis.lengthSqr() < 1e-8) {
                return;
            }
            axis = axis.normalize();
            Vec3 up = Math.abs(axis.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 s = axis.cross(up).normalize().scale(r);
            Vec3 t = axis.cross(s).normalize().scale(r);
            Vec3[] ring = {s.add(t), s.subtract(t), s.scale(-1).subtract(t), s.scale(-1).add(t)};
            for (int k = 0; k < 4; k++) {
                Vec3 p = ring[k], q = ring[(k + 1) % 4];
                Vec3 n = p.add(q).normalize();
                quad(cell, (float) n.x, (float) n.y, (float) n.z,
                    v(a.add(p)), v(b.add(p)), v(b.add(q)), v(a.add(q)));
            }
        }

        /** A wire bowed up {@code lift} pixels between a and b. */
        void arc(Vec3 a, Vec3 b, double lift, double r, int cell) {
            int n = 8;
            Vec3 prev = a;
            for (int k = 1; k <= n; k++) {
                double f = k / (double) n;
                Vec3 p = a.lerp(b, f).add(0, lift * 4 * f * (1 - f), 0);
                prism(prev, p, r, cell);
                prev = p;
            }
        }

        private static float[] v(Vec3 p) {
            return new float[] {(float) p.x, (float) p.y, (float) p.z};
        }

        private void quad(int cell, float nx, float ny, float nz, float[] p0, float[] p1, float[] p2, float[] p3) {
            quad(cell, nx, ny, nz, p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], p2[0], p2[1], p2[2], p3[0], p3[1], p3[2]);
        }

        private void quad(int cell, float nx, float ny, float nz,
                          float x0, float y0, float z0, float x1, float y1, float z1,
                          float x2, float y2, float z2, float x3, float y3, float z3) {
            if (record != null) {
                record.add(cell, nx, ny, nz, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3);
                return;
            }
            float u0 = ((cell % 8) * 8 + 1) / 64f, v0 = ((cell / 8) * 8 + 1) / 64f;
            float u1 = u0 + 6 / 64f, v1 = v0 + 6 / 64f;
            pose.transformNormal(nx, ny, nz, normal);
            vertex(x0, y0, z0, u0, v0);
            vertex(x1, y1, z1, u0, v1);
            vertex(x2, y2, z2, u1, v1);
            vertex(x3, y3, z3, u1, v0);
        }

        private final Vector3f normal = new Vector3f(), at = new Vector3f();

        /** In one call: a buffer takes that several times faster than a part at a time. */
        private void vertex(float x, float y, float z, float u, float v) {
            pose.pose().transformPosition(x, y, z, at);
            vc.addVertex(at.x, at.y, at.z, alpha << 24 | tint, u, v, OverlayTexture.NO_OVERLAY,
                lightOverride >= 0 ? lightOverride : light, normal.x, normal.y, normal.z);
        }
    }
}
