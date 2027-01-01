## Do I need to know electronics?

No. Two wires and a dynamo light a lamp, and the [lessons](Lessons) take it from there, one idea at a time. [Where to start](Where-to-start) says what to make first. If you do know some, circuits from a textbook work here.

## Can I get through it in survival?

Yes. Everything that isn't creative test gear can be made, and nothing needs the Nether. A [first lamp](Light-your-first-lamp) takes a handful of copper and iron. Circuit boards take a [small production line](The-fabrication-line), most of it in Create machines that you already have.

## What does a water wheel run?

One 100 W lamp. A large one runs four. **1 SU of stress is 1 watt**, and a dynamo keeps about 70 for itself. The table is on [Light your first lamp](Light-your-first-lamp#how-much-will-it-run). For more, put a [battery](Lead-Acid-Battery) beside the dynamo, or a windmill or steam engine in front of it.

## My dynamo gives 2 volts

It turns too slowly. Below about 80 RPM a dynamo can't build up its own field. It wants **128 RPM**: each large cog that drives a small one doubles the speed. More in [Nothing happens](Nothing-happens).

## My board burned out at once

It was probably on 120 V. Small boards run on 5 or 12 V: put a [thermopile](Thermopile) on a campfire for that. See [Power for it](Your-first-circuit-board#power-for-it) and [Something burned out](Something-burned-out).

## Does it work with RF or FE, or with other electricity mods?

There is no converter to FE. Volts and amps don't translate into a number in a buffer, so wires and cables of other mods don't join to these. A **shaft** is the way across: a motor here can turn a generator there, and the other way round.

## Will it slow my game or my server down?

Steady circuits cost next to nothing: lamps, batteries, long lines. Radio, sparks and computers cost the most. When there isn't time for all of it, circuits run in slow motion and the game goes on. [It runs slowly](It-runs-slowly) says what to change.

## Do circuits run when I am far away?

A circuit runs while **any** of its blocks is loaded, and stands still when the last one unloads. Batteries keep their charge.

## Do schematics copy the wiring?

Yes: wires, boards, settings and all. See [Schematics](Schematics).

## JEI doesn't show every recipe

It shows those of the crafting table and of Create's machines. Recipes of the mod's own kinds, electrolysis and magnetic separation, are on the pages of what they make, here and in the guide (<kbd>H</kbd>).

## Can I give a circuit board to a friend?

Yes, as a card or as a file. The drafting table keeps your drawings as `.pcb` files in the `pcb_layouts` folder of your game folder. Copy one into the same folder on another computer and it is in the list there. [More about the drafting table](Drafting-Table#saving).

## Can I put it in a modpack?

Yes. It is free software under the GPL-3.0.

## Is there a Fabric version, or one for a newer Minecraft?

Not now. It is made for Minecraft 1.21.1 with NeoForge.

## I found a bug

[Open an issue](https://github.com/BernasDzn/create-voltaic/issues). Say which version you have (it is in the jar's name), add the log, and a schematic of the circuit if you can save one.
