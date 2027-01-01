[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-pnp.png" alt="PNP transistor" width="320" align="right">

**The NPN's mirror. Pull current out of its base and it feeds the load from the supply.**

Emitter on the supply, load from the collector to ground. Pull the base down through a resistor and it switches on; leave it at the supply and it is off.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-pnp-14.png" alt="At 5 V it is off. Lower the input and it opens.">

*At 5 V it is off. Lower the input and it opens.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light the LED

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-pnp-14-b.png" alt="The same circuit, solved">

</details>

An NPN and a PNP share the work in the output stage of most amplifiers: one pushes, the other pulls.

## Leads

| Lead | What it is for |
|---|---|
| **B** | Base. About 0.65 V below the emitter when it conducts. |
| **C** | Collector, to the load. |
| **E** | Emitter, to the supply. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-pnp-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | Polished Rose Quartz, Redstone Dust, Copper Nugget, Zinc Nugget | 4 × PNP Transistor |

## Used to make

[Bipolar Wafer](Materials-and-baths), IGBT, Thyristor

## See also

| | |
|---|---|
| **[NPN transistor](NPN-transistor)** | A small current into the base lets a hundred times as much through the collector. |
| **[P-MOSFET](P-MOSFET)** | The N-MOSFET upside down. Low on the gate connects the load to the supply. |
