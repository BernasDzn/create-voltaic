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
package io.github.bernasdzn.voltaic.client.guide;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import io.github.bernasdzn.voltaic.client.gui.Canvas;
import io.github.bernasdzn.voltaic.client.render.CableRenderer;
import io.github.bernasdzn.voltaic.grid.WireGeometry;
import io.github.bernasdzn.voltaic.guide.Bench;
import io.github.bernasdzn.voltaic.guide.GuidePage;
import io.github.bernasdzn.voltaic.guide.LiveSpec;
import io.github.bernasdzn.voltaic.guide.Numbers;
import io.github.bernasdzn.voltaic.guide.RigBench;
import io.github.bernasdzn.voltaic.guide.RigPart;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * Blocks and wires running on the page as they would in the world: the same block entities show
 * the same goggle readouts, clicking a block works it, and dragging turns the view.
 */
final class RigLive extends Live {
    private RigBench rig;
    @Nullable
    private Scene scene;
    @Nullable
    private BlockPos under;
    private double pressX;
    private double pressY;
    private double lastX;
    private double lastY;
    private int pressButton;
    private boolean moved;

    RigLive(PageMaker maker, String key, LiveSpec spec) {
        super(maker, key, spec);
    }

    @Override
    void built(Bench b) {
        rig = (RigBench) b;
        Scene old = scene;
        // looking north, so that x grows to the right and blocks facing south show their fronts
        scene = new Scene(180 + (float) spec.fields.number("yaw", -26), (float) spec.fields.number("pitch", 28),
            (float) spec.fields.number("zoom", 1));
        for (RigBench.Placed p : rig.plan().blocks) {
            scene.put(p.pos(), p.state());
        }
        scene.frame();
        if (spec.fields.has("wall")) {
            String wall = spec.fields.get("wall", "");
            scene.wall(RigBench.state(wall.isEmpty() ? "create:andesite_casing" : wall));
        }
        String floor = spec.fields.get("floor", "");
        if (floor.isEmpty()) {
            scene.floor(Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(
                net.minecraft.world.level.block.SlabBlock.TYPE,
                net.minecraft.world.level.block.state.properties.SlabType.TOP),
                Blocks.POLISHED_ANDESITE_SLAB.defaultBlockState().setValue(
                    net.minecraft.world.level.block.SlabBlock.TYPE,
                    net.minecraft.world.level.block.state.properties.SlabType.TOP));
        } else if (!floor.equals("none")) {
            BlockState s = RigBench.state(floor);
            scene.floor(s, s);
        }
        if (old != null) {
            scene.yaw = old.yaw;
            scene.pitch = old.pitch;
            scene.zoom = old.zoom;
        }
        push();
    }

    /** Gives the block entities what the circuit now does, as the server would. */
    private void push() {
        for (RigPart p : rig.parts()) {
            scene.put(p.pos, p.state());
            BlockEntity be = scene.level.entity(p.pos);
            if (be != null) {
                be.handleUpdateTag(p.clientData(), scene.level.registryAccess());
                if (be instanceof KineticBlockEntity k) {
                    k.setSpeed(p.shaftRpm());
                }
            }
        }
        for (RigBench.Spin s : rig.plan().spins) {
            if (scene.level.entity(s.pos()) instanceof KineticBlockEntity k) {
                k.setSpeed((float) s.rpm().eval(rig::get));
            }
        }
    }

    @Override
    void tick() {
        super.tick();
        if (scene != null && rig != null) {
            push();
            scene.level.tickEntities();
        }
    }

    @Override
    int stageHeight(int width) {
        int fits = scene == null ? 120 : Math.max(120, scene.heightFor(width));
        return (int) Math.min(spec.fields.number("tall", 190), fits);
    }

    @Override
    double nothing() {
        return 5e-5;
    }

