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
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import io.github.bernasdzn.voltaic.client.board.ClientBoards;
import io.github.bernasdzn.voltaic.client.board.look.BoardScene;
import io.github.bernasdzn.voltaic.client.render.board.BoardCanvas;
import io.github.bernasdzn.voltaic.client.render.board.BoardLook;
import io.github.bernasdzn.voltaic.content.board.BoardCover;
import io.github.bernasdzn.voltaic.content.board.BoardLayout;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlock;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.content.board.PanelLayout;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * Draws what of a placed circuit board can't be in the world's mesh: its painted face, the hand
 * controls as they stand, whatever lights, moves or is seen through, and lettering; on a covered
 * board all that comes through the casing. The bodies of the parts are in the mesh (see
 * BoardModel), where this class puts them once a board has come into view.
 *
 * <p>Works in model pixels of a board lying on the floor (see {@link BoardLayout}). What stands
 * where is up to {@link BoardScene}.
 */
public class CircuitBoardRenderer extends SafeBlockEntityRenderer<CircuitBoardBlockEntity> {
    /** How far off the lettering on a board is still drawn, in blocks: past this it can't be read. */
    private static final double TEXT_DISTANCE = 24;
    /** While the mesh is made anew this draws the bodies too, so long, and on boards nearer than so many blocks. */
    private static final int MESH_MILLIS = 1000;
    private static final double MESH_DISTANCE = 16;

    /** What a board was last seen to look like, and since when. */
    private record Seen(BoardLook look, long since) {}

    private final Map<CircuitBoardBlockEntity, Seen> seen = new WeakHashMap<>();

    public CircuitBoardRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public boolean shouldRender(CircuitBoardBlockEntity be, Vec3 eye) {
        // a board inside a machine is not worth a thing until someone takes the wall away
        if (!super.shouldRender(be, eye)) {
            return false;
        }
        if (be.getLevel() instanceof ClientLevel level && WalledIn.hides(level, be.getBlockPos(), BlockPos.containing(eye))) {
            mesh(be, null);
            sound(be, be.design()); // which goes through walls
            return false;
        }
        return true;
    }

