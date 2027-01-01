[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-vfet.png" alt="Power VFET" width="320" align="right">

**A power transistor that behaves like a triode valve. Made for audio.**

Most transistors pass the same current whatever voltage is across them. This one doesn't: like a [Triode](Triode) it passes more as the drain voltage rises, and the gate, held **below** the source, holds it back. Its value is μ: how many volts on the drain one volt on the gate is worth.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-vfet-14.png" alt="Chart">

It is on with nothing on the gate, so [bias](Glossary#bias) it first and give it the drain voltage after.

## Leads

| Lead | What it is for |
|---|---|
| **G** | Gate. Below the source it closes, a little at a time. |
| **D** | Drain, to the load. |
| **S** | Source. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-vfet-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | Polished Rose Quartz, Iron Sheet, Redstone Dust, 2 × Copper Nugget | 2 × Power VFET |

## See also

| | |
|---|---|
| **[Triode](Triode)** | The first amplifier: a hot wire, a plate and a grid between them that holds the current back. |
| **[Audio amplifier (VT386)](Audio-amplifier-VT386)** | A small amplifier that drives a loudspeaker straight from a few millivolts. |
