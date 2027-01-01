---
title: Where to start
summary: Six stages in order, from one lamp to your first circuit board. After those, the mod goes six ways, and you choose.
icon: minecraft:compass
order: 5
tags: begin, beginner, start, first, progression, progress, path, order, tutorial, new, quest, roadmap, how to
---
Begin at the top. Each stage says what you need, what you get for it, and what to make, and the steps **tick themselves off** as you play. Click a step to read how it is done.

```path
```

You need Create and nothing else to begin: a shaft that turns, a little copper, some iron. You don't have to know anything about electricity. The [lessons](guide:learn/index) explain it on the way, one idea at a time.

> [!TIP]
> Make [Engineer's Goggles](item:create:goggles) early. Look at anything electrical with them on, and they show its volts, amps and watts.

## The way in

```stage
id: light
name: First light
icon: incandescent_lamp
gives: Light wherever a wire reaches.
needs: A [Water Wheel](item:create:water_wheel) and a few cogwheels, copper, iron, glass
read: learn/first_lamp
make: dynamo | Turns a shaft into electricity. It wants 128 RPM.
make: incandescent_lamp | Empty until a bulb is in it.
make: lamp_bulb_120v_100w | Goes into the socket with a right-click.
make: copper_wire_light | One ingot makes 16.
do: light
```

```stage
id: house
name: A wired house
icon: fuse_box
gives: Switches for the lights, and a mistake that costs you a fuse and not a machine.
needs: A [Mechanical Press](item:create:mechanical_press), for iron sheets
read: learn/loop, learn/series_parallel, learn/short_circuit
make: knife_switch | Breaks the loop, and the light goes out.
do: switch
do: both
make: fuse_box | Put it between the dynamo and everything else.
do: fuse
```

```stage
id: store
name: Power that lasts
icon: lead_acid_battery
gives: Light when the wind drops, and for a while far more power than your water wheel has.
needs: Zinc and iron sheets
read: learn/store
make: lead_acid_battery | Stores 4.8 kWh. It fills from a single water wheel.
make: relay | Lets go of the battery before it starts turning the dynamo.
do: store
```

```stage
id: heat
name: Heat and brass
icon: electric_heater
gives: Every heated recipe of Create without a blaze burner. Brass, before you have seen the Nether.
needs: 2 kW: a windmill with 40 sails, or the battery you have. A [Basin](item:create:basin) and a [Mechanical Mixer](item:create:mechanical_mixer)
read: learn/volts_amps, machines/electric_heater
make: electric_heater | Goes under the basin. It wants medium wire.
make: create:brass_ingot | Copper and zinc, mixed over the heater.
make: multimeter | Shows the volts between any two points.
do: measure
```

```stage
id: motion
name: Work down a wire
icon: dc_motor
gives: Create's machines wherever you want them, with no shaft or belt to get there.
needs: Brass
read: learn/motor
make: dc_motor | Electricity in, shaft out. It turns at about 128 RPM.
do: motor
```

```stage
id: board
name: Your first circuit board
icon: circuit_card
gives: Everything that is too small for blocks: sensors, timers, radios, computers.
needs: Brass, a [Precision Mechanism](item:create:precision_mechanism), slime balls, kelp, and glowstone dust. A witch may drop that, and a wandering trader sells glowstone
read: learn/first_board, boards/fabrication
make: thermopile | 12 V from a campfire, which is what small boards like.
make: drafting_table | Draw the board here. It runs while you draw.
make: cnc_router | Drills it.
make: uv_exposure_unit | Prints the drawing onto the copper.
make: assembly_bench | Puts the parts on.
make: test_fixture | Tries it, and hands you the finished card.
do: board
```

## Then go where you like

These don't wait for each other. Each says which stage it builds on.

```stage
id: grid
after: motion
name: Power for a factory
icon: alternator
gives: Enough for a whole factory, steady under load, from the other side of the map.
needs: Brass, and a large windmill or a steam engine
read: power/index, principles/lines, builds/power_station
make: voltage_regulator | Holds the volts when a heavy load comes on.
do: steady
do: sun
make: alternator | 2400 V, for long lines.
make: power_transformer | Brings them down again at the far end.
do: far
```

```stage
id: nuclear
after: grid
name: Nuclear power
icon: reactor_vessel
gives: Eighteen levels of boiler from one reactor, for hundreds of hours.
needs: Uranium, a great deal of iron, steam engines, and a battery to start it with
read: nuclear/index, nuclear/starting, nuclear/blackout
make: reactor_vessel | Holds the fuel and the water.
make: fuel_assembly | 21 of them, or more.
make: rod_drive | One for each of its five places.
make: heat_exchanger | Takes the heat to the boiler.
do: critical
```

```stage
id: rails
after: grid
name: Electric trains
icon: pantograph
gives: Create trains that start harder, run up to 50 blocks a second and give power back when they brake.
needs: A railway of Create's, and 240 V
read: machines/electric_railway, machines/bullet_trains, machines/maglev
make: catenary_bracket | Holds the wire over the track.
make: contact_wire | From bracket to bracket.
make: rail_bond | The way back, through the rails.
make: pantograph | On the roof of the train.
make: traction_motor | Anywhere on the train.
```

```stage
id: think
after: board
name: Boards that think
icon: timer_chip
gives: Lights that blink, doors that know a code, machines that decide for themselves.
needs: The [line](guide:boards/fabrication) that made your first board, and nether quartz for chips
read: learn/board_that_decides, learn/logic, parts/microcontroller
do: blink
do: stairs
do: dusk
make: microcontroller_chip | One chip that you program in a few lines.
```

```stage
id: radio
after: board
name: On the air
icon: loop_aerial
gives: Morse, voices, data and television, without a wire between.
needs: [Electron Tubes](item:create:electron_tube) for the valves, and iron bars for a mast
read: radio/index, radio/aerials, radio/transmitting, radio/receiving
make: aerial_mast | The higher, the further.
make: earth_stake | Half of every aerial.
do: carrier
make: headphones | To hear what arrives.
do: hear
make: morse_register | Writes it down.
do: message
```

```stage
id: computer
after: think
name: A computer
icon: keyboard
gives: A home computer with BASIC. It plays games, and it can run your factory.
needs: Many boards and chips. [Print the whole machine](guide:ready/voltaic65) with a Schematicannon, which takes your finished cards
read: computers/index, computers/running_a_factory
make: processor_chip | The 65C02 itself.
make: backplane | Joins the boards.
make: led_screen | What it shows.
make: keyboard | What you tell it.
```

## Along the way

Thirty-three [machines to print](guide:ready/index) are ready made, and every one of them can be taken apart. In creative you can print one right now and see where all this leads.
