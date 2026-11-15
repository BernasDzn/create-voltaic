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

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.bernasdzn.voltaic.content.board.BoardLayout;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.util.Placement;
import java.util.HashSet;
import java.util.Set;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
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
        FR2 = 23, TRIMMER = 24, PMOS = 25;

    private static final float TOP = (float) BoardLayout.PLATE_TOP;

    public CircuitBoardRenderer(BlockEntityRendererProvider.Context context) {}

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

        Set<Long> pads = new HashSet<>();
        for (int i = 0; i < d.parts().size(); i++) {
            Part p = d.parts().get(i);
            if (p.kind() == Kind.WIRE) {
                trace(g, p);
            } else {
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
            g.box(x - 0.38, TOP, z - 0.38, x + 0.38, TOP + 0.07, z + 0.38, PAD);
        }
        for (int i = 0; i < d.parts().size(); i++) {
            part(g, d.parts().get(i), be.control(i));
        }
        for (Pin pin : d.pins()) {
            pinPost(g, pin);
        }
        if (be.burnt()) {
            g.box(5, TOP + 0.02, 6, 9.5, TOP + 0.09, 10.5, CHAR);
            g.box(8, TOP + 0.02, 8, 11.5, TOP + 0.1, 12, CHAR);
            g.box(6.5, TOP + 0.02, 9.5, 8.5, TOP + 1.2, 11, CHAR);
        }
        ms.popPose();
    }

    private static long key(int x, int y) {
        return (long) x << 16 | y;
    }

    /** A copper trace: under the mask on top (layer 0), bare on the underside (layer 1); inner layers don't show. */
    private static void trace(Draw g, Part p) {
        int[][] t = p.terminals();
        double ax = BoardLayout.x(t[0][0]), az = BoardLayout.z(t[0][1]);
        double bx = BoardLayout.x(t[1][0]), bz = BoardLayout.z(t[1][1]);
        double w = 0.22;
        if (p.layer() == 0) {
            g.box(Math.min(ax, bx) - w, TOP, Math.min(az, bz) - w, Math.max(ax, bx) + w, TOP + 0.03,
                Math.max(az, bz) + w, TRACE);
        } else if (p.layer() == 1) {
            g.box(Math.min(ax, bx) - w, -0.03, Math.min(az, bz) - w, Math.max(ax, bx) + w, 0,
                Math.max(az, bz) + w, PAD);
        }
    }

    private static void part(Draw g, Part p, double control) {
        int[][] t = p.terminals();
        if (p.kind().isTransistor()) {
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
            case VIA -> g.box(ax - 0.3, TOP, az - 0.3, ax + 0.3, TOP + 0.09, az + 0.3, SILVER);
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

    /**
     * A pin: a brass terminal post standing on its pad, capped in its kind's colour (VCC
     * red, GND black, IN blue, OUT yellow). Wires land on the cap.
     */
    private static void pinPost(Draw g, Pin pin) {
        int cap = switch (pin.kind()) {
            case VCC -> RED;
            case GND -> LEAD_BLACK;
            case IN -> LEAD_BLUE;
            case OUT -> LEAD_YELLOW;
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

        Draw(PoseStack ms, VertexConsumer vc, int light) {
            this.ms = ms;
            this.vc = vc;
            this.light = light;
            refresh();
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
            quad(cell, 0, -1, 0, a, b, c, d, b, c, d, b, f, a, b, f);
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
            float u0 = ((cell % 8) * 8 + 1) / 64f, v0 = ((cell / 8) * 8 + 1) / 64f;
            float u1 = u0 + 6 / 64f, v1 = v0 + 6 / 64f;
            Vector3f n = pose.transformNormal(nx, ny, nz, new Vector3f());
            vertex(x0, y0, z0, u0, v0, n);
            vertex(x1, y1, z1, u0, v1, n);
            vertex(x2, y2, z2, u1, v1, n);
            vertex(x3, y3, z3, u1, v0, n);
        }

        private void vertex(float x, float y, float z, float u, float v, Vector3f n) {
            vc.addVertex(pose, x, y, z).setColor(255, 255, 255, 255).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(n.x, n.y, n.z);
        }
    }
}
