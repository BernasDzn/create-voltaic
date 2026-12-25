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
import com.simibubi.create.foundation.utility.CreatePaths;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.client.gui.Canvas;
import io.github.bernasdzn.voltaic.client.render.CableRenderer;
import io.github.bernasdzn.voltaic.content.board.BoardCover;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlock;
import io.github.bernasdzn.voltaic.grid.BusBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.guide.Diagram;
import io.github.bernasdzn.voltaic.guide.Fields;
import io.github.bernasdzn.voltaic.guide.GuidePage;
import io.github.bernasdzn.voltaic.guide.MachineFile;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A machine that ships with the mod, to turn, to look inside and to take away: one button drops
 * its case and the covers of its boards and leaves the boards hanging in their wires, one shows the
 * circuit they make together, and one puts it with the player's schematics.
 */
final class MachineView extends Element {
    private static final int BUTTON = 16;

    private record Strand(Vec3 from, Vec3 to, Wire.Gauge gauge) {}

    private final PageMaker maker;
    private final MachineFile machine;
    private final int tall;
    private final Scene whole;
    /** What "Look inside" shows: the machine without its case; or a building without roof, front and left wall, and without the right one. */
    private final Scene[] inside;
    private final Map<Scene, List<Strand>> strands = new IdentityHashMap<>();
    /** The one it shows now. */
    private Scene shown;
    private Component saved;
    private boolean moved;
    private boolean held;
    private double pressX;
    private double pressY;
    private double lastX;
    private double lastY;

    MachineView(PageMaker maker, Fields fields) {
        this.maker = maker;
        machine = MachineFile.read(fields.get("file", ""));
        tall = (int) fields.number("tall", 210);
        // its front is its north side
        shown = whole = scene(fields, p -> false, false);
        int[] room = fields.list("room").stream().mapToInt(Integer::parseInt).toArray();
        inside = room.length == 0 ? new Scene[] {scene(fields, p -> isCase(p.state()), true)} : new Scene[] {
            scene(fields, p -> cut(p.pos(), room) || p.pos().getY() >= room[1] && p.pos().getX() > room[3], false),
            scene(fields, p -> cut(p.pos(), room) || p.pos().getY() >= room[1] && p.pos().getX() < room[0], false)};
        for (Scene s : inside) {
            s.frameAs(whole);
        }
        above = 8;
    }

    /** Whether a block is of a building's roof or front wall. */
    private static boolean cut(BlockPos p, int[] room) {
        return p.getY() > room[4] || p.getY() >= room[1] && p.getZ() < room[2];
    }

    private Scene scene(Fields fields, Predicate<MachineFile.Placed> off, boolean opened) {
        Scene scene = new Scene((float) fields.number("yaw", 26), (float) fields.number("pitch", 18), (float) fields.number("zoom", 1));
        List<MachineFile.Placed> kept = new ArrayList<>();
        for (MachineFile.Placed p : machine.blocks) {
            BlockState state = p.state();
            if (off.test(p)) {
                continue;
            }
            if (opened && state.hasProperty(CircuitBoardBlock.COVER)) {
                state = state.setValue(CircuitBoardBlock.COVER, BoardCover.NONE);
            }
            scene.put(p.pos(), state);
            kept.add(p);
        }
        for (MachineFile.Placed p : kept) {
            BlockEntity be = p.data() == null ? null : scene.level.entity(p.pos());
            if (be != null) {
                be.loadWithComponents(p.data(), scene.level.registryAccess());
            }
        }
        if (!opened) {
            scene.floor(slab(Blocks.SMOOTH_STONE_SLAB.defaultBlockState()),
                slab(Blocks.POLISHED_ANDESITE_SLAB.defaultBlockState()));
        }
        strands.put(scene, strands(scene));
        return scene;
    }

    private static BlockState slab(BlockState slab) {
        return slab.setValue(SlabBlock.TYPE, SlabType.TOP);
    }

    /** Whether a block is only there to hide the others: a full block that does nothing. */
    private static boolean isCase(BlockState state) {
        return state.canOcclude() && !(state.getBlock() instanceof BusBlock) && !state.hasBlockEntity() && !state.hasProperty(BlockStateProperties.POWERED)
            && !state.hasProperty(BlockStateProperties.LIT) && !state.isSignalSource()
            && Blocks.STONE.defaultBlockState().getOcclusionShape(null, BlockPos.ZERO)
                .equals(state.getOcclusionShape(null, BlockPos.ZERO));
    }

