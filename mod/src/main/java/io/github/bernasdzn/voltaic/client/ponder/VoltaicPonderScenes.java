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
import io.github.bernasdzn.voltaic.util.Facing;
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

    public static void acPower(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("ac_power", "Alternating current: generating, transforming, and driving machines");
        scene.configureBasePlate(0, 0, 9);
        scene.world().showSection(util.select().fromTo(0, 0, 0, 8, 0, 4), Direction.UP);
        scene.idle(10);

        BlockPos motor = util.grid().at(8, 2, 2);
        BlockPos alternator = util.grid().at(7, 2, 2);
        BlockPos transformer = util.grid().at(3, 1, 1);
        BlockPos induction = util.grid().at(1, 1, 2);
        BlockPos shaft = util.grid().at(0, 1, 2);

        scene.world().showSection(util.select().fromTo(8, 1, 2, 8, 2, 2), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(alternator), Direction.DOWN);
        scene.idle(10);
        scene.world().setKineticSpeed(util.select().fromTo(motor, alternator), 128);
        scene.idle(10);
        scene.overlay().showText(80)
            .text("Alternators turn shaft rotation into alternating current: 2400 V at 128 RPM")
            .pointAt(util.vector().topOf(alternator).add(0, 1, 0))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(90);
        scene.overlay().showText(90)
            .text("The frequency follows the shaft, 50 Hz at 128 RPM. Alternators sharing a network must be "
                + "brought into step first: watch a synchroscope, then close the breaker")
            .pointAt(util.vector().topOf(alternator).add(0, 1, 0))
            .placeNearTarget();
        scene.idle(100);

        scene.world().showSection(util.select().position(transformer), Direction.DOWN);
        scene.idle(15);
        Vec3 altTerminal = at(alternator, 8, 32, 22, Direction.EAST);
        Vec3 hv = at(transformer, 16, 32, 14, Direction.NORTH);
        Vec3 lv = at(transformer, 16, 28, 6.75, Direction.NORTH);
        cable(scene, altTerminal, hv, 520);
        scene.idle(10);
        scene.overlay().showText(90)
            .text("High voltage carries power a long way on thin cable. A power transformer steps it down to 240 V "
                + "for machines; its tap handle trims the voltage by 5% a step")
            .pointAt(hv)
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);

        scene.world().showSection(util.select().fromTo(shaft, induction), Direction.DOWN);
        scene.idle(15);
        Vec3 motorTerminal = at(induction, 14.75, 5.25, 7, Direction.WEST);
        cable(scene, lv, motorTerminal, 380);
        scene.idle(10);
        scene.world().setKineticSpeed(util.select().fromTo(shaft, induction), -124);
        scene.effects().indicateSuccess(induction);
        scene.overlay().showText(90)
            .text("Induction motors need no brushes or field supply. They run just under 128 RPM, "
                + "slipping further behind the heavier their load")
            .pointAt(util.vector().topOf(induction))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(100)
            .text("AC and DC machines can't share a network. A mercury-arc rectifier feeds DC machines "
                + "and batteries from the AC grid")
            .pointAt(util.vector().centerOf(transformer))
            .placeNearTarget();
        scene.idle(110);
        scene.markAsFinished();
    }

    /** A point given in a block model's pixels, turned with the block's facing. */
    private static Vec3 at(BlockPos pos, double x, double y, double z, Direction facing) {
        return Vec3.atLowerCornerOf(pos).add(Facing.pixel(x, y, z, facing));
    }

    /** A two-conductor cable as overlay lines, slightly apart so both conductors read. */
    private static void cable(CreateSceneBuilder scene, Vec3 a, Vec3 b, int duration) {
        Vec3 off = new Vec3(0, 0, 0.04);
        scene.overlay().showLine(PonderPalette.RED, a.add(off), b.add(off), duration);
        scene.overlay().showLine(PonderPalette.BLACK, a.subtract(off), b.subtract(off), duration);
    }
}
