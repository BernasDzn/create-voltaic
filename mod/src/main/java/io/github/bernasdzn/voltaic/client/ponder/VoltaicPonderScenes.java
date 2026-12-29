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

import io.github.bernasdzn.voltaic.content.radio.LoopAerialBlockEntity;

import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.content.board.DesignItem;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import net.minecraft.client.Minecraft;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.electrolysis.ElectrodeBlock;
import java.util.Optional;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Ponder scenes. The Ponder world has no electrical grid, so wires are drawn as sagging
 * lines between the blocks' real terminal anchors ({@link WireInstruction}) and electrical
 * effects are shown by changing block states. Structures: tools/ponder/gen_structures.py.
 * Every scene text is a plain {@code .text("...")} literal: tools/ponder/gen_lang.py reads
 * them, in order, into the lang file.
 */
public final class VoltaicPonderScenes {
    private VoltaicPonderScenes() {}

    private static final int FOREVER = 2000;
    /** An earth wire's green. */
    private static final int EARTH = 0x5DBB3F;

    // ---- helpers ----

    private static void wire(CreateSceneBuilder scene, BlockPos a, int ta, BlockPos b, int tb, int color) {
        scene.addInstruction(new WireInstruction(a, ta, b, tb, color, FOREVER));
    }

    private static void wire(CreateSceneBuilder scene, BlockPos a, int ta, BlockPos b, int tb, int color, int ticks) {
        scene.addInstruction(new WireInstruction(a, ta, b, tb, color, ticks));
    }

    /** Sets a block state property by name (leaves the state alone if the block has no such property). */
    private static void prop(CreateSceneBuilder scene, BlockPos pos, String name, String value) {
        scene.world().modifyBlock(pos, s -> with(s, name, value), false);
    }

    static BlockState with(BlockState state, String name, String value) {
        Property<?> p = state.getBlock().getStateDefinition().getProperty(name);
        return p == null ? state : set(state, p, value);
    }

    private static <T extends Comparable<T>> BlockState set(BlockState state, Property<T> p, String value) {
        Optional<T> v = p.getValue(value);
        return v.map(t -> state.setValue(p, t)).orElse(state);
    }

    private static void lamp(CreateSceneBuilder scene, BlockPos pos, int light) {
        prop(scene, pos, "light", String.valueOf(light));
        prop(scene, pos, "filament", light > 6 ? "lit" : light > 0 ? "dim" : "cold");
        scene.addInstruction(new LampGlowInstruction(pos, FOREVER));
    }

    private static void smoke(CreateSceneBuilder scene, Vec3 at, int cycles) {
        scene.effects().emitParticles(at, scene.effects().simpleParticleEmitter(ParticleTypes.SMOKE, new Vec3(0, 0.04, 0)), 2, cycles);
        scene.effects().emitParticles(at, scene.effects().simpleParticleEmitter(ParticleTypes.ELECTRIC_SPARK, Vec3.ZERO), 3, 2);
    }

    private static void show(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos pos) {
        scene.world().showSection(util.select().position(pos), Direction.DOWN);
    }

    /** Where a callout points on something that lies low on its block: a board, a dial, an earth stake. */
    private static Vec3 low(SceneBuildingUtil util, BlockPos pos) {
        return util.vector().centerOf(pos).subtract(0, 0.25, 0);
    }

    private static void spoolClick(CreateSceneBuilder scene, Vec3 at, ItemStack spool) {
        scene.overlay().showControls(at, Pointing.DOWN, 25).rightClick().withItem(spool);
    }

    private static void base(CreateSceneBuilder scene, SceneBuildingUtil util) {
        scene.world().showSection(util.select().layer(0), Direction.UP);
        scene.idle(10);
    }

    private static void spin(CreateSceneBuilder scene, Selection sel, float rpm) {
        scene.world().setKineticSpeed(sel, rpm);
    }

    private static ItemStack light() {
        return new ItemStack(VoltaicItems.COPPER_WIRE_LIGHT.get());
    }

    // ---- generation ----

    public static void dynamoCircuit(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("dynamo_circuit", "Generating electricity and wiring a circuit");
        scene.configureBasePlate(0, 0, 5);
        base(scene, util);

        BlockPos motor = util.grid().at(4, 1, 2);
        BlockPos dynamo = util.grid().at(3, 1, 2);
        BlockPos knife = util.grid().at(2, 1, 2);
        BlockPos lamp = util.grid().at(1, 1, 2);

        show(scene, util, motor);
        scene.idle(5);
        show(scene, util, dynamo);
        scene.idle(10);
        spin(scene, util.select().fromTo(motor, dynamo), -128);
        scene.overlay().showText(70)
            .text("Dynamos turn shaft rotation into direct current")
            .pointAt(util.vector().topOf(dynamo))
            .placeNearTarget();
        scene.idle(80);
        scene.overlay().showText(80)
            .text("Their voltage follows the speed: 120 V at 128 RPM. The power drawn comes back as stress on the shaft")
            .pointAt(util.vector().topOf(dynamo))
            .placeNearTarget();
        scene.idle(90);

        show(scene, util, lamp);
        scene.idle(5);
        show(scene, util, knife);
        scene.idle(15);
        spoolClick(scene, util.vector().topOf(dynamo), light());
        scene.idle(30);
        spoolClick(scene, util.vector().topOf(knife), light());
        scene.idle(5);
        wire(scene, dynamo, 0, knife, 0, WireInstruction.PLUS);
        scene.idle(20);
        scene.overlay().showText(90)
            .text("Each wire joins two terminals. Use a wire spool on one terminal, then on the other")
            .pointAt(low(util, knife))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        wire(scene, knife, 2, lamp, 0, WireInstruction.PLUS);
        scene.idle(10);
        wire(scene, lamp, 1, dynamo, 1, WireInstruction.MINUS);
        scene.idle(10);
        scene.overlay().showText(90)
            .text("A circuit is a loop: from the source's + through the load and back to its -. A switch goes into one wire")
            .pointAt(util.vector().centerOf(lamp))
            .placeNearTarget();
        scene.idle(100);

        scene.overlay().showControls(util.vector().topOf(knife), Pointing.DOWN, 30).rightClick();
        scene.idle(10);
        prop(scene, knife, "open", "false");
        scene.idle(6);
        lamp(scene, lamp, 15);
        scene.effects().indicateSuccess(lamp);
        scene.overlay().showText(80)
            .text("Close the switch with an empty hand and current flows: the lamp lights")
            .pointAt(util.vector().centerOf(lamp))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(90);
        spin(scene, util.select().fromTo(motor, dynamo), -64);
        lamp(scene, lamp, 7);
        scene.overlay().showText(80)
            .text("Slow the dynamo and the voltage drops with it: the lamp dims")
            .pointAt(util.vector().centerOf(lamp))
            .placeNearTarget();
        scene.idle(90);
        scene.overlay().showText(80)
            .text("Engineer's Goggles show the volts, amps and watts of every electrical block")
            .pointAt(util.vector().topOf(dynamo))
            .placeNearTarget();
        scene.idle(90);
        scene.markAsFinished();
    }

