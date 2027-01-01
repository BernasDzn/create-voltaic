[Nuclear power](Nuclear-power) › The plant

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/nuclear-heat_exchanger.png" alt="Heat Exchanger" width="320" align="right">

**A pipe that heats the Create boiler above it, as blaze burners do, with the reactor's water.**

It is a length of pipe full of thin tubes. Put it **straight under a Create boiler**, in a row with others if you like, and lead the reactor's hot water through it. The boiler counts it as heat, so there must be no blaze burner in the same place.

- Each gives up to **two levels** of the boiler, and a boiler of nine under it reaches the full eighteen.
- One level takes **54.6 kW** of the reactor's heat, and one Steam Engine at full speed uses one level. Six engines want 330 kW, eighteen want 980.
- Water under **180 °C** gives nothing. The hotter and the faster the water, the more it gives: goggles say how much, and how warm it comes out.
- A little heat is enough for a boiler that simmers, just as Create's own does over a campfire.

## The loop

```
   lid  ──────►  pump  ──────►  exchangers
    ▲                                │
  vessel                             │
    ▲                                ▼
  foot  ◄──────  pump  ◄─────────────┘
```

- **Out at the top, in at the foot.** The water that comes back takes the place of what went out.
- Create's **Mechanical Pump** at 256 RPM moves 1280 kg of water a second. Two loops with one each carry 330 kW with ease. For more, use more nozzles, or two pumps beside each other.
- A pump reaches **16 blocks** each way. A loop that is longer wants a second one on the way back, and one large cogwheel can turn both.
- A corner of plain Fluid Pipe takes to any tank or pipe beside it. Where that is not wanted, encase it with a Copper Casing; on straights a wrench turns it into a Glass Pipe, and you see the water run.

Goggles on the vessel say how much is pumped, through how many exchangers, and if none of it comes back.

## The boiler's own water

It is a second water, that never touches the first. Create boilers drink a lot, and six engines more than one pump gives at 256 RPM. If the engines stutter while the exchangers are hot, bring a second pipe.

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/nuclear-heat_exchanger-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 4 × Copper Sheet, 4 × Fluid Pipe, Copper Casing | 2 × Heat Exchanger |

## See also

| | |
|---|---|
| **[Reactor Vessel](Reactor-Vessel)** | Three by three, five high, with room for 45 fuel assemblies. Splits uranium and boils nothing, if all goes well. |
| **[Working with Create](Working-with-Create)** | Automation, displays, redstone and schematics. The mod's blocks behave like Create's own. |