    /** Reads the wires its blocks carry; each is on both of its ends, and drawn from one. */
    private List<Strand> strands(Scene scene) {
        List<Strand> out = new ArrayList<>();
        for (MachineFile.Placed p : machine.blocks) {
            if (p.data() == null) {
                continue;
            }
            for (Tag t : p.data().getList("VoltaicWires", Tag.TAG_COMPOUND)) {
                CompoundTag w = (CompoundTag) t;
                BlockPos far = p.pos().offset(w.getInt("DX"), w.getInt("DY"), w.getInt("DZ"));
                int side = p.pos().compareTo(far);
                Vec3 a = anchor(scene, p.pos(), w.getInt("Term")), b = anchor(scene, far, w.getInt("FarTerm"));
                if ((side < 0 || side == 0 && w.getInt("Term") < w.getInt("FarTerm")) && a != null && b != null) {
                    out.add(new Strand(a, b, Wire.Gauge.valueOf(w.getString("Gauge"))));
                }
            }
        }
        return out;
    }

    @Nullable
    private static Vec3 anchor(Scene scene, BlockPos at, int terminal) {
        BlockPos pos = GuideLevel.ORIGIN.offset(at);
        BlockState state = scene.level.getBlockState(pos);
        return state.getBlock() instanceof ElectricalBlock block && terminal < block.terminalCount(scene.level, pos, state)
            ? block.terminalAnchor(scene.level, pos, state, terminal).add(at.getX(), at.getY(), at.getZ()) : null;
    }

    private void show(boolean open) {
        Scene from = shown;
        shown = !open ? whole : inside.length == 1 || Math.sin(Math.toRadians(from.yaw)) > 0 ? inside[0] : inside[1];
        shown.turnAs(from);
    }

    @Override
    protected int layout(int width) {
        return Math.min(tall, Math.max(120, whole.heightFor(width - 2))) + BUTTON + 6;
    }

    private int stage() {
        return h - BUTTON - 5;
    }

    /** Where button {@code i} is. */
    private int[] button(int i) {
        int wide = (w - 12) / 3;
        return new int[] {x + 3 + i * (wide + 3), y + h - BUTTON - 3, wide, BUTTON};
    }

    private int[] home() {
        return new int[] {x + w - 17, y + 4, 13, 13};
    }

    @Override
    void draw(Canvas c) {
        Scene scene = shown;
        c.sprite("well", x, y, w, h);
        boolean in = c.over(x + 1, y + 1, w - 2, stage());
        BlockHitResult hit = in && !moved ? scene.pick(c.mx, c.my) : null;
        BlockPos under = hit == null || !machine(hit.getBlockPos()) ? null : hit.getBlockPos();
        scene.draw(c, x + 1, y + 1, w - 2, stage(), (ms, buffers) -> {
            wires(ms, buffers);
            if (under != null) {
                scene.outline(ms, buffers, under, 0x90FFFFFF);
            }
        });
        if (!scene.atHome()) {
            Live.iconButton(c, "turn", home(), "voltaic.guide.home_view");
        }
        button(c, button(0), Component.translatable(shown != whole ? "voltaic.guide.machine.close" : "voltaic.guide.machine.open"));
        button(c, button(1), Component.translatable("voltaic.guide.machine.diagram"));
        button(c, button(2), saved != null ? saved : Component.translatable("voltaic.guide.machine.save"));
        if (saved != null && in(button(2), c.mx, c.my)) {
            c.tip(saved);
        }
        if (under != null) {
            BlockState state = scene.level.getBlockState(GuideLevel.ORIGIN.offset(under));
            List<Component> tip = new ArrayList<>();
            tip.add(state.getBlock().getName().withStyle(s -> s.withColor(Look.BRASS & 0xFFFFFF)));
            if (state.getBlock() instanceof CircuitBoardBlock) {
                tip.add(BoardLive.act("voltaic.guide.machine.act.diagram"));
            }
            if (page(state) != null) {
                tip.add(BoardLive.act("voltaic.guide.act.read"));
            }
            c.tip(tip);
        }
    }

