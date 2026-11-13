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
package io.github.bernasdzn.voltaic.client.ponder;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.lamp.LampBlock;
import io.github.bernasdzn.voltaic.content.switches.KnifeSwitchBlock;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Ponder scenes. The Ponder world has no electrical grid, so cables are drawn as overlay
 * lines and electrical effects are shown by changing block states.
 */
public final class VoltaicPonderScenes {
    private VoltaicPonderScenes() {}

    public static void dynamoCircuit(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("dynamo_circuit", "Generating electricity and wiring a circuit");
        scene.configureBasePlate(0, 0, 5);
        scene.world().showSection(util.select().layer(0), Direction.UP);
        scene.idle(10);

        BlockPos motor = util.grid().at(4, 1, 2);
        BlockPos dynamo = util.grid().at(3, 1, 2);
        BlockPos knife = util.grid().at(2, 1, 2);
        BlockPos lamp = util.grid().at(1, 1, 2);
        BlockPos ceiling = util.grid().at(1, 2, 2);

        scene.world().showSection(util.select().position(motor), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(dynamo), Direction.DOWN);
        scene.idle(10);
        scene.world().setKineticSpeed(util.select().fromTo(motor, dynamo), -64);
        scene.idle(10);
        scene.overlay().showText(70)
            .text("Dynamos turn shaft rotation into electricity")
            .pointAt(util.vector().topOf(dynamo))
            .placeNearTarget();
        scene.idle(80);
        scene.overlay().showText(70)
            .text("Their voltage rises with speed: 120 V at 128 RPM")
            .pointAt(util.vector().topOf(dynamo))
            .placeNearTarget();
        scene.idle(80);

        scene.world().showSection(util.select().position(ceiling), Direction.DOWN);
        scene.world().showSection(util.select().position(lamp), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(knife), Direction.DOWN);
        scene.idle(15);

        // stringing the cables: dynamo -> switch hinge, switch jaws -> lamp
        Vec3 dynamoTerminal = util.vector().of(3.5, 1 + 14 / 16.0, 2.5);
        Vec3 hinge = util.vector().of(2 + 15 / 16.0, 1.25, 2.5);
        Vec3 jaws = util.vector().of(2 + 1 / 16.0, 1.25, 2.5);
        Vec3 lampTop = util.vector().of(1.5, 1 + 15.5 / 16, 2.5);
        scene.overlay().showControls(util.vector().topOf(dynamo), Pointing.DOWN, 30).rightClick()
            .withItem(new ItemStack(VoltaicItems.COPPER_WIRE_LIGHT.get()));
        scene.idle(35);
        scene.overlay().showControls(hinge, Pointing.DOWN, 30).rightClick()
            .withItem(new ItemStack(VoltaicItems.COPPER_WIRE_LIGHT.get()));
        scene.idle(10);
        cable(scene, dynamoTerminal, hinge, 400);
        scene.idle(25);
        scene.overlay().showText(80)
            .text("Use a wire spool on one block, then on another, to string a cable between them")
            .pointAt(hinge)
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(30);
        cable(scene, jaws, lampTop, 370);
        scene.idle(60);

        scene.overlay().showControls(util.vector().topOf(knife), Pointing.DOWN, 30).rightClick();
        scene.idle(10);
        scene.world().modifyBlock(knife, s -> s.setValue(KnifeSwitchBlock.OPEN, false), false);
        scene.idle(8);
        scene.world().modifyBlock(lamp, s -> s.setValue(LampBlock.LIGHT, 15).setValue(LampBlock.LIT, true), false);
        scene.effects().indicateSuccess(lamp);
        scene.idle(10);
        scene.overlay().showText(90)
            .text("Close the switch and current flows: the lamp lights, and the dynamo pushes back on the shaft as stress")
            .pointAt(util.vector().centerOf(lamp))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(80)
            .text("Engineer's goggles show the volts, amps and watts of every electrical block")
            .pointAt(util.vector().topOf(dynamo))
            .placeNearTarget();
        scene.idle(90);
        scene.markAsFinished();
    }

    /** A two-conductor cable as overlay lines, slightly apart so both conductors read. */
    private static void cable(CreateSceneBuilder scene, Vec3 a, Vec3 b, int duration) {
        Vec3 off = new Vec3(0, 0, 0.04);
        scene.overlay().showLine(PonderPalette.RED, a.add(off), b.add(off), duration);
        scene.overlay().showLine(PonderPalette.BLACK, a.subtract(off), b.subtract(off), duration);
    }
}