    @Override
    void drawStage(Canvas c, int x, int y, int w, int h) {
        if (scene == null) {
            return;
        }
        boolean in = c.over(x, y, w, h);
        BlockHitResult hit = in && !moved ? scene.pick(c.mx, c.my) : null;
        under = hit == null ? null : hit.getBlockPos();
        RigPart part = under == null ? null : rig.partAt(under);
        c.fill(x, y, w, h, 0xFF18222C);
        scene.draw(c, x, y, w, h, (ms, buffers) -> {
            wires(c, ms, buffers);
            if (under != null && named(under) != null) {
                scene.outline(ms, buffers, under, part != null && part.action() != null ? 0xFFF7CB6C : 0x90FFFFFF);
            }
        });
        c.clip(x, y, w, h);
        List<Posts.Post> posts = new ArrayList<>();
        for (RigBench.Placed p : rig.plan().blocks) {
            RigPart of = rig.partAt(p.pos());
            if (of != null && (spec.fields.has("labels") || p.pos().equals(under))) {
                posts.addAll(Posts.of(scene, p.pos(), of.state()));
            }
        }
        Posts.tags(c, scene, posts, Posts.Post::name, null, x, y, w, h);
        c.unclip();
        if (!scene.atHome()) {
            int[] home = {x + w - 16, y + 3, 13, 13};
            iconButton(c, "turn", home, "voltaic.guide.home_view");
        }
        if (under != null && named(under) != null) {
            c.tip(tip(under, part));
        } else if (in && hit == null && !moved) {
            strandTip(c);
        }
    }

    /** The placed block at {@code at}, or null for the floor. */
    @Nullable
    private RigBench.Placed named(BlockPos at) {
        for (RigBench.Placed p : rig.plan().blocks) {
            if (p.pos().equals(at)) {
                return p;
            }
        }
        return null;
    }

    private List<Component> tip(BlockPos at, @Nullable RigPart part) {
        BlockState state = scene.level.getBlockState(GuideLevel.ORIGIN.offset(at));
        List<Component> tip = new ArrayList<>();
        tip.add(state.getBlock().getName().withStyle(s -> s.withColor(Look.BRASS & 0xFFFFFF)));
        if (scene.level.entity(at) instanceof IHaveGoggleInformation g && part != null) {
            List<Component> lines = new ArrayList<>();
            g.addToGoggleTooltip(lines, false);
            tip.addAll(lines);
        }
        String act = part == null ? null : part.action();
        if (act != null) {
            tip.add(BoardLive.act("voltaic.guide.act." + act));
        }
        if (page(state) != null) {
            tip.add(BoardLive.act("voltaic.guide.act.read"));
        }
        return tip;
    }

    @Nullable
    private static GuidePage page(BlockState state) {
        return GuideClient.book().pageFor(BuiltInRegistries.ITEM.getKey(state.getBlock().asItem()));
    }

    /** The wire nearest the mouse, and what it carries. */
    private void strandTip(Canvas c) {
        RigBench.Strand best = null;
        double near = 5;
        for (RigBench.Strand s : rig.strands()) {
            double sag = WireGeometry.sag(s.from().distanceTo(s.to()));
            for (int i = 0; i <= 20; i++) {
                double[] p = scene.project(WireGeometry.pointAt(s.from(), s.to(), i / 20.0, sag));
                double d = Math.hypot(p[0] - c.mx, p[1] - c.my);
                if (d < near) {
                    near = d;
                    best = s;
                }
            }
        }
        if (best != null) {
            c.tip(List.of(BoardLive.head(Component.translatable("voltaic.guide.wire."
                    + best.connection().gauge().name().toLowerCase(java.util.Locale.ROOT)).getString()),
                BoardLive.dim(Numbers.of(Math.abs(best.connection().current()), "A") + "   "
                    + Numbers.of(best.connection().temperatureC(), "°C"))));
        }
    }

