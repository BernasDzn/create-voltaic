---
item: thermopile
block: thermopile[facing=south]
group: generate
order: 6
summary: Makes a few watts from any fire, without a sound and with nothing that turns.
tags: heat, thermoelectric, seebeck, thermocouple, peltier, campfire, lava, magma, blaze burner, silent, radio, 12 v
see: radio/index, ready/index, instruments/multimeter
terminals:
  +: The output. 12 V over a campfire, or 24 V with the sections in series.
  -: The other side of the output.
---
Put it on top of a campfire and wire up what needs a little power: a radio receiver, a logic board, a 12 V bulb. It needs no shaft, makes no noise and never runs out while the fire burns. Give it two minutes to get going, and four to get as hot as it will.

```rig
block: _ minecraft:campfire[lit=true,facing=south] 0 0 0
block: pile thermopile[facing=south] 0 1 0 source=650
block: lamp incandescent_lamp[facing=up,bulb=12v_10w] 2 0 0
wire: pile.+ lamp.+
wire: pile.- lamp.-
slider: pile.source 20..1200 = 650 | Fire, °C
slider: pile.cooling 1..240 log = 6 | Cooling, W/K
read: pile.hot | Hot plate, °C
read: pile.cold | Fins, °C
read: pile.volts | Voltage
read: pile.watts | Output
read: pile.heat | Heat in, W
plot: pile.volts 0..12 | Voltage, V
speed: 10
warm: 300
goal: Cool it until it gives 7 W | pile.watts > 7 and pile.hot < 400
goal: Melt it | pile.burnt > 0.5
solve: pile.cooling=240 wait=600
solve: pile.source=1200 wait=300
caption: Still air is 6 W/K, a fan about 30, water on four sides 240. Click a molten pile to put new cells in.
```

## How it works

Join two different metals, heat the joint, and a little voltage appears: about a quarter of a millivolt for every degree. Inside are 400 such couples of zinc antimonide and constantan, all between a hot plate at the bottom and copper fins on top.

Only the **difference** counts. A pile that is hot all round gives nothing. So give it a fire below and let the fins breathe:

| Round the fins | What it does |
|---|---|
| Open air | The usual case. Every side that is walled up makes the fins hotter. |
| An [Encased Fan](item:create:encased_fan) blowing on it, or drawing air past it | About 15 % more |
| Water or ice against its sides | 20 to 30 % more |
| Lava, or a fan blowing through fire | Less, or a voltage the wrong way round |

## What to put under it

| Underneath | Hot plate | Most it gives |
|---|---|---|
| Lit furnace | 140 °C | 1.5 W |
| Blaze burner that isn't fed | 155 °C | 2 W |
| Magma block | 205 °C | 3.5 W |
| Campfire, fire, blaze burner or [Electric Heater](item:voltaic:electric_heater) at heated | 310 °C | 9 W |
| Lava, superheated blaze burner | over 550 °C | It melts |

> [!WARNING]
> Above 450 °C the cells lose their zinc, and at 546 °C they come apart. Lava does it in half a minute. The pile smokes and its goggle text turns red: take it away and what is left stays good. **Use 2 zinc ingots** on it for new cells.

A [comparator](item:minecraft:comparator) reads how hot the hot plate is: 10 over a campfire, 15 when it is too hot.

## Getting the most out of it

It turns only one part in forty of the heat into electricity, and it has a few ohms of its own. A load of the same resistance gets the most power; then half of the voltage is lost inside.

**Hold right-click on it and drag** to join its two sections in parallel or in series. The power is the same:

| Sections | Voltage with no load | Its own resistance | For |
|---|---|---|---|
| Parallel | 12.5 V | 4 Ω | 12 V boards and bulbs |
| Series | 25 V | 16 Ω | longer wires, and several in a row to reach 120 V |

```curve
block: pile thermopile[facing=south] 0 0 0 source=650
block: load creative_electronic_load[facing=south] 2 0 0 mode=0
wire: pile.+ load.+ heavy
wire: pile.- load.- heavy
x: load.resistance 200..1 log | Load, Ω
y: pile.watts | Power to the load, W
series: pile.series = 0, 1 | Series: %s
warm: 600
settle: 60
steps: 24
caption: Over a campfire. Each setting has a load that suits it best, 4 Ω and 16 Ω, and both give the same there.
```

A short circuit does it no harm: it only takes what the cells let through.

> [!TIP]
> Eight or more in series, each over its own fire, slowly charge a [120 V battery](item:voltaic:lead_acid_battery). Open a [Knife Switch](item:voltaic:knife_switch) in the line when the fires go out, or the battery warms the piles.