    static void button(Canvas c, int[] box, Component text) {
        boolean over = c.over(box[0], box[1], box[2], box[3]);
        c.sprite(over ? "button_hot" : "button", box[0], box[1], box[2], box[3]);
        c.text(c.fit(text, box[2] - 8), box[0] + Math.max(4, (box[2] - c.font.width(text)) / 2), box[1] + 4,
            over ? Look.BRIGHT : Look.TEXT);
    }

    private void wires(PoseStack ms, MultiBufferSource.BufferSource buffers) {
        for (Strand s : strands.get(shown)) {
            CableRenderer.drawCable(buffers, ms.last(), s.from(), s.to(), s.gauge(), 20);
        }
        buffers.endBatch();
    }

    private boolean machine(BlockPos at) {
        return machine.blocks.stream().anyMatch(p -> p.pos().equals(at));
    }

    @Nullable
    private static GuidePage page(BlockState state) {
        return GuideClient.book().pageFor(BuiltInRegistries.ITEM.getKey(state.getBlock().asItem()));
    }

    /** Puts the schematic where Create's schematic table looks for them. */
    private void save() {
        String file = Voltaic.MOD_ID + "_" + machine.name + ".nbt";
        try {
            Files.createDirectories(CreatePaths.SCHEMATICS_DIR);
            Files.write(CreatePaths.SCHEMATICS_DIR.resolve(file), MachineFile.bytes(machine.name));
            saved = Component.translatable("voltaic.guide.machine.saved", file);
        } catch (IOException e) {
            Voltaic.LOGGER.error("Can't save the schematic {}", file, e);
            saved = Component.translatable("voltaic.guide.machine.unsaved");
        }
    }

    /** Opens the circuit diagram, at a board if one is given. */
    private void diagram(@Nullable BlockPos board) {
        Live.press();
        maker.openScreen(screen -> new DiagramScreen(screen, Diagram.read(machine.name), board));
    }

    // ---- the mouse ------------------------------------------------------------------------

    static boolean in(int[] box, double mx, double my) {
        return mx >= box[0] && my >= box[1] && mx < box[0] + box[2] && my < box[1] + box[3];
    }

    @Override
    boolean click(double mx, double my, int button) {
        if (in(button(0), mx, my)) {
            Live.press();
            show(shown == whole);
            return true;
        }
        if (in(button(1), mx, my)) {
            diagram(null);
            return true;
        }
        if (in(button(2), mx, my)) {
            Live.press();
            save();
            return true;
        }
        if (my >= y + 1 + stage()) {
            return false;
        }
        if (!shown.atHome() && in(home(), mx, my)) {
            shown.home();
            show(shown != whole);
            return true;
        }
        if (button == 1) {
            BlockHitResult hit = shown.pick(mx, my);
            GuidePage p = hit == null ? null
                : page(shown.level.getBlockState(GuideLevel.ORIGIN.offset(hit.getBlockPos())));
            if (p != null) {
                maker.follow("guide:" + p.id);
                return true;
            }
        }
        held = true;
        moved = false;
        pressX = lastX = mx;
        pressY = lastY = my;
        return true;
    }

    @Override
    void drag(double mx, double my, int button) {
        if (held && (moved || Math.hypot(mx - pressX, my - pressY) > 3)) {
            moved = true;
            shown.turn(mx - lastX, my - lastY);
            show(shown != whole);
            lastX = mx;
            lastY = my;
        }
    }

    @Override
    void release() {
        boolean clicked = held && !moved;
        held = moved = false; // first, as a screen that opens lets go of this one once more
        if (clicked) {
            BlockHitResult hit = shown.pick(pressX, pressY);
            if (hit != null && shown.level.getBlockState(GuideLevel.ORIGIN.offset(hit.getBlockPos())).getBlock()
                instanceof CircuitBoardBlock) {
                diagram(hit.getBlockPos());
            }
        }
    }

    @Override
    boolean wheel(double mx, double my, double by) {
        if (Screen.hasControlDown() && inside(mx, my)) {
            shown.zoom(by);
            return true;
        }
        return false;
    }
}