    public static void stationDynamo(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("station_dynamo", "The station dynamo");
        scene.configureBasePlate(0, 0, 7);
        base(scene, util);
        BlockPos dyn = util.grid().at(3, 2, 2);
        BlockPos shaft = util.grid().at(3, 2, 3);
        BlockPos motor = util.grid().at(3, 2, 4);
        BlockPos h1 = util.grid().at(1, 1, 5);
        BlockPos h2 = util.grid().at(5, 1, 5);

        show(scene, util, dyn);
        scene.idle(15);
        scene.overlay().showText(80)
            .text("The station dynamo is a power-station generator: 240 V and up to 30 kW at 128 RPM")
            .pointAt(util.vector().topOf(dyn))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(90);
        scene.overlay().showText(90)
            .text("Place it on the ground facing you: it fills 3 x 3 blocks and 2 deep, standing on the block you clicked")
            .pointAt(util.vector().centerOf(dyn))
            .placeNearTarget();
        scene.idle(100);
        scene.world().showSection(util.select().fromTo(3, 1, 3, 3, 1, 4), Direction.DOWN);
        scene.world().showSection(util.select().fromTo(shaft, motor), Direction.NORTH);
        scene.idle(15);
        spin(scene, util.select().fromTo(dyn, motor), 128);
        scene.overlay().showText(80)
            .text("Only the middle of its front face takes a shaft. A steam engine or a large windmill suits it")
            .pointAt(util.vector().centerOf(shaft))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(90);
        show(scene, util, h1);
        show(scene, util, h2);
        scene.idle(10);
        wire(scene, dyn, 0, h1, 0, WireInstruction.PLUS);
        wire(scene, h1, 1, dyn, 1, WireInstruction.MINUS);
        wire(scene, dyn, 0, h2, 0, WireInstruction.PLUS);
        wire(scene, h2, 1, dyn, 1, WireInstruction.MINUS);
        scene.idle(10);
        scene.overlay().showText(90)
            .text("Its terminals are on top; clicking any part of the machine reaches them. Feeders this heavy need heavy cable")
            .pointAt(util.vector().topOf(dyn).add(0, 1, 0))
            .placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    public static void thermopile(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("thermopile", "Electricity from a fire");
        scene.configureBasePlate(1, 0, 5);
        base(scene, util);
        BlockPos fire = util.grid().at(3, 1, 2);
        BlockPos pile = util.grid().at(3, 2, 2);
        BlockPos lamp = util.grid().at(1, 1, 2);
        BlockPos fan = util.grid().at(5, 2, 2);
        BlockPos motor = util.grid().at(6, 2, 2);

        show(scene, util, fire);
        scene.idle(10);
        show(scene, util, pile);
        scene.idle(10);
        scene.overlay().showText(90)
            .text("A thermopile makes DC from heat, with nothing that turns. Put it on a campfire or any other fire")
            .pointAt(util.vector().centerOf(pile))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        show(scene, util, lamp);
        scene.idle(5);
        wire(scene, pile, 0, lamp, 0, WireInstruction.PLUS);
        wire(scene, pile, 1, lamp, 1, WireInstruction.MINUS);
        scene.idle(10);
        lamp(scene, lamp, 5);
        scene.overlay().showText(90)
            .text("It takes a few minutes to warm up. Then it gives 12 V: enough for a 12 V bulb, a radio receiver or a logic board")
            .pointAt(util.vector().centerOf(lamp))
            .placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(90)
            .text("Only the difference in temperature counts. Leave its fins open to the air, or cool them with water, ice or a fan")
            .pointAt(util.vector().topOf(pile))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(20);
        show(scene, util, util.grid().at(5, 1, 2));
        show(scene, util, fan);
        show(scene, util, motor);
        scene.idle(10);
        spin(scene, util.select().fromTo(fan, motor), 128);
        lamp(scene, lamp, 7);
        scene.idle(80);
        scene.overlay().showControls(util.vector().centerOf(pile), Pointing.RIGHT, 30).rightClick();
        scene.idle(10);
        prop(scene, pile, "series", "true");
        scene.overlay().showText(90)
            .text("Hold right-click on it and drag to join its two sections in series: 24 V instead of 12, for the same power")
            .pointAt(util.vector().topOf(pile))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.world().setBlock(fire, net.minecraft.world.level.block.Blocks.LAVA.defaultBlockState(), true);
        scene.idle(10);
        smoke(scene, util.vector().centerOf(pile), 40);
        scene.idle(20);
        prop(scene, pile, "burnt", "true");
        lamp(scene, lamp, 0);
        scene.overlay().showText(90)
            .text("Lava and superheated burners are too hot: the cells melt. 2 zinc ingots make it new")
            .pointAt(util.vector().centerOf(pile))
            .placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    public static void battery(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("battery_bank", "Storing energy in batteries");
        scene.configureBasePlate(0, 0, 5);
        base(scene, util);
        BlockPos motor = util.grid().at(4, 1, 1);
        BlockPos dyn = util.grid().at(3, 1, 1);
        BlockPos b1 = util.grid().at(1, 1, 2);
        BlockPos b2 = util.grid().at(1, 1, 3);
        BlockPos b3 = util.grid().at(1, 1, 4);
        BlockPos comp = util.grid().at(0, 1, 3);
        BlockPos lamp = util.grid().at(3, 1, 4);

        show(scene, util, b1);
        scene.idle(10);
        scene.overlay().showText(80)
            .text("A lead-acid battery stores about 4.8 kWh at 120 V. A new one is half charged")
            .pointAt(util.vector().topOf(b1))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(90);
        show(scene, util, b2);
        scene.idle(5);
        show(scene, util, b3);
        scene.idle(10);
        scene.overlay().showText(90)
            .text("Batteries of one kind placed one behind another with the same facing strap together into a bank. Wire to any one of them")
            .pointAt(util.vector().topOf(b3))
            .placeNearTarget();
        scene.idle(100);
        show(scene, util, motor);
        show(scene, util, dyn);
        scene.idle(10);
        wire(scene, dyn, 0, b1, 0, WireInstruction.PLUS);
        wire(scene, dyn, 1, b1, 1, WireInstruction.MINUS);
        spin(scene, util.select().fromTo(motor, dyn), -128);
        scene.overlay().showText(90)
            .text("While the circuit voltage is above the battery's own, it charges; below, it gives power back")
            .pointAt(util.vector().topOf(dyn))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        show(scene, util, lamp);
        scene.idle(5);
        wire(scene, b1, 0, lamp, 0, WireInstruction.PLUS);
        wire(scene, b1, 1, lamp, 1, WireInstruction.MINUS);
        lamp(scene, lamp, 15);
        scene.idle(20);
        spin(scene, util.select().fromTo(motor, dyn), 0);
        scene.overlay().showText(80)
            .text("Stop the dynamo and the bank keeps the lamp lit")
            .pointAt(util.vector().centerOf(lamp))
            .placeNearTarget();
        scene.idle(90);
        show(scene, util, comp);
        scene.idle(10);
        scene.overlay().showText(80)
            .text("A comparator reads the bank's charge, and a Display Link can show it as a percentage")
            .pointAt(util.vector().topOf(comp))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(90);
        scene.overlay().showText(80)
            .text("Breaking a battery keeps its charge on the item")
            .pointAt(util.vector().topOf(b2))
            .placeNearTarget();
        scene.idle(90);
        scene.markAsFinished();
    }

    public static void batteryCare(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("battery_care", "Looking after batteries");
        scene.configureBasePlate(0, 0, 5);
        base(scene, util);
        BlockPos motor = util.grid().at(4, 1, 1);
        BlockPos dyn = util.grid().at(3, 1, 1);
        BlockPos lead = util.grid().at(1, 1, 1);
        BlockPos nickel = util.grid().at(1, 1, 3);

        show(scene, util, motor);
        show(scene, util, dyn);
        show(scene, util, lead);
        scene.idle(10);
        wire(scene, dyn, 0, lead, 0, WireInstruction.PLUS);
        wire(scene, dyn, 1, lead, 1, WireInstruction.MINUS);
        spin(scene, util.select().fromTo(motor, dyn), -128);
        scene.overlay().showText(90)
            .text("A dynamo turned up to 132 V fills a lead-acid battery and then holds it full")
            .pointAt(util.vector().topOf(lead))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.effects().emitParticles(util.vector().topOf(lead), scene.effects()
            .simpleParticleEmitter(net.minecraft.core.particles.ParticleTypes.BUBBLE_POP, new Vec3(0, 0.02, 0)), 1, 80);
        scene.overlay().showText(90)
            .text("At 144 V it bubbles once it is full: the current splits its water into gas")
            .pointAt(util.vector().topOf(lead))
            .placeNearTarget();
        scene.idle(100);
        scene.overlay().showControls(util.vector().topOf(lead), Pointing.DOWN, 40).rightClick()
            .withItem(new ItemStack(net.minecraft.world.item.Items.WATER_BUCKET));
        scene.idle(10);
        scene.overlay().showText(80)
            .text("Fill it up with a water bucket, a bottle or a pipe. Goggles show how much it has left")
            .pointAt(util.vector().topOf(lead))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(90);
        spin(scene, util.select().fromTo(motor, dyn), 0);
        scene.overlay().showText(90)
            .text("Don't leave it empty. Its plates harden and hold less, and in the cold it freezes")
            .pointAt(util.vector().centerOf(lead))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showControls(util.vector().topOf(lead), Pointing.DOWN, 40).rightClick()
            .withItem(new ItemStack(com.simibubi.create.AllItems.ZINC_INGOT.get()));
        scene.idle(10);
        scene.overlay().showText(80)
            .text("Two zinc ingots give a worn one new plates")
            .pointAt(util.vector().topOf(lead))
            .placeNearTarget();
        scene.idle(90);
        show(scene, util, nickel);
        scene.idle(10);
        scene.overlay().showText(100)
            .text("A nickel-iron battery takes no harm from any of this. It holds less, and only fills well at 144 V")
            .pointAt(util.vector().topOf(nickel))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(110);
        scene.markAsFinished();
    }

    // ---- wiring ----

    public static void wiring(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("wiring", "Wires, terminals and connectors");
        scene.configureBasePlate(0, 0, 7);
        base(scene, util);
        BlockPos bat = util.grid().at(1, 1, 2);
        BlockPos post = util.grid().at(3, 1, 1);
        BlockPos conn = util.grid().at(3, 2, 1);
        BlockPos lamp = util.grid().at(5, 1, 2);

        show(scene, util, bat);
        scene.idle(10);
        scene.addInstruction(new TerminalOutline(bat, 0, PonderPalette.RED.getColor(), 80));
        scene.addInstruction(new TerminalOutline(bat, 1, PonderPalette.BLUE.getColor(), 80));
        scene.overlay().showText(80)
            .text("Hold a spool and look at a block: its terminals light up, + in red and - in blue")
            .pointAt(util.vector().topOf(bat))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(90);
        scene.overlay().showText(80)
            .text("Inline parts like switches and fuses have a line and a load terminal instead, outlined in brass")
            .pointAt(util.vector().topOf(bat))
            .placeNearTarget();
        scene.idle(90);
        show(scene, util, lamp);
        scene.idle(10);
        spoolClick(scene, util.vector().topOf(bat), light());
        scene.idle(30);
        spoolClick(scene, util.vector().topOf(lamp), light());
        wire(scene, bat, 0, lamp, 0, WireInstruction.PLUS, 120);
        wire(scene, bat, 1, lamp, 1, WireInstruction.MINUS, 120);
        lamp(scene, lamp, 15);
        scene.overlay().showText(90)
            .text("Each wire is one conductor, so a circuit needs two: one on + and one on -")
            .pointAt(util.vector().centerOf(lamp))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(90)
            .text("A spool holds 8 m of wire and one wire reaches 24 blocks. Sneak-click a terminal with a spool to cut its wires")
            .pointAt(util.vector().centerOf(lamp))
            .placeNearTarget();
        scene.idle(30);
        lamp(scene, lamp, 0);
        scene.idle(70);
        scene.world().showSection(util.select().fromTo(post, conn), Direction.DOWN);
        scene.idle(10);
        wire(scene, bat, 0, conn, 0, WireInstruction.PLUS);
        wire(scene, bat, 1, conn, 1, WireInstruction.MINUS);
        wire(scene, conn, 0, lamp, 0, WireInstruction.PLUS);
        wire(scene, conn, 1, lamp, 1, WireInstruction.MINUS);
        lamp(scene, lamp, 15);
        scene.overlay().showText(90)
            .text("Wire connectors carry lines along walls and poles and past the span limit. One connector takes a whole + and - pair")
            .pointAt(low(util, conn))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(80)
            .text("Light wire carries 16 A, medium cable 40 A and heavy cable 100 A. Long thin runs lose voltage")
            .pointAt(low(util, conn))
            .placeNearTarget();
        scene.idle(90);
        Vec3 plus = util.vector().topOf(bat);
        wire(scene, bat, 0, bat, 1, WireInstruction.LINE, 30);
        scene.idle(10);
        smoke(scene, plus, 20);
        lamp(scene, lamp, 2);
        scene.overlay().showText(90)
            .text("Shorts are real: a wire straight from + to - glows, smokes and burns through in under a second")
            .pointAt(plus)
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(30);
        lamp(scene, lamp, 15);
        scene.idle(70);
        scene.markAsFinished();
    }

    // ---- protection ----

    public static void fuseBox(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("fuse_box", "Protecting a circuit with a fuse");
        scene.configureBasePlate(0, 0, 7);
        base(scene, util);
        BlockPos cm = util.grid().at(6, 1, 2);
        BlockPos dyn = util.grid().at(5, 1, 2);
        BlockPos fuse = util.grid().at(3, 1, 2);
        BlockPos motor = util.grid().at(1, 1, 2);
        BlockPos shaft = util.grid().at(0, 1, 2);
        BlockPos depot = util.grid().at(3, 1, 0);
        BlockPos arm = util.grid().at(3, 1, 1);
        BlockPos cog = util.grid().at(4, 1, 1);

        scene.world().showSection(util.select().fromTo(cm, dyn), Direction.DOWN);
        scene.world().showSection(util.select().fromTo(motor, shaft), Direction.DOWN);
        scene.idle(10);
        show(scene, util, fuse);
        scene.idle(10);
        wire(scene, dyn, 0, fuse, 0, WireInstruction.PLUS);
        wire(scene, fuse, 2, motor, 0, WireInstruction.PLUS);
        wire(scene, motor, 1, dyn, 1, WireInstruction.MINUS);
        spin(scene, util.select().fromTo(cm, dyn), -128);
        spin(scene, util.select().fromTo(motor, shaft), 128);
        scene.overlay().showText(90)
            .text("A fuse box goes in the + wire right after the source: supply on the top gland, load on the bottom")
            .pointAt(util.vector().topOf(fuse))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(80)
            .text("Hold right-click on it and drag to change the rating, from 2 A to 100 A")
            .pointAt(util.vector().topOf(fuse))
            .placeNearTarget();
        scene.idle(90);
        spin(scene, util.select().fromTo(motor, shaft), 16);
        scene.idle(10);
        smoke(scene, util.vector().centerOf(fuse), 10);
        prop(scene, fuse, "blown", "true");
        spin(scene, util.select().fromTo(motor, shaft), 0);
        scene.overlay().showText(90)
            .text("Too much current for too long and it heats up and blows. Short surges like a motor start get through")
            .pointAt(util.vector().centerOf(fuse))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showControls(util.vector().topOf(fuse), Pointing.DOWN, 30).rightClick()
            .withItem(new ItemStack(VoltaicItems.FUSE.get()));
        scene.idle(10);
        prop(scene, fuse, "blown", "false");
        spin(scene, util.select().fromTo(motor, shaft), 128);
        scene.overlay().showText(80)
            .text("Use a cartridge fuse on a blown box to replace it")
            .pointAt(util.vector().topOf(fuse))
            .placeNearTarget();
        scene.idle(90);
        show(scene, util, depot);
        show(scene, util, arm);
        show(scene, util, cog);
        scene.idle(10);
        spin(scene, util.select().fromTo(arm, cog), 32);
        scene.world().createItemOnBeltLike(depot, Direction.UP, new ItemStack(VoltaicItems.FUSE.get(), 8));
        scene.overlay().showText(90)
            .text("Funnels and mechanical arms can re-fuse it too: a fuse goes in only while the box is blown")
            .pointAt(util.vector().topOf(arm))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(60);
        spin(scene, util.select().fromTo(motor, shaft), 0);
        prop(scene, fuse, "blown", "true");
        smoke(scene, util.vector().centerOf(fuse), 8);
        scene.idle(20);
        scene.world().instructArm(arm, ArmBlockEntity.Phase.MOVE_TO_INPUT, ItemStack.EMPTY, 0);
        scene.idle(20);
        scene.world().instructArm(arm, ArmBlockEntity.Phase.SEARCH_OUTPUTS, new ItemStack(VoltaicItems.FUSE.get()), -1);
        scene.idle(5);
        scene.world().instructArm(arm, ArmBlockEntity.Phase.MOVE_TO_OUTPUT, new ItemStack(VoltaicItems.FUSE.get()), 1);
        scene.idle(20);
        scene.world().instructArm(arm, ArmBlockEntity.Phase.SEARCH_INPUTS, ItemStack.EMPTY, -1);
        prop(scene, fuse, "blown", "false");
        spin(scene, util.select().fromTo(motor, shaft), 128);
        scene.effects().indicateSuccess(fuse);
        scene.idle(40);
        scene.markAsFinished();
    }

    public static void circuitBreaker(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("circuit_breaker", "Circuit breakers");
        scene.configureBasePlate(0, 0, 5);
        base(scene, util);
        BlockPos cm = util.grid().at(4, 1, 2);
        BlockPos dyn = util.grid().at(3, 1, 2);
        BlockPos br = util.grid().at(2, 1, 2);
        BlockPos button = util.grid().at(2, 1, 3);
        BlockPos lamp = util.grid().at(0, 1, 2);
        BlockPos comp = util.grid().at(2, 1, 1);
        BlockPos rl = util.grid().at(2, 1, 0);

        scene.world().showSection(util.select().fromTo(cm, dyn), Direction.DOWN);
        show(scene, util, lamp);
        scene.idle(5);
        show(scene, util, br);
        scene.idle(10);
        spin(scene, util.select().fromTo(cm, dyn), -128);
        wire(scene, dyn, 0, br, 0, WireInstruction.PLUS);
        wire(scene, br, 2, lamp, 0, WireInstruction.PLUS);
        wire(scene, lamp, 1, dyn, 1, WireInstruction.MINUS);
        scene.overlay().showText(90)
            .text("A circuit breaker is a fuse you can reset. Line on the top studs, load on the bottom bars")
            .pointAt(util.vector().topOf(br))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showControls(util.vector().topOf(br), Pointing.DOWN, 30).rightClick();
        scene.idle(10);
        prop(scene, br, "open", "false");
        lamp(scene, lamp, 15);
        scene.overlay().showText(80)
            .text("It starts open. Close the lever with an empty hand")
            .pointAt(util.vector().topOf(br))
            .placeNearTarget();
        scene.idle(90);
        smoke(scene, util.vector().topOf(br), 5);
        prop(scene, br, "open", "true");
        prop(scene, br, "tripped", "true");
        lamp(scene, lamp, 0);
        scene.overlay().showText(90)
            .text("On overcurrent it trips open. Hold right-click on it and drag to set the trip current, 10 A to 160 A")
            .pointAt(util.vector().topOf(br))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        show(scene, util, button);
        scene.idle(10);
        scene.overlay().showControls(util.vector().topOf(button), Pointing.DOWN, 20).rightClick();
        scene.idle(5);
        scene.effects().indicateRedstone(button);
        prop(scene, br, "tripped", "false");
        prop(scene, br, "open", "false");
        lamp(scene, lamp, 15);
        scene.overlay().showText(90)
            .text("A rising redstone signal closes it remotely, through Redstone Links too. Redstone never opens it")
            .pointAt(util.vector().topOf(button))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        show(scene, util, comp);
        show(scene, util, rl);
        scene.idle(10);
        scene.overlay().showText(80)
            .text("A comparator reads how close it is to tripping")
            .pointAt(util.vector().topOf(comp))
            .placeNearTarget();
        scene.idle(90);
        scene.markAsFinished();
    }

    // ---- control ----

    public static void resistorBank(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("resistor_bank", "Controlling current with a resistor bank");
        scene.configureBasePlate(0, 0, 6);
        base(scene, util);
        BlockPos cm = util.grid().at(5, 1, 2);
        BlockPos dyn = util.grid().at(4, 1, 2);
        BlockPos res = util.grid().at(2, 1, 2);
        BlockPos lever = util.grid().at(2, 1, 3);
        BlockPos motor = util.grid().at(0, 1, 1);
        BlockPos shaft = util.grid().at(0, 1, 0);

        scene.world().showSection(util.select().fromTo(cm, dyn), Direction.DOWN);
        scene.world().showSection(util.select().fromTo(motor, shaft), Direction.DOWN);
        show(scene, util, res);
        scene.idle(10);
        spin(scene, util.select().fromTo(cm, dyn), -128);
        wire(scene, dyn, 0, res, 0, WireInstruction.PLUS);
        wire(scene, res, 2, motor, 0, WireInstruction.PLUS);
        wire(scene, motor, 1, dyn, 1, WireInstruction.MINUS);
        spin(scene, util.select().fromTo(motor, shaft), 48);
        scene.overlay().showText(90)
            .text("A resistor bank goes into one wire. It limits the current, so a motor behind it runs slower")
            .pointAt(util.vector().topOf(res))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(80)
            .text("Hold right-click on it and drag to set 0.5 to 100 ohms. It glows hot with power")
            .pointAt(util.vector().topOf(res))
            .placeNearTarget();
        prop(scene, res, "hot", "true");
        scene.idle(90);
        show(scene, util, lever);
        scene.idle(10);
        scene.overlay().showControls(util.vector().topOf(lever), Pointing.DOWN, 20).rightClick();
        scene.idle(5);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.effects().indicateRedstone(lever);
        spin(scene, util.select().fromTo(motor, shaft), 120);
        prop(scene, res, "hot", "false");
        scene.overlay().showText(90)
            .text("Redstone shorts out sections: the stronger the signal, the lower the resistance. A redstone speed control")
            .pointAt(util.vector().topOf(lever))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.markAsFinished();
    }

    public static void relay(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("relay", "Redstone, solenoid switches and relays");
        scene.configureBasePlate(0, 0, 7);
        base(scene, util);
        BlockPos batA = util.grid().at(1, 1, 1);
        BlockPos sol = util.grid().at(3, 1, 1);
        BlockPos lever = util.grid().at(3, 1, 0);
        BlockPos relay = util.grid().at(5, 1, 2);
        BlockPos contactor = util.grid().at(5, 1, 4);
        BlockPos batB = util.grid().at(1, 1, 4);
        BlockPos lamp = util.grid().at(3, 1, 4);

        show(scene, util, batA);
        show(scene, util, sol);
        scene.idle(5);
        show(scene, util, lever);
        scene.idle(10);
        scene.overlay().showText(90)
            .text("A solenoid switch is where redstone meets the grid: an inline switch that is closed while powered")
            .pointAt(low(util, sol))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        show(scene, util, relay);
        scene.idle(10);
        wire(scene, batA, 0, sol, 0, WireInstruction.PLUS);
        wire(scene, sol, 2, relay, 0, WireInstruction.PLUS);
        wire(scene, relay, 1, batA, 1, WireInstruction.MINUS);
        scene.overlay().showText(90)
            .text("A relay's coil (the bottom studs) pulls in a contact on a separate circuit (the top studs)")
            .pointAt(low(util, relay))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        show(scene, util, batB);
        show(scene, util, lamp);
        scene.idle(10);
        wire(scene, batB, 0, relay, 2, WireInstruction.PLUS);
        wire(scene, relay, 4, lamp, 0, WireInstruction.PLUS);
        wire(scene, lamp, 1, batB, 1, WireInstruction.MINUS);
        scene.idle(10);
        scene.overlay().showControls(util.vector().topOf(lever), Pointing.DOWN, 20).rightClick();
        scene.idle(5);
        scene.world().toggleRedstonePower(util.select().position(lever));
        prop(scene, sol, "powered", "true");
        scene.idle(5);
        prop(scene, relay, "powered", "true");
        lamp(scene, lamp, 15);
        scene.overlay().showText(90)
            .text("Pull the lever: the solenoid closes, the coil pulls in, and the contact lights the lamp on the other battery")
            .pointAt(util.vector().centerOf(lamp))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(90)
            .text("Coil and contact never share a circuit, so a tiny control circuit can switch a big one, even AC from DC")
            .pointAt(low(util, relay))
            .placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(80)
            .text("Hold right-click on a relay and drag to swap its contact between normally open and normally closed")
            .pointAt(low(util, relay))
            .placeNearTarget();
        scene.idle(90);
        show(scene, util, contactor);
        scene.idle(10);
        scene.overlay().showText(90)
            .text("A contactor is the heavy version: a 30 W coil and a 100 A contact. Overload a contact and it can weld shut")
            .pointAt(util.vector().topOf(contactor))
            .placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(80)
            .text("A pulled-in relay gives out a redstone signal, and a comparator reads its coil current")
            .pointAt(low(util, relay))
            .placeNearTarget();
        scene.idle(90);
        scene.markAsFinished();
    }

    // ---- loads ----

    public static void dcMotor(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("dc_motor", "DC motors");
        scene.configureBasePlate(0, 0, 5);
        base(scene, util);
        BlockPos b1 = util.grid().at(4, 1, 1);
        BlockPos b2 = util.grid().at(4, 1, 2);
        BlockPos motor = util.grid().at(2, 1, 2);
        BlockPos shaft = util.grid().at(1, 1, 2);
        BlockPos fan = util.grid().at(0, 1, 2);

        show(scene, util, b1);
        show(scene, util, b2);
        scene.idle(5);
        show(scene, util, motor);
        scene.idle(10);
        wire(scene, b2, 0, motor, 0, WireInstruction.PLUS);
        wire(scene, b2, 1, motor, 1, WireInstruction.MINUS);
        spin(scene, util.select().position(motor), 128);
        scene.overlay().showText(90)
            .text("A DC motor turns current into rotation: 128 RPM on 120 V, twice that on 240 V")
            .pointAt(util.vector().topOf(motor))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.world().showSection(util.select().fromTo(fan, shaft), Direction.DOWN);
        scene.idle(10);
        spin(scene, util.select().fromTo(motor, fan), 112);
        scene.overlay().showText(90)
            .text("Load it and it slows a little and draws more current. The stress on the shaft is what it pulls from the grid")
            .pointAt(util.vector().topOf(fan))
            .placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(90)
            .text("Stalled, it draws about 20 times its rated current: always protect a motor with a fuse or breaker")
            .pointAt(util.vector().topOf(motor))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(80)
            .text("Like a dynamo, it points any of six ways; the wrench turns it")
            .pointAt(util.vector().topOf(motor))
            .placeNearTarget();
        scene.idle(90);
        scene.markAsFinished();
    }

    public static void heater(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("electric_heater", "Heating basins with electricity");
        scene.configureBasePlate(0, 0, 5);
        base(scene, util);
        BlockPos cm = util.grid().at(4, 1, 2);
        BlockPos dyn = util.grid().at(3, 1, 2);
        BlockPos heater = util.grid().at(1, 1, 2);
        BlockPos basin = util.grid().at(1, 2, 2);
        BlockPos mixer = util.grid().at(1, 4, 2);
        BlockPos cog = util.grid().at(1, 4, 3);

        show(scene, util, heater);
        scene.idle(5);
        show(scene, util, basin);
        scene.idle(10);
        scene.overlay().showText(80)
            .text("An electric heater stands in for a blaze burner under a basin")
            .pointAt(util.vector().centerOf(heater))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(90);
        scene.world().showSection(util.select().fromTo(cm, dyn), Direction.DOWN);
        scene.idle(10);
        spin(scene, util.select().fromTo(cm, dyn), -128);
        wire(scene, dyn, 0, heater, 0, WireInstruction.PLUS);
        wire(scene, dyn, 1, heater, 1, WireInstruction.MINUS);
        prop(scene, heater, "blaze", "kindled");
        scene.overlay().showText(90)
            .text("Its terminals are at the back. On 120 V it heats the basin with 2 kW")
            .pointAt(util.vector().centerOf(heater))
            .placeNearTarget();
        scene.idle(100);
        scene.world().showSection(util.select().fromTo(mixer, cog), Direction.DOWN);
        scene.idle(10);
        spin(scene, util.select().fromTo(mixer, cog), 64);
        scene.overlay().showText(80)
            .text("Heated mixing and compacting run on it like on a blaze burner")
            .pointAt(util.vector().topOf(basin))
            .placeNearTarget();
        scene.idle(90);
        scene.overlay().showControls(util.vector().centerOf(heater), Pointing.RIGHT, 30).rightClick();
        scene.idle(10);
        prop(scene, heater, "superheat", "true");
        prop(scene, heater, "blaze", "seething");
        scene.overlay().showText(90)
            .text("Hold right-click on it and drag to superheat: 8 kW, 67 A at 120 V. Feed it from a big source on heavy cable")
            .pointAt(util.vector().centerOf(heater))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(80)
            .text("If the supply sags, it can't stay hot enough and the recipe waits. It never heats boilers")
            .pointAt(util.vector().centerOf(heater))
            .placeNearTarget();
        scene.idle(90);
        scene.markAsFinished();
    }

    public static void electrodes(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("electrodes", "Electrolysis in a basin");
        scene.configureBasePlate(0, 0, 7);
        base(scene, util);
        BlockPos stand = util.grid().at(3, 1, 2);
        BlockPos basin = util.grid().at(3, 2, 2);
        BlockPos rack = util.grid().at(3, 3, 2);
        BlockPos depot = util.grid().at(2, 1, 2);
        BlockPos bat = util.grid().at(6, 1, 2);

        show(scene, util, stand);
        show(scene, util, basin);
        scene.idle(10);
        show(scene, util, rack);
        scene.idle(10);
        scene.overlay().showText(90)
            .text("Electrolytic electrodes sit on a Create basin and make it an electrolytic cell, the way a mixer makes it a mixing basin")
            .pointAt(util.vector().topOf(rack))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.world().showSection(util.select().fromTo(6, 1, 1, 6, 1, 3), Direction.DOWN);
        scene.idle(10);
        wire(scene, bat, 0, rack, 0, WireInstruction.PLUS);
        wire(scene, bat, 1, rack, 1, WireInstruction.MINUS);
        scene.overlay().showText(90)
            .text("Copper anodes hang from the + bar, iron cathodes from the - bar. A working cell draws about 42 A at 120 V DC")
            .pointAt(util.vector().topOf(rack))
            .placeNearTarget();
        scene.idle(100);
        scene.overlay().showControls(util.vector().topOf(basin), Pointing.DOWN, 30)
            .withItem(new ItemStack(AllItems.CRUSHED_COPPER.get()));
        scene.idle(10);
        scene.overlay().showText(90)
            .text("A recipe runs on the charge that passes: crushed ore and water need 167 C, so more current refines faster")
            .pointAt(util.vector().topOf(basin))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        show(scene, util, depot);
        scene.idle(20);
        scene.world().createItemOnBeltLike(depot, Direction.EAST, new ItemStack(Items.COPPER_INGOT));
        scene.idle(30);
        scene.world().createItemOnBeltLike(depot, Direction.EAST, new ItemStack(AllItems.COPPER_NUGGET.get(), 3));
        scene.overlay().showText(90)
            .text("Each crushed ore gives an ingot and three nuggets, and copper sometimes a gold nugget. Outputs leave like any basin's")
            .pointAt(util.vector().topOf(depot))
            .placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(90)
            .text("The same cell plates copper into the holes of layered boards. Heat under the basin works as for any basin recipe")
            .pointAt(util.vector().topOf(rack))
            .placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    // ---- instruments ----

    public static void meters(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("meters", "Measuring voltage and current");
        scene.configureBasePlate(0, 0, 7);
        base(scene, util);
        BlockPos cm = util.grid().at(6, 1, 2);
        BlockPos dyn = util.grid().at(5, 1, 2);
        BlockPos am = util.grid().at(3, 1, 2);
        BlockPos lamp = util.grid().at(1, 1, 2);
        BlockPos vm = util.grid().at(1, 1, 4);
        BlockPos link = util.grid().at(5, 2, 2);
        BlockPos n1 = util.grid().at(5, 1, 0);
        BlockPos n2 = util.grid().at(4, 1, 0);

        scene.world().showSection(util.select().fromTo(cm, dyn), Direction.DOWN);
        show(scene, util, lamp);
        scene.idle(5);
        show(scene, util, am);
        scene.idle(10);
        spin(scene, util.select().fromTo(cm, dyn), -128);
        wire(scene, dyn, 0, am, 0, WireInstruction.PLUS);
        wire(scene, am, 2, lamp, 0, WireInstruction.PLUS);
        wire(scene, lamp, 1, dyn, 1, WireInstruction.MINUS);
        lamp(scene, lamp, 15);
        scene.overlay().showText(90)
            .text("An ammeter goes into the wire, in series: all the current passes through it")
            .pointAt(low(util, am))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        show(scene, util, vm);
        scene.idle(10);
        wire(scene, vm, 0, lamp, 0, WireInstruction.PLUS);
        wire(scene, vm, 1, lamp, 1, WireInstruction.MINUS);
        scene.overlay().showText(90)
            .text("A voltmeter goes across two points, in parallel, and reads the voltage between them")
            .pointAt(low(util, vm))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(80)
            .text("Click a meter with an empty hand to change its range. A comparator reads the needle")
            .pointAt(low(util, vm))
            .placeNearTarget();
        scene.idle(90);
        scene.overlay().showControls(util.vector().topOf(dyn), Pointing.DOWN, 30).rightClick()
            .withItem(new ItemStack(VoltaicItems.MULTIMETER.get()));
        scene.idle(10);
        scene.overlay().showText(90)
            .text("A multimeter in your hand reads the block you look at. Click two terminals to clip its leads on and read the voltage between them")
            .pointAt(util.vector().topOf(dyn))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        show(scene, util, n1);
        show(scene, util, n2);
        scene.idle(5);
        show(scene, util, link);
        scene.idle(15);
        scene.world().flashDisplayLink(link);
        scene.world().modifyBlockEntityNBT(util.select().fromTo(n2, n1),
            com.simibubi.create.content.redstone.nixieTube.NixieTubeBlockEntity.class, nbt -> {
                nbt.putString("RawCustomText", "\"120 V\"");
                nbt.putInt("CustomTextIndex", 0);
            });
        scene.overlay().showText(90)
            .text("A Display Link on an electrical block can show its voltage, current or power on nixie tubes and display boards")
            .pointAt(util.vector().topOf(link))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.markAsFinished();
    }

    public static void oscilloscope(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("oscilloscope", "Watching waveforms with the oscilloscope");
        scene.configureBasePlate(0, 0, 6);
        base(scene, util);
        BlockPos cm = util.grid().at(5, 1, 2);
        BlockPos dyn = util.grid().at(4, 1, 2);
        BlockPos scope = util.grid().at(1, 1, 2);
        BlockPos lamp = util.grid().at(3, 1, 4);

        scene.world().showSection(util.select().fromTo(cm, dyn), Direction.DOWN);
        show(scene, util, lamp);
        scene.idle(10);
        spin(scene, util.select().fromTo(cm, dyn), -128);
        wire(scene, dyn, 0, lamp, 0, WireInstruction.PLUS);
        wire(scene, lamp, 1, dyn, 1, WireInstruction.MINUS);
        lamp(scene, lamp, 15);
        show(scene, util, scope);
        scene.idle(10);
        scene.overlay().showText(90)
            .text("The oscilloscope draws voltage and current against time for any circuit within reach. It needs no wiring of its own")
            .pointAt(util.vector().topOf(scope))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        ItemStack probe = new ItemStack(VoltaicItems.SCOPE_PROBE.get());
        scene.overlay().showControls(util.vector().topOf(dyn), Pointing.DOWN, 25).rightClick().withItem(probe);
        scene.idle(30);
        scene.overlay().showControls(util.vector().topOf(dyn).add(0, 0, 0.2), Pointing.DOWN, 25).rightClick().withItem(probe);
        scene.idle(30);
        scene.overlay().showText(90)
            .text("With a scope probe, click a terminal for the tip, then another for the ground lead. Sneak-click to clamp round a wire for current")
            .pointAt(util.vector().topOf(dyn))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showControls(util.vector().topOf(scope), Pointing.DOWN, 25).rightClick().withItem(probe);
        scene.idle(30);
        scene.overlay().showText(90)
            .text("Then use the probe on the scope to plug it into a channel. Four channels, and it remembers the last 5 minutes")
            .pointAt(util.vector().topOf(scope))
            .placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(90)
            .text("Right-click the scope to open its screen: AUTO fits the traces, MATH multiplies a voltage by a current to give power")
            .pointAt(util.vector().centerOf(scope))
            .placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    // ---- AC ----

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
        spin(scene, util.select().fromTo(motor, alternator), 128);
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
        wire(scene, alternator, 0, transformer, 0, WireInstruction.AC);
        wire(scene, alternator, 1, transformer, 1, WireInstruction.AC);
        scene.idle(10);
        scene.overlay().showText(90)
            .text("High voltage carries power a long way on thin cable. A power transformer steps it down to 240 V "
                + "for machines; its tap handle trims the voltage by 5% a step")
            .pointAt(util.vector().topOf(transformer))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);

        scene.world().showSection(util.select().fromTo(shaft, induction), Direction.DOWN);
        scene.idle(15);
        wire(scene, transformer, 2, induction, 0, WireInstruction.AC);
        wire(scene, transformer, 3, induction, 1, WireInstruction.AC);
        scene.idle(10);
        spin(scene, util.select().fromTo(shaft, induction), -124);
        scene.effects().indicateSuccess(induction);
        scene.overlay().showText(90)
            .text("Induction motors need no brushes or field supply. They run just under 128 RPM, "
                + "slipping further behind the heavier their load")
            .pointAt(util.vector().topOf(induction))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(100)
            .text("Transformers need AC: fed DC they saturate and overheat. A mercury-arc rectifier feeds DC "
                + "machines and batteries from the AC grid")
            .pointAt(util.vector().centerOf(transformer))
            .placeNearTarget();
        scene.idle(110);
        scene.markAsFinished();
    }

    public static void synchroscope(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("synchroscope", "Paralleling alternators");
        scene.configureBasePlate(0, 0, 9);
        base(scene, util);
        BlockPos a1 = util.grid().at(2, 2, 2);
        BlockPos a2 = util.grid().at(6, 2, 2);
        BlockPos syn = util.grid().at(4, 1, 6);
        BlockPos br = util.grid().at(6, 1, 6);
        BlockPos fm = util.grid().at(2, 1, 6);

        scene.world().showSection(util.select().fromTo(1, 1, 1, 3, 3, 3), Direction.DOWN);
        scene.idle(10);
        spin(scene, util.select().fromTo(2, 2, 2, 2, 2, 3), 128);
        show(scene, util, fm);
        scene.idle(10);
        wire(scene, a1, 0, fm, 0, WireInstruction.AC);
        wire(scene, a1, 1, fm, 1, WireInstruction.AC);
        scene.overlay().showText(80)
            .text("A frequency meter across the bus reads its frequency: 50 Hz when the alternator turns at 128 RPM")
            .pointAt(low(util, fm))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(90);
        scene.world().showSection(util.select().fromTo(5, 1, 1, 7, 3, 3), Direction.DOWN);
        show(scene, util, br);
        show(scene, util, syn);
        scene.idle(10);
        spin(scene, util.select().fromTo(6, 2, 2, 6, 2, 3), 132);
        wire(scene, a2, 0, br, 2, WireInstruction.AC);
        wire(scene, br, 0, a1, 0, WireInstruction.AC);
        wire(scene, a2, 1, a1, 1, WireInstruction.AC);
        wire(scene, syn, 0, a1, 0, WireInstruction.AC);
        wire(scene, syn, 2, a2, 0, WireInstruction.AC);
        scene.overlay().showText(90)
            .text("To add a second alternator, join it through a circuit breaker and wire a synchroscope across the two sides")
            .pointAt(low(util, syn))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(90)
            .text("The needle spins clockwise when the incoming machine runs fast. Trim its speed until the needle stands at 12 o'clock")
            .pointAt(low(util, syn))
            .placeNearTarget();
        spin(scene, util.select().fromTo(6, 2, 2, 6, 2, 3), 128);
        scene.idle(100);
        scene.overlay().showControls(util.vector().topOf(br), Pointing.DOWN, 25).rightClick();
        scene.idle(10);
        prop(scene, br, "open", "false");
        scene.effects().indicateSuccess(br);
        scene.overlay().showText(90)
            .text("Close the breaker when it reads in step. Close it out of phase and the surge trips it")
            .pointAt(util.vector().topOf(br))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(90)
            .text("The synchroscope's comparator output peaks in phase, so a comparator into the breaker makes an automatic synchroniser")
            .pointAt(low(util, syn))
            .placeNearTarget();
        scene.idle(100);
        scene.overlay().showControls(util.vector().topOf(a2).add(0, 1, 0), Pointing.DOWN, 25).rightClick();
        scene.idle(10);
        scene.overlay().showText(90)
            .text("Hold right-click on an alternator and drag to set its field from 80 to 120 %: more field, more voltage and reactive power")
            .pointAt(util.vector().topOf(a2).add(0, 1, 0))
            .placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    public static void rectifier(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("rectifier", "Rectifiers and capacitor banks");
        scene.configureBasePlate(0, 0, 9);
        base(scene, util);
        BlockPos tr = util.grid().at(1, 1, 2);
        BlockPos rect = util.grid().at(4, 1, 2);
        BlockPos lamp = util.grid().at(7, 1, 2);
        BlockPos cap = util.grid().at(4, 1, 4);

        show(scene, util, tr);
        show(scene, util, rect);
        scene.idle(10);
        wire(scene, tr, 2, rect, 0, WireInstruction.AC);
        wire(scene, tr, 3, rect, 1, WireInstruction.AC);
        prop(scene, rect, "lit", "true");
        scene.overlay().showText(90)
            .text("A mercury-arc rectifier turns 240 V AC into DC. AC goes to the anodes on top, DC comes out of the cathode bus below")
            .pointAt(util.vector().topOf(rect))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        show(scene, util, lamp);
        scene.idle(10);
        wire(scene, rect, 2, lamp, 0, WireInstruction.PLUS);
        wire(scene, lamp, 1, rect, 3, WireInstruction.MINUS);
        lamp(scene, lamp, 15);
        scene.overlay().showText(80)
            .text("It is the only way to feed DC machines and to charge batteries from the AC grid")
            .pointAt(util.vector().centerOf(lamp))
            .placeNearTarget();
        scene.idle(90);
        show(scene, util, cap);
        scene.idle(10);
        wire(scene, cap, 0, tr, 0, WireInstruction.AC);
        wire(scene, cap, 1, tr, 1, WireInstruction.AC);
        scene.overlay().showText(90)
            .text("A capacitor bank on a 2400 V line supplies reactive power, so motors and furnaces draw less current and the voltage holds up")
            .pointAt(util.vector().topOf(cap))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showControls(util.vector().topOf(cap), Pointing.DOWN, 25).rightClick();
        scene.idle(10);
        prop(scene, cap, "steps", "2");
        scene.overlay().showText(80)
            .text("Click it with an empty hand to switch steps in or out. Each step raises the line voltage a little")
            .pointAt(util.vector().topOf(cap))
            .placeNearTarget();
        scene.idle(90);
        scene.markAsFinished();
    }

    public static void arcFurnace(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("arc_furnace", "The electric arc furnace");
        scene.configureBasePlate(0, 0, 7);
        base(scene, util);
        BlockPos furnace = util.grid().at(3, 1, 2);
        BlockPos tr = util.grid().at(1, 1, 5);
        BlockPos cap = util.grid().at(5, 1, 5);
        BlockPos funnel = util.grid().at(3, 3, 2);

        show(scene, util, furnace);
        scene.idle(15);
        scene.overlay().showText(90)
            .text("The arc furnace melts ore and scrap with an arc between carbon electrodes. It runs on the 2400 V AC line")
            .pointAt(util.vector().topOf(furnace).add(0, 1, 0))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        show(scene, util, tr);
        scene.idle(10);
        wire(scene, tr, 0, furnace, 0, WireInstruction.AC);
        wire(scene, tr, 1, furnace, 1, WireInstruction.AC);
        prop(scene, furnace, "lit", "true");
        scene.overlay().showText(90)
            .text("It draws tens of kilowatts and an unsteady current: lamps on the same line flicker")
            .pointAt(util.vector().topOf(furnace).add(0, 1, 0))
            .placeNearTarget();
        scene.idle(100);
        show(scene, util, cap);
        scene.idle(10);
        wire(scene, cap, 0, furnace, 0, WireInstruction.AC);
        wire(scene, cap, 1, furnace, 1, WireInstruction.AC);
        scene.overlay().showText(90)
            .text("Its power factor is poor; a capacitor bank beside it takes the reactive load off the line")
            .pointAt(util.vector().topOf(cap))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        show(scene, util, funnel);
        scene.idle(10);
        scene.overlay().showText(80)
            .text("Feed it with funnels, chutes or mechanical arms on any part of the machine")
            .pointAt(util.vector().topOf(funnel))
            .placeNearTarget();
        scene.idle(90);
        scene.markAsFinished();
    }

    // ---- circuit cards ----

    /** A one-transistor inverter: 47 ohm pull-up, NMOS to ground, 100k gate pull-down. */
    private static final String INVERTER = "VB2|12.0|Inverter|1|"
        + "R,8,1,1,47.0;W,8,2,1,0;W,8,3,1,0;N,8,5,0,0.001;W,8,6,1,0;W,8,7,1,0;W,8,8,1,0;"
        + "W,3,5,0,0;W,4,5,0,0;W,5,5,0,0;W,6,5,0,0;R,5,5,1,100000.0;W,5,6,1,0;W,5,7,1,0;W,5,8,1,0;"
        + "W,5,9,0,0;W,6,9,0,0;W,7,9,0,0;W,8,4,0,0;W,9,4,0,0;W,10,4,0,0;W,11,4,0,0;W,12,4,0,0"
        + "|V,0,8,1;G,0,8,9;I,1,3,5;O,2,13,4";

    private static ItemStack inverterCard(boolean burnt) {
        ItemStack card = DesignItem.withDesign(new ItemStack(VoltaicItems.CIRCUIT_CARD.get()), BoardDesign.decode(INVERTER));
        if (burnt) {
            card.set(VoltaicDataComponents.BURNT.get(), true);
        }
        return card;
    }

    private static void layCard(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos pos, ItemStack card) {
        scene.world().modifyBlockEntityNBT(util.select().position(pos), CircuitBoardBlockEntity.class,
            nbt -> nbt.put("Card", card.save(Minecraft.getInstance().level.registryAccess())));
    }

    public static void circuitBoard(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("circuit_board", "Designing and placing circuit boards");
        scene.configureBasePlate(0, 0, 7);
        base(scene, util);
        BlockPos table = util.grid().at(1, 1, 1);
        BlockPos creative = util.grid().at(3, 1, 1);
        BlockPos board = util.grid().at(3, 1, 4);
        BlockPos bat = util.grid().at(5, 1, 4);
        BlockPos lamp = util.grid().at(1, 1, 4);
        BlockPos sol = util.grid().at(3, 1, 3);
        BlockPos lever = util.grid().at(4, 1, 3);

        show(scene, util, table);
        scene.idle(10);
        scene.overlay().showText(90)
            .text("Circuits are drawn at the drafting table: traces, resistors, capacitors, diodes and transistors on a grid")
            .pointAt(util.vector().topOf(table))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(90)
            .text("The design runs live while you draw. It is simulated part by part, many steps per tick")
            .pointAt(util.vector().topOf(table))
            .placeNearTarget();
        scene.idle(100);
        show(scene, util, creative);
        scene.idle(10);
        scene.overlay().showText(80)
            .text("In survival, plot a photomask and fabricate the card. In creative, the creative PCB table prints it")
            .pointAt(util.vector().topOf(creative))
            .placeNearTarget();
        scene.idle(90);
        ItemStack card = inverterCard(false);
        scene.overlay().showControls(util.vector().topOf(board.below()), Pointing.DOWN, 25).rightClick().withItem(card);
        scene.idle(15);
        layCard(scene, util, board, card);
        show(scene, util, board);
        show(scene, util, bat);
        scene.idle(10);
        scene.overlay().showText(90)
            .text("Use a finished card on a floor, wall or ceiling to lay it down as a board. The wrench turns it")
            .pointAt(low(util, board))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        wire(scene, bat, 0, board, 0, WireInstruction.PLUS);
        wire(scene, bat, 1, board, 1, WireInstruction.MINUS);
        scene.overlay().showText(90)
            .text("Every pin of the design is a terminal post where it was drawn. Wire VCC and GND at the supply voltage the card was designed for")
            .pointAt(low(util, board))
            .placeNearTarget();
        scene.idle(100);
        show(scene, util, sol);
        show(scene, util, lever);
        show(scene, util, lamp);
        scene.idle(10);
        wire(scene, bat, 0, sol, 0, WireInstruction.PLUS);
        wire(scene, sol, 2, board, 2, WireInstruction.PLUS);
        wire(scene, board, 3, lamp, 0, WireInstruction.PLUS);
        wire(scene, lamp, 1, bat, 1, WireInstruction.MINUS);
        lamp(scene, lamp, 15);
        scene.overlay().showText(90)
            .text("Then wire the signal pins, as many as the design has. Drive an input with a voltage; an output can light a lamp or pull in a relay")
            .pointAt(low(util, board))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.world().toggleRedstonePower(util.select().position(lever));
        prop(scene, sol, "powered", "true");
        lamp(scene, lamp, 0);
        scene.overlay().showText(80)
            .text("This card is an inverter: input high, output low")
            .pointAt(util.vector().centerOf(lamp))
            .placeNearTarget();
        scene.idle(90);
        scene.overlay().showText(80)
            .text("Switches, buttons and potentiometers on a board are worked by hand, right on the placed board")
            .pointAt(low(util, board))
            .placeNearTarget();
        scene.idle(90);
        scene.overlay().showText(80)
            .text("Over 1.5 times its supply voltage, or too much power, burns a card out for good")
            .pointAt(low(util, board))
            .placeNearTarget()
            .attachKeyFrame();
        layCard(scene, util, board, inverterCard(true));
        smoke(scene, util.vector().topOf(board), 10);
        scene.idle(90);
        scene.overlay().showText(80)
            .text("Break the board, or sneak-click it with a wrench, to get the card back as it is")
            .pointAt(low(util, board))
            .placeNearTarget();
        scene.idle(90);
        scene.markAsFinished();
    }

    public static void fabLine(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("fab_line", "Fabricating circuit cards");
        scene.configureBasePlate(0, 0, 9);
        base(scene, util);
        BlockPos cnc = util.grid().at(7, 1, 2);
        BlockPos lamHeater = util.grid().at(5, 1, 2);
        BlockPos lamBasin = util.grid().at(5, 2, 2);
        BlockPos press = util.grid().at(5, 4, 2);
        BlockPos uv = util.grid().at(3, 1, 2);
        BlockPos wetHeater = util.grid().at(1, 1, 2);
        BlockPos wetBasin = util.grid().at(1, 2, 2);
        BlockPos mixer = util.grid().at(1, 4, 2);
        BlockPos depot = util.grid().at(7, 1, 5);
        BlockPos spout = util.grid().at(7, 3, 5);
        BlockPos bench = util.grid().at(5, 1, 5);
        BlockPos fixture = util.grid().at(3, 1, 5);

        scene.overlay().showText(90)
            .text("Survival cards are made step by step, the way real boards are, with Create's machines doing the wet work")
            .pointAt(util.vector().topOf(util.grid().at(4, 0, 3)))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(80);
        show(scene, util, cnc);
        scene.idle(10);
        scene.overlay().showControls(util.vector().topOf(cnc), Pointing.DOWN, 25).rightClick()
            .withItem(new ItemStack(VoltaicItems.PHOTOMASK.get()));
        scene.idle(10);
        scene.overlay().showText(90)
            .text("The CNC router drills copper-clad laminate from the photomask, one hole per lead. Shaft at the back")
            .pointAt(util.vector().topOf(cnc))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        show(scene, util, lamHeater);
        show(scene, util, lamBasin);
        show(scene, util, press);
        scene.idle(10);
        prop(scene, lamHeater, "blaze", "kindled");
        scene.overlay().showText(90)
            .text("Heated compacting presses dry film photoresist onto the drilled board. An electric heater under the basin gives the heat")
            .pointAt(util.vector().topOf(lamBasin))
            .placeNearTarget();
        scene.idle(100);
        show(scene, util, uv);
        scene.idle(10);
        prop(scene, uv, "lit", "true");
        scene.overlay().showText(80)
            .text("The UV exposure unit prints the mask onto the resist")
            .pointAt(low(util, uv))
            .placeNearTarget();
        scene.idle(90);
        show(scene, util, wetHeater);
        show(scene, util, wetBasin);
        show(scene, util, mixer);
        scene.idle(10);
        prop(scene, wetHeater, "blaze", "kindled");
        scene.overlay().showText(90)
            .text("Mixing with developer, then heated with etchant, then with stripper turns it into bare copper traces. Etching leaves spent etchant")
            .pointAt(util.vector().topOf(wetBasin))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        show(scene, util, depot);
        show(scene, util, spout);
        scene.idle(10);
        scene.overlay().showText(90)
            .text("A spout lays on green solder mask ink, and white legend ink if you want the part outlines")
            .pointAt(util.vector().topOf(depot))
            .placeNearTarget();
        scene.idle(100);
        show(scene, util, bench);
        show(scene, util, fixture);
        scene.idle(10);
        scene.overlay().showText(90)
            .text("The assembly bench solders the parts on, and the test fixture checks the card")
            .pointAt(util.vector().topOf(bench))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        prop(scene, fixture, "result", "pass");
        scene.effects().indicateSuccess(fixture);
        scene.overlay().showText(90)
            .text("Boards keep their design through every step, so the line automates with belts, depots, pipes and funnels")
            .pointAt(util.vector().topOf(fixture))
            .placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(90)
            .text("Shortcuts cost quality: a cold solder pot or no solder mask leaves faults the test fixture writes on the card")
            .pointAt(util.vector().topOf(fixture))
            .placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    /** Double-sided and 4-layer boards on the same line: plating in an electrolytic cell, inner cores and bonding. */
    public static void layeredBoards(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("layered_boards", "Double-sided and 4-layer boards");
        scene.configureBasePlate(0, 0, 9);
        base(scene, util);
        BlockPos cnc = util.grid().at(7, 1, 2);
        BlockPos lamHeater = util.grid().at(5, 1, 2);
        BlockPos lamBasin = util.grid().at(5, 2, 2);
        BlockPos press = util.grid().at(5, 4, 2);
        BlockPos uv = util.grid().at(3, 1, 2);
        BlockPos wetHeater = util.grid().at(1, 1, 2);
        BlockPos wetBasin = util.grid().at(1, 2, 2);
        BlockPos cell = util.grid().at(1, 3, 2);

        scene.overlay().showText(90)
            .text("Layered boards use the same machines as single-sided ones, with a few extra basin steps")
            .pointAt(util.vector().topOf(util.grid().at(4, 0, 3)))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        show(scene, util, lamHeater);
        show(scene, util, lamBasin);
        show(scene, util, press);
        scene.idle(10);
        prop(scene, lamHeater, "blaze", "kindled");
        scene.overlay().showControls(util.vector().topOf(lamBasin), Pointing.DOWN, 30)
            .withItem(new ItemStack(VoltaicItems.DOUBLE_SIDED_LAMINATE.get()));
        scene.overlay().showText(90)
            .text("Heated compacting of glass panes, phenolic resin and two copper sheets makes double-sided laminate")
            .pointAt(util.vector().topOf(lamBasin))
            .placeNearTarget();
        scene.idle(100);
        show(scene, util, cnc);
        scene.idle(10);
        scene.overlay().showControls(util.vector().topOf(cnc), Pointing.DOWN, 25).rightClick()
            .withItem(new ItemStack(VoltaicItems.PHOTOMASK.get()));
        scene.overlay().showText(90)
            .text("Plot the mask at the drafting table (one acetate film per layer). The CNC router drills the laminate into a drilled panel")
            .pointAt(util.vector().topOf(cnc))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.world().setBlock(cell, VoltaicBlocks.ELECTRODES.getDefaultState().setValue(ElectrodeBlock.FACING, Direction.SOUTH), false);
        show(scene, util, wetHeater);
        show(scene, util, wetBasin);
        scene.idle(5);
        show(scene, util, cell);
        scene.idle(10);
        scene.overlay().showControls(util.vector().topOf(cell), Pointing.DOWN, 30)
            .withItem(new ItemStack(VoltaicItems.DRILLED_PANEL.get()));
        scene.overlay().showText(100)
            .text("Electrolytic electrodes on a basin of copper plating bath line the holes with copper: 2300 C, about 55 s at 42 A")
            .pointAt(util.vector().topOf(cell))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(110);
        scene.overlay().showText(90)
            .text("The plated panel comes out as a drilled board and goes down the normal line: resist, UV, develop, etch, strip, mask")
            .pointAt(util.vector().topOf(wetBasin))
            .placeNearTarget();
        scene.idle(100);
        show(scene, util, uv);
        scene.idle(10);
        prop(scene, uv, "lit", "true");
        scene.overlay().showControls(util.vector().topOf(uv), Pointing.DOWN, 30)
            .withItem(new ItemStack(VoltaicItems.LAMINATED_CORE.get()));
        scene.overlay().showText(100)
            .text("For 4 layers, the inner two are etched first: a laminate with resist becomes a laminated inner core, exposed with the 4-layer mask")
            .pointAt(low(util, uv))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(110);
        scene.overlay().showText(90)
            .text("Develop, etch and strip the core in basins like any board, and it becomes an inner core")
            .pointAt(util.vector().topOf(wetBasin))
            .placeNearTarget();
        scene.idle(100);
        scene.overlay().showControls(util.vector().topOf(lamBasin), Pointing.DOWN, 30)
            .withItem(new ItemStack(VoltaicItems.BONDING_SHEET.get(), 2));
        scene.overlay().showText(100)
            .text("Heated compacting bonds the inner core between two bonding sheets into a multilayer blank. Drill it with the same mask, then plate it")
            .pointAt(util.vector().topOf(lamBasin))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(110);
        scene.overlay().showText(110)
            .text("The payoff: more circuit per card, traces that cross without jumpers, thicker copper, ground planes, and half the cold joints")
            .pointAt(util.vector().topOf(util.grid().at(4, 0, 3)))
            .placeNearTarget();
        scene.idle(120);
        scene.markAsFinished();
    }

    /** Outlines one terminal of a block, the way a spool in hand highlights it. */
    static class TerminalOutline extends net.createmod.ponder.foundation.instruction.TickingInstruction {
        private final BlockPos pos;
        private final int t;
        private final int color;
        private final Object slot = new Object();

        TerminalOutline(BlockPos pos, int t, int color, int ticks) {
            super(false, ticks);
            this.pos = pos;
            this.t = t;
            this.color = color;
        }

        @Override
        public void tick(net.createmod.ponder.foundation.PonderScene scene) {
            super.tick(scene);
            Vec3 c = WireInstruction.terminal(scene, pos, t);
            double r = 1.5 / 16;
            scene.getOutliner().chaseAABB(slot, new AABB(c.subtract(r, r, r), c.add(r, r, r)))
                .lineWidth(1 / 32f).colored(color);
        }
    }
    // ---- radio ----

    /** The crystal set layout shipped in pcb_layouts (radio/crystal_set.pcb). */
    private static final String CRYSTAL_SET = "VB2|6.0|Crystal Set|1|TC,0,0,1,2.5E-4;VC,2,0,1,5.0E-10;W,0,0,0,0.0;W,1,0,0,0.0;W,0,2,0,0.0;W,1,2,0,0.0;W,2,2,0,0.0;W,3,2,0,0.0;W,4,2,0,0.0;XD,2,0,0,0.0;HP,4,0,1,2000.0;W,4,0,0,0.0;C,5,0,1,2.0E-9;W,5,1,1,0.0|A,1,0,0;G,1,0,2";

    private static ItemStack crystalSetCard() {
        return DesignItem.withDesign(new ItemStack(VoltaicItems.CIRCUIT_CARD.get()), BoardDesign.decode(CRYSTAL_SET));
    }

    public static void aerial(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("radio_aerial", "Aerials and earths for radio boards");
        scene.configureBasePlate(0, 0, 8);
        base(scene, util);
        BlockPos board = util.grid().at(2, 1, 2);
        BlockPos stake = util.grid().at(2, 1, 4);
        BlockPos top = util.grid().at(6, 4, 2);

        layCard(scene, util, board, crystalSetCard());
        show(scene, util, board);
        scene.idle(10);
        scene.overlay().showText(90)
            .text("A radio board has an aerial post and an earth post, drawn at the drafting table like any other pin")
            .pointAt(low(util, board))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        for (int y = 1; y <= 4; y++) {
            show(scene, util, util.grid().at(6, y, 2));
            scene.idle(4);
        }
        scene.overlay().showText(90)
            .text("Stack aerial masts and cap them with an aerial insulator. Masts can stand on masts as high as you like")
            .pointAt(util.vector().topOf(top))
            .placeNearTarget();
        scene.idle(100);
        wire(scene, board, 0, top, 0, WireInstruction.LINE);
        scene.overlay().showText(100)
            .text("Wire the aerial post up to the insulator. The wire beyond the board is the aerial: run it on from insulator to insulator, high and long")
            .pointAt(util.vector().topOf(top))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(110);
        show(scene, util, stake);
        scene.idle(10);
        wire(scene, board, 1, stake, 0, WireInstruction.MINUS);
        scene.overlay().showText(90)
            .text("Drive an earth stake into the ground and wire the earth post to it. Without one, the station works poorly")
            .pointAt(low(util, stake))
            .placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(110)
            .text("Waves cross the world instantly and pass through blocks. What decides range is height, length, tuning and power")
            .pointAt(util.vector().topOf(top))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(90)
            .text("Tune with the board's coil and capacitor knobs. Engineer's goggles on the board show what the aerial hears")
            .pointAt(low(util, board))
            .placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    public static void loopAerial(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("loop_aerial", "Finding a station with a loop aerial");
        scene.configureBasePlate(0, 0, 7);
        base(scene, util);
        BlockPos board = util.grid().at(1, 1, 2);
        BlockPos loop = util.grid().at(4, 1, 2);
        layCard(scene, util, board, crystalSetCard());
        show(scene, util, board);
        show(scene, util, loop);
        scene.idle(15);
        scene.overlay().showText(90)
            .text("A loop aerial is four turns of wire on a frame that turns. It is the coil of the receiver's tuned circuit")
            .pointAt(util.vector().topOf(loop).add(0, 0.8, 0))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        wire(scene, board, 0, loop, 0, WireInstruction.PLUS);
        wire(scene, board, 1, loop, 1, WireInstruction.MINUS);
        scene.overlay().showText(90)
            .text("Wire its + post to the board's aerial post and its - post back to the earth post, with a tuning capacitor across them on the board")
            .pointAt(util.vector().topOf(loop))
            .placeNearTarget();
        scene.idle(100);
        scene.overlay().showControls(util.vector().topOf(loop).add(0, 0.8, 0), Pointing.DOWN, 40).rightClick();
        for (int b = 5; b <= 60; b += 5) {
            int bearing = b;
            scene.world().modifyBlockEntityNBT(util.select().position(loop), LoopAerialBlockEntity.class,
                nbt -> nbt.putInt("Bearing", bearing));
            scene.idle(4);
        }
        scene.overlay().showText(100)
            .text("Hold right-click on it and drag to turn the frame")
            .pointAt(util.vector().topOf(loop).add(0, 0.8, 0))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(110);
        scene.overlay().showText(110)
            .text("A loop hears a station loudest edge-on and not at all face-on. Turn it until the station fades away: the pointer then aims at the transmitter, or straight away from it")
            .pointAt(util.vector().topOf(loop))
            .placeNearTarget();
        scene.idle(120);
        scene.overlay().showText(100)
            .text("Take bearings from two places some way apart: where the lines cross, the transmitter stands. Goggles show the bearing")
            .pointAt(util.vector().topOf(loop))
            .placeNearTarget();
        scene.idle(110);
        scene.overlay().showText(90)
            .text("A loop is a weak aerial, so it wants a sensitive set and a station not too far off")
            .pointAt(low(util, board))
            .placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    public static void hornSpeaker(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("horn_speaker", "Playing sound through a horn loudspeaker");
        scene.configureBasePlate(0, 0, 7);
        base(scene, util);
        BlockPos gen = util.grid().at(1, 1, 2);
        BlockPos horn = util.grid().at(4, 1, 2);
        show(scene, util, horn);
        scene.idle(10);
        scene.overlay().showText(90)
            .text("A horn loudspeaker plays whatever current flows through its 8 ohm coil, for everyone nearby to hear")
            .pointAt(util.vector().topOf(horn))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        show(scene, util, gen);
        scene.idle(10);
        wire(scene, gen, 0, horn, 0, WireInstruction.AC);
        wire(scene, gen, 1, horn, 1, WireInstruction.MINUS);
        scene.overlay().showText(90)
            .text("Feed it a waveform: a function generator's tone, an alternator's whine, mains hum")
            .pointAt(util.vector().topOf(gen))
            .placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(90)
            .text("About 1 W is loud. It is rated 10 W: hold it far over that and the coil burns open")
            .pointAt(util.vector().topOf(horn))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(100)
            .text("Circuit boards play their own audio through the speaker and headphone parts drawn on them")
            .pointAt(util.vector().topOf(horn))
            .placeNearTarget();
        scene.idle(110);
        scene.markAsFinished();
    }

    // ---- control of a machine's field ----

    public static void voltageRegulator(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("voltage_regulator", "Holding a dynamo's voltage steady");
        scene.configureBasePlate(0, 0, 7);
        base(scene, util);
        BlockPos cm = util.grid().at(6, 1, 1);
        BlockPos dyn = util.grid().at(5, 1, 1);
        BlockPos reg = util.grid().at(4, 1, 4);
        BlockPos lamp = util.grid().at(2, 1, 1);
        BlockPos heater = util.grid().at(1, 1, 4);

        scene.world().showSection(util.select().fromTo(cm, dyn), Direction.DOWN);
        scene.idle(5);
        show(scene, util, lamp);
        scene.idle(10);
        spin(scene, util.select().fromTo(cm, dyn), -128);
        wire(scene, dyn, 0, lamp, 0, WireInstruction.PLUS);
        wire(scene, dyn, 1, lamp, 1, WireInstruction.MINUS);
        lamp(scene, lamp, 15);
        scene.idle(20);
        show(scene, util, heater);
        scene.idle(10);
        wire(scene, lamp, 0, heater, 0, WireInstruction.PLUS);
        wire(scene, lamp, 1, heater, 1, WireInstruction.MINUS);
        lamp(scene, lamp, 5);
        scene.overlay().showText(90)
            .text("A dynamo's voltage sags as its load grows: switch on something big and the lamps dim")
            .pointAt(util.vector().centerOf(lamp))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        show(scene, util, reg);
        scene.idle(15);
        wire(scene, dyn, 0, reg, 0, WireInstruction.PLUS);
        wire(scene, dyn, 1, reg, 1, WireInstruction.MINUS);
        scene.overlay().showText(90)
            .text("A voltage regulator watches the output through its two sense posts")
            .pointAt(low(util, reg))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        wire(scene, dyn, 0, reg, 2, WireInstruction.LINE);
        wire(scene, reg, 3, dyn, 2, WireInstruction.LINE);
        wire(scene, dyn, 3, dyn, 1, WireInstruction.MINUS);
        scene.idle(10);
        lamp(scene, lamp, 15);
        scene.effects().indicateSuccess(reg);
        scene.overlay().showText(110)
            .text("Its other two posts are a stack of carbon discs. Wire them into the dynamo's field: + through the pile to F+, and F- back to -")
            .pointAt(util.vector().topOf(dyn))
            .placeNearTarget();
        scene.idle(120);
        scene.overlay().showText(90)
            .text("Voltage too low, and it squeezes the discs: more field current brings it back. The lamp holds steady whatever the load")
            .pointAt(util.vector().centerOf(lamp))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showControls(util.vector().topOf(reg), Pointing.DOWN, 30).rightClick();
        scene.idle(10);
        scene.overlay().showText(80)
            .text("Hold right-click on it and drag to set the voltage it holds")
            .pointAt(low(util, reg))
            .placeNearTarget();
        scene.idle(90);
        scene.markAsFinished();
    }

    public static void wardLeonard(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("ward_leonard", "Steering a motor with the Field Controller");
        scene.configureBasePlate(0, 0, 8);
        base(scene, util);
        BlockPos cm = util.grid().at(7, 1, 1);
        BlockPos gen = util.grid().at(6, 1, 1);
        BlockPos bat = util.grid().at(6, 1, 5);
        BlockPos ctl = util.grid().at(4, 1, 5);
        BlockPos motor = util.grid().at(2, 1, 1);
        BlockPos fan = util.grid().at(0, 1, 1);
        Selection drive = util.select().fromTo(fan, motor);

        scene.world().showSection(util.select().fromTo(gen, cm), Direction.DOWN);
        spin(scene, util.select().fromTo(gen, cm), -128);
        scene.idle(10);
        scene.world().showSection(drive, Direction.DOWN);
        scene.idle(10);
        wire(scene, gen, 0, motor, 0, WireInstruction.PLUS);
        wire(scene, gen, 1, motor, 1, WireInstruction.MINUS);
        scene.overlay().showText(90)
            .text("Wire a dynamo straight to a motor, and the motor follows the dynamo's voltage")
            .pointAt(util.vector().topOf(motor))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        show(scene, util, bat);
        scene.idle(5);
        show(scene, util, ctl);
        scene.idle(10);
        wire(scene, bat, 0, ctl, 0, WireInstruction.PLUS);
        wire(scene, bat, 1, ctl, 1, WireInstruction.MINUS);
        wire(scene, ctl, 2, gen, 2, WireInstruction.LINE);
        wire(scene, ctl, 3, gen, 3, WireInstruction.LINE);
        scene.overlay().showText(100)
            .text("A Field Controller feeds the dynamo's field, F+ and F-, from a battery: a few amps that steer the whole machine")
            .pointAt(util.vector().topOf(ctl))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(110);
        wire(scene, bat, 0, motor, 2, WireInstruction.PLUS);
        wire(scene, bat, 1, motor, 3, WireInstruction.MINUS);
        scene.overlay().showText(80)
            .text("Give the motor's own field the battery too, so it keeps its torque at low speed")
            .pointAt(util.vector().topOf(motor))
            .placeNearTarget();
        scene.idle(90);
        scene.overlay().showControls(util.vector().topOf(ctl), Pointing.DOWN, 30).rightClick();
        scene.idle(10);
        prop(scene, ctl, "handle", "3");
        spin(scene, drive, 32);
        scene.idle(20);
        prop(scene, ctl, "handle", "4");
        spin(scene, drive, 112);
        scene.overlay().showText(90)
            .text("Hold right-click and drag to push the handle forward: the motor runs up smoothly, and no power is burnt in resistors")
            .pointAt(util.vector().topOf(ctl))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        prop(scene, ctl, "handle", "2");
        spin(scene, drive, 0);
        scene.idle(20);
        prop(scene, ctl, "handle", "0");
        spin(scene, drive, -112);
        scene.overlay().showText(90)
            .text("Drag the other way to pull it back: through off, and on into reverse")
            .pointAt(util.vector().topOf(ctl))
            .placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(80)
            .text("A redstone signal winds it back towards off, so a limit switch can stop a hoist at the top")
            .pointAt(util.vector().topOf(ctl))
            .placeNearTarget();
        scene.idle(90);
        scene.markAsFinished();
    }

    // ---- earthing ----

    public static void earthing(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("earthing", "Earthing and the Earth Leakage Breaker");
        scene.configureBasePlate(0, 0, 8);
        base(scene, util);
        BlockPos cm = util.grid().at(7, 1, 2);
        BlockPos dyn = util.grid().at(6, 1, 2);
        BlockPos neutral = util.grid().at(6, 1, 5);
        BlockPos elcb = util.grid().at(4, 1, 3);
        BlockPos motor = util.grid().at(1, 1, 2);
        BlockPos stake = util.grid().at(1, 1, 5);
        Selection drive = util.select().fromTo(0, 1, 2, 1, 1, 2);
        int frame = 4; // a motor's earth terminal comes after its four of its own

        scene.world().showSection(util.select().fromTo(dyn, cm), Direction.DOWN);
        spin(scene, util.select().fromTo(dyn, cm), -128);
        scene.idle(5);
        scene.world().showSection(drive, Direction.DOWN);
        scene.idle(10);
        wire(scene, dyn, 0, motor, 0, WireInstruction.PLUS, 440);
        wire(scene, dyn, 1, motor, 1, WireInstruction.MINUS, 440);
        spin(scene, drive, 112);
        scene.overlay().showText(100)
            .text("Damp, floods and overvoltage wear out a machine's insulation. When it fails, the winding joins the metal frame")
            .pointAt(util.vector().topOf(motor))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(110);
        scene.overlay().showText(100)
            .text("Nothing trips: the frame just sits at the full voltage, and whoever touches it becomes the way to earth")
            .pointAt(util.vector().topOf(motor))
            .placeNearTarget();
        scene.idle(110);
        show(scene, util, neutral);
        scene.idle(10);
        wire(scene, dyn, 1, neutral, 0, WireInstruction.MINUS);
        scene.overlay().showText(90)
            .text("Earth the supply first: wire the dynamo's - to an earth stake. Clay and wet ground earth best, sand and rock badly")
            .pointAt(low(util, neutral))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        show(scene, util, stake);
        scene.idle(10);
        wire(scene, motor, frame, stake, 0, EARTH);
        scene.overlay().showText(100)
            .text("Then the machine: its frame has an earth terminal, marked green while you hold a spool. Wire it to a stake as well")
            .pointAt(low(util, stake))
            .placeNearTarget();
        scene.idle(110);
        show(scene, util, elcb);
        scene.idle(15);
        wire(scene, dyn, 0, elcb, 0, WireInstruction.PLUS);
        wire(scene, dyn, 1, elcb, 1, WireInstruction.MINUS);
        wire(scene, elcb, 2, motor, 0, WireInstruction.PLUS);
        wire(scene, elcb, 3, motor, 1, WireInstruction.MINUS);
        prop(scene, elcb, "open", "false");
        scene.overlay().showText(110)
            .text("Soil passes only a few amps, too little for a fuse. An Earth Leakage Breaker compares what goes out with what comes back")
            .pointAt(util.vector().centerOf(elcb))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(120);
        smoke(scene, util.vector().topOf(motor), 25);
        scene.idle(15);
        prop(scene, elcb, "tripped", "true");
        prop(scene, elcb, "open", "true");
        spin(scene, drive, 0);
        scene.overlay().showText(90)
            .text("30 mA missing, and it cuts both wires within a twentieth of a second")
            .pointAt(util.vector().centerOf(elcb))
            .placeNearTarget();
        scene.idle(100);
        scene.overlay().showControls(util.vector().topOf(elcb), Pointing.DOWN, 30).rightClick().whileSneaking();
        scene.idle(10);
        scene.overlay().showText(90)
            .text("Sneak-right-click it while it is on to press its test button. Hold right-click on it and drag to change what it trips at")
            .pointAt(util.vector().centerOf(elcb))
            .placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    // ---- magnets ----

    /** A bolt, for show, with its foot at {@code at}. */
    private static void bolt(CreateSceneBuilder scene, Vec3 at) {
        scene.world().createEntity(w -> {
            net.minecraft.world.entity.LightningBolt b = new net.minecraft.world.entity.LightningBolt(
                net.minecraft.world.entity.EntityType.LIGHTNING_BOLT, w);
            b.setVisualOnly(true);
            b.setPos(at);
            return b;
        });
        scene.effects().emitParticles(at, scene.effects().simpleParticleEmitter(ParticleTypes.ELECTRIC_SPARK, Vec3.ZERO), 12, 3);
    }

    public static void lightning(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("lightning", "Lightning, Rods and Surge Arresters");
        scene.configureBasePlate(0, 0, 9);
        base(scene, util);
        BlockPos dyn = util.grid().at(7, 1, 2), cm = util.grid().at(8, 1, 2), neutral = util.grid().at(7, 1, 4);
        BlockPos pole = util.grid().at(5, 3, 2), heater = util.grid().at(2, 1, 2);
        BlockPos arrester = util.grid().at(1, 1, 1), stake = util.grid().at(0, 1, 3);
        BlockPos rod = util.grid().at(4, 3, 5), rodStake = util.grid().at(2, 1, 5);
        int frame = 2; // the heater's earth terminal comes after its two of its own

        scene.world().showSection(util.select().fromTo(dyn, cm), Direction.DOWN);
        spin(scene, util.select().fromTo(dyn, cm), -128);
        scene.world().showSection(util.select().fromTo(5, 1, 2, 5, 3, 2), Direction.DOWN);
        show(scene, util, heater);
        scene.idle(10);
        for (int t = 0; t < 2; t++) {
            wire(scene, dyn, t, pole, t, t == 0 ? WireInstruction.PLUS : WireInstruction.MINUS);
            wire(scene, pole, t, heater, t, t == 0 ? WireInstruction.PLUS : WireInstruction.MINUS);
        }
        scene.overlay().showText(80)
            .text("A line in the open draws lightning from as far to the side as it is high")
            .pointAt(util.vector().topOf(pole))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(70);
        bolt(scene, util.vector().topOf(pole));
        scene.idle(5);
        smoke(scene, util.vector().topOf(heater), 25);
        scene.idle(20);
        scene.overlay().showText(100)
            .text("Thirty thousand amps look for the way to earth, and go through the insulation of whatever the line feeds")
            .pointAt(util.vector().topOf(heater))
            .placeNearTarget();
        scene.idle(110);

        scene.world().showSection(util.select().fromTo(1, 1, 1, 1, 1, 2), Direction.DOWN);
        show(scene, util, stake);
        scene.idle(10);
        wire(scene, heater, 0, arrester, 0, WireInstruction.PLUS);
        wire(scene, heater, 1, arrester, 1, WireInstruction.MINUS);
        scene.overlay().showText(90)
            .text("Put a Surge Arrester right beside the machine, with one of its upper posts on each wire of the line")
            .pointAt(util.vector().centerOf(arrester))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        wire(scene, arrester, 2, stake, 0, EARTH);
        wire(scene, heater, frame, stake, 0, EARTH);
        scene.overlay().showText(100)
            .text("Wire it to an earth stake close by, and the machine's frame to the same one. That way both go up together")
            .pointAt(low(util, stake))
            .placeNearTarget();
        scene.idle(110);
        scene.overlay().showControls(util.vector().topOf(arrester), Pointing.DOWN, 40).rightClick();
        scene.overlay().showText(70)
            .text("Hold right-click and drag to set the voltage of the line")
            .pointAt(util.vector().centerOf(arrester))
            .placeNearTarget();
        scene.idle(80);
        bolt(scene, util.vector().topOf(pole));
        scene.effects().emitParticles(low(util, stake), scene.effects().simpleParticleEmitter(ParticleTypes.ELECTRIC_SPARK, Vec3.ZERO), 6, 4);
        scene.idle(25);
        scene.overlay().showText(110)
            .text("Its discs insulate at the line's voltage and conduct far above it. Its counter counts the surge, and the machine runs on")
            .pointAt(util.vector().centerOf(arrester))
            .placeNearTarget();
        scene.idle(120);

        show(scene, util, neutral);
        scene.idle(5);
        wire(scene, dyn, 1, neutral, 0, WireInstruction.MINUS);
        scene.overlay().showText(100)
            .text("Bolts that only strike nearby lift every open wire too. Against those it is enough to earth one side of the supply")
            .pointAt(low(util, neutral))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(110);
        scene.world().showSection(util.select().fromTo(4, 1, 5, 4, 3, 5), Direction.DOWN);
        show(scene, util, rodStake);
        scene.idle(10);
        wire(scene, rod, 0, rodStake, 0, EARTH);
        scene.overlay().showText(110)
            .text("A Lightning Rod takes a wire at its foot. With a stake of its own it leads bolts past your roof and your wires")
            .pointAt(util.vector().topOf(rod))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(70);
        bolt(scene, util.vector().topOf(rod));
        scene.idle(50);
        scene.markAsFinished();
    }

    public static void electromagnet(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("electromagnet", "Picking out iron with an Electromagnet");
        scene.configureBasePlate(0, 0, 7);
        base(scene, util);
        BlockPos depot = util.grid().at(3, 1, 2);
        BlockPos magnet = util.grid().at(3, 2, 2);
        BlockPos funnel = util.grid().at(2, 2, 2);
        BlockPos out = util.grid().at(2, 1, 2);
        BlockPos knife = util.grid().at(5, 1, 3);
        BlockPos bat = util.grid().at(6, 1, 1);

        show(scene, util, depot);
        scene.idle(10);
        scene.world().createItemOnBeltLike(depot, Direction.EAST, new ItemStack(Items.IRON_INGOT, 4));
        scene.idle(25);
        show(scene, util, magnet);
        scene.idle(10);
        scene.overlay().showText(80)
            .text("An electromagnet's pole face points the way you clicked: against a ceiling or over a belt it hangs face down")
            .pointAt(util.vector().centerOf(magnet))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(90);
        show(scene, util, bat);
        show(scene, util, knife);
        scene.idle(10);
        wire(scene, bat, 0, knife, 0, WireInstruction.PLUS);
        wire(scene, knife, 2, magnet, 0, WireInstruction.PLUS);
        wire(scene, magnet, 1, bat, 1, WireInstruction.MINUS);
        scene.idle(10);
        scene.overlay().showControls(util.vector().topOf(knife), Pointing.DOWN, 25).rightClick();
        scene.idle(10);
        prop(scene, knife, "open", "false");
        scene.idle(30);
        scene.world().removeItemsFromBelt(depot);
        scene.effects().indicateSuccess(magnet);
        scene.overlay().showText(100)
            .text("On 120 V DC it builds its field in a second or two, then lifts iron off a belt or depot and holds it for as long as the current flows")
            .pointAt(util.vector().centerOf(magnet))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(110);
        show(scene, util, out);
        scene.world().showSection(util.select().position(funnel), Direction.EAST);
        scene.idle(15);
        scene.world().flapFunnel(funnel, true);
        scene.world().createItemOnBeltLike(out, Direction.EAST, new ItemStack(Items.IRON_INGOT, 4));
        scene.overlay().showText(80)
            .text("A funnel or a mechanical arm takes what it holds off its face")
            .pointAt(util.vector().centerOf(funnel))
            .placeNearTarget();
        scene.idle(90);
        scene.world().removeItemsFromBelt(out);
        scene.world().createItemOnBeltLike(depot, Direction.EAST, new ItemStack(AllItems.CRUSHED_GOLD.get(), 8));
        // the magnet hides what lies on the depot
        scene.overlay().showControls(util.vector().blockSurface(depot, Direction.NORTH), Pointing.UP, 60)
            .withItem(new ItemStack(AllItems.CRUSHED_GOLD.get()));
        scene.idle(30);
        scene.world().flapFunnel(funnel, true);
        scene.world().createItemOnBeltLike(out, Direction.EAST, new ItemStack(Items.IRON_NUGGET, 2));
        scene.overlay().showText(100)
            .text("Crushed gold and copper ore and sand carry a little magnetic mineral: passing the magnet, they give up iron nuggets")
            .pointAt(util.vector().topOf(depot))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(110);
        scene.overlay().showText(90)
            .text("It also catches minecarts, golems and iron armour, and holds up iron blocks, sand and anvils until it is switched off")
            .pointAt(util.vector().centerOf(magnet))
            .placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    public static void liftingMagnet(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("lifting_magnet", "Moving iron blocks with a Lifting Magnet");
        scene.configureBasePlate(0, 0, 7);
        scene.scaleSceneView(0.9f);
        base(scene, util);
        BlockPos pulley = util.grid().at(3, 5, 2);
        BlockPos magnet = util.grid().at(3, 4, 2);
        BlockPos iron = util.grid().at(3, 1, 2);
        BlockPos bat = util.grid().at(6, 1, 4);
        BlockPos grab = util.grid().at(4, 1, 4);
        BlockPos release = util.grid().at(2, 1, 4);

        ElementLink<WorldSectionElement> cargo =
            scene.world().showIndependentSection(util.select().position(iron), Direction.DOWN);
        scene.world().showSection(util.select().fromTo(pulley, util.grid().at(4, 5, 2)), Direction.DOWN);
        scene.idle(5);
        ElementLink<WorldSectionElement> load =
            scene.world().showIndependentSection(util.select().position(magnet), Direction.UP);
        scene.idle(10);
        scene.overlay().showText(100)
            .text("A contraption takes a plain electromagnet off the grid. A lifting magnet keeps its grip with no power at all")
            .pointAt(util.vector().centerOf(magnet))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(110);
        scene.world().movePulley(pulley, 2, 30);
        scene.world().moveSection(load, util.vector().of(0, -2, 0), 30);
        scene.idle(40);
        show(scene, util, bat);
        show(scene, util, grab);
        show(scene, util, release);
        scene.idle(10);
        BlockPos low = util.grid().at(3, 2, 2);
        Vec3 down = util.vector().of(0, -2, 0);
        magnetWires(scene, magnet, down, grab, release, bat, 175);
        scene.idle(15);
        scene.overlay().showControls(util.vector().topOf(grab), Pointing.DOWN, 30).rightClick();
        scene.idle(10);
        prop(scene, grab, "open", "false");
        scene.idle(30);
        prop(scene, magnet, "magnetized", "true");
        prop(scene, grab, "open", "true");
        scene.overlay().showText(110)
            .text("Two windings, each through its own switch. About 4 seconds of 120 V on the grab posts turns its magnet on, and the flag shows red")
            .pointAt(util.vector().centerOf(low))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(120);
        scene.world().movePulley(pulley, -2, 40);
        scene.world().moveSection(load, util.vector().of(0, 2, 0), 40);
        scene.world().moveSection(cargo, util.vector().of(0, 2, 0), 40);
        scene.idle(45);
        scene.overlay().showText(90)
            .text("Lift, and the block that touches its face comes along: rope pulleys, gantries, pistons and bearings all carry it")
            .pointAt(util.vector().centerOf(util.grid().at(3, 3, 2)))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.world().movePulley(pulley, 2, 40);
        scene.world().moveSection(load, down, 40);
        scene.world().moveSection(cargo, down, 40);
        scene.idle(45);
        magnetWires(scene, magnet, down, grab, release, bat, 170);
        scene.overlay().showControls(util.vector().topOf(release), Pointing.DOWN, 30).rightClick();
        scene.idle(10);
        prop(scene, release, "open", "false");
        scene.idle(30);
        prop(scene, magnet, "magnetized", "false");
        prop(scene, release, "open", "true");
        scene.overlay().showText(110)
            .text("Put down, its wires string themselves again. The same pulse on the release posts lets go. Both are only for pulses: left on, a winding burns out")
            .pointAt(util.vector().centerOf(low))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(130);
        scene.world().movePulley(pulley, -2, 40);
        scene.world().moveSection(load, util.vector().of(0, 2, 0), 40);
        scene.idle(50);
        scene.markAsFinished();
    }

    /** A lifting magnet's four wires, while it stands {@code moved} from its place in the scene. */
    private static void magnetWires(CreateSceneBuilder scene, BlockPos magnet, Vec3 moved, BlockPos grab, BlockPos release,
                                    BlockPos bat, int ticks) {
        wire(scene, bat, 0, grab, 0, WireInstruction.PLUS, ticks);
        wire(scene, grab, 0, release, 0, WireInstruction.PLUS, ticks);
        scene.addInstruction(new WireInstruction(magnet, 0, moved, grab, 2, WireInstruction.PLUS, ticks));
        scene.addInstruction(new WireInstruction(magnet, 2, moved, release, 2, WireInstruction.PLUS, ticks));
        scene.addInstruction(new WireInstruction(magnet, 1, moved, bat, 1, WireInstruction.MINUS, ticks));
        scene.addInstruction(new WireInstruction(magnet, 3, moved, bat, 1, WireInstruction.MINUS, ticks));
    }

    // ---- energy ----

    public static void wattHourMeter(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("watt_hour_meter", "Counting energy with a Watt-Hour Meter");
        scene.configureBasePlate(0, 0, 7);
        base(scene, util);
        BlockPos cm = util.grid().at(6, 1, 2);
        BlockPos dyn = util.grid().at(5, 1, 2);
        BlockPos meter = util.grid().at(3, 1, 2);
        BlockPos heater = util.grid().at(1, 1, 2);
        BlockPos comp = util.grid().at(3, 1, 3);
        BlockPos rlamp = util.grid().at(3, 1, 4);

        scene.world().showSection(util.select().fromTo(dyn, cm), Direction.DOWN);
        spin(scene, util.select().fromTo(dyn, cm), -128);
        show(scene, util, heater);
        scene.idle(10);
        show(scene, util, meter);
        scene.idle(10);
        wire(scene, dyn, 0, meter, 0, WireInstruction.PLUS);
        wire(scene, dyn, 1, meter, 1, WireInstruction.MINUS);
        scene.idle(10);
        wire(scene, meter, 2, heater, 0, WireInstruction.PLUS);
        wire(scene, meter, 3, heater, 1, WireInstruction.MINUS);
        scene.overlay().showText(90)
            .text("A watt-hour meter goes between the supply and what you want to measure: line on the left pair, load on the right")
            .pointAt(util.vector().topOf(meter))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(90)
            .text("Its disc turns once for every 4 watt-hours, so its speed is the power flowing now. Dials behind the glass add it up")
            .pointAt(util.vector().centerOf(meter))
            .placeNearTarget();
        scene.idle(100);
        scene.overlay().showControls(util.vector().topOf(meter), Pointing.DOWN, 30).rightClick();
        scene.idle(10);
        scene.overlay().showText(80)
            .text("Right-click it to read the register. It counts DC and AC alike, and backwards when power comes back")
            .pointAt(util.vector().topOf(meter))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(90);
        show(scene, util, comp);
        show(scene, util, rlamp);
        scene.idle(10);
        prop(scene, comp, "powered", "true");
        prop(scene, rlamp, "lit", "true");
        scene.idle(8);
        prop(scene, comp, "powered", "false");
        prop(scene, rlamp, "lit", "false");
        scene.overlay().showText(90)
            .text("A comparator gives a short pulse for every kilowatt-hour: count them, or bill your neighbours")
            .pointAt(util.vector().centerOf(rlamp))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.markAsFinished();
    }

    // ---- Morse tape ----

    public static void morseTape(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("morse_tape", "Sending and recording Morse on tape");
        scene.configureBasePlate(0, 0, 7);
        base(scene, util);
        BlockPos tx = util.grid().at(1, 1, 2);
        BlockPos motor = util.grid().at(1, 1, 3);
        BlockPos rx = util.grid().at(5, 1, 2);
        Selection dust = util.select().fromTo(2, 1, 2, 4, 1, 2);

        show(scene, util, tx);
        scene.idle(10);
        scene.overlay().showControls(util.vector().topOf(tx), Pointing.DOWN, 40)
            .withItem(new ItemStack(VoltaicItems.TAPE_PUNCH.get()));
        scene.overlay().showText(90)
            .text("Write a message with the Tape Punch: it punches paper tape in Morse")
            .pointAt(util.vector().topOf(tx))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showControls(util.vector().topOf(tx), Pointing.DOWN, 30).rightClick()
            .withItem(new ItemStack(VoltaicItems.PUNCHED_TAPE.get()));
        scene.idle(20);
        show(scene, util, motor);
        spin(scene, util.select().fromTo(motor, tx), 64);
        scene.world().showSection(dust, Direction.DOWN);
        show(scene, util, rx);
        scene.idle(15);
        scene.overlay().showText(120)
            .text("Feed the tape to a Tape Transmitter. As its shaft turns it gives a redstone signal for each dot and dash: 64 RPM is about 10 words a minute")
            .pointAt(util.vector().topOf(tx))
            .placeNearTarget()
            .attachKeyFrame();
        int[] letters = {12, 4, 4, 4, 12, 4, 4, 12, 12, 4, 12, 4, 4, 4, 12, 4}; // CQ, in ticks: on, off, on, off ...
        for (int k = 0; k < letters.length; k++) {
            String on = k % 2 == 0 ? "true" : "false";
            prop(scene, tx, "powered", on);
            scene.world().modifyBlocks(dust, s -> with(s, "power", on.equals("true") ? "15" : "0"), false);
            scene.idle(letters[k]);
        }
        scene.idle(20);
        scene.overlay().showText(110)
            .text("A Morse Register inks what it hears, a redstone signal or current in its coil, on a roll of paper tape. Take the tape out and use it to read the marks")
            .pointAt(util.vector().centerOf(rx))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(100)
            .text("Beside a transmitter board the tape works the board's telegraph key, so the message goes out by radio")
            .pointAt(util.vector().centerOf(tx))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(110);
        scene.markAsFinished();
    }
}