    private void wires(Canvas c, PoseStack ms, MultiBufferSource.BufferSource buffers) {
        PoseStack.Pose pose = ms.last();
        for (RigBench.Strand s : rig.strands()) {
            CableRenderer.drawCable(buffers, pose, s.from(), s.to(), s.connection().gauge(),
                (float) s.connection().temperatureC());
        }
        buffers.endBatch();
        // charge on the move: a bead every so often, faster for more current, to and fro on AC
        Matrix4f m = pose.pose();
        Matrix4f back = new Matrix4f(m).invert();
        Vec3 right = axis(back, 1, 0), up = axis(back, 0, 1);
        VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
        for (RigBench.Strand s : rig.strands()) {
            double amps = s.connection().current();
            double a = Math.abs(amps);
            if (!(a > 1e-4)) {
                continue;
            }
            double length = s.from().distanceTo(s.to());
            double speed = Math.max(0.12, Math.min(2.2, 0.45 * Math.log10(a / 1e-3))) * Math.signum(amps);
            boolean ac = s.connection().signal() != null && s.connection().signal().measuredAc();
            double shift = ac ? 0.22 * Math.sin(c.time * 5) : c.time * speed;
            int beads = Math.max(1, (int) Math.round(length / 0.7));
            double sag = WireGeometry.sag(length);
            for (int i = 0; i < beads; i++) {
                double t = (i + 0.5 + shift / 0.7) / beads;
                t -= Math.floor(t);
                Vec3 p = WireGeometry.pointAt(s.from(), s.to(), t, sag);
                bead(vc, m, p, right, up, 0.055, 0xFFFFE040);
            }
        }
        buffers.endBatch(RenderType.debugQuads());
    }

    /** The scene direction that points right (1, 0) or up (0, 1) on the page. */
    private static Vec3 axis(Matrix4f back, float x, float y) {
        org.joml.Vector3f v = back.transformDirection(new org.joml.Vector3f(x, -y, 0)).normalize();
        return new Vec3(v.x, v.y, v.z);
    }

    private static void bead(VertexConsumer vc, Matrix4f m, Vec3 p, Vec3 right, Vec3 up, double r, int color) {
        Vec3 toward = right.cross(up).scale(0.12);
        p = p.add(toward);
        Vec3 a = right.scale(r), b = up.scale(r);
        for (Vec3 q : new Vec3[] {p.subtract(a).add(b), p.subtract(a).subtract(b), p.add(a).subtract(b), p.add(a).add(b)}) {
            vc.addVertex(m, (float) q.x, (float) q.y, (float) q.z).setColor(color);
        }
    }

    // ---- the mouse ------------------------------------------------------------------------

    @Override
    boolean pressStage(double mx, double my, int button) {
        pressX = lastX = mx;
        pressY = lastY = my;
        pressButton = button;
        moved = false;
        return true;
    }

    @Override
    void dragStage(double mx, double my, int button) {
        if (!moved && Math.hypot(mx - pressX, my - pressY) < 3) {
            return;
        }
        moved = true;
        scene.turn(mx - lastX, my - lastY);
        lastX = mx;
        lastY = my;
    }

    @Override
    void releaseStage() {
        if (moved) {
            moved = false;
            return;
        }
        if (!scene.atHome() && pressX >= x + stageWidth() - 16 && pressY < y + 34) {
            scene.home();
            return;
        }
        BlockHitResult hit = scene.pick(pressX, pressY);
        RigPart part = hit == null ? null : rig.partAt(hit.getBlockPos());
        if (pressButton == 1) {
            GuidePage p = hit == null || named(hit.getBlockPos()) == null ? null
                : page(scene.level.getBlockState(GuideLevel.ORIGIN.offset(hit.getBlockPos())));
            if (p != null) {
                maker().follow("guide:" + p.id);
            }
        } else if (part != null && part.use(net.minecraft.client.gui.screens.Screen.hasShiftDown())) {
            press();
            push();
        }
    }

    @Override
    boolean wheel(double mx, double my, double by) {
        if (scene != null && net.minecraft.client.gui.screens.Screen.hasControlDown() && inside(mx, my)) {
            scene.zoom(by);
            return true;
        }
        return false;
    }
}
