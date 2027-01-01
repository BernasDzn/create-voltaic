[Power](Power) › Generators

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-thermopile.png" alt="Thermopile" width="320" align="right">

**Makes a few watts from any fire, without a sound and with nothing that turns.**

Put it on top of a campfire and wire up what needs a little power: a radio receiver, a logic board, a 12 V bulb. It needs no shaft, makes no noise and never runs out while the fire burns. Give it two minutes to get going, and four to get as hot as it will.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-thermopile-15.png" alt="Still air is 6 W/K, a fan about 30, water on four sides 240. Click a molten pile to put new cells in.">

*Still air is 6 W/K, a fan about 30, water on four sides 240. Click a molten pile to put new cells in.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Cool it until it gives 7 W
- [ ] **Try:** Melt it

## How it works

Join two different metals, heat the joint, and a little voltage appears: about a quarter of a millivolt for every degree. Inside are 400 such couples of zinc antimonide and constantan, all between a hot plate at the bottom and copper fins on top.

Only the **difference** counts. A pile that is hot all round gives nothing. So give it a fire below and let the fins breathe:

| Round the fins | What it does |
|---|---|
| Open air | The usual case. Every side that is walled up makes the fins hotter. |
| An Encased Fan blowing on it, or drawing air past it | About 15 % more |
| Water or ice against its sides | 20 to 30 % more |
| Lava, or a fan blowing through fire | Less, or a voltage the wrong way round |

## What to put under it

| Underneath | Hot plate | Most it gives |
|---|---|---|
| Lit furnace | 140 °C | 1.5 W |
| Blaze burner that isn't fed | 155 °C | 2 W |
| Magma block | 205 °C | 3.5 W |
| Campfire, fire, blaze burner or [Electric Heater](Electric-Heater) at heated | 310 °C | 9 W |
| Lava, superheated blaze burner | over 550 °C | It melts |

> **Warning:** Above 450 °C the cells lose their zinc, and at 546 °C they come apart. Lava does it in half a minute. The pile smokes and its goggle text turns red: take it away and what is left stays good. **Use 2 zinc ingots** on it for new cells.

A comparator reads how hot the hot plate is: 10 over a campfire, 15 when it is too hot.

## Getting the most out of it

It turns only one part in forty of the heat into electricity, and it has a few ohms of its own. A load of the same resistance gets the most power; then half of the voltage is lost inside.

**Hold right-click on it and drag** to join its two sections in parallel or in series. The power is the same:

| Sections | Voltage with no load | Its own resistance | For |
|---|---|---|---|
| Parallel | 12.5 V | 4 Ω | 12 V boards and bulbs |
| Series | 25 V | 16 Ω | longer wires, and several in a row to reach 120 V |

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-thermopile-77.png" alt="Over a campfire. Each setting has a load that suits it best, 4 Ω and 16 Ω, and both give the same there.">

*Over a campfire. Each setting has a load that suits it best, 4 Ω and 16 Ω, and both give the same there.*

A short circuit does it no harm: it only takes what the cells let through.

> **Tip:** Eight or more in series, each over its own fire, slowly charge a [120 V battery](Lead-Acid-Battery). Open a [Knife Switch](Knife-Switch) in the line when the fires go out, or the battery warms the piles.

## Terminals

| Terminal | What it is for |
|---|---|
| **+** | The output. 12 V over a campfire, or 24 V with the sections in series. |
| **−** | The other side of the output. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-thermopile-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 3 × Copper Sheet, 2 × Zinc Ingot, Andesite Casing, 3 × Iron Sheet | Thermopile |

## See also

| | |
|---|---|
| **[Radio and telephones](Radio-and-telephones)** | Real carriers, real aerials. Draw a radio on a board and it is one. |
| **[Machines to print](Machines-to-print)** | Thirty-three finished machines, from a doorbell by radio to a factory with its own computer. Turn them, look inside, take them away. |
| **[Multimeter](Multimeter)** | Hold it and look at any electrical block. The needle shows what is there. |