    @Override
    protected void renderSafe(CircuitBoardBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        BlockState state = be.getBlockState();
        Seen now = look(be);
        boolean covered = CircuitBoardBlock.isCovered(state);
        boolean inWorld = be.getLevel() instanceof ClientLevel && !be.isVirtual();
        if (inWorld) {
            mesh(be, now == null || covered ? null : now.look);
        }
        if (now == null) {
            return;
        }
        BoardDesign d = be.design();
        sound(be, d);
        double away = !inWorld ? 0
            : Math.sqrt(be.getBlockPos().distToCenterSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()));
        BoardCanvas canvas = new BoardCanvas(ms, state, light);
        List<Text> texts = new ArrayList<>();
        if (covered) {
            covered(be, d, now.look, state.getValue(CircuitBoardBlock.COVER), canvas, texts);
        } else {
            canvas.face(now.look, buffer);
            if (!inWorld || away < MESH_DISTANCE && Util.getMillis() - now.since < MESH_MILLIS) {
                now.look.bodies(canvas);
            }
            for (BoardLook.Live l : now.look.live()) {
                BoardScene.live(l.part(), state(be, now.look, l.index()), l.at(), canvas);
            }
            for (Part p : now.look.labels()) {
                texts.add(new Text(p.text(), flat(BoardLayout.x(p.x()), BoardLayout.PLATE_TOP + 0.05, BoardLayout.z(p.y()), p.dir(), 0.1),
                    0xFFECECE4, false));
            }
        }
        if (away < TEXT_DISTANCE) {
            Font font = Minecraft.getInstance().font;
            for (Text t : texts) {
                font.drawInBatch(t.text, -font.width(t.text) * (t.centred ? 0.5f : 0f), -4, canvas.onFace(t.color), false,
                    new Matrix4f(canvas.pose()).mul(t.matrix), buffer, Font.DisplayMode.POLYGON_OFFSET, 0, light);
            }
        }
        canvas.draw(buffer);
    }

    /** What the board looks like now, or null without a card. */
    @Nullable
    private Seen look(CircuitBoardBlockEntity be) {
        Seen before = seen.get(be);
        BoardLook look = BoardLook.of(be, before == null ? null : before.look);
        if (look == null) {
            seen.remove(be);
            return null;
        }
        if (before != null && before.look == look) {
            return before;
        }
        Seen now = new Seen(look, Util.getMillis());
        seen.put(be, now);
        return now;
    }

    /** Has the world's mesh show the board as {@code look}, or bare when null. */
    private static void mesh(CircuitBoardBlockEntity be, @Nullable BoardLook look) {
        if (be.look() != look) {
            be.look(look);
            SectionPos at = SectionPos.of(be.getBlockPos());
            Minecraft.getInstance().levelRenderer.setSectionDirty(at.x(), at.y(), at.z());
        }
    }

    private static void sound(CircuitBoardBlockEntity be, @Nullable BoardDesign d) {
        if (d != null && d.partCount(Kind.BUZZER) > 0) {
            ClientBoards.sound(be);
        }
    }

    private static BoardScene.State state(CircuitBoardBlockEntity be, BoardLook look, int part) {
        return new BoardScene.State(be.control(part), be.indicator(part, 0), be.indicator(part, 1), be.packedIndicator(part),
            look.failed(part), AnimationTickHolder.getRenderTime() / 20);
    }

    /**
     * The front of a covered board: the parts that come through the casing, each grown to the
     * room it has (see {@link PanelLayout}), key caps and lettering.
     */
    private static void covered(CircuitBoardBlockEntity be, BoardDesign d, BoardLook look, BoardCover cover, BoardCanvas canvas,
                                List<Text> texts) {
        PanelLayout panel = PanelLayout.of(d);
        for (PanelLayout.Item item : panel.items()) {
            Part p = d.parts().get(item.index());
            float x = (float) item.x(), z = (float) item.z();
            if (p.kind() == Kind.BUTTON) {
                keyCap(item, p.dir(), be.control(item.index()) >= 0.5, canvas, texts);
                continue;
            }
            if (p.kind() == Kind.LED || p.kind() == Kind.RGB_LED) {
                BoardScene.pilotLamp(p, state(be, look, item.index()), 2 * Math.min(item.halfX(), item.halfZ()),
                    new Matrix4f().translation(x, (float) PanelLayout.TOP, z), canvas);
                continue;
            }
            float s = (float) item.scale(), h = 1 + (s - 1) * 0.5f;
            Matrix4f at = new Matrix4f().translation(x, (float) PanelLayout.TOP, z).scale(s, h, s)
                .translate(-x, (float) -BoardLayout.PLATE_TOP, -z).mul(BoardScene.place(p));
            BoardScene.body(p, look.failed(item.index()), at, canvas);
            BoardScene.live(p, state(be, look, item.index()), at, canvas);
        }
        int ink = cover == BoardCover.BRASS || cover == BoardCover.COPPER ? 0xFF3A2412 : 0xFFF0E6CC;
        for (PanelLayout.Label label : panel.labels()) {
            Part p = label.part();
            texts.add(new Text(p.text(), flat(label.x(), PanelLayout.TOP + 0.04, label.z(), p.dir(), PanelLayout.size(p) / 7), ink,
                PanelLayout.centred(p)));
        }
    }

    /** A push button on a covered board: a key cap with its label on top. */
    private static void keyCap(PanelLayout.Item item, int dir, boolean pressed, BoardCanvas canvas, List<Text> texts) {
        BoardScene.Cap cap = BoardScene.Cap.of(item.label());
        BoardScene.keyCap(cap, item.halfX(), item.halfZ(), pressed,
            new Matrix4f().translation((float) item.x(), (float) PanelLayout.TOP, (float) item.z()), canvas);
        if (!item.label().isEmpty()) {
            boolean along = dir % 2 == 0;
            double wide = 2 * (along ? item.halfX() : item.halfZ()) - 1.4, high = 2 * (along ? item.halfZ() : item.halfX()) - 1.6;
            double scale = Math.min(Math.min(high / 7, 0.5), wide / Math.max(1, Minecraft.getInstance().font.width(item.label())));
            texts.add(new Text(item.label(), flat(item.x(), PanelLayout.TOP + BoardScene.capTop(pressed) + 0.03, item.z(), dir, scale),
                cap == BoardScene.Cap.IVORY ? 0xFF2A241C : 0xFFF4EBD2, true));
        }
    }

    /** Text lying on the board (silkscreen, the label of a key), placed by {@code matrix} in model pixels. */
    private record Text(String text, Matrix4f matrix, int color, boolean centred) {}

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
}
